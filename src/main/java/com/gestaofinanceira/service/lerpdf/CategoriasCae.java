package com.gestaofinanceira.service.lerpdf;

import com.gestaofinanceira.dao.rubrica.CategoriaCaeDao;
import com.gestaofinanceira.model.rubrica.Rubrica;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class CategoriasCae {
    private static final CategoriaCaeDao CATALOGO = new CategoriaCaeDao();

    private CategoriasCae() {}

    public record Sugestao(String categoria) {
        public List<Rubrica> correspondencias(List<Rubrica> gastosAtivos) {
            List<Rubrica> correspondencias = new ArrayList<>();
            for (Rubrica rubrica : gastosAtivos) {
                if (categoria.equalsIgnoreCase(rubrica.getCategoriaCatalogo())) {
                    correspondencias.add(rubrica);
                }
            }
            return List.copyOf(correspondencias);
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
        // Mantém a ordem original e evita procurar duas vezes o mesmo código.
        Set<String> codigos = new LinkedHashSet<>();
        codigos.add(principal);
        for (String alternativa : alternativas) {
            String codigoValido = normalizar(alternativa);
            if (!codigoValido.isEmpty()) codigos.add(codigoValido);
        }
        Map<String, String> mapa = CATALOGO.procurar(List.copyOf(codigos));
        if (mapa.containsKey(principal)) {
            return Optional.of(new Resultado(new Sugestao(mapa.get(principal)), false));
        }
        // Não escolher uma atividade ao acaso quando as categorias divergem.
        Set<String> categorias = new LinkedHashSet<>(mapa.values());
        if (categorias.size() != 1) return Optional.empty();
        return Optional.of(new Resultado(new Sugestao(categorias.iterator().next()), true));
    }

    private static String normalizar(String codigo) {
        if (codigo == null) return "";
        String cae = codigo.strip();
        if (cae.matches("[0-9]{4}")) return "0" + cae;
        return cae.matches("[0-9]{5}") ? cae : "";
    }
}
