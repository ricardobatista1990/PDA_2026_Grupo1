package com.gestaofinanceira.model.rubrica;

import com.gestaofinanceira.model.EntidadeIdentificavel;
import com.gestaofinanceira.model.ValidacaoId;

import java.util.Objects;

/**
 * getCategoria() deriva do tipo (M06). A classificação de faturas usa a categoria do catálogo SQL.
 */
public class Rubrica implements EntidadeIdentificavel {
    private Long id;
    private String nome;
    private TipoRubrica tipoRubrica;
    private boolean ativo;
    private final String categoriaCatalogo;

    public String getCategoriaCatalogo() { return categoriaCatalogo; }

    public Rubrica(String nome, TipoRubrica tipoRubrica) {
        this(null, nome, tipoRubrica, true);
    }

    public Rubrica(Long id, String nome, TipoRubrica tipoRubrica, boolean ativo) {
        this(id, nome, tipoRubrica, ativo, "");
    }

    public Rubrica(Long id, String nome, TipoRubrica tipoRubrica, boolean ativo, String categoriaCatalogo) {
        this.categoriaCatalogo = categoriaCatalogo == null ? "" : categoriaCatalogo.strip();
        ValidacaoId.validar(id);
        this.id = id;
        this.nome = validarTexto(nome, "O nome", 100);
        this.tipoRubrica = Objects.requireNonNull(tipoRubrica, "Indica o tipo da rubrica.");
        this.ativo = ativo;
    }

    /**
     * Construtor legado mantido para compatibilidade. A categoria recebida tem
     * de corresponder ao tipo; não é guardada como atributo independente.
     */
    @Deprecated
    public Rubrica(String nome, String categoria, TipoRubrica tipoRubrica) {
        this(nome, tipoRubrica);
        validarCategoriaLegada(categoria, tipoRubrica);
    }

    /** Construtor legado com ID primitivo, mantido por compatibilidade. */
    @Deprecated
    public Rubrica(long id, String nome, String categoria, TipoRubrica tipoRubrica) {
        this(Long.valueOf(id), nome, categoria, tipoRubrica, true);
    }

    /** Construtor legado completo, mantido por compatibilidade. */
    @Deprecated
    public Rubrica(Long id, String nome, String categoria, TipoRubrica tipoRubrica, boolean ativo) {
        this(id, nome, tipoRubrica, ativo);
        validarCategoriaLegada(categoria, tipoRubrica);
    }

    private static void validarCategoriaLegada(String categoria, TipoRubrica tipoRubrica) {
        Objects.requireNonNull(tipoRubrica, "Indica o tipo da rubrica.");
        String recebida = validarTexto(categoria, "A categoria", 100);
        if (!tipoRubrica.getCategoria().equalsIgnoreCase(recebida)) {
            throw new IllegalArgumentException("A categoria da rubrica tem de corresponder ao tipo: "
                    + tipoRubrica.getCategoria() + ".");
        }
    }

    private static String validarTexto(String valor, String campo, int maximo) {
        if (valor != null) {
            valor = valor.strip();
        }
        if (valor == null || valor.isBlank()
                || valor.codePointCount(0, valor.length()) > maximo) {
            throw new IllegalArgumentException(
                    campo + " deve ter entre 1 e " + maximo + " caracteres.");
        }
        return valor;
    }

    @Override
    public Long getId() {
        return id;
    }

    @Override
    public void setId(Long id) {
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        this.id = id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = validarTexto(nome, "O nome", 100);
    }

    public String getCategoria() {
        return tipoRubrica.getCategoria();
    }

    /**
     * Compatibilidade com código antigo: não permite editar a categoria;
     * só aceita o valor que já deriva do tipo associado.
     */
    @Deprecated
    public void setCategoria(String categoria) {
        validarCategoriaLegada(categoria, tipoRubrica);
    }

    public TipoRubrica getTipoRubrica() {
        return tipoRubrica;
    }

    public void setTipoRubrica(TipoRubrica tipoRubrica) {
        this.tipoRubrica = Objects.requireNonNull(tipoRubrica, "Indica o tipo da rubrica.");
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    @Override
    public boolean equals(Object objeto) {
        if (this == objeto) {
            return true;
        }
        if (!(objeto instanceof Rubrica outro)) {
            return false;
        }
        return getId() != null && getId().equals(outro.getId());
    }

    @Override
    public int hashCode() {
        return Rubrica.class.hashCode();
    }
}
