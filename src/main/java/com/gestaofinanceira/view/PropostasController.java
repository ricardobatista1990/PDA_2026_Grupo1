package com.gestaofinanceira.view;

import com.gestaofinanceira.controller.orcamento.PropostaOrcamentoService;
import com.gestaofinanceira.controller.orcamento.PropostaOrcamentoService.PropostaPendente;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.layout.GridPane;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.function.Consumer;

import static com.gestaofinanceira.view.ControlosView.*;

final class PropostasController {
    private final MovimentosController movimentos;
    private final OrcamentosController orcamentos;
    private PropostaPendente selecionada;

    PropostasController(MovimentosController movimentos, OrcamentosController orcamentos) {
        this.movimentos = movimentos;
        this.orcamentos = orcamentos;
    }

    private Label titulo(String texto) {
        var titulo = new Label(texto);
        titulo.getStyleClass().add("section-title");
        return titulo;
    }

    void limpar() {
        selecionada = null;
    }

    void ligar(BorderPane vista, String ecra, Consumer<String> navegar) {
        var servico = movimentos.servicos().propostas;
        var estado = (Label) vista.lookup("#page-subtitle");
        var corpo = (VBox) vista.lookup(".page-body");
        var acoes = (FlowPane) corpo.lookup(".responsive-actions");
        if (ecra.equals("proposta-detalhe")) {
            detalhe(vista, corpo, acoes, estado, servico, navegar);
            return;
        }
        var cartao = (VBox) corpo.lookup(".card");
        if (cartao.getParent() != corpo) ((GridPane) cartao.getParent()).getChildren().remove(cartao);
        corpo.getChildren().setAll(acoes, cartao);
        cartao.getChildren().clear();
        acoes.getChildren().clear();
        if (ecra.equals("propostas")) {
            limpar();
            estado.setText("Planeamento anual e propostas recebidas");
            acoes.getChildren().add(botao("Orçamento", () -> navegar.accept("budget")));
            acoes.getChildren().add(botao("Membros e convites", () -> navegar.accept("membros")));
            boolean gerir = movimentos.gestorAtual();
            if (gerir && movimentos.partilhado() != null) {
                acoes.getChildren().add(botao("Criar proposta", () -> navegar.accept("proposta-criar")));
            }
            record Listas(List<OrcamentoAnual> rascunhos, List<PropostaPendente> recebidas) {}
            carregarPagina(vista, true, () -> new Listas(gerir ? orcamentos.planosPessoais().stream()
                    .filter(p -> p.isEditavel() && !p.isConfirmado()).toList() : List.of(),
                    servico.listarPropostasPendentes()), listas -> {
                if (gerir) {
                    cartao.getChildren().add(titulo("Em preparação"));
                    if (listas.rascunhos().isEmpty()) cartao.getChildren().add(mensagem("Sem rascunhos neste ambiente."));
                    for (var plano : listas.rascunhos()) {
                        cartao.getChildren().add(botao(movimentos.nomeContexto(plano.getAgregado()) + " · " + plano.getAno() + " · Rever proposta", () -> {
                            orcamentos.selecionarAno(plano.getAno());
                            navegar.accept("orcamento-detalhe");
                        }));
                    }
                }
                cartao.getChildren().add(titulo("Recebidas"));
                for (var proposta : listas.recebidas()) {
                    cartao.getChildren().add(botao(proposta.agregado() + " · " + proposta.ano(), () -> {
                        selecionada = proposta;
                        navegar.accept("proposta-detalhe");
                    }));
                }
                if (listas.recebidas().isEmpty()) cartao.getChildren().add(mensagem("Sem propostas por responder."));
            });
            return;
        }
        acoes.getChildren().add(botao("Voltar às propostas", () -> navegar.accept("propostas")));
        criar(vista, estado, cartao, servico, navegar);
    }

