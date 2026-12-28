package com.gestaofinanceira.model.movimentos;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;


/**
 * Representa o estado de resposta de um membro a uma despesa dividida.
 * Mapeamento da tabela SQL: estado_despesa_dividida
 */
public class EstadoDespesaDividida implements EntidadeIdentificavel {

    // -- Atributos --

    // Dados que identificam e descrevem o estado.
    private Long id;
    private String designacao;
    private String descricao;

    // -- Construtores --

    // Cria um estado sem valores definidos.
    public EstadoDespesaDividida() {
    }

    // Cria um estado com todos os dados.
    public EstadoDespesaDividida(Long id, String designacao, String descricao) {
        ValidacaoId.validar(id);
        setId(id);
        setDesignacao(designacao);
        setDescricao(descricao);
    }

    // Cria um estado sem identificador.
    public EstadoDespesaDividida(String designacao, String descricao) {
        this(null, designacao, descricao);
    }

    // -- Getters e Setters --

    // Devolve o identificador do estado.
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

    // Devolve a designação do estado.
    public String getDesignacao() {
        return designacao;
    }

    // Guarda a designação depois de remover espaços em excesso.
    public void setDesignacao(String designacao) {
        if (designacao == null || designacao.trim().isEmpty()) {
            throw new IllegalArgumentException("A designação do estado é obrigatória.");
        }
        String texto = designacao.trim();
        if (texto != null && texto.codePointCount(0, texto.length()) > 100) {
            throw new IllegalArgumentException("A designação não pode ter mais de 100 caracteres.");
        }
        this.designacao = texto;
    }

    // Devolve a descrição do estado.
    public String getDescricao() {
        return descricao;
    }

    // Guarda a descrição depois de remover espaços em excesso.
    public void setDescricao(String descricao) {
        if (descricao == null || descricao.trim().isEmpty()) {
            throw new IllegalArgumentException("A descrição do estado é obrigatória.");
        }
        String texto = descricao.trim();
        if (texto != null && texto.codePointCount(0, texto.length()) > 255) {
            throw new IllegalArgumentException("A descrição não pode ter mais de 255 caracteres.");
        }
        this.descricao = texto;
    }

    // -- Métodos Auxiliares --

    @Override
    public boolean equals(Object objeto) {
        if (this == objeto) {
            return true;
        }
        if (!(objeto instanceof EstadoDespesaDividida outro)) {
            return false;
        }
        return getId() != null && getId().equals(outro.getId());
    }

    // Devolve o código usado para organizar o estado em listas.
    @Override
    public int hashCode() {
        return EstadoDespesaDividida.class.hashCode();
    }

    // Devolve um texto simples com os dados do estado.
    @Override
    public String toString() {
        return "EstadoDespesaDividida{" +
                "id=" + id +
                ", designacao='" + designacao + '\'' +
                ", descricao='" + descricao + '\'' +
                '}';
    }
}
