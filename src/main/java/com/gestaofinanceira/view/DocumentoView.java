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

/** A leitura é independente da autorização para guardar o anexo. */
final class DocumentoView {
    private final Button escolher;
    private final Button retirar;
    private final Label estado;
    private final RegistoFaturaService faturas;
    private boolean podeAssociar;
    private Path ficheiro;

    DocumentoView(BorderPane vista, ContaController conta, Movimento original, Path anterior) {
        escolher = (Button) vista.lookup("#movement-pdf");
        retirar = (Button) vista.lookup("#movement-pdf-remove");
        estado = (Label) vista.lookup("#movement-ocr-status");
        faturas = conta.usaPersistencia() ? conta.servicos().faturas : null;
        podeAssociar = faturas != null;
        retirar.managedProperty().bind(retirar.visibleProperty());
        ControlosView.acao(retirar, () -> selecionar(null));
        escolher.setDisable(false);
        escolher.setTooltip(null);
        selecionar(anterior);
        if (original != null && faturas != null) {
            escolher.setDisable(true);
            ControlosView.carregar(vista, estado,
                    () -> faturas.consultarReferenciaPdf(original.getAgregado().getId(), original.getId()),
                    referencia -> {
                        podeAssociar = referencia.isEmpty();
                        escolher.setDisable(false);
                        if (referencia.isPresent()) {
                            selecionar(null);
                            estado.setText(referencia.get().nomeFicheiro() + " · A leitura de outro PDF mantém este anexo.");
                        } else selecionar(anterior);
                    });
        }
    }

    void selecionar(Path pdf) {
        ficheiro = pdf;
        retirar.setVisible(pdf != null);
        estado.setText(pdf != null ? "Anexo a guardar · " + pdf.getFileName()
                : podeAssociar ? "Podes ler sem associar o ficheiro. Revê os valores antes de aplicar."
                : "Apenas leitura. Revê os valores antes de aplicar.");
    }

    private static Path escolherPdf(BorderPane vista, String titulo) {
        var seletor = new FileChooser();
        seletor.setTitle(titulo);
        seletor.getExtensionFilters().add(new FileChooser.ExtensionFilter("Documento PDF", "*.pdf", "*.PDF"));
        var pdf = seletor.showOpenDialog(vista.getScene().getWindow());
        return pdf == null ? null : pdf.toPath();
    }

    Path escolherParaLeitura(BorderPane vista) {
        var pdf = escolherPdf(vista, "Escolher uma fatura");
        if (pdf == null || !podeAssociar) return pdf;
        var ler = new ButtonType(ficheiro == null ? "Só ler" : "Ler e manter o anexo anterior");
        var associar = new ButtonType(ficheiro == null ? "Ler e associar" : "Ler e substituir o anexo");
        var aviso = new Alert(Alert.AlertType.CONFIRMATION,
                "Ao associar, guardas uma cópia na base de dados (até 10 MB). "
                + "Quem puder consultar o movimento poderá abrir o PDF.\n\n" + pdf.getFileName(), ler, associar, ButtonType.CANCEL);
        aviso.initOwner(vista.getScene().getWindow());
        aviso.setGraphic(null);
        aviso.getDialogPane().getStylesheets().add(DocumentoView.class.getResource("margem.css").toExternalForm());
        aviso.getDialogPane().getStyleClass().add("margem");
        aviso.getDialogPane().lookupButton(associar).getStyleClass().add("action-button");
        aviso.getDialogPane().lookupButton(ler).getStyleClass().add("outline-button");
        aviso.setHeaderText("Como queres usar este PDF?");
        var resposta = aviso.showAndWait().orElse(ButtonType.CANCEL);
        if (resposta == ButtonType.CANCEL) return null;
        if (resposta == associar) selecionar(pdf);
        return pdf;
    }

