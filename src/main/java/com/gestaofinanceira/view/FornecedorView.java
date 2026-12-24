package com.gestaofinanceira.view;

import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import java.util.function.Consumer;
import java.util.function.Function;
import com.gestaofinanceira.service.lerpdf.ClassificacaoFatura;
import java.util.List;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.service.lerpdf.RegistoFaturaService;
import com.gestaofinanceira.service.validarnif.NifPt;
import com.gestaofinanceira.service.validarnif.NifService;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

final class FornecedorView {
    // O PDF pode fornecer só o NIF. Os restantes dados vêm da consulta, sem campos técnicos no formulário.
    record Dados(String nif, String nome, String cae, NifPt.Empresa empresa) {
        Dados(String nif, String nome, String cae) {
            this(nif, nome, cae, null);
        }

        boolean vazio() {
            return nif.isBlank() && nome.isBlank() && cae.isBlank();
        }

        boolean semAtividade() {
            return empresa != null && empresa.caePrincipal().isBlank() && cae.isBlank();
        }

        <T> T registar(RegistoFaturaService faturas, Long agregadoId, Function<Fornecedor, T> operacao) {
            if (vazio() || semAtividade()) return operacao.apply(null);
            if (nome.isBlank() || cae.isBlank()) {
                throw new IllegalArgumentException("Consulta o NIF ou limpa o campo para guardar só o nome comercial.");
            }
            return faturas.registarComFornecedor(agregadoId, nif, nome, cae, empresa, operacao);
        }
    }

    private Dados automaticos;
    private final Label detalhes = ControlosView.mensagem("");
    private final Button consultar = new Button("Consultar NIF");
    private Rubrica sugerida;
    private final ComboBox<Rubrica> rubrica;
    private final Label estado = ControlosView.mensagem("");

    private final javafx.animation.PauseTransition espera;
    private final Function<String, NifPt.Empresa> api;
    private Long agregadoId;
    private long versaoConsulta;

    void mudarDestino(Membro destino) {
        Long novo = destino.getAgregado().getId();
        if (java.util.Objects.equals(agregadoId, novo)) return;
        // A fatura e a rubrica pertencem ao rascunho. Só as consultas dependem do agregado.
        agregadoId = novo;
        versaoConsulta++;
        if (espera.getStatus() == javafx.animation.Animation.Status.RUNNING) {
            espera.stop();
            estado.setText("Consulta pendente cancelada. Podes voltar a consultar o NIF.");
        }
    }

    private boolean consultaDoPdf;

    private String indicioPdf;

    boolean temRubricaAutomatica() {
        return sugerida != null;
    }

    void consultarFatura(boolean consultarNif, String indicio) {
        indicioPdf = indicio;
        if (rubrica.getValue() == null) {
            ClassificacaoFatura.escolher(rubrica.getItems(), null, null, null, indicio)
                    .ifPresentOrElse(this::selecionar, () -> estado.setText("Confirma a rubrica da fatura."));
        }
        if (!consultarNif) return;
        consultaDoPdf = true;
        consultar.fire();
    }

    private final Button externo = new Button("Consultar em nif.pt");
    private final TextField comercial;
    private final TextField nif = new TextField();

    FornecedorView(BorderPane vista, ContaController conta, Membro membro, Movimento original,
                   ComboBox<Rubrica> rubrica) {
        this(vista, conta, membro, original, rubrica, NifPt::consultar, javafx.util.Duration.seconds(65));
    }

