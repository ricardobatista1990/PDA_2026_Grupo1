package com.gestaofinanceira.view;

import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.service.recuperarPassword.RecuperacaoPasswordService;
import com.gestaofinanceira.service.AgregadoService;
import com.gestaofinanceira.service.DespesaDivididaService;
import com.gestaofinanceira.service.gerirConvites.AgregadoService.ResultadoEnvio;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import java.text.NumberFormat;
import java.time.YearMonth;
import java.util.Locale;
import java.util.function.Consumer;

import static com.gestaofinanceira.view.ControlosView.*;

final class AgregadosController {
    private String avisoConvite;
    private final ContaController conta;
    private final MovimentosController movimentos;
    private final OrcamentosController orcamentos;

    AgregadosController(ContaController conta, MovimentosController movimentos, OrcamentosController orcamentos) {
        this.conta = conta;
        this.movimentos = movimentos;
        this.orcamentos = orcamentos;
    }

    void pedirSelecao(BorderPane vista, Consumer<String> navegar) {
        ((Label) vista.lookup("#page-subtitle")).setText("Seleciona primeiro o agregado partilhado.");
        var corpo = (VBox) vista.lookup(".page-body");
        if (corpo == null) corpo = (VBox) vista.getCenter();
        corpo.getChildren().setAll(botao("Escolher agregado", () -> navegar.accept("membros")));
    }

    void ligar(BorderPane vista, String ecra, Consumer<String> navegar) {
        var estado = (Label) vista.lookup("#page-subtitle");
        var corpo = (VBox) vista.getCenter();
        var barra = new FlowPane(10, 6);
        corpo.getChildren().add(1, barra);
        var anterior = movimentos.partilhado();
        movimentos.selecionarAgregado(null);
        var servico = conta.servicos().agregados();
        var pessoal = conta.temPessoal() ? conta.membroPersistido().getAgregado().getId() : null;
        var grupos = servico.listarAgregadosPersistidos().stream()
                .filter(a -> !a.getId().equals(pessoal)).toList();
        var id = conta.sessao().orElseThrow().getUtilizador().getId();
        AgregadoService.DetalheAgregado atual = null;
        for (var grupo : grupos) {
            var detalhe = servico.consultarAgregadoPersistido(grupo.getId());
            var proprio = detalhe.getMembrosAtivos().stream()
                    .filter(m -> m.getUtilizador().getId().equals(id)).findFirst().orElseThrow();
            var escolher = botao(grupo.getNome(), () -> {
                movimentos.selecionarAgregado(proprio);
                navegar.accept(ecra);
            });
            barra.getChildren().add(escolher);
            if (grupos.size() == 1 || anterior != null && anterior.getId().equals(proprio.getId())) {
                conta.atualizarRecorrencias(grupo.getId());
                atual = detalhe;
                movimentos.selecionarAgregado(proprio);
                escolher.setDisable(true);
            }
        }
        if (conta.adulto()) {
            var nome = new TextField();
            nome.setId("group-name");
            nome.setPromptText("Nome do novo agregado");
            nome.getStyleClass().add("soft-field");
            var criar = new Button("Criar agregado");
            criar.setId("group-create");
            criar.getStyleClass().add("action-button");
            acao(criar, () -> {
                var texto = nome.getText();
                executarConta(vista, criar, estado, () -> servico.criarAgregadoPersistido(texto), resultado -> {
                    movimentos.selecionarAgregado(resultado.getMembroGestor());
                    navegar.accept("membros");
                });
            });
            barra.getChildren().addAll(nome, criar);
        }
        estado.setText(atual == null ? (grupos.isEmpty() ? "Sem agregado partilhado ativo." : "Escolhe um agregado.")
                : atual.getAgregado().getNome() + " · " + YearMonth.now());
        if (ecra.equals("membros")) {
            membros(vista, estado, atual, servico, navegar);
        } else if (atual == null) {
            corpo.getChildren().remove(vista.lookup("#group-grid"));
            corpo.getChildren().remove(vista.lookup(".responsive-actions"));
            barra.getChildren().add(botao("Membros e convites", () -> navegar.accept("membros")));
        } else {
            painel(vista, estado, atual.getAgregado().getId(), navegar);
        }
    }

