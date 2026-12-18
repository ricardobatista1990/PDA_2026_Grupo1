package com.gestaofinanceira.service.lerpdf;

import com.gestaofinanceira.dao.rubrica.CategoriaCaeDao;
import com.gestaofinanceira.model.rubrica.Rubrica;

import java.util.List;
import java.util.Optional;

public final class CategoriasCae {
    private static final CategoriaCaeDao CATALOGO = new CategoriaCaeDao();

    private CategoriasCae() {}

    public record Sugestao(String categoria) {
        public List<Rubrica> correspondencias(List<Rubrica> gastosAtivos) {
            return gastosAtivos.stream()
                    .filter(item -> categoria.equalsIgnoreCase(item.getCategoriaCatalogo()))
                    .toList();
        }
    }

    public static Optional<Sugestao> sugerir(String codigo) {
        return classificar(codigo, List.of()).map(Resultado::sugestao);
    }

    public record Resultado(Sugestao sugestao, boolean alternativa) {}

    /** Só considerar outras atividades quando o fornecedor não indicou um CAE principal. */
    public static Optional<Resultado> classificar(String codigo, List<String> alternativas) {
        String principal = normalizar(codigo);
        if (principal.isEmpty()) return Optional.empty();
        var codigos = java.util.stream.Stream.concat(java.util.stream.Stream.of(principal),
                        alternativas.stream().map(CategoriasCae::normalizar))
                .filter(c -> !c.isEmpty()).distinct().toList();
        var mapa = CATALOGO.procurar(codigos);
        if (mapa.containsKey(principal)) {
            return Optional.of(new Resultado(new Sugestao(mapa.get(principal)), false));
        }
        // Não escolher uma atividade ao acaso quando as categorias divergem.
        var categorias = mapa.values().stream().distinct().toList();
        if (categorias.size() != 1) return Optional.empty();
        return Optional.of(new Resultado(new Sugestao(categorias.get(0)), true));
    }

    private static String normalizar(String codigo) {
        if (codigo == null) return "";
        String cae = codigo.strip();
        if (cae.matches("[0-9]{4}")) return "0" + cae;
        return cae.matches("[0-9]{5}") ? cae : "";
    }
}
