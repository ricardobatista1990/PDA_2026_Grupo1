package org.example.model.movimentos;

/**
 * FORNECEDOR — diagrama PK3 (caso de uso UC19 Validar fornecedor pelo NIF).
 *
 * O que é: a empresa que emitiu a fatura (ex.: Worten, Continente, EDP).
 * Identifica-se pelo NIF (9 dígitos).
 *
 * O método validarNif() só verifica se o NIF é um número português válido (contas do
 * dígito de controlo). Ir buscar o nome da empresa à API nif.pt é feito noutra parte do programa.
 *
 * Ligações: cada Movimento guarda o id do fornecedor em fornecedorId (0 = sem fornecedor).
 *
 * @author Ricardo Batista
 */
public class Fornecedor {

    // ---------- atributos (iguais ao diagrama de classes) ----------
    private int id;            
    private String nif;         // 9 dígitos, ex.: 503630330
    private String denominacao; // nome da empresa
    private String cae;         // código de atividade da empresa
    private boolean validado;   // true = confirmado na API nif.pt

    // ---------- construtores ----------

    /** Construtor vazio: cria o objeto sem dados (preenche-se depois com os set...). */
    public Fornecedor() {
    }

    /** Construtor com todos os dados, exceto o id (o id é dado pelo Gestor quando se grava). */
    public Fornecedor(String nif, String denominacao, String cae, boolean validado) {
        this.nif = nif;
        this.denominacao = denominacao;
        this.cae = cae;
        this.validado = validado;
    }

    // ---------- métodos do diagrama ----------

    /** Verifica se o NIF deste fornecedor é válido. */
    public boolean validarNif() {
        return nifValido(nif);
    }

    /**
     * Verifica se um NIF está bem escrito: tem de ter exatamente 9 algarismos (sem letras nem símbolos).
     * Ex.: "503630330" -> true;  "12345" -> false;  "50363033A" -> false
     *
     * @param nif o NIF a verificar
     * @return true se tiver 9 algarismos, false se não tiver
     */
    public static boolean nifValido(String nif) {
        if (nif == null || nif.length() != 9) {
            return false; // vazio, ou não tem 9 caracteres
        }
        for (int i = 0; i < 9; i++) {
            char c = nif.charAt(i);
            if (c < '0' || c > '9') {
                return false; // tem uma letra ou símbolo
            }
        }
        return true;
    }

    // ---------- getters e setters ----------

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getNif() {
        return nif;
    }

    public void setNif(String nif) {
        this.nif = nif;
    }

    public String getDenominacao() {
        return denominacao;
    }

    public void setDenominacao(String denominacao) {
        this.denominacao = denominacao;
    }

    public String getCae() {
        return cae;
    }

    public void setCae(String cae) {
        this.cae = cae;
    }

    public boolean isValidado() {
        return validado;
    }

    public void setValidado(boolean validado) {
        this.validado = validado;
    }

    /** Texto que aparece quando se mostra o objeto (por exemplo numa lista do ecrã). */
    @Override
    public String toString() {
        return denominacao + " (NIF " + nif + ")";
    }
}
