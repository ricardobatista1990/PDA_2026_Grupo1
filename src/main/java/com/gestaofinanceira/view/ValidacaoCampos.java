package com.gestaofinanceira.view;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;

import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/** Regras locais e apresentação dos avisos junto aos campos JavaFX. */
final class ValidacaoCampos {
    static final BigDecimal CENTIMO = new BigDecimal("0.01");
    static final BigDecimal MAXIMO_MOVIMENTO = new BigDecimal("9999999999.99");

    private ValidacaoCampos() { }

    static void configurarCampoNumerico(
            BorderPane vista,
            String id,
            boolean decimal,
            int maximoAlgarismos,
            BigDecimal maximo,
            BigDecimal minimo,
            boolean obrigatorio) {
        if (vista.lookup("#" + id) instanceof TextField campo) {
            configurarCampoNumerico(campo, decimal, maximoAlgarismos, maximo, minimo, obrigatorio);
        }
    }

    static void configurarCampoNumerico(TextField campo, boolean decimal, int maximoAlgarismos,
                                        BigDecimal maximo, BigDecimal minimo, boolean obrigatorio) {
        String padrao = decimal
                ? "\\d{0," + maximoAlgarismos + "}(?:,\\d{0,2})?"
                : "\\d{0," + maximoAlgarismos + "}";
        String ajuda = decimal
                ? "Usa apenas algarismos e vírgula decimal, com até duas casas. Não uses sinais nem espaços."
                : "Usa apenas algarismos, sem sinais nem espaços.";
        campo.setTooltip(new Tooltip(ajuda));
        campo.setTextFormatter(new TextFormatter<String>(alteracao -> {
            String novoTexto = alteracao.getControlNewText();
            if (!novoTexto.matches(padrao)
                    || (decimal && novoTexto.startsWith(","))) {
                return null;
            }
            if (!decimal && maximo != null && !novoTexto.isEmpty()
                    && new BigDecimal(novoTexto).compareTo(maximo) > 0) return null;
            return alteracao;
        }));

        campo.focusedProperty().addListener((obs, antes, foco) -> {
            if (!foco && !ValidacaoFormulario.emCorrecao(campo)) {
                mostrarErro(campo, erroMontante(campo.getText(), minimo, maximo, obrigatorio));
            }
        });
        campo.textProperty().addListener((obs, antes, agora) -> {
            if (!ValidacaoFormulario.emCorrecao(campo) && campo.getStyleClass().contains("input-invalid")) {
                mostrarErro(campo, erroMontante(agora, minimo, maximo, obrigatorio));
            }
        });
    }

    static String erroMontante(String texto, BigDecimal minimo, BigDecimal maximo, boolean obrigatorio) {
        if (texto == null || texto.isBlank()) return obrigatorio ? "Indica o valor." : null;
        if (texto.endsWith(",")) return "Completa as casas decimais ou retira a vírgula.";
        if (!texto.matches("[0-9]+(?:,[0-9]{1,2})?")) {
            return "Usa algarismos e vírgula, com até duas casas decimais.";
        }
        BigDecimal valor = new BigDecimal(texto.replace(',', '.'));
        if (valor.compareTo(minimo) < 0) return "Indica um valor superior a zero.";
        if (maximo != null && valor.compareTo(maximo) > 0) {
            NumberFormat formato = NumberFormat.getNumberInstance(Locale.forLanguageTag("pt-PT"));
            return "O valor máximo é " + formato.format(maximo) + ".";
        }
        return null;
    }

    static void configurarCampoNif(BorderPane vista) {
        if (vista.lookup("#profile-nif") instanceof TextField campo) configurarNifPessoal(campo);
    }

    static void configurarNifPessoal(TextField campo) {
        String ajuda = "O NIF é opcional e deve conter exatamente nove algarismos.";
        campo.setPromptText("NIF opcional · 9 dígitos");
        campo.setAccessibleHelp(ajuda);
        campo.setTooltip(new Tooltip(ajuda));
        campo.setTextFormatter(new TextFormatter<String>(alteracao -> {
            if (!alteracao.isContentChange()) return alteracao;
            if (!alteracao.getControlNewText().matches("\\d{0,9}")) {
                mostrarErro(campo, "Entrada recusada. Usa até nove algarismos, sem espaços.");
                return null;
            }
            if (campo.getStyleClass().contains("input-invalid")) {
                mostrarErro(campo, null);
                campo.setAccessibleHelp(ajuda);
                campo.setTooltip(new Tooltip(ajuda));
            }
            return alteracao;
        }));
        campo.focusedProperty().addListener((obs, antes, foco) -> {
            String nif = campo.getText();
            if (!foco && !ValidacaoFormulario.emCorrecao(campo) && nif != null && !nif.isEmpty() && nif.length() != 9) {
                mostrarErro(campo, "O NIF deve conter exatamente nove algarismos.");
            }
        });
    }

