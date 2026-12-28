package com.gestaofinanceira.service;

import com.gestaofinanceira.config.IntegracoesConfig;
import com.gestaofinanceira.model.integracao.ConfiguracaoServicoEmail;
import com.gestaofinanceira.model.notificacao.TemplateNotificacao;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Usa SMTP na aplicação e uma caixa em memória nos testes isolados. */
public class NotificacaoService {
    public static final String ASSUNTO_SUPORTE = "Margem — Pedido de suporte";

    private final ConfiguracaoServicoEmail configuracao;
    private final boolean smtp;
    private final Clock relogio;
    private final List<EmailEnviado> enviados;

    /**
     * @param configuracao configuração do servidor de e-mail (obrigatória)
     */
    public NotificacaoService(ConfiguracaoServicoEmail configuracao) {
        this(configuracao, Clock.systemDefaultZone());
    }

    /**
     * @param configuracao configuração do servidor de e-mail (obrigatória)
     * @param relogio      relógio usado na data de envio (útil para testes)
     */
    public NotificacaoService(ConfiguracaoServicoEmail configuracao, Clock relogio) {
        this(configuracao, relogio, false);
    }

    public static NotificacaoService paraSmtp() {
        return new NotificacaoService(IntegracoesConfig.carregarEmail(), Clock.systemDefaultZone(), true);
    }

    private NotificacaoService(ConfiguracaoServicoEmail configuracao, Clock relogio, boolean smtp) {
        this.smtp = smtp;
        if (configuracao == null) {
            throw new IllegalArgumentException("A configuração do serviço de e-mail é obrigatória.");
        }
        if (relogio == null) {
            throw new IllegalArgumentException("O relógio é obrigatório.");
        }
        this.configuracao = configuracao;
        this.relogio = relogio;
        this.enviados = new ArrayList<>();
    }

    /**
     * Envia um e-mail a partir de um template, trocando cada marcador {@code {chave}} pelo valor indicado.
     *
     * @param destinatario endereço de e-mail do destinatário
     * @param template     template ativo (assunto + conteúdo)
     * @param valores      valores dos marcadores (pode ser {@code null} se o template não tiver marcadores)
     * @return o e-mail enviado
     * @throws IllegalArgumentException se o destinatário ou o template faltarem
     * @throws IllegalStateException    se o serviço de e-mail ou o template estiverem inativos
     */
    public EmailEnviado enviarEmail(String destinatario, TemplateNotificacao template, Map<String, String> valores) {
        if (destinatario == null || destinatario.trim().isEmpty()) {
            throw new IllegalArgumentException("O destinatário é obrigatório.");
        }
        if (template == null) {
            throw new IllegalArgumentException("O modelo da notificação é obrigatório.");
        }
        if (!configuracao.isAtivo()) {
            throw new IllegalStateException("O serviço de e-mail está desativado.");
        }
        if (!template.isAtivo()) {
            throw new IllegalStateException("O modelo da notificação está desativado.");
        }

        String assunto = preencher(template.getAssunto(), valores);
        String conteudo = preencher(template.getConteudo(), valores);
        return entregar(destinatario, assunto, conteudo);
    }

    public void enviarSuporte(String destino, String contacto, String mensagem) {
        entregar(destino, ASSUNTO_SUPORTE, "Contacto para resposta: " + contacto + "\n\n" + mensagem);
    }

    private EmailEnviado entregar(String destinatario, String assunto, String conteudo) {
        EmailEnviado email = new EmailEnviado(destinatario.trim(), assunto, conteudo, LocalDateTime.now(relogio));
        if (smtp) {
            EnvioSmtp.enviar(configuracao, email);
        } else {
            enviados.add(email);
        }
        return email;
    }

    /**
     * @return lista só de leitura com os e-mails enviados (do mais antigo para o mais recente)
     */
    public List<EmailEnviado> getEmailsEnviados() {
        return Collections.unmodifiableList(enviados);
    }

    /**
     * @return o último e-mail enviado, ou {@code null} se ainda não foi enviado nenhum
     */
    public EmailEnviado getUltimoEmail() {
        if (enviados.isEmpty()) {
            return null;
        }
        return enviados.get(enviados.size() - 1);
    }

    private static String preencher(String texto, Map<String, String> valores) {
        if (texto == null || valores == null) {
            return texto;
        }
        String resultado = texto;
        for (Map.Entry<String, String> entrada : valores.entrySet()) {
            String valor = entrada.getValue() == null ? "" : entrada.getValue();
            resultado = resultado.replace("{" + entrada.getKey() + "}", valor);
        }
        return resultado;
    }

    /**
     * E-mail já montado e "enviado" (guardado na caixa de saída em memória).
     */
    public static final class EmailEnviado {

        private final String destinatario;
        private final String assunto;
        private final String conteudo;
        private final LocalDateTime dataEnvio;

        public EmailEnviado(String destinatario, String assunto, String conteudo, LocalDateTime dataEnvio) {
            this.destinatario = destinatario;
            this.assunto = assunto;
            this.conteudo = conteudo;
            this.dataEnvio = dataEnvio;
        }

        public String getDestinatario() {
            return destinatario;
        }

        public String getAssunto() {
            return assunto;
        }

        public String getConteudo() {
            return conteudo;
        }

        public LocalDateTime getDataEnvio() {
            return dataEnvio;
        }

        @Override
        public String toString() {
            // Não mostra o conteúdo (pode ter o código de recuperação)
            return "EmailEnviado{destinatario=" + destinatario + ", assunto=" + assunto
                    + ", dataEnvio=" + dataEnvio + '}';
        }
    }
}
