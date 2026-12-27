package com.gestaofinanceira.service.validarnif;

import com.gestaofinanceira.config.IntegracoesConfig;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.gestaofinanceira.model.integracao.ConfiguracaoApi;

import java.io.IOException;
import java.io.StringReader;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import javax.swing.text.html.HTML;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.parser.ParserDelegator;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Consulta explícita de empresas. O pedido nunca é feito durante uma transação JDBC. */
public final class NifPt {
    private static final String URL = "https://www.nif.pt/";
    private static final Duration TEMPO = Duration.ofSeconds(10);
    private static final HttpClient CLIENTE = HttpClient.newBuilder().connectTimeout(TEMPO).build();

    // Só respostas completas, durante 10 minutos e sem gravar dados em disco.
    private record Consulta(Empresa empresa, long instante) {}
    private static final LinkedHashMap<String, Consulta> recentes = new LinkedHashMap<>();

    private NifPt() {}

    public static final class LimiteMinuto extends IllegalArgumentException {
        private static final long serialVersionUID = -2601022168644321406L;

        public LimiteMinuto() {
            super("Limite por minuto do nif.pt atingido. Tenta novamente mais tarde.");
        }
    }

    public static boolean empresa(String numero) {
        String nif = NifService.limpar(numero);
        if (!NifService.isNifPortuguesValido(nif)) return false;
        return switch (nif.substring(0, 2)) {
            case "45", "70", "71", "72", "74", "75", "77", "78", "79", "90", "91", "98", "99" -> true;
            default -> "568".indexOf(nif.charAt(0)) >= 0;
        };
    }

    public static Empresa consultar(String numero) {
        String nif = NifService.limpar(numero);
        if (!empresa(nif)) throw new IllegalArgumentException("Indica o NIF de uma empresa portuguesa.");
        ConfiguracaoApi config = IntegracoesConfig.carregarNif();
        if (!URL.equals(config.getUrl()) && !"https://www.nif.pt".equals(config.getUrl())) {
            throw new IllegalArgumentException("Configura o endereço https://www.nif.pt/ para consultar empresas.");
        }
        synchronized (recentes) {
            Consulta anterior = recentes.get(nif);
            if (anterior != null && System.nanoTime() - anterior.instante() < Duration.ofMinutes(10).toNanos()) {
                return anterior.empresa();
            }
        }
        String chave = URLEncoder.encode(config.getChave(), StandardCharsets.UTF_8);
        HttpRequest pedido = HttpRequest.newBuilder(URI.create(URL + "?json=1&q=" + nif + "&key=" + chave))
                .timeout(TEMPO).header("Accept", "application/json").GET().build();
        try {
            HttpResponse<String> resposta = CLIENTE.send(pedido, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resposta.statusCode() == 429) {
                throw new IllegalStateException("Limite de consultas do nif.pt atingido. Tenta mais tarde.");
            }
            if (resposta.statusCode() == 200) {
                Empresa empresa = interpretar(nif, resposta.body());
                if (empresa != null && !empresa.caePrincipal().isBlank()) {
                    synchronized (recentes) {
                        recentes.put(nif, new Consulta(empresa, System.nanoTime()));
                        if (recentes.size() > 64) recentes.remove(recentes.keySet().iterator().next());
                    }
                }
                return empresa;
            }
        } catch (HttpTimeoutException erro) {
            throw new IllegalStateException("O nif.pt demorou a responder. Tenta novamente ou preenche manualmente.");
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
        } catch (IOException erro) {
            // O endereço do pedido contém a chave. Não propagar a mensagem da rede.
        }
        throw new IllegalStateException("Não foi possível consultar nif.pt. Podes preencher os dados manualmente.");
    }

