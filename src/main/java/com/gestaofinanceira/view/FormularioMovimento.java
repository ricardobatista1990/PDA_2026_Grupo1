package com.gestaofinanceira.view;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.movimentos.Periodicidade;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.service.MovimentoService;
import com.gestaofinanceira.service.lerpdf.LeituraFatura;
import com.gestaofinanceira.service.lerpdf.RegistoFaturaService.ReferenciaPdf;
import com.gestaofinanceira.view.MovimentosController.Rascunho;
import com.gestaofinanceira.view.MovimentosController.Revisao;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.BorderPane;
import javafx.util.StringConverter;

/** Um formulário por abertura do ecrã, tanto para registar como para editar. */
final class FormularioMovimento {
    private static final String DIVISAO_IGUAL = "Divisão igual";

    private final MovimentosController controlador;
    private final ContaController conta;
    private final BorderPane vista;
    private final Consumer<String> navegar;
    private final Movimento original;
    private final Rascunho anterior;
    private final String notaOriginal;

    private final ComboBox<String> tipo;
    private final ComboBox<Membro> destino;
    private final ComboBox<Rubrica> rubrica;
    private final DatePicker data;
    private final TextField descricao;
    private final TextField valor;
    private final TextField nomeComercial;
    private final TextArea nota;
    private final CheckBox necessario;
    private final TitledPane opcoes;
    private final CheckBox dividir;
    private final ComboBox<String> metodoDivisao;
    private final DivisaoView divisao;
    private final ComboBox<String> frequencia;
    private final DatePicker fimSerie;
    private final Label estado;
    private final Button guardar;
    private final ValidacaoFormulario campos;
    private final DocumentoView documento;
    private FornecedorView fornecedor;

    private List<Rubrica> rubricas = List.of();
    private List<Periodicidade> periodicidades = List.of();

    @SuppressWarnings("unchecked")
    FormularioMovimento(MovimentosController controlador, ContaController conta, BorderPane vista,
                        Consumer<String> navegar, Movimento original, Rascunho anterior, String notaOriginal) {
        this.controlador = controlador;
        this.conta = conta;
        this.vista = vista;
        this.navegar = navegar;
        this.original = original;
        this.anterior = anterior;
        this.notaOriginal = notaOriginal;

        tipo = (ComboBox<String>) vista.lookup("#movement-type");
        destino = (ComboBox<Membro>) vista.lookup("#movement-destination");
        rubrica = (ComboBox<Rubrica>) vista.lookup("#movement-rubric");
        data = (DatePicker) vista.lookup("#movement-date");
        descricao = (TextField) vista.lookup("#movement-description");
        valor = (TextField) vista.lookup("#movement-amount");
        nomeComercial = (TextField) vista.lookup("#movement-commercial-name");
        nota = (TextArea) vista.lookup("#movement-note");
        necessario = (CheckBox) vista.lookup("#movement-necessary");
        estado = (Label) vista.lookup("#movement-form-status");
        guardar = (Button) vista.lookup("#movement-save");

        opcoes = (TitledPane) vista.lookup("#movement-options");
        Node conteudo = opcoes.getContent();
        dividir = (CheckBox) conteudo.lookup("#movement-share-toggle");
        metodoDivisao = (ComboBox<String>) conteudo.lookup("#movement-split");
        divisao = new DivisaoView(conteudo, dividir, metodoDivisao, valor, controlador::moeda);
        frequencia = (ComboBox<String>) conteudo.lookup("#movement-recurrence");
        fimSerie = (DatePicker) conteudo.lookup("#movement-end-date");
        documento = new DocumentoView(vista, conta);
        campos = new ValidacaoFormulario(estado);
    }

    void ligar(boolean originalDividido, Rascunho antesDoPrimeiroPdf) {
        prepararCabecalho();
        prepararDivisao();
        prepararRecorrencia();
        prepararData();
        prepararDestino();
        prepararRubricas();
        preencherFormulario(originalDividido);
        prepararFornecedor(antesDoPrimeiroPdf);
        documento.ligarLeitura(vista, (resultado, antes) -> {
            controlador.prepararLeitura(guardarRascunho(documento.anexo()), resultado, guardarRascunho(antes));
            navegar.accept("ocr-preview");
        });
        prepararValidacao();
        ControlosView.acao(guardar, this::reverEGuardar);
        estado.managedProperty().bind(estado.textProperty().isNotEmpty());
        guardar.setDisable(true);
        ControlosView.carregarPagina(vista, conta.usaPersistencia(), this::carregarCatalogos, this::mostrarCatalogos);
    }

