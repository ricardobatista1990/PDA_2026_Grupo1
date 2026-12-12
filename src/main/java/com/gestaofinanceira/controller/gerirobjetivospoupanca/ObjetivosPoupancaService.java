package com.gestaofinanceira.controller.gerirobjetivospoupanca;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.objetivopoupanca.ObjetivoPoupanca;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.utilizador.Utilizador;

/**
 * Servico em memoria para Objetivos de Poupanca (D22 / PK5).
 *
 * <ul>
 *   <li><b>Papel:</b> criar, editar e desativar objetivos é exclusivo do Gestor do agregado
 *       (UC36 e as extensões UC37/UC38). Membros comuns só consultam.</li>
 *   <li><b>Validação antes de mutar:</b> cada alteração constrói primeiro um objeto
 *       candidato completo (o construtor do modelo valida tudo); só depois substitui o
 *       armazenado. Uma edição rejeitada não deixa campos parcialmente alterados.</li>
 *   <li><b>Isolamento:</b> o serviço guarda cópias próprias e devolve sempre cópias novas.
 *       Quem recebe um objetivo, orçamento ou agregado não consegue alterar o estado interno;
 *       todas as alterações passam pelos métodos deste serviço, identificadas pelo id.</li>
 *   <li><b>Autorização imutável:</b> as participações recebidas ({@link Membro}) são lidas uma única
 *       vez, na construção, e guardadas como {@link Participacao}: um record só com ids e booleanos.
 *       O serviço não guarda nenhuma referência aos objetos {@code Membro}, {@code Utilizador},
 *       {@code Agregado} ou {@code PapelAgregado} recebidos, por isso alterá-los depois (por exemplo
 *       com {@code setPapelAgregado}) não muda as permissões.</li>
 * </ul>
 *
 * Sem JDBC/SQL nesta fase.
 */
public class ObjetivosPoupancaService {

    /** Limite de DECIMAL(12,2) na coluna valor_alvo. */
    public static final BigDecimal VALOR_MAXIMO = new BigDecimal("9999999999.99");
    private static final int CASAS_DECIMAIS = 2;
    private static final int DESCRICAO_MAX = 255;

    /**
     * Contrato para obter dados reais (ex.: repositorio/BD) sem permitir
     * associacoes arbitrarias a partir de chamadores externos.
     */
    public interface FonteDadosObjetivos {
        List<Membro> listarMembros();
        List<OrcamentoAnual> listarOrcamentos();
        List<ObjetivoPoupanca> listarObjetivos();
    }

    /**
     * Fotografia imutável de uma participação ativa, tirada na construção.
     * Só tem valores: não pode ser alterada através de referências externas.
     */
    private record Participacao(Long utilizadorId, Long agregadoId, boolean agregadoAtivo, boolean gestor) { }

    /** Participações ativas no momento da construção; nunca são devolvidas. */
    private final List<Participacao> participacoes;
    /** Cópias próprias: alterar o original fora do serviço não afeta o estado interno. */
    private final List<OrcamentoAnual> orcamentos = new ArrayList<>();
    private final List<ObjetivoPoupanca> objetivos = new ArrayList<>();
    private final AtomicLong proximoIdObjetivo;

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

        this.participacoes = fotografarParticipacoes(membros);

        Set<Long> idsOrcamentos = new HashSet<>();
        for (OrcamentoAnual o : orcamentos) {
            OrcamentoAnual copia = copiarOrcamento(Objects.requireNonNull(o, "Orcamento nulo na lista."));
            if (!idsOrcamentos.add(copia.getId())) {
                throw new IllegalArgumentException("Existem orcamentos com o mesmo identificador: " + copia.getId() + ".");
            }
            this.orcamentos.add(copia);
        }

        long maiorId = 0;
        for (ObjetivoPoupanca o : objetivos) {
            Objects.requireNonNull(o, "Objetivo nulo na lista.");
            if (o.getId() != null) {
                maiorId = Math.max(maiorId, o.getId());
            }
        }
        this.proximoIdObjetivo = new AtomicLong(maiorId + 1);

