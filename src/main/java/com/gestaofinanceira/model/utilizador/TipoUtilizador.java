package com.gestaofinanceira.model.utilizador;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import java.util.Objects;

public class TipoUtilizador implements EntidadeIdentificavel {
    //Designacoes pre-defenidas na base de dados
    public static final String DESIGNACAO_ADMINISTRADOR = "Administrador";
    public static final String DESIGNACAO_ADULTO = "Adulto";
    public static final String DESIGNACAO_CRIANCA = "Crianca";

    public static final int MAX_DESIGNACAO = 100;
    public static final int MAX_DESCRICAO = 255;

    private Long id;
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
    public TipoUtilizador(Long id, String designacao, String descricao, boolean ativo){
        ValidacaoId.validar(id);
        if (id != null){
            setId(id);
        }
        setDesignacao(designacao);
        setDescricao(descricao);
        setAtivo(ativo);
    }

    public Long getId(){
        return id;
    }

    public void setId(Long id){
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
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
