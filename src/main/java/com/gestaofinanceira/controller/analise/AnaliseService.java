package com.gestaofinanceira.controller.analise;

import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Indicadores do dashboard (cartão D20, UC33, RF-DSH-01 a 05, RF-DES-01, RF-DES-02).
 *
 * <p>Regras do cartão (M18/M15):</p>
 * <ul>
 *   <li>O orçamento é o <b>valor anual</b> de cada rubrica ({@code LinhaOrcamento.valorPrevisto}).</li>
 *   <li>Para um mês usa-se a repartição do model ({@code getValoresMensais()}, anual ÷ 12 com os
 *       cêntimos acertados). Somando os 12 meses dá <b>exatamente</b> o valor anual, por isso um ano
 *       inteiro nunca fica com cêntimos a mais ou a menos.</li>
 *   <li>Cada linha de orçamento conta <b>uma vez</b> por mês do período: não se somam linhas como
 *       se fossem meses.</li>
 *   <li>Real = movimentos <b>ativos e visíveis</b> (RN-13), pela data do documento (RN-03).</li>
 *   <li>Denominador zero: o indicador devolve {@code null} (ver {@link Percentagem}).</li>
 * </ul>
 *
 * <p>Não grava nada: recebe as listas já carregadas e devolve os resultados.</p>
 *
 * @author Ricardo Batista
 */
public class AnaliseService {

    // ------------------------------------------------------------------ períodos (RF-DSH-05)

    /** Indicadores de um mês. */
    public Indicadores doMes(Agregado agregado, YearMonth mes, List<Movimento> movimentos,
            List<LinhaOrcamento> linhas) {
        return calcular(agregado, mes, mes, movimentos, linhas);
    }

    /** Indicadores de um trimestre (1 a 4). */
    public Indicadores doTrimestre(Agregado agregado, int ano, int trimestre, List<Movimento> movimentos,
            List<LinhaOrcamento> linhas) {
        if (trimestre < 1 || trimestre > 4) {
            throw new IllegalArgumentException("O trimestre deve estar entre 1 e 4.");
        }
        YearMonth inicio = YearMonth.of(ano, (trimestre - 1) * 3 + 1);
        return calcular(agregado, inicio, inicio.plusMonths(2), movimentos, linhas);
    }

    /** Indicadores de um semestre (1 ou 2). */
    public Indicadores doSemestre(Agregado agregado, int ano, int semestre, List<Movimento> movimentos,
            List<LinhaOrcamento> linhas) {
        if (semestre < 1 || semestre > 2) {
            throw new IllegalArgumentException("O semestre deve ser 1 ou 2.");
        }
        YearMonth inicio = YearMonth.of(ano, (semestre - 1) * 6 + 1);
        return calcular(agregado, inicio, inicio.plusMonths(5), movimentos, linhas);
    }

    /** Indicadores de um ano inteiro. */
    public Indicadores doAno(Agregado agregado, int ano, List<Movimento> movimentos, List<LinhaOrcamento> linhas) {
        return calcular(agregado, YearMonth.of(ano, 1), YearMonth.of(ano, 12), movimentos, linhas);
    }

    /** O mesmo período um ano antes, para a comparação com o ano anterior (RF-DSH-05). */
    public Indicadores doAnoAnterior(Indicadores atual, Agregado agregado, List<Movimento> movimentos,
            List<LinhaOrcamento> linhas) {
        if (atual == null) {
            throw new IllegalArgumentException("Os indicadores atuais são obrigatórios.");
        }
        return calcular(agregado, atual.inicio().minusYears(1), atual.fim().minusYears(1), movimentos, linhas);
    }

    // ------------------------------------------------------------------ cálculo principal

