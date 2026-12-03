package com.gestaofinanceira.service.propostaorcamento;

import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Propostas de orçamento anual (PK2, cartão D09, UC09 a UC12).
 *
 * <ul>
 *   <li><b>UC12 Gerar proposta</b>, de três formas:
 *     <ol>
 *       <li>{@link #gerarPropostaPeloAnoAnterior}: copia o orçamento do ano anterior;</li>
 *       <li>{@link #gerarPropostaPorPercentagem}: distribui X % do rendimento, em partes iguais,
 *           pelas categorias escolhidas (ou por todas);</li>
 *       <li>{@link #gerarPropostaPorRubrica}: o Gestor indica a percentagem de cada rubrica.</li>
 *     </ol></li>
 *   <li><b>UC09 Aceitar proposta</b> ({@link #aceitarProposta}): PENDENTE → ACEITE.</li>
 *   <li><b>UC10 Sugerir alterações</b> ({@link #sugerirAlteracoes}): a proposta continua PENDENTE;
 *       as sugestões NÃO são guardadas. O envio ao Gestor é feito pelas notificações (D11).</li>
 *   <li><b>UC11 Eliminar proposta</b> ({@link #rejeitarProposta}): PENDENTE → REJEITADA.</li>
 * </ul>
 *
 * <p>O SQL não tem tabela de propostas (o cartão pede para não inventar persistência):
 * a "proposta" é o próprio {@link OrcamentoAnual} com as suas linhas; a decisão do membro
 * é a mudança do estado de participação (tabela estado_participacao).
 *
 * <p>Sem JDBC/MySQL nesta fase: o service recebe os objetos já carregados e devolve
 * os resultados; gravar fica para o repository.
 *
 * <p>O estado da proposta ({@link EstadoProposta}) não tem coluna própria: corresponde ao
 * estado de participação do membro (Pendente / Ativa / …), por isso cada valor sabe qual é
 * a designação correspondente na tabela estado_participacao.
 *
 * @author Ricardo Batista
 */
public final class PropostaOrcamento {

    /**
     * Estado da proposta de orçamento para um membro.
     *
     * <p>Não é guardado numa tabela própria (o SQL não tem tabela de propostas): cada estado
     * corresponde a uma designação da tabela estado_participacao do membro.
     * REJEITADA → "Saiu" é provisório: o relatório diz "termina como recusada", mas o SQL só
     * tem Pendente/Ativa/Saiu/Removido. A CONFIRMAR COM O GRUPO (ou acrescentar "Recusado").
     */
    public enum EstadoProposta {
        PENDENTE("Pendente"),
        ACEITE("Ativa"),
        REJEITADA("Saiu");

        private final String estadoParticipacao;

        EstadoProposta(String estadoParticipacao) {
            this.estadoParticipacao = estadoParticipacao;
        }

        /** Designação a gravar no estado de participação do membro. */
        public String getEstadoParticipacao() {
            return estadoParticipacao;
        }

        /** Estado da proposta a partir da designação do estado de participação do membro. */
        public static EstadoProposta doEstadoParticipacao(String designacao) {
            for (EstadoProposta estado : values()) {
                if (estado.estadoParticipacao.equals(designacao)) {
                    return estado;
                }
            }
            throw new IllegalArgumentException("O estado de participação \"" + designacao
                    + "\" não corresponde a uma resposta à proposta.");
        }
    }

    private static final BigDecimal CEM = new BigDecimal("100");
    private static final int CASAS_DECIMAIS = 2;

    // =====================================================================================
    // UC12 — Gerar proposta de orçamento anual (3 opções)
    // =====================================================================================

    /**
     * OPÇÃO 1 — Proposta a partir do orçamento do ano anterior.
     *
     * <p>Copia as linhas (rendimentos e despesas) do orçamento do ano anterior do mesmo agregado
     * para o orçamento novo, com os mesmos valores anuais. Ficam de fora as rubricas entretanto
     * desativadas (RN-12) e as que o orçamento novo já tem.
     *
     * @param orcamentoNovo      orçamento em preparação (rascunho, ativo e aberto)
     * @param linhasExistentes   linhas que o orçamento novo já tem (pode ser uma lista vazia)
     * @param linhasAnoAnterior  linhas do orçamento do ano anterior do mesmo agregado
     * @return as novas linhas, ainda não gravadas, que o Gestor pode ajustar
     */
    public List<LinhaOrcamento> gerarPropostaPeloAnoAnterior(OrcamentoAnual orcamentoNovo,
                                                             List<LinhaOrcamento> linhasExistentes,
                                                             List<LinhaOrcamento> linhasAnoAnterior) {
        exigirOrcamentoEmPreparacao(orcamentoNovo, linhasExistentes);
        if (linhasAnoAnterior == null || linhasAnoAnterior.isEmpty()) {
            throw new IllegalArgumentException("Não existe orçamento do ano anterior para usar como base.");
        }

        List<LinhaOrcamento> proposta = new ArrayList<>();
        for (LinhaOrcamento antiga : linhasAnoAnterior) {
            OrcamentoAnual orcamentoAntigo = antiga.getOrcamentoAnual();
            if (orcamentoAntigo.getAno() != orcamentoNovo.getAno() - 1
                    || !mesmoAgregado(orcamentoAntigo, orcamentoNovo)) {
                throw new IllegalArgumentException("As linhas indicadas não são do ano anterior deste agregado.");
            }
            Rubrica rubrica = antiga.getRubrica();
            if (rubrica.isAtivo() && procurarLinha(linhasExistentes, rubrica) == null
                    && procurarLinha(proposta, rubrica) == null) {
                proposta.add(new LinhaOrcamento(orcamentoNovo, rubrica,
                        antiga.getValorPrevisto(), antiga.getPercentagemRendimento()));
            }
        }
        if (proposta.isEmpty()) {
            throw new IllegalArgumentException("Não há linhas do ano anterior que possam ser copiadas.");
        }
        return List.copyOf(proposta);
    }

    /**
     * OPÇÃO 2 — Proposta por percentagem do rendimento, em partes iguais.
     *
     * <p>O utilizador indica que parte do rendimento quer distribuir (ex.: 80 %) e escolhe as
     * categorias de gastos; se não escolher nenhuma, usa TODAS as rubricas de despesa ativas.
     * O valor é dividido em partes iguais pelas categorias, e os cêntimos que sobram vão para
     * as primeiras, para a soma dar exatamente o valor a distribuir.
     *
     * <p>Exemplo: rendimentos de 18 000 €/ano, distribuir 80 % = 14 400 € por 3 categorias
     * (Habitação, Supermercado, Lazer) → 4 800 € cada. Os outros 20 % ficam para poupança.
     *
     * @param orcamento              orçamento em preparação (rascunho, ativo e aberto)
     * @param linhasExistentes       linhas que o orçamento já tem (tem de incluir os RENDIMENTOS)
     * @param percentagemADistribuir parte do rendimento a distribuir (maior que 0, no máximo 100)
     * @param rubricasEscolhidas     categorias escolhidas; vazia ou null = todas
     * @param todasAsRubricas        catálogo de rubricas (usado quando não se escolhe nenhuma)
     * @return as novas linhas de despesa, ainda não gravadas, que o Gestor pode ajustar
     */
    public List<LinhaOrcamento> gerarPropostaPorPercentagem(OrcamentoAnual orcamento,
                                                            List<LinhaOrcamento> linhasExistentes,
                                                            BigDecimal percentagemADistribuir,
                                                            List<Rubrica> rubricasEscolhidas,
                                                            List<Rubrica> todasAsRubricas) {
        exigirOrcamentoEmPreparacao(orcamento, linhasExistentes);

        BigDecimal rendimentoAnual = calcularRendimentoAnual(linhasExistentes);
        if (rendimentoAnual.signum() <= 0) {
            throw new IllegalArgumentException("Indica primeiro os rendimentos previstos (rubricas de Rendimento).");
        }
        BigDecimal percentagem = validarPercentagem(percentagemADistribuir, "A percentagem a distribuir");

        List<Rubrica> categorias = escolherCategorias(linhasExistentes, rubricasEscolhidas, todasAsRubricas);

        BigDecimal totalADistribuir = rendimentoAnual.multiply(percentagem)
                .divide(CEM, CASAS_DECIMAIS, RoundingMode.HALF_UP);
        List<BigDecimal> valores = repartirEmPartesIguais(totalADistribuir, categorias.size());
        BigDecimal percentagemPorCategoria = percentagem
                .divide(BigDecimal.valueOf(categorias.size()), CASAS_DECIMAIS, RoundingMode.HALF_UP);

        List<LinhaOrcamento> proposta = new ArrayList<>();
        for (int i = 0; i < categorias.size(); i++) {
            proposta.add(new LinhaOrcamento(orcamento, categorias.get(i), valores.get(i), percentagemPorCategoria));
        }
        return List.copyOf(proposta);
    }

    /**
     * OPÇÃO 3 — Proposta com a percentagem de cada rubrica (como no relatório v15, UC12).
     *
     * <p>O Gestor indica a percentagem do rendimento a distribuir e a percentagem de cada rubrica;
     * a soma das percentagens das rubricas não pode ultrapassar a percentagem a distribuir.
     *
     * <p>Exemplo: rendimentos de 18 000 €/ano, distribuir 80 %: Habitação 30 % → 5 400 €,
     * Supermercado 20 % → 3 600 €, Lazer 30 % → 5 400 €. Os outros 20 % ficam para poupança.
     *
     * @param percentagensPorRubrica rubrica de despesa → percentagem do rendimento (maior que 0)
     * @return as novas linhas de despesa, pela ordem do mapa recebido, ainda não gravadas
     */
    public List<LinhaOrcamento> gerarPropostaPorRubrica(OrcamentoAnual orcamento,
                                                        List<LinhaOrcamento> linhasExistentes,
                                                        BigDecimal percentagemADistribuir,
                                                        Map<Rubrica, BigDecimal> percentagensPorRubrica) {
        exigirOrcamentoEmPreparacao(orcamento, linhasExistentes);

        BigDecimal rendimentoAnual = calcularRendimentoAnual(linhasExistentes);
        if (rendimentoAnual.signum() <= 0) {
            throw new IllegalArgumentException("Indica primeiro os rendimentos previstos (rubricas de Rendimento).");
        }
        BigDecimal aDistribuir = validarPercentagem(percentagemADistribuir, "A percentagem a distribuir");
        if (percentagensPorRubrica == null || percentagensPorRubrica.isEmpty()) {
            throw new IllegalArgumentException("Escolhe pelo menos uma rubrica de despesa.");
        }

        BigDecimal somaPercentagens = BigDecimal.ZERO;
        for (Map.Entry<Rubrica, BigDecimal> entrada : percentagensPorRubrica.entrySet()) {
            Rubrica rubrica = Objects.requireNonNull(entrada.getKey(), "A rubrica é obrigatória.");
            exigirRubricaDeDespesaAtiva(rubrica);
            if (procurarLinha(linhasExistentes, rubrica) != null) {
                throw new IllegalArgumentException("A rubrica \"" + rubrica.getNome() + "\" já tem linha neste orçamento.");
            }
            somaPercentagens = somaPercentagens.add(
                    validarPercentagem(entrada.getValue(), "A percentagem de \"" + rubrica.getNome() + "\""));
        }
        if (somaPercentagens.compareTo(aDistribuir) > 0) {
            throw new IllegalArgumentException("A soma das percentagens (" + somaPercentagens
                    + " %) ultrapassa a percentagem a distribuir (" + aDistribuir + " %).");
        }

        List<LinhaOrcamento> proposta = new ArrayList<>();
        for (Map.Entry<Rubrica, BigDecimal> entrada : percentagensPorRubrica.entrySet()) {
            BigDecimal percentagem = paraDuasCasas(entrada.getValue(), "A percentagem");
            BigDecimal valor = rendimentoAnual.multiply(percentagem).divide(CEM, CASAS_DECIMAIS, RoundingMode.HALF_UP);
            proposta.add(new LinhaOrcamento(orcamento, entrada.getKey(), valor, percentagem));
        }
        return List.copyOf(proposta);
    }

    /** As categorias escolhidas (validadas) ou, se não houver escolha, todas as de despesa ativas. */
    private static List<Rubrica> escolherCategorias(List<LinhaOrcamento> linhasExistentes,
                                                    List<Rubrica> rubricasEscolhidas,
                                                    List<Rubrica> todasAsRubricas) {
        List<Rubrica> categorias = new ArrayList<>();
        if (rubricasEscolhidas != null && !rubricasEscolhidas.isEmpty()) {
            for (Rubrica rubrica : rubricasEscolhidas) {
                Objects.requireNonNull(rubrica, "A rubrica é obrigatória.");
                exigirRubricaDeDespesaAtiva(rubrica);
                if (procurarLinha(linhasExistentes, rubrica) != null) {
                    throw new IllegalArgumentException("A rubrica \"" + rubrica.getNome() + "\" já tem linha neste orçamento.");
                }
                if (contem(categorias, rubrica)) {
                    throw new IllegalArgumentException("A rubrica \"" + rubrica.getNome() + "\" foi escolhida duas vezes.");
                }
                categorias.add(rubrica);
            }
        } else {
            Objects.requireNonNull(todasAsRubricas, "Indica o catálogo de rubricas.");
            for (Rubrica rubrica : todasAsRubricas) {
                if (isDespesa(rubrica) && rubrica.isAtivo()
                        && procurarLinha(linhasExistentes, rubrica) == null && !contem(categorias, rubrica)) {
                    categorias.add(rubrica);
                }
            }
        }
        if (categorias.isEmpty()) {
            throw new IllegalArgumentException("Não há categorias de gastos disponíveis para distribuir.");
        }
        return categorias;
    }

    /** Divide em partes iguais; os cêntimos que sobram vão para as primeiras partes. */
    private static List<BigDecimal> repartirEmPartesIguais(BigDecimal total, int partes) {
        BigDecimal n = BigDecimal.valueOf(partes);
        BigDecimal base = total.divide(n, CASAS_DECIMAIS, RoundingMode.DOWN);
        int centimosQueSobram = total.subtract(base.multiply(n)).movePointRight(CASAS_DECIMAIS).intValueExact();
        List<BigDecimal> valores = new ArrayList<>();
        for (int i = 0; i < partes; i++) {
            valores.add(i < centimosQueSobram ? base.add(new BigDecimal("0.01")) : base);
        }
        return valores;
    }

    /** Soma dos valores anuais das linhas cujas rubricas são do tipo Rendimento. */
    private static BigDecimal calcularRendimentoAnual(List<LinhaOrcamento> linhas) {
        BigDecimal total = BigDecimal.ZERO.setScale(CASAS_DECIMAIS);
        for (LinhaOrcamento linha : linhas) {
            if (TipoRubrica.RENDIMENTO.equals(linha.getRubrica().getTipoRubrica().getDesignacao())) {
                total = total.add(linha.getValorPrevisto());
            }
        }
        return total;
    }

    private static void exigirOrcamentoEmPreparacao(OrcamentoAnual orcamento, List<LinhaOrcamento> linhasExistentes) {
        Objects.requireNonNull(orcamento, "O orçamento é obrigatório.");
        Objects.requireNonNull(linhasExistentes, "Indica as linhas do orçamento (pode ser uma lista vazia).");
        if (orcamento.isConfirmado() || !orcamento.isEditavel()) {
            throw new IllegalStateException("A proposta só pode ser gerada com o orçamento em preparação.");
        }
        exigirLinhasDoOrcamento(orcamento, linhasExistentes);
    }

    private static boolean mesmoAgregado(OrcamentoAnual a, OrcamentoAnual b) {
        return a.getAgregado() == b.getAgregado()
                || (a.getAgregado().getId() != null && a.getAgregado().getId().equals(b.getAgregado().getId()));
    }

    private static boolean contem(List<Rubrica> rubricas, Rubrica rubrica) {
        for (Rubrica r : rubricas) {
            if (r == rubrica || r.getId() == rubrica.getId()) {
                return true;
            }
        }
        return false;
    }

    // =====================================================================================
    // UC09 — Aceitar proposta   |   UC11 — Eliminar (rejeitar) proposta
    // =====================================================================================

    /**
     * UC09: o membro aceita o orçamento confirmado pelo Gestor e entra no agregado.
     *
     * @param estadoAtual estado atual da proposta para este membro (tem de ser PENDENTE)
     * @return ACEITE (gravar no membro: {@code ACEITE.getEstadoParticipacao()} = "Ativa")
     */
    public EstadoProposta aceitarProposta(OrcamentoAnual orcamento, EstadoProposta estadoAtual) {
        exigirRespostaPossivel(orcamento, estadoAtual);
        return EstadoProposta.ACEITE;
    }

    /**
     * UC11: o membro elimina a proposta sem a aceitar; não entra no agregado e o Gestor
     * deve ser avisado (a notificação é do D11).
     *
     * @param estadoAtual estado atual da proposta para este membro (tem de ser PENDENTE)
     * @return REJEITADA
     */
    public EstadoProposta rejeitarProposta(OrcamentoAnual orcamento, EstadoProposta estadoAtual) {
        exigirRespostaPossivel(orcamento, estadoAtual);
        return EstadoProposta.REJEITADA;
    }

    // =====================================================================================
    // UC10 — Sugerir alterações à proposta
    // =====================================================================================

    /** Uma sugestão de valor anual para uma rubrica. Não é guardada na base de dados. */
    public record SugestaoAlteracao(Rubrica rubrica, BigDecimal valorAtual, BigDecimal valorSugerido) {
        public SugestaoAlteracao {
            Objects.requireNonNull(rubrica);
            Objects.requireNonNull(valorAtual);
            Objects.requireNonNull(valorSugerido);
        }

        /** Positivo = o membro quer mais dinheiro nesta rubrica; negativo = menos. */
        public BigDecimal diferenca() {
            return valorSugerido.subtract(valorAtual);
        }
    }

    /**
     * UC10: valida as sugestões do membro e devolve-as prontas a enviar ao Gestor.
     * A proposta continua PENDENTE: o membro ainda tem de aceitar ou rejeitar.
     * As sugestões iguais ao valor atual são ignoradas. O Gestor decide depois se as integra,
     * editando o orçamento (UC15).
     *
     * @param linhas           linhas do orçamento recebido
     * @param valoresSugeridos rubrica → novo valor ANUAL sugerido (≥ 0, 2 casas decimais)
     */
    public List<SugestaoAlteracao> sugerirAlteracoes(OrcamentoAnual orcamento, EstadoProposta estadoAtual,
                                                     List<LinhaOrcamento> linhas,
                                                     Map<Rubrica, BigDecimal> valoresSugeridos) {
        exigirRespostaPossivel(orcamento, estadoAtual);
        Objects.requireNonNull(linhas, "Indica as linhas do orçamento.");
        exigirLinhasDoOrcamento(orcamento, linhas);
        if (valoresSugeridos == null || valoresSugeridos.isEmpty()) {
            throw new IllegalArgumentException("Indica pelo menos uma sugestão.");
        }

        List<SugestaoAlteracao> sugestoes = new ArrayList<>();
        for (Map.Entry<Rubrica, BigDecimal> entrada : valoresSugeridos.entrySet()) {
            Rubrica rubrica = Objects.requireNonNull(entrada.getKey(), "A rubrica é obrigatória.");
            LinhaOrcamento linha = procurarLinha(linhas, rubrica);
            if (linha == null) {
                throw new IllegalArgumentException("A rubrica \"" + rubrica.getNome() + "\" não faz parte deste orçamento.");
            }
            BigDecimal sugerido = validarValor(entrada.getValue(), rubrica.getNome());
            if (sugerido.compareTo(linha.getValorPrevisto()) != 0) {
                sugestoes.add(new SugestaoAlteracao(rubrica, linha.getValorPrevisto(), sugerido));
            }
        }
        if (sugestoes.isEmpty()) {
            throw new IllegalArgumentException("Os valores sugeridos são iguais aos do orçamento.");
        }
        return List.copyOf(sugestoes);
    }

    // =====================================================================================
    // Regras partilhadas
    // =====================================================================================

    /** Só se responde a uma proposta PENDENTE, e só se o orçamento está confirmado, ativo e aberto. */
    private static void exigirRespostaPossivel(OrcamentoAnual orcamento, EstadoProposta estadoAtual) {
        Objects.requireNonNull(orcamento, "O orçamento é obrigatório.");
        if (estadoAtual != EstadoProposta.PENDENTE) {
            throw new IllegalStateException("Esta proposta já foi respondida (" + estadoAtual + ").");
        }
        if (!orcamento.isConfirmado()) {
            throw new IllegalStateException("O orçamento ainda não foi confirmado pelo Gestor.");
        }
        if (!orcamento.isEditavel()) {
            throw new IllegalStateException("O orçamento está fechado ou desativado.");
        }
    }

    private static void exigirLinhasDoOrcamento(OrcamentoAnual orcamento, List<LinhaOrcamento> linhas) {
        for (LinhaOrcamento linha : linhas) {
            if (linha.getOrcamentoAnual() != orcamento && !mesmoId(linha.getOrcamentoAnual(), orcamento)) {
                throw new IllegalArgumentException("Há linhas que não pertencem a este orçamento.");
            }
        }
    }

    private static boolean mesmoId(OrcamentoAnual a, OrcamentoAnual b) {
        return a.getId() != null && a.getId().equals(b.getId());
    }

    /** Procura a linha da rubrica (pelo objeto ou, se já gravada, pelo id). */
    private static LinhaOrcamento procurarLinha(List<LinhaOrcamento> linhas, Rubrica rubrica) {
        for (LinhaOrcamento linha : linhas) {
            if (linha.getRubrica() == rubrica || linha.getRubrica().getId() == rubrica.getId()) {
                return linha;
            }
        }
        return null;
    }

    private static boolean isDespesa(Rubrica rubrica) {
        return TipoRubrica.DESPESA.equals(rubrica.getTipoRubrica().getDesignacao());
    }

    private static void exigirRubricaDeDespesaAtiva(Rubrica rubrica) {
        if (!isDespesa(rubrica)) {
            throw new IllegalArgumentException("A rubrica \"" + rubrica.getNome() + "\" não é de despesa.");
        }
        if (!rubrica.isAtivo()) {
            throw new IllegalArgumentException("A rubrica \"" + rubrica.getNome() + "\" está desativada.");
        }
    }

    /** Percentagem maior que 0, no máximo 100, com até 2 casas decimais. */
    private static BigDecimal validarPercentagem(BigDecimal percentagem, String campo) {
        Objects.requireNonNull(percentagem, campo + " é obrigatória.");
        BigDecimal p = paraDuasCasas(percentagem, campo);
        if (p.signum() <= 0 || p.compareTo(CEM) > 0) {
            throw new IllegalArgumentException(campo + " deve ser maior que 0 e no máximo 100.");
        }
        return p;
    }

    private static BigDecimal validarValor(BigDecimal valor, String nomeRubrica) {
        Objects.requireNonNull(valor, "Indica o valor sugerido para \"" + nomeRubrica + "\".");
        BigDecimal v = paraDuasCasas(valor, "O valor sugerido para \"" + nomeRubrica + "\"");
        if (v.signum() < 0 || v.compareTo(LinhaOrcamento.VALOR_MAXIMO) > 0) {
            throw new IllegalArgumentException("O valor sugerido para \"" + nomeRubrica + "\" é inválido.");
        }
        return v;
    }

    private static BigDecimal paraDuasCasas(BigDecimal valor, String campo) {
        try {
            return valor.setScale(CASAS_DECIMAIS, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(campo + " só pode ter 2 casas decimais.", e);
        }
    }
}
