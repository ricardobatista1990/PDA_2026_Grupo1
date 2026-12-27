package com.gestaofinanceira.service.lerpdf;

import com.gestaofinanceira.service.validarnif.NifService;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.multi.qrcode.QRCodeMultiReader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.rendering.PDFRenderer;

/** QR fiscal da AT. O campo A identifica o emitente e B identifica o adquirente. */
record QrFiscal(String nif, LocalDate data, BigDecimal total, String documento) {
    static Optional<QrFiscal> interpretar(String texto) {
        HashMap<String, String> campos = new HashMap<String, String>();
        for (String parte : texto.split("\\*")) {
            int pos = parte.indexOf(':');
            if (pos <= 0 || campos.put(parte.substring(0, pos), parte.substring(pos + 1)) != null) {
                return Optional.empty();
            }
        }
        String nif = campos.getOrDefault("A", "");
        String valor = campos.getOrDefault("O", "");
        if (!nif.matches("[0-9]{9}") || !NifService.isNifPortuguesValido(nif)
                || !Set.of("FT", "FS", "FR").contains(campos.getOrDefault("D", ""))
                || !"N".equals(campos.get("E")) || campos.getOrDefault("G", "").isBlank()
                || !valor.matches("[0-9]{1,16}\\.[0-9]{2}")) return Optional.empty();
        try {
            LocalDate data = LocalDate.parse(campos.getOrDefault("F", ""), DateTimeFormatter.BASIC_ISO_DATE);
            return Optional.of(new QrFiscal(nif, data, new BigDecimal(valor), campos.get("G").strip()));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    static Set<QrFiscal> ler(PDDocument doc) throws IOException {
        Set<QrFiscal> encontrados = new HashSet<>();
        PDFRenderer renderer = new PDFRenderer(doc);
        // Limitar a resolução mesmo em páginas com dimensões fora do habitual.
        for (int i = 0; i < doc.getNumberOfPages(); i++) {
            PDRectangle caixa = doc.getPage(i).getCropBox();
            float lado = Math.max(caixa.getWidth(), caixa.getHeight());
            if (!(lado > 0)) continue;
            BufferedImage img = renderer.renderImage(i, Math.min(3f, 2300f / lado));
            int w = img.getWidth(), h = img.getHeight();
            RGBLuminanceSource fonte = new RGBLuminanceSource(w, h, img.getRGB(0, 0, w, h, null, 0, w));
            BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(fonte));
            try {
                Result[] resultados = new QRCodeMultiReader().decodeMultiple(bitmap, Map.of(DecodeHintType.TRY_HARDER, true));
                for (Result resultado : resultados) {
                    interpretar(resultado.getText()).ifPresent(encontrados::add);
                    if (encontrados.size() > 1) return encontrados;
                }
            } catch (ReaderException ignorado) {
                // Página sem QR legível.
            }
        }
        return encontrados;
    }
}
