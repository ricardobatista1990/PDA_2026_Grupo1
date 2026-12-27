package com.gestaofinanceira.controller.alertas;

import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

/**
 * Semáforo e alertas das rubricas (cartão D14, UC20, RF-VAL-01, RF-VAL-06, RN-05).
 *
 * <p>Tal como os outros serviços do grupo, não grava nada: recebe as listas já
 * carregadas e devolve o resultado. O alerta não fica guardado (UC20).</p>
 *
 * <p>Limiares (M19): a {@link ConfiguracaoAlertas} pertence ao {@link Membro}. Se o
 * membro ainda não tem configuração (multiplicidade 0..1), usam-se os valores por
 * omissão, 80% e 100%.</p>
 *
 * <p>Regra das cores (v15, tabela 16, AUTO-02: alerta ao <b>atingir</b> 80% e 100%):
 * verde abaixo do aviso; laranja ao atingir o aviso (≥) e abaixo do excesso;
 * vermelho ao atingir o excesso (≥).</p>
 *
 * <p><b>Precisão:</b> a comparação com os limiares é feita com os valores exatos
 * (gasto × 100 ≥ limiar × orçamentado), sem dividir nem arredondar. A taxa com 2 casas
 * ({@link #taxaExecucao}) serve só para mostrar ao utilizador.</p>
 *
 * @author Ricardo Batista
 */
public class AlertaService {

    private static final BigDecimal CEM = new BigDecimal("100");

    // ------------------------------------------------------------------ limiares (M19)

    /**
     * Devolve a configuração ativa do membro. Se não houver, devolve uma nova com 80/100
     * (não gravada: quem quiser guardá-la chama o DAO).
     */
    public ConfiguracaoAlertas configuracaoDoMembro(Membro membro, List<ConfiguracaoAlertas> configuracoes) {
        if (membro == null) {
            throw new IllegalArgumentException("O membro é obrigatório.");
        }
        if (configuracoes != null) {
            for (ConfiguracaoAlertas configuracao : configuracoes) {
                if (configuracao != null && configuracao.isAtivo() && mesmo(configuracao.getMembro(), membro)) {
                    return configuracao;
                }
            }
        }
        return new ConfiguracaoAlertas(membro);
    }

    // ------------------------------------------------------------------ contas

    /**
     * Valor orçamentado da rubrica num mês (linha anual repartida pelos 12 meses).
     *
     * @return o valor do mês, ou {@code null} se a rubrica não tem orçamento nesse ano
     */
    public BigDecimal orcamentadoDoMes(Agregado agregado, Rubrica rubrica, YearMonth mes, List<LinhaOrcamento> linhas) {
        exigir(agregado, rubrica, mes);
        if (linhas == null) {
            return null;
        }
        for (LinhaOrcamento linha : linhas) {
            if (linha != null
                    && linha.getOrcamentoAnual().isAtivo()
                    && linha.getOrcamentoAnual().getAno() == mes.getYear()
                    && mesmo(linha.getOrcamentoAnual().getAgregado(), agregado)
                    && mesmo(linha.getRubrica(), rubrica)) {
                return linha.getValorDoMes(mes.getMonthValue());
            }
        }
        return null;
    }

    /**
     * Total gasto na rubrica num mês: só movimentos ativos e visíveis (RN-13), do agregado,
     * contados pela data do documento (ótica económica, RN-03).
     */
    public BigDecimal gastoDoMes(Agregado agregado, Rubrica rubrica, YearMonth mes, List<Movimento> movimentos) {
        exigir(agregado, rubrica, mes);
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        if (movimentos == null) {
            return total;
        }
        for (Movimento movimento : movimentos) {
            if (conta(movimento, agregado, rubrica, mes)) {
                total = total.add(movimento.getValor());
            }
        }
        return total;
    }

    /**
     * Taxa de execução em percentagem, com 2 casas: gasto ÷ orçamentado × 100.
     * <b>Só para mostrar</b>: para decidir a cor usar {@link #corDoGasto}, que não arredonda.
     */
    public BigDecimal taxaExecucao(BigDecimal gasto, BigDecimal orcamentado) {
        if (gasto == null || orcamentado == null) {
            throw new IllegalArgumentException("O gasto e o orçamentado são obrigatórios.");
        }
        if (orcamentado.signum() <= 0) {
            throw new IllegalArgumentException("Sem orçamento não há taxa de execução.");
        }
        return gasto.multiply(CEM).divide(orcamentado, 2, RoundingMode.HALF_UP);
    }

