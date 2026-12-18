package com.gestaofinanceira.view;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.Node;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/** Regras de entrada simples para a pré-visualização JavaFX. */
final class ValidacaoCampos {
    private ValidacaoCampos() { }

    static void configurarCampoNumerico(
            BorderPane view,
            String id,
            boolean decimal,
            int maxIntegerDigits,
            BigDecimal maximum,
            BigDecimal minimum,
            boolean required) {
        if (!(view.lookup("#" + id) instanceof TextField field)) {
            return;
        }

        String numberPattern = decimal
                ? "\\d{0," + maxIntegerDigits + "}(?:,\\d{0,2})?"
                : "\\d{0," + maxIntegerDigits + "}";
        String help = decimal
                ? "Usa apenas algarismos e vírgula decimal, com até duas casas. Não uses sinais nem espaços."
                : "Usa apenas algarismos, sem sinais nem espaços.";
        field.setTooltip(new Tooltip(help));
        field.setTextFormatter(new TextFormatter<String>(change -> {
            String next = change.getControlNewText();
            if (!next.matches(numberPattern)
                    || (decimal && next.startsWith(","))) {
                return null;
            }
            if (maximum != null && !next.isEmpty()) {
                String wholeValue = next.split(",", 2)[0];
                if (!wholeValue.isEmpty() && new BigDecimal(wholeValue).compareTo(maximum) > 0) {
                    return null;
                }
            }
            return change;
        }));

        field.focusedProperty().addListener((observable, wasFocused, isFocused) -> {
            if (!isFocused) {
                boolean invalid = !numeroValido(field.getText(), minimum, maximum, required);
                String message = field.getText().isBlank() && required
                        ? "Este campo é obrigatório."
                        : field.getText().endsWith(",")
                        ? "Completa as casas decimais ou remove a vírgula final."
                        : minimum.signum() > 0
                        ? "Indica um valor superior a zero."
                        : maximum != null
                        ? "Indica um valor entre zero e " + maximum.toPlainString() + "."
                        : "Revê o valor e usa no máximo duas casas decimais.";
                definirErroCampo(field, invalid, message);
            } else {
                field.getStyleClass().remove("input-invalid");
                field.setTooltip(new Tooltip(help));
            }
        });
    }

    private static boolean numeroValido(String text, BigDecimal minimum, BigDecimal maximum, boolean required) {
        if (text.isBlank()) {
            return !required;
        }
        if (text.endsWith(",")) {
            return false;
        }
        try {
            BigDecimal value = new BigDecimal(text.replace(',', '.'));
            return value.compareTo(minimum) >= 0 && (maximum == null || value.compareTo(maximum) <= 0);
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    static void configurarCampoNif(BorderPane view) {
        if (view.lookup("#profile-nif") instanceof TextField field) configurarNifPessoal(field);
    }

    static void configurarNifPessoal(TextField campo) {
        String ajuda = "O NIF é opcional e deve conter exatamente nove algarismos.";
        campo.setPromptText("NIF opcional · 9 dígitos");
        campo.setAccessibleHelp(ajuda);
        campo.setTooltip(new Tooltip(ajuda));
        campo.setTextFormatter(new TextFormatter<String>(alteracao -> {
            if (!alteracao.isContentChange()) return alteracao;
            if (!alteracao.getControlNewText().matches("\\d{0,9}")) {
                definirErroCampo(campo, true, "Entrada recusada. Usa até nove algarismos, sem espaços.");
                return null;
            }
            if (campo.getStyleClass().contains("input-invalid")) {
                definirErroCampo(campo, false, "");
                campo.setAccessibleHelp(ajuda);
                campo.setTooltip(new Tooltip(ajuda));
            }
            return alteracao;
        }));
        campo.focusedProperty().addListener((obs, antes, foco) -> {
            String nif = campo.getText();
            if (!foco && nif != null && !nif.isEmpty() && nif.length() != 9) {
                definirErroCampo(campo, true, "O NIF deve conter exatamente nove algarismos.");
            }
        });
    }

    private static void definirErroCampo(TextField field, boolean invalid) {
        definirErroCampo(field, invalid, "Revê este valor antes de continuar.");
    }

    private static void definirErroCampo(TextField field, boolean invalid, String message) {
        field.getStyleClass().remove("input-invalid");
        Node anchor = field;
        Node parent = anchor.getParent();
        while (parent != null && (!(parent instanceof VBox box) || !box.getChildren().contains(anchor))) {
            anchor = parent;
            parent = anchor.getParent();
        }
        if (parent instanceof VBox box) {
            Label error = (Label) field.getProperties().computeIfAbsent("validation-message", key -> {
                Label label = new Label();
                label.getStyleClass().add("input-error-message");
                label.setWrapText(true);
                label.setManaged(false);
                label.setVisible(false);
                return label;
            });
            if (!box.getChildren().contains(error)) {
                box.getChildren().add(box.getChildren().indexOf(anchor) + 1, error);
            }
            error.setText(message);
            error.setManaged(invalid);
            error.setVisible(invalid);
        }
        if (invalid) {
            field.getStyleClass().add("input-invalid");
            field.setAccessibleHelp(message);
            field.setTooltip(new Tooltip(message));
        } else {
            field.setAccessibleHelp(null);
        }
    }

    static void configurarData(javafx.scene.Node view, String id, LocalDate value) {
        if (view.lookup("#" + id) instanceof DatePicker picker) {
            picker.setConverter(new StringConverter<>() {
                private final DateTimeFormatter format = new DateTimeFormatterBuilder()
                        .appendPattern("dd/MM/uuuu")
                        .toFormatter(Locale.forLanguageTag("pt-PT"))
                        .withResolverStyle(ResolverStyle.STRICT);

                @Override
                public String toString(LocalDate date) {
                    return date == null ? "" : format.format(date);
                }

                @Override
                public LocalDate fromString(String text) {
                    if (text == null || text.isBlank()) {
                        return null;
                    }
                    try {
                        return LocalDate.parse(text, format);
                    } catch (DateTimeParseException exception) {
                        return null;
                    }
                }
            });
            picker.setValue(value);
            TextField editor = picker.getEditor();
            editor.focusedProperty().addListener((observable, wasFocused, isFocused) -> {
                if (!isFocused) {
                    boolean invalid = !editor.getText().isBlank()
                            && picker.getConverter().fromString(editor.getText()) == null;
                    definirErroCampo(editor, invalid, "Indica uma data válida no formato dd/MM/aaaa.");
                    picker.getStyleClass().remove("input-invalid");
                    if (invalid) {
                        picker.getStyleClass().add("input-invalid");
                    }
                } else {
                    definirErroCampo(editor, false, "");
                    picker.getStyleClass().remove("input-invalid");
                }
            });
        }
    }

    static void atualizarDataRecorrencia(ComboBox<?> recurrence, DatePicker endDate) {
        endDate.setDisable("Não se repete".equals(recurrence.getValue()));
    }

}