    private void prepararCabecalho() {
        Label titulo = (Label) vista.lookup("#page-title");
        titulo.setText(original == null ? "Registar movimento" : "Editar movimento");
        Label subtitulo = (Label) vista.lookup("#page-subtitle");
        if (conta.usaPersistencia()) {
            subtitulo.setText("Confirma os dados antes de guardar.");
        } else {
            subtitulo.setText("Os movimentos são mantidos em memória até fechares a aplicação.");
        }
    }

    private void prepararDivisao() {
        dividir.setSelected(false);
        metodoDivisao.disableProperty().bind(dividir.selectedProperty().not());
        metodoDivisao.getItems().setAll(DIVISAO_IGUAL, "Por percentagem");
        metodoDivisao.setValue(DIVISAO_IGUAL);
        // Ao regressar do PDF, o tipo já vem preenchido sem o utilizador tocar na lista.
        opcoes.disableProperty().bind(Bindings.createBooleanBinding(
                () -> !conta.usaPersistencia() || !novaDespesa(), tipo.valueProperty()));
        opcoes.getContent().lookup("#movement-visible").setDisable(true);
        nota.setDisable(!conta.usaPersistencia());
    }

    private void prepararRecorrencia() {
        ValidacaoCampos.configurarData(opcoes.getContent(), "movement-end-date", null);
        for (Node elemento : fimSerie.getParent().getChildrenUnmodifiable()) {
            if (elemento instanceof Label rotulo && rotulo.getText().startsWith("Data de fim")) {
                rotulo.setText("Data de fim da série");
            }
        }
        frequencia.getItems().setAll(MovimentosController.SEM_REPETICAO);
        frequencia.setValue(MovimentosController.SEM_REPETICAO);
        fimSerie.setDisable(true);

        // A despesa pode ser dividida ou repetida, mas as duas opções são exclusivas.
        frequencia.valueProperty().addListener((campo, antes, agora) -> {
            boolean repetir = !MovimentosController.SEM_REPETICAO.equals(agora);
            fimSerie.setDisable(!repetir);
            dividir.setDisable(repetir);
        });
        // Se a série foi escolhida antes do PDF, ainda é preciso poder voltar a «Não se repete».
        var comPdf = vista.lookup("#movement-pdf-remove").visibleProperty();
        var semSerie = frequencia.valueProperty().isEqualTo(MovimentosController.SEM_REPETICAO);
        frequencia.disableProperty().bind(dividir.selectedProperty().or(comPdf.and(semSerie)));
        Node avisoPdf = opcoes.getContent().lookup("#movement-repeat-pdf-hint");
        avisoPdf.visibleProperty().bind(comPdf);
        avisoPdf.managedProperty().bind(comPdf);
    }

    private void prepararData() {
        data.setValue(original == null ? null : original.getDataDocumento());
        data.setPromptText("Selecionar data");
        data.setAccessibleText("Data do documento, dia, mês e ano");
        Button hoje = (Button) vista.lookup("#movement-today");
        ControlosView.acao(hoje, () -> {
            LocalDate dataAtual = LocalDate.now();
            data.setValue(dataAtual);
            data.getEditor().setText(data.getConverter().toString(dataAtual));
            ValidacaoCampos.mostrarErro(data, null);
        });
    }

    private boolean novaDespesa() {
        return original == null && TipoRubrica.GASTO.equals(tipo.getValue());
    }

    private boolean bloquearDivisao() {
        Membro participante = destino.getValue();
        return !novaDespesa() || participante == null || controlador.pessoal(participante) || !conta.adulto();
    }

    private void prepararDestino() {
        Node linha = vista.lookup("#movement-destination-row");
        BooleanBinding mostrarDestino = Bindings.createBooleanBinding(this::novaDespesa, tipo.valueProperty());
        linha.visibleProperty().bind(mostrarDestino);
        linha.managedProperty().bind(mostrarDestino);
        destino.setConverter(new StringConverter<Membro>() {
            @Override
            public String toString(Membro membro) {
                if (membro == null) return "";
                return controlador.nomeContexto(membro);
            }

            @Override
            public Membro fromString(String nome) {
                return null;
            }
        });
        if (anterior != null) destino.setValue(anterior.destino());

        Node painel = dividir.getParent();
        painel.disableProperty().bind(Bindings.createBooleanBinding(
                this::bloquearDivisao, tipo.valueProperty(), destino.valueProperty()));
        painel.disabledProperty().addListener((campo, antes, agora) -> {
            if (agora && painel.isDisable()) dividir.setSelected(false);
        });
    }

