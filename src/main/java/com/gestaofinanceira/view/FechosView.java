package com.gestaofinanceira.view;

import com.gestaofinanceira.controller.alertas.AlertaService;
import com.gestaofinanceira.controller.analise.Indicadores;
import com.gestaofinanceira.controller.fecho.FechoService;
import com.gestaofinanceira.controller.fecho.ResultadoFechoAno;
import com.gestaofinanceira.controller.fecho.ResultadoFechoMes;
import com.gestaofinanceira.controller.movimentos.DespesaRecorrenteService;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import javafx.util.StringConverter;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

/** O mesmo período serve para fechar o mês, reabrir o mês e fechar o ano. */
final class FechosView {
    private static final DateTimeFormatter MES = DateTimeFormatter.ofPattern("MMMM uuuu", Locale.forLanguageTag("pt-PT"));
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/uuuu");
    private final OrcamentosController orcamentos;
    private final MovimentosController movimentos;
    private final FechoService fecho = new FechoService(new DespesaRecorrenteService(true));
    private final AlertaService alertas = new AlertaService();
    private final BorderPane vista;
    private final Consumer<String> navegar;
    private final Membro membro;
    private final Agregado agregado;
    private final boolean gestor;

    private final ComboBox<YearMonth> meses = new ComboBox<>();
    private final Label estado;
    private final Label mensal = ControlosView.mensagem("");
    private final Label anual = ControlosView.mensagem("");
    private final VBox excessos = new VBox(6);
    private final Button fechar = new Button("Fechar mês");
    private final Button reabrir = new Button("Reabrir mês");
    private final Button botaoFecharAno = new Button("Fechar ano");
    private final Button proximo = new Button();
    private final Button proposta = new Button();

    FechosView(OrcamentosController orcamentos, MovimentosController movimentos,
               BorderPane vista, Consumer<String> navegar) {
        this.orcamentos = orcamentos;
        this.movimentos = movimentos;
        this.vista = vista;
        this.navegar = navegar;
        membro = movimentos.membro();
        agregado = membro.getAgregado();
        gestor = movimentos.gestorAtual();
        estado = (Label) vista.lookup("#close-status");
    }

    void ligar(YearMonth periodo) {
        orcamentos.texto(vista, "page-subtitle", movimentos.usaPersistencia()
                ? "Fecho mensal e anual · " + movimentos.nomeContexto(membro)
                : "Fecho mensal e anual · dados desta execução");
        excessos.setId("close-excesses");
        ((VBox) estado.getParent()).getChildren().add(excessos);
        if (gestor) {
            estado.setText("Só podes fechar meses já terminados. Podes reabrir um mês enquanto o ano estiver aberto.");
        } else {
            estado.setText("Só o gestor pode fechar ou reabrir períodos.");
        }
        prepararMeses(periodo);
        prepararBotoes();
        montarCartoes();
        meses.setOnAction(evento -> {
            if (gestor) {
                estado.setText("Consulta o estado do período selecionado.");
            }
            atualizar();
        });
        atualizar();
    }

    private void prepararMeses(YearMonth periodo) {
        meses.setId("close-period");
        meses.setConverter(new StringConverter<>() {
            @Override public String toString(YearMonth periodo) {
                return periodo == null ? "" : MES.format(periodo);
            }
            @Override public YearMonth fromString(String texto) {
                return YearMonth.parse(texto, MES);
            }
        });
        YearMonth hoje = YearMonth.now();
        int anoInicial = Math.max(OrcamentoAnual.ANO_MINIMO, hoje.getYear() - 5);
        YearMonth primeiroMes = YearMonth.of(anoInicial, 1);
        for (YearMonth selecao = hoje; !selecao.isBefore(primeiroMes); selecao = selecao.minusMonths(1)) {
            meses.getItems().add(selecao);
        }
        if (periodo.getYear() < anoInicial) {
            for (int numeroMes = 12; numeroMes >= 1; numeroMes--) {
                meses.getItems().add(periodo.withMonth(numeroMes));
            }
        }
        meses.setValue(periodo.isAfter(hoje) ? hoje : periodo);
        meses.getStyleClass().add("soft-field");
        meses.setAccessibleText("Ano e mês do fecho");
    }

