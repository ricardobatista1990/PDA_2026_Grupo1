package com.gestaofinanceira.service.lerpdf;

import java.nio.file.Path;

/**
 * Peça que tira o texto de um PDF.
 * <p>
 * Há duas formas (relatório v15, "Bibliotecas de OCR"):
 * <ul>
 *   <li><b>PDF digital</b> (fatura eletrónica): o texto já lá está; lê-se diretamente (Apache PDFBox);</li>
 *   <li><b>PDF digitalizado</b> (fotografia/scan): é uma imagem; é preciso OCR (Tesseract/Tess4J).</li>
 * </ul>
 * O {@link OcrService} recebe uma peça de cada tipo. O leitor digital da View usa PDFBox.
 * A leitura de imagens depende de um leitor OCR configurado.
 */
public interface LeitorTextoPdf {

    /**
     * Lê o texto do PDF.
     *
     * @param ficheiro caminho do PDF
     * @return o texto encontrado (pode ser vazio se não houver texto)
     * @throws Exception se não for possível ler o ficheiro
     */
    String lerTexto(Path ficheiro) throws Exception;
}
