package com.gestaofinanceira.view;

import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.ConsultaMovimentoService;
import java.util.function.Function;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.service.lerpdf.RegistoFaturaService;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

final class FornecedorView {
    record Dados(String nif, String nome, String cae) {
        <T> T registar(AuthService auth, Long agregadoId, Function<Fornecedor, T> operacao) {
            if (nif.isBlank() && nome.isBlank() && cae.isBlank()) return operacao.apply(null);
            return new RegistoFaturaService(auth).registarComFornecedor(agregadoId, nif, nome, cae, operacao);
        }
    }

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
        var campos = new FlowPane(8, 6, nif, cae, consultar);
        ((VBox) nome.getParent()).getChildren().addAll(campos, estado);
        var consultas = new ConsultaMovimentoService(conta.autenticacao());
        var servico = new RegistoFaturaService(conta.autenticacao());
        var grupo = membro.getAgregado().getId();
        ControlosView.acao(consultar, () -> {
            var numero = nif.getText();
            ControlosView.executarConta(vista, consultar, estado,
                    () -> consultas.consultarFornecedor(grupo, numero), resultado -> {
                if (resultado.isEmpty()) {
                    estado.setText("Sem fornecedor ativo com este NIF. Indica o nome e o CAE para registo manual.");
                    return;
                }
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

    Dados dados() {
        return new Dados(nif.getText(), nome.getText(), cae.getText());
    }

    void preencher(Dados dados) {
        nif.setText(dados.nif());
        nome.setText(dados.nome());
        cae.setText(dados.cae());
    }
}
