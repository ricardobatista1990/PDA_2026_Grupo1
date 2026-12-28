package com.gestaofinanceira.service.exportarorcamento;

import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.service.AmbienteExportacao;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

/** Apresentação em A4 dos valores anuais e da repartição calculada pelo Model. */
final class OrcamentoPdf {
    private static final int TOPO_TABELA = 680;
    private static final Color TINTA = new Color(0x17191D);
    private static final Color CINZA = new Color(0x59666F);
    private final AmbienteExportacao ambiente;
    private final NumberFormat montante = NumberFormat.getNumberInstance(Locale.forLanguageTag("pt-PT"));
    private final PDType0Font normal;
    private final PDType0Font destaque;
    private final PDType0Font marca;
    private final PDType0Font titulo;

    private OrcamentoPdf(PDDocument documento, AmbienteExportacao ambiente) throws IOException {
        this.ambiente = ambiente;
        montante.setMinimumFractionDigits(2);
        montante.setMaximumFractionDigits(2);
        normal = fonte(documento, "Inter-Regular");
        destaque = fonte(documento, "Inter-SemiBold");
        marca = fonte(documento, "PlusJakartaSans-SemiBold");
        titulo = fonte(documento, "Poppins-SemiBold");
    }

    private String valor(BigDecimal euros) {
        return montante.format(euros).replace('\u00a0', ' ').replace('\u202f', ' ');
    }

    private static PDType0Font fonte(PDDocument documento, String nome) throws IOException {
        String caminho = "/com/gestaofinanceira/view/fonts/" + nome + ".ttf";
        try (InputStream dados = OrcamentoPdf.class.getResourceAsStream(caminho)) {
            if (dados == null) throw new IOException("Fonte indisponível.");
            return PDType0Font.load(documento, dados);
        }
    }

    static byte[] gerar(OrcamentoAnual plano, List<LinhaOrcamento> linhas, boolean meses,
                        AmbienteExportacao ambiente) throws IOException {
        try (PDDocument documento = new PDDocument(); ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            OrcamentoPdf pdf = new OrcamentoPdf(documento, ambiente);
            documento.getDocumentInformation().setTitle("Orçamento de " + plano.getAno() + " · " + ambiente.nome());
            documento.getDocumentInformation().setCreator("margem.");
            int indice = 0;
            while (indice < linhas.size()) {
                PDPage pagina = new PDPage(PDRectangle.A4);
                documento.addPage(pagina);
                try (PDPageContentStream folha = new PDPageContentStream(documento, pagina)) {
                    pdf.cabecalho(folha, plano, documento.getNumberOfPages(), meses);
                    int y = TOPO_TABELA;
                    while (indice < linhas.size()) {
                        LinhaOrcamento linha = linhas.get(indice);
                        List<String> nome = pdf.dividirNome(linha.getRubrica().getNome());
                        int altura = (meses ? 118 : 40) + 15 * (nome.size() - 1);
                        if (y - altura < 46) {
                            if (y == TOPO_TABELA) throw new IOException("O nome da categoria não cabe numa página.");
                            break;
                        }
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
        folha.setNonStrokingColor(ambiente.navegacao());
        folha.addRect(0, 776, PDRectangle.A4.getWidth(), PDRectangle.A4.getHeight() - 776);
        folha.fill();
        texto(folha, marca, 22, Color.WHITE, 40, 806, "margem.");
        folha.setNonStrokingColor(ambiente.acao());
        folha.addRect(40, 790, 76, 3);
        folha.fill();
        direita(folha, destaque, 11, Color.WHITE, 555, 812, ambiente.nome());
        direita(folha, normal, 10, Color.WHITE, 555, 794, ExportarOrcamentoService.estadoApresentacao(plano));

        texto(folha, titulo, 21, TINTA, 40, 740, "Orçamento de " + plano.getAno());
        texto(folha, normal, 10, CINZA, 40, 720, meses
                ? "Valores anuais e repartição mensal em euros" : "Valores anuais em euros");
        texto(folha, destaque, 9, CINZA, 50, 690, "Tipo");
        texto(folha, destaque, 9, CINZA, 153, 690, "Categoria");
        direita(folha, destaque, 9, CINZA, 545, 690, "Orçamentado (€)");
        folha.setNonStrokingColor(new Color(0xD9E2E8));
        folha.addRect(40, 45, 515, 1);
        folha.fill();
        direita(folha, normal, 9, CINZA, 555, 26, "Página " + pagina);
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
        folha.setNonStrokingColor(ambiente.fundo());
        folha.addRect(40, y - 15 * nome.size() - 13, 515, 15 * nome.size() + 13);
        folha.fill();
        texto(folha, normal, 9, CINZA, 50, y - 18, linha.getRubrica().getTipoRubrica().getDesignacao());
        direita(folha, destaque, 11, ambiente.navegacao(), 545, y - 18, valor(linha.getValorPrevisto()) + " €");
        for (String parte : nome) {
            texto(folha, destaque, 11, TINTA, 153, y - 18, parte);
            y -= 15;
        }
        if (!meses) return;
        List<BigDecimal> valores = linha.getValoresMensais();
        for (int i = 0; i < valores.size(); i++) {
            int coluna = 119 + (i % 6) * 85;
            int topo = y - 29 - (i / 6) * 36;
            direita(folha, normal, 8, CINZA, coluna, topo, ExportarOrcamentoService.mes(i));
            direita(folha, normal, 9, TINTA, coluna, topo - 13, valor(valores.get(i)));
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