    private void membros(BorderPane vista, Label estado, AgregadoService.DetalheAgregado atual,
                         AgregadoService servico, Consumer<String> navegar) {
        var lista = (VBox) vista.lookup("#member-row-ryan").getParent();
        var convites = (VBox) vista.lookup("#member-role").getParent().getParent().getParent();
        var dados = (VBox) vista.lookup("#member-detail-title").getParent();
        lista.getChildren().remove(1, lista.getChildren().size());
        dados.getChildren().clear();
        dados.getChildren().add(botao("Visão geral", () -> navegar.accept("group")));
        dados.getChildren().add(botao("Propostas de orçamento", () -> navegar.accept("propostas")));
        Runnable recarregar = () -> navegar.accept(conta.sessao().isPresent() ? "membros" : "entrar");
        if (atual != null) {
            var proprio = movimentos.partilhado();
            boolean gestor = atual.getGestorAtivo().getId().equals(proprio.getId());
            var grupo = atual.getAgregado();
            var recuperacao = new VBox(8);
            dados.getChildren().add(recuperacao);
            for (Membro membro : atual.getMembrosAtivos()) {
                var linha = new FlowPane(8, 6);
                linha.getStyleClass().add("data-row");
                String nome = membro.getUtilizador().getNome();
                String papel = membro.getPapelAgregado().getDesignacao();
                boolean crianca = PapelAgregado.CRIANCA.equalsIgnoreCase(papel);
                linha.getChildren().add(new Label(nome + " · " + (crianca ? "Criança" : papel)));
                if (gestor && !membro.getId().equals(proprio.getId())) {
                    if (crianca) {
                        linha.getChildren().add(botao("Redefinir palavra-passe", () ->
                                mostrarRecuperacao(vista, recuperacao, membro)));
                    }
                    String aviso = crianca ? " A conta da criança será desativada." : "";
                    linha.getChildren().add(confirmar(vista, estado, "Remover", "Remover " + nome + " de " + grupo.getNome() + "?" + aviso,
                            () -> servico.removerMembroPersistido(grupo.getId(), membro.getId()), recarregar));
                }
                lista.getChildren().add(linha);
            }
            if (gestor) {
                dados.getChildren().add(confirmar(vista, estado, "Encerrar agregado", "Encerrar " + grupo.getNome() + "?",
                        () -> servico.eliminarAgregadoPersistido(grupo.getId()), recarregar));
            } else if (conta.adulto()) {
                dados.getChildren().add(confirmar(vista, estado, "Sair do agregado", "Sair de " + grupo.getNome() + "?",
                        () -> servico.sairDoAgregadoPersistido(grupo.getId()), recarregar));
            }
        } else {
            lista.getChildren().add(mensagem(conta.adulto() ? "Seleciona ou cria um agregado para consultar os membros."
                    : "Consulta os convites para entrar num agregado."));
        }
        var formulario = (GridPane) convites.getChildren().get(2);
        var enviar = (Button) convites.getChildren().get(3);
        convites.getChildren().remove(1, convites.getChildren().size());
        if (avisoConvite != null) {
            convites.getChildren().add(mensagem(avisoConvite));
            avisoConvite = null;
        }
        var respostas = com.gestaofinanceira.service.gerirConvites.AgregadoService.paraMySql(conta.autenticacao());
        var pendentes = respostas.consultarConvitesRecebidos();
        if (pendentes.isEmpty()) convites.getChildren().add(mensagem("Sem convites recebidos por responder."));
        for (var convite : pendentes) {
            String grupo = convite.agregado();
            convites.getChildren().add(mensagem(grupo + " · " + convite.dataEnvio()));
            var acoes = new FlowPane(8, 6);
            acoes.getChildren().addAll(
                    confirmar(vista, estado, "Aceitar", "Aceitar o convite para " + grupo + "?",
                            () -> respostas.responderConvitePersistido(convite.id(), true), recarregar),
                    confirmar(vista, estado, "Recusar", "Recusar o convite para " + grupo + "?"
                                    + (conta.adulto() ? "" : " A conta de criança será desativada."),
                            () -> respostas.responderConvitePersistido(convite.id(), false), recarregar));
            convites.getChildren().add(acoes);
        }
        if (atual != null && atual.getGestorAtivo().getId().equals(movimentos.partilhado().getId())) {
            Long grupoId = atual.getAgregado().getId();
            ligarEnvio(vista, estado, convites, formulario, enviar, grupoId, respostas, recarregar);
            var enviados = respostas.listarConvitesEnviadosPendentesPersistidos(grupoId);
            for (var convite : enviados) {
                String email = convite.getEmail();
                convites.getChildren().add(mensagem("Pendente · " + email + " · " + convite.getDataEnvio().toLocalDate()));
                String aviso = respostas.isConviteCrianca(convite) ? " A conta da criança será desativada." : "";
                var reenviar = new Button("Reenviar");
                reenviar.getStyleClass().add("outline-button");
                acao(reenviar, () -> executarConta(vista, reenviar, estado,
                        () -> respostas.reenviarConvitePersistido(grupoId, convite.getId()),
                        resultado -> concluirEnvio(resultado, recarregar)));
                var acoes = new FlowPane(8, 6);
                acoes.getChildren().addAll(reenviar, confirmar(vista, estado, "Cancelar convite",
                        "Cancelar o convite para " + email + "?" + aviso,
                        () -> respostas.cancelarConvitePersistido(convite.getId()), recarregar));
                convites.getChildren().add(acoes);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void ligarEnvio(BorderPane vista, Label estado, VBox painel, GridPane formulario, Button enviar,
                            Long grupoId, com.gestaofinanceira.service.gerirConvites.AgregadoService servico,
                            Runnable recarregar) {
        var papel = (ComboBox<String>) formulario.lookup("#member-role");
        papel.getItems().setAll("Adulto", "Criança");
        papel.setValue("Adulto");
        var email = (TextField) formulario.lookup(".text-field");
        email.setId("invite-email");
        var nome = new TextField();
        nome.setPromptText("Nome da criança");
        var senha = new PasswordField();
        senha.setPromptText("Palavra-passe inicial");
        nome.getStyleClass().add("soft-field");
        senha.getStyleClass().add("soft-field");
        var dados = new VBox(8, nome, senha);
        dados.visibleProperty().bind(papel.valueProperty().isEqualTo("Criança"));
        dados.managedProperty().bind(dados.visibleProperty());
        painel.getChildren().addAll(formulario, dados, enviar);
        acao(enviar, () -> {
            String destino = email.getText();
            String nomeCrianca = nome.getText();
            String inicial = senha.getText();
            boolean crianca = dados.isVisible();
            executarConta(vista, enviar, estado, () -> crianca
                    ? servico.convidarCriancaPersistida(grupoId, nomeCrianca, destino, inicial)
                    : servico.convidarAdultoPersistido(grupoId, destino),
                    resultado -> concluirEnvio(resultado, recarregar));
        });
    }

    private void concluirEnvio(ResultadoEnvio resultado, Runnable recarregar) {
        avisoConvite = resultado.enviado() ? "O servidor de e-mail aceitou o convite."
                : "Convite guardado. Envio por e-mail não confirmado. Podes usar Reenviar.";
        recarregar.run();
    }

    private void mostrarRecuperacao(BorderPane vista, VBox formulario, Membro membro) {
        var crianca = membro.getUtilizador();
        var nova = new PasswordField();
        nova.setId("child-password");
        nova.setPromptText("Nova palavra-passe");
        nova.getStyleClass().add("soft-field");
        var confirmar = new PasswordField();
        confirmar.setId("child-password-confirm");
        confirmar.setPromptText("Confirmar palavra-passe");
        confirmar.getStyleClass().add("soft-field");
        var estado = mensagem("");
        estado.setId("child-password-status");
        var guardar = new Button("Guardar nova palavra-passe");
        guardar.setId("child-password-save");
        guardar.getStyleClass().add("action-button");
        acao(guardar, () -> {
            String senha = nova.getText();
            boolean coincide = senha.equals(confirmar.getText());
            nova.clear();
            confirmar.clear();
            if (!coincide) {
                estado.setText("As palavras-passe têm de coincidir.");
                nova.requestFocus();
                return;
            }
            executarConta(vista, guardar, estado, () -> {
                RecuperacaoPasswordService.redefinirPeloGestorPersistido(conta.autenticacao(),
                        membro.getAgregado().getId(), crianca.getId(), senha);
                return true;
            }, resultado -> {
                estado.setText("Palavra-passe de " + crianca.getNome() + " atualizada.");
                formulario.getChildren().setAll(estado);
            });
        });
        var cancelar = botao("Cancelar", () -> formulario.getChildren().clear());
        formulario.getChildren().setAll(mensagem("Redefinir a palavra-passe de " + crianca.getNome()),
                nova, confirmar, new FlowPane(8, 6, guardar, cancelar), estado);
        nova.requestFocus();
    }

    private void painel(BorderPane vista, Label estado, Long grupo, Consumer<String> navegar) {
        var mes = YearMonth.now();
        var linhas = orcamentos.linhasPessoais();
        var totais = movimentos.indicadores(mes, linhas);
        var moeda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-PT"));
        var grelha = (GridPane) vista.lookup("#group-grid");
        var valores = new String[]{moeda.format(totais.saldo()), totais.taxaPoupanca() == null ? "—"
                : totais.taxaPoupanca().toPlainString().replace('.', ',') + "%",
                linhas.stream().anyMatch(l -> l.getOrcamentoAnual().getAno() == mes.getYear())
                        ? moeda.format(totais.desvioGastos()) : "—"};
        for (int i = 0; i < valores.length; i++) {
            var bloco = grelha.getChildren().get(i);
            ((Label) bloco.lookup(".metric-value")).setText(valores[i]);
            if (i == 2) ((Label) bloco.lookup(".caption")).setText("Desvio do orçamento");
        }
        var resumo = (GridPane) vista.lookup("#group-summary");
        ((Label) resumo.getChildren().get(0).lookup(".small")).setText(moeda.format(totais.ganhos()));
        ((Label) resumo.getChildren().get(1).lookup(".small")).setText(moeda.format(totais.gastos()));
        resumo.getChildren().remove(2, 4);
        var plano = (VBox) vista.lookup("#group-budget");
        plano.getChildren().remove(1, plano.getChildren().size());
        for (var rubrica : totais.rubricas()) {
            plano.getChildren().add(mensagem(rubrica.rubrica().getNome() + " · " + moeda.format(rubrica.real())
                    + " / " + moeda.format(rubrica.orcamentado())));
        }
        if (totais.rubricas().isEmpty()) plano.getChildren().add(mensagem("Sem valores neste mês."));
        plano.getChildren().add(botao("Abrir orçamento", () -> navegar.accept("budget")));
        var despesas = (VBox) vista.lookup("#shared-expenses");
        despesas.getChildren().remove(1, despesas.getChildren().size());
        ((Button) vista.lookup("#go-registar-movimento")).setText("Registar movimento");
        var auth = conta.autenticacao();
        var servico = new DespesaDivididaService(auth);
        var parcelas = servico.listarParcelasPendentes(grupo);
        despesas.getChildren().add(botao("Atualizar parcelas", () -> navegar.accept("group")));
        if (parcelas.isEmpty()) despesas.getChildren().add(mensagem("Sem parcelas por responder."));
        for (var parcela : parcelas) {
            var descricao = parcela.descricao() + " · " + parcela.dataDocumento()
                    + " · " + parcela.percentagem().stripTrailingZeros().toPlainString().replace('.', ',')
                    + "% · " + moeda.format(parcela.valor());
            despesas.getChildren().add(mensagem(descricao));
            var acoes = new FlowPane(8, 6);
            for (boolean aceitar : new boolean[]{true, false}) {
                if (!aceitar && !parcela.podeRecusar()) continue;
                String acao = aceitar ? "Aceitar" : "Recusar";
                acoes.getChildren().add(confirmar(vista, estado, acao, acao + " " + descricao + "?",
                        () -> servico.responderParcela(grupo, parcela, aceitar), () -> navegar.accept("group")));
            }
            despesas.getChildren().add(acoes);
        }
    }
}
