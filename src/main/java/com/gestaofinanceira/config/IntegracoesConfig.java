package com.gestaofinanceira.config;

import com.gestaofinanceira.model.integracao.ConfiguracaoApi;
import com.gestaofinanceira.model.integracao.ConfiguracaoServicoEmail;
import com.gestaofinanceira.model.integracao.MetodoAutenticacao;
import com.gestaofinanceira.model.integracao.MetodoEncriptacao;
import com.gestaofinanceira.model.integracao.ValidacaoException;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;

import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;

/**
 * Carrega localmente as configurações da API nif.pt e do servidor SMTP.
 * Não utiliza JDBC e nunca escreve credenciais nos logs.
 *
 * Prioridade: variáveis de ambiente, propriedades -D e, por fim,
 * ficheiro local integracoes.properties na raiz do projeto.
 */
public final class IntegracoesConfig {
    public static final String FICHEIRO_LOCAL = "integracoes.properties";

    private final ConfiguracaoApi configuracaoApi;
    private final ConfiguracaoServicoEmail configuracaoEmail;

    private IntegracoesConfig(ConfiguracaoApi configuracaoApi,
                              ConfiguracaoServicoEmail configuracaoEmail) {
        this.configuracaoApi = configuracaoApi;
        this.configuracaoEmail = configuracaoEmail;
    }

    /** Carrega a configuração usando o ficheiro integracoes.properties da pasta de execução. */
    public static IntegracoesConfig carregar() {
        return carregar(Path.of(FICHEIRO_LOCAL), System.getenv(), System.getProperties());
    }

    /**
     * Variante explícita para testes e para aplicações que tenham outra localização local.
     * O ficheiro pode não existir se todas as propriedades forem fornecidas pelo ambiente/JVM.
     */
    public static IntegracoesConfig carregar(Path ficheiro,
                                             Map<String, String> ambiente,
                                             Properties propriedadesSistema) {
        LeitorConfiguracao leitor = ler(ficheiro, ambiente, propriedadesSistema);
        return new IntegracoesConfig(criarConfiguracaoApi(leitor), criarConfiguracaoEmail(leitor));
    }

    /** Apenas o resultado das validações locais, sem credenciais nem chamadas externas. */
    public record EstadoLocal(boolean nifValido, boolean smtpValido) {}

    public static EstadoLocal verificar() {
        return verificar(Path.of(FICHEIRO_LOCAL), System.getenv(), System.getProperties());
    }

    static EstadoLocal verificar(Path ficheiro, Map<String, String> ambiente, Properties sistema) {
        LeitorConfiguracao leitor = ler(ficheiro, ambiente, sistema);
        boolean nifValido = true;
        boolean smtpValido = true;
        try {
            criarConfiguracaoApi(leitor);
        } catch (IllegalArgumentException | IllegalStateException erro) {
            nifValido = false;
        }
        try {
            validarEnvio(criarConfiguracaoEmail(leitor));
        } catch (IllegalArgumentException | IllegalStateException erro) {
            smtpValido = false;
        }
        return new EstadoLocal(nifValido, smtpValido);
    }

    private static LeitorConfiguracao ler(Path ficheiro, Map<String, String> ambiente, Properties propriedadesSistema) {
        if ("1".equals(System.getenv("PDA_DEMO_LOCAL"))) return new LeitorConfiguracao(new Properties(), Map.of(), new Properties());
        Objects.requireNonNull(ficheiro, "Indica o ficheiro de configuração.");
        Objects.requireNonNull(ambiente, "Indica as variáveis de ambiente.");
        Objects.requireNonNull(propriedadesSistema, "Indica as propriedades do sistema.");

        Properties locais = new Properties();
        if (Files.exists(ficheiro)) {
            try (Reader reader = Files.newBufferedReader(ficheiro, StandardCharsets.UTF_8)) {
                locais.load(reader);
            } catch (IOException | IllegalArgumentException erro) {
                throw new IllegalStateException("Não foi possível ler o ficheiro local de integrações.", erro);
            }
        }

        return new LeitorConfiguracao(locais, ambiente, propriedadesSistema);
    }

    /** A consulta de empresas é independente das definições de e-mail. */
    public static ConfiguracaoApi carregarNif() {
        return criarConfiguracaoApi(ler(Path.of(FICHEIRO_LOCAL), System.getenv(), System.getProperties()));
    }

    private static ConfiguracaoApi criarConfiguracaoApi(LeitorConfiguracao leitor) {
        String url = leitor.obrigatoria("nif.url", "NIF_API_URL");
        String chave = leitor.obrigatoria("nif.chave", "NIF_API_KEY");
        String segredo = leitor.opcional("nif.segredo", "NIF_API_SECRET");
        int limite = leitor.inteiro("nif.limitePedidos", "NIF_API_LIMITE_PEDIDOS");

        ConfiguracaoApi api = new ConfiguracaoApi("nif.pt", url, chave, segredo, limite);
        validar(api, "A configuração da API nif.pt é inválida.");
        return api;
    }

    public static String enderecoSuporte() {
        LeitorConfiguracao leitor = ler(Path.of(FICHEIRO_LOCAL), System.getenv(), System.getProperties());
        String email = leitor.opcional("suporte.email", "SUPORTE_EMAIL");
        if (email == null) return null;
        try {
            InternetAddress destino = new InternetAddress(email, true);
            destino.validate();
            return !destino.isGroup() && email.equals(destino.getAddress()) ? email : null;
        } catch (AddressException erro) {
            return null;
        }
    }