    FornecedorView(BorderPane vista, ContaController conta, Membro membro, Movimento original,
                   ComboBox<Rubrica> rubrica, Function<String, NifPt.Empresa> api, javafx.util.Duration atraso) {
        this.rubrica = rubrica;
        this.api = api;
        espera = new javafx.animation.PauseTransition(atraso);
        comercial = (TextField) vista.lookup("#movement-commercial-name");
        var painel = (VBox) vista.lookup("#supplier-panel");
        if (!conta.usaPersistencia() || original != null) {
            painel.setVisible(false);
            painel.setManaged(false);
            return;
        }
        nif.setId("supplier-nif");
        nif.setPromptText("NIF");
        nif.getStyleClass().add("soft-field");
        ControlosView.detalhe(nif, "NIF português de nove algarismos ou identificação fiscal estrangeira.");
        consultar.getStyleClass().add("outline-button");

        nif.focusedProperty().addListener((obs, antes, foco) -> {
            if (foco) return;
            String numero = NifService.limpar(nif.getText());
            if (numero == null) return;
            if (NifService.pareceNifPortugues(numero)) {
                if (!NifService.isNifPortuguesValido(numero)) {
                    estado.setText("O NIF português não é válido. Confirma os nove algarismos.");
                }
            } else if (numero.matches("(?i)(PT)?\\d+")) {
                estado.setText("Em Portugal o NIF tem nove algarismos. Se for estrangeiro, confirma o número.");
            }
        });
        externo.setId("supplier-nif-pt");
        externo.getStyleClass().add("outline-button");
        externo.setVisible(false);
        externo.managedProperty().bind(externo.visibleProperty());
        var celulaManual = rubrica.getButtonCell();
        rubrica.valueProperty().addListener((obs, anterior, atual) -> {
            boolean emEspera = espera.getStatus() == javafx.animation.Animation.Status.RUNNING;
            if (sugerida != null) {
                sugerida = null;
                rubrica.setButtonCell(celulaManual);
                estado.setText("");
            }
            if (emEspera && atual != null) {
                espera.stop();
                estado.setText("Rubrica escolhida. Limpa o NIF para guardar só o nome comercial ou consulta o fornecedor.");
            }
        });
        nif.textProperty().addListener((obs, antes, agora) -> {
            if (java.util.Objects.equals(NifService.limpar(antes), NifService.limpar(agora))) return;
            versaoConsulta++;
            espera.stop();
            detalhes.setText("");
            if (sugerida != null && (automaticos != null || !agora.isBlank())) rubrica.setValue(null);
            if (!agora.isBlank()) indicioPdf = null;
            if (automaticos != null) {
                if (automaticos.nome().equals(comercial.getText())) comercial.clear();
                automaticos = null;
            }
            externo.setVisible(false);
            estado.setText("");
        });
        var consultas = conta.servicos().consultas;
        agregadoId = membro.getAgregado().getId();
        Consumer<String> sugerir = codigo -> {
            var grupo = agregadoId;
            var pedido = versaoConsulta;
            var fornecedorAtual = automaticos;
            var empresa = fornecedorAtual.empresa();
            var alternativas = empresa != null && empresa.principalInferido()
                    ? empresa.codigos() : java.util.List.<String>of();
            var opcoes = List.copyOf(rubrica.getItems());
            var indicio = indicioPdf;
            ControlosView.executarConta(vista, consultar, estado,
                    () -> conta.servicos().faturas.classificarFatura(grupo, fornecedorAtual.nif(),
                            codigo, alternativas, opcoes, indicio), resultado -> {
                if (pedido != versaoConsulta || automaticos != fornecedorAtual) return;
                if (rubrica.getValue() != null && sugerida == null) {
                    estado.setText("Mantivemos a rubrica escolhida.");
                } else if (resultado.isPresent()) {
                    selecionar(resultado.get());
                } else {
                    if (sugerida != null) rubrica.setValue(null);
                    estado.setText("CAE " + codigo + " sem rubrica inequívoca. Escolhe na lista.");
                }
            });
        };
        ControlosView.acao(externo, () -> consultarExterno(vista, sugerir, true));
        estado.managedProperty().bind(estado.textProperty().isNotEmpty());
        var campos = new FlowPane(8, 6, nif, consultar, externo);
        detalhes.managedProperty().bind(detalhes.textProperty().isNotEmpty());
        painel.getChildren().addAll(campos, detalhes, estado);
        ControlosView.acao(consultar, () -> {
            espera.stop();
            var grupo = agregadoId;
            var pedido = versaoConsulta;
            boolean procurarNaApi = consultaDoPdf;
            consultaDoPdf = false;
            var numero = nif.getText();
            ControlosView.executarConta(vista, consultar, estado,
                    () -> consultas.consultarFornecedor(grupo, numero), resultado -> {
                if (pedido != versaoConsulta || !numero.equals(nif.getText())) return;
                if (resultado.isEmpty()) {
                    externo.setVisible(NifPt.empresa(numero));
                    if (procurarNaApi && externo.isVisible()) {
                        externo.fire();
                        return;
                    }
                    if (automaticos != null && automaticos.semAtividade()) {
                        estado.setText("Sem atividade válida. Confirma a rubrica. Só será guardado o nome comercial.");
                        return;
                    }
                    estado.setText(externo.isVisible()
                            ? "Podes consultar o fornecedor em nif.pt ou limpar o NIF e usar só o nome comercial."
                            : "Fornecedor desconhecido. Confirma o NIF ou limpa o campo para usar só o nome comercial.");
                    return;
                }
                externo.setVisible(false);
                detalhes.setText("");
                var fornecedor = resultado.get();
                aplicarFornecedor(fornecedor.getNif(), fornecedor.getDenominacao(), fornecedor.getCae(), null);
                estado.setText("Fornecedor encontrado.");
                if (rubrica.getValue() != null && sugerida == null) return;
                sugerir.accept(fornecedor.getCae());
            });
        });
        nif.setOnAction(e -> consultar.fire());
    }

