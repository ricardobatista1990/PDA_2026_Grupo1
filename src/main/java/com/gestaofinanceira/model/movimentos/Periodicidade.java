package com.gestaofinanceira.model.movimentos;

// Guarda as informações de uma periodicidade usada em movimentos financeiros recorrentes.
// Por exemplo, semanal significa 7 dias e anual significa 365 dias.
public class Periodicidade {

    // Atributos
    private Integer id;
    private String designacao;
    private String descricao;
    // numero dias nao aprece no diagrama de classes do relatorio mas aparece na db.
    private Integer numeroDias; 

    // Construtores
    // Permite criar uma periodicidade sem preencher os dados de imediato.
    public Periodicidade() {
    }

    // Cria uma periodicidade já preenchida com todos os dados.
    public Periodicidade(Integer id, String designacao, String descricao, Integer numeroDias) {
        this.setId(id);
        this.setDesignacao(designacao);
        this.setDescricao(descricao);
        this.setNumeroDias(numeroDias);
    }

    // Getters e setters
    // Devolve o número que identifica esta periodicidade.
    public Integer getId() {
        return this.id;
    }

    // Guarda o número que identifica esta periodicidade.
    public void setId(Integer id) {
        this.id = id;
    }

    // Devolve o nome da periodicidade.
    public String getDesignacao() {
        return this.designacao;
    }

    // Guarda o nome, mas só aceita um nome que não esteja vazio.
    public void setDesignacao(String designacao) {
        if (designacao == null) {
            throw new IllegalArgumentException("A designação não pode ser nula.");
        }
        if (designacao.trim().isEmpty()) {
            throw new IllegalArgumentException("A designação não pode ser vazia.");
        }
        // Remove espaços antes e depois do nome.
        this.designacao = designacao.trim();
    }

    // Devolve a explicação sobre esta periodicidade.
    public String getDescricao() {
        return this.descricao;
    }

    // Guarda a descrição, mas só aceita uma descrição que não esteja vazia.
    public void setDescricao(String descricao) {
        if (descricao == null) {
            throw new IllegalArgumentException("A descrição não pode ser nula.");
        }
        if (descricao.trim().isEmpty()) {
            throw new IllegalArgumentException("A descrição não pode ser vazia.");
        }
        // Remove espaços antes e depois da descrição.
        this.descricao = descricao.trim();
    }

    // Devolve quantos dias passam entre duas ocorrências.
    public Integer getNumeroDias() {
        return this.numeroDias;
    }

    // Guarda o número de dias, mas só aceita valores maiores que zero.
    public void setNumeroDias(Integer numeroDias) {
        if (numeroDias == null) {
            throw new IllegalArgumentException("O número de dias não pode ser nulo.");
        }
        if (numeroDias <= 0) {
            throw new IllegalArgumentException("O número de dias deve ser maior que zero.");
        }
        this.numeroDias = numeroDias;
    }

    // Métodos para comparar e apresentar a periodicidade
    // Verifica se dois objetos representam a mesma periodicidade.
    @Override 
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (obj == null) {
            return false;
        }
        if (this.getClass() != obj.getClass()) {
            return false;
        }
        Periodicidade other = (Periodicidade) obj;
        if (this.id == null && other.id == null) {
            return this.id.equals(other.id);
        }
        return false;
    }

    // Ajuda o programa a encontrar e organizar estas periodicidades.
    @Override
    public int hashCode() {
        int resultado = 17;
        
        if (this.id != null) {
            resultado = 31 * resultado + this.id.hashCode();
        }

        if (this.designacao != null) {
            resultado = 31 * resultado + this.designacao.toLowerCase().hashCode();
        }

        return resultado;
    }

    // Mostra todos os dados da periodicidade numa única linha de texto.
    @Override
    public String toString(){
        return "Periodicidade [id=" + this.id + ", designacao=" + this.designacao + ", descricao=" + this.descricao + ", numeroDias=" + this.numeroDias + "]";
    }
}   