    private void prepararRubricas() {
        MovimentosController.prepararRubricas(rubrica, "Selecionar categoria");
        rubrica.disableProperty().bind(tipo.valueProperty().isNull());
        necessario.visibleProperty().bind(tipo.valueProperty().isEqualTo(TipoRubrica.GASTO));
        necessario.managedProperty().bind(necessario.visibleProperty());
        tipo.setOnAction(evento -> {
            filtrarRubricas();
            if (TipoRubrica.RENDIMENTO.equals(tipo.getValue())) {
                dividir.setSelected(false);
                frequencia.setValue(MovimentosController.SEM_REPETICAO);
            }
        });
    }

    private void filtrarRubricas() {
        List<Rubrica> disponiveis = new ArrayList<>();
        for (Rubrica candidata : rubricas) {
            if (candidata.getTipoRubrica().getDesignacao().equals(tipo.getValue())) {
                disponiveis.add(candidata);
            }
        }
        rubrica.getItems().setAll(disponiveis);
        rubrica.setValue(null);
    }

    private void preencherFormulario(boolean originalDividido) {
        nota.setText(original == null ? "" : notaOriginal);
        if (original != null) {
            tipo.setValue(original.getRubrica().getTipoRubrica().getDesignacao());
            descricao.setText(original.getDescricao());
            valor.setText(original.getValor().toPlainString().replace('.', ','));
            nomeComercial.setText(original.getNomeComercial());
            necessario.setSelected(original.isNecessario());
            guardar.setText("Rever alterações");
        }
        // Ao voltar do PDF, o rascunho tem prioridade sobre o registo inicial.
        if (anterior != null) {
            tipo.setValue(anterior.tipo());
            descricao.setText(anterior.descricao());
            valor.setText(anterior.valor());
            nomeComercial.setText(anterior.nomeComercial());
            reporData(anterior.data());
            necessario.setSelected(anterior.necessaria());
            nota.setText(anterior.nota());
        }
        if (original != null && originalDividido) {
            valor.setText(original.getValor().toPlainString().replace('.', ','));
            valor.setEditable(false);
            tipo.setDisable(true);
            Label subtitulo = (Label) vista.lookup("#page-subtitle");
            subtitulo.setText("Um gasto dividido mantém o tipo e o valor total.");
        }
    }

    private Membro destinoDoFornecedor() {
        if (destino.getValue() == null) return controlador.membro();
        return destino.getValue();
    }

    private void reporData(String texto) {
        data.setValue(data.getConverter().fromString(texto));
        data.getEditor().setText(texto);
    }

    private void prepararFornecedor(Rascunho antesDoPrimeiroPdf) {
        boolean novoPdf = anterior != null && anterior.pdf() != null;
        fornecedor = new FornecedorView(vista, conta, destinoDoFornecedor(), original, rubrica, novoPdf);
        destino.valueProperty().addListener((campo, antes, agora) -> fornecedor.mudarDestino(destinoDoFornecedor()));
        tipo.valueProperty().addListener((campo, antes, agora) -> {
            if (!TipoRubrica.GASTO.equals(agora)) destino.setValue(null);
        });
        if (anterior != null) {
            fornecedor.preencher(anterior.fornecedor());
        } else if (original != null && original.getFornecedor() != null) {
            var guardado = original.getFornecedor();
            fornecedor.preencher(new FornecedorView.Dados(guardado.getNif(), guardado.getDenominacao(), guardado.getCae()));
        }
        if (original != null && novoPdf && antesDoPrimeiroPdf != null) {
            prepararReposicao(antesDoPrimeiroPdf);
        }
    }

    private void prepararReposicao(Rascunho inicial) {
        Button retirar = (Button) vista.lookup("#movement-pdf-remove");
        retirar.addEventHandler(javafx.event.ActionEvent.ACTION, evento -> {
            fornecedor.repor(inicial.fornecedor());
            tipo.setValue(inicial.tipo());
            descricao.setText(inicial.descricao());
            valor.setText(inicial.valor());
            reporData(inicial.data());
            nomeComercial.setText(inicial.nomeComercial());
            filtrarRubricas();
            recuperarRubrica(inicial.rubrica());
            Node painel = vista.lookup("#supplier-panel");
            painel.setVisible(false);
            painel.setManaged(false);
        });
    }

