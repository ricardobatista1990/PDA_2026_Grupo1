package com.gestaofinanceira.controller.gerirobjetivospoupanca;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.objetivopoupanca.ObjetivoPoupanca;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.utilizador.Utilizador;

/**
 * Servico em memoria partilhado para gerir Objetivos de Poupanca (D22 / PK5).
 *
 * Trabalha diretamente com os modelos ObjetivoPoupanca, OrcamentoAnual e Membro
 * (sem JDBC/SQL nesta fase) e garante o isolamento por participacoes reais e ativas.
 */
public class ObjetivosPoupancaService {

    /**
     * Contrato para obter dados reais (ex.: repositorio/BD) sem permitir
     * associacoes arbitrarias a partir de chamadores externos.
     */
    public interface FonteDadosObjetivos {
        List<Membro> listarMembros();
        List<OrcamentoAnual> listarOrcamentos();
        List<ObjetivoPoupanca> listarObjetivos();
    }

    private final List<Membro> membros;
    private final List<OrcamentoAnual> orcamentos;
    private final List<ObjetivoPoupanca> objetivos;

    public ObjetivosPoupancaService(List<Membro> membros, List<OrcamentoAnual> orcamentos) {
        this(membros, orcamentos, List.of());
    }

    public ObjetivosPoupancaService(
            List<Membro> membros,
            List<OrcamentoAnual> orcamentos,
            List<ObjetivoPoupanca> objetivos
    ) {
        Objects.requireNonNull(membros, "A lista de membros e obrigatoria.");
        Objects.requireNonNull(orcamentos, "A lista de orcamentos e obrigatoria.");
        Objects.requireNonNull(objetivos, "A lista de objetivos e obrigatoria.");

        this.membros = List.copyOf(membros);
        this.orcamentos = List.copyOf(orcamentos);
        this.objetivos = new ArrayList<>(objetivos);
    }

    public ObjetivosPoupancaService(FonteDadosObjetivos fonteDados) {
        Objects.requireNonNull(fonteDados, "A fonte de dados e obrigatoria.");
        this.membros = List.copyOf(Objects.requireNonNull(fonteDados.listarMembros(), "A lista de membros e obrigatoria."));
        this.orcamentos = List.copyOf(Objects.requireNonNull(fonteDados.listarOrcamentos(), "A lista de orcamentos e obrigatoria."));
        this.objetivos = new ArrayList<>(Objects.requireNonNull(fonteDados.listarObjetivos(), "A lista de objetivos e obrigatoria."));
    }

    public List<OrcamentoAnual> listarOrcamentosAcessiveis(Utilizador utilizadorAtual) {
        validarSessaoUtilizador(utilizadorAtual, "consultar orcamentos anuais");

        List<OrcamentoAnual> resultado = new ArrayList<>();
        for (OrcamentoAnual orcamento : orcamentos) {
            if (orcamento != null
                    && orcamento.isAtivo()
                    && orcamento.isEditavel()
                    && orcamento.getAgregado() != null
                    && orcamento.getAgregado().isAtivo()
                    && temParticipacaoAtiva(utilizadorAtual, orcamento.getAgregado())) {
                resultado.add(orcamento);
            }
        }
        return List.copyOf(resultado);
    }

    public List<ObjetivoPoupanca> listarObjetivos(
            Utilizador utilizadorAtual,
            Long agregadoFiltroId,
            boolean incluirInativos
    ) {
        validarSessaoUtilizador(utilizadorAtual, "consultar objetivos de poupanca");

        if (agregadoFiltroId != null) {
            validarAcessoAgregadoPorId(utilizadorAtual, agregadoFiltroId, "consultar objetivos de poupanca");
        }

        List<ObjetivoPoupanca> resultado = new ArrayList<>();
        for (ObjetivoPoupanca objetivo : objetivos) {
            if (objetivo == null) {
                continue;
            }
            OrcamentoAnual orcamento = objetivo.getOrcamentoAnual();
            if (orcamento == null || !orcamento.isAtivo()) {
                continue;
            }
            Agregado agregado = orcamento.getAgregado();
            if (agregado == null || !agregado.isAtivo() || !temParticipacaoAtiva(utilizadorAtual, agregado)) {
                continue;
            }
            if (agregadoFiltroId != null && !agregadoFiltroId.equals(agregado.getId())) {
                continue;
            }
            if (!incluirInativos && !objetivo.isAtivo()) {
                continue;
            }
            resultado.add(objetivo);
        }
        return List.copyOf(resultado);
    }

