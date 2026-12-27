package com.gestaofinanceira.service.exportarorcamento;

import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

/** Apresentação em A4 dos valores anuais e da repartição calculada pelo Model. */
final class OrcamentoPdf {
    private static final Color VERDE = new Color(0x005B55);
    private static final Color TINTA = new Color(0x172E43);
    private static final Color CINZA = new Color(0x506779);
    private static final Color FUNDO = new Color(0xEFF6F4);

    private final PDType0Font normal;
    private final PDType0Font destaque;

    private OrcamentoPdf(PDDocument documento) throws IOException {
        normal = fonte(documento, "Inter-Regular");
        destaque = fonte(documento, "Inter-SemiBold");
    }

    private static PDType0Font fonte(PDDocument documento, String nome) throws IOException {
        String caminho = "/com/gestaofinanceira/view/fonts/" + nome + ".ttf";
        try (InputStream dados = OrcamentoPdf.class.getResourceAsStream(caminho)) {
            if (dados == null) throw new IOException("Fonte indisponível.");
            return PDType0Font.load(documento, dados);
        }
    }

    static byte[] gerar(OrcamentoAnual plano, List<LinhaOrcamento> linhas, boolean meses) throws IOException {
        try (PDDocument documento = new PDDocument(); ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            OrcamentoPdf pdf = new OrcamentoPdf(documento);
            int indice = 0;
            while (indice < linhas.size()) {
                PDPage pagina = new PDPage(PDRectangle.A4);
                documento.addPage(pagina);
                try (PDPageContentStream folha = new PDPageContentStream(documento, pagina)) {
                    pdf.cabecalho(folha, plano, documento.getNumberOfPages(), meses);
                    int y = 714;
                    while (indice < linhas.size()) {
                        LinhaOrcamento linha = linhas.get(indice);
                        List<String> nome = pdf.dividirNome(linha.getRubrica().getNome());
                        int altura = (meses ? 118 : 40) + 15 * (nome.size() - 1);
                        if (y - altura < 42) break;
                        pdf.rubrica(folha, linha, nome, y, meses);
                        y -= altura;
                        indice++;
                    }
                }
            }
            documento.save(bytes);
            return bytes.toByteArray();
        }
    }

    private void cabecalho(PDPageContentStream folha, OrcamentoAnual plano, int pagina, boolean meses)
            throws IOException {
        texto(folha, destaque, 11, VERDE, 40, 794, "MARGEM");
        direita(folha, normal, 10, CINZA, 555, 794, ExportarOrcamentoService.nomeEstado(plano));
        texto(folha, destaque, 23, TINTA, 40, 758, "Orçamento de " + plano.getAno());
        texto(folha, normal, 10, CINZA, 40, 738, meses
                ? "Valores anuais e repartição mensal em euros" : "Valores anuais em euros");
        texto(folha, destaque, 9, CINZA, 50, 720, "Categoria");
        texto(folha, destaque, 9, CINZA, 330, 720, "Tipo");
        direita(folha, destaque, 9, CINZA, 545, 720, "Orçamentado (€)");
        direita(folha, normal, 9, CINZA, 555, 28, "Página " + pagina);
    }

    private List<String> dividirNome(String nome) throws IOException {
        ArrayList<String> partes = new ArrayList<String>();
        String resto = nome.replaceAll("\\s+", " ").strip();
        while (destaque.getStringWidth(resto) * 11 / 1000 > 270) {
            int fim = resto.length();
            while (destaque.getStringWidth(resto.substring(0, fim)) * 11 / 1000 > 270) fim--;
            int espaco = resto.lastIndexOf(' ', fim);
            if (espaco > 0) fim = espaco;
            partes.add(resto.substring(0, fim));
            resto = resto.substring(fim).stripLeading();
        }
        partes.add(resto);
        return partes;
    }

    private void rubrica(PDPageContentStream folha, LinhaOrcamento linha, List<String> nome, int y,
                         boolean meses) throws IOException {
        folha.setNonStrokingColor(FUNDO);
        folha.addRect(40, y - 15 * nome.size() - 13, 515, 15 * nome.size() + 13);
        folha.fill();
        texto(folha, normal, 9, CINZA, 330, y - 18, linha.getRubrica().getTipoRubrica().getDesignacao());
        direita(folha, destaque, 11, VERDE, 545, y - 18, FormatoCsv.dinheiro(linha.getValorPrevisto()) + " €");
        for (String parte : nome) {
            texto(folha, destaque, 11, TINTA, 50, y - 18, parte);
            y -= 15;
        }
        if (!meses) return;
        List<BigDecimal> valores = linha.getValoresMensais();
        for (int i = 0; i < valores.size(); i++) {
            int coluna = 119 + (i % 6) * 85;
            int topo = y - 29 - (i / 6) * 36;
            direita(folha, normal, 8, CINZA, coluna, topo, ExportarOrcamentoService.mes(i));
            direita(folha, normal, 9, TINTA, coluna, topo - 13, FormatoCsv.dinheiro(valores.get(i)));
        }
    }

    private static void direita(PDPageContentStream folha, PDType0Font fonte, int tamanho, Color cor,
                                float x, float y, String valor) throws IOException {
        texto(folha, fonte, tamanho, cor, x - fonte.getStringWidth(valor) * tamanho / 1000, y, valor);
    }

    private static void texto(PDPageContentStream folha, PDType0Font fonte, int tamanho, Color cor,
                              float x, float y, String valor) throws IOException {
        folha.beginText();
        folha.setFont(fonte, tamanho);
        folha.setNonStrokingColor(cor);
        folha.newLineAtOffset(x, y);
        folha.showText(valor);
        folha.endText();
    }
}
