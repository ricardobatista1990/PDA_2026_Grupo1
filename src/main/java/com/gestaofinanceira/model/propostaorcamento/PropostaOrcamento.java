package com.gestaofinanceira.model.propostaorcamento;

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

import static com.gestaofinanceira.model.propostaorcamento.RegrasProposta.CASAS_DECIMAIS;
import static com.gestaofinanceira.model.propostaorcamento.RegrasProposta.CEM;
import static com.gestaofinanceira.model.propostaorcamento.RegrasProposta.contem;
import static com.gestaofinanceira.model.propostaorcamento.RegrasProposta.exigirLinhasDoOrcamento;
import static com.gestaofinanceira.model.propostaorcamento.RegrasProposta.exigirRubricaDeGastoAtiva;
import static com.gestaofinanceira.model.propostaorcamento.RegrasProposta.isGasto;
import static com.gestaofinanceira.model.propostaorcamento.RegrasProposta.mesmoAgregado;
import static com.gestaofinanceira.model.propostaorcamento.RegrasProposta.paraDuasCasas;
import static com.gestaofinanceira.model.propostaorcamento.RegrasProposta.procurarLinha;
import static com.gestaofinanceira.model.propostaorcamento.RegrasProposta.validarPercentagem;

/**
 * Gerar a proposta de orçamento anual (PK2, cartão D09, UC12), de três formas:
 * <ol>
 *   <li>{@link #gerarPropostaPeloAnoAnterior}: copia o orçamento do ano anterior;</li>
 *   <li>{@link #gerarPropostaPorPercentagem}: distribui X % do rendimento, em partes iguais,
 *       pelas categorias escolhidas (ou por todas);</li>
 *   <li>{@link #gerarPropostaPorRubrica}: o Gestor indica a percentagem de cada rubrica.</li>
 * </ol>
 *
 * <p>A proposta é feita pelo Gestor do agregado. A resposta dos membros (aceitar UC09 ou
 * rejeitar UC11) está em {@link RespostaProposta}.
 *
 * <p>O SQL não tem tabela de propostas (o cartão pede para não inventar persistência):
 * a "proposta" é o próprio {@link OrcamentoAnual} com as suas linhas.
 * Sem JDBC/MySQL nesta fase: o service recebe os objetos já carregados e devolve
 * os resultados; gravar fica para o repository.
 *
 * @author Ricardo Batista
 */
public final class PropostaOrcamento {

