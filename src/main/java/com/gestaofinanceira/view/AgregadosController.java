package com.gestaofinanceira.view;

import com.gestaofinanceira.service.gerirconvites.GerirConvitesService;
import com.gestaofinanceira.service.AvisosFinanceiros;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.service.recuperarpassword.RecuperacaoPasswordService;
import com.gestaofinanceira.service.AgregadoService;
import com.gestaofinanceira.service.DespesaDivididaService;
import com.gestaofinanceira.service.gerirconvites.GerirConvitesService.ResultadoEnvio;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.text.NumberFormat;
import java.time.YearMonth;
import java.util.Locale;
import java.util.List;
import com.gestaofinanceira.controller.analise.Indicadores;
import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.service.gerirconvites.GerirConvitesService.ConviteRecebido;
import java.util.function.Consumer;

import static com.gestaofinanceira.view.ControlosView.*;

final class AgregadosController {
    private String avisoConvite;
    private String avisoParcela;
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

    private record Grupo(AgregadoService.DetalheAgregado detalhe, Membro proprio, boolean escolhido) {
        @Override public String toString() {
            return detalhe.getAgregado().getNome();
        }
    }

    private List<Grupo> lerGrupos(Membro anterior) {
        var servico = conta.servicos().agregados();
        var pessoal = conta.temPessoal() ? conta.membroPersistido().getAgregado().getId() : null;
        var grupos = servico.listarAgregadosPersistidos().stream()
                .filter(a -> !a.getId().equals(pessoal)).toList();
        var id = conta.sessao().orElseThrow().getUtilizador().getId();
        var resultado = new java.util.ArrayList<Grupo>();
        for (var grupo : grupos) {
            var detalhe = servico.consultarAgregadoPersistido(grupo.getId());
            var proprio = detalhe.getMembrosAtivos().stream()
                    .filter(m -> m.getUtilizador().getId().equals(id)).findFirst().orElseThrow();
            boolean escolhido = grupos.size() == 1 || anterior != null && anterior.getId().equals(proprio.getId());
            if (escolhido) conta.atualizarRecorrencias(grupo.getId());
            resultado.add(new Grupo(detalhe, proprio, escolhido));
        }
        return resultado;
    }

    void ligar(BorderPane vista, String ecra, Consumer<String> navegar) {
        var corpo = (VBox) vista.getCenter();
        var anterior = movimentos.partilhado();
        movimentos.selecionarAgregado(null);
        carregarPagina(vista, () -> lerGrupos(anterior), grupos -> mostrarGrupos(vista, corpo, ecra, navegar, grupos));
    }

