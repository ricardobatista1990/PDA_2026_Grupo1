package com.gestaofinanceira.service.lerpdf;

import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.text.Normalizer;
import java.util.ArrayList;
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
        for (Indicio indicio : INDICIOS) {
            if (!indicio.palavras().matcher(normalizado).find()) continue;
            if (nome != null) return null;
            nome = indicio.rubrica();
        }
        return nome;
    }

    private static final String OUTRAS_DESPESAS = "Outras despesas";

    public boolean generica() {
        return OUTRAS_DESPESAS.equalsIgnoreCase(rubrica.getNome());
    }

    static Optional<ClassificacaoFatura> porHistorico(List<Rubrica> lista, Rubrica anterior) {
        if (anterior == null) return Optional.empty();
        // Não deixar uma sugestão genérica antiga esconder informação mais precisa.
        for (Rubrica item : lista) {
            if (item.equals(anterior) && gastoAtivo(item) && !OUTRAS_DESPESAS.equalsIgnoreCase(item.getNome())) {
                return Optional.of(new ClassificacaoFatura(item, "Histórico do fornecedor"));
            }
        }
        return Optional.empty();
    }

    public static Optional<ClassificacaoFatura> escolher(List<Rubrica> lista, String categoria,
            Rubrica anterior, Rubrica porCae, String indicio) {
        Optional<ClassificacaoFatura> historico = porHistorico(lista, anterior);
        if (historico.isPresent()) return historico;

        boolean especifica = categoria != null && !categoria.isBlank() && !"Outros".equalsIgnoreCase(categoria);
        List<Rubrica> daCategoria = new ArrayList<>();
        Rubrica peloTexto = null;
        Rubrica outras = null;
        for (Rubrica item : lista) {
            if (!gastoAtivo(item)) continue;
            if (OUTRAS_DESPESAS.equalsIgnoreCase(item.getNome())) {
                outras = item;
                continue;
            }
            if (item.getNome().equalsIgnoreCase(indicio)) peloTexto = item;
            if (especifica && !categoria.equalsIgnoreCase(item.getCategoriaCatalogo())) continue;
            if (item.equals(porCae)) return Optional.of(new ClassificacaoFatura(item, "Atividade do fornecedor"));
            if (especifica) daCategoria.add(item);
        }

        for (Rubrica item : daCategoria) {
            String nome = item.getNome();
            if (daCategoria.size() == 1 || nome.equalsIgnoreCase(categoria)
                    || nome.equalsIgnoreCase("Outras " + categoria) || nome.equalsIgnoreCase("Outros " + categoria)) {
                return Optional.of(new ClassificacaoFatura(item, "Categoria do CAE"));
            }
        }
        if (peloTexto != null) return Optional.of(new ClassificacaoFatura(peloTexto, "Texto da fatura"));
        if (outras == null) return Optional.empty();

        String origem = SERVICOS_CRIATIVOS.equals(indicio)
                ? SERVICOS_CRIATIVOS + " na fatura" : "Sem correspondência específica";
        return Optional.of(new ClassificacaoFatura(outras, origem));
    }

    private static boolean gastoAtivo(Rubrica rubrica) {
        return rubrica.isAtivo() && TipoRubrica.GASTO.equals(rubrica.getTipoRubrica().getDesignacao());
    }
}