    /**
     * OPÇÃO 1 — Proposta a partir do orçamento do ano anterior.
     *
     * <p>Copia as linhas (rendimentos e gastos) do orçamento do ano anterior do mesmo agregado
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
     * categorias de gastos; se não escolher nenhuma, usa TODAS as rubricas de gasto ativas.
     * O valor é dividido em partes iguais pelas categorias, e os cêntimos que sobram vão para
     * as primeiras, para a soma dar exatamente o valor a distribuir.
     *
     * <p>Exemplo: rendimentos de 18 000 €/ano, distribuir 80 % = 14 400 € por 3 categorias
     * (Habitação, Supermercado, Lazer) → 4 800 € cada. O restante mantém-se no saldo do orçamento.
     *
     * @param orcamento              orçamento em preparação (rascunho, ativo e aberto)
     * @param linhasExistentes       linhas que o orçamento já tem (tem de incluir os RENDIMENTOS)
     * @param percentagemADistribuir parte do rendimento a distribuir (maior que 0, no máximo 100)
     * @param rubricasEscolhidas     categorias escolhidas; vazia ou null = todas
     * @param todasAsRubricas        catálogo de rubricas (usado quando não se escolhe nenhuma)
     * @return as novas linhas de gasto, ainda não gravadas, que o Gestor pode ajustar
     */
    public List<LinhaOrcamento> gerarPropostaPorPercentagem(OrcamentoAnual orcamento,
                                                            List<LinhaOrcamento> linhasExistentes,
                                                            BigDecimal percentagemADistribuir,
                                                            List<Rubrica> rubricasEscolhidas,
                                                            List<Rubrica> todasAsRubricas) {
        exigirOrcamentoEmPreparacao(orcamento, linhasExistentes);
        BigDecimal rendimentoAnual = exigirRendimento(linhasExistentes);
        BigDecimal percentagem = validarPercentagem(percentagemADistribuir, "A percentagem a distribuir");

        List<Rubrica> categorias = escolherCategorias(linhasExistentes, rubricasEscolhidas, todasAsRubricas);

        // A percentagem por categoria é indicativa. Arredondá-la antes de dividir os euros
        // faria a última categoria receber menos, sobretudo com rendimentos elevados.
        BigDecimal total = montanteADistribuir(rendimentoAnual, percentagem);
        List<BigDecimal> valores = repartirEmPartesIguais(total, categorias.size());
        List<BigDecimal> percentagens = repartirEmPartesIguais(percentagem, categorias.size());

        List<LinhaOrcamento> proposta = new ArrayList<>();
        for (int i = 0; i < categorias.size(); i++) {
            proposta.add(new LinhaOrcamento(orcamento, categorias.get(i), valores.get(i), percentagens.get(i)));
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
     * Supermercado 20 % → 3 600 €, Lazer 30 % → 5 400 €. O restante mantém-se no saldo do orçamento.
     *
     * @param percentagensPorRubrica rubrica de gasto → percentagem do rendimento (maior que 0)
     * @return as novas linhas de gasto, pela ordem do mapa recebido, ainda não gravadas
     */
    public List<LinhaOrcamento> gerarPropostaPorRubrica(OrcamentoAnual orcamento,
                                                        List<LinhaOrcamento> linhasExistentes,
                                                        BigDecimal percentagemADistribuir,
                                                        Map<Rubrica, BigDecimal> percentagensPorRubrica) {
        exigirOrcamentoEmPreparacao(orcamento, linhasExistentes);
        BigDecimal rendimentoAnual = exigirRendimento(linhasExistentes);
        BigDecimal aDistribuir = validarPercentagem(percentagemADistribuir, "A percentagem a distribuir");
        if (percentagensPorRubrica == null || percentagensPorRubrica.isEmpty()) {
            throw new IllegalArgumentException("Escolhe pelo menos uma categoria de gasto.");
        }

        // 1.º for: só verifica (nada é criado se houver um erro)
        List<Rubrica> rubricasVerificadas = new ArrayList<>();
        BigDecimal somaPercentagens = BigDecimal.ZERO;
        for (Map.Entry<Rubrica, BigDecimal> entrada : percentagensPorRubrica.entrySet()) {
            Rubrica rubrica = Objects.requireNonNull(entrada.getKey(), "A categoria é obrigatória.");
            exigirRubricaDeGastoAtiva(rubrica);
            if (procurarLinha(linhasExistentes, rubrica) != null) {
                throw new IllegalArgumentException("A categoria \"" + rubrica.getNome() + "\" já tem linha neste orçamento.");
            }
            if (contem(rubricasVerificadas, rubrica)) {
                throw new IllegalArgumentException("A mesma categoria foi indicada duas vezes.");
            }
            rubricasVerificadas.add(rubrica);
            somaPercentagens = somaPercentagens.add(
                    validarPercentagem(entrada.getValue(), "A percentagem de \"" + rubrica.getNome() + "\""));
        }
        if (somaPercentagens.compareTo(aDistribuir) > 0) {
            throw new IllegalArgumentException("A soma das percentagens (" + somaPercentagens
                    + " %) ultrapassa a percentagem a distribuir (" + aDistribuir + " %).");
        }

        // A diferença entre totais acumulados atribui cada cêntimo uma única vez.
        BigDecimal totalExato = BigDecimal.ZERO;
        BigDecimal totalAtribuido = BigDecimal.ZERO;
        List<LinhaOrcamento> proposta = new ArrayList<>();
        for (Map.Entry<Rubrica, BigDecimal> entrada : percentagensPorRubrica.entrySet()) {
            BigDecimal percentagem = paraDuasCasas(entrada.getValue(), "A percentagem");
            totalExato = totalExato.add(rendimentoAnual.multiply(percentagem).divide(CEM));
            BigDecimal novoTotal = totalExato.setScale(CASAS_DECIMAIS, RoundingMode.HALF_UP);
            BigDecimal valor = novoTotal.subtract(totalAtribuido);
            totalAtribuido = novoTotal;
            proposta.add(new LinhaOrcamento(orcamento, entrada.getKey(), valor, percentagem));
        }
        return List.copyOf(proposta);
    }

    // ---------------------------------------------------------------- ajudantes da geração

    /** O orçamento tem de estar em rascunho, ativo e aberto, e as linhas têm de ser dele. */
    private static void exigirOrcamentoEmPreparacao(OrcamentoAnual orcamento, List<LinhaOrcamento> linhasExistentes) {
        Objects.requireNonNull(orcamento, "O orçamento é obrigatório.");
        Objects.requireNonNull(linhasExistentes, "Indica as linhas do orçamento (pode ser uma lista vazia).");
        if (orcamento.isConfirmado() || !orcamento.isEditavel()) {
            throw new IllegalStateException("A proposta só pode ser gerada com o orçamento em preparação.");
        }
        exigirLinhasDoOrcamento(orcamento, linhasExistentes);
    }

    /** Soma dos rendimentos previstos; dá erro se ainda não houver nenhum. */
    private static BigDecimal exigirRendimento(List<LinhaOrcamento> linhas) {
        BigDecimal rendimentoAnual = calcularRendimentoAnual(linhas);
        if (rendimentoAnual.signum() <= 0) {
            throw new IllegalArgumentException("Indica primeiro os rendimentos orçamentados.");
        }
        return rendimentoAnual;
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

    /** As categorias escolhidas (validadas) ou, se não houver escolha, todas as de gasto ativas. */
    private static List<Rubrica> escolherCategorias(List<LinhaOrcamento> linhasExistentes,
                                                    List<Rubrica> rubricasEscolhidas,
                                                    List<Rubrica> todasAsRubricas) {
        List<Rubrica> categorias = new ArrayList<>();
        if (rubricasEscolhidas != null && !rubricasEscolhidas.isEmpty()) {
            for (Rubrica rubrica : rubricasEscolhidas) {
                Objects.requireNonNull(rubrica, "A categoria é obrigatória.");
                exigirRubricaDeGastoAtiva(rubrica);
                if (procurarLinha(linhasExistentes, rubrica) != null) {
                    throw new IllegalArgumentException("A categoria \"" + rubrica.getNome() + "\" já tem linha neste orçamento.");
                }
                if (contem(categorias, rubrica)) {
                    throw new IllegalArgumentException("A categoria \"" + rubrica.getNome() + "\" foi escolhida duas vezes.");
                }
                categorias.add(rubrica);
            }
        } else {
            Objects.requireNonNull(todasAsRubricas, "Indica o catálogo de categorias.");
            for (Rubrica rubrica : todasAsRubricas) {
                if (isGasto(rubrica) && rubrica.isAtivo()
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

    /** Converte a percentagem do rendimento anual em euros, arredondando o total uma única vez. */
    public static BigDecimal montanteADistribuir(BigDecimal rendimentoAnual, BigDecimal percentagem) {
        return rendimentoAnual.multiply(percentagem).divide(CEM, CASAS_DECIMAIS, RoundingMode.HALF_UP);
    }

    /** Divide em partes iguais; os cêntimos que sobram vão para as primeiras partes. */
    private static List<BigDecimal> repartirEmPartesIguais(BigDecimal total, int partes) {
        BigDecimal numeroDePartes = BigDecimal.valueOf(partes);
        BigDecimal base = total.divide(numeroDePartes, CASAS_DECIMAIS, RoundingMode.DOWN);
        int centimosQueSobram = total.subtract(base.multiply(numeroDePartes)).movePointRight(CASAS_DECIMAIS).intValueExact();
        List<BigDecimal> valores = new ArrayList<>();
        for (int i = 0; i < partes; i++) {
            valores.add(i < centimosQueSobram ? base.add(new BigDecimal("0.01")) : base);
        }
        return valores;
    }
}
