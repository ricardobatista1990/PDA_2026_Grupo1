package com.gestaofinanceira.view;

import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import java.util.function.Function;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.service.lerpdf.RegistoFaturaService;
import com.gestaofinanceira.service.validarnif.NifPt;
import com.gestaofinanceira.service.validarnif.NifService;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Label;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

final class FornecedorView {
    // O rascunho do PDF mantém os valores recebidos para distinguir edições manuais.
    record Origem(String nome, String cae, NifPt.Empresa empresa) {}

    record Dados(String nif, String nome, String cae, Origem origem) {
        Dados(String nif, String nome, String cae) {
            this(nif, nome, cae, null);
        }

        boolean vazio() {
            return nif.isBlank() && nome.isBlank() && cae.isBlank();
        }

        <T> T registar(RegistoFaturaService faturas, Long agregadoId, Function<Fornecedor, T> operacao) {
            if (vazio()) return operacao.apply(null);
            var empresa = origem == null ? null : origem.empresa();
            return faturas.registarComFornecedor(agregadoId, nif, nome, cae, empresa, operacao);
        }
    }

    private Origem automaticos;
    private NifPt.Empresa resposta;
    private final Button consultar = new Button("Consultar NIF");
    private boolean consultarApi;

    void consultarFatura() {
        consultarApi = true;
        consultar.fire();
    }

    private final Button externo = new Button("Consultar em nif.pt");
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
        consultar.getStyleClass().add("outline-button");
        var estado = ControlosView.mensagem("");
        externo.setId("supplier-nif-pt");
        externo.getStyleClass().add("outline-button");
        externo.setVisible(false);
        externo.managedProperty().bind(externo.visibleProperty());
        nif.textProperty().addListener((obs, antes, agora) -> {
            if (java.util.Objects.equals(NifService.limpar(antes), NifService.limpar(agora))) return;
            if (automaticos != null) {
                if (automaticos.nome().equals(nome.getText())) nome.clear();
                if (automaticos.cae().equals(cae.getText())) cae.clear();
                automaticos = null;
            }
            resposta = null;
            externo.setText("Consultar em nif.pt");
            externo.setVisible(false);
            estado.setText("");
        });
        var consultas = conta.servicos().consultas;
        var servico = conta.servicos().faturas;
        var grupo = membro.getAgregado().getId();
        java.util.function.Consumer<String> sugerir = codigo -> {
            if (rubrica.getValue() != null) return;
            ControlosView.executarConta(vista, consultar, estado,
                    () -> servico.sugerirPorCae(grupo, codigo), sugestao -> {
                estado.setText("Escolhe a rubrica. O histórico desta atividade não dá uma resposta única.");
                if (rubrica.getValue() != null || sugestao.isEmpty()) return;
                for (var item : rubrica.getItems()) {
                    if (item.getId().equals(sugestao.get().getId())) {
                        rubrica.setValue(item);
                        estado.setText("Rubrica sugerida pelos gastos com o mesmo CAE. Confirma antes de guardar.");
                        break;
                    }
                }
            });
        };
        ControlosView.acao(externo, () -> {
            if (resposta != null) {
                aplicarResposta(vista, estado, resposta, sugerir);
                return;
            }
            var numero = nif.getText();
            ControlosView.executarConta(vista, externo, estado, () -> NifPt.consultar(numero),
                    resultado -> aplicarResposta(vista, estado, resultado, sugerir));
        });
        estado.managedProperty().bind(estado.textProperty().isNotEmpty());
        var campos = new FlowPane(8, 6, nif, cae, consultar, externo);
        ((VBox) nome.getParent()).getChildren().addAll(campos, estado);
        ControlosView.acao(consultar, () -> {
            boolean fatura = consultarApi;
            consultarApi = false;
            var numero = nif.getText();
            ControlosView.executarConta(vista, consultar, estado,
                    () -> consultas.consultarFornecedor(grupo, numero), resultado -> {
                if (resultado.isEmpty()) {
                    externo.setVisible(NifPt.empresa(numero));
                    if (fatura && externo.isVisible()) {
                        externo.fire();
                        return;
                    }
                    estado.setText(externo.isVisible()
                            ? "Sem fornecedor ativo no MySQL. Podes enviar o NIF a nif.pt ou preencher o nome e o CAE."
                            : "Sem fornecedor ativo com este NIF. Indica o nome e o CAE para registo manual.");
                    return;
                }
                resposta = null;
                externo.setVisible(false);
                var fornecedor = resultado.get();
                aplicarFornecedor(fornecedor.getNif(), fornecedor.getDenominacao(), fornecedor.getCae(), null);
                estado.setText("Fornecedor encontrado no MySQL.");
                if (rubrica.getValue() != null) return;
                ControlosView.executarConta(vista, consultar, estado,
                        () -> servico.sugerirClassificacao(grupo, numero), sugestao -> {
                    estado.setText("Fornecedor encontrado no MySQL.");
                    if (sugestao.isEmpty()) {
                        sugerir.accept(fornecedor.getCae());
                        return;
                    }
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

    private void aplicarResposta(BorderPane vista, Label estado, NifPt.Empresa resultado, java.util.function.Consumer<String> sugerir) {
        if (resultado == null) {
            estado.setText("Empresa sem dados suficientes em nif.pt. Podes preencher o nome e o CAE.");
            return;
        }
        resposta = resultado;
        externo.setText("Rever CAE");
        var escolha = new ChoiceDialog<String>(resultado.codigos().size() == 1 ? resultado.codigos().iterator().next() : null, resultado.codigos());
        if (resultado.codigos().size() > 1) {
            escolha.setSelectedItem(resultado.codigos().contains(cae.getText()) ? cae.getText() : null);
            escolha.getDialogPane().lookupButton(ButtonType.OK).disableProperty()
                    .bind(escolha.selectedItemProperty().isNull());
        }
        escolha.initOwner(vista.getScene().getWindow());
        escolha.setTitle("Confirmar fornecedor");
        escolha.setHeaderText(resultado.nome());
        escolha.setContentText("Escolhe o CAE da empresa");
        var selecionado = escolha.showAndWait();
        if (selecionado.isEmpty()) {
            estado.setText("Dados mantidos. Podes rever os CAE sem repetir a consulta.");
            return;
        }
        if (resultado.confirmar(nif.getText(), resultado.nome(), selecionado.get()) == null) {
            estado.setText("Dados incompatíveis com o registo. Preenche o nome e o CAE manualmente.");
            return;
        }
        aplicarFornecedor(nif.getText(), resultado.nome(), selecionado.get(), resultado);
        estado.setText("Dados de nif.pt. Alterações manuais ficam por validar.");
        sugerir.accept(selecionado.get());
    }

    private void aplicarFornecedor(String numero, String denominacao, String codigo, NifPt.Empresa empresa) {
        preencher(new Dados(numero, denominacao, codigo, new Origem(denominacao, codigo, empresa)));
    }

    Dados dados() {
        return new Dados(nif.getText(), nome.getText(), cae.getText(), automaticos);
    }

    void preencher(Dados dados) {
        nif.setText(dados.nif());
        nome.setText(dados.nome());
        cae.setText(dados.cae());
        automaticos = dados.origem();
        resposta = automaticos == null ? null : automaticos.empresa();
        externo.setText(resposta == null ? "Consultar em nif.pt" : "Rever CAE");
        externo.setVisible(resposta != null);
    }
}
