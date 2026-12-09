package com.gestaofinanceira.model.justificacaoemotivo;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import com.gestaofinanceira.model.movimentos.Movimento;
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
public class Justificacao implements EntidadeIdentificavel {

    private Long id;                               // null = ainda nao gravada na BD
    private Movimento movimento;                   // cada justificacao pertence a 1 movimento
    private MotivoJustificacao motivoJustificacao; // cada justificacao tem 1 motivo
    private String nota;                           // opcional (TEXT na BD); null = sem nota
    private LocalDateTime data;

    /** Construtor para uma justificacao NOVA (data e hora atuais). */
    public Justificacao(Movimento movimento, MotivoJustificacao motivoJustificacao, String nota) {
        this(null, movimento, motivoJustificacao, nota, LocalDateTime.now());
    }

    /** Construtor completo (usado, por exemplo, ao ler da base de dados). O id pode ser null. */
    public Justificacao(Long id, Movimento movimento, MotivoJustificacao motivoJustificacao,
                        String nota, LocalDateTime data) {
        ValidacaoId.validar(id);
        setId(id);
        setMovimento(movimento);
        setMotivoJustificacao(motivoJustificacao);
        setNota(nota);
        setData(data);
    }

    // ---------- Getters e setters ----------

    public Long getId() { return id; }

    public void setId(Long id) {
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        this.id = id;
    }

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
        String texto = null;
        if (nota != null && !nota.isBlank()) {
            texto = nota.trim();
            if (texto.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 65_535) {
                throw new IllegalArgumentException("A nota excede o limite de 65 535 bytes.");
            }
        }
        this.nota = texto;
    }

    public LocalDateTime getData() { return data; }

    public void setData(LocalDateTime data) {
        if (data == null) {
            throw new IllegalArgumentException("A data da justificacao e obrigatoria.");
        }
        this.data = data;
    }

    // ---------- Metodos herdados de Object ----------

    /**
     * Duas justificacoes sao iguais se tiverem o mesmo id atribuido.
     * Sem id, so sao iguais a si proprias.
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof Justificacao)) return false;
        Justificacao outra = (Justificacao) obj;
        return id != null && id.equals(outra.id);
    }

    /**
     * Valor constante por classe, para o hashCode nao mudar quando o id e atribuido
     * (um HashSet deixaria de encontrar o objeto). Ver a nota no DocumentoPdf.
     */
    @Override
    public int hashCode() {
        return Justificacao.class.hashCode();
    }

    @Override
    public String toString() {
        return "Justificacao{id=" + id + ", motivo="
                + motivoJustificacao.getDesignacao() + ", data=" + data + "}";
    }
}