    public ObjetivoPoupanca criar(
            Utilizador utilizadorAtual,
            OrcamentoAnual orcamento,
            String descricao,
            BigDecimal valorAlvo,
            LocalDate prazo
    ) {
        validarSessaoUtilizador(utilizadorAtual, "criar objetivos de poupanca");
        OrcamentoAnual orcamentoReal = exigirOrcamentoValido(orcamento);
        validarAcessoAgregado(utilizadorAtual, orcamentoReal.getAgregado(), "criar objetivos de poupanca");

        String descLimpa = validarDescricao(descricao);
        BigDecimal valorValidado = validarValorAlvo(valorAlvo);
        LocalDate prazoValidado = validarPrazo(prazo);

        ObjetivoPoupanca novo = new ObjetivoPoupanca(orcamentoReal, descLimpa, valorValidado, prazoValidado);
        objetivos.add(novo);
        return novo;
    }

    public void editar(
            Utilizador utilizadorAtual,
            ObjetivoPoupanca objetivo,
            OrcamentoAnual novoOrcamento,
            String novaDescricao,
            BigDecimal novoValorAlvo,
            LocalDate novoPrazo
    ) {
        validarSessaoUtilizador(utilizadorAtual, "editar objetivos de poupanca");
        Objects.requireNonNull(objetivo, "Seleciona um objetivo na tabela para editar.");
        exigirPertenceAoServico(objetivo);

        OrcamentoAnual orcamentoAtual = exigirOrcamentoExistente(objetivo.getOrcamentoAnual());
        validarAcessoAgregado(utilizadorAtual, orcamentoAtual.getAgregado(), "editar objetivos de poupanca");

        OrcamentoAnual orcamentoDestino = exigirOrcamentoValido(novoOrcamento);
        validarAcessoAgregado(utilizadorAtual, orcamentoDestino.getAgregado(), "mover objetivos entre agregados");

        String descLimpa = validarDescricao(novaDescricao);
        BigDecimal valorValidado = validarValorAlvo(novoValorAlvo);
        LocalDate prazoValidado = validarPrazo(novoPrazo);

        objetivo.setOrcamentoAnual(orcamentoDestino);
        objetivo.setDescricao(descLimpa);
        objetivo.setValorAlvo(valorValidado);
        objetivo.setPrazo(prazoValidado);
    }

    public void alternarAtivo(Utilizador utilizadorAtual, ObjetivoPoupanca objetivo) {
        validarSessaoUtilizador(utilizadorAtual, "alterar o estado de objetivos de poupanca");
        Objects.requireNonNull(objetivo, "Seleciona um objetivo na tabela.");
        exigirPertenceAoServico(objetivo);

        OrcamentoAnual orcamentoAtual = exigirOrcamentoExistente(objetivo.getOrcamentoAnual());
        validarAcessoAgregado(utilizadorAtual, orcamentoAtual.getAgregado(), "alterar o estado de objetivos de poupanca");

        objetivo.setAtivo(!objetivo.isAtivo());
    }

    public void validarSessaoUtilizador(Utilizador utilizadorAtual, String acao) {
        Objects.requireNonNull(acao, "A acao e obrigatoria.");
        if (utilizadorAtual == null) {
            throw new SecurityException("Sessao invalida: e necessario um utilizador autenticado para " + acao + ".");
        }
        if (!utilizadorAtual.isAtivo()) {
            throw new SecurityException("Utilizador inativo sem permissao para " + acao + ".");
        }
        if (utilizadorAtual.isBloqueado()) {
            throw new SecurityException("Utilizador bloqueado sem permissao para " + acao + ".");
        }
    }