    private void mostrarGrupos(BorderPane vista, VBox corpo, String ecra, Consumer<String> navegar, List<Grupo> grupos) {
        var estado = (Label) vista.lookup("#page-subtitle");
        var barra = new FlowPane(10, 10);
        corpo.getChildren().add(1, barra);
        var servico = conta.servicos().agregados();
        AgregadoService.DetalheAgregado atual = null;
        if (!grupos.isEmpty()) {
            var seletor = new ComboBox<Grupo>();
            seletor.setId("group-selector");
            seletor.setPromptText("Escolher agregado");
            seletor.setAccessibleText("Agregado ativo");
            seletor.setPrefWidth(240);
            seletor.getStyleClass().add("soft-field");
            seletor.getItems().setAll(grupos);
            for (var grupo : grupos) {
                if (grupo.escolhido()) {
                    atual = grupo.detalhe();
                    movimentos.selecionarAgregado(grupo.proprio());
                    seletor.setValue(grupo);
                    if (vista.lookup("#context-subtitle") instanceof Label titulo) {
                        titulo.setText(atual.getAgregado().getNome());
                    }
                }
            }
            seletor.setOnAction(e -> {
                if (seletor.getValue() == null) return;
                movimentos.selecionarAgregado(seletor.getValue().proprio());
                navegar.accept(ecra);
            });
            barra.getChildren().add(seletor);
        }
        if (conta.adulto()) {
            var nome = new TextField();
            nome.setId("group-name");
            nome.setPromptText("Nome do novo agregado");
            nome.getStyleClass().add("soft-field");
            var criar = new Button("Criar agregado");
            criar.setId("group-create");
            criar.getStyleClass().add(grupos.isEmpty() ? "action-button" : "outline-button");
            acao(criar, () -> {
                var texto = nome.getText();
                executarConta(vista, criar, estado, () -> servico.criarAgregadoPersistido(texto), resultado -> {
                    movimentos.selecionarAgregado(resultado.getMembroGestor());
                    navegar.accept("membros");
                });
            });
            var formulario = new FlowPane(8, 8, nome, criar);
            if (grupos.isEmpty()) {
                barra.getChildren().add(formulario);
            } else {
                var novo = new javafx.scene.control.TitledPane("Criar outro agregado", formulario);
                novo.setExpanded(false);
                novo.setAnimated(false);
                novo.getStyleClass().add("optional-section");
                barra.getChildren().add(novo);
            }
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
            var grupo = atual.getAgregado();
            var mes = new javafx.beans.property.SimpleObjectProperty<>(YearMonth.now());
            var anterior = botao("‹", () -> mes.set(mes.get().minusMonths(1)));
            var seguinte = botao("›", () -> mes.set(mes.get().plusMonths(1)));
            anterior.setId("group-previous");
            seguinte.setId("group-next");
            anterior.setAccessibleText("Mês anterior");
            seguinte.setAccessibleText("Mês seguinte");
            var periodo = new Label();
            periodo.setId("group-period");
            periodo.setMinWidth(130);
            periodo.setAlignment(javafx.geometry.Pos.CENTER);
            var meses = new HBox(8, anterior, periodo, seguinte);
            meses.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
            barra.getChildren().add(meses);
            var formato = java.time.format.DateTimeFormatter.ofPattern("MMMM uuuu", Locale.forLanguageTag("pt-PT"));
            Runnable atualizar = () -> {
                periodo.setText(mes.get().format(formato));
                estado.setText(grupo.getNome());
                painel(vista, estado, grupo.getId(), mes.get(), navegar);
            };
            mes.addListener((o, antes, agora) -> atualizar.run());
            atualizar.run();
        }
    }

    private record Convites(GerirConvitesService servico,
                            List<ConviteRecebido> recebidos, List<Convite> enviados) {}

    private void membros(BorderPane vista, Label estado, AgregadoService.DetalheAgregado atual,
                         AgregadoService servico, Consumer<String> navegar) {
        boolean gestor = atual != null && atual.getGestorAtivo().getId().equals(movimentos.partilhado().getId());
        carregarPagina(vista, () -> {
            var respostas = GerirConvitesService.paraMySql(conta.autenticacao());
            var recebidos = respostas.consultarConvitesRecebidos();
            var enviados = gestor ? respostas.listarConvitesEnviadosPendentesPersistidos(atual.getAgregado().getId())
                    : List.<Convite>of();
            return new Convites(respostas, recebidos, enviados);
        }, dados -> mostrarMembros(vista, estado, atual, servico, navegar, dados));
    }