    /**
     * Calcula todos os indicadores de um período, do mês {@code inicio} ao mês {@code fim} (inclusive).
     */
    public Indicadores calcular(Agregado agregado, YearMonth inicio, YearMonth fim, List<Movimento> movimentos,
            List<LinhaOrcamento> linhas) {
        if (agregado == null || inicio == null || fim == null) {
            throw new IllegalArgumentException("O agregado e o período são obrigatórios.");
        }
        if (fim.isBefore(inicio)) {
            throw new IllegalArgumentException("O fim do período não pode ser antes do início.");
        }
        List<Movimento> listaMov = movimentos == null ? List.of() : movimentos;
        List<LinhaOrcamento> listaLinhas = linhas == null ? List.of() : linhas;

        BigDecimal ganhos = zero();
        BigDecimal gastos = zero();
        BigDecimal ganhosOrc = zero();
        BigDecimal gastosOrc = zero();
        BigDecimal superfluos = zero();
        List<IndicadorRubrica> porRubrica = new ArrayList<>();

        for (Rubrica rubrica : rubricasDoPeriodo(agregado, inicio, fim, listaMov, listaLinhas)) {
            boolean rendimento = isRendimento(rubrica);
            BigDecimal orcamentado = orcamentado(agregado, rubrica, inicio, fim, listaLinhas);
            BigDecimal real = zero();
            for (Movimento movimento : listaMov) {
                if (conta(movimento, agregado, inicio, fim) && mesmo(movimento.getRubrica(), rubrica)) {
                    real = real.add(movimento.getValor());
                    if (!rendimento && Boolean.FALSE.equals(movimento.isNecessario())) {
                        superfluos = superfluos.add(movimento.getValor());
                    }
                }
            }
            porRubrica.add(new IndicadorRubrica(rubrica, rendimento, orcamentado, real));
            if (rendimento) {
                ganhos = ganhos.add(real);
                ganhosOrc = ganhosOrc.add(orcamentado);
            } else {
                gastos = gastos.add(real);
                gastosOrc = gastosOrc.add(orcamentado);
            }
        }
        return new Indicadores(inicio, fim, ganhos, gastos, ganhosOrc, gastosOrc, superfluos, porRubrica);
    }

    // ------------------------------------------------------------------ previsão (RF-DSH-03)

    /**
     * Previsão dos gastos no fim do mês = gasto até hoje ÷ dias decorridos × dias do mês.
     * Exemplo: dia 10 de um mês de 30 dias, já gastou 300 € → 300 ÷ 10 × 30 = 900 €.
     *
     * @param rubrica {@code null} para todos os gastos, ou uma rubrica para só essa
     */
    public BigDecimal previsaoFimDeMes(Agregado agregado, Rubrica rubrica, LocalDate hoje, List<Movimento> movimentos) {
        return prever(agregado, rubrica, hoje, movimentos, false);
    }

    public BigDecimal previsaoFimDeAno(Agregado agregado, LocalDate hoje, List<Movimento> movimentos) {
        return prever(agregado, null, hoje, movimentos, true);
    }

    private BigDecimal prever(Agregado agregado, Rubrica rubrica, LocalDate hoje,
                              List<Movimento> movimentos, boolean anual) {
        if (agregado == null || hoje == null) {
            throw new IllegalArgumentException("O agregado e a data de hoje são obrigatórios.");
        }
        YearMonth mes = YearMonth.from(hoje);
        BigDecimal ateHoje = zero();
        if (movimentos != null) {
            for (Movimento movimento : movimentos) {
                if (conta(movimento, agregado, anual ? mes.withMonth(1) : mes, mes)
                        && !isRendimento(movimento.getRubrica())
                        && (rubrica == null || mesmo(movimento.getRubrica(), rubrica))
                        && !movimento.getDataDocumento().isAfter(hoje)) {
                    ateHoje = ateHoje.add(movimento.getValor());
                }
            }
        }
        int diasDecorridos = anual ? hoje.getDayOfYear() : hoje.getDayOfMonth();          // nunca é 0: o dia 1 já conta
        int diasPeriodo = anual ? hoje.lengthOfYear() : mes.lengthOfMonth();
        return ateHoje.multiply(BigDecimal.valueOf(diasPeriodo))
                .divide(BigDecimal.valueOf(diasDecorridos), 2, RoundingMode.HALF_UP);
    }

