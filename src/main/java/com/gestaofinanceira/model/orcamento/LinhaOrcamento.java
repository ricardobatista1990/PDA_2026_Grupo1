package com.gestaofinanceira.model.orcamento;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import com.gestaofinanceira.model.rubrica.Rubrica;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Linha de um orçamento anual: quanto se prevê para uma rubrica no ANO inteiro (PK2, cartão M18).
 * Tabela SQL: linha_orcamento (id, orcamento_anual_id, rubrica_id, valor_previsto, percentagem_rendimento).
 *
 * <p>Regras da classe:
 * <ul>
 *   <li>orçamento e rubrica obrigatórios e fixos (composição: a linha pertence ao orçamento);</li>
 *   <li>valorPrevisto é ANUAL, ≥ 0, com 2 casas decimais e cabe em DECIMAL(12,2);</li>
 *   <li>percentagemRendimento é opcional, entre 0 e 100, com 2 casas decimais (DECIMAL(5,2));</li>
 *   <li>não há mês guardado: o valor mensal é anual ÷ 12, só para apresentação;
 *       getValoresMensais() reparte os cêntimos para os 12 meses somarem exatamente o anual;</li>
 *   <li>não se cria nem altera uma linha de um orçamento fechado ou desativado;</li>
 *   <li>uma linha NOVA não pode usar uma rubrica desativada.</li>
 * </ul>
 *
 * <p>Fica no service: "uma linha por orçamento/rubrica" (UNIQUE no SQL) e a geração automática.
 *
 * @author Ricardo Batista
 */
public final class LinhaOrcamento implements EntidadeIdentificavel {

    public static final int CASAS_DECIMAIS = 2;
    public static final int MESES_POR_ANO = 12;
    /** DECIMAL(12,2): no máximo 10 algarismos antes da vírgula. */
    public static final BigDecimal VALOR_MAXIMO = new BigDecimal("9999999999.99");
    public static final BigDecimal PERCENTAGEM_MAXIMA = new BigDecimal("100");

    /**
     * Arredondamento do valor mensal. O cartão diz "arredondamento a acordar":
     * HALF_UP é o arredondamento escolar (0,005 → 0,01). Mudar só aqui se o grupo decidir outro.
     */
    public static final RoundingMode ARREDONDAMENTO_MENSAL = RoundingMode.HALF_UP;

    private Long id;                           // null = ainda não gravada
    private final OrcamentoAnual orcamentoAnual;
    private final Rubrica rubrica;
    private BigDecimal valorPrevisto;             // valor ANUAL
    private BigDecimal percentagemRendimento;     // opcional (null)

    /** Nova linha sem percentagem de rendimento. */
    public LinhaOrcamento(OrcamentoAnual orcamentoAnual, Rubrica rubrica, BigDecimal valorPrevisto) {
        this(orcamentoAnual, rubrica, valorPrevisto, null);
    }

    /**
     * Nova linha com percentagem de rendimento.
     * O orçamento tem de estar aberto e ativo, e a rubrica ativa (RN-12: rubricas desativadas
     * deixam de poder ser usadas, mas as linhas antigas continuam a existir).
     */
    public LinhaOrcamento(OrcamentoAnual orcamentoAnual, Rubrica rubrica,
                          BigDecimal valorPrevisto, BigDecimal percentagemRendimento) {
        this(null, orcamentoAnual, rubrica, valorPrevisto, percentagemRendimento);
        exigirOrcamentoEditavel();
        if (!rubrica.isAtivo()) {
            throw new IllegalArgumentException("A rubrica \"" + rubrica.getNome() + "\" está desativada.");
        }
    }

