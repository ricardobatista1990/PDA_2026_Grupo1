package com.gestaofinanceira.view;

import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import java.util.function.Function;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.service.lerpdf.RegistoFaturaService;
import com.gestaofinanceira.service.validarnif.NifPt;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Label;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

final class FornecedorView {
    record Dados(String nif, String nome, String cae, NifPt.Empresa empresa) {
        Dados(String nif, String nome, String cae) {
            this(nif, nome, cae, null);
        }

        boolean vazio() {
            return nif.isBlank() && nome.isBlank() && cae.isBlank();
        }

        <T> T registar(RegistoFaturaService faturas, Long agregadoId, Function<Fornecedor, T> operacao) {
            if (vazio()) return operacao.apply(null);
            return faturas.registarComFornecedor(agregadoId, nif, nome, cae, empresa, operacao);
        }
    }

    private NifPt.Empresa empresa;
    private final TextField nome;
    private final TextField nif = new TextField();
    private final TextField cae = new TextField();

    FornecedorView(BorderPane vista, ContaController conta, Membro membro, Movimento original,
                   ComboBox<Rubrica> rubrica, CheckBox necessaria) {
        nome = (TextField) vista.lookup("#movement-supplier");
        if (!conta.usaPersistencia() || original != null) {
            if (original != null && original.getFornecedor() != null) {
                nome.setText(original.getFornecedor().getDenominacao());
            }
            nome.setDisable(true);
            return;
        }
        nif.setId("supplier-nif");
        nif.setPromptText("NIF");
        nif.getStyleClass().add("soft-field");
        cae.setId("supplier-cae");
        cae.setPromptText("CAE");
        cae.getStyleClass().add("soft-field");
        cae.setPrefColumnCount(6);
        var consultar = new Button("Consultar NIF");
        consultar.getStyleClass().add("outline-button");
        var estado = ControlosView.mensagem("");
        var externo = new Button("Consultar em nif.pt");
        externo.setId("supplier-nif-pt");
        externo.getStyleClass().add("outline-button");
        externo.setVisible(false);
        externo.managedProperty().bind(externo.visibleProperty());
        nif.textProperty().addListener((obs, antes, agora) -> {
            externo.setVisible(false);
            estado.setText("");
            empresa = null;
        });
        ControlosView.acao(externo, () -> {
            var numero = nif.getText();
            ControlosView.executarConta(vista, externo, estado, () -> NifPt.consultar(numero),
                    resultado -> aplicarResposta(vista, estado, resultado));
        });
        var campos = new FlowPane(8, 6, nif, cae, consultar, externo);
        ((VBox) nome.getParent()).getChildren().addAll(campos, estado);
        var consultas = conta.servicos().consultas;
        var servico = conta.servicos().faturas;
        var grupo = membro.getAgregado().getId();
        ControlosView.acao(consultar, () -> {
            var numero = nif.getText();
            ControlosView.executarConta(vista, consultar, estado,
                    () -> consultas.consultarFornecedor(grupo, numero), resultado -> {
                if (resultado.isEmpty()) {
                    externo.setVisible(NifPt.empresa(numero));
                    estado.setText(externo.isVisible()
                            ? "Sem fornecedor ativo no MySQL. Podes enviar o NIF a nif.pt ou preencher o nome e o CAE."
                            : "Sem fornecedor ativo com este NIF. Indica o nome e o CAE para registo manual.");
                    return;
                }
                externo.setVisible(false);
                var fornecedor = resultado.get();
                preencher(new Dados(fornecedor.getNif(), fornecedor.getDenominacao(), fornecedor.getCae()));
                estado.setText("Fornecedor encontrado no MySQL.");
                if (rubrica.getValue() != null) return;
                ControlosView.executarConta(vista, consultar, estado,
                        () -> servico.sugerirClassificacao(grupo, numero), sugestao -> {
                    estado.setText("Fornecedor encontrado no MySQL.");
                    if (sugestao.isEmpty()) return;
                    var anterior = sugestao.get();
                    rubrica.getItems().stream().filter(anterior.rubrica()::equals).findFirst().ifPresent(item -> {
                        rubrica.setValue(item);
                        necessaria.setSelected(anterior.necessaria());
                        estado.setText("Classificação sugerida pelo histórico. Podes alterá-la.");
                    });
                });
            });
        });
        nif.setOnAction(e -> consultar.fire());
    }

    private void aplicarResposta(BorderPane vista, Label estado, NifPt.Empresa resultado) {
        if (resultado == null) {
            estado.setText("Empresa sem dados suficientes em nif.pt. Podes preencher o nome e o CAE.");
            return;
        }
        var escolha = new ChoiceDialog<String>(null, resultado.codigos());
        escolha.initOwner(vista.getScene().getWindow());
        escolha.setTitle("Confirmar fornecedor");
        escolha.setHeaderText(resultado.nome());
        escolha.setContentText("Escolhe o CAE da empresa");
        var selecionado = escolha.showAndWait();
        if (selecionado.isEmpty()) return;
        if (resultado.confirmar(nif.getText(), resultado.nome(), selecionado.get()) == null) {
            estado.setText("Dados incompatíveis com o registo. Preenche o nome e o CAE manualmente.");
            return;
        }
        preencher(new Dados(nif.getText(), resultado.nome(), selecionado.get(), resultado));
        estado.setText("Dados de nif.pt. Alterações manuais ficam por validar.");
    }

    Dados dados() {
        return new Dados(nif.getText(), nome.getText(), cae.getText(), empresa);
    }

    void preencher(Dados dados) {
        nif.setText(dados.nif());
        nome.setText(dados.nome());
        cae.setText(dados.cae());
        empresa = dados.empresa();
    }
}