    // ------------------------------------------------------------------ auxiliares

    /** Soma dos meses do período da linha da rubrica (uma linha por ano, cada mês conta uma vez). */
    private BigDecimal orcamentado(Agregado agregado, Rubrica rubrica, YearMonth inicio, YearMonth fim,
            List<LinhaOrcamento> linhas) {
        BigDecimal total = zero();
        for (YearMonth mes = inicio; !mes.isAfter(fim); mes = mes.plusMonths(1)) {
            LinhaOrcamento linha = linhaDoAno(agregado, rubrica, mes.getYear(), linhas);
            if (linha != null) {
                total = total.add(linha.getValorDoMes(mes.getMonthValue()));
            }
        }
        return total;
    }

    private LinhaOrcamento linhaDoAno(Agregado agregado, Rubrica rubrica, int ano, List<LinhaOrcamento> linhas) {
        for (LinhaOrcamento linha : linhas) {
            if (linha != null && linha.getOrcamentoAnual().isAtivo()
                    && linha.getOrcamentoAnual().getAno() == ano
                    && mesmo(linha.getOrcamentoAnual().getAgregado(), agregado)
                    && mesmo(linha.getRubrica(), rubrica)) {
                return linha;   // o SQL garante uma só linha por orçamento e rubrica
            }
        }
        return null;
    }

    /** Rubricas com orçamento ou com movimentos no período, sem repetir, pela ordem em que aparecem. */
    private List<Rubrica> rubricasDoPeriodo(Agregado agregado, YearMonth inicio, YearMonth fim,
            List<Movimento> movimentos, List<LinhaOrcamento> linhas) {
        List<Rubrica> rubricas = new ArrayList<>();
        for (LinhaOrcamento linha : linhas) {
            if (linha != null && linha.getOrcamentoAnual().isAtivo()
                    && mesmo(linha.getOrcamentoAnual().getAgregado(), agregado)
                    && linha.getOrcamentoAnual().getAno() >= inicio.getYear()
                    && linha.getOrcamentoAnual().getAno() <= fim.getYear()) {
                juntar(rubricas, linha.getRubrica());
            }
        }
        for (Movimento movimento : movimentos) {
            if (conta(movimento, agregado, inicio, fim)) {
                juntar(rubricas, movimento.getRubrica());
            }
        }
        return rubricas;
    }

    private static void juntar(List<Rubrica> rubricas, Rubrica rubrica) {
        for (Rubrica rubricaDaLista : rubricas) {
            if (mesmo(rubricaDaLista, rubrica)) {
                return;
            }
        }
        rubricas.add(rubrica);
    }

    /** Ativo, visível (RN-13), do agregado e com data do documento dentro do período (RN-03). */
    private static boolean conta(Movimento movimento, Agregado agregado, YearMonth inicio, YearMonth fim) {
        if (movimento == null || !Boolean.TRUE.equals(movimento.isAtivo()) || !Boolean.TRUE.equals(movimento.isVisivel())
                || !mesmo(movimento.getAgregado(), agregado)) {
            return false;
        }
        YearMonth mes = YearMonth.from(movimento.getDataDocumento());
        return !mes.isBefore(inicio) && !mes.isAfter(fim);
    }

    private static boolean isRendimento(Rubrica rubrica) {
        return rubrica != null && rubrica.getTipoRubrica() != null
                && TipoRubrica.RENDIMENTO.equalsIgnoreCase(rubrica.getTipoRubrica().getDesignacao());
    }

    /** Mesmo objeto, ou ambos gravados com o mesmo id (equals do model). */
    private static boolean mesmo(Object a, Object b) {
        return a == b || (a != null && a.equals(b));
    }

    private static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(2);
    }
}
