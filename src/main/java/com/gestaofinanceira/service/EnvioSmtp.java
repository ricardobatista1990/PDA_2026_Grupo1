package com.gestaofinanceira.service;

import com.gestaofinanceira.model.integracao.ConfiguracaoServicoEmail;

import java.util.Properties;

import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

final class EnvioSmtp {
    private EnvioSmtp() {}

    static void enviar(ConfiguracaoServicoEmail config, NotificacaoService.EmailEnviado email) {
        Properties smtp = new Properties();
        smtp.setProperty("mail.smtp.host", config.getServidor());
        smtp.setProperty("mail.smtp.port", String.valueOf(config.getPorta()));
        smtp.setProperty("mail.smtp.auth", "true");
        smtp.setProperty("mail.smtp.auth.mechanisms", config.getMetodoAutenticacao().getDesignacao());
        smtp.setProperty("mail.smtp.connectiontimeout", "5000");
        smtp.setProperty("mail.smtp.timeout", "10000");
        smtp.setProperty("mail.smtp.writetimeout", "10000");
        smtp.setProperty("mail.smtp.ssl.checkserveridentity", "true");
        switch (config.getMetodoEncriptacao()) {
            case SSL_TLS -> smtp.setProperty("mail.smtp.ssl.enable", "true");
            case STARTTLS -> {
                smtp.setProperty("mail.smtp.starttls.enable", "true");
                smtp.setProperty("mail.smtp.starttls.required", "true");
            }
            case NENHUMA -> throw new IllegalStateException("Configura STARTTLS ou SSL/TLS para enviar e-mail.");
        }
        try {
            MimeMessage mensagem = new MimeMessage(Session.getInstance(smtp));
            mensagem.setFrom(new InternetAddress(config.getUtilizador(), true));
            InternetAddress destino = new InternetAddress(email.getDestinatario(), true);
            if (destino.isGroup()) throw new IllegalArgumentException("Indica um único endereço de e-mail.");
            mensagem.setRecipient(Message.RecipientType.TO, destino);
            mensagem.setSubject(email.getAssunto(), "UTF-8");
            mensagem.setText(email.getConteudo(), "UTF-8");
            Transport.send(mensagem, config.getUtilizador(), config.getPalavraPasse());
        } catch (MessagingException erro) {
            // A resposta do servidor pode conter dados privados.
            throw new IllegalStateException("Falha no envio por e-mail. Verifica a configuração SMTP.");
        }
    }
}