    private void prepararBotoes() {
        proximo.setId("close-next-month");
        proximo.getStyleClass().add("outline-button");
        proximo.managedProperty().bind(proximo.visibleProperty());
        fechar.setId("close-month");
        fechar.getStyleClass().add("action-button");
        reabrir.setId("reopen-month");
        reabrir.getStyleClass().add("outline-button");
        botaoFecharAno.setId("close-year");
        botaoFecharAno.getStyleClass().add("danger-button");
        ControlosView.detalhe(botaoFecharAno, "O fecho anual é definitivo. Depois de fechar o ano, não podes reabrir os meses.");
        proposta.setId("close-year-proposal");
        proposta.getStyleClass().add("outline-button");
        proposta.managedProperty().bind(proposta.visibleProperty());

        ControlosView.acao(fechar, () -> orcamentos.guardar(estado, this::fecharMes));
        ControlosView.acao(reabrir, () -> orcamentos.guardar(estado, this::reabrirMes));
        ControlosView.acao(botaoFecharAno, () -> orcamentos.guardar(estado, this::fecharAno));
    }

    private void montarCartoes() {
        anual.setId("close-year-status");
        VBox fecharMes = (VBox) vista.lookup("#close-month-card");
        VBox reabrirMes = (VBox) vista.lookup("#reopen-month-card");
        VBox fecharAno = (VBox) vista.lookup("#close-year-card");
        Button rever = (Button) vista.lookup("#go-orcamento-detalhe");
        fecharMes.getChildren().setAll(orcamentos.titulo("Fecho mensal"), meses, mensal, fechar);
        reabrirMes.getChildren().setAll(orcamentos.titulo("Reabrir mês"),
                ControlosView.mensagem("Reabrir o mês selecionado permite voltar a editar os seus movimentos."), reabrir);
        fecharAno.getChildren().setAll(orcamentos.titulo("Fecho anual"), anual, proximo, rever, proposta, botaoFecharAno);
    }

    private record DadosFecho(List<YearMonth> mesesPorFechar, OrcamentoAnual plano, boolean podePropor, Indicadores mes) {}

    private void atualizar() {
        excessos.getChildren().clear();
        // Lê a seleção na aplicação antes de consultar os dados em segundo plano.
        YearMonth periodo = meses.getValue();
        orcamentos.selecionarPeriodo(periodo);
        ControlosView.carregarPagina(vista, movimentos.usaPersistencia(),
                () -> lerFecho(periodo), dados -> mostrarFecho(periodo, dados));
    }

    private DadosFecho lerFecho(YearMonth periodo) {
        List<YearMonth> mesesPorFechar = fecho.mesesPorFecharNoAno(agregado, periodo.getYear(), movimentos.fechosPessoais());
        OrcamentoAnual plano = orcamentos.planoDoAno(orcamentos.planosPessoais(), periodo.getYear());
        int seguinte = periodo.getYear() + 1;
        boolean podePropor = gestor && plano != null && plano.isFechado() && movimentos.usaPersistencia()
                && seguinte <= OrcamentoAnual.ANO_MAXIMO
                && movimentos.servicos().orcamentos.consultarParaGestao(agregado.getId(), seguinte).isEmpty();
        Indicadores indicadores = movimentos.indicadores(periodo, orcamentos.consultarLinhas(plano));
        return new DadosFecho(mesesPorFechar, plano, podePropor, indicadores);
    }

