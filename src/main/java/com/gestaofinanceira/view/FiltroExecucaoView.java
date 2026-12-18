package com.gestaofinanceira.view;

import com.gestaofinanceira.controller.consultaralertas.ConsultaAlertasService;
import com.gestaofinanceira.controller.consultaralertas.ConsultaAlertasService.AlertaLinha;
import com.gestaofinanceira.controller.consultaralertas.ConsultaAlertasService.ParticipacaoConfiavel;
import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.service.AuthService;
import javafx.scene.control.ComboBox;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Filtra apenas a execução por categoria. O gráfico e a previsão continuam a resumir o mês. */
final class FiltroExecucaoView {
    private FiltroExecucaoView() {}

    static void ligar(VBox painel, Map<VBox, AlertaLinha> linhas, Membro membro, AuthService auth,
                      ConfiguracaoAlertas limites, int ano) {
        if (linhas.isEmpty()) return;
        var pessoa = membro.getUtilizador();
        var grupo = membro.getAgregado();
        var participacao = new ParticipacaoConfiavel(membro.getId(), grupo.getId(), pessoa.getId(),
                pessoa.getEmail(), grupo.getNome(), membro.isAtivo() && grupo.isAtivo(),
                limites.getLimiarAviso(), limites.getLimiarExcesso());
        // Sem orçamento não há taxa de execução. Estas rubricas só aparecem em Todos.
        var alertas = new ArrayList<AlertaLinha>();
        for (var linha : linhas.values()) {
            if (linha != null) alertas.add(linha);
        }
        if (alertas.isEmpty()) return;
        var consulta = new ConsultaAlertasService(auth, List.of(participacao), alertas);
        var sessao = auth.obterSessaoAtiva().orElseThrow();
        var opcao = consulta.listarParticipacoesDoUtilizador(sessao).stream().findFirst()
                .orElseThrow(() -> new SecurityException("A participação já não está ativa."));
        var filtro = new ComboBox<String>();
        filtro.setId("execution-state");
        filtro.setAccessibleText("Estado da execução por categoria");
        filtro.getStyleClass().add("soft-field");
        filtro.getItems().setAll("Todos", "Normal", "Aviso", "Excesso");
        filtro.setValue("Todos");
        var vazio = ControlosView.mensagem("Sem rubricas neste estado.");
        vazio.setVisible(false);
        vazio.managedProperty().bind(vazio.visibleProperty());
        ((javafx.scene.layout.HBox) painel.getChildren().get(0)).getChildren().add(filtro);
        painel.getChildren().add(vazio);
        filtro.setOnAction(evento -> {
            try {
                var resultado = consulta.consultarAlertas(sessao, opcao, ano, filtro.getValue());
                boolean todos = "Todos".equals(filtro.getValue());
                for (var entrada : linhas.entrySet()) {
                    boolean mostrar = todos || entrada.getValue() != null && resultado.contains(entrada.getValue());
                    entrada.getKey().setVisible(mostrar);
                    entrada.getKey().setManaged(mostrar);
                }
                alternarFundos(painel);
                vazio.setVisible(!todos && resultado.isEmpty());
            } catch (SecurityException erro) {
                painel.getChildren().setAll(ControlosView.mensagem("Volta a iniciar sessão para consultar a execução."));
            }
        });
    }

    static void alternarFundos(VBox painel) {
        boolean alternada = false;
        for (var linha : painel.getChildren()) {
            if (!linha.isVisible() || !linha.getStyleClass().contains("budget-row")) continue;
            linha.getStyleClass().remove("budget-row-alt");
            if (alternada) linha.getStyleClass().add("budget-row-alt");
            alternada = !alternada;
        }
    }
}