    private record Aviso(Label texto, String ajudaAnterior) {}

    /** Um campo temporário sai da vista juntamente com a mensagem inserida na linha seguinte. */
    static void retirarAviso(Control campo) {
        if (campo.getProperties().remove(Aviso.class) instanceof Aviso aviso
                && aviso.texto().getParent() instanceof VBox caixa) {
            caixa.getChildren().remove(aviso.texto());
        }
    }

    static void mostrarErro(Control campo, String mensagem) {
        Aviso aviso = (Aviso) campo.getProperties().get(Aviso.class);
        if (mensagem == null) {
            if (aviso != null && aviso.texto().isVisible()) {
                aviso.texto().setVisible(false);
                aviso.texto().setManaged(false);
                campo.getStyleClass().remove("input-invalid");
                campo.setAccessibleHelp(aviso.ajudaAnterior());
            }
            return;
        }
        if (aviso == null) {
            Label texto = new Label();
            texto.getStyleClass().add("input-error-message");
            texto.setMinWidth(0);
            texto.setWrapText(true);
            aviso = new Aviso(texto, campo.getAccessibleHelp());
            campo.getProperties().put(Aviso.class, aviso);
        }
        Label texto = aviso.texto();
        // Um campo pode partilhar uma linha com botões, como a data com «Hoje».
        if (texto.getParent() == null) {
            Node linha = campo;
            while (linha.getParent() != null && !(linha.getParent() instanceof VBox)) {
                linha = linha.getParent();
            }
            if (linha.getParent() instanceof VBox caixa) {
                caixa.getChildren().add(caixa.getChildren().indexOf(linha) + 1, texto);
            }
        }
        texto.setText(mensagem);
        texto.setVisible(true);
        texto.setManaged(true);
        if (!campo.getStyleClass().contains("input-invalid")) campo.getStyleClass().add("input-invalid");
        campo.setAccessibleHelp(mensagem);
    }

    static void configurarData(javafx.scene.Node vista, String id, LocalDate valor) {
        if (vista.lookup("#" + id) instanceof DatePicker seletor) {
            seletor.setConverter(new StringConverter<>() {
                private final DateTimeFormatter formato = new DateTimeFormatterBuilder()
                        .appendPattern("dd/MM/uuuu")
                        .toFormatter(Locale.forLanguageTag("pt-PT"))
                        .withResolverStyle(ResolverStyle.STRICT);

                @Override
                public String toString(LocalDate data) {
                    return data == null ? "" : formato.format(data);
                }

                @Override
                public LocalDate fromString(String texto) {
                    if (texto == null || texto.isBlank()) {
                        return null;
                    }
                    try {
                        return LocalDate.parse(texto, formato);
                    } catch (DateTimeParseException exception) {
                        return null;
                    }
                }
            });
            seletor.setValue(valor);
            TextField editor = seletor.getEditor();
            editor.focusedProperty().addListener((obs, antes, foco) -> {
                if (!foco && !ValidacaoFormulario.emCorrecao(seletor)) {
                    boolean invalido = !editor.getText().isBlank()
                            && seletor.getConverter().fromString(editor.getText()) == null;
                    mostrarErro(seletor, invalido ? "Indica uma data válida no formato dd/MM/aaaa." : null);
                }
            });
            editor.textProperty().addListener((obs, antes, texto) -> {
                if (!ValidacaoFormulario.emCorrecao(seletor) && (texto.isBlank()
                        || seletor.getConverter().fromString(texto) != null)) {
                    mostrarErro(seletor, null);
                }
            });
        }
    }

    static void atualizarDataRecorrencia(ComboBox<?> recorrencia, DatePicker dataFim) {
        dataFim.setDisable("Não se repete".equals(recorrencia.getValue()));
    }

}
