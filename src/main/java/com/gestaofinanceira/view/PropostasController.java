package com.gestaofinanceira.view;

import com.gestaofinanceira.controller.orcamento.PropostaOrcamentoService;
import com.gestaofinanceira.controller.orcamento.PropostaOrcamentoService.PropostaPendente;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.ArrayList;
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

    void limpar() {
        selecionada = null;
    }

    void ligar(BorderPane vista, String ecra, Consumer<String> navegar) {
        var servico = new PropostaOrcamentoService(movimentos.autenticacao());
        var estado = (Label) vista.lookup("#page-subtitle");
        var corpo = (VBox) vista.lookup(".page-body");
        var acoes = (FlowPane) corpo.lookup(".responsive-actions");
        var cartao = (VBox) corpo.lookup(".card");
        if (cartao.getParent() != corpo) ((javafx.scene.layout.GridPane) cartao.getParent()).getChildren().remove(cartao);
        corpo.getChildren().setAll(acoes, cartao);
        cartao.getChildren().clear();
        acoes.getChildren().clear();
        if (ecra.equals("propostas")) {
            limpar();
            estado.setText("Propostas recebidas · participações pendentes");
            acoes.getChildren().add(botao("Membros e convites", () -> navegar.accept("membros")));
            if (movimentos.partilhado() != null && movimentos.gestorAtual()) {
                acoes.getChildren().add(botao("Criar proposta", () -> navegar.accept("proposta-criar")));
            }
            for (var proposta : servico.listarPropostasPendentes()) {
                cartao.getChildren().add(botao(proposta.agregado() + " · " + proposta.ano(), () -> {
                    selecionada = proposta;
                    navegar.accept("proposta-detalhe");
                }));
            }
            if (cartao.getChildren().isEmpty()) cartao.getChildren().add(mensagem("Sem propostas confirmadas por responder."));
            return;
        }
        acoes.getChildren().add(botao("Voltar às propostas", () -> navegar.accept("propostas")));
        if (ecra.equals("proposta-criar")) {
            criar(vista, estado, cartao, servico, navegar);
            return;
        }
        var proposta = selecionada;
        if (proposta == null) {
            estado.setText("Escolhe primeiro uma proposta.");
            return;
        }
        estado.setText(proposta.agregado() + " · " + proposta.ano());
        var moeda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-PT"));
        var linhas = servico.consultarPropostaPendente(proposta.membroId(), proposta.orcamentoId());
        for (var linha : linhas) {
            cartao.getChildren().add(new Label(linha.getRubrica().getNome() + " · "
                    + moeda.format(linha.getValorPrevisto()) + " / ano"));
        }
        for (boolean aceitar : new boolean[]{true, false}) {
            String acao = aceitar ? "Aceitar proposta" : "Recusar proposta";
            cartao.getChildren().add(confirmar(vista, estado, acao, acao + " de " + proposta.agregado() + "?",
                    () -> servico.responderProposta(proposta, aceitar), () -> {
                        limpar();
                        navegar.accept("membros");
                    }));
        }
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
        var rubricas = movimentos.catalogo().listar(false);
        for (var plano : orcamentos.planosPessoais()) {
            if (plano.isConfirmado() || !plano.isEditavel() || !plano.isAtivo()) continue;
            var ano = new Label(plano.getAgregado().getNome() + " · " + plano.getAno());
            ano.getStyleClass().add("section-title");
            var percentagem = new TextField();
            percentagem.setPromptText("Percentagem do rendimento a distribuir");
            var individual = new CheckBox("Indicar uma percentagem por rubrica");
            var escolhas = new LinkedHashMap<CheckBox, TextField>();
            var opcoes = new FlowPane(12, 8);
            for (var rubrica : rubricas) {
                if (!TipoRubrica.GASTO.equals(rubrica.getTipoRubrica().getDesignacao())) continue;
                var opcao = new CheckBox(rubrica.getNome());
                opcao.setUserData(rubrica.getId());
                var parcela = new TextField();
                parcela.setPrefColumnCount(5);
                parcela.setPromptText("%");
                parcela.setAccessibleText("Percentagem de " + rubrica.getNome());
                parcela.visibleProperty().bind(individual.selectedProperty());
                parcela.managedProperty().bind(parcela.visibleProperty());
                parcela.disableProperty().bind(opcao.selectedProperty().not());
                escolhas.put(opcao, parcela);
                opcoes.getChildren().add(new javafx.scene.layout.HBox(6, opcao, parcela));
            }
            Runnable voltar = () -> {
                orcamentos.selecionarAno(plano.getAno());
                navegar.accept("budget");
            };
            var gerar = new javafx.scene.control.Button("Distribuir em partes iguais");
            gerar.getStyleClass().add("action-button");
            individual.selectedProperty().addListener((obs, anterior, ativo) ->
                    gerar.setText(ativo ? "Distribuir por rubrica" : "Distribuir em partes iguais"));
            acao(gerar, () -> {
                var ids = new ArrayList<Long>();
                var parcelas = new LinkedHashMap<Long, BigDecimal>();
                boolean porRubrica = individual.isSelected();
                try {
                    var valor = lerPercentagem(percentagem);
                    for (var opcao : escolhas.keySet()) {
                        if (!opcao.isSelected()) continue;
                        Long id = (Long) opcao.getUserData();
                        if (porRubrica) parcelas.put(id, lerPercentagem(escolhas.get(opcao)));
                        else ids.add(id);
                    }
                    executarConta(vista, gerar, estado, () -> porRubrica
                            ? servico.guardarPropostaPorRubrica(plano.getId(), valor, parcelas)
                            : servico.guardarPropostaEmPartesIguais(plano.getId(), valor, ids), resultado -> voltar.run());
                } catch (NumberFormatException erro) {
                    estado.setText("Indica uma percentagem válida.");
                }
            });
            cartao.getChildren().addAll(ano, confirmar(vista, estado, "Usar ano anterior",
                    "Copiar as linhas do ano anterior para " + plano.getAno() + "?",
                    () -> servico.guardarPropostaPeloAnoAnterior(plano.getId()), voltar), percentagem, individual, opcoes, gerar);
        }
        if (cartao.getChildren().isEmpty()) cartao.getChildren().add(mensagem("Cria primeiro um orçamento em preparação."));
        cartao.getChildren().add(botao("Abrir orçamento", () -> navegar.accept("budget")));
    }

    private BigDecimal lerPercentagem(TextField campo) {
        return new BigDecimal(campo.getText().strip().replace(',', '.'));
    }
}