    static Empresa interpretar(String nif, String json) {
        try {
            JsonObject dados = JsonParser.parseString(json).getAsJsonObject();
            if (!"success".equals(dados.get("result").getAsString())) {
                // O serviço também comunica o limite num JSON com HTTP 200.
                if (texto(dados.get("message")).toLowerCase(java.util.Locale.ROOT).contains("limit per minute")) {
                    throw new LimiteMinuto();
                }
                throw new IllegalArgumentException("O nif.pt recusou o pedido. Verifica a configuração e a quota.");
            }
            if (dados.has("nif_validation") && !dados.get("nif_validation").getAsBoolean()) return null;
            if (dados.has("is_nif") && !dados.get("is_nif").getAsBoolean()) return null;
            JsonElement registos = dados.get("records");
            if (registos == null || !registos.isJsonObject() || !registos.getAsJsonObject().has(nif)) return null;
            JsonElement entrada = registos.getAsJsonObject().get(nif);
            if (!entrada.isJsonObject()) return null;
            JsonObject registo = entrada.getAsJsonObject();
            JsonElement numero = registo.get("nif");
            if (numero == null || !numero.isJsonPrimitive() || !nif.equals(numero.getAsString())) return null;
            String nome = texto(registo.get("title"));
            if (nome.isBlank()) return null;
            ArrayList<String> codigos = new ArrayList<String>();
            JsonElement principal = registo.get("cae_principal");
            boolean explicito = principal != null && !principal.isJsonNull()
                    && !(principal.isJsonPrimitive() && principal.getAsString().isBlank());
            JsonElement cae = registo.get("cae");
            // Sem indicação explícita, o primeiro é apenas uma sugestão.
            // Se o principal for inválido, nunca promover um secundário.
            JsonElement primeiro = cae != null && cae.isJsonArray() && cae.getAsJsonArray().size() > 0
                    ? cae.getAsJsonArray().get(0) : cae;
            String codigo = codigo(explicito ? principal : primeiro);
            if (!codigo.isEmpty()) codigos.add(codigo);
            if (cae != null && cae.isJsonArray()) {
                for (JsonElement item : cae.getAsJsonArray()) adicionar(codigos, item);
            } else {
                adicionar(codigos, cae);
            }
            return new Empresa(nif, nome, codigos, codigo, !explicito && codigos.size() > 1,
                    texto(registo.get("activity")), texto(registo.get("status")));
        } catch (com.google.gson.JsonParseException | IllegalStateException | UnsupportedOperationException
                 | NullPointerException erro) {
            throw new IllegalArgumentException("Resposta inválida do nif.pt. Podes preencher os dados manualmente.");
        }
    }

    private static String texto(JsonElement valor) {
        if (valor == null || !valor.isJsonPrimitive() || !valor.getAsJsonPrimitive().isString()) return "";
        String original = valor.getAsString();
        if (original.contains("<") || original.contains("&")) {
            StringBuilder limpo = new StringBuilder();
            try {
                new ParserDelegator().parse(new StringReader(original), new HTMLEditorKit.ParserCallback() {
                    @Override public void handleText(char[] texto, int pos) { limpo.append(texto); }
                    @Override public void handleSimpleTag(HTML.Tag tag, javax.swing.text.MutableAttributeSet attrs, int pos) {
                        if (tag == HTML.Tag.BR) limpo.append(' ');
                    }
                    @Override public void handleEndTag(HTML.Tag tag, int pos) {
                        if (tag.isBlock()) limpo.append(' ');
                    }
                }, true);
            } catch (IOException erro) {
                return "";
            }
            original = limpo.toString();
        }
        return original.replaceAll("[\\s\\p{Z}]+", " ").strip();
    }

    private static String codigo(JsonElement valor) {
        if (valor == null || !valor.isJsonPrimitive()) return "";
        String codigo = valor.getAsString().strip();
        if (codigo.matches("\\d{2}\\.\\d{3}")) codigo = codigo.replace(".", "");
        if (codigo.matches("\\d{4}")) codigo = "0" + codigo;
        return codigo.matches("\\d{5}") && !codigo.equals("00000") ? codigo : "";
    }

    private static void adicionar(List<String> codigos, JsonElement valor) {
        String codigo = codigo(valor);
        if (!codigo.isEmpty() && !codigos.contains(codigo)) codigos.add(codigo);
    }

    public static final class Empresa {
        private final String nif, nome, principal, atividade, estado;
        private final boolean inferido;
        private final List<String> codigos;

        private Empresa(String nif, String nome, List<String> codigos, String principal,
                        boolean inferido, String atividade, String estado) {
            this.nif = nif;
            this.nome = nome;
            this.codigos = List.copyOf(codigos);
            this.principal = principal;
            this.inferido = inferido;
            this.atividade = atividade;
            this.estado = estado;
        }

        public String nome() { return nome; }
        public String caePrincipal() { return principal; }
        public boolean principalInferido() { return inferido; }
        public String atividade() { return atividade; }
        public String estado() { return estado; }
        public List<String> codigos() { return codigos; }

        /** Uma alteração manual não herda a validação da resposta original. */
        public Fornecedor confirmar(String numero, String denominacao, String cae) {
            if (!nif.equals(NifService.limpar(numero)) || !nome.equals(denominacao) || !codigos.contains(cae)) {
                return null;
            }
            ConsultaNif resposta = pedido -> new ConsultaNif.DadosEmpresa(nome, cae);
            return new NifService(resposta).obterFornecedor(nif, new ArrayList<>());
        }
    }
}
