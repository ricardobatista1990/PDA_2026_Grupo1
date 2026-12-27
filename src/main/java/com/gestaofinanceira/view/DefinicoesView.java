package com.gestaofinanceira.view;

import com.gestaofinanceira.config.IntegracoesConfig;
import com.gestaofinanceira.diagnostico.VerificarBaseDados;
import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.membro.TipoTrabalhador;
import com.gestaofinanceira.service.AgregadoService;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

final class DefinicoesView {
    private final ContaController conta;
    private final MovimentosController movimentos;

    DefinicoesView(ContaController conta, MovimentosController movimentos) {
        this.conta = conta;
        this.movimentos = movimentos;
    }

    void ligarIntegracoes(BorderPane vista) {
        AplicacaoPda.definirTexto(vista, "#page-subtitle", "Configuração local de SMTP e NIF");
        Label estado = (Label) vista.lookup("#integration-status");
        Button verificar = (Button) vista.lookup("#integration-check");
        Label ajuda = ControlosView.mensagem("");
        ajuda.setId("integration-help");
        ajuda.managedProperty().bind(ajuda.textProperty().isNotEmpty());
        ((VBox) estado.getParent()).getChildren().add(ajuda);
        Label smtp = ligarServicoLocal(vista, "SMTP", ajuda,
                "Indica servidor, porta, autenticação (LOGIN, PLAIN ou XOAUTH2), STARTTLS ou SSL/TLS, "
                        + "e-mail do remetente e palavra-passe. A recuperação também requer RECUPERACAO_OTP_HMAC_SECRET no ambiente.");
        Label nif = ligarServicoLocal(vista, "NIF", ajuda,
                "Indica o endereço da API nif.pt, a chave e o limite de pedidos. O segredo é opcional.");
        boolean verificarModelo = conta.usaPersistencia() && conta.administrador();
        ControlosView.acao(verificar, () -> {
            smtp.setText("A verificar…");
            nif.setText("A verificar…");
            ControlosView.executar(vista, verificar, estado,
                    () -> consultarIntegracoes(verificarModelo),
                    resultado -> mostrarIntegracoes(resultado, smtp, nif, estado));
        });
        verificar.fire();
    }

    private EstadoIntegracoes consultarIntegracoes(boolean verificarModelo) {
        IntegracoesConfig.EstadoLocal local;
        try {
            local = IntegracoesConfig.verificar();
        } catch (IllegalStateException erro) {
            return new EstadoIntegracoes(null, "Não foi possível ler o ficheiro local de integrações.");
        }
        String modelo = verificarModelo ? VerificarBaseDados.verificarNotificacoes() : "";
        return new EstadoIntegracoes(local, modelo);
    }

    private void mostrarIntegracoes(EstadoIntegracoes resultado, Label smtp, Label nif, Label estado) {
        if (resultado.local() == null) {
            smtp.setText("Por verificar");
            nif.setText("Por verificar");
            estado.setText(resultado.modelo());
            return;
        }
        smtp.setText(resultado.local().smtpValido() ? "Configuração válida" : "Configuração incompleta ou inválida");
        nif.setText(resultado.local().nifValido() ? "Configuração válida" : "Configuração incompleta ou inválida");
        estado.setText(("Verificação local sem contactar os serviços externos. " + resultado.modelo()).strip());
    }

    private record EstadoIntegracoes(IntegracoesConfig.EstadoLocal local, String modelo) {}

    private Label ligarServicoLocal(BorderPane vista, String nome, Label ajuda, String campos) {
        for (Node no : vista.lookupAll(".data-row")) {
            if (!(no instanceof HBox linha) || !contemEtiqueta(linha, nome)) {
                continue;
            }
            VBox cartao = (VBox) linha.getParent();
            ((Label) cartao.getChildren().get(0)).setText("Configuração dos serviços");
            VBox descricao = (VBox) linha.getChildren().get(0);
            Label situacao = (Label) descricao.getChildren().get(1);
            situacao.setWrapText(true);
            situacao.setId("integration-" + nome.toLowerCase(Locale.ROOT));
            Button instrucoes = (Button) linha.lookup(".button");
            instrucoes.setText("Como configurar");
            ControlosView.acao(instrucoes, () -> ajuda.setText(nome + " · " + campos
                    + " Usa as variáveis de ambiente ou o ficheiro integracoes.properties na raiz do projeto. "
                    + "Consulta integracoes.properties.example e volta a verificar."));
            return situacao;
        }
        throw new IllegalStateException("Falta a linha de configuração de " + nome + ".");
    }

