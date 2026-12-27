package com.gestaofinanceira.view;

import com.gestaofinanceira.controller.orcamento.PropostaOrcamentoService;
import com.gestaofinanceira.controller.orcamento.PropostaOrcamentoService.PropostaPendente;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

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
        Label titulo = new Label(texto);
        titulo.getStyleClass().add("section-title");
        return titulo;
    }

    void limpar() {
        selecionada = null;
    }

    void ligar(BorderPane vista, String ecra, Consumer<String> navegar) {
        PropostaOrcamentoService servico = movimentos.servicos().propostas;
        Label estado = (Label) vista.lookup("#page-subtitle");
        VBox corpo = (VBox) vista.lookup(".page-body");
        FlowPane acoes = (FlowPane) corpo.lookup(".responsive-actions");
        if (ecra.equals("proposta-detalhe")) {
            detalhe(vista, corpo, acoes, estado, servico, navegar);
            return;
        }
        VBox cartao = (VBox) corpo.lookup(".card");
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
            carregarPagina(vista, true, () -> {
                List<OrcamentoAnual> rascunhos = new ArrayList<>();
                if (gerir) {
                    for (OrcamentoAnual plano : orcamentos.planosPessoais()) {
                        if (plano.isEditavel() && !plano.isConfirmado()) rascunhos.add(plano);
                    }
                }
                return new Listas(List.copyOf(rascunhos), servico.listarPropostasPendentes());
            }, listas -> {
                if (gerir) {
                    cartao.getChildren().add(titulo("Em preparação"));
                    if (listas.rascunhos().isEmpty()) cartao.getChildren().add(mensagem("Sem rascunhos neste ambiente."));
                    for (OrcamentoAnual plano : listas.rascunhos()) {
                        cartao.getChildren().add(botao(movimentos.nomeContexto(plano.getAgregado()) + " · " + plano.getAno() + " · Rever proposta", () -> {
                            orcamentos.selecionarAno(plano.getAno());
                            navegar.accept("orcamento-detalhe");
                        }));
                    }
                }
                cartao.getChildren().add(titulo("Recebidas"));
                if (!listas.recebidas().isEmpty()) {
                    cartao.getChildren().add(mensagem("Ao aceitar uma proposta, concluis a entrada no agregado."));
                }
                for (PropostaPendente proposta : listas.recebidas()) {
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
        PropostaPendente proposta = selecionada;
        if (proposta == null) {
            corpo.getChildren().setAll(acoes);
            estado.setText("Escolhe primeiro uma proposta.");
            return;
        }
        estado.setText(proposta.agregado() + " · " + proposta.ano());
        GridPane grelha = (GridPane) corpo.lookup(".responsive-grid");
        VBox resumo = (VBox) grelha.getChildren().get(0);
        VBox rubricas = (VBox) grelha.getChildren().get(1);
        FlowPane botoes = (FlowPane) corpo.lookup("#proposal-actions");
        botoes.getChildren().clear();
        resumo.getChildren().clear();
        rubricas.getChildren().clear();
        carregar(vista, estado, () -> servico.consultarPropostaPendente(proposta.membroId(), proposta.orcamentoId()), linhas -> {
            estado.setText(proposta.agregado() + " · " + proposta.ano());
            orcamentos.preencherResumo(resumo, linhas, "Proposta de " + proposta.ano(), proposta.agregado(),
                    "Saldo proposto");
            mostrarRubricas(rubricas, linhas);
            Runnable concluir = () -> {
                limpar();
                navegar.accept("membros");
            };
            Button aceitar = confirmar(vista, estado, "Aceitar proposta",
                    "Entrar no agregado «" + proposta.agregado() + "» com o orçamento de " + proposta.ano() + "?",
                    () -> servico.responderProposta(proposta, true), concluir);
            aceitar.getStyleClass().setAll("button", "action-button");
            Button recusar = confirmarPerigo(vista, estado, "Recusar proposta",
                    "Recusar a entrada em «" + proposta.agregado() + "»? Para entrar mais tarde, precisas de um novo convite.",
                    () -> servico.responderProposta(proposta, false), concluir);
            botoes.getChildren().addAll(aceitar, recusar);
        });
    }

    private void mostrarRubricas(VBox painel, List<LinhaOrcamento> linhas) {
        Locale portugal = Locale.forLanguageTag("pt-PT");
        NumberFormat moeda = NumberFormat.getCurrencyInstance(portugal);
        Label titulo = new Label("Proposta por categoria");
        titulo.getStyleClass().add("section-title");
        ComboBox<String> periodo = new ComboBox<String>();
        periodo.setAccessibleText("Período da proposta por categoria");
        periodo.getStyleClass().add("soft-field");
        periodo.getItems().add("Ano completo");
        for (Month mes : Month.values()) periodo.getItems().add(mes.getDisplayName(TextStyle.FULL, portugal));
        VBox valores = new VBox(6);
        periodo.getSelectionModel().selectedIndexProperty().addListener((obs, anterior, indice) -> {
            int mes = indice.intValue();
            valores.getChildren().clear();
            for (LinhaOrcamento linha : linhas) {
                BigDecimal valor = mes <= 0 ? linha.getValorPrevisto() : linha.getValorDoMes(mes);
                String nome = linha.getRubrica().getNome();
                if (linha.temPercentagemRendimento()) {
                    nome += " (" + linha.getPercentagemRendimento().toPlainString().replace('.', ',') + "%)";
                }
                Label descricao = new Label(nome + " · " + moeda.format(valor));
                descricao.setWrapText(true);
                valores.getChildren().add(descricao);
            }
        });
        painel.getChildren().setAll(titulo, periodo, valores);
        periodo.getSelectionModel().selectFirst();
    }

    private void criar(BorderPane vista, Label estado, VBox cartao, PropostaOrcamentoService servico,
                       Consumer<String> navegar) {
        estado.setText("Distribuir o rendimento por categorias de gastos");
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
        List<Rubrica> rubricas = opcoesProposta.rubricas();
        for (OrcamentoAnual plano : opcoesProposta.planos()) {
            if (plano.isConfirmado() || !plano.isEditavel() || !plano.isAtivo()) continue;
            Label ano = new Label(movimentos.nomeContexto(plano.getAgregado()) + " · " + plano.getAno());
            ano.getStyleClass().add("section-title");
            Runnable voltar = () -> {
                orcamentos.selecionarAno(plano.getAno());
                navegar.accept("budget");
            };
            cartao.getChildren().addAll(ano, confirmar(vista, estado, "Usar ano anterior",
                    "Copiar as categorias e os valores do ano anterior para " + plano.getAno() + "?",
                    () -> servico.guardarPropostaPeloAnoAnterior(plano.getId()), voltar));
            TextField percentagem = new TextField();
            percentagem.getStyleClass().add("soft-field");
            percentagem.setPromptText("75,50");
            Label rotulo = new Label("Percentagem do rendimento a distribuir (obrigatória)");
            rotulo.setWrapText(true);
            rotulo.setLabelFor(percentagem);
            CheckBox individual = new CheckBox("Indicar uma percentagem por categoria");
            VBox previa = new VBox(10);
            LinkedHashMap<CheckBox, TextField> escolhas = new LinkedHashMap<CheckBox, TextField>();
            Runnable limparPrevia = () -> previa.getChildren().clear();
            percentagem.textProperty().addListener(obs -> limparPrevia.run());
            individual.selectedProperty().addListener(obs -> limparPrevia.run());
            FlowPane opcoes = new FlowPane(12, 8);
            for (Rubrica rubrica : rubricas) {
                if (!TipoRubrica.GASTO.equals(rubrica.getTipoRubrica().getDesignacao())) continue;
                CheckBox opcao = new CheckBox(rubrica.getNome());
                opcao.setUserData(rubrica);
                opcao.setWrapText(true);
                opcao.setMaxWidth(200);
                TextField parcela = new TextField();
                parcela.getStyleClass().add("soft-field");
                parcela.setPrefColumnCount(5);
                parcela.setPromptText("%");
                parcela.setAccessibleText("Percentagem de " + rubrica.getNome());
                parcela.visibleProperty().bind(individual.selectedProperty());
                parcela.managedProperty().bind(parcela.visibleProperty());
                parcela.disableProperty().bind(opcao.selectedProperty().not().or(individual.selectedProperty().not()));
                opcao.selectedProperty().addListener(obs -> limparPrevia.run());
                parcela.textProperty().addListener(obs -> limparPrevia.run());
                escolhas.put(opcao, parcela);
                VBox grupo = new VBox(4, new HBox(8, opcao, parcela));
                grupo.setMaxWidth(300);
                opcoes.getChildren().add(grupo);
            }
            if (escolhas.isEmpty()) {
                cartao.getChildren().add(mensagem("Sem categorias de gasto disponíveis para distribuir o rendimento."));
                continue;
            }
            Label aviso = mensagem("");
            aviso.managedProperty().bind(aviso.textProperty().isNotEmpty());
            ValidacaoFormulario campos = new ValidacaoFormulario(aviso);
            campos.adicionar(percentagem, () -> erroTotal(percentagem, individual, escolhas), individual.selectedProperty());
            campos.adicionar(escolhas.keySet().iterator().next(), () ->
                    escolhas.keySet().stream().anyMatch(CheckBox::isSelected)
                            ? null : "Escolhe pelo menos uma categoria de gasto.");
            escolhas.forEach((opcao, parcela) -> campos.adicionar(parcela,
                    () -> erroPercentagem(parcela), opcao.selectedProperty()));
            Button gerar = new Button("Distribuir em partes iguais");
            gerar.getStyleClass().add("action-button");
            ControlosView.detalhe(gerar, "Guarda a distribuição das categorias selecionadas no rascunho.");
            individual.selectedProperty().addListener((obs, anterior, ativo) ->
                    gerar.setText(ativo ? "Distribuir por categoria" : "Distribuir em partes iguais"));
            Button rever = new Button("Pré-visualizar proposta");
            rever.getStyleClass().add("outline-button");
            ControlosView.detalhe(rever, "Mostra os valores por categoria sem alterar o rascunho.");
            acao(rever, () -> {
                if (!campos.validar()) return;
                Distribuicao dados = lerDistribuicao(percentagem, individual, escolhas);
                limparPrevia.run();
                executarConta(vista, rever, estado, () -> prever(servico, plano, dados), linhas -> {
                    orcamentos.preencherResumo(previa, linhas, "Pré-visualização · " + plano.getAno(),
                            "Inclui as categorias existentes. Ainda não foram gravadas alterações.", "Saldo proposto");
                    VBox detalhe = new VBox(6);
                    mostrarRubricas(detalhe, linhas);
                    previa.getChildren().add(detalhe);
                });
            });
            acao(gerar, () -> {
                if (!campos.validar()) return;
                Distribuicao dados = lerDistribuicao(percentagem, individual, escolhas);
                executarConta(vista, gerar, estado, () -> guardar(servico, plano.getId(), dados),
                        resultado -> voltar.run());
            });
            cartao.getChildren().addAll(aviso, rotulo, percentagem, individual,
                    mensagem("Categorias de gasto (pelo menos uma)"), opcoes, rever, previa, gerar);
        }
        if (cartao.getChildren().isEmpty()) cartao.getChildren().add(mensagem("Cria primeiro um orçamento em preparação."));
        cartao.getChildren().add(botao("Abrir orçamento", () -> navegar.accept("budget")));
    }

    private record Distribuicao(BigDecimal limite, boolean individual, List<Rubrica> rubricas,
                                LinkedHashMap<Rubrica, BigDecimal> parcelas) {}

    private String erroPercentagem(TextField campo) {
        String texto = campo.getText().strip();
        if (texto.isEmpty()) return "Indica a percentagem.";
        if (!texto.matches("\\d+(?:[,.]\\d{1,2})?")) return "Usa até duas casas decimais, como em 12,50.";
        BigDecimal valor = lerPercentagem(campo);
        return valor.signum() > 0 && valor.compareTo(LinhaOrcamento.PERCENTAGEM_MAXIMA) <= 0
                ? null : "Usa uma percentagem entre 0,01 e 100.";
    }

    private String erroTotal(TextField limite, CheckBox individual, LinkedHashMap<CheckBox, TextField> escolhas) {
        String erro = erroPercentagem(limite);
        if (erro != null || !individual.isSelected()) return erro;
        BigDecimal soma = BigDecimal.ZERO;
        for (CheckBox opcao : escolhas.keySet()) {
            if (!opcao.isSelected()) continue;
            TextField parcela = escolhas.get(opcao);
            if (erroPercentagem(parcela) != null) return null;
            soma = soma.add(lerPercentagem(parcela));
        }
        return soma.compareTo(lerPercentagem(limite)) <= 0 ? null
                : "As categorias somam " + soma.toPlainString().replace('.', ',') + " %. Revê o limite ou as parcelas.";
    }

    private Distribuicao lerDistribuicao(TextField limite, CheckBox individual,
                                        LinkedHashMap<CheckBox, TextField> escolhas) {
        ArrayList<Rubrica> selecionadas = new ArrayList<>();
        LinkedHashMap<Rubrica, BigDecimal> parcelas = new LinkedHashMap<>();
        for (CheckBox opcao : escolhas.keySet()) {
            if (!opcao.isSelected()) continue;
            Rubrica rubrica = (Rubrica) opcao.getUserData();
            selecionadas.add(rubrica);
            if (individual.isSelected()) parcelas.put(rubrica, lerPercentagem(escolhas.get(opcao)));
        }
        return new Distribuicao(lerPercentagem(limite), individual.isSelected(), selecionadas, parcelas);
    }

    private List<LinhaOrcamento> prever(PropostaOrcamentoService servico, OrcamentoAnual plano, Distribuicao dados) {
        List<LinhaOrcamento> atuais = movimentos.servicos().orcamentos.consultarDetalhe(plano.getId());
        List<LinhaOrcamento> novas = dados.individual()
                ? servico.gerarPorRubrica(plano, atuais, dados.limite(), dados.parcelas())
                : servico.gerarEmPartesIguais(plano, atuais, dados.limite(), dados.rubricas());
        ArrayList<LinhaOrcamento> todas = new ArrayList<>(atuais);
        todas.addAll(novas);
        return todas;
    }

    private List<LinhaOrcamento> guardar(PropostaOrcamentoService servico, Long planoId, Distribuicao dados) {
        if (dados.individual()) {
            LinkedHashMap<Long, BigDecimal> porId = new LinkedHashMap<Long, BigDecimal>();
            dados.parcelas().forEach((rubrica, parte) -> porId.put(rubrica.getId(), parte));
            return servico.guardarPropostaPorRubrica(planoId, dados.limite(), porId);
        }
        List<Long> ids = dados.rubricas().stream().map(Rubrica::getId).toList();
        return servico.guardarPropostaEmPartesIguais(planoId, dados.limite(), ids);
    }

    private BigDecimal lerPercentagem(TextField campo) {
        return new BigDecimal(campo.getText().strip().replace(',', '.'));
    }
}