    private Rascunho guardarRascunho(LeituraFatura.Anexo pdf) {
        return new Rascunho(original, destino.getValue(), tipo.getValue(), rubrica.getValue(),
                descricao.getText(), valor.getText(), nomeComercial.getText(), data.getEditor().getText(),
                necessario.isSelected(), dividir.isSelected() ? divisao.selecao() : null,
                frequencia.getValue(), fimSerie.getEditor().getText(), fornecedor.dados(),
                pdf, documento.original(), nota.getText(), false, false, null);
    }

    private void prepararValidacao() {
        campos.adicionar(destino, () -> novaDespesa() && destino.getValue() == null
                ? "Escolhe o agregado do gasto." : null);
        campos.adicionar(tipo, () -> tipo.getValue() == null ? "Seleciona o tipo de movimento." : null);
        campos.adicionar(data, () -> MovimentosController.dataValida(lerData(data)) ? null
                : "Indica uma data válida no formato dd/mm/aaaa ou usa Hoje.");
        campos.adicionar(descricao, () -> {
            if (descricao.getText().isBlank()) return "Indica uma descrição.";
            return excedeLimite(descricao.getText()) ? "A descrição pode ter até 255 caracteres." : null;
        });
        campos.adicionar(valor, () -> ValidacaoCampos.erroMontante(valor.getText(), ValidacaoCampos.CENTIMO,
                ValidacaoCampos.MAXIMO_MOVIMENTO, true));
        campos.adicionar(rubrica, () -> rubrica.getValue() == null ? "Seleciona a categoria." : null);
        campos.adicionar(nomeComercial, () -> excedeLimite(nomeComercial.getText())
                ? "O nome comercial pode ter até 255 caracteres." : null);
        fornecedor.validarCom(campos);
        campos.adicionar(frequencia, () -> recorrente() && documento.anexo() != null
                ? "Retira o PDF e anexa-o ao editar a ocorrência a que pertence." : null,
                vista.lookup("#movement-pdf-remove").visibleProperty());
        campos.adicionar(fimSerie, this::erroFimSerie);
    }

    private boolean recorrente() {
        return novaDespesa() && !opcoes.isDisabled() && !dividir.isSelected()
                && !MovimentosController.SEM_REPETICAO.equals(frequencia.getValue());
    }

    private String erroFimSerie() {
        if (!recorrente()) return null;
        LocalDate fim = lerData(fimSerie);
        if (!MovimentosController.dataValida(fim)) return "Indica a data de fim da série no formato dd/mm/aaaa.";
        LocalDate inicio = lerData(data);
        return MovimentosController.dataValida(inicio) && fim.isBefore(inicio)
                ? "Indica uma data de fim igual ou posterior à do movimento." : null;
    }

    private LocalDate lerData(DatePicker campo) {
        // O texto escrito à mão pode ainda não ter sido confirmado pelo DatePicker.
        if (!campo.isEditable()) return campo.getValue();
        try {
            return campo.getConverter().fromString(campo.getEditor().getText());
        } catch (DateTimeException erro) {
            return null;
        }
    }

    private void reverEGuardar() {
        if (recorrente() && (documento.anexo() != null || erroFimSerie() != null)) opcoes.setExpanded(true);
        if (!campos.validar()) return;
        try {
            BigDecimal montante = new BigDecimal(valor.getText().replace(',', '.'));
            confirmarRegisto(montante, lerData(data));
        } catch (DaoException erro) {
            ControlosView.erro(estado, "Não foi possível guardar. Confirma a ligação e tenta novamente.");
        } catch (IllegalArgumentException | IllegalStateException | SecurityException erro) {
            ControlosView.erro(estado, erro.getMessage());
        }
    }

    private boolean excedeLimite(String campo) {
        String texto = campo == null ? "" : campo.trim();
        return texto.codePointCount(0, texto.length()) > 255;
    }

