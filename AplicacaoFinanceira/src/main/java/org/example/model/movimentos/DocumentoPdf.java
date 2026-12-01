package org.example.model.movimentos;

/**
 * DOCUMENTO PDF — diagrama PK3 (caso de uso UC18, registo por fatura).
 *
 * O que é: a fatura em PDF que o utilizador anexa a um movimento.
 * Guarda-se só o nome e o sítio (caminho) onde o ficheiro foi copiado.
 *
 * Ligações: movimentoId -> o Movimento a que pertence (um movimento tem 0 ou 1 PDF).
 *
 * @author Ricardo Batista
 */
public class DocumentoPdf {

    // ---------- atributos (iguais ao diagrama de classes) ----------
    private int id;             
    private String nomeFicheiro; // ex.: fatura_worten.pdf
    private String caminho;      // pasta onde o ficheiro foi guardado
    private int movimentoId;     // id do Movimento

    // ---------- construtores ----------

    /** Construtor vazio: cria o objeto sem dados (preenche-se depois com os set...). */
    public DocumentoPdf() {
    }

    /** Construtor com todos os dados, exceto o id (o id é dado pelo Gestor quando se grava). */
    public DocumentoPdf(String nomeFicheiro, String caminho, int movimentoId) {
        this.nomeFicheiro = nomeFicheiro;
        this.caminho = caminho;
        this.movimentoId = movimentoId;
    }

    // ---------- getters e setters ----------

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getNomeFicheiro() {
        return nomeFicheiro;
    }

    public void setNomeFicheiro(String nomeFicheiro) {
        this.nomeFicheiro = nomeFicheiro;
    }

    public String getCaminho() {
        return caminho;
    }

    public void setCaminho(String caminho) {
        this.caminho = caminho;
    }

    public int getMovimentoId() {
        return movimentoId;
    }

    public void setMovimentoId(int movimentoId) {
        this.movimentoId = movimentoId;
    }

    /** Texto que aparece quando se mostra o objeto (por exemplo numa lista do ecrã). */
    @Override
    public String toString() {
        return nomeFicheiro;
    }
}
