package com.gestaofinanceira.view;

import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.rendering.PDFRenderer;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/** Renderiza uma página de cada vez em memória, sem criar um PDF temporário. */
final class PreviaOrcamentoPdf {
    private final byte[] pdf;
    private final int indice;
    private final int total;
    private final Image imagem;

    PreviaOrcamentoPdf(byte[] pdf, int indice) throws IOException {
        this.pdf = pdf;
        this.indice = indice;
        try (var documento = Loader.loadPDF(pdf); var bytes = new ByteArrayOutputStream()) {
            total = documento.getNumberOfPages();
            var pagina = new PDFRenderer(documento).renderImage(indice, 1.5f);
            ImageIO.write(pagina, "png", bytes);
            imagem = new Image(new ByteArrayInputStream(bytes.toByteArray()));
        }
    }

    void mostrar(BorderPane vista, VBox painel, Label estado) {
        var pagina = new ImageView(imagem);
        pagina.setPreserveRatio(true);
        pagina.fitWidthProperty().bind(javafx.beans.binding.Bindings.min(painel.widthProperty(), 820));
        var anterior = new Button("Anterior");
        var seguinte = new Button("Seguinte");
        var numero = new Label("Página " + (indice + 1) + " de " + total);
        painel.getChildren().setAll(new HBox(12, anterior, numero, seguinte), pagina);
        ligar(vista, painel, estado, anterior, indice - 1);
        ligar(vista, painel, estado, seguinte, indice + 1);
    }

    private void ligar(BorderPane vista, VBox painel, Label estado, Button botao, int destino) {
        botao.getStyleClass().add("outline-button");
        ControlosView.acao(botao, () -> ControlosView.executarConta(vista, botao, estado,
                () -> new PreviaOrcamentoPdf(pdf, destino), previa -> previa.mostrar(vista, painel, estado)));
        botao.setDisable(destino < 0 || destino >= total);
    }
}