    public void validarAcessoAgregado(Utilizador utilizadorAtual, Agregado agregado, String acao) {
        validarSessaoUtilizador(utilizadorAtual, acao);
        Objects.requireNonNull(agregado, "O agregado e obrigatorio.");
        if (!agregado.isAtivo()) {
            throw new IllegalStateException("O agregado selecionado esta desativado.");
        }
        if (!temParticipacaoAtiva(utilizadorAtual, agregado)) {
            throw new SecurityException(
                    "Acesso negado: o utilizador nao tem participacao ativa no agregado ao " + acao + "."
            );
        }
    }

    private void validarAcessoAgregadoPorId(Utilizador utilizadorAtual, Long agregadoId, String acao) {
        validarSessaoUtilizador(utilizadorAtual, acao);
        Objects.requireNonNull(agregadoId, "O identificador do agregado e obrigatorio.");

        for (Membro membro : membros) {
            if (membro != null
                    && membro.isAtivo()
                    && mesmoUtilizador(membro.getUtilizador(), utilizadorAtual)
                    && membro.getAgregado() != null
                    && membro.getAgregado().isAtivo()
                    && agregadoId.equals(membro.getAgregado().getId())) {
                return;
            }
        }
        throw new SecurityException(
                "Acesso negado: o utilizador nao tem participacao ativa no agregado " + agregadoId + " ao " + acao + "."
        );
    }

    private boolean temParticipacaoAtiva(Utilizador utilizador, Agregado agregado) {
        if (utilizador == null || agregado == null || !agregado.isAtivo()) {
            return false;
        }
        for (Membro membro : membros) {
            if (membro != null
                    && membro.isAtivo()
                    && mesmoUtilizador(membro.getUtilizador(), utilizador)
                    && mesmoAgregado(membro.getAgregado(), agregado)) {
                return true;
            }
        }
        return false;
    }

    private OrcamentoAnual exigirOrcamentoExistente(OrcamentoAnual orcamento) {
        if (orcamento == null) {
            throw new IllegalArgumentException("Seleciona um orcamento anual valido.");
        }
        for (OrcamentoAnual real : orcamentos) {
            if (mesmoOrcamento(real, orcamento)) {
                return real;
            }
        }
        throw new IllegalArgumentException("O orcamento anual indicado nao existe na fonte de dados.");
    }

    private OrcamentoAnual exigirOrcamentoValido(OrcamentoAnual orcamento) {
        OrcamentoAnual real = exigirOrcamentoExistente(orcamento);
        if (!real.isAtivo() || !real.isEditavel()) {
            throw new IllegalStateException("O orcamento anual selecionado esta inativo ou fechado.");
        }
        Agregado agregado = real.getAgregado();
        if (agregado == null || !agregado.isAtivo()) {
            throw new IllegalStateException("O agregado do orcamento anual selecionado esta desativado.");
        }
        return real;
    }

    private void exigirPertenceAoServico(ObjetivoPoupanca objetivo) {
        for (ObjetivoPoupanca existente : objetivos) {
            if (existente == objetivo || (existente.getId() != null && existente.getId().equals(objetivo.getId()))) {
                return;
            }
        }
        throw new IllegalArgumentException("Este objetivo de poupanca nao pertence a este servico.");
    }

    private static boolean mesmoUtilizador(Utilizador a, Utilizador b) {
        return a == b || (a != null && a.equals(b));
    }

    private static boolean mesmoAgregado(Agregado a, Agregado b) {
        return a == b || (a != null && a.equals(b));
    }

    private static boolean mesmoOrcamento(OrcamentoAnual a, OrcamentoAnual b) {
        return a == b || (a != null && a.equals(b));
    }

    private static String validarDescricao(String descricao) {
        if (descricao == null || descricao.isBlank()) {
            throw new IllegalArgumentException("A descricao do objetivo e obrigatoria.");
        }
        String limpa = descricao.trim();
        if (limpa.length() > 255) {
            throw new IllegalArgumentException("A descricao nao pode ter mais de 255 caracteres.");
        }
        return limpa;
    }

    private static BigDecimal validarValorAlvo(BigDecimal valor) {
        if (valor == null || valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("O valor alvo tem de ser maior que zero.");
        }
        return valor;
    }

    private static LocalDate validarPrazo(LocalDate prazo) {
        if (prazo == null) {
            throw new IllegalArgumentException("O prazo do objetivo e obrigatorio.");
        }
        return prazo;
    }
}