    private void detalhe(BorderPane vista, VBox corpo, FlowPane acoes, Label estado,
                         PropostaOrcamentoService servico, Consumer<String> navegar) {
        acoes.getChildren().setAll(botao("Voltar às propostas", () -> navegar.accept("propostas")));
        var proposta = selecionada;
        if (proposta == null) {
            corpo.getChildren().setAll(acoes);
            estado.setText("Escolhe primeiro uma proposta.");
            return;
        }
        estado.setText(proposta.agregado() + " · " + proposta.ano());
        var grelha = (GridPane) corpo.lookup(".responsive-grid");
        var resumo = (VBox) grelha.getChildren().get(0);
        var rubricas = (VBox) grelha.getChildren().get(1);
        var resposta = (VBox) corpo.getChildren().get(2);
        resposta.getChildren().setAll(resposta.lookup(".section-title"), resposta.lookup(".responsive-actions"));
        var botoes = (FlowPane) resposta.lookup(".responsive-actions");
        botoes.getChildren().clear();
        resumo.getChildren().clear();
        rubricas.getChildren().clear();
        carregar(vista, estado, () -> servico.consultarPropostaPendente(proposta.membroId(), proposta.orcamentoId()), linhas -> {
            estado.setText(proposta.agregado() + " · " + proposta.ano());
            orcamentos.preencherResumo(resumo, linhas, "Proposta de " + proposta.ano(), proposta.agregado());
            var periodo = mostrarRubricas(rubricas, linhas);
            if (!linhas.isEmpty()) {
                var rubrica = new ComboBox<String>();
                rubrica.setPromptText("Rubrica");
                for (var linha : linhas) rubrica.getItems().add(linha.getRubrica().getNome());
                var valor = new TextField();
                valor.setPromptText("Sugestão mensal (€)");
                var enviar = new Button("Sugerir ao gestor");
                enviar.getStyleClass().add("secondary-button");
                enviar.setOnAction(e -> {
                    int mes = periodo.getSelectionModel().getSelectedIndex();
                    int indice = rubrica.getSelectionModel().getSelectedIndex();
                    String texto = valor.getText().strip().replace(',', '.');
                    if (mes < 1 || indice < 0 || !texto.matches("[0-9]+([.][0-9]{1,2})?")) {
                        estado.setText("Seleciona um mês na previsão, uma rubrica e um valor em euros.");
                        return;
                    }
                    executarConta(vista, enviar, estado, () -> {
                        servico.sugerirValor(proposta, linhas.get(indice).getId(), mes, new BigDecimal(texto));
                        return "Sugestão enviada ao gestor. A proposta continua pendente.";
                    }, estado::setText);
                });
                rubricas.getChildren().addAll(mensagem("Escolhe um mês acima para sugerir outro valor."),
                        new FlowPane(8, 8, rubrica, valor, enviar));
            }
            for (boolean aceitar : new boolean[]{true, false}) {
                String acao = aceitar ? "Aceitar proposta" : "Recusar proposta";
                botoes.getChildren().add(confirmar(vista, estado, acao,
                        acao + " de " + proposta.agregado() + " para " + proposta.ano() + "?",
                        () -> servico.responderProposta(proposta, aceitar), () -> {
                            limpar();
                            navegar.accept("membros");
                        }));
            }
        });
    }

    private ComboBox<String> mostrarRubricas(VBox painel, List<LinhaOrcamento> linhas) {
        var portugal = Locale.forLanguageTag("pt-PT");
        var moeda = NumberFormat.getCurrencyInstance(portugal);
        var titulo = new Label("Previsão por rubrica");
        titulo.getStyleClass().add("section-title");
        var periodo = new ComboBox<String>();
        periodo.setAccessibleText("Período da previsão por rubrica");
        periodo.getStyleClass().add("soft-field");
        periodo.getItems().add("Ano completo");
        for (var mes : Month.values()) periodo.getItems().add(mes.getDisplayName(TextStyle.FULL, portugal));
        var valores = new VBox(6);
        periodo.getSelectionModel().selectedIndexProperty().addListener((obs, anterior, indice) -> {
            int mes = indice.intValue();
            valores.getChildren().clear();
            for (var linha : linhas) {
                var valor = mes <= 0 ? linha.getValorPrevisto() : linha.getValorDoMes(mes);
                String nome = linha.getRubrica().getNome();
                if (linha.temPercentagemRendimento()) {
                    nome += " (" + linha.getPercentagemRendimento().toPlainString().replace('.', ',') + "%)";
                }
                var descricao = new Label(nome + " · " + moeda.format(valor));
                descricao.setWrapText(true);
                valores.getChildren().add(descricao);
            }
        });
        painel.getChildren().setAll(titulo, periodo, valores);
        periodo.getSelectionModel().selectFirst();
        return periodo;
    }