    private void mostrarMembros(BorderPane vista, Label estado, AgregadoService.DetalheAgregado atual,
                                AgregadoService servico, Consumer<String> navegar, Convites caixa) {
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
        var respostas = caixa.servico();
        var pendentes = caixa.recebidos();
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
            var enviados = caixa.enviados();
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
                            Long grupoId, GerirConvitesService servico,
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

    private record DadosGrupo(Indicadores totais, boolean comPlano, ConfiguracaoAlertas alertas,
                              List<DespesaDivididaService.ParcelaPendente> parcelas) {}

    private void painel(BorderPane vista, Label estado, Long grupo, YearMonth mes, Consumer<String> navegar) {
        var servico = new DespesaDivididaService(conta.autenticacao());
        var pedido = movimentos.partilhado();
        carregarPagina(vista, conta.usaPersistencia(), () -> {
            var linhas = orcamentos.linhasPessoais();
            var totais = movimentos.indicadores(mes, linhas);
            boolean comPlano = linhas.stream().anyMatch(l -> l.getOrcamentoAnual().getAno() == mes.getYear());
            return new DadosGrupo(totais, comPlano, movimentos.configuracaoAlertas(movimentos.membro()),
                    servico.listarParcelasPendentes(grupo));
        }, dados -> {
            if (movimentos.partilhado() == pedido) mostrarPainel(vista, estado, grupo, navegar, servico, dados);
        });
    }

    static void limitarRubricas(VBox linhas, FlowPane acoes) {
        int restantes = linhas.getChildren().size() - 3;
        if (restantes <= 0) return;
        var extras = linhas.getChildren().subList(3, linhas.getChildren().size());
        for (var linha : extras) {
            linha.setVisible(false);
            linha.managedProperty().bind(linha.visibleProperty());
        }
        String texto = "▾  Ver mais (" + restantes + ")";
        var alternar = new Button(texto);
        alternar.setId("group-budget-more");
        alternar.getStyleClass().add("text-link");
        ControlosView.acao(alternar, () -> {
            boolean mostrar = !extras.get(0).isVisible();
            extras.forEach(linha -> linha.setVisible(mostrar));
            alternar.setText(mostrar ? "▴  Ver menos" : texto);
        });
        acoes.getChildren().add(0, alternar);
    }

    private void mostrarPainel(BorderPane vista, Label estado, Long grupo, Consumer<String> navegar,
                               DespesaDivididaService servico, DadosGrupo dados) {
        var totais = dados.totais();
        var moeda = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-PT"));
        var grelha = (GridPane) vista.lookup("#group-grid");
        var valores = new String[]{moeda.format(totais.saldo()), totais.taxaPoupanca() == null ? "—"
                : totais.taxaPoupanca().toPlainString().replace('.', ',') + "%",
                dados.comPlano()
                        ? moeda.format(totais.desvioGastos()) : "—"};
        for (int i = 0; i < valores.length; i++) {
            var bloco = grelha.getChildren().get(i);
            ((Label) bloco.lookup(".metric-value")).setText(valores[i]);
            if (i == 2) ((Label) bloco.lookup(".caption")).setText("Desvio dos gastos");
        }
        ((Label) vista.lookup("#group-income")).setText(moeda.format(totais.ganhos()));
        ((Label) vista.lookup("#group-expenses")).setText(moeda.format(totais.gastos()));
        var plano = (VBox) vista.lookup("#group-budget");
        int indiceAnterior = plano.lookup("#group-category") instanceof ComboBox<?> atual
                ? atual.getSelectionModel().getSelectedIndex() : 0;
        plano.getChildren().remove(1, plano.getChildren().size());
        var linhas = new VBox(12);
        plano.getChildren().add(linhas);
        var filtro = new ComboBox<String>();
        filtro.setId("group-category");
        filtro.setAccessibleText("Categoria do orçamento comum");
        filtro.getStyleClass().add("soft-field");
        filtro.getItems().setAll("Todas as categorias", "↘ Gastos", "↗ Rendimentos");
        filtro.getSelectionModel().select(indiceAnterior);
        plano.getChildren().add(1, filtro);
        var acoesPlano = new FlowPane(12, 8, botao("Abrir orçamento", () -> {
            orcamentos.selecionarAno(totais.inicio().getYear());
            navegar.accept("budget");
        }));
        Runnable filtrar = () -> {
            linhas.getChildren().clear();
            acoesPlano.getChildren().removeIf(n -> "group-budget-more".equals(n.getId()));
            int indice = filtro.getSelectionModel().getSelectedIndex();
            for (var rubrica : totais.rubricas()) {
                if (indice != 0 && rubrica.rendimento() != (indice == 2)) continue;
                var linha = movimentos.linhaExecucao(rubrica, dados.alertas());
                var tipo = new Label(rubrica.rendimento() ? "↗ Rendimento" : "↘ Gasto");
                tipo.getStyleClass().addAll("caption", rubrica.rendimento() ? "positive" : "negative");
                linha.getChildren().add(0, tipo);
                linhas.getChildren().add(linha);
            }
            if (linhas.getChildren().isEmpty()) linhas.getChildren().add(mensagem("Sem valores nesta seleção."));
            limitarRubricas(linhas, acoesPlano);
        };
        filtro.setOnAction(e -> filtrar.run());
        filtrar.run();
        plano.getChildren().add(acoesPlano);
        var despesas = (VBox) vista.lookup("#shared-expenses");
        despesas.getChildren().remove(1, despesas.getChildren().size());
        despesas.getChildren().add(mensagem("Parcelas pendentes de todos os meses."));
        ((Button) vista.lookup("#go-registar-movimento")).setText("Registar movimento");
        var parcelas = dados.parcelas();
        if (avisoParcela != null) {
            despesas.getChildren().add(mensagem(avisoParcela));
            avisoParcela = null;
        }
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
                        () -> avisoParcela = AvisosFinanceiros.resposta(servico.responderParcela(grupo, parcela, aceitar)), () -> navegar.accept("group")));
            }
            despesas.getChildren().add(acoes);
        }
    }
}