    /**
     * Cor do semáforo para uma taxa de execução <b>exata</b> (não arredondada), com os
     * limiares do membro: verde &lt; aviso ≤ laranja &lt; excesso ≤ vermelho.
     */
    public CorSemaforo cor(BigDecimal taxaExecucao, ConfiguracaoAlertas configuracao) {
        if (taxaExecucao == null || configuracao == null) {
            throw new IllegalArgumentException("A taxa de execução e a configuração são obrigatórias.");
        }
        if (taxaExecucao.compareTo(BigDecimal.valueOf(configuracao.getLimiarExcesso())) >= 0) {
            return CorSemaforo.VERMELHO;
        }
        if (taxaExecucao.compareTo(BigDecimal.valueOf(configuracao.getLimiarAviso())) >= 0) {
            return CorSemaforo.LARANJA;
        }
        return CorSemaforo.VERDE;
    }

    /**
     * Cor do semáforo a partir do gasto e do orçamentado, <b>sem arredondar</b>.
     * Ex.: orçamentado 10 000,00 €, gasto 10 000,01 € e excesso 100% → VERMELHO
     * (a taxa arredondada seria 100,00%, mas o gasto já passou o limite).
     */
    public CorSemaforo corDoGasto(BigDecimal gasto, BigDecimal orcamentado, ConfiguracaoAlertas configuracao) {
        if (gasto == null || orcamentado == null || configuracao == null) {
            throw new IllegalArgumentException("O gasto, o orçamentado e a configuração são obrigatórios.");
        }
        if (orcamentado.signum() <= 0) {
            throw new IllegalArgumentException("Sem orçamento não há semáforo.");
        }
        if (atingiu(gasto, orcamentado, configuracao.getLimiarExcesso())) {
            return CorSemaforo.VERMELHO;
        }
        if (atingiu(gasto, orcamentado, configuracao.getLimiarAviso())) {
            return CorSemaforo.LARANJA;
        }
        return CorSemaforo.VERDE;
    }

    /**
     * Cor do semáforo de uma rubrica num mês (para o dashboard).
     *
     * @return a cor, ou {@code null} se a rubrica não tem orçamento nesse mês
     */
    public CorSemaforo semaforoDaRubrica(Agregado agregado, Rubrica rubrica, YearMonth mes,
            List<Movimento> movimentos, List<LinhaOrcamento> linhas, ConfiguracaoAlertas configuracao) {
        BigDecimal orcamentado = orcamentadoDoMes(agregado, rubrica, mes, linhas);
        if (!temOrcamento(orcamentado)) {
            return null;
        }
        return corDoGasto(gastoDoMes(agregado, rubrica, mes, movimentos), orcamentado, configuracao);
    }

    // ------------------------------------------------------------------ UC20 · ao gravar um movimento

    /**
     * Verifica se o movimento acabado de gravar gera um alerta (UC20).
     *
     * <ul>
     *   <li>Só os gastos contam para o semáforo. Rendimentos nunca geram alerta.</li>
     *   <li>Rubrica sem orçamento nesse mês: alerta SEM_ORCAMENTO (RF-VAL-06).</li>
     *   <li>Só há alerta quando o semáforo <b>muda para pior</b>: ao atingir o aviso
     *       (laranja, AVISO) ou o excesso (vermelho, EXCESSO). Se já estava vermelho, não repete o alerta.</li>
     * </ul>
     *
     * @param novo        o movimento que se está a gravar
     * @param movimentos  os movimentos já gravados (pode conter ou não o novo)
     * @param linhas      as linhas do orçamento do agregado
     * @param configuracao os limiares do membro (ver {@link #configuracaoDoMembro})
     * @return o alerta, ou vazio se não há nada a avisar
     */
    public Optional<Alerta> avaliarMovimento(Movimento novo, List<Movimento> movimentos,
            List<LinhaOrcamento> linhas, ConfiguracaoAlertas configuracao) {
        if (novo == null) {
            throw new IllegalArgumentException("O movimento é obrigatório.");
        }
        if (configuracao == null) {
            throw new IllegalArgumentException("A configuração dos alertas é obrigatória.");
        }
        if (!Boolean.TRUE.equals(novo.isAtivo()) || !Boolean.TRUE.equals(novo.isVisivel())
                || isRendimento(novo.getRubrica())) {
            return Optional.empty();
        }
        Agregado agregado = novo.getAgregado();
        Rubrica rubrica = novo.getRubrica();
        YearMonth mes = YearMonth.from(novo.getDataDocumento());

        BigDecimal antes = gastoDoMes(agregado, rubrica, mes, semONovo(novo, movimentos));
        BigDecimal depois = antes.add(novo.getValor());
        BigDecimal orcamentado = orcamentadoDoMes(agregado, rubrica, mes, linhas);

        if (!temOrcamento(orcamentado)) {
            return Optional.of(new Alerta(Alerta.Tipo.SEM_ORCAMENTO, rubrica, mes,
                    BigDecimal.ZERO.setScale(2), depois, null, null));
        }
        CorSemaforo corAntes = corDoGasto(antes, orcamentado, configuracao);
        CorSemaforo corDepois = corDoGasto(depois, orcamentado, configuracao);
        BigDecimal taxaDepois = taxaExecucao(depois, orcamentado);   // só para a mensagem

        if (!corDepois.piorQue(corAntes)) {
            return Optional.empty();
        }
        Alerta.Tipo tipo = corDepois == CorSemaforo.VERMELHO ? Alerta.Tipo.EXCESSO : Alerta.Tipo.AVISO;
        return Optional.of(new Alerta(tipo, rubrica, mes, orcamentado, depois, taxaDepois, corDepois));
    }