    private void criar(BorderPane vista, Label estado, VBox cartao, PropostaOrcamentoService servico,
                       Consumer<String> navegar) {
        estado.setText("Gerar linhas no orçamento em preparação");
        if (movimentos.partilhado() == null) {
            cartao.getChildren().add(mensagem("Seleciona um agregado partilhado em Membros e convites."));
            return;
        }
        if (!movimentos.gestorAtual()) {
            cartao.getChildren().add(mensagem("Só o gestor do agregado pode criar propostas."));
            return;
        }
        carregarPagina(vista, () -> new DadosProposta(movimentos.catalogo().listar(false), orcamentos.planosPessoais()),
                dados -> mostrarCriacao(vista, estado, cartao, servico, navegar, dados));
    }

    private record DadosProposta(List<Rubrica> rubricas, List<OrcamentoAnual> planos) {}

    private void mostrarCriacao(BorderPane vista, Label estado, VBox cartao, PropostaOrcamentoService servico,
                                Consumer<String> navegar, DadosProposta opcoesProposta) {
        var rubricas = opcoesProposta.rubricas();
        for (var plano : opcoesProposta.planos()) {
            if (plano.isConfirmado() || !plano.isEditavel() || !plano.isAtivo()) continue;
            var ano = new Label(movimentos.nomeContexto(plano.getAgregado()) + " · " + plano.getAno());
            ano.getStyleClass().add("section-title");
            var percentagem = new TextField();
            percentagem.setPromptText("Percentagem do rendimento a distribuir");
            var individual = new CheckBox("Indicar uma percentagem por rubrica");
            var previa = new VBox(10);
            var escolhas = new LinkedHashMap<CheckBox, TextField>();
            Runnable limparPrevia = () -> previa.getChildren().clear();
            percentagem.textProperty().addListener(obs -> limparPrevia.run());
            individual.selectedProperty().addListener(obs -> limparPrevia.run());
            var opcoes = new FlowPane(12, 8);
            for (var rubrica : rubricas) {
                if (!TipoRubrica.GASTO.equals(rubrica.getTipoRubrica().getDesignacao())) continue;
                var opcao = new CheckBox(rubrica.getNome());
                opcao.setUserData(rubrica);
                var parcela = new TextField();
                parcela.setPrefColumnCount(5);
                parcela.setPromptText("%");
                parcela.setAccessibleText("Percentagem de " + rubrica.getNome());
                parcela.visibleProperty().bind(individual.selectedProperty());
                parcela.managedProperty().bind(parcela.visibleProperty());
                parcela.disableProperty().bind(opcao.selectedProperty().not());
                opcao.selectedProperty().addListener(obs -> limparPrevia.run());
                parcela.textProperty().addListener(obs -> limparPrevia.run());
                escolhas.put(opcao, parcela);
                opcoes.getChildren().add(new javafx.scene.layout.HBox(6, opcao, parcela));
            }
            Runnable voltar = () -> {
                orcamentos.selecionarAno(plano.getAno());
                navegar.accept("budget");
            };
            var gerar = new Button("Distribuir em partes iguais");
            gerar.getStyleClass().add("action-button");
            individual.selectedProperty().addListener((obs, anterior, ativo) ->
                    gerar.setText(ativo ? "Distribuir por rubrica" : "Distribuir em partes iguais"));
            var rever = new Button("Pré-visualizar proposta");
            rever.getStyleClass().add("outline-button");
            acao(rever, () -> {
                var dados = lerDistribuicao(percentagem, individual, escolhas, estado);
                if (dados == null) return;
                limparPrevia.run();
                executarConta(vista, rever, estado, () -> prever(servico, plano, dados), linhas -> {
                    orcamentos.preencherResumo(previa, linhas, "Pré-visualização · " + plano.getAno(),
                            "Inclui as linhas existentes. Ainda não foram gravadas alterações.");
                    var detalhe = new VBox(6);
                    mostrarRubricas(detalhe, linhas);
                    previa.getChildren().add(detalhe);
                });
            });
            acao(gerar, () -> {
                var dados = lerDistribuicao(percentagem, individual, escolhas, estado);
                if (dados == null) return;
                executarConta(vista, gerar, estado, () -> guardar(servico, plano.getId(), dados),
                        resultado -> voltar.run());
            });
            cartao.getChildren().addAll(ano, confirmar(vista, estado, "Usar ano anterior",
                    "Copiar as linhas do ano anterior para " + plano.getAno() + "?",
                    () -> servico.guardarPropostaPeloAnoAnterior(plano.getId()), voltar), percentagem, individual, opcoes, rever, previa, gerar);
        }
        if (cartao.getChildren().isEmpty()) cartao.getChildren().add(mensagem("Cria primeiro um orçamento em preparação."));
        cartao.getChildren().add(botao("Abrir orçamento", () -> navegar.accept("budget")));
    }

