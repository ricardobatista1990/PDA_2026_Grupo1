package com.gestaofinanceira.service.lerpdf;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.IOException;
import java.nio.file.Path;

/** Extrai a camada de texto de um PDF. A interpretação continua no OcrService. */
public final class LeitorPdfDigital implements LeitorTextoPdf {
    @Override
    public String lerTexto(Path ficheiro) throws IOException {
        try (var documento = Loader.loadPDF(ficheiro.toFile())) {
            return new PDFTextStripper().getText(documento);
        }
    }
}
