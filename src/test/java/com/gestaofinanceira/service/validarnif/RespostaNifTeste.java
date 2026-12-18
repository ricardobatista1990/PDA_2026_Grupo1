package com.gestaofinanceira.service.validarnif;

/** Respostas simuladas para testar o formulário sem consumir a quota da API. */
public final class RespostaNifTeste {
    private RespostaNifTeste() {}

    public static NifPt.Empresa variasAtividades(String nif, String... codigos) {
        String json = """
                {"result":"success","records":{"%s":{"nif":"%s","title":"Empresa de teste","cae":%s}}}
                """.formatted(nif, nif, new com.google.gson.Gson().toJson(codigos));
        return NifPt.interpretar(nif, json);
    }
}
