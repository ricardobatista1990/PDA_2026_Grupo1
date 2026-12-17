package com.gestaofinanceira.service.lerpdf;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/** OCR local opcional. Se não estiver disponível, OcrService permite a introdução manual. */
public final class LeitorPdfDigitalizado implements LeitorTextoPdf {
    @Override
    public String lerTexto(Path ficheiro) throws Exception {
        try (var pdf = Loader.loadPDF(ficheiro.toFile())) {
            var renderizador = new PDFRenderer(pdf);
            var texto = new StringBuilder();
            for (int i = 0; i < pdf.getNumberOfPages(); i++) {
                var pagina = pdf.getPage(i).getCropBox();
                float escala = Math.min(3f, 3000f / Math.max(pagina.getWidth(), pagina.getHeight()));
                var imagem = renderizador.renderImage(i, escala, ImageType.GRAY);
                Path png = Files.createTempFile("pda-fatura-", ".png");
                Path resultado = Path.of(png + ".txt");
                try {
                    ImageIO.write(imagem, "png", png.toFile());
                    var processo = new ProcessBuilder("tesseract", png.toString(), png.toString(), "-l", "por")
                            .redirectError(ProcessBuilder.Redirect.DISCARD).start();
                    if (!processo.waitFor(20, TimeUnit.SECONDS)) {
                        processo.destroyForcibly().waitFor();
                        return "";
                    }
                    if (processo.exitValue() != 0) return "";
                    texto.append(Files.readString(resultado)).append('\n');
                } finally {
                    Files.deleteIfExists(png);
                    Files.deleteIfExists(resultado);
                }
            }
            return texto.toString();
        }
    }
}
