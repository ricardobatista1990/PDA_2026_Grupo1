package com.gestaofinanceira.model.utilizador;

import java.util.Objects;

public class TipoUtilizador {
    //Designacoes pre-defenidas na base de dados
    public static final String DESIGNACAO_ADMINISTRADOR = "Administrador";
    public static final String DESIGNACAO_ADULTO = "Adulto";
    public static final String DESIGNACAO_CRIANCA = "Crianca";

    public static final int MAX_DESIGNACAO = 100;
    public static final int MAX_DESCRICAO = 255;

    private Integer id;
    private String designacao;
    private String descricao;
    private boolean ativo;

    public TipoUtilizador(){
        this.ativo = true;
    }

    //Construtor para criar um novo tipo (ainda sem id na base de dados)
    public TipoUtilizador(String designacao, String descricao){
        this(null, designacao, descricao, true);
    }

    //Construtor completo (ex: ao carregar da base de dados)
    public TipoUtilizador(Integer id, String designacao, String descricao, boolean ativo){
        if (id != null){
            setId(id);
        }
        setDesignacao(designacao);
        setDescricao(descricao);
        setAtivo(ativo);
    }

    public Integer getId(){
        return id;
    }

    public void setId(Integer id){
        if (this.id != null){
            throw new IllegalStateException("O id do tipo de utilizador já foi atribuído e não pode ser alterado.");
        }
        if (id == null || id <= 0){
            throw new IllegalArgumentException("O id do tipo de utilizador deve ser um número positivo.");
        }
        this.id = id;
    }

    public String getDesignacao(){
        return designacao;
    }

    public void setDesignacao(String designacao){
        if (designacao == null || designacao.trim().isEmpty()){
            throw new IllegalArgumentException("A designação do tipo de utilizador é obrigatória.");
        }
        String valorLimpo = designacao.trim();
        if (valorLimpo.length() > MAX_DESIGNACAO){
            throw new IllegalArgumentException("A designação não pode exceder " + MAX_DESIGNACAO + " caracteres.");
        }
        this.designacao = valorLimpo;
    }

    public String getDescricao(){
        return descricao;
    }

    public void setDescricao(String descricao){
        if (descricao == null || descricao.trim().isEmpty()){
            throw new IllegalArgumentException("A descrição do tipo de utilizador é obrigatória.");
        }
        String valorLimpo = descricao.trim();
        if (valorLimpo.length() > MAX_DESCRICAO){
            throw new IllegalArgumentException("A descrição não pode exceder " + MAX_DESCRICAO + " caracteres.");
        }
        this.descricao = valorLimpo;
    }

    public boolean isAtivo(){
        return ativo;
    }

    public void setAtivo(boolean ativo){
        this.ativo = ativo;
    }

    public void ativar(){
        this.ativo = true;
    }

    public void desativar(){
        this.ativo = false;
    }

    @Override 
    public boolean equals(Object obj){
        if (this == obj){
            return true;
        }
        if (!(obj instanceof TipoUtilizador)){
            return false;
        }
        TipoUtilizador outro = (TipoUtilizador) obj;
        return this.designacao == null 
                ? outro.designacao == null 
                : this.designacao.equalsIgnoreCase(outro.designacao);
    }

    @Override 
    public int hashCode(){
        return Objects.hash(designacao == null ? null : designacao.toLowerCase());
    }

    @Override 
    public String toString(){
        return "TipoUtilizador{"
                + "id=" + id
                + ", designacao='" + designacao + '\''
                + ", descricao='" + descricao + '\''
                + ", ativo=" + ativo
                + '}';
    }
}