    private boolean contemEtiqueta(HBox linha, String nome) {
        for (Node filho : linha.getChildren()) {
            if (filho instanceof Label etiqueta && nome.equals(etiqueta.getText())) {
                return true;
            }
        }
        return false;
    }

    void ligarPreferencias(BorderPane vista, boolean contextoAgregado) {
        Label estado = (Label) vista.lookup(".settings-status");
        Button guardar = (Button) vista.lookup("#settings-save");
        for (String id : List.of("settings-worker-type", "settings-income", "budget-alert-mode",
                "budget-warning-percent", "budget-warning-euros")) {
            Node campo = vista.lookup("#" + id);
            campo.setDisable(true);
            if (campo instanceof TextField texto) texto.clear();
            if (campo instanceof ComboBox<?> escolha) escolha.setValue(null);
        }
        if (!podeEditarPreferencias(contextoAgregado)) {
            for (String id : List.of("#settings-fields", "#settings-save-row")) {
                Node bloco = vista.lookup(id);
                bloco.setVisible(false);
                bloco.setManaged(false);
            }
            boolean escolher = conta.usaPersistencia() && !conta.administrador();
            estado.setText(escolher ? "Escolhe um agregado para definir o rendimento e os avisos de orçamento."
                    : "As preferências de orçamento estão disponíveis para membros com uma participação ativa.");
            Node abrir = vista.lookup("#go-group");
            abrir.setVisible(escolher);
            abrir.setManaged(escolher);
            guardar.setDisable(true);
            return;
        }
        Membro selecionado = movimentos.membro();
        Long agregadoId = selecionado.getAgregado().getId();
        AplicacaoPda.definirTexto(vista, "#page-subtitle", "Preferências · " + movimentos.nomeContexto(selecionado));
        guardar.setText("Voltar a carregar");
        ControlosView.acao(guardar, () -> ligarPreferencias(vista, contextoAgregado));
        ControlosView.executar(vista, guardar, estado,
                () -> conta.servicos().agregados()
                        .consultarPreferenciasPersistidas(agregadoId, selecionado.getId()),
                dados -> preencherPreferencias(vista, guardar, estado, dados));
    }

    private boolean podeEditarPreferencias(boolean contextoAgregado) {
        if (!conta.usaPersistencia()) {
            return false;
        }
        if (contextoAgregado) {
            return movimentos.partilhado() != null;
        }
        return conta.temPessoal();
    }