    private void mostrarFecho(YearMonth periodo, DadosFecho dados) {
        List<YearMonth> mesesPorFechar = dados.mesesPorFechar();
        OrcamentoAnual plano = dados.plano();
        int seguinte = periodo.getYear() + 1;
        boolean mesFechado = !mesesPorFechar.contains(periodo);
        boolean anoFechado = plano != null && plano.isFechado();
        LocalDate hoje = LocalDate.now();
        LocalDate inicioFechoMes = FechoService.dataMinimaFecho(periodo);
        LocalDate inicioFechoAno = FechoService.dataMinimaFecho(periodo.withMonth(12));
        proposta.setVisible(dados.podePropor());
        if (proposta.isVisible()) {
            proposta.setText("Planear " + seguinte + " a partir de " + periodo.getYear());
            proposta.setOnAction(evento -> orcamentos.reverProposta(vista, proposta, estado, plano, navegar));
        }
        Indicadores mes = dados.mes();
        mensal.setText((mesFechado ? "Fechado" : "Aberto") + " · rendimentos " + orcamentos.moeda(mes.ganhos())
                + " · gastos " + orcamentos.moeda(mes.gastos()) + " · saldo " + orcamentos.moeda(mes.saldo()));
        if (!mesFechado && hoje.isBefore(inicioFechoMes)) {
            mensal.setText(mensal.getText() + "\nFecho disponível a partir de " + DATA.format(inicioFechoMes) + ".");
        }
        String situacao = plano == null ? "Sem orçamento anual" : orcamentos.estadoPlano(plano);
        anual.setText(periodo.getYear() + " · " + situacao + " · " + (12 - mesesPorFechar.size()) + "/12 meses fechados");
        if (!anoFechado && hoje.isBefore(inicioFechoAno)) {
            anual.setText(anual.getText() + "\nO fecho anual exige os 12 meses fechados e só pode ser feito a partir de "
                    + DATA.format(inicioFechoAno) + ".");
        } else if (!anoFechado && (plano == null || !plano.isConfirmado())) {
            anual.setText(anual.getText() + "\nO fecho anual exige um orçamento confirmado.");
        } else if (!anoFechado && !mesesPorFechar.isEmpty()) {
            anual.setText(anual.getText() + "\nO fecho anual exige os 12 meses fechados.");
        } else if (!anoFechado) {
            anual.setText(anual.getText() + "\nO fecho é definitivo. Depois de fechar o ano, não podes reabrir os meses.");
        } else if (!dados.podePropor()) {
            anual.setText(anual.getText() + "\n" + motivoSemProposta(seguinte));
        }
        mostrarProximoMes(periodo, mesesPorFechar, anoFechado, hoje);
        fechar.setDisable(!gestor || mesFechado || anoFechado || hoje.isBefore(inicioFechoMes));
        reabrir.setDisable(!gestor || !mesFechado || anoFechado);
        botaoFecharAno.setDisable(!gestor || plano == null || !plano.isConfirmado() || anoFechado
                || !mesesPorFechar.isEmpty() || hoje.isBefore(inicioFechoAno));
    }

    private String motivoSemProposta(int seguinte) {
        if (!gestor) {
            return "Só o gestor pode copiar o orçamento anual.";
        }
        if (!movimentos.usaPersistencia()) {
            return "A cópia requer um orçamento guardado.";
        }
        if (seguinte > OrcamentoAnual.ANO_MAXIMO) {
            return "Último ano disponível.";
        }
        return "Já existe um orçamento para " + seguinte + ".";
    }

    private void mostrarProximoMes(YearMonth periodo, List<YearMonth> mesesPorFechar, boolean anoFechado, LocalDate hoje) {
        proximo.setVisible(false);
        if (!gestor || anoFechado || mesesPorFechar.isEmpty()) {
            return;
        }
        YearMonth primeiro = mesesPorFechar.get(0);
        if (!hoje.isBefore(FechoService.dataMinimaFecho(primeiro)) && !primeiro.equals(periodo)) {
            String nomeMes = primeiro.getMonth().getDisplayName(TextStyle.FULL, Locale.forLanguageTag("pt-PT"));
            proximo.setText("Ir para " + nomeMes);
            proximo.setOnAction(evento -> meses.setValue(primeiro));
            proximo.setVisible(true);
        }
    }

