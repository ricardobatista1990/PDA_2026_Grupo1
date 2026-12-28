package com.gestaofinanceira.view;

import com.gestaofinanceira.controller.orcamento.OrcamentoService;
import com.gestaofinanceira.controller.orcamento.ResumoOrcamento;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.propostaorcamento.PropostaOrcamento;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import static com.gestaofinanceira.view.ControlosView.*;

/** Simula a distribuição num único rascunho. Só o botão de adicionar grava os valores. */
final class DistribuicaoView {
    private final BorderPane vista;
    private final MovimentosController movimentos;
    private final OrcamentosController orcamentos;
    private final OrcamentoAnual plano;
    private final List<LinhaOrcamento> atuais;
    private final ResumoOrcamento inicial;
    private final Consumer<String> navegar;

    private final TextField total = new TextField();
    private final CheckBox individual = new CheckBox("Escolher percentagens manualmente");
    private final GridPane categorias = new GridPane();
    private record Opcao(Rubrica rubrica, CheckBox caixa, TextField percentagem, VBox linha, Label valor) {}
    private final List<Opcao> escolhas = new ArrayList<>();
    private final Label limite = titulo("Dividir em partes iguais");
    private final Label montante = mensagem("");
    private final Label ajuda = mensagem("");
    private final Label estado = mensagem("");
    private final Button adicionar = new Button("Adicionar ao rascunho");
    private final VBox resumo = new VBox(4);
    private final VBox novas = new VBox(4);
    private final VBox guardadas = new VBox(4);
    private final ComboBox<String> periodo = new ComboBox<>();
    private List<LinhaOrcamento> proposta = List.of();

    DistribuicaoView(BorderPane vista, MovimentosController movimentos, OrcamentosController orcamentos,
                     OrcamentoAnual plano, List<LinhaOrcamento> atuais, Consumer<String> navegar) {
        this.vista = vista;
        this.movimentos = movimentos;
        this.orcamentos = orcamentos;
        this.plano = plano;
        this.atuais = atuais;
        this.inicial = movimentos.servicos().orcamentos.calcularResumo(atuais);
        this.navegar = navegar;
    }

    GridPane montar(List<Rubrica> catalogo) {
        GridPane grelha = new GridPane();
        grelha.getStyleClass().add("distribution");
        grelha.setHgap(12);
        grelha.setVgap(12);
        VBox formulario = painel();
        VBox resultado = painel();
        grelha.getChildren().addAll(formulario, resultado);
        // Conserva o botão junto dos valores quando a barra lateral recolhe.
        int duasColunas = 520;
        LayoutResponsivo.organizarGrelhaSimples(grelha, 1);
        grelha.widthProperty().addListener((obs, antes, agora) -> {
            if ((antes.doubleValue() >= duasColunas) != (agora.doubleValue() >= duasColunas)) {
                LayoutResponsivo.organizarGrelhaSimples(grelha, agora.doubleValue() >= duasColunas ? 2 : 1);
            }
        });

        for (Rubrica rubrica : catalogo) {
            if (rubrica.isAtivo() && TipoRubrica.GASTO.equals(rubrica.getTipoRubrica().getDesignacao())
                    && atuais.stream().noneMatch(l -> l.getRubrica().getId().equals(rubrica.getId()))) {
                acrescentarOpcao(rubrica);
            }
        }
        if (inicial.totalRendimentos().signum() == 0 || escolhas.isEmpty()) {
            boolean semRendimento = inicial.totalRendimentos().signum() == 0;
            formulario.getChildren().addAll(
                    titulo(semRendimento ? "Falta um rendimento" : "Sem novas categorias de gasto"),
                    mensagem(semRendimento ? "Regista um rendimento anual no rascunho para calcular as percentagens."
                            : "Podes alterar os valores das categorias existentes na tabela do orçamento."));
        } else {
            montarFormulario(formulario);
        }
        montarResultado(resultado);
        atualizar();
        return grelha;
    }

    private static VBox painel() {
        VBox caixa = new VBox(12);
        caixa.getStyleClass().add("card");
        caixa.setMinWidth(0);
        caixa.setMaxHeight(Region.USE_PREF_SIZE);
        GridPane.setValignment(caixa, VPos.TOP);
        return caixa;
    }

    private static Label titulo(String texto) {
        Label titulo = new Label(texto);
        titulo.setWrapText(true);
        titulo.getStyleClass().add("section-title");
        return titulo;
    }