    private void preencherPreferencias(BorderPane vista, Button guardar, Label estado, AgregadoService.Preferencias dados) {
        ConfiguracaoAlertas configuracao = dados.alertas();
        Membro membro = configuracao.getMembro();
        List<TipoTrabalhador> tipos = dados.tipos();
        @SuppressWarnings("unchecked")
        ComboBox<String> trabalhador = (ComboBox<String>) vista.lookup("#settings-worker-type");
        trabalhador.getItems().setAll("Não indicado");
        for (TipoTrabalhador tipo : tipos) trabalhador.getItems().add(tipo.getDesignacao());
        trabalhador.setValue(membro.getTipoTrabalhador() == null ? "Não indicado" : membro.getTipoTrabalhador().getDesignacao());
        trabalhador.setDisable(tipos.isEmpty());
        TextField rendimento = (TextField) vista.lookup("#settings-income");
        rendimento.setDisable(false);
        rendimento.setText(membro.getRendimentoMensal() == null ? ""
                : membro.getRendimentoMensal().toPlainString().replace('.', ','));

        @SuppressWarnings("unchecked")
        ComboBox<String> modo = (ComboBox<String>) vista.lookup("#budget-alert-mode");
        modo.setDisable(false);
        modo.getItems().setAll("Personalizados", "Predefinidos");
        modo.setValue(configuracao.isAtivo() ? "Personalizados" : "Predefinidos");
        modo.setAccessibleText("Limites dos avisos de orçamento");
        TextField campoAviso = (TextField) vista.lookup("#budget-warning-percent");
        TextField campoExcesso = (TextField) vista.lookup("#budget-warning-euros");
        modo.setOnAction(evento -> mostrarLimites(modo, campoAviso, campoExcesso, configuracao, estado));
        mostrarLimites(modo, campoAviso, campoExcesso, configuracao, estado);
        guardar.setText("Guardar preferências");
        ControlosView.acao(guardar, () -> guardarPreferencias(vista, guardar, estado, dados,
                trabalhador.getValue(), rendimento.getText(), "Personalizados".equals(modo.getValue()),
                campoAviso.getText(), campoExcesso.getText()));
    }

    private void mostrarLimites(ComboBox<String> modo, TextField campoAviso, TextField campoExcesso,
                                ConfiguracaoAlertas configuracao, Label estado) {
        boolean personalizados = "Personalizados".equals(modo.getValue());
        campoAviso.setDisable(!personalizados);
        campoExcesso.setDisable(!personalizados);
        campoAviso.setText(Integer.toString(personalizados ? configuracao.getLimiarAviso()
                : ConfiguracaoAlertas.LIMIAR_AVISO_PREDEFINIDO));
        campoExcesso.setText(Integer.toString(personalizados ? configuracao.getLimiarExcesso()
                : ConfiguracaoAlertas.LIMIAR_EXCESSO_PREDEFINIDO));
        estado.setText(personalizados ? "Estes limites aplicam-se apenas à tua participação."
                : "Os limites personalizados ficam guardados enquanto usas os predefinidos.");
    }

    private TipoTrabalhador procurarTipo(List<TipoTrabalhador> tipos, String designacao) {
        for (TipoTrabalhador tipo : tipos) {
            if (tipo.getDesignacao().equals(designacao)) {
                return tipo;
            }
        }
        return null;
    }

    private void guardarPreferencias(BorderPane vista, Button guardar, Label estado, AgregadoService.Preferencias dados,
                                     String tipo, String rendimento, boolean ativo, String textoAviso, String textoExcesso) {
        ConfiguracaoAlertas configuracao = dados.alertas();
        Membro membro = configuracao.getMembro();
        try {
            String textoRendimento = rendimento.trim().replace(',', '.');
            BigDecimal valor = textoRendimento.isEmpty() ? null : new BigDecimal(textoRendimento);
            int aviso = ativo ? Integer.parseInt(textoAviso.trim()) : configuracao.getLimiarAviso();
            int excesso = ativo ? Integer.parseInt(textoExcesso.trim()) : configuracao.getLimiarExcesso();
            TipoTrabalhador tipoEscolhido = procurarTipo(dados.tipos(), tipo);
            ControlosView.executarConta(vista, guardar, estado, () -> {
                AgregadoService servico = conta.servicos().agregados();
                servico.guardarPreferenciasPersistidas(membro.getAgregado().getId(), membro.getId(),
                        tipoEscolhido, valor, aviso, excesso, ativo);
                return "Preferências guardadas.";
            }, mensagem -> {
                configuracao.definirLimiares(aviso, excesso);
                configuracao.setAtivo(ativo);
                movimentos.membro().setTipoTrabalhador(tipoEscolhido);
                movimentos.membro().setRendimentoMensal(valor);
                estado.setText(mensagem);
            });
        } catch (NumberFormatException erro) {
            estado.setText("Indica rendimento e limiares em formato válido.");
        } catch (RuntimeException erro) {
            estado.setText(erro.getMessage());
        }
    }
}
