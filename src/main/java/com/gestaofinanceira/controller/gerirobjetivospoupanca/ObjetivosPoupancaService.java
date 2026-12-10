package com.gestaofinanceira.controller.gerirobjetivospoupanca;

import com.gestaofinanceira.model.objetivopoupanca.ObjetivoPoupanca;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Servico em memoria partilhado para gerir Objetivos de Poupanca (D22 / PK5).
 *
 * Trabalha diretamente com o modelo ObjetivoPoupanca (sem JDBC/SQL nesta fase)
 * e garante o isolamento e validacao de acesso por agregado do utilizador autenticado.
 */
public class ObjetivosPoupancaService {

    public record OrcamentoAnualResumo(Long orcamentoId, Long agregadoId, int ano, String rotulo) {
        public OrcamentoAnualResumo {
            Objects.requireNonNull(orcamentoId, "O identificador do orcamento anual e obrigatorio.");
            Objects.requireNonNull(agregadoId, "O identificador do agregado e obrigatorio.");
            Objects.requireNonNull(rotulo, "O rotulo do orcamento anual e obrigatorio.");
            if (ano < 2000 || ano > 2100) {
                throw new IllegalArgumentException("O ano do orcamento deve estar entre 2000 e 2100.");
            }
        }

        @Override
        public String toString() {
            return rotulo;
        }
    }

    private final Map<Long, Set<Long>> agregadosPorUtilizador = new HashMap<>();
    private final List<OrcamentoAnualResumo> orcamentos = new ArrayList<>();
    private final List<ObjetivoPoupanca> objetivos = new ArrayList<>();
    private final Map<ObjetivoPoupanca, Long> agregadoDeObjetivo = new HashMap<>();
    private final Map<ObjetivoPoupanca, Long> orcamentoDeObjetivo = new HashMap<>();

    public void associarUtilizadorAoAgregado(Long utilizadorId, Long agregadoId) {
        Objects.requireNonNull(utilizadorId, "O identificador do utilizador e obrigatorio.");
        Objects.requireNonNull(agregadoId, "O identificador do agregado e obrigatorio.");
        agregadosPorUtilizador
                .computeIfAbsent(utilizadorId, k -> new HashSet<>())
                .add(agregadoId);
    }

    public void registarOrcamento(OrcamentoAnualResumo orcamento) {
        Objects.requireNonNull(orcamento, "O orcamento anual e obrigatorio.");
        orcamentos.removeIf(o -> o.orcamentoId().equals(orcamento.orcamentoId()));
        orcamentos.add(orcamento);
    }

    public void registarObjetivoExistente(ObjetivoPoupanca objetivo, Long agregadoId, Long orcamentoAnualId) {
        Objects.requireNonNull(objetivo, "O objetivo de poupanca e obrigatorio.");
        Objects.requireNonNull(agregadoId, "O identificador do agregado e obrigatorio.");
        Objects.requireNonNull(orcamentoAnualId, "O identificador do orcamento anual e obrigatorio.");

        if (!objetivos.contains(objetivo)) {
            objetivos.add(objetivo);
        }
        agregadoDeObjetivo.put(objetivo, agregadoId);
        orcamentoDeObjetivo.put(objetivo, orcamentoAnualId);
    }

    public Long obterAgregadoId(ObjetivoPoupanca objetivo) {
        return agregadoDeObjetivo.get(objetivo);
    }

    public Long obterOrcamentoAnualId(ObjetivoPoupanca objetivo) {
        return orcamentoDeObjetivo.get(objetivo);
    }