    static void ligarAbertura(BorderPane vista, RegistoFaturaService faturas, Movimento movimento) {
        var abrir = (Button) vista.lookup("#movement-open-pdf");
        var estado = (Label) vista.lookup("#movement-document-status");
        abrir.setVisible(true);
        abrir.setManaged(true);
        record DocumentoLocal(String nome, Path caminho) {}
        ControlosView.acao(abrir, () -> ControlosView.executar(vista, abrir, estado,
                () -> {
                    var referencia = faturas.consultarReferenciaPdf(movimento.getAgregado().getId(), movimento.getId())
                            .orElseThrow(() -> new IllegalStateException("Este movimento já não tem um PDF."));
                    if (referencia.partilhado()) {
                        var bytes = faturas.consultarConteudoPdf(movimento.getAgregado().getId(), movimento.getId());
                        try {
                            var copia = Files.createTempFile("margem-", ".pdf");
                            copia.toFile().deleteOnExit();
                            return new DocumentoLocal(referencia.nomeFicheiro(), Files.write(copia, bytes));
                        } catch (java.io.IOException erro) {
                            throw new IllegalStateException("Não foi possível preparar a cópia temporária.", erro);
                        }
                    }
                    return new DocumentoLocal(referencia.nomeFicheiro(), caminhoLocal(referencia));
                }, documento -> {
                    var pdf = documento.caminho();
                    if (pdf == null) {
                        estado.setText("O original não está disponível. Podes abrir uma cópia local sem alterar o registo.");
                        pdf = escolherPdf(vista, "Localizar uma cópia de " + documento.nome());
                    }
                    if (pdf == null) return;
                    Path copia = pdf;
                    ControlosView.executar(vista, abrir, estado, () -> {
                        if (!pdfValido(copia)) throw new IllegalArgumentException("Escolhe um PDF local válido.");
                        if (!java.awt.Desktop.isDesktopSupported()
                                || !java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.OPEN)) {
                            throw new IllegalStateException("Abre o ficheiro num leitor de PDF.");
                        }
                        try {
                            java.awt.Desktop.getDesktop().open(copia.toFile());
                        } catch (java.io.IOException erro) {
                            throw new IllegalStateException("Não foi possível abrir o PDF. Verifica o leitor instalado.");
                        }
                        return documento.nome();
                    }, nome -> estado.setText("Aberto localmente · " + nome));
                }));
    }

    static Path caminhoLocal(RegistoFaturaService.ReferenciaPdf referencia) {
        String caminho = referencia.caminho();
        if (caminho == null || caminho.startsWith("\\\\") || caminho.startsWith("//")) return null;
        try {
            var pdf = Path.of(caminho);
            return pdf.isAbsolute() && pdf.getFileName() != null
                    && pdf.getFileName().toString().equals(referencia.nomeFicheiro()) && pdfValido(pdf) ? pdf : null;
        } catch (java.nio.file.InvalidPathException erro) {
            return null;
        }
    }

    private static boolean pdfValido(Path pdf) {
        if (!pdf.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".pdf")
                || !Files.isRegularFile(pdf, java.nio.file.LinkOption.NOFOLLOW_LINKS)) return false;
        try (var entrada = Files.newInputStream(pdf)) {
            return "%PDF-".equals(new String(entrada.readNBytes(5), java.nio.charset.StandardCharsets.US_ASCII));
        } catch (java.io.IOException erro) {
            return false;
        }
    }

    Path ficheiro() {
        return ficheiro;
    }

    Movimento guardar(Supplier<Movimento> operacao) {
        if (ficheiro == null) return operacao.get();
        if (!pdfValido(ficheiro)) {
            throw new IllegalArgumentException("PDF inválido ou indisponível. Escolhe novamente o ficheiro.");
        }
        try (var entrada = Files.newInputStream(ficheiro)) {
            return faturas.guardarComPdf(operacao, ficheiro.getFileName().toString(),
                    entrada.readNBytes(RegistoFaturaService.LIMITE_PDF + 1));
        } catch (java.io.IOException erro) {
            throw new IllegalArgumentException("Não foi possível ler o PDF. Escolhe novamente o ficheiro.", erro);
        }
    }
}