    private void montarFormulario(VBox formulario) {
        total.setId("distribution-percent");
        total.setPromptText("Ex. 50");
        total.setPrefColumnCount(5);
        total.getStyleClass().add("soft-field");
        limite.setLabelFor(total);
        HBox entrada = new HBox(8, total, mensagem("% de " + orcamentos.moeda(inicial.totalRendimentos()) + " por ano"));
        entrada.setAlignment(Pos.CENTER_LEFT);
        montante.setId("distribution-amount");
        montante.managedProperty().bind(montante.textProperty().isNotEmpty());
        ajuda.setId("distribution-hint");
        ajuda.managedProperty().bind(ajuda.textProperty().isNotEmpty());
        individual.setId("distribution-individual");
        individual.setWrapText(true);
        categorias.setHgap(8);
        categorias.setVgap(4);
        categorias.setId("distribution-categories");
        categorias.widthProperty().addListener((obs, antes, agora) -> {
            if ((antes.doubleValue() >= 410) != (agora.doubleValue() >= 410)) organizarCategorias();
        });
        organizarCategorias();
        formulario.getChildren().addAll(limite, entrada, montante, individual, ajuda, titulo("Novas categorias de gasto"));
        if (escolhas.size() > 8) formulario.getChildren().add(pesquisa());
        formulario.getChildren().addAll(categorias, mensagem("Para alterar uma categoria já orçamentada, usa o lápis na tabela do orçamento."));
        total.textProperty().addListener(obs -> atualizar());
        individual.selectedProperty().addListener(obs -> {
            limite.setText(individual.isSelected() ? "Limite da distribuição manual" : "Dividir em partes iguais");
            organizarCategorias();
            atualizar();
        });
    }

    private TextField pesquisa() {
        TextField procura = new TextField();
        procura.setId("distribution-search");
        procura.setPromptText("Pesquisar categoria");
        procura.setAccessibleText("Pesquisar categoria de gasto");
        procura.getStyleClass().add("soft-field");
        procura.textProperty().addListener(obs -> filtrarCategorias(procura.getText()));
        for (Opcao opcao : escolhas) {
            opcao.caixa().selectedProperty().addListener((obs, anterior, marcada) -> {
                if (!marcada && !procura.getText().isBlank()) filtrarCategorias(procura.getText());
            });
        }
        return procura;
    }

    private void filtrarCategorias(String texto) {
        String termo = normalizar(texto);
        boolean encontrou = false;
        categorias.getChildren().clear();
        for (Opcao opcao : escolhas) {
            boolean corresponde = normalizar(opcao.caixa().getText()).contains(termo);
            if (corresponde) encontrou = true;
            // Mantém à vista as escolhas que vão ser guardadas, mesmo com a pesquisa ativa.
            if (corresponde || opcao.caixa().isSelected()) categorias.getChildren().add(opcao.linha());
        }
        if (!encontrou) categorias.getChildren().add(mensagem("Nenhuma categoria encontrada."));
        organizarCategorias();
    }

