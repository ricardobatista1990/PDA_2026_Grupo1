package com.gestaofinanceira.service.recuperarpassword;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static com.gestaofinanceira.service.recuperarpassword.RecuperacaoPasswordService.lerConfiguracaoChave;
import static org.junit.jupiter.api.Assertions.*;

class ConfiguracaoRecuperacaoTest {
    @TempDir Path casa;

    private Properties sistema(String nome) {
        Properties opcoes = new Properties();
        opcoes.setProperty("os.name", nome);
        opcoes.setProperty("user.home", casa.toString());
        return opcoes;
    }

    private void guardar(String pasta, String valor) throws IOException {
        Path destino = Files.createDirectories(casa.resolve(pasta).resolve("PDA"));
        Files.writeString(destino.resolve("recuperacao.key"), valor);
    }

    @Test
    void noMacUsaOMesmoFicheiroComOuSemLancador() throws IOException {
        Properties mac = sistema("Mac OS X");
        guardar("Library/Application Support", "local\r\n");
        assertEquals("local", lerConfiguracaoChave(mac, Map.of()));
        var ambiente = Map.of("RECUPERACAO_OTP_HMAC_SECRET", "equipa");
        assertEquals("equipa", lerConfiguracaoChave(mac, ambiente));
        mac.setProperty("recuperacao.otp.hmac.secret", "java");
        assertEquals("java", lerConfiguracaoChave(mac, ambiente));
    }

    @Test
    void windowsRespeitaAppDataMesmoForaDaPastaDoUtilizador() throws IOException {
        Properties windows = sistema("Windows 11");
        guardar("AppData/Roaming", "padrao");
        guardar("Perfil alternativo", "alternativa");
        assertEquals("padrao", lerConfiguracaoChave(windows, Map.of()));
        assertEquals("alternativa", lerConfiguracaoChave(windows,
                Map.of("APPDATA", casa.resolve("Perfil alternativo").toString())));
    }

    @Test
    void ficheiroAusenteOuVazioDaErroSemCriarChave() throws IOException {
        Properties linux = sistema("Linux");
        assertThrows(IllegalStateException.class, () -> lerConfiguracaoChave(linux, Map.of()));
        assertFalse(Files.exists(casa.resolve(".config/PDA/recuperacao.key")));
        guardar(".config", "  \n");
        assertThrows(IllegalStateException.class, () -> lerConfiguracaoChave(linux, Map.of()));
    }
}
