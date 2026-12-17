package com.gestaofinanceira.view;

import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.service.lerpdf.RegistoFaturaService;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.stage.FileChooser;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Supplier;

/** Só associa o ficheiro local depois de confirmar a partilha do caminho. */
final class DocumentoView {
    private final Button escolher;
    private final Label nome;
    private final RegistoFaturaService faturas;
    private Path ficheiro;
    private Runnable aoAnexar = () -> {};

    void aoAnexar(Runnable acao) {
        aoAnexar = acao;
    }

    DocumentoView(BorderPane vista, ContaController conta, Movimento original, Path anterior) {
        escolher = (Button) vista.lookup("#movement-pdf");
        nome = (Label) escolher.getParent().lookup(".label");
        escolher.setDisable(true);
        faturas = conta.usaPersistencia() ? conta.servicos().faturas : null;
        if (faturas == null) return;
        if (original == null) {
            ativarSelecao(vista, anterior);
            return;
        }
        ControlosView.carregar(vista, nome,
                () -> faturas.consultarReferenciaPdf(original.getAgregado().getId(), original.getId()),
                referencia -> {
                    if (referencia.isPresent()) nome.setText(referencia.get().nomeFicheiro() + " · ficheiro no computador de origem");
                    else ativarSelecao(vista, anterior);
                });
    }

    private void ativarSelecao(BorderPane vista, Path anterior) {
        selecionar(anterior);
        ControlosView.acao(escolher, () -> {
            if (ficheiro != null) {
                selecionar(null);
                return;
            }
            var seletor = new FileChooser();
            seletor.setTitle("Associar um PDF ao movimento");
            seletor.getExtensionFilters().add(new FileChooser.ExtensionFilter("Documento PDF", "*.pdf", "*.PDF"));
            var pdf = seletor.showOpenDialog(vista.getScene().getWindow());
            if (pdf == null) return;
            var aviso = new Alert(Alert.AlertType.CONFIRMATION);
            aviso.initOwner(vista.getScene().getWindow());
            aviso.setHeaderText("Guardar a referência ao PDF com o movimento?");
            aviso.setContentText("A base de dados receberá o nome e o caminho completo ao guardares o movimento. "
                    + "O ficheiro permanece neste computador.\n\n" + pdf.getAbsolutePath());
            if (aviso.showAndWait().orElse(null) == ButtonType.OK) {
                selecionar(pdf.toPath());
                aoAnexar.run();
            }
        });
    }

    private void selecionar(Path pdf) {
        ficheiro = pdf;
        nome.setText(pdf == null ? "Nenhum ficheiro anexado" : pdf.getFileName().toString());
        escolher.setText(pdf == null ? "Escolher PDF" : "Retirar PDF");
    }

    Path ficheiro() {
        return ficheiro;
    }

    Movimento guardar(Supplier<Movimento> operacao) {
        if (ficheiro == null) return operacao.get();
        if (!Files.isRegularFile(ficheiro) || !Files.isReadable(ficheiro)) {
            throw new IllegalArgumentException("O PDF já não está disponível. Escolhe novamente o ficheiro.");
        }
        return faturas.guardarComDocumento(operacao, ficheiro.getFileName().toString(), ficheiro.toString());
    }
}
