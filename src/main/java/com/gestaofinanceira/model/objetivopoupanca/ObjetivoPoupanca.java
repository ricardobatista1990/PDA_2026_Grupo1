package com.gestaofinanceira.model.objetivopoupanca;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Objetivo de poupanca de um orcamento anual.
 * Tabela SQL: objetivo_poupanca (id, orcamento_anual_id, descricao, valor_alvo, prazo, ativo)
 *
 * Regras (cartao M10):
 *  - Orcamento anual obrigatorio.
 *  - Descricao obrigatoria.
 *  - valorAlvo obrigatorio e positivo (BigDecimal).
 *  - prazo obrigatorio (LocalDate).
 *  - ativo.
 *
 * O progresso NAO e guardado nem calculado aqui. O cartao indica que deve ser derivado
 * no service, por isso esta classe nao tem calcularProgresso() nem calcularValorMensal().
 */
public class ObjetivoPoupanca implements EntidadeIdentificavel {

    private static final int DESCRICAO_MAX = 255; // VARCHAR(255) na base de dados

    private Long id;                       // null = ainda nao gravado na BD
    private OrcamentoAnual orcamentoAnual; // cada objetivo pertence a 1 orcamento anual
    private String descricao;
    private BigDecimal valorAlvo;          // positivo; BigDecimal para valores monetarios
    private LocalDate prazo;
    private boolean ativo;

    /** Construtor para um objetivo NOVO (sem id; fica ativo por omissao). */
    public ObjetivoPoupanca(OrcamentoAnual orcamentoAnual, String descricao,
                            BigDecimal valorAlvo, LocalDate prazo) {
        this(null, orcamentoAnual, descricao, valorAlvo, prazo, true);
    }

    /** Construtor completo (usado, por exemplo, ao ler da base de dados). O id pode ser null. */
    public ObjetivoPoupanca(Long id, OrcamentoAnual orcamentoAnual, String descricao,
                            BigDecimal valorAlvo, LocalDate prazo, boolean ativo) {
        ValidacaoId.validar(id);
        setId(id);
        setOrcamentoAnual(orcamentoAnual);
        setDescricao(descricao);
        setValorAlvo(valorAlvo);
        setPrazo(prazo);
        this.ativo = ativo;
    }

    // ---------- Getters e setters ----------

    public Long getId() { return id; }

    public void setId(Long id) {
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        this.id = id;
    }

    public OrcamentoAnual getOrcamentoAnual() { return orcamentoAnual; }

    public void setOrcamentoAnual(OrcamentoAnual orcamentoAnual) {
        if (orcamentoAnual == null) {
            throw new IllegalArgumentException("O objetivo tem de pertencer a um orçamento anual.");
        }
        this.orcamentoAnual = orcamentoAnual;
    }

    public String getDescricao() { return descricao; }

    public void setDescricao(String descricao) {
        if (descricao == null) {
            throw new IllegalArgumentException("A descrição do objetivo é obrigatória.");
        }
        String limpa = descricao.trim();
        if (limpa.isEmpty()) {
            throw new IllegalArgumentException("A descrição do objetivo é obrigatória.");
        }
        if (limpa.length() > DESCRICAO_MAX) {
            throw new IllegalArgumentException("A descrição não pode ter mais de " + DESCRICAO_MAX + " caracteres.");
        }
        this.descricao = limpa;
    }

    public BigDecimal getValorAlvo() { return valorAlvo; }

    public void setValorAlvo(BigDecimal valorAlvo) {
        if (valorAlvo == null) {
            throw new IllegalArgumentException("O valor alvo é obrigatório.");
        }
        if (valorAlvo.signum() <= 0) {   // signum(): -1 se negativo, 0 se zero, 1 se positivo
            throw new IllegalArgumentException("O valor alvo tem de ser maior que zero.");
        }
        if (valorAlvo.stripTrailingZeros().scale() > 2 || valorAlvo.compareTo(new BigDecimal("9999999999.99")) > 0) {
            throw new IllegalArgumentException("Verifica o valor alvo. O máximo é 9 999 999 999,99 € e só podes usar duas casas decimais.");
        }
        this.valorAlvo = valorAlvo;
    }

    public LocalDate getPrazo() { return prazo; }

    public void setPrazo(LocalDate prazo) {
        if (prazo == null) {
            throw new IllegalArgumentException("O prazo do objetivo é obrigatório.");
        }
        this.prazo = prazo;
    }

    public boolean isAtivo() { return ativo; }

    public void setAtivo(boolean ativo) { this.ativo = ativo; }

    // ---------- Metodos herdados de Object ----------

    /**
     * Dois objetivos sao iguais se tiverem o mesmo id atribuido.
     * Sem id, so sao iguais a si proprios.
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof ObjetivoPoupanca)) return false;
        ObjetivoPoupanca outro = (ObjetivoPoupanca) obj;
        return id != null && id.equals(outro.id);
    }

    /**
     * Valor constante por classe, para o hashCode nao mudar quando o id e atribuido
     * (um HashSet deixaria de encontrar o objeto). Ver a nota no DocumentoPdf.
     */
    @Override
    public int hashCode() {
        return ObjetivoPoupanca.class.hashCode();
    }

    @Override
    public String toString() {
        return "ObjetivoPoupanca{id=" + id + ", descricao='" + descricao + "', valorAlvo="
                + valorAlvo + ", prazo=" + prazo + ", ativo=" + ativo + "}";
    }
}