    private record Distribuicao(BigDecimal limite, boolean individual, List<Rubrica> rubricas,
                                LinkedHashMap<Rubrica, BigDecimal> parcelas) {}

    private Distribuicao lerDistribuicao(TextField limite, CheckBox individual,
                                        LinkedHashMap<CheckBox, TextField> escolhas, Label estado) {
        try {
            var selecionadas = new ArrayList<Rubrica>();
            var parcelas = new LinkedHashMap<Rubrica, BigDecimal>();
            for (var opcao : escolhas.keySet()) {
                if (!opcao.isSelected()) continue;
                var rubrica = (Rubrica) opcao.getUserData();
                selecionadas.add(rubrica);
                if (individual.isSelected()) parcelas.put(rubrica, lerPercentagem(escolhas.get(opcao)));
            }
            return new Distribuicao(lerPercentagem(limite), individual.isSelected(), selecionadas, parcelas);
        } catch (NumberFormatException erro) {
            estado.setText("Indica uma percentagem válida.");
            return null;
        }
    }

    private List<LinhaOrcamento> prever(PropostaOrcamentoService servico, OrcamentoAnual plano, Distribuicao dados) {
        var atuais = movimentos.servicos().orcamentos.consultarDetalhe(plano.getId());
        var novas = dados.individual()
                ? servico.gerarPorRubrica(plano, atuais, dados.limite(), dados.parcelas())
                : servico.gerarEmPartesIguais(plano, atuais, dados.limite(), dados.rubricas());
        var todas = new ArrayList<>(atuais);
        todas.addAll(novas);
        return todas;
    }

    private List<LinhaOrcamento> guardar(PropostaOrcamentoService servico, Long planoId, Distribuicao dados) {
        if (dados.individual()) {
            var porId = new LinkedHashMap<Long, BigDecimal>();
            dados.parcelas().forEach((rubrica, parte) -> porId.put(rubrica.getId(), parte));
            return servico.guardarPropostaPorRubrica(planoId, dados.limite(), porId);
        }
        var ids = dados.rubricas().stream().map(Rubrica::getId).toList();
        return servico.guardarPropostaEmPartesIguais(planoId, dados.limite(), ids);
    }

    private BigDecimal lerPercentagem(TextField campo) {
        return new BigDecimal(campo.getText().strip().replace(',', '.'));
    }
}
