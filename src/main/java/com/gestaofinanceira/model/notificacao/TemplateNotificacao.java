package com.gestaofinanceira.model.notificacao;

import com.gestaofinanceira.model.EntidadeIdentificavel;
import com.gestaofinanceira.model.ValidacaoId;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import com.gestaofinanceira.model.integracao.Validavel;
import com.gestaofinanceira.model.integracao.ValidacaoException;

/**
 * Modelo de texto (assunto + conteúdo) usado para gerar as notificações de um
 * determinado tipo. Tabela: template_notificacao.
 */
public class TemplateNotificacao implements Validavel, Cloneable, EntidadeIdentificavel {

    // Limites das colunas
    public static final int MAX_ASSUNTO = 255;          // VARCHAR(255)
    public static final int MAX_CONTEUDO_BYTES = 65535; // TEXT do MySQL

    private Long id;                       // null enquanto não foi guardado na BD
    private TipoNotificacao tipoNotificacao;  // FK tipo_notificacao_id (guarda-se o objeto, não só o id)
    private String assunto;
    private String conteudo;
    private boolean ativo;

    /** Formulário "Novo template" vazio (ativo por omissão, como na BD). */
    public TemplateNotificacao() {
        this.id = null;
        this.ativo = true;
    }

    /** Novo template com dados já preenchidos (ainda sem id). */
    public TemplateNotificacao(TipoNotificacao tipoNotificacao, String assunto, String conteudo) {
        this();
        this.tipoNotificacao = tipoNotificacao;
        setAssunto(assunto);
        setConteudo(conteudo);
    }

    /** Template lido da BD (SELECT). O DAO é que constrói o TipoNotificacao a partir do tipo_notificacao_id. */
    public TemplateNotificacao(Long id, TipoNotificacao tipoNotificacao, String assunto,
                               String conteudo, boolean ativo) {
        setId(id);
        this.tipoNotificacao = tipoNotificacao;
        setAssunto(assunto);
        setConteudo(conteudo);
        this.ativo = ativo;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = ValidacaoId.atribuir(this.id, id);
    }

    public TipoNotificacao getTipoNotificacao() {
        return tipoNotificacao;
    }

    public void setTipoNotificacao(TipoNotificacao tipoNotificacao) {
        this.tipoNotificacao = tipoNotificacao;
    }

    public String getAssunto() {
        return assunto;
    }

    public void setAssunto(String assunto) {
        this.assunto = assunto == null ? null : assunto.trim();
    }

    public String getConteudo() {
        return conteudo;
    }

    public void setConteudo(String conteudo) {
        this.conteudo = conteudo == null ? null : conteudo.trim();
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

    @Override
    public void validar() throws ValidacaoException {
        if (tipoNotificacao == null) {
            throw new ValidacaoException("tipoNotificacao", "Escolha o tipo de notificação.");
        }
        if (tipoNotificacao.isNovo()) {
            // A FK só aceita tipos que já existem na BD
            throw new ValidacaoException("tipoNotificacao",
                    "O tipo de notificação ainda não foi guardado na base de dados.");
        }
        if (assunto == null || assunto.isEmpty()) {
            throw new ValidacaoException("assunto", "O campo 'assunto' é obrigatório.");
        }
        if (assunto.length() > MAX_ASSUNTO) {
            throw new ValidacaoException("assunto",
                    "O assunto não pode ter mais de " + MAX_ASSUNTO + " carateres.");
        }
        if (conteudo == null || conteudo.isEmpty()) {
            throw new ValidacaoException("conteudo", "O campo 'conteudo' é obrigatório.");
        }
        // O limite do TEXT é em bytes, e com acentos 1 caráter pode ocupar mais de 1 byte
        if (conteudo.getBytes(StandardCharsets.UTF_8).length > MAX_CONTEUDO_BYTES) {
            throw new ValidacaoException("conteudo", "O conteúdo é demasiado grande.");
        }
    }

    /**
     * Cópia para editar no formulário. O TipoNotificacao é partilhado de propósito:
     * é escolhido de uma lista existente e não é editado aqui.
     */
    @Override
    public TemplateNotificacao clone() {
        try {
            return (TemplateNotificacao) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e); // não acontece: a classe é Cloneable
        }
    }

    /** Iguais se forem do mesmo tipo e tiverem o mesmo assunto (a BD não define chave única). */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof TemplateNotificacao)) {
            return false;
        }
        TemplateNotificacao outro = (TemplateNotificacao) obj;
        return Objects.equals(tipoNotificacao, outro.tipoNotificacao)
                && Objects.equals(assunto, outro.assunto);
    }

    @Override
    public int hashCode() {
        return Objects.hash(tipoNotificacao, assunto);
    }

    /** Não inclui o conteúdo (pode ser muito longo). */
    @Override
    public String toString() {
        return "TemplateNotificacao{id=" + id + ", tipo=" + tipoNotificacao
                + ", assunto=" + assunto + ", ativo=" + ativo + "}";
    }
}