    private void fecharMes() {
        YearMonth periodo = meses.getValue();
        if (!orcamentos.confirmar(vista, "Fechar mês", "Fechar o mês de " + MES.format(periodo) + "?", false)) {
            return;
        }
        if (movimentos.usaPersistencia()) {
            ControlosView.executarConta(vista, fechar, estado,
                    () -> movimentos.servicos().fechos.fecharMes(agregado.getId(), periodo, LocalDateTime.now()),
                    resultado -> mostrarMesFechado(periodo, resultado));
            return;
        }
        ConfiguracaoAlertas configuracao = alertas.configuracaoDoMembro(membro, List.of());
        ResultadoFechoMes resultado = fecho.fecharMes(agregado, periodo, LocalDateTime.now(), movimentos.fechosPessoais(),
                orcamentos.planosPessoais(), movimentos.movimentosPessoais(), orcamentos.linhasPessoais(), configuracao, List.of());
        if (resultado.novo()) {
            movimentos.acrescentarFecho(resultado.fecho());
        }
        estado.setText("Mês fechado · " + resultado.movimentosAssociados().size()
                + " movimentos associados · " + resultado.excessosPorJustificar().size() + " excessos por justificar.");
        atualizar();
    }

    private void mostrarMesFechado(YearMonth periodo, ResultadoFechoMes resultado) {
        atualizar();
        List<Movimento> pendentes = resultado.excessosPorJustificar();
        estado.setText("Mês fechado · " + MES.format(periodo)
                + " · Movimentos associados " + resultado.movimentosAssociados().size()
                + " · Excessos por justificar " + pendentes.size()
                + (pendentes.isEmpty() ? "." : ". Abre um movimento para o justificar, se quiseres."));
        if (!pendentes.isEmpty()) movimentos.mostrarExcessos(excessos, pendentes, navegar);
    }

    private void reabrirMes() {
        YearMonth periodo = meses.getValue();
        if (!orcamentos.confirmar(vista, "Reabrir mês", "Reabrir o mês de " + MES.format(periodo) + "?", false)) {
            return;
        }
        if (movimentos.usaPersistencia()) {
            ControlosView.executarConta(vista, reabrir, estado,
                    () -> movimentos.servicos().fechos.reabrirMes(agregado.getId(), periodo, LocalDateTime.now()),
                    resultado -> {
                        estado.setText("Mês reaberto. Podes voltar a alterar os movimentos.");
                        atualizar();
                    });
            return;
        }
        fecho.reabrirMes(agregado, periodo, LocalDateTime.now(), movimentos.fechosPessoais(), orcamentos.planosPessoais());
        estado.setText("Mês reaberto. Podes voltar a alterar os movimentos deste período.");
        atualizar();
    }

    private void fecharAno() {
        int ano = meses.getValue().getYear();
        String pergunta = "Fechar o ano " + ano + "? Depois do fecho anual já não podes reabrir os meses.";
        if (!orcamentos.confirmar(vista, "Fechar ano", pergunta, true)) {
            return;
        }
        if (movimentos.usaPersistencia()) {
            ControlosView.executarConta(vista, botaoFecharAno, estado,
                    () -> movimentos.servicos().fechos.fecharAno(agregado.getId(), ano, LocalDateTime.now()),
                    this::mostrarAnoFechado);
            return;
        }
        OrcamentoAnual plano = orcamentos.planoDoAno(orcamentos.planosPessoais(), ano);
        ResultadoFechoAno resultado = fecho.fecharAno(plano, LocalDateTime.now(), orcamentos.consultarLinhas(plano), orcamentos.linhasPessoais(),
                orcamentos.planosPessoais(), movimentos.fechosPessoais(), movimentos.movimentosPessoais());
        estado.setText("Ano fechado · saldo " + orcamentos.moeda(resultado.visaoAnual().saldo())
                + (resultado.temProposta() ? " · A proposta para o próximo ano não foi aplicada." : ""));
        atualizar();
    }

    private void mostrarAnoFechado(ResultadoFechoAno resultado) {
        String mensagem = "Ano fechado · saldo " + orcamentos.moeda(resultado.visaoAnual().saldo());
        if (resultado.temProposta()) {
            mensagem += resultado.linhasPropostas().isEmpty()
                    ? " · Sem categorias ativas para copiar."
                    : " · Revê a proposta antes de criar o rascunho de " + resultado.propostaSeguinte().getAno() + ".";
        }
        estado.setText(mensagem);
        atualizar();
    }
}