    private void confirmarRegisto(BigDecimal montante, LocalDate dia) {
        // Guardamos os dados apresentados antes de abrir a janela de confirmação.
        MovimentoService servico = controlador.prepararRegisto();
        FornecedorView.Dados dadosFornecedor = fornecedor.dados();
        Membro participante = novaDespesa() ? destino.getValue() : controlador.membro();
        Rubrica categoria = rubrica.getValue();
        String nome = descricao.getText();
        String estabelecimento = nomeComercial.getText();
        String textoNota = nota.getText().strip();
        boolean partilha = novaDespesa() && !controlador.pessoal(participante) && dividir.isSelected();
        boolean gasto = TipoRubrica.GASTO.equals(tipo.getValue());

        DivisaoView.Escolha escolha = partilha ? divisao.rever(montante) : null;
        if (partilha && escolha == null) {
            opcoes.setExpanded(true);
            return;
        }
        Revisao revisao = prepararRevisao(participante, montante, dia, escolha, dadosFornecedor);
        if (!MovimentosController.reverMovimento(vista, revisao, necessario, frequencia, fimSerie)) return;

        // A revisão pode mudar a classificação de uma despesa e a sua frequência.
        boolean essencial = gasto && necessario.isSelected();
        GravacaoMovimento pedido = new GravacaoMovimento(servico, participante, categoria, montante,
                dia, nome, estabelecimento, essencial, dadosFornecedor, textoNota);
        if (revisao.podeRepetir() && !MovimentosController.SEM_REPETICAO.equals(frequencia.getValue())) {
            guardarSerie(pedido);
        } else if (partilha) {
            ControlosView.executarConta(vista, guardar, estado,
                    () -> pedido.guardarDivisao(conta.servicos(), documento, escolha, escolha.percentagens().isEmpty()),
                    movimento -> abrirDetalhe(pedido, movimento));
        } else {
            guardarMovimento(pedido);
        }
    }

    private Revisao prepararRevisao(Membro participante, BigDecimal montante, LocalDate dia, DivisaoView.Escolha escolha,
                                     FornecedorView.Dados dadosFornecedor) {
        boolean permiteSerie = novaDespesa() && !opcoes.isDisabled() && escolha == null;
        boolean temAnexo = documento.anexo() != null;
        String resumoDivisao = escolha == null ? null : escolha.resumo();
        boolean recorrente = original != null && original.getDespesaRecorrente() != null;
        return new Revisao(controlador.nomeContexto(participante), tipo.getValue(), rubrica.getValue().getNome(),
                descricao.getText(), controlador.moeda(montante), dia, resumoDivisao, recorrente, permiteSerie && !temAnexo,
                nomeComercial.getText(), dadosFornecedor.nif(), dadosFornecedor.semAtividade(), documento.resumoAnexo());
    }

    private void guardarMovimento(GravacaoMovimento pedido) {
        if (!conta.usaPersistencia()) {
            abrirDetalhe(pedido, pedido.guardarEmMemoria(original));
        } else if (original == null) {
            ControlosView.executarConta(vista, guardar, estado,
                    () -> pedido.guardarNovo(conta.servicos(), documento),
                    movimento -> abrirDetalhe(pedido, movimento));
        } else {
            ControlosView.executarConta(vista, guardar, estado,
                    () -> pedido.guardarAlteracao(original, documento, notaOriginal, conta.servicos()),
                    movimento -> abrirDetalhe(pedido, movimento));
        }
    }

    private void ligarParticipantes() {
        // Uma consulta só quando a divisão é pedida. Percentagens e montantes mudam localmente.
        if (anterior != null && anterior.partilha() != null && !bloquearDivisao()) {
            metodoDivisao.setValue(anterior.partilha().metodo());
            dividir.setSelected(true);
            opcoes.setExpanded(true);
            carregarParticipantes(anterior.partilha());
        }
        dividir.selectedProperty().addListener((campo, antes, agora) -> {
            if (agora) carregarParticipantes(null);
            else divisao.limpar();
        });
        destino.valueProperty().addListener((campo, antes, agora) -> {
            if (dividir.isSelected()) carregarParticipantes(null);
        });
    }

    private void carregarParticipantes(DivisaoView.Selecao anterior) {
        if (bloquearDivisao()) {
            dividir.setSelected(false);
            return;
        }
        Long agregadoId = destino.getValue().getAgregado().getId();
        divisao.carregar(vista, () -> conta.servicos().agregados()
                .consultarAgregadoPersistido(agregadoId).getMembrosAtivos(), anterior);
    }

    private void abrirDetalhe(GravacaoMovimento pedido, Movimento movimento) {
        controlador.concluirRegisto(pedido, movimento, original == null);
        navegar.accept("movimento-detalhe");
    }

