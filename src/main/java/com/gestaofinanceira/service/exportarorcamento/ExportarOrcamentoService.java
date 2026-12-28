package com.gestaofinanceira.service.exportarorcamento;

import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.service.AmbienteExportacao;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Exportar orçamentos para Excel (PK2 · UC17 · RF-REL-03).
 * <p>
 * Gera um ficheiro <b>.csv</b> que o Excel e o LibreOffice abrem diretamente (RNF-POR-01).
 * Uma linha por rubrica de cada orçamento, com o <b>valor anual</b> (como está guardado
 * em {@code linha_orcamento} — M18).
 * <p>
 * Se se pedirem os meses, as 12 colunas mensais são <b>calculadas</b> a partir do anual
 * (anual/12, ao cêntimo, a soma dá sempre o anual) e <b>não são guardadas</b>.
 */
public class ExportarOrcamentoService {

    private static final String[] MESES = {
            "Jan", "Fev", "Mar", "Abr", "Mai", "Jun", "Jul", "Ago", "Set", "Out", "Nov", "Dez"
    };

    /**
     * Monta o conteúdo do CSV.
     *
     * @param orcamentos   orçamentos a exportar (os inativos/eliminados são ignorados)
     * @param linhas       linhas carregadas (só entram as dos orçamentos indicados)
     * @param incluirMeses {@code true} para acrescentar as 12 colunas mensais calculadas
     * @return o texto do CSV (começa pela marca UTF-8 para o Excel mostrar bem os acentos)
     */
    public String exportarOrcamentos(List<OrcamentoAnual> orcamentos, List<LinhaOrcamento> linhas, boolean incluirMeses) {
        if (orcamentos == null || linhas == null) {
            throw new IllegalArgumentException("As listas de orçamentos e de linhas são obrigatórias.");
        }
        StringBuilder csv = new StringBuilder(FormatoCsv.BOM_UTF8);
        csv.append(cabecalho(incluirMeses));

        for (OrcamentoAnual orcamento : ordenarPorAno(orcamentos)) {
            for (LinhaOrcamento linha : linhasDoPlano(orcamento, linhas)) {
                csv.append(linhaCsv(orcamento, linha, incluirMeses));
            }
        }
        return csv.toString();
    }

    private static List<LinhaOrcamento> linhasDoPlano(OrcamentoAnual plano, List<LinhaOrcamento> linhas) {
        return linhas.stream().filter(linhaOrcamento -> linhaOrcamento != null && mesmo(linhaOrcamento.getOrcamentoAnual(), plano)).toList();
    }

    /** O ecrã exporta um só ano. A pré-visualização usa os mesmos bytes do PDF. */
    public byte[] gerarPdf(OrcamentoAnual plano, List<LinhaOrcamento> linhas, boolean incluirMeses) {
        return gerarPdf(plano, linhas, incluirMeses, AmbienteExportacao.PESSOAL);
    }

    public byte[] gerarPdf(OrcamentoAnual plano, List<LinhaOrcamento> linhas, boolean incluirMeses, AmbienteExportacao ambiente) {
        if (plano == null || !plano.isAtivo() || linhas == null || ambiente == null) {
            throw new IllegalArgumentException("Escolhe um orçamento ativo.");
        }
        List<LinhaOrcamento> selecionadas = new ArrayList<>(linhasDoPlano(plano, linhas));
        // A tabela do orçamento começa pelos gastos. Preserva a ordem dentro de cada tipo.
        selecionadas.sort(java.util.Comparator.comparing(linha ->
                TipoRubrica.RENDIMENTO.equals(linha.getRubrica().getTipoRubrica().getDesignacao())));
        if (selecionadas.isEmpty()) throw new IllegalArgumentException("Sem categorias para exportar.");
        try {
            return OrcamentoPdf.gerar(plano, selecionadas, incluirMeses, ambiente);
        } catch (IOException erro) {
            throw new IllegalStateException("Não foi possível gerar o PDF.", erro);
        }
    }

    public Path guardarPdf(byte[] pdf, Path ficheiro) {
        try {
            return Files.write(ficheiro, pdf);
        } catch (IOException erro) {
            throw new IllegalStateException("Não foi possível guardar o PDF.", erro);
        }
    }

    /**
     * Grava o CSV num ficheiro (por exemplo {@code orcamentos.csv}).
     *
     * @throws IllegalStateException se não for possível escrever o ficheiro
     */
    public Path guardar(String conteudoCsv, Path ficheiro) {
        if (conteudoCsv == null || ficheiro == null) {
            throw new IllegalArgumentException("O conteúdo e o ficheiro são obrigatórios.");
        }
        try {
            return Files.writeString(ficheiro, conteudoCsv, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível guardar o ficheiro " + ficheiro + ".", e);
        }
    }

    // ------------------------------------------------------------------ auxiliares

    static String mes(int indice) {
        return MESES[indice];
    }

    private static String cabecalho(boolean incluirMeses) {
        List<String> colunas = new ArrayList<>();
        colunas.add("Ano");
        colunas.add("Estado");
        colunas.add("Categoria");
        colunas.add("Tipo");
        colunas.add("Orçamentado");
        if (incluirMeses) {
            for (String mes : MESES) {
                colunas.add(mes);
            }
        }
        return FormatoCsv.linha(colunas.toArray(new String[0]));
    }

    private static String linhaCsv(OrcamentoAnual orcamento, LinhaOrcamento linha, boolean incluirMeses) {
        List<String> celulas = new ArrayList<>();
        celulas.add(String.valueOf(orcamento.getAno()));
        celulas.add(nomeEstado(orcamento));
        celulas.add(FormatoCsv.texto(linha.getRubrica().getNome()));
        celulas.add(FormatoCsv.texto(linha.getRubrica().getTipoRubrica() == null
                ? "" : linha.getRubrica().getTipoRubrica().getDesignacao()));
        celulas.add(FormatoCsv.dinheiro(linha.getValorPrevisto()));
        if (incluirMeses) {
            for (BigDecimal valorMes : linha.getValoresMensais()) {
                celulas.add(FormatoCsv.dinheiro(valorMes));
            }
        }
        return FormatoCsv.linha(celulas.toArray(new String[0]));
    }

    /** Texto comum ao resumo no ecrã e no documento. O CSV mantém os estados curtos. */
    public static String estadoApresentacao(OrcamentoAnual plano) {
        if (plano.isFechado()) return "Fechado";
        return plano.isConfirmado() ? "Orçamento confirmado · edição bloqueada" : "Em preparação";
    }

    static String nomeEstado(OrcamentoAnual orcamento) {
        if (orcamento.isFechado()) {
            return "Fechado";
        }
        if (orcamento.isConfirmado()) {
            return "Confirmado";
        }
        return "Rascunho";
    }

    /** Ordena por ano (do mais antigo para o mais recente) e tira os inativos, sem mexer na lista original. */
    private static List<OrcamentoAnual> ordenarPorAno(List<OrcamentoAnual> orcamentos) {
        List<OrcamentoAnual> ordenados = new ArrayList<>();
        for (OrcamentoAnual orcamento : orcamentos) {
            if (orcamento == null || !orcamento.isAtivo()) {
                continue;
            }
            int posicao = 0;
            while (posicao < ordenados.size() && ordenados.get(posicao).getAno() <= orcamento.getAno()) {
                posicao++;
            }
            ordenados.add(posicao, orcamento);
        }
        return ordenados;
    }

    private static boolean mesmo(Object a, Object b) {
        return a == b || (a != null && a.equals(b));
    }
}
