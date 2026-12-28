package com.gestaofinanceira.view;

import com.gestaofinanceira.controller.orcamento.OrcamentoService.OrcamentosComLinhas;
import com.gestaofinanceira.controller.orcamento.PropostaOrcamentoService;
import com.gestaofinanceira.controller.orcamento.PropostaOrcamentoService.PropostaPendente;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Consumer;

import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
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

    static String tituloLista(boolean gerir) {
        return gerir ? "Rascunhos e propostas" : "Propostas recebidas";
    }

    void limpar() {
        selecionada = null;
    }

    void ligar(BorderPane vista, String ecra, String origem, Consumer<String> navegar) {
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
            if ("membros".equals(origem)) {
                acoes.getChildren().add(botao("Voltar aos membros", () -> navegar.accept("membros")));
            } else {
                acoes.getChildren().add(botao("Voltar ao resumo", () -> navegar.accept("budget")));
            }
            boolean gerir = movimentos.gestorAtual();
            orcamentos.texto(vista, "page-title", tituloLista(gerir));
            record Listas(List<OrcamentoAnual> rascunhos, List<PropostaPendente> recebidas) {}
            carregarPagina(vista, true, () -> {
                List<OrcamentoAnual> rascunhos = gerir
                        ? movimentos.servicos().orcamentos.consultarRascunhos(movimentos.membro().getAgregado().getId())
                        : List.of();
                return new Listas(rascunhos, servico.listarPropostasPendentes());
            }, listas -> {
                estado.setText(gerir ? "Orçamento · " + movimentos.nomeContexto(movimentos.membro()) : "Convites para entrar num agregado");
                if (gerir && listas.recebidas().isEmpty()) mostrarRascunhos(cartao, listas.rascunhos(), navegar);
                cartao.getChildren().add(titulo("Propostas para entrar num agregado"));
                if (!listas.recebidas().isEmpty()) {
                    cartao.getChildren().add(mensagem("Ao aceitar uma proposta, concluis a entrada no agregado."));
                }
                for (PropostaPendente proposta : listas.recebidas()) {
                    Button rever = botao("Ver proposta · " + proposta.agregado() + " · " + proposta.ano(), () -> {
                        selecionada = proposta;
                        navegar.accept("proposta-detalhe");
                    });
                    rever.setWrapText(true);
                    cartao.getChildren().add(rever);
                }
                if (listas.recebidas().isEmpty()) cartao.getChildren().add(mensagem("Sem propostas por responder."));
                else if (gerir) mostrarRascunhos(cartao, listas.rascunhos(), navegar);
            });
            return;
        }
        criar(vista, estado, corpo, acoes, origem, navegar);
    }

    private void mostrarRascunhos(VBox cartao, List<OrcamentoAnual> planos, Consumer<String> navegar) {
        cartao.getChildren().add(titulo("Rascunhos"));
        if (planos.isEmpty()) {
            cartao.getChildren().add(mensagem("Sem rascunhos neste ambiente."));
            return;
        }

        ComboBox<String> anos = new ComboBox<>();
        anos.setId("draft-year");
        anos.setAccessibleText("Ano do rascunho a abrir");
        anos.getStyleClass().add("soft-field");
        int anoAtual = orcamentos.anoSelecionado();
        int escolhido = 0;
        for (OrcamentoAnual plano : planos) {
            if (plano.getAno() == anoAtual) escolhido = anos.getItems().size();
            anos.getItems().add(plano.getAno() + (plano.isAtivo() ? "" : " · desativado"));
        }
        anos.getSelectionModel().select(escolhido);
        Button abrir = botao("Abrir rascunho", () -> {
            int indice = anos.getSelectionModel().getSelectedIndex();
            orcamentos.selecionarAno(planos.get(indice).getAno());
            navegar.accept("orcamento-detalhe");
        });
        abrir.setId("draft-open");
        abrir.disableProperty().bind(anos.valueProperty().isNull());
        FlowPane linha = new FlowPane(12, 8);
        linha.setId("draft-open-row");
        linha.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        if (planos.size() == 1) linha.getChildren().add(mensagem(anos.getValue()));
        else linha.getChildren().addAll(mensagem("Ano"), anos);
        linha.getChildren().add(abrir);
        cartao.getChildren().add(linha);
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
        Label titulo = orcamentos.titulo("Proposta por categoria");
        ComboBox<String> periodo = new ComboBox<>();
        periodo.setAccessibleText("Período da proposta por categoria");
        periodo.getStyleClass().add("soft-field");
        OrcamentosController.preencherPeriodos(periodo);
        VBox valores = new VBox(6);
        periodo.getSelectionModel().selectedIndexProperty().addListener((obs, anterior, indice) ->
                orcamentos.mostrarCategorias(valores, linhas, indice.intValue()));
        painel.getChildren().setAll(titulo, periodo, valores);
        periodo.getSelectionModel().selectFirst();
    }

    private record DadosProposta(List<Rubrica> rubricas, OrcamentosComLinhas planos) {}

    private void criar(BorderPane vista, Label estado, VBox corpo, FlowPane acoes, String origem, Consumer<String> navegar) {
        acoes.getChildren().add(botao("Voltar ao resumo", () -> navegar.accept("budget")));
        if (movimentos.partilhado() == null || !movimentos.gestorAtual()) {
            estado.setText("Só o gestor de um agregado partilhado pode distribuir o rendimento.");
            return;
        }
        carregarPagina(vista, true, () -> new DadosProposta(movimentos.catalogo().listar(false),
                orcamentos.linhasDosPlanos()), dados -> {
            List<OrcamentoAnual> rascunhos = dados.planos().ativos().stream()
                    .filter(p -> p.isEditavel() && !p.isConfirmado()).toList();
            if (rascunhos.isEmpty()) {
                estado.setText("Cria primeiro um orçamento em preparação no agregado.");
                corpo.getChildren().setAll(acoes);
                return;
            }

            // Uma única proposta visível, mesmo que haja vários anos em preparação.
            ComboBox<Integer> ano = new ComboBox<>();
            ano.setId("proposal-year");
            ano.setAccessibleText("Ano do rascunho");
            ano.getStyleClass().add("soft-field");
            for (OrcamentoAnual plano : rascunhos) ano.getItems().add(plano.getAno());
            boolean doEditor = "orcamento-detalhe".equals(origem);
            Button voltar = botao(doEditor ? "Voltar ao rascunho" : "Voltar ao resumo",
                    () -> navegar.accept(doEditor ? "orcamento-detalhe" : "budget"));
            voltar.setId("distribution-back");
            ControlosView.detalhe(voltar, "Sair sem adicionar a distribuição ao rascunho.");
            acoes.getChildren().setAll(voltar);
            if (rascunhos.size() > 1) acoes.getChildren().addAll(mensagem("Ano do rascunho"), ano);

            var editores = new LinkedHashMap<Integer, GridPane>();
            ano.valueProperty().addListener((obs, anterior, escolhido) -> {
                if (escolhido == null) return;
                OrcamentoAnual plano = orcamentos.planoDoAno(rascunhos, escolhido);
                orcamentos.selecionarAno(escolhido);
                estado.setText(movimentos.nomeContexto(plano.getAgregado()) + " · Rascunho de " + escolhido);
                GridPane grelha = editores.computeIfAbsent(escolhido, chave -> {
                    List<LinhaOrcamento> linhas = dados.planos().linhas().stream()
                            .filter(l -> plano.getId().equals(l.getOrcamentoAnual().getId())).toList();
                    return new DistribuicaoView(vista, movimentos, orcamentos, plano, linhas, navegar)
                            .montar(dados.rubricas());
                });
                corpo.getChildren().setAll(acoes, grelha);
            });
            int atual = orcamentos.anoSelecionado();
            ano.setValue(ano.getItems().contains(atual) ? atual : ano.getItems().get(0));
        });
    }
}
