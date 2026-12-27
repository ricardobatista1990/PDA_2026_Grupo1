package com.gestaofinanceira.view;

import com.gestaofinanceira.controller.consultaralertas.ConsultaAlertasService;
import com.gestaofinanceira.controller.consultaralertas.ConsultaAlertasService.AlertaLinha;
import com.gestaofinanceira.controller.consultaralertas.ConsultaAlertasService.MembroOpcao;
import com.gestaofinanceira.controller.consultaralertas.ConsultaAlertasService.ParticipacaoConfiavel;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.Sessao;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

/** Filtra apenas a execução por categoria. O gráfico e a previsão continuam a resumir o período. */
final class FiltroExecucaoView {
    private static final String EXPANDIDO = "margem.analise.expandido";

    private FiltroExecucaoView() {}

    static void ligar(VBox painel, Map<VBox, AlertaLinha> linhas, Membro membro, AuthService auth,
                      ConfiguracaoAlertas limites, int ano, Runnable atualizar) {
        HBox cabecalho = (javafx.scene.layout.HBox) painel.getChildren().get(0);
        ComboBox<?> anterior = (ComboBox<?>) cabecalho.lookup("#execution-state");
        String estado = anterior == null ? "Todos" : anterior.getValue().toString();
        cabecalho.getChildren().remove(anterior);
        if (linhas.isEmpty()) return;
        Utilizador pessoa = membro.getUtilizador();
        Agregado grupo = membro.getAgregado();
        ParticipacaoConfiavel participacao = new ParticipacaoConfiavel(membro.getId(), grupo.getId(), pessoa.getId(),
                pessoa.getEmail(), grupo.getNome(), membro.isAtivo() && grupo.isAtivo(),
                limites.getLimiarAviso(), limites.getLimiarExcesso());
        // Sem orçamento não há taxa de execução. Estas rubricas só aparecem em Todos.
        ArrayList<AlertaLinha> alertas = new ArrayList<AlertaLinha>();
        for (AlertaLinha linha : linhas.values()) {
            if (linha != null) alertas.add(linha);
        }
        if (alertas.isEmpty()) return;
        ConsultaAlertasService consulta = new ConsultaAlertasService(auth, List.of(participacao), alertas);
        Sessao sessao = auth.obterSessaoAtiva().orElseThrow();
        MembroOpcao opcao = consulta.listarParticipacoesDoUtilizador(sessao).stream().findFirst()
                .orElseThrow(() -> new SecurityException("A participação já não está ativa."));
        ComboBox<String> filtro = new ComboBox<String>();
        filtro.setId("execution-state");
        filtro.setAccessibleText("Estado da execução por categoria");
        filtro.getStyleClass().add("soft-field");
        filtro.getItems().setAll("Todos", "Normal", "Aviso", "Excesso");
        filtro.setValue("Todos");
        Label vazio = ControlosView.mensagem("Sem categorias neste estado.");
        vazio.setVisible(false);
        vazio.managedProperty().bind(vazio.visibleProperty());
        cabecalho.getChildren().add(filtro);
        painel.getChildren().add(vazio);
        Runnable aplicar = () -> {
            try {
                List<AlertaLinha> resultado = consulta.consultarAlertas(sessao, opcao, ano, filtro.getValue());
                boolean todos = "Todos".equals(filtro.getValue());
                for (Entry<VBox, AlertaLinha> entrada : linhas.entrySet()) {
                    boolean mostrar = todos || entrada.getValue() != null && resultado.contains(entrada.getValue());
                    if (mostrar) entrada.getKey().getStyleClass().remove("filtered-out");
                    else if (!entrada.getKey().getStyleClass().contains("filtered-out")) {
                        entrada.getKey().getStyleClass().add("filtered-out");
                    }
                }
                atualizar.run();
                vazio.setVisible(!todos && resultado.isEmpty());
            } catch (SecurityException erro) {
                painel.getChildren().setAll(ControlosView.mensagem("Volta a iniciar sessão para consultar a execução."));
            }
        };
        filtro.setValue(estado);
        filtro.setOnAction(evento -> aplicar.run());
        aplicar.run();
    }

    static Runnable prepararResumo(VBox categorias, VBox painel, Button botao) {
        // O botão permanece no ecrã quando as linhas são recriadas para outro período.
        List<Node> alertas = painel.getChildren().stream().filter(n -> n.getStyleClass().contains("alert-entry")).toList();
        Runnable atualizar = () -> {
            boolean expandido = Boolean.TRUE.equals(botao.getProperties().get(EXPANDIDO));
            int rubricas = 0;
            for (Node linha : categorias.getChildren()) {
                if (!linha.getStyleClass().contains("budget-row")) continue;
                boolean incluida = !linha.getStyleClass().contains("filtered-out");
                if (incluida) rubricas++;
                mostrar(linha, incluida && (expandido || rubricas <= 3));
            }
            alternarFundos(categorias);
            for (int i = 0; i < alertas.size(); i++) mostrar(alertas.get(i), expandido || i == 0);
            mostrar(botao, rubricas > 3 || alertas.size() > 1);
            botao.setText(expandido ? "Recolher detalhes" : "Ver todos os detalhes");
            botao.getGraphic().setRotate(expandido ? 180 : 0);
        };
        SVGPath seta = new javafx.scene.shape.SVGPath();
        seta.setContent("M0 0 L6 6 L12 0 L12 3 L6 9 L0 3 Z");
        seta.fillProperty().bind(botao.textFillProperty());
        botao.setGraphic(seta);
        botao.setGraphicTextGap(8);
        ControlosView.acao(botao, () -> {
            botao.getProperties().put(EXPANDIDO, !Boolean.TRUE.equals(botao.getProperties().get(EXPANDIDO)));
            atualizar.run();
        });
        atualizar.run();
        return atualizar;
    }

    private static void mostrar(Node no, boolean visivel) {
        no.setVisible(visivel);
        no.setManaged(visivel);
    }

    static void alternarFundos(VBox painel) {
        boolean alternada = false;
        for (Node linha : painel.getChildren()) {
            if (!linha.isVisible() || !linha.getStyleClass().contains("budget-row")) continue;
            linha.getStyleClass().remove("budget-row-alt");
            if (alternada) linha.getStyleClass().add("budget-row-alt");
            alternada = !alternada;
        }
    }
}