    public static ConfiguracaoServicoEmail carregarEmail() {
        ConfiguracaoServicoEmail email = criarConfiguracaoEmail(ler(Path.of(FICHEIRO_LOCAL), System.getenv(), System.getProperties()));
        validarEnvio(email);
        return email;
    }

    /** Requisitos do transporte SMTP da aplicação, sem abrir ligação ao servidor. */
    private static void validarEnvio(ConfiguracaoServicoEmail email) {
        if (email.getMetodoEncriptacao() == MetodoEncriptacao.NENHUMA) {
            throw new IllegalStateException("Configura STARTTLS ou SSL/TLS para enviar e-mail.");
        }
        if (email.getMetodoAutenticacao() == MetodoAutenticacao.CRAM_MD5) {
            throw new IllegalStateException("Configura LOGIN, PLAIN ou XOAUTH2 para enviar e-mail.");
        }
        try {
            InternetAddress remetente = new InternetAddress(email.getUtilizador(), true);
            remetente.validate();
            if (remetente.isGroup() || !email.getUtilizador().equals(remetente.getAddress())) {
                throw new IllegalArgumentException("Usa o endereço de e-mail do remetente como utilizador SMTP.");
            }
        } catch (AddressException erro) {
            throw new IllegalArgumentException("Indica um endereço de e-mail válido como utilizador SMTP.");
        }
    }

    private static ConfiguracaoServicoEmail criarConfiguracaoEmail(LeitorConfiguracao leitor) {
        String servidor = leitor.obrigatoria("smtp.servidor", "SMTP_HOST");
        int porta = leitor.inteiro("smtp.porta", "SMTP_PORT");
        MetodoAutenticacao autenticacao = enumPorDesignacao(
                MetodoAutenticacao.class,
                leitor.obrigatoria("smtp.autenticacao", "SMTP_AUTH"),
                "Método de autenticação SMTP desconhecido.");
        MetodoEncriptacao encriptacao = enumPorDesignacao(
                MetodoEncriptacao.class,
                leitor.obrigatoria("smtp.encriptacao", "SMTP_ENCRYPTION"),
                "Método de encriptação SMTP desconhecido.");
        String utilizador = leitor.obrigatoria("smtp.utilizador", "SMTP_USERNAME");
        String palavraPasse = leitor.obrigatoria("smtp.palavraPasse", "SMTP_PASSWORD");

        ConfiguracaoServicoEmail email = new ConfiguracaoServicoEmail(
                servidor, porta, autenticacao, encriptacao, utilizador, palavraPasse);
        validar(email, "A configuração do serviço de email é inválida.");
        return email;
    }

    private static <E extends Enum<E>> E enumPorDesignacao(Class<E> tipo, String valor, String mensagem) {
        for (E constante : tipo.getEnumConstants()) {
            String designacao;
            if (constante instanceof MetodoAutenticacao metodo) {
                designacao = metodo.getDesignacao();
            } else if (constante instanceof MetodoEncriptacao metodo) {
                designacao = metodo.getDesignacao();
            } else {
                continue;
            }
            if (designacao.equalsIgnoreCase(valor) || constante.name().equalsIgnoreCase(valor)) {
                return constante;
            }
        }
        throw new IllegalArgumentException(mensagem);
    }

    private static void validar(com.gestaofinanceira.model.integracao.Validavel configuracao,
                                String mensagem) {
        try {
            configuracao.validar();
        } catch (ValidacaoException erro) {
            throw new IllegalArgumentException(mensagem + " Campo: " + erro.getCampo() + ".", erro);
        }
    }

    public ConfiguracaoApi getConfiguracaoApi() {
        return configuracaoApi.clone();
    }

    public ConfiguracaoServicoEmail getConfiguracaoEmail() {
        return configuracaoEmail.clone();
    }

    private static final class LeitorConfiguracao {
        private final Properties locais;
        private final Map<String, String> ambiente;
        private final Properties sistema;

        private LeitorConfiguracao(Properties locais, Map<String, String> ambiente, Properties sistema) {
            this.locais = locais;
            this.ambiente = ambiente;
            this.sistema = sistema;
        }

        private String obter(String chave, String variavelAmbiente) {
            String valor = ambiente.get(variavelAmbiente);
            if (valor != null && !valor.isBlank()) return valor;
            if ("NIF_API_KEY".equals(variavelAmbiente)) {
                valor = ambiente.get("NIF_PT_API_KEY");
                if (valor != null && !valor.isBlank()) return valor;
            }
            valor = sistema.getProperty(chave);
            if (valor != null && !valor.isBlank()) return valor;
            valor = locais.getProperty(chave);
            return valor == null || valor.isBlank() ? null : valor;
        }

        private String obrigatoria(String chave, String variavelAmbiente) {
            String valor = obter(chave, variavelAmbiente);
            if (valor == null) {
                throw new IllegalStateException("Falta configurar '" + chave + "' (ou "
                        + variavelAmbiente + "). Consulta integracoes.properties.example.");
            }
            return valor;
        }

        private String opcional(String chave, String variavelAmbiente) {
            return obter(chave, variavelAmbiente);
        }

        private int inteiro(String chave, String variavelAmbiente) {
            String valor = obrigatoria(chave, variavelAmbiente);
            try {
                return Integer.parseInt(valor.trim());
            } catch (NumberFormatException erro) {
                throw new IllegalArgumentException("A propriedade '" + chave + "' tem de ser um número inteiro.");
            }
        }
    }
}
