package com.gestaofinanceira.service.validarnif;

import com.gestaofinanceira.config.IntegracoesConfig;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Consulta explícita de empresas. O pedido nunca é feito durante uma transação JDBC. */
public final class NifPt {
    private static final String URL = "https://www.nif.pt/";
    private static final Duration TEMPO = Duration.ofSeconds(10);
    private static final HttpClient CLIENTE = HttpClient.newBuilder().connectTimeout(TEMPO).build();

    private NifPt() {}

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
        var config = IntegracoesConfig.carregarNif();
        if (!URL.equals(config.getUrl()) && !"https://www.nif.pt".equals(config.getUrl())) {
            throw new IllegalArgumentException("Configura o endereço https://www.nif.pt/ para consultar empresas.");
        }
        String chave = URLEncoder.encode(config.getChave(), StandardCharsets.UTF_8);
        var pedido = HttpRequest.newBuilder(URI.create(URL + "?json=1&q=" + nif + "&key=" + chave))
                .timeout(TEMPO).header("Accept", "application/json").GET().build();
        try {
            var resposta = CLIENTE.send(pedido, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resposta.statusCode() == 200) return interpretar(nif, resposta.body());
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
        } catch (IOException erro) {
            // O endereço do pedido contém a chave. Não propagar a mensagem da rede.
        }
        throw new IllegalStateException("Não foi possível consultar nif.pt. Podes preencher os dados manualmente.");
    }

    static Empresa interpretar(String nif, String json) {
        try {
            var dados = JsonParser.parseString(json).getAsJsonObject();
            if (!"success".equals(dados.get("result").getAsString())) {
                throw new IllegalArgumentException("O nif.pt recusou o pedido. Verifica a configuração e a quota.");
            }
            if (dados.has("nif_validation") && !dados.get("nif_validation").getAsBoolean()) return null;
            if (dados.has("is_nif") && !dados.get("is_nif").getAsBoolean()) return null;
            var registos = dados.get("records");
            if (registos == null || !registos.isJsonObject() || !registos.getAsJsonObject().has(nif)) return null;
            var registo = registos.getAsJsonObject().get(nif).getAsJsonObject();
            if (!nif.equals(registo.get("nif").getAsString()) || !registo.has("title")
                    || !registo.get("title").isJsonPrimitive()) return null;
            String nome = registo.get("title").getAsString().strip();
            var codigos = new ArrayList<String>();
            var cae = registo.get("cae");
            if (cae != null && cae.isJsonArray()) {
                for (var item : cae.getAsJsonArray()) adicionar(codigos, item);
            } else {
                adicionar(codigos, cae);
            }
            if (nome.isBlank() || codigos.isEmpty()) return null;
            return new Empresa(nif, nome, codigos);
        } catch (com.google.gson.JsonParseException | IllegalStateException | UnsupportedOperationException
                 | NullPointerException erro) {
            throw new IllegalArgumentException("Resposta inválida do nif.pt. Podes preencher os dados manualmente.");
        }
    }

    private static void adicionar(List<String> codigos, JsonElement valor) {
        if (valor == null || !valor.isJsonPrimitive()) return;
        String codigo = valor.getAsString().strip();
        if (!codigo.isEmpty() && !codigos.contains(codigo)) codigos.add(codigo);
    }

    public static final class Empresa {
        private final String nif;
        private final String nome;
        private final List<String> codigos;

        private Empresa(String nif, String nome, List<String> codigos) {
            this.nif = nif;
            this.nome = nome;
            this.codigos = List.copyOf(codigos);
        }

        public String nome() { return nome; }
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
