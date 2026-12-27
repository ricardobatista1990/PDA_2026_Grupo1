package com.gestaofinanceira.view;

import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.service.lerpdf.LeituraFatura;
import com.gestaofinanceira.service.lerpdf.LeituraFatura.Anexo;
import com.gestaofinanceira.service.lerpdf.RegistoFaturaService;
import com.gestaofinanceira.service.lerpdf.RegistoFaturaService.ReferenciaPdf;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.stage.FileChooser;

/** O PDF fica no rascunho até o utilizador confirmar a gravação do movimento. */
final class DocumentoView {
    private final Button escolher;
    private final Button retirar;
    private final Label estado;
    private final Label leitura;
    private final RegistoFaturaService faturas;
    private ReferenciaPdf original;
    private Anexo anexo;

    DocumentoView(BorderPane vista, ContaController conta) {
        escolher = (Button) vista.lookup("#movement-pdf");
        retirar = (Button) vista.lookup("#movement-pdf-remove");
        estado = (Label) vista.lookup("#movement-ocr-status");
        leitura = (Label) vista.lookup("#movement-pdf-feedback");
        leitura.visibleProperty().bind(leitura.textProperty().isNotEmpty());
        leitura.managedProperty().bind(leitura.visibleProperty());
        faturas = conta.usaPersistencia() ? conta.servicos().faturas : null;
        retirar.managedProperty().bind(retirar.visibleProperty());
        ControlosView.acao(retirar, () -> selecionar(null));
    }

    void mostrar(ReferenciaPdf guardado, Anexo pendente) {
        original = guardado;
        selecionar(pendente);
    }

    private void selecionar(Anexo pdf) {
        anexo = pdf;
        leitura.setText("");
        escolher.setText(pdf == null && original == null ? "Escolher PDF" : "Substituir PDF");
        retirar.setVisible(pdf != null);
        retirar.setText(original == null ? "Retirar anexo" : "Manter original");
        String resumo = resumoAnexo();
        estado.setText(resumo != null ? resumo : faturas == null ? "Apenas leitura. O PDF não será guardado."
                : "Até 10 MB. Ao guardar, o PDF fica disponível para quem puder consultar o movimento.");
    }

    String resumoAnexo() {
        if (anexo == null) return original == null ? null : "Anexo atual · " + original.nomeFicheiro();
        if (original == null) return "Anexo a guardar · " + anexo.nome();
        return "Substituir «" + original.nomeFicheiro() + "» por «" + anexo.nome() + "».";
    }

    private static Path escolherPdf(BorderPane vista, String titulo) {
        FileChooser seletor = new FileChooser();
        seletor.setTitle(titulo);
        seletor.getExtensionFilters().add(new FileChooser.ExtensionFilter("Documento PDF", "*.pdf", "*.PDF"));
        File pdf = seletor.showOpenDialog(vista.getScene().getWindow());
        return pdf == null ? null : pdf.toPath();
    }

    void ligarLeitura(BorderPane vista, java.util.function.BiConsumer<LeituraFatura, Anexo> rever) {
        ControlosView.acao(escolher, () -> {
            Anexo antes = anexo;
            ler(vista, escolherPdf(vista, escolher.getText()), resultado -> rever.accept(resultado, antes));
        });
    }

    void ler(BorderPane vista, Path pdf, Consumer<LeituraFatura> rever) {
        if (pdf == null) return;
        ControlosView.executarConta(vista, escolher, leitura,
                () -> LeituraFatura.lerParaAnexar(pdf),
                resultado -> {
                    if (faturas != null) selecionar(resultado.getAnexo());
                    rever.accept(resultado);
                });
    }

    static void ligarAbertura(BorderPane vista, RegistoFaturaService faturas, Movimento movimento) {
        Button abrir = (Button) vista.lookup("#movement-open-pdf");
        Label estado = (Label) vista.lookup("#movement-document-status");
        abrir.setVisible(true);
        abrir.setManaged(true);
        record DocumentoLocal(String nome, Path caminho) {}
        ControlosView.acao(abrir, () -> ControlosView.executar(vista, abrir, estado,
                () -> {
                    ReferenciaPdf referencia = faturas.consultarReferenciaPdf(movimento.getAgregado().getId(), movimento.getId())
                            .orElseThrow(() -> new IllegalStateException("Este movimento já não tem um PDF."));
                    if (referencia.partilhado()) {
                        byte[] bytes = faturas.consultarConteudoPdf(movimento.getAgregado().getId(), movimento.getId());
                        try {
                            Path copia = Files.createTempFile("margem-", ".pdf");
                            copia.toFile().deleteOnExit();
                            return new DocumentoLocal(referencia.nomeFicheiro(), Files.write(copia, bytes));
                        } catch (java.io.IOException erro) {
                            throw new IllegalStateException("Não foi possível preparar a cópia temporária.", erro);
                        }
                    }
                    return new DocumentoLocal(referencia.nomeFicheiro(), caminhoLocal(referencia));
                }, documento -> {
                    Path pdf = documento.caminho();
                    if (pdf == null) {
                        estado.setText("O original não está disponível. Podes abrir uma cópia local sem alterar o registo.");
                        pdf = escolherPdf(vista, "Localizar uma cópia de " + documento.nome());
                    }
                    if (pdf == null) return;
                    Path copia = pdf;
                    ControlosView.executar(vista, abrir, estado, () -> {
                        if (!LeituraFatura.parecePdfLocal(copia)) throw new IllegalArgumentException("Escolhe um PDF local válido.");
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
            Path pdf = Path.of(caminho);
            return pdf.isAbsolute() && pdf.getFileName() != null
                    && pdf.getFileName().toString().equals(referencia.nomeFicheiro()) && LeituraFatura.parecePdfLocal(pdf) ? pdf : null;
        } catch (java.nio.file.InvalidPathException erro) {
            return null;
        }
    }

    ReferenciaPdf original() {
        return original;
    }

    Anexo anexo() {
        return anexo;
    }

    Movimento guardar(Supplier<Movimento> operacao) {
        if (anexo == null) return operacao.get();
        return faturas.guardarComPdf(operacao, anexo.nome(), anexo.conteudo(), original == null ? null : original.id());
    }
}
