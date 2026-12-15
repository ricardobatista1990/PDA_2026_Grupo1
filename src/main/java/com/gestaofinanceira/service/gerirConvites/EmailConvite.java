package com.gestaofinanceira.service.gerirConvites;

import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.notificacao.TemplateNotificacao;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Monta e envia o e-mail de convite através do {@link NotificacaoService}.
 * <p>
 * Marcadores que o template pode usar: {@code {agregado}}, {@code {gestor}} e {@code {email}}.
 */
public class EmailConvite {

    public static final String MARCADOR_AGREGADO = "agregado";
    public static final String MARCADOR_GESTOR = "gestor";
    public static final String MARCADOR_EMAIL = "email";

    /**
     * Contrato mínimo para envio do e-mail de convite.
     * A implementação concreta pode ser ligada ao NotificacaoService quando essa
     * integração estiver disponível, através de uma referência a método.
     */
    @FunctionalInterface
    public interface EnvioEmail {
        void enviarEmail(String destinatario, TemplateNotificacao template, Map<String, String> valores);
    }

    private final EnvioEmail envioEmail;
    private final TemplateNotificacao templateConvite;

    public EmailConvite(EnvioEmail envioEmail, TemplateNotificacao templateConvite) {
        if (envioEmail == null) {
            throw new IllegalArgumentException("O serviço de envio de e-mail é obrigatório.");
        }
        if (templateConvite == null) {
            throw new IllegalArgumentException("O template do e-mail de convite é obrigatório.");
        }
        this.envioEmail = envioEmail;
        this.templateConvite = templateConvite;
    }

    /**
     * Envia o convite para o e-mail do convidado.
     *
     * @throws IllegalStateException se o serviço de e-mail ou o template estiverem desativados
     */
    public void enviar(Convite convite, Membro gestor) {
        Map<String, String> valores = new LinkedHashMap<>();
        valores.put(MARCADOR_AGREGADO, gestor.getAgregado().getNome());
        valores.put(MARCADOR_GESTOR, gestor.getUtilizador() == null ? "" : gestor.getUtilizador().getNome());
        valores.put(MARCADOR_EMAIL, convite.getEmail());
        envioEmail.enviarEmail(convite.getEmail(), templateConvite, valores);
    }
}