    private void selecionar(ClassificacaoFatura proposta) {
        var escolha = proposta.rubrica();
        if (!rubrica.getItems().contains(escolha)) return;
        rubrica.setValue(escolha);
        sugerida = escolha;
        String categoria = escolha.getCategoriaCatalogo();
        rubrica.setButtonCell(MovimentosController.celulaRubrica(rubrica.getPromptText(),
                item -> item.equals(escolha) && !categoria.isBlank() ? categoria : item.getNome()));
        estado.setText(proposta.origem() + " · Rubrica a guardar · " + escolha.getNome() + ". Podes alterá-la.");
    }

    private void consultarExterno(BorderPane vista, Consumer<String> sugerir, boolean repetir) {
        espera.stop();
        var pedido = versaoConsulta;
        String numero = nif.getText();
        record Consulta(NifPt.Empresa empresa, boolean limite) {}
        ControlosView.executarConta(vista, externo, estado, () -> {
            try {
                return new Consulta(api.apply(numero), false);
            } catch (NifPt.LimiteMinuto limite) {
                if (!repetir) throw limite;
                return new Consulta(null, true);
            }
        }, resultado -> {
            if (pedido != versaoConsulta || !numero.equals(nif.getText())) return;
            if (resultado.limite()) {
                estado.setText("Limite do nif.pt atingido. Vamos tentar novamente em 65 segundos. "
                        + "Podes escolher a rubrica manualmente e limpar o NIF para guardar só o nome comercial.");
                espera.setOnFinished(e -> {
                    if (vista.getScene() != null && vista.getScene().getRoot() == vista
                            && numero.equals(nif.getText()) && !vista.isDisabled()) {
                        consultarExterno(vista, sugerir, false);
                    }
                });
                espera.playFromStart();
            } else if (resultado.empresa() == null) {
                detalhes.setText("Sem registo no nif.pt. Consulta local disponível.");
                consultar.fire();
            } else {
                aplicarResposta(resultado.empresa(), sugerir);
            }
        });
    }

    private void aplicarResposta(NifPt.Empresa resultado, Consumer<String> sugerir) {
        String info = resultado.nome();
        if (!resultado.atividade().isBlank()) info += " · " + resultado.atividade();
        if (!resultado.estado().isBlank()) info += " · " + switch (resultado.estado().toLowerCase(java.util.Locale.ROOT)) {
            case "active" -> "Ativa";
            case "inactive" -> "Inativa";
            default -> resultado.estado();
        };
        detalhes.setText(info.length() > 100 ? info.substring(0, 97) + "…" : info);
        ControlosView.detalhe(detalhes, info);
        if (resultado.principalInferido()) {
            detalhes.setText(detalhes.getText() + "\nVárias atividades sem CAE principal indicado. Confirma a categoria.");
        }
        var codigo = resultado.caePrincipal();
        if (codigo.isBlank()) {
            // Tentar o fornecedor local antes de propor o registo sem associação.
            aplicarFornecedor(nif.getText(), resultado.nome(), "", resultado);
            consultar.fire();
            return;
        }
        if (resultado.confirmar(nif.getText(), resultado.nome(), codigo) == null) {
            estado.setText("Os dados não correspondem ao NIF atual. Volta a consultar.");
            return;
        }
        aplicarFornecedor(nif.getText(), resultado.nome(), codigo, resultado);
        estado.setText("Fornecedor confirmado em nif.pt.");
        sugerir.accept(codigo);
    }

    private void aplicarFornecedor(String numero, String denominacao, String codigo, NifPt.Empresa empresa) {
        preencher(new Dados(numero, denominacao, codigo, empresa));
        if (comercial.getText().isBlank()) comercial.setText(denominacao);
    }

    Dados dados() {
        return automaticos == null ? new Dados(nif.getText(), "", "") : automaticos;
    }

    void preencher(Dados dados) {
        nif.setText(dados.nif());
        automaticos = dados.nome().isBlank() ? null : dados;
        externo.setVisible(false);
    }
}
