package com.gestaofinanceira.config;

import com.gestaofinanceira.config.IntegracoesConfig.EstadoLocal;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class IntegracoesConfigTest {
    @TempDir Path pasta;

    @Test
    void validaEmailMesmoQuandoFaltaNif() {
        Map<String, String> ambiente = Map.of("SMTP_HOST", "smtp.example.net", "SMTP_PORT", "587",
                "SMTP_AUTH", "LOGIN", "SMTP_ENCRYPTION", "STARTTLS",
                "SMTP_USERNAME", "teste@example.net", "SMTP_PASSWORD", "exemplo");
        EstadoLocal estado = IntegracoesConfig.verificar(pasta.resolve("local"), ambiente, new Properties());
        assertTrue(estado.smtpValido());
        assertFalse(estado.nifValido());
    }

    @Test
    void verificaRequisitosDoTransporteSemEnviarEmail() {
        HashMap<String, String> ambiente = new java.util.HashMap<>(Map.of("SMTP_HOST", "smtp.example.net", "SMTP_PORT", "465",
                "SMTP_AUTH", "PLAIN", "SMTP_ENCRYPTION", "SSL_TLS",
                "SMTP_USERNAME", "teste@example.net", "SMTP_PASSWORD", "exemplo"));
        Path ficheiro = pasta.resolve("local");
        assertTrue(IntegracoesConfig.verificar(ficheiro, ambiente, new Properties()).smtpValido());
        ambiente.put("SMTP_ENCRYPTION", "NENHUMA");
        assertFalse(IntegracoesConfig.verificar(ficheiro, ambiente, new Properties()).smtpValido());
        ambiente.put("SMTP_ENCRYPTION", "STARTTLS");
        ambiente.put("SMTP_AUTH", "CRAM_MD5");
        assertFalse(IntegracoesConfig.verificar(ficheiro, ambiente, new Properties()).smtpValido());
        ambiente.put("SMTP_AUTH", "LOGIN");
        ambiente.put("SMTP_USERNAME", "sem-endereco");
        assertFalse(IntegracoesConfig.verificar(ficheiro, ambiente, new Properties()).smtpValido());
    }

    @Test
    void configuracaoNifIndependenteDoEmailEComPrioridadeDoAmbiente() throws Exception {
        Path ficheiro = pasta.resolve("local");
        Files.writeString(ficheiro, "nif.url=https://example.net\nnif.chave=exemplo\nnif.limitePedidos=25\n");
        Properties sistema = new Properties();
        sistema.setProperty("nif.limitePedidos", "0");
        assertFalse(IntegracoesConfig.verificar(ficheiro, Map.of(), sistema).nifValido());
        Map<String, String> ambiente = Map.of("NIF_API_LIMITE_PEDIDOS", "10");
        EstadoLocal estado = IntegracoesConfig.verificar(ficheiro, ambiente, sistema);
        assertTrue(estado.nifValido());
        assertFalse(estado.smtpValido());
        assertThrows(IllegalStateException.class, () -> IntegracoesConfig.carregar(ficheiro, ambiente, sistema));
    }
}
