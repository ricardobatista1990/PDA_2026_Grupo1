package com.gestaofinanceira.model.fornecedor;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import com.gestaofinanceira.model.integracao.Validavel;
import com.gestaofinanceira.model.integracao.ValidacaoException;

/**
 * Entidade (empresa) a quem se compra. Funciona também como cache dos NIF já
 * consultados na API externa (nif.pt). Tabela: fornecedor.
 *
 * Estados de validação:
 *  - não validado:          validado = false, validadoPorId = null
 *  - validado pela API:     validado = true,  validadoPorId = null
 *  - validado manualmente:  validado = true,  validadoPorId = id do Administrador
 */
public class Fornecedor implements Validavel, Cloneable, EntidadeIdentificavel {

    // Tamanhos das colunas VARCHAR
    public static final int MAX_NIF = 20;
    public static final int MAX_DENOMINACAO = 255;
    public static final int MAX_CAE = 10;

    private Long id;              // null enquanto não foi guardado na BD
    private String nif;              // UNIQUE
    private String denominacao;
    private String cae;
    private boolean validado;
    private Long validadoPorId;   // FK utilizador (Administrador); null = não validado ou validado pela API
    private boolean ativo;

    /** Formulário "Novo fornecedor" vazio (ativo e não validado, como na BD). */
    public Fornecedor() {
        this.id = null;
        this.validado = false;
        this.validadoPorId = null;
        this.ativo = true;
    }

    /** Novo fornecedor com dados já preenchidos (ainda sem id e por validar). */
    public Fornecedor(String nif, String denominacao, String cae) {
        this();
        setNif(nif);
        setDenominacao(denominacao);
        setCae(cae);
    }

    /** Fornecedor lido da BD (SELECT). */
    public Fornecedor(Long id, String nif, String denominacao, String cae, boolean validado,
                      Long validadoPorId, boolean ativo) {
        setId(id);
        setNif(nif);
        setDenominacao(denominacao);
        setCae(cae);
        this.validado = validado;
        setValidadoPorId(validadoPorId);
        this.ativo = ativo;
    }

    public Long getId() {
        return id;
    }

