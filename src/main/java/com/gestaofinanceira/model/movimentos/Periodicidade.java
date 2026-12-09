package com.gestaofinanceira.model.movimentos;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import java.util.Objects;

/**
 * Representa o intervalo de repetição de despesas recorrentes.
 * Mapeamento da tabela SQL: periodicidade
 */
public class Periodicidade implements EntidadeIdentificavel {

    // -- Atributos --

    // Dados que identificam e descrevem a periodicidade.
    private Long id;
    private String designacao;
    private String descricao;
    private Long numeroDias;

    // -- Construtores --

    // Cria uma periodicidade sem valores definidos.
    public Periodicidade() {
    }

    // Cria uma periodicidade com todos os dados.
    public Periodicidade(Long id, String designacao, String descricao, Long numeroDias) {
        ValidacaoId.validar(id);
        setId(id);
        setDesignacao(designacao);
        setDescricao(descricao);
        setNumeroDias(numeroDias);
    }

    // Cria uma periodicidade sem identificador.
    public Periodicidade(String designacao, String descricao, Long numeroDias) {
        this(null, designacao, descricao, numeroDias);
    }

    // -- Getters e Setters --

    // Devolve o identificador da periodicidade.
    public Long getId() {
        return id;
    }

    // Guarda o identificador, impedindo valores inválidos ou alterações.
    public void setId(Long id) {
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        this.id = id;
    }

    // Devolve a designação da periodicidade.
    public String getDesignacao() {
        return designacao;
    }

    // Guarda uma designação válida.
    public void setDesignacao(String designacao) {
        if (designacao == null || designacao.trim().isEmpty()) {
            throw new IllegalArgumentException("A designação da periodicidade é obrigatória.");
        }
        String texto = designacao.trim();
        if (texto != null && texto.codePointCount(0, texto.length()) > 100) {
            throw new IllegalArgumentException("O campo designacao excede 100 caracteres.");
        }
        this.designacao = texto;
    }

    // Devolve a descrição da periodicidade.
    public String getDescricao() {
        return descricao;
    }

    // Guarda uma descrição válida.
    public void setDescricao(String descricao) {
        if (descricao == null || descricao.trim().isEmpty()) {
            throw new IllegalArgumentException("A descrição da periodicidade é obrigatória.");
        }
        String texto = descricao.trim();
        if (texto != null && texto.codePointCount(0, texto.length()) > 255) {
            throw new IllegalArgumentException("O campo descricao excede 255 caracteres.");
        }
        this.descricao = texto;
    }

    // Devolve o número de dias do intervalo.
    public Long getNumeroDias() {
        return numeroDias;
    }

    // Guarda um número de dias maior que zero.
    public void setNumeroDias(Long numeroDias) {
        if (numeroDias == null || numeroDias <= 0 || numeroDias > ValidacaoId.MAX_INT_UNSIGNED) {
            throw new IllegalArgumentException("O número de dias de intervalo deve ser estritamente superior a zero.");
        }
        this.numeroDias = numeroDias;
    }

    // -- Métodos Auxiliares --

    // Verifica se duas periodicidades têm o mesmo identificador.
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Periodicidade outra
                && id != null
                && id.equals(outra.id);
    }

    // Devolve o código usado para organizar a periodicidade em listas.
    @Override
    public int hashCode() {
        return Periodicidade.class.hashCode();
    }

    // Devolve um texto simples com os dados principais da periodicidade.
    @Override
    public String toString() {
        return "Periodicidade{" +
                "id=" + id +
                ", designacao='" + designacao + '\'' +
                ", numeroDias=" + numeroDias +
                '}';
    }
}
