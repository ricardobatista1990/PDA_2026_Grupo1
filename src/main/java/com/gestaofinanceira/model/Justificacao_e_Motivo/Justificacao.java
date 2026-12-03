package com.gestaofinanceira.model.Justificacao_e_Motivo;

import java.time.LocalDateTime;

/**
 * Justificacao de um movimento, feita com um motivo pre-definido e, opcionalmente, uma nota.
 * Tabela SQL: justificacao (id, movimento_id, motivo_justificacao_id, nota, data)
 *
 * Regras (cartao M09):
 *  - Movimento e motivo sao obrigatorios.
 *  - A nota e opcional.
 *  - A data e obrigatoria. Num objeto novo, fica a data e hora atuais.
 *  - O SQL nao impede que um movimento tenha varias justificacoes. Essa restricao
 *    so se acrescenta depois de validar a multiplicidade com o relatorio.
 */
public class Justificacao {

    private int id;                          // 0 = ainda nao gravada na BD
    private Movimento movimento;             // associacao: cada justificacao pertence a 1 movimento
    private MotivoJustificacao motivoJustificacao; // associacao: cada justificacao tem 1 motivo
    private String nota;                     // opcional (TEXT na BD); null = sem nota
    private LocalDateTime data;

    /** Construtor para uma justificacao NOVA (data e hora atuais). */
    public Justificacao(Movimento movimento, MotivoJustificacao motivoJustificacao, String nota) {
        this(0, movimento, motivoJustificacao, nota, LocalDateTime.now());
    }

    /** Construtor completo (usado, por exemplo, ao ler da base de dados). */
    public Justificacao(int id, Movimento movimento, MotivoJustificacao motivoJustificacao,
                        String nota, LocalDateTime data) {
        this.id = id;
        setMovimento(movimento);
        setMotivoJustificacao(motivoJustificacao);
        setNota(nota);
        setData(data);
    }

    // ---------- Getters e setters ----------

    public int getId() { return id; }

    public void setId(int id) { this.id = id; }

    public Movimento getMovimento() { return movimento; }

    public void setMovimento(Movimento movimento) {
        if (movimento == null) {
            throw new IllegalArgumentException("A justificacao tem de pertencer a um movimento.");
        }
        this.movimento = movimento;
    }

    public MotivoJustificacao getMotivoJustificacao() { return motivoJustificacao; }

    public void setMotivoJustificacao(MotivoJustificacao motivoJustificacao) {
        if (motivoJustificacao == null) {
            throw new IllegalArgumentException("A justificacao tem de ter um motivo.");
        }
        this.motivoJustificacao = motivoJustificacao;
    }

    public String getNota() { return nota; }

    /** Nota opcional: texto vazio ou so com espacos fica como null. */
    public void setNota(String nota) {
        this.nota = (nota == null || nota.isBlank()) ? null : nota.trim();
    }

    public LocalDateTime getData() { return data; }

    public void setData(LocalDateTime data) {
        if (data == null) {
            throw new IllegalArgumentException("A data da justificacao e obrigatoria.");
        }
        this.data = data;
    }

    // ---------- Metodos herdados de Object ----------

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof Justificacao)) return false;
        Justificacao outra = (Justificacao) obj;
        return id != 0 && id == outra.id;   // so compara ids de objetos ja gravados
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(id);
    }

    @Override
    public String toString() {
        return "Justificacao{id=" + id + ", motivo="
                + motivoJustificacao.getDesignacao() + ", data=" + data + "}";
    }
}
