package com.gestaofinanceira.service.lerpdf;

import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/** As sugestões referem sempre uma rubrica de gasto ativa do formulário. */
public record ClassificacaoFatura(Rubrica rubrica, String origem) {
    private record Indicio(String rubrica, Pattern palavras) {
        Indicio(String rubrica, String palavras) {
            this(rubrica, Pattern.compile("\\b(?:" + palavras + ")\\b"));
        }
    }

    private static final String SERVICOS_CRIATIVOS = "Serviços de design e fotografia";

    private static final List<Indicio> INDICIOS = List.of(
            // Exigir descrição de serviço ou quantidade faturada. Ignorar o website no rodapé.
            new Indicio(SERVICOS_CRIATIVOS, "(?:criacao|desenvolvimento) de (?:website|site|pagina web)"
                    + "|(?:shooting fotografico|sessao fotografica|reportagem fotografica)"
                    + "|website [0-9]+(?:[.,][0-9]+)? (?:un|unid|unidade)"),
            new Indicio("Educação", "isbn|livraria|editora|manual escolar|propinas"),
            new Indicio("Subscrições", "renovacao de dominio|alojamento web|subscricao (mensal|anual)"),
            new Indicio("Combustível", "gasolina (95|98)|gasoleo (simples|especial|aditivado)"),
            new Indicio("Eletricidade", "energia ativa|potencia contratada"),
            new Indicio("Água", "abastecimento de agua|consumo de agua"),
            new Indicio("Gás", "consumo de gas natural"),
            new Indicio("Saúde e farmácia", "farmacia|consulta medica"),
            new Indicio("Internet e telefone", "mensalidade de internet|servico telefonico"),
            new Indicio("Transportes públicos", "passe mensal|bilhete de comboio"));

    /** Não conservar o conteúdo do documento nem escolher entre indícios contraditórios. */
    static String indicio(String texto) {
        String normalizado = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        String nome = null;
        for (var indicio : INDICIOS) {
            if (!indicio.palavras().matcher(normalizado).find()) continue;
            if (nome != null) return null;
            nome = indicio.rubrica();
        }
        return nome;
    }

    public static Optional<ClassificacaoFatura> escolher(List<Rubrica> lista, String categoria,
            Rubrica anterior, Rubrica porCae, String textoPdf) {
        boolean especifica = categoria != null && !categoria.isBlank() && !"Outros".equalsIgnoreCase(categoria);
        var opcoes = lista.stream()
                .filter(r -> r.isAtivo() && TipoRubrica.GASTO.equals(r.getTipoRubrica().getDesignacao()))
                .filter(r -> !"Outras despesas".equalsIgnoreCase(r.getNome()))
                .filter(r -> !especifica || categoria.equalsIgnoreCase(r.getCategoriaCatalogo())).toList();
        for (var item : opcoes) {
            if (item.equals(anterior)) return Optional.of(new ClassificacaoFatura(item, "Histórico do fornecedor"));
        }
        for (var item : opcoes) {
            if (item.equals(porCae)) return Optional.of(new ClassificacaoFatura(item, "Atividade do fornecedor"));
        }
        for (var item : opcoes) {
            if (item.getNome().equalsIgnoreCase(textoPdf)) return Optional.of(new ClassificacaoFatura(item, "Texto da fatura"));
        }
        // O catálogo atual não tem uma rubrica própria para estes serviços.
        // Nunca usar a rubrica residual só por faltar o CAE ou por surgir no histórico.
        if (!especifica && SERVICOS_CRIATIVOS.equals(textoPdf)) {
            return lista.stream()
                    .filter(r -> r.isAtivo() && TipoRubrica.GASTO.equals(r.getTipoRubrica().getDesignacao()))
                    .filter(r -> "Outros".equalsIgnoreCase(r.getCategoriaCatalogo())
                            && "Outras despesas".equalsIgnoreCase(r.getNome()))
                    .findFirst().map(r -> new ClassificacaoFatura(r, SERVICOS_CRIATIVOS + " na fatura"));
        }
        if (!especifica) return Optional.empty();
        if (opcoes.size() == 1) return Optional.of(new ClassificacaoFatura(opcoes.get(0), "Categoria do CAE"));
        return opcoes.stream().filter(r -> r.getNome().equalsIgnoreCase(categoria)
                || r.getNome().equalsIgnoreCase("Outras " + categoria)
                || r.getNome().equalsIgnoreCase("Outros " + categoria))
                .findFirst().map(r -> new ClassificacaoFatura(r, "Categoria do CAE"));
    }
}