    private static String normalizar(String texto) {
        return Normalizer.normalize(texto.strip(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    private void organizarCategorias() {
        int colunas = !individual.isSelected() && categorias.getWidth() >= 410 ? 2 : 1;
        LayoutResponsivo.organizarGrelhaSimples(categorias, colunas);
    }

    private void acrescentarOpcao(Rubrica rubrica) {
        CheckBox opcao = new CheckBox(rubrica.getNome());
        opcao.setWrapText(true);
        opcao.setMaxWidth(Double.MAX_VALUE);
        opcao.setMinWidth(0);
        HBox.setHgrow(opcao, Priority.ALWAYS);
        TextField parcela = new TextField();
        parcela.setPromptText("Ex. 10");
        parcela.setAccessibleText("Percentagem do rendimento anual para " + rubrica.getNome());
        parcela.getStyleClass().add("soft-field");
        parcela.setPrefColumnCount(5);
        parcela.setMinWidth(80);
        Label unidade = new Label("%");
        unidade.setMinWidth(Region.USE_PREF_SIZE);
        HBox campo = new HBox(4, parcela, unidade);
        campo.setAlignment(Pos.CENTER_LEFT);
        campo.visibleProperty().bind(opcao.selectedProperty().and(individual.selectedProperty()));
        campo.managedProperty().bind(campo.visibleProperty());
        HBox linha = new HBox(8, opcao, campo);
        linha.setAlignment(Pos.CENTER_LEFT);
        Label valor = mensagem("");
        valor.getStyleClass().add("distribution-share");
        valor.managedProperty().bind(valor.textProperty().isNotEmpty());
        VBox grupo = new VBox(4, linha, valor);
        grupo.setAlignment(Pos.CENTER_LEFT);
        grupo.getStyleClass().add("distribution-choice");
        categorias.getChildren().add(grupo);
        escolhas.add(new Opcao(rubrica, opcao, parcela, grupo, valor));
        opcao.selectedProperty().addListener(obs -> {
            if (opcao.isSelected()) grupo.getStyleClass().add("chosen");
            else grupo.getStyleClass().remove("chosen");
            atualizar();
        });
        parcela.textProperty().addListener(obs -> atualizar());
    }

    private void montarResultado(VBox painel) {
        adicionar.setId("distribution-save");
        adicionar.getStyleClass().add("action-button");
        adicionar.setMaxWidth(Double.MAX_VALUE);
        acao(adicionar, this::guardar);
        estado.setId("distribution-status");
        estado.managedProperty().bind(estado.textProperty().isNotEmpty());
        painel.getChildren().addAll(titulo("Resumo anual · " + plano.getAno()), resumo, estado);
        if (!escolhas.isEmpty() && inicial.totalRendimentos().signum() > 0) {
            painel.getChildren().addAll(adicionar, mensagem("Só as novas categorias serão adicionadas. Podes editar os valores depois."));
        }
        periodo.setId("distribution-period");
        periodo.setAccessibleText("Período dos valores por categoria");
        periodo.getStyleClass().add("soft-field");
        OrcamentosController.preencherPeriodos(periodo);
        periodo.getSelectionModel().selectedIndexProperty().addListener(obs -> {
            mostrarNovas();
            mostrarGuardadas();
        });
        periodo.getSelectionModel().selectFirst();
        FlowPane cabecalho = new FlowPane(12, 8, titulo("Por categoria"), periodo);
        cabecalho.setAlignment(Pos.CENTER_LEFT);
        novas.setId("distribution-new");
        guardadas.setId("distribution-existing");
        TitledPane existentes = new TitledPane("Já no rascunho (" + atuais.size() + ")", guardadas);
        existentes.setExpanded(false);
        existentes.setAnimated(false);
        if (!atuais.isEmpty()) painel.getChildren().addAll(cabecalho, novas, existentes);
    }

    private void abrirOrcamento() {
        orcamentos.selecionarAno(plano.getAno());
        navegar.accept("orcamento-detalhe");
    }

    private void atualizar() {
        estado.setText("");
        estado.getStyleClass().remove("feedback-error");
        ajuda.setText("");
        proposta = List.of();
        if (!escolhas.isEmpty() && inicial.totalRendimentos().signum() > 0) {
            try {
                proposta = simular();
            } catch (IllegalArgumentException | IllegalStateException erro) {
                erro(estado, erro.getMessage());
            }
        }
        // A proposta contém apenas as opções marcadas, na ordem em que aparecem no formulário.
        var linhas = proposta.iterator();
        for (Opcao escolha : escolhas) {
            String valor = escolha.caixa().isSelected() && linhas.hasNext()
                    ? orcamentos.moeda(linhas.next().getValorPrevisto()) + " por ano" : "";
            escolha.valor().setText(valor);
        }
        adicionar.setDisable(proposta.isEmpty());
        mostrarResumo();
        mostrarNovas();
    }

    private List<LinhaOrcamento> simular() {
        BigDecimal maximo = percentagem(total);
        total.setAccessibleText(individual.isSelected() ? "Limite em percentagem do rendimento anual"
                : "Percentagem do rendimento anual a dividir");
        montante.setText(maximo == null ? "" : (individual.isSelected() ? "Limite total · " : "Total a dividir · ")
                + orcamentos.moeda(PropostaOrcamento.montanteADistribuir(inicial.totalRendimentos(), maximo)));
        LinkedHashMap<Rubrica, BigDecimal> selecionadas = new LinkedHashMap<>();
        Opcao emFalta = null;
        BigDecimal soma = BigDecimal.ZERO;
        for (Opcao entrada : escolhas) {
            CheckBox opcao = entrada.caixa();
            TextField campo = entrada.percentagem();
            if (!opcao.isSelected() || !individual.isSelected()) ValidacaoCampos.mostrarErro(campo, null);
            if (!opcao.isSelected()) continue;
            BigDecimal parte = individual.isSelected() ? percentagem(campo) : BigDecimal.ZERO;
            if (parte == null) {
                if (emFalta == null) emFalta = entrada;
            } else soma = soma.add(parte);
            selecionadas.put(entrada.rubrica(), parte);
        }
        if (individual.isSelected()) ajuda.setText("Cada percentagem aplica-se ao rendimento anual.");
        if (maximo == null) {
            if (total.getText().isBlank()) estado.setText(individual.isSelected()
                    ? "Indica o limite total em percentagem." : "Indica a percentagem a dividir.");
            return List.of();
        }
        if (selecionadas.isEmpty()) {
            estado.setText("Escolhe pelo menos uma categoria de gasto.");
            return List.of();
        }
        if (emFalta != null) {
            if (emFalta.percentagem().getText().isBlank()) {
                estado.setText("Indica a percentagem para " + emFalta.caixa().getText() + ".");
            }
            return List.of();
        }
        if (soma.compareTo(maximo) > 0) {
            ValidacaoCampos.mostrarErro(total, "As parcelas somam " + formatar(soma) + "%. Revê o limite ou as parcelas.");
            return List.of();
        }
        if (individual.isSelected()) {
            ajuda.setText("Atribuíste " + formatar(soma) + "% do rendimento anual. O limite é " + formatar(maximo) + "%.");
        } else if (selecionadas.size() == 1) {
            estado.setText("A categoria escolhida recebe o valor todo. Podes escolher mais.");
        }
        var servico = movimentos.servicos().propostas;
        return individual.isSelected()
                ? servico.gerarPorRubrica(plano, atuais, maximo, selecionadas)
                : servico.gerarEmPartesIguais(plano, atuais, maximo, List.copyOf(selecionadas.keySet()));
    }

    private static BigDecimal percentagem(TextField campo) {
        String texto = campo.getText().strip();
        BigDecimal valor = texto.matches("[0-9]+([,.][0-9]{1,2})?")
                ? new BigDecimal(texto.replace(',', '.')) : null;
        if (valor == null || valor.signum() <= 0 || valor.compareTo(LinhaOrcamento.PERCENTAGEM_MAXIMA) > 0) {
            ValidacaoCampos.mostrarErro(campo, texto.isEmpty() ? null : "Usa de 0,01 a 100, com até duas casas decimais.");
            return null;
        }
        ValidacaoCampos.mostrarErro(campo, null);
        return valor;
    }

    private static String formatar(BigDecimal valor) {
        return valor.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private void mostrarResumo() {
        BigDecimal novo = movimentos.servicos().orcamentos.calcularResumo(proposta).totalGastos();
        BigDecimal gastos = inicial.totalGastos().add(novo);
        BigDecimal saldo = inicial.totalRendimentos().subtract(gastos);
        HBox acrescimo = linhaValores("Novos gastos", proposta.isEmpty() ? "—" : "+ " + orcamentos.moeda(novo));
        acrescimo.setId("distribution-added");
        HBox finalAno = linhaValores(proposta.isEmpty() ? "Saldo atual" : "Saldo após distribuição", orcamentos.moeda(saldo));
        finalAno.setId("distribution-balance");
        finalAno.getStyleClass().add(saldo.signum() < 0 ? "deficit" : "surplus");
        resumo.getChildren().setAll(
                linhaValores("Rendimentos", orcamentos.moeda(inicial.totalRendimentos())),
                linhaValores("Gastos já orçamentados", orcamentos.moeda(inicial.totalGastos())),
                acrescimo, linhaValores("Total de gastos", orcamentos.moeda(gastos)), finalAno);
        if (saldo.signum() < 0) {
            Label aviso = mensagem("Os gastos ultrapassam os rendimentos anuais.");
            aviso.getStyleClass().add("warning");
            resumo.getChildren().add(aviso);
        }
    }

    private void mostrarNovas() {
        int mes = periodo.getSelectionModel().getSelectedIndex();
        novas.getChildren().clear();
        if (!proposta.isEmpty()) {
            novas.getChildren().add(titulo("A adicionar (" + proposta.size() + ")"));
            for (LinhaOrcamento linha : proposta) novas.getChildren().add(orcamentos.linhaCategoria(linha, mes));
        }
    }

    private void mostrarGuardadas() {
        orcamentos.mostrarCategorias(guardadas, atuais, periodo.getSelectionModel().getSelectedIndex());
    }

    private void guardar() {
        if (proposta.isEmpty()) return;
        // A mesma verificação de concorrência do editor protege os montantes simulados.
        List<LinhaOrcamento> finais = new ArrayList<>(atuais);
        finais.addAll(proposta);
        var originais = OrcamentoService.valores(atuais);
        var valores = OrcamentoService.valores(finais);
        executarConta(vista, adicionar, estado,
                () -> movimentos.servicos().orcamentos.guardarEdicao(
                        plano.getAgregado().getId(), plano.getId(), originais, valores, false),
                guardado -> {
                    orcamentos.indicarDistribuicao(plano.getAno());
                    abrirOrcamento();
                });
    }
}