    /**
     * Atribui o id (o repositório chama-o depois do INSERT). Depois da primeira
     * atribuição o id não pode ser trocado nem apagado; repetir o mesmo valor é aceite.
     * Usar null num fornecedor que ainda não tem id não altera nada.
     */
    public void setId(Long id) {
        if (id == null) {
            if (this.id != null) {
                throw new IllegalStateException("O identificador já foi atribuído e não pode ser apagado.");
            }
            return;
        }
        if (id <= 0) {
            throw new IllegalArgumentException("O identificador deve ser positivo.");
        }
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser trocado.");
        }
        this.id = id;
    }

    public String getNif() {
        return nif;
    }

    /** Remove todos os espaços ("501 964 843" passa a "501964843"). */
    public void setNif(String nif) {
        String novoNif = null;
        if (nif != null) {
            novoNif = nif.replace(" ", "");
        }
        if (!java.util.Objects.equals(this.nif, novoNif)) {
            invalidar();
            this.nif = novoNif;
        }
    }

    public String getDenominacao() {
        return denominacao;
    }

    public void setDenominacao(String denominacao) {
        this.denominacao = denominacao == null ? null : denominacao.trim();
    }

    public String getCae() {
        return cae;
    }

    public void setCae(String cae) {
        this.cae = cae == null ? null : cae.trim();
    }

    public boolean isValidado() {
        return validado;
    }

    public void setValidado(boolean validado) {
        this.validado = validado;
    }

    public Long getValidadoPorId() {
        return validadoPorId;
    }

    /** null = não validado ou validado pela API; se indicado, o id tem de ser positivo. */
    public void setValidadoPorId(Long validadoPorId) {
        if (validadoPorId != null && validadoPorId <= 0) {
            throw new IllegalArgumentException("O identificador do administrador deve ser positivo.");
        }
        this.validadoPorId = validadoPorId;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    /** true se ainda não existe na base de dados (INSERT em vez de UPDATE). */
    public boolean isNovo() {
        return id == null;
    }

    // ---------- estados de validação ----------

    /** Os dados vieram da API externa: validado, sem Administrador associado. */
    public void validarPelaApi() {
        this.validado = true;
        this.validadoPorId = null;
    }

    /** Um Administrador confirmou os dados à mão. */
    public void validarManualmente(Long administradorId) {
        if (administradorId <= 0) {
            throw new IllegalArgumentException("O identificador do administrador deve ser positivo.");
        }
        // só altera o estado depois de o id estar validado
        this.validado = true;
        this.validadoPorId = administradorId;
    }

    /** Volta a "por validar". */
    public void invalidar() {
        this.validado = false;
        this.validadoPorId = null;
    }

    public boolean isValidadoManualmente() {
        return validado && validadoPorId != null;
    }

    public boolean isValidadoPelaApi() {
        return validado && validadoPorId == null;
    }

    // ---------- validação ----------

    @Override
    public void validar() throws ValidacaoException {
        if (nif == null || nif.isEmpty()) {
            throw new ValidacaoException("nif", "O NIF é obrigatório.");
        }
        if (nif.length() > MAX_NIF) {
            throw new ValidacaoException("nif", "O NIF não pode ter mais de " + MAX_NIF + " carateres.");
        }
        // Um NIF português (9 dígitos) tem dígito de controlo. Outros formatos (ex.: estrangeiros) não se verificam.
        if (tem9Digitos(nif) && !nifPortuguesValido(nif)) {
            throw new ValidacaoException("nif", "O NIF não é válido (dígito de controlo incorreto).");
        }
        if (denominacao == null || denominacao.isEmpty()) {
            throw new ValidacaoException("denominacao", "A denominação é obrigatória.");
        }
        if (denominacao.length() > MAX_DENOMINACAO) {
            throw new ValidacaoException("denominacao",
                    "A denominação não pode ter mais de " + MAX_DENOMINACAO + " carateres.");
        }
        if (cae == null || cae.isEmpty()) {
            throw new ValidacaoException("cae", "O CAE é obrigatório.");
        }
        if (cae.length() > MAX_CAE) {
            throw new ValidacaoException("cae", "O CAE não pode ter mais de " + MAX_CAE + " carateres.");
        }
        if (!validado && validadoPorId != null) {
            throw new ValidacaoException("validadoPorId",
                    "Só um fornecedor validado pode ter um Administrador associado.");
        }
    }

    /**
     * Confirma se um NIF de 9 dígitos tem o dígito de controlo certo
     * (soma ponderada dos 8 primeiros dígitos, módulo 11). Útil também no controller,
     * para avisar o utilizador antes de consultar a API.
     */
    public static boolean nifPortuguesValido(String nif) {
        if (nif == null || !tem9Digitos(nif)) {
            return false;
        }
        int soma = 0;
        for (int i = 0; i < 8; i++) {
            soma += (nif.charAt(i) - '0') * (9 - i);
        }
        int controlo = 11 - (soma % 11);
        if (controlo >= 10) {
            controlo = 0;
        }
        return controlo == nif.charAt(8) - '0';
    }

    private static boolean tem9Digitos(String texto) {
        if (texto.length() != 9) {
            return false;
        }
        for (int i = 0; i < texto.length(); i++) {
            if (texto.charAt(i) < '0' || texto.charAt(i) > '9') {
                return false;
            }
        }
        return true;
    }

    /** Cópia independente (Strings, Integer e primitivos são imutáveis): shallow copy basta. */
    @Override
    public Fornecedor clone() {
        try {
            return (Fornecedor) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e); // não acontece: a classe é Cloneable
        }
    }

    /**
     * Dois fornecedores são iguais se forem o mesmo objeto ou se tiverem o mesmo id.
     * Só usa o id (nunca atributos editáveis como o NIF): sem id, dois objetos são sempre
     * diferentes. Detetar um NIF repetido antes de guardar é papel do service/repository
     * (o SQL tem UNIQUE em nif).
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Fornecedor)) {
            return false;
        }
        Fornecedor outro = (Fornecedor) obj;
        return id != null && id.equals(outro.id);
    }

    /**
     * Constante de propósito: o id muda de null para um valor depois do INSERT e o NIF
     * pode ser editado, por isso nenhum dos dois serve para o hashCode. Assim o código
     * não muda ao longo da vida do objeto e um Fornecedor guardado num HashSet/HashMap
     * continua a ser encontrado depois de ser persistido.
     */
    @Override
    public int hashCode() {
        return Fornecedor.class.hashCode();
    }

    @Override
    public String toString() {
        return "Fornecedor{id=" + id + ", nif=" + nif + ", denominacao=" + denominacao + ", cae=" + cae
                + ", validado=" + validado + ", ativo=" + ativo + "}";
    }
}