        Set<Long> idsObjetivos = new HashSet<>();
        for (ObjetivoPoupanca o : objetivos) {
            Long id = o.getId() != null ? o.getId() : proximoIdObjetivo.getAndIncrement();
            if (!idsObjetivos.add(id)) {
                throw new IllegalArgumentException("Existem objetivos com o mesmo identificador: " + id + ".");
            }
            exigirOrcamentoExistente(o.getOrcamentoAnual());
            this.objetivos.add(copiarObjetivo(o, id));
        }
    }

    public ObjetivosPoupancaService(FonteDadosObjetivos fonteDados) {
        this(
                Objects.requireNonNull(fonteDados, "A fonte de dados e obrigatoria.").listarMembros(),
                fonteDados.listarOrcamentos(),
                fonteDados.listarObjetivos()
        );
    }

    // ------------------------------------------------------------------ leitura (cópias)

    public synchronized List<OrcamentoAnual> listarOrcamentosAcessiveis(Utilizador utilizadorAtual) {
        validarSessaoUtilizador(utilizadorAtual, "consultar orcamentos anuais");

        List<OrcamentoAnual> resultado = new ArrayList<>();
        for (OrcamentoAnual orcamento : orcamentos) {
            if (orcamento.isAtivo()
                    && orcamento.isEditavel()
                    && orcamento.getAgregado().isAtivo()
                    && temParticipacaoAtiva(utilizadorAtual, orcamento.getAgregado())) {
                resultado.add(copiarOrcamento(orcamento));
            }
        }
        return List.copyOf(resultado);
    }

    public synchronized List<ObjetivoPoupanca> listarObjetivos(
            Utilizador utilizadorAtual,
            Long agregadoFiltroId,
            boolean incluirInativos
    ) {
        validarSessaoUtilizador(utilizadorAtual, "consultar objetivos de poupanca");
        if (agregadoFiltroId != null) {
            validarParticipacaoPorId(utilizadorAtual, agregadoFiltroId, "consultar objetivos de poupanca");
        }

        List<ObjetivoPoupanca> resultado = new ArrayList<>();
        for (ObjetivoPoupanca objetivo : objetivos) {
            OrcamentoAnual orcamento = exigirOrcamentoExistente(objetivo.getOrcamentoAnual());
            if (!orcamento.isAtivo()) {
                continue;
            }
            Agregado agregado = orcamento.getAgregado();
            if (!agregado.isAtivo() || !temParticipacaoAtiva(utilizadorAtual, agregado)) {
                continue;
            }
            if (agregadoFiltroId != null && !agregadoFiltroId.equals(agregado.getId())) {
                continue;
            }
            if (!incluirInativos && !objetivo.isAtivo()) {
                continue;
            }
            resultado.add(copiarObjetivo(objetivo, objetivo.getId()));
        }
        return List.copyOf(resultado);
    }

    // ------------------------------------------------------------------ escrita (só Gestor)

    /**
     * Cria um objetivo (UC36). Só o Gestor do agregado do orçamento pode criar.
     * Devolve uma cópia; o estado interno só muda aqui, depois de tudo validado.
     */
    public synchronized ObjetivoPoupanca criar(
            Utilizador utilizadorAtual,
            OrcamentoAnual orcamento,
            String descricao,
            BigDecimal valorAlvo,
            LocalDate prazo
    ) {
        validarSessaoUtilizador(utilizadorAtual, "criar objetivos de poupanca");
        OrcamentoAnual orcamentoInterno = exigirOrcamentoValido(orcamento);
        exigirGestor(utilizadorAtual, orcamentoInterno.getAgregado(), "criar objetivos de poupanca");

        String descricaoLimpa = validarDescricao(descricao);
        BigDecimal valorValidado = validarValorAlvo(valorAlvo);
        LocalDate prazoValidado = validarPrazo(prazo);

        ObjetivoPoupanca candidato = new ObjetivoPoupanca(
                proximoIdObjetivo.getAndIncrement(),
                orcamentoInterno,
                descricaoLimpa,
                valorValidado,
                prazoValidado,
                true
        );
        objetivos.add(candidato);
        return copiarObjetivo(candidato, candidato.getId());
    }

    /**
     * Edita um objetivo (UC37). Só o Gestor pode editar; se mudar de orçamento, tem de ser
     * Gestor também do agregado de destino. Tudo é validado e construído antes de alterar
     * o armazenado, por isso uma edição rejeitada não deixa nada parcialmente alterado.
     */
    public synchronized void editar(
            Utilizador utilizadorAtual,
            ObjetivoPoupanca objetivo,
            OrcamentoAnual novoOrcamento,
            String novaDescricao,
            BigDecimal novoValorAlvo,
            LocalDate novoPrazo
    ) {
        validarSessaoUtilizador(utilizadorAtual, "editar objetivos de poupanca");
        int indice = indiceObjetivo(objetivo);
        ObjetivoPoupanca atual = objetivos.get(indice);

        OrcamentoAnual orcamentoAtual = exigirOrcamentoExistente(atual.getOrcamentoAnual());
        exigirGestor(utilizadorAtual, orcamentoAtual.getAgregado(), "editar objetivos de poupanca");

        OrcamentoAnual orcamentoDestino = exigirOrcamentoValido(novoOrcamento);
        if (!mesmoAgregado(orcamentoDestino.getAgregado(), orcamentoAtual.getAgregado())) {
            exigirGestor(utilizadorAtual, orcamentoDestino.getAgregado(), "mover objetivos para outro agregado");
        }

        String descricaoLimpa = validarDescricao(novaDescricao);
        BigDecimal valorValidado = validarValorAlvo(novoValorAlvo);
        LocalDate prazoValidado = validarPrazo(novoPrazo);

        ObjetivoPoupanca candidato = new ObjetivoPoupanca(
                atual.getId(),
                orcamentoDestino,
                descricaoLimpa,
                valorValidado,
                prazoValidado,
                atual.isAtivo()
        );
        objetivos.set(indice, candidato);
    }

    /** Ativa/desativa um objetivo (UC38). Só o Gestor. */
    public synchronized void alternarAtivo(Utilizador utilizadorAtual, ObjetivoPoupanca objetivo) {
        validarSessaoUtilizador(utilizadorAtual, "alterar o estado de objetivos de poupanca");
        int indice = indiceObjetivo(objetivo);
        ObjetivoPoupanca atual = objetivos.get(indice);

        OrcamentoAnual orcamento = exigirOrcamentoExistente(atual.getOrcamentoAnual());
        exigirGestor(utilizadorAtual, orcamento.getAgregado(), "alterar o estado de objetivos de poupanca");

        ObjetivoPoupanca candidato = new ObjetivoPoupanca(
                atual.getId(),
                orcamento,
                atual.getDescricao(),
                atual.getValorAlvo(),
                atual.getPrazo(),
                !atual.isAtivo()
        );
        objetivos.set(indice, candidato);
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
        if (utilizadorAtual.getId() == null) {
            throw new SecurityException("Sessao invalida: o utilizador nao tem identificador para " + acao + ".");
        }
    }

    // ------------------------------------------------------------------ autorização

    /** Gestor ativo do agregado (papel pelo nome do catálogo, sem IDs fixos). */
    private void exigirGestor(Utilizador utilizadorAtual, Agregado agregado, String acao) {
        validarSessaoUtilizador(utilizadorAtual, acao);
        Objects.requireNonNull(agregado, "O agregado e obrigatorio.");
        if (!agregado.isAtivo()) {
            throw new IllegalStateException("O agregado selecionado esta desativado.");
        }
        for (Participacao p : participacoes) {
            if (p.gestor()
                    && p.utilizadorId().equals(utilizadorAtual.getId())
                    && p.agregadoId().equals(agregado.getId())) {
                return;
            }
        }
        throw new SecurityException("Acesso negado: apenas o Gestor do agregado pode " + acao + ".");
    }

    private void validarParticipacaoPorId(Utilizador utilizadorAtual, Long agregadoId, String acao) {
        validarSessaoUtilizador(utilizadorAtual, acao);
        Objects.requireNonNull(agregadoId, "O identificador do agregado e obrigatorio.");
        for (Participacao p : participacoes) {
            if (p.agregadoAtivo()
                    && p.utilizadorId().equals(utilizadorAtual.getId())
                    && p.agregadoId().equals(agregadoId)) {
                return;
            }
        }
        throw new SecurityException(
                "Acesso negado: o utilizador nao tem participacao ativa no agregado " + agregadoId + " ao " + acao + "."
        );
    }

    private boolean temParticipacaoAtiva(Utilizador utilizador, Agregado agregado) {
        for (Participacao p : participacoes) {
            if (p.utilizadorId().equals(utilizador.getId()) && p.agregadoId().equals(agregado.getId())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Lê cada {@link Membro} uma única vez e guarda só os valores de que a autorização precisa.
     * Participações inativas (estado diferente de "Ativa" ou com data de saída) ficam de fora.
     */
    private static List<Participacao> fotografarParticipacoes(List<Membro> membros) {
        List<Participacao> resultado = new ArrayList<>();
        for (Membro membro : membros) {
            Objects.requireNonNull(membro, "Membro nulo na lista.");
            if (!membro.isAtivo()) {
                continue;
            }
            Utilizador utilizador = membro.getUtilizador();
            Agregado agregado = membro.getAgregado();
            if (utilizador == null || utilizador.getId() == null || agregado == null || agregado.getId() == null) {
                throw new IllegalArgumentException(
                        "As participacoes ativas tem de ter utilizador e agregado com identificador.");
            }
            resultado.add(new Participacao(
                    utilizador.getId(),
                    agregado.getId(),
                    agregado.isAtivo(),
                    isPapelGestor(membro.getPapelAgregado())));
        }
        return List.copyOf(resultado);
    }

    private static boolean isPapelGestor(PapelAgregado papel) {
        return papel != null && PapelAgregado.GESTOR.equalsIgnoreCase(papel.getDesignacao());
    }

    // ------------------------------------------------------------------ resolução interna

    private int indiceObjetivo(ObjetivoPoupanca objetivo) {
        if (objetivo == null || objetivo.getId() == null) {
            throw new IllegalArgumentException("Seleciona um objetivo na tabela.");
        }
        for (int i = 0; i < objetivos.size(); i++) {
            if (objetivos.get(i).getId().equals(objetivo.getId())) {
                return i;
            }
        }
        throw new IllegalArgumentException("Este objetivo de poupanca nao pertence a este servico.");
    }

    /** Devolve o orçamento INTERNO com este id (nunca a referência recebida de fora). */
    private OrcamentoAnual exigirOrcamentoExistente(OrcamentoAnual orcamento) {
        if (orcamento == null || orcamento.getId() == null) {
            throw new IllegalArgumentException("Seleciona um orcamento anual valido.");
        }
        for (OrcamentoAnual interno : orcamentos) {
            if (interno.getId().equals(orcamento.getId())) {
                return interno;
            }
        }
        throw new IllegalArgumentException("O orcamento anual indicado nao existe na fonte de dados.");
    }

    private OrcamentoAnual exigirOrcamentoValido(OrcamentoAnual orcamento) {
        OrcamentoAnual interno = exigirOrcamentoExistente(orcamento);
        if (!interno.isAtivo() || !interno.isEditavel()) {
            throw new IllegalStateException("O orcamento anual selecionado esta inativo ou fechado.");
        }
        if (!interno.getAgregado().isAtivo()) {
            throw new IllegalStateException("O agregado do orcamento anual selecionado esta desativado.");
        }
        return interno;
    }

    // ------------------------------------------------------------------ cópias defensivas

    private static OrcamentoAnual copiarOrcamento(OrcamentoAnual o) {
        if (o.getId() == null) {
            throw new IllegalArgumentException("Os orcamentos anuais tem de ter identificador.");
        }
        return new OrcamentoAnual(
                o.getId(),
                copiarAgregado(o.getAgregado()),
                o.getAno(),
                o.getDataConfirmacao(),
                o.getDataFecho(),
                o.isAtivo()
        );
    }

    private static Agregado copiarAgregado(Agregado a) {
        return new Agregado(a.getId(), a.getNome(), a.getDataCriacao(), a.isAtivo());
    }

    private static ObjetivoPoupanca copiarObjetivo(ObjetivoPoupanca o, Long id) {
        return new ObjetivoPoupanca(
                id,
                copiarOrcamento(o.getOrcamentoAnual()),
                o.getDescricao(),
                o.getValorAlvo(),
                o.getPrazo(),
                o.isAtivo()
        );
    }

    // ------------------------------------------------------------------ validação dos campos

    private static boolean mesmoAgregado(Agregado a, Agregado b) {
        return a == b || (a != null && a.equals(b));
    }

    private static String validarDescricao(String descricao) {
        if (descricao == null || descricao.isBlank()) {
            throw new IllegalArgumentException("A descricao do objetivo e obrigatoria.");
        }
        String limpa = descricao.trim();
        if (limpa.length() > DESCRICAO_MAX) {
            throw new IllegalArgumentException("A descricao nao pode ter mais de " + DESCRICAO_MAX + " caracteres.");
        }
        return limpa;
    }

    /** Positivo, no máximo 2 casas decimais e até DECIMAL(12,2). Recusa 1.001 em vez de arredondar. */
    private static BigDecimal validarValorAlvo(BigDecimal valor) {
        if (valor == null) {
            throw new IllegalArgumentException("O valor alvo e obrigatorio.");
        }
        BigDecimal normalizado;
        try {
            normalizado = valor.setScale(CASAS_DECIMAIS, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("O valor alvo so pode ter " + CASAS_DECIMAIS + " casas decimais.", e);
        }
        if (normalizado.signum() <= 0) {
            throw new IllegalArgumentException("O valor alvo tem de ser maior que zero.");
        }
        if (normalizado.compareTo(VALOR_MAXIMO) > 0) {
            throw new IllegalArgumentException("O valor alvo nao pode ser superior a " + VALOR_MAXIMO + ".");
        }
        return normalizado;
    }

    private static LocalDate validarPrazo(LocalDate prazo) {
        if (prazo == null) {
            throw new IllegalArgumentException("O prazo do objetivo e obrigatorio.");
        }
        return prazo;
    }
}