    // ------------------------------------------------------------------ auxiliares (também usados pelo JustificacaoService)

    /** Aplica os mesmos critérios do gasto mensal aos movimentos já autorizados pelo histórico. */
    public List<Movimento> movimentosDaRubrica(Agregado agregado, Rubrica rubrica, YearMonth mes,
                                              List<Movimento> movimentos) {
        return movimentosDaRubrica(agregado, rubrica, mes, mes, movimentos);
    }

    public List<Movimento> movimentosDaRubrica(Agregado agregado, Rubrica rubrica, YearMonth inicio,
                                              YearMonth fim, List<Movimento> movimentos) {
        exigir(agregado, rubrica, inicio);
        exigir(agregado, rubrica, fim);
        return movimentos.stream().filter(movimento -> conta(movimento, agregado, rubrica, inicio, fim)).toList();
    }

    boolean conta(Movimento movimento, Agregado agregado, Rubrica rubrica, YearMonth mes) {
        return conta(movimento, agregado, rubrica, mes, mes);
    }

    private boolean conta(Movimento movimento, Agregado agregado, Rubrica rubrica, YearMonth inicio, YearMonth fim) {
        return movimento != null
                && Boolean.TRUE.equals(movimento.isAtivo())
                && Boolean.TRUE.equals(movimento.isVisivel())
                && mesmo(movimento.getAgregado(), agregado)
                && mesmo(movimento.getRubrica(), rubrica)
                && !movimento.getDataDocumento().isBefore(inicio.atDay(1))
                && !movimento.getDataDocumento().isAfter(fim.atEndOfMonth());
    }

    /**
     * O gasto atingiu o limiar? Compara gasto × 100 com limiar × orçamentado: valores exatos,
     * sem divisão nem arredondamento.
     */
    static boolean atingiu(BigDecimal gasto, BigDecimal orcamentado, int limiar) {
        return gasto.multiply(CEM).compareTo(BigDecimal.valueOf(limiar).multiply(orcamentado)) >= 0;
    }

    static boolean temOrcamento(BigDecimal orcamentado) {
        return orcamentado != null && orcamentado.signum() > 0;
    }

    static boolean isRendimento(Rubrica rubrica) {
        return rubrica.getTipoRubrica() != null
                && TipoRubrica.RENDIMENTO.equalsIgnoreCase(rubrica.getTipoRubrica().getDesignacao());
    }

    /** Mesmo objeto, ou ambos gravados com o mesmo id (equals do model). */
    static boolean mesmo(Object a, Object b) {
        return a == b || (a != null && a.equals(b));
    }

    private List<Movimento> semONovo(Movimento novo, List<Movimento> movimentos) {
        if (movimentos == null) {
            return List.of();
        }
        return movimentos.stream().filter(movimento -> !mesmo(movimento, novo)).toList();
    }

    private void exigir(Agregado agregado, Rubrica rubrica, YearMonth mes) {
        if (agregado == null || rubrica == null || mes == null) {
            throw new IllegalArgumentException("O agregado, a categoria e o mês são obrigatórios.");
        }
    }
}