    /**
     * Construtor completo (por exemplo, ao ler da base de dados).
     * Não verifica se o orçamento está fechado, para se poderem carregar linhas de anos já fechados.
     */
    public LinhaOrcamento(Long id, OrcamentoAnual orcamentoAnual, Rubrica rubrica,
                          BigDecimal valorPrevisto, BigDecimal percentagemRendimento) {
        ValidacaoId.validar(id);
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("O identificador da linha deve ser positivo.");
        }
        this.id = id;
        this.orcamentoAnual = Objects.requireNonNull(orcamentoAnual, "O orçamento anual é obrigatório.");
        this.rubrica = Objects.requireNonNull(rubrica, "A rubrica é obrigatória.");
        this.valorPrevisto = validarValor(valorPrevisto);
        this.percentagemRendimento = validarPercentagem(percentagemRendimento);
    }

    private static BigDecimal validarValor(BigDecimal valor) {
        Objects.requireNonNull(valor, "O valor previsto é obrigatório.");
        BigDecimal normalizado = paraDuasCasas(valor, "O valor previsto");
        if (normalizado.signum() < 0) {
            throw new IllegalArgumentException("O valor previsto não pode ser negativo.");
        }
        if (normalizado.compareTo(VALOR_MAXIMO) > 0) {
            throw new IllegalArgumentException("O valor previsto não pode ser superior a " + VALOR_MAXIMO + ".");
        }
        return normalizado;
    }

    private static BigDecimal validarPercentagem(BigDecimal percentagem) {
        if (percentagem == null) {
            return null;
        }
        BigDecimal normalizada = paraDuasCasas(percentagem, "A percentagem de rendimento");
        if (normalizada.signum() < 0 || normalizada.compareTo(PERCENTAGEM_MAXIMA) > 0) {
            throw new IllegalArgumentException("A percentagem de rendimento deve estar entre 0 e 100.");
        }
        return normalizada;
    }

    /** Aceita 10, 10.5 ou 10.50, mas recusa 10.505 (o MySQL cortaria a 3.ª casa sem avisar). */
    private static BigDecimal paraDuasCasas(BigDecimal valor, String campo) {
        try {
            return valor.setScale(CASAS_DECIMAIS, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(campo + " só pode ter " + CASAS_DECIMAIS + " casas decimais.", e);
        }
    }

    private void exigirOrcamentoEditavel() {
        if (!orcamentoAnual.isEditavel()) {
            throw new IllegalStateException("O orçamento está fechado ou desativado; a linha não pode ser alterada.");
        }
    }

    // ---------------------------------------------------------------- valores derivados

    /** Valor de um mês (anual ÷ 12), só para mostrar. Não é guardado na base de dados. */
    public BigDecimal getValorMensal() {
        return valorPrevisto.divide(BigDecimal.valueOf(MESES_POR_ANO), CASAS_DECIMAIS, ARREDONDAMENTO_MENSAL);
    }

    /**
     * Os 12 valores mensais (janeiro = posição 0), repartidos de forma a que a soma
     * dê EXATAMENTE o valor anual. Os cêntimos que sobram da divisão vão para os
     * primeiros meses. Exemplo: 1000,00 → jan-abr 83,34 e mai-dez 83,33 (soma 1000,00).
     * Não é guardado na base de dados: é só para apresentação.
     */
    public List<BigDecimal> getValoresMensais() {
        BigDecimal meses = BigDecimal.valueOf(MESES_POR_ANO);
        BigDecimal base = valorPrevisto.divide(meses, CASAS_DECIMAIS, RoundingMode.DOWN); // arredonda para baixo
        BigDecimal resto = valorPrevisto.subtract(base.multiply(meses));                  // o que sobrou (0,00 a 0,11)
        int centimosQueSobram = resto.movePointRight(CASAS_DECIMAIS).intValueExact();     // 0,04 → 4

        List<BigDecimal> valores = new ArrayList<>();
        for (int mes = 1; mes <= MESES_POR_ANO; mes++) {
            if (mes <= centimosQueSobram) {
                valores.add(base.add(new BigDecimal("0.01")));  // +1 cêntimo nos primeiros meses
            } else {
                valores.add(base);
            }
        }
        return List.copyOf(valores);  // lista só de leitura
    }

    /** Valor de um mês concreto (1 = janeiro, 12 = dezembro). */
    public BigDecimal getValorDoMes(int mes) {
        if (mes < 1 || mes > MESES_POR_ANO) {
            throw new IllegalArgumentException("O mês deve estar entre 1 e 12.");
        }
        return getValoresMensais().get(mes - 1);
    }

    public boolean temPercentagemRendimento() {
        return percentagemRendimento != null;
    }

    // ---------------------------------------------------------------- getters / setters

    public Long getId() {
        return id;
    }

    /** Atribuído uma única vez, quando o MySQL gera o AUTO_INCREMENT. */
    public void setId(Long id) {
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        this.id = id;
    }

    public OrcamentoAnual getOrcamentoAnual() {
        return orcamentoAnual;
    }

    public Rubrica getRubrica() {
        return rubrica;
    }

    public BigDecimal getValorPrevisto() {
        return valorPrevisto;
    }

    public void setValorPrevisto(BigDecimal valorPrevisto) {
        exigirOrcamentoEditavel();
        this.valorPrevisto = validarValor(valorPrevisto);
    }

    public BigDecimal getPercentagemRendimento() {
        return percentagemRendimento;
    }

    /** null remove a percentagem. */
    public void setPercentagemRendimento(BigDecimal percentagemRendimento) {
        exigirOrcamentoEditavel();
        this.percentagemRendimento = validarPercentagem(percentagemRendimento);
    }

    // ---------------------------------------------------------------- equals / hashCode / toString

    @Override
    public boolean equals(Object objeto) {
        if (this == objeto) {
            return true;
        }
        return objeto instanceof LinhaOrcamento outra && id != null && id.equals(outra.id);
    }

    @Override
    public int hashCode() {
        return LinhaOrcamento.class.hashCode();
    }

    @Override
    public String toString() {
        return "LinhaOrcamento{id=" + id + ", orcamentoAnualId=" + orcamentoAnual.getId()
                + ", rubrica='" + rubrica.getNome() + "', valorPrevisto=" + valorPrevisto
                + ", percentagemRendimento=" + percentagemRendimento + "}";
    }
}