    public List<OrcamentoAnualResumo> listarOrcamentosAcessiveis(Utilizador utilizadorAtual) {
        validarSessaoUtilizador(utilizadorAtual, "consultar orcamentos anuais");
        Set<Long> permitidos = agregadosPorUtilizador.getOrDefault(utilizadorAtual.getId(), Set.of());

        List<OrcamentoAnualResumo> resultado = new ArrayList<>();
        for (OrcamentoAnualResumo orcamento : orcamentos) {
            if (permitidos.contains(orcamento.agregadoId())) {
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
        Set<Long> permitidos = agregadosPorUtilizador.getOrDefault(utilizadorAtual.getId(), Set.of());

        if (agregadoFiltroId != null) {
            validarAcessoAgregado(utilizadorAtual, agregadoFiltroId, "consultar objetivos de poupanca");
        }

        List<ObjetivoPoupanca> resultado = new ArrayList<>();
        for (ObjetivoPoupanca objetivo : objetivos) {
            Long agregadoId = agregadoDeObjetivo.get(objetivo);
            if (agregadoId == null || !permitidos.contains(agregadoId)) {
                continue;
            }
            if (agregadoFiltroId != null && !agregadoFiltroId.equals(agregadoId)) {
                continue;
            }
            if (!incluirInativos && !objetivo.isAtivo()) {
                continue;
            }
            resultado.add(objetivo);
        }
        return resultado;
    }

    public ObjetivoPoupanca criar(
            Utilizador utilizadorAtual,
            OrcamentoAnualResumo orcamento,
            String descricao,
            BigDecimal valorAlvo,
            LocalDate prazo
    ) {
        validarSessaoUtilizador(utilizadorAtual, "criar objetivos de poupanca");
        Objects.requireNonNull(orcamento, "Seleciona um orcamento anual valido.");
        validarAcessoAgregado(utilizadorAtual, orcamento.agregadoId(), "criar objetivos de poupanca");

        String descLimpa = validarDescricao(descricao);
        BigDecimal valorValidado = validarValorAlvo(valorAlvo);
        LocalDate prazoValidado = validarPrazo(prazo);

        // Ajusta os parametros do construtor se o teu ObjetivoPoupanca receber BigDecimal ou double
        ObjetivoPoupanca novo = new ObjetivoPoupanca(descLimpa, valorValidado, prazoValidado);
        novo.setAtivo(true);

        // Nao atribui ID temporario antes da persistencia definitiva na base de dados.
        objetivos.add(novo);
        agregadoDeObjetivo.put(novo, orcamento.agregadoId());
        orcamentoDeObjetivo.put(novo, orcamento.orcamentoId());
        return novo;
    }

    public void editar(
            Utilizador utilizadorAtual,
            ObjetivoPoupanca objetivo,
            OrcamentoAnualResumo orcamento,
            String novaDescricao,
            BigDecimal novoValorAlvo,
            LocalDate novoPrazo
    ) {
        validarSessaoUtilizador(utilizadorAtual, "editar objetivos de poupanca");
        Objects.requireNonNull(objetivo, "Seleciona um objetivo na tabela para editar.");
        Objects.requireNonNull(orcamento, "Seleciona um orcamento anual valido.");
        exigirPertenceAoServico(objetivo);

        Long agregadoAtual = agregadoDeObjetivo.get(objetivo);
        validarAcessoAgregado(utilizadorAtual, agregadoAtual, "editar objetivos de poupanca");
        validarAcessoAgregado(utilizadorAtual, orcamento.agregadoId(), "mover objetivos entre agregados");

        String descLimpa = validarDescricao(novaDescricao);
        BigDecimal valorValidado = validarValorAlvo(novoValorAlvo);
        LocalDate prazoValidado = validarPrazo(novoPrazo);

        objetivo.setDescricao(descLimpa);
        objetivo.setValorAlvo(valorValidado);
        objetivo.setPrazo(prazoValidado);

        agregadoDeObjetivo.put(objetivo, orcamento.agregadoId());
        orcamentoDeObjetivo.put(objetivo, orcamento.orcamentoId());
    }

    public void alternarAtivo(Utilizador utilizadorAtual, ObjetivoPoupanca objetivo) {
        validarSessaoUtilizador(utilizadorAtual, "alterar o estado de objetivos de poupanca");
        Objects.requireNonNull(objetivo, "Seleciona um objetivo na tabela.");
        exigirPertenceAoServico(objetivo);

        Long agregadoAtual = agregadoDeObjetivo.get(objetivo);
        validarAcessoAgregado(utilizadorAtual, agregadoAtual, "alterar o estado de objetivos de poupanca");

        objetivo.setAtivo(!objetivo.isAtivo());
    }

    public void validarSessaoUtilizador(Utilizador utilizadorAtual, String acao) {
        Objects.requireNonNull(acao, "A acao e obrigatoria.");
        if (utilizadorAtual == null) {
            throw new SecurityException("Sessao invalida: e necessario um utilizador autenticado para " + acao + ".");
        }
        if (utilizadorAtual.getId() == null) {
            throw new SecurityException("Sessao invalida: o utilizador autenticado nao tem identificador.");
        }
        if (!utilizadorAtual.isAtivo()) {
            throw new SecurityException("Utilizador inativo sem permissao para " + acao + ".");
        }
        if (utilizadorAtual.isBloqueado()) {
            throw new SecurityException("Utilizador bloqueado sem permissao para " + acao + ".");
        }
    }

    public void validarAcessoAgregado(Utilizador utilizadorAtual, Long agregadoId, String acao) {
        validarSessaoUtilizador(utilizadorAtual, acao);
        Objects.requireNonNull(agregadoId, "O identificador do agregado e obrigatorio.");

        Set<Long> permitidos = agregadosPorUtilizador.getOrDefault(utilizadorAtual.getId(), Set.of());
        if (!permitidos.contains(agregadoId)) {
            throw new SecurityException(
                    "Acesso negado: o utilizador nao pertence/tem permissao para o agregado "
                            + agregadoId + " ao " + acao + "."
            );
        }
    }

    private void exigirPertenceAoServico(ObjetivoPoupanca objetivo) {
        if (!objetivos.contains(objetivo) || !agregadoDeObjetivo.containsKey(objetivo)) {
            throw new IllegalArgumentException("Este objetivo de poupanca nao pertence a este servico.");
        }
    }

    private String validarDescricao(String descricao) {
        if (descricao == null || descricao.isBlank()) {
            throw new IllegalArgumentException("A descricao do objetivo e obrigatoria.");
        }
        String limpa = descricao.trim();
        if (limpa.length() > 255) {
            throw new IllegalArgumentException("A descricao nao pode ter mais de 255 caracteres.");
        }
        return limpa;
    }

    private BigDecimal validarValorAlvo(BigDecimal valor) {
        if (valor == null || valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("O valor alvo tem de ser maior que zero.");
        }
        return valor;
    }

    private LocalDate validarPrazo(LocalDate prazo) {
        if (prazo == null) {
            throw new IllegalArgumentException("O prazo do objetivo e obrigatorio.");
        }
        return prazo;
    }
}