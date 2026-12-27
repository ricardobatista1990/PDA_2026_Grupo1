package com.gestaofinanceira.view;

import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.DespesaDivididaService;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

final class DivisaoView {
    record Escolha(List<Utilizador> pessoas, Map<Utilizador, BigDecimal> percentagens) {}

    static Escolha escolher(BorderPane vista, List<Membro> membros, boolean igual) {
        Dialog<ButtonType> dialogo = new Dialog<ButtonType>();
        dialogo.initOwner(vista.getScene().getWindow());
        dialogo.setTitle("Dividir gasto");
        dialogo.setHeaderText(igual ? "Seleciona quem participa em partes iguais."
                : "Seleciona os participantes e indica a percentagem de cada um.");
        VBox lista = new VBox(10);
        LinkedHashMap<Utilizador, CheckBox> campos = new LinkedHashMap<Utilizador, CheckBox>();
        LinkedHashMap<Utilizador, TextField> valores = new LinkedHashMap<Utilizador, TextField>();
        for (Membro membro : membros) {
            Utilizador pessoa = membro.getUtilizador();
            CheckBox incluir = new CheckBox(pessoa.getNome());
            campos.put(pessoa, incluir);
            HBox linha = new HBox(10, incluir);
            if (!igual) {
                TextField valor = new TextField();
                valor.setPromptText("%");
                valor.setPrefColumnCount(6);
                valor.disableProperty().bind(incluir.selectedProperty().not());
                valores.put(pessoa, valor);
                linha.getChildren().add(valor);
            }
            lista.getChildren().add(linha);
        }
        ScrollPane scroll = new ScrollPane(lista);
        scroll.setMaxHeight(400);
        Label aviso = ControlosView.mensagem("");
        aviso.setId("split-status");
        dialogo.getDialogPane().setContent(new VBox(8, scroll, aviso));
        dialogo.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        ArrayList<Utilizador> pessoas = new ArrayList<Utilizador>();
        LinkedHashMap<Utilizador, BigDecimal> percentagens = new LinkedHashMap<Utilizador, BigDecimal>();
        Node confirmar = dialogo.getDialogPane().lookupButton(ButtonType.OK);
        confirmar.addEventFilter(ActionEvent.ACTION, evento -> {
            pessoas.clear();
            percentagens.clear();
            try {
                for (Utilizador pessoa : campos.keySet()) {
                    if (!campos.get(pessoa).isSelected()) continue;
                    pessoas.add(pessoa);
                    if (!igual) percentagens.put(pessoa, lerPercentagem(valores.get(pessoa), pessoa));
                }
                if (pessoas.isEmpty()) throw new IllegalArgumentException("Seleciona os participantes.");
                if (!igual) DespesaDivididaService.validarPercentagens(percentagens);
            } catch (IllegalArgumentException erro) {
                evento.consume();
                aviso.setText(erro.getMessage());
                dialogo.getDialogPane().getScene().getWindow().sizeToScene();
            }
        });
        if (dialogo.showAndWait().orElse(null) != ButtonType.OK) return null;
        return new Escolha(pessoas, percentagens);
    }

    private static BigDecimal lerPercentagem(TextField campo, Utilizador pessoa) {
        try {
            return new BigDecimal(campo.getText().strip().replace(',', '.'));
        } catch (NumberFormatException erro) {
            campo.requestFocus();
            throw new IllegalArgumentException("Indica uma percentagem válida para " + pessoa.getNome() + ".");
        }
    }
}
