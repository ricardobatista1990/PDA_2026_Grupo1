package com.gestaofinanceira.model.Objetivo_Poupanca;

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
public class ObjetivoPoupanca {

    private static final int DESCRICAO_MAX = 255; // VARCHAR(255) na base de dados

    private int id;                        // 0 = ainda nao gravado na BD
    private OrcamentoAnual orcamentoAnual; // associacao: cada objetivo pertence a 1 orcamento anual
    private String descricao;
    private BigDecimal valorAlvo;          // positivo; BigDecimal para valores monetarios
    private LocalDate prazo;
    private boolean ativo;

    /** Construtor para um objetivo NOVO (ainda sem id; fica ativo por omissao). */
    public ObjetivoPoupanca(OrcamentoAnual orcamentoAnual, String descricao,
                            BigDecimal valorAlvo, LocalDate prazo) {
        this(0, orcamentoAnual, descricao, valorAlvo, prazo, true);
    }

    /** Construtor completo (usado, por exemplo, ao ler da base de dados). */
    public ObjetivoPoupanca(int id, OrcamentoAnual orcamentoAnual, String descricao,
                            BigDecimal valorAlvo, LocalDate prazo, boolean ativo) {
        this.id = id;
        setOrcamentoAnual(orcamentoAnual);
        setDescricao(descricao);
        setValorAlvo(valorAlvo);
        setPrazo(prazo);
        this.ativo = ativo;
    }

    // ---------- Getters e setters ----------

    public int getId() { return id; }

    public void setId(int id) { this.id = id; }

    public OrcamentoAnual getOrcamentoAnual() { return orcamentoAnual; }

    public void setOrcamentoAnual(OrcamentoAnual orcamentoAnual) {
        if (orcamentoAnual == null) {
            throw new IllegalArgumentException("O objetivo tem de pertencer a um orcamento anual.");
        }
        this.orcamentoAnual = orcamentoAnual;
    }

    public String getDescricao() { return descricao; }

    public void setDescricao(String descricao) {
        if (descricao == null || descricao.isBlank()) {
            throw new IllegalArgumentException("A descricao do objetivo e obrigatoria.");
        }
        if (descricao.length() > DESCRICAO_MAX) {
            throw new IllegalArgumentException("A descricao nao pode ter mais de " + DESCRICAO_MAX + " carateres.");
        }
        this.descricao = descricao.trim();
    }

    public BigDecimal getValorAlvo() { return valorAlvo; }

    public void setValorAlvo(BigDecimal valorAlvo) {
        if (valorAlvo == null) {
            throw new IllegalArgumentException("O valor alvo e obrigatorio.");
        }
        if (valorAlvo.signum() <= 0) {   // signum(): -1 se negativo, 0 se zero, 1 se positivo
            throw new IllegalArgumentException("O valor alvo tem de ser positivo.");
        }
        this.valorAlvo = valorAlvo;
    }

    public LocalDate getPrazo() { return prazo; }

    public void setPrazo(LocalDate prazo) {
        if (prazo == null) {
            throw new IllegalArgumentException("O prazo e obrigatorio.");
        }
        this.prazo = prazo;
    }

    public boolean isAtivo() { return ativo; }

    public void setAtivo(boolean ativo) { this.ativo = ativo; }

    // ---------- Metodos herdados de Object ----------

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof ObjetivoPoupanca)) return false;
        ObjetivoPoupanca outro = (ObjetivoPoupanca) obj;
        return id != 0 && id == outro.id;   // so compara ids de objetos ja gravados
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(id);
    }

    @Override
    public String toString() {
        return "ObjetivoPoupanca{id=" + id + ", descricao='" + descricao + "', valorAlvo="
                + valorAlvo + ", prazo=" + prazo + ", ativo=" + ativo + "}";
    }
}