    private void guardarSerie(GravacaoMovimento pedido) {
        Periodicidade periodo = periodicidadeEscolhida();
        LocalDate ate = fimSerie.getValue();
        ControlosView.executarConta(vista, guardar, estado,
                () -> pedido.guardarSerie(conta.servicos(), periodo, ate),
                serie -> mostrarPrimeiraOcorrencia(pedido, serie.get(0)));
    }

    private Periodicidade periodicidadeEscolhida() {
        for (Periodicidade periodo : periodicidades) {
            if (periodo.getDesignacao().equals(frequencia.getValue())) return periodo;
        }
        throw new IllegalArgumentException("Escolhe uma periodicidade disponível.");
    }

    private void mostrarPrimeiraOcorrencia(GravacaoMovimento pedido, Movimento primeira) {
        if (primeira.isVisivel()) {
            abrirDetalhe(pedido, primeira);
            return;
        }
        controlador.concluirRegisto(pedido, primeira, true);
        Alert aviso = new Alert(Alert.AlertType.INFORMATION,
                "A primeira ocorrência ficará visível em "
                        + pedido.getData().format(DateTimeFormatter.ofPattern("dd/MM/uuuu")) + ".");
        ControlosView.prepararAviso(vista, aviso, "Fechar");
        aviso.setTitle("Movimentos");
        aviso.setHeaderText("Série guardada");
        aviso.showAndWait();
        navegar.accept("movements");
    }

    // Uma só leitura em segundo plano reúne as listas usadas por esta abertura do formulário.
    private record Catalogos(List<Rubrica> rubricas, List<Periodicidade> periodos, List<Membro> destinos,
                             ReferenciaPdf pdfOriginal) {}

    private Catalogos carregarCatalogos() {
        List<Rubrica> disponiveis = controlador.catalogo().listar(false);
        List<Periodicidade> periodos = List.of();
        List<Membro> destinos = List.of();
        ReferenciaPdf pdfOriginal = null;
        if (original == null) {
            if (conta.usaPersistencia()) periodos = conta.servicos().periodicidadeDao.listarTodos();
            destinos = controlador.destinosDespesa();
        } else if (anterior != null) {
            pdfOriginal = anterior.pdfOriginal();
        } else if (conta.usaPersistencia()) {
            pdfOriginal = conta.servicos().faturas
                    .consultarReferenciaPdf(original.getAgregado().getId(), original.getId()).orElse(null);
        }
        return new Catalogos(disponiveis, periodos, destinos, pdfOriginal);
    }

    private void mostrarCatalogos(Catalogos catalogos) {
        documento.mostrar(catalogos.pdfOriginal(), anterior == null ? null : anterior.pdf());
        preencherDestinos(catalogos.destinos());
        ligarParticipantes();
        periodicidades = catalogos.periodos();
        for (Periodicidade periodo : periodicidades) {
            frequencia.getItems().add(periodo.getDesignacao());
        }
        if (anterior != null) {
            if (frequencia.getItems().contains(anterior.frequencia())) frequencia.setValue(anterior.frequencia());
            fimSerie.getEditor().setText(anterior.fim());
        }

        rubricas = catalogos.rubricas();
        filtrarRubricas();
        if (anterior != null) recuperarRubrica(anterior.rubrica());
        else if (original != null) recuperarRubrica(original.getRubrica());
        if (rubricas.isEmpty()) estado.setText("O catálogo não tem categorias ativas.");
        guardar.setDisable(rubricas.isEmpty());

        // O NIF só é consultado depois de aplicar a fatura e de carregar as rubricas.
        if (anterior != null && anterior.faturaAplicada() && conta.usaPersistencia()) {
            if (anterior.consultarNif() || TipoRubrica.GASTO.equals(tipo.getValue())) {
                fornecedor.consultarFatura(anterior.consultarNif(), anterior.indicioRubrica());
            }
        }
    }

    private void preencherDestinos(List<Membro> destinos) {
        Membro escolhido = destino.getValue();
        destino.getItems().setAll(destinos);
        if (escolhido != null) {
            for (Membro membro : destinos) {
                if (membro == escolhido || membro.getId() != null && membro.getId().equals(escolhido.getId())) {
                    destino.setValue(membro);
                    return;
                }
            }
        }
        destino.setValue(null);
    }

    private void recuperarRubrica(Rubrica anteriorRubrica) {
        if (anteriorRubrica == null) return;

        for (Rubrica disponivel : rubrica.getItems()) {
            if (anteriorRubrica.equals(disponivel)) {
                rubrica.setValue(disponivel);
                return;
            }
        }
    }
}
