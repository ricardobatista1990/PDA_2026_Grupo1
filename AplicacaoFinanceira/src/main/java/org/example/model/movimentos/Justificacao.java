package org.example.model.movimentos;

import java.time.LocalDateTime;

/**
 * JUSTIFICAÇÃO — diagrama PK3 (caso de uso UC22 Justificar movimento excecional).
 *
 * O que é: uma explicação para um gasto fora do normal (ex.: "carro avariou").
 * É sempre OPCIONAL: o utilizador justifica se quiser.
 * Tem um motivo escolhido de uma lista (MotivoJustificacao) e uma nota livre.
 *
 * Ligações a outras classes (pelo número de id):
 *   - movimentoId: o Movimento justificado (um movimento pode ter 0..* justificações);
 *   - motivoJustificacaoId: o motivo escolhido (IMPREVISTO, SAZONAL, ...).
 *
 * @author Ricardo Batista
 */
public class Justificacao {

    // ---------- atributos (iguais ao diagrama de classes) ----------
    private int id;                  
    private String nota;              // texto livre (opcional)
    private LocalDateTime data;       // quando foi justificado
    private int movimentoId;          // id do Movimento
    private int motivoJustificacaoId; // id do MotivoJustificacao

    // ---------- construtores ----------

    /** Construtor vazio: cria o objeto sem dados (preenche-se depois com os set...). */
    public Justificacao() {
    }

    /** Construtor com todos os dados, exceto o id (o id é dado pelo Gestor quando se grava). */
    public Justificacao(String nota, LocalDateTime data, int movimentoId, int motivoJustificacaoId) {
        this.nota = nota;
        this.data = data;
        this.movimentoId = movimentoId;
        this.motivoJustificacaoId = motivoJustificacaoId;
    }

    // ---------- getters e setters ----------

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getNota() {
        return nota;
    }

    public void setNota(String nota) {
        this.nota = nota;
    }

    public LocalDateTime getData() {
        return data;
    }

    public void setData(LocalDateTime data) {
        this.data = data;
    }

    public int getMovimentoId() {
        return movimentoId;
    }

    public void setMovimentoId(int movimentoId) {
        this.movimentoId = movimentoId;
    }

    public int getMotivoJustificacaoId() {
        return motivoJustificacaoId;
    }

    public void setMotivoJustificacaoId(int motivoJustificacaoId) {
        this.motivoJustificacaoId = motivoJustificacaoId;
    }

    /** Texto que aparece quando se mostra o objeto (por exemplo numa lista do ecrã). */
    @Override
    public String toString() {
        return nota;
    }
}
