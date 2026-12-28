package com.gestaofinanceira.view;

import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import javax.imageio.ImageIO;

import javafx.beans.property.SimpleIntegerProperty;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.chart.LineChart;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

/** Exercícios do modo --check. Usa os mesmos ecrãs e atalhos da pré-visualização. */
final class VerificacaoEcras {
    private final AplicacaoPda aplicacao;

    VerificacaoEcras(AplicacaoPda aplicacao) {
        this.aplicacao = aplicacao;
    }

    void verificarEcras(Iterable<String> ecras) throws IOException {
        File pasta = new File("target/view-previews");
        if (!pasta.exists() && !pasta.mkdirs()) {
            throw new IOException("Não foi possível criar target/view-previews.");
        }

        for (String nomeEcra : ecras) {
            verificarTamanho(nomeEcra, pasta, 1366, 768);
            verificarTamanho(nomeEcra, pasta, 1360, 765);
            verificarTamanho(nomeEcra, pasta, 1000, 700);
            verificarTamanho(nomeEcra, pasta, 650, 400);
            System.out.println("FXML/CSS e tamanhos verificados: " + nomeEcra);
        }

        Scene cena = new Scene(new VBox(), 1360, 765);
        verificarAtalhos(cena);
        aplicacao.mostrarEcra("movements", cena);
        verificarLimpezaFiltros(vista(cena));
        verificarContextos(cena);
        verificarFormulario(cena);
        verificarHistorico(cena);
        verificarLimites(cena);
        System.out.println("Proteções de entrada verificadas: negativos, casas decimais, percentagem e NIF");
        System.out.println("Contexto Agregado verificado entre ecrãs e ao alternar de volta");
    }

    private void verificarTamanho(String nomeEcra, File pasta, int largura, int altura) throws IOException {
        Scene cena = new Scene(new VBox(), largura, altura);
        aplicacao.prepararCaptura(nomeEcra, cena);
        cena.getRoot().applyCss();
        cena.getRoot().resize(largura, altura);
        cena.getRoot().layout();
        BorderPane vista = vista(cena);
        String estrutura = ecraDeAcesso(nomeEcra) ? "#auth-shell" : "#dashboard-sidebar";
        if (vista.lookup(estrutura) == null || vista.lookup("#page-title") == null) {
            throw new IllegalStateException("Falta a estrutura principal ou o título em " + nomeEcra);
        }
        verificarMarca(vista, nomeEcra);
        verificarConteudoEcra(nomeEcra, vista);
        guardarCaptura(cena, pasta, nomeEcra, largura);
    }

    private void verificarMarca(BorderPane vista, String ecra) {
        Label marca = (Label) vista.lookup(ecraDeAcesso(ecra) ? ".logo" : ".logo.menu-text");
        String nome = "margem.";
        if (marca != null && !marca.isVisible() && !ecraDeAcesso(ecra)) {
            marca = (Label) vista.lookup(".logo.menu-short");
            nome = "m.";
        }
        if (marca == null || !marca.isVisible() || !nome.equals(marca.getText())
                || !"Plus Jakarta Sans SemiBold".equals(marca.getFont().getName())) {
            throw new IllegalStateException("Verifica a marca em " + ecra + " · "
                    + (marca == null ? "ausente" : marca.getText() + " · " + marca.getFont().getName()));
        }
    }

    private boolean ecraDeAcesso(String nomeEcra) {
        return List.of("entrar", "criar-conta", "recuperar-senha").contains(nomeEcra);
    }

    // Os atalhos podem substituir o conteúdo da janela entre duas verificações.
    private BorderPane vista(Scene cena) {
        return (BorderPane) cena.getRoot();
    }

    private void desenhar(Scene cena) {
        cena.getRoot().applyCss();
        cena.getRoot().layout();
    }

    private void verificarAtalhos(Scene cena) throws IOException {
        aplicacao.mostrarEcra("dashboard", cena);
        ContextMenu perfil = (ContextMenu) vista(cena).lookup("#header-profile").getProperties().get("menu-cabecalho");
        if (perfil.getItems().size() != 2 || vista(cena).lookup("#nav-settings") != null) {
            throw new IllegalStateException("Verifica os atalhos da conta.");
        }
        perfil.getItems().get(1).fire();
        if (!aplicacao.getEcraAtivo().equals("settings")) throw new IllegalStateException("Faltam as definições.");
        perfil = (ContextMenu) vista(cena).lookup("#header-profile").getProperties().get("menu-cabecalho");
        perfil.getItems().get(0).fire();
        if (!aplicacao.getEcraAtivo().equals("perfil")) throw new IllegalStateException("Falta o perfil.");
        ContextMenu sino = (ContextMenu) vista(cena).lookup("#header-alerts").getProperties().get("menu-cabecalho");
        sino.getItems().get(0).fire();
        if (!aplicacao.getEcraAtivo().equals("notifications") || vista(cena).lookup("#notification-list") == null) {
            throw new IllegalStateException("O sino não abriu as notificações.");
        }
        System.out.println("Atalhos do perfil e das notificações verificados");
    }

    private void verificarContextos(Scene cena) throws IOException {
        aplicacao.mostrarEcra("dashboard", cena);
        desenhar(cena);
        aplicacao.alternarContexto(cena);
        desenhar(cena);
        if (!aplicacao.getEcraAtivo().equals("group")
                || !"AGREGADO · CASA".equals(((Label) vista(cena).lookup("#context-title")).getText())) {
            throw new IllegalStateException("A troca para Agregado falhou.");
        }
        aplicacao.alternarContexto(cena);
        desenhar(cena);
        if (!aplicacao.getEcraAtivo().equals("dashboard")
                || !"PESSOAL".equals(((Label) vista(cena).lookup("#context-title")).getText())) {
            throw new IllegalStateException("A troca para Pessoal falhou.");
        }
        System.out.println("Seletor de contexto verificado: Pessoal ↔ Agregado");

        aplicacao.navegar("group", cena);
        aplicacao.navegar("budget", cena);
        desenhar(cena);
        if (!aplicacao.isContextoAgregado() || !vista(cena).getStyleClass().contains("agregado")
                || !"AGREGADO · CASA".equals(((Label) vista(cena).lookup("#context-title")).getText())) {
            throw new IllegalStateException("O contexto Agregado não se manteve ao abrir outro ecrã.");
        }
        vista(cena).lookup("#nav-dashboard").getOnMouseClicked().handle(null);
        desenhar(cena);
        if (!aplicacao.getEcraAtivo().equals("group")) {
            throw new IllegalStateException("Visão geral no contexto Agregado não abriu o painel do agregado.");
        }
        vista(cena).lookup("#nav-group").getOnMouseClicked().handle(null);
        desenhar(cena);
        if (!aplicacao.getEcraAtivo().equals("membros")) {
            throw new IllegalStateException("A aba Agregado não abriu membros e convites.");
        }
        vista(cena).lookup("#member-row-ryan").getOnMouseClicked().handle(null);
        if (!"Dados de Ryan Possan Rubi".equals(((Label) vista(cena).lookup("#member-detail-title")).getText())) {
            throw new IllegalStateException("A seleção do membro não atualizou o formulário de edição.");
        }
        aplicacao.alternarContexto(cena);
        desenhar(cena);
        if (!aplicacao.getEcraAtivo().equals("dashboard") || aplicacao.isContextoAgregado()) {
            throw new IllegalStateException("A troca do contexto Agregado para Pessoal falhou.");
        }
    }

    private void verificarFormulario(Scene cena) {
        aplicacao.navegar("registar-movimento", cena);
        // A navegação troca o FXML da Scene; aplica o CSS antes de procurar os controlos.
        desenhar(cena);
        ComboBox<?> tipoMovimento = (ComboBox<?>) vista(cena).lookup("#movement-type");
        ComboBox<?> rubrica = (ComboBox<?>) vista(cena).lookup("#movement-rubric");
        CheckBox necessaria = (CheckBox) vista(cena).lookup("#movement-necessary");
        CheckBox dividida = (CheckBox) vista(cena).lookup("#movement-share-toggle");
        CheckBox visivel = (CheckBox) vista(cena).lookup("#movement-visible");
        if (tipoMovimento == null || rubrica == null || necessaria == null || dividida == null || visivel == null) {
            throw new IllegalStateException("Faltam controlos do formulário de movimento na pré-visualização.");
        }
        tipoMovimento.getSelectionModel().select(1);
        if (!necessaria.isDisabled() || !rubrica.getItems().equals(List.of("Trabalho"))) {
            throw new IllegalStateException("A opção de gasto necessário deve ficar inativa num rendimento.");
        }
        tipoMovimento.getSelectionModel().select(0);
        if (rubrica.getItems().contains("Trabalho")) {
            throw new IllegalStateException("Uma categoria de rendimento não deve aparecer num gasto.");
        }
        dividida.setSelected(true);
        if (necessaria.isDisabled() || !visivel.isSelected()) {
            throw new IllegalStateException("Divisão e visibilidade devem continuar independentes.");
        }
        System.out.println("Campos do movimento verificados: necessária, visibilidade e divisão independentes");

        TextField montante = (TextField) vista(cena).lookup("#movement-amount");
        montante.replaceText(0, montante.getLength(), "-12");
        if (!montante.getText().isEmpty()) {
            throw new IllegalStateException("O valor do movimento não deve aceitar números negativos.");
        }
        montante.replaceText(0, montante.getLength(), "12,345");
        if (!montante.getText().isEmpty()) {
            throw new IllegalStateException("O valor não deve aceitar mais de duas casas decimais.");
        }
        montante.replaceText(0, montante.getLength(), "12,30");
        if (!"12,30".equals(montante.getText())) {
            throw new IllegalStateException("O valor deve aceitar a vírgula decimal usada em Portugal.");
        }
        DatePicker dataMovimento = (DatePicker) vista(cena).lookup("#movement-date");
        if (dataMovimento.getConverter().fromString("31/02/2026") != null
                || !LocalDate.of(2026, 11, 17).equals(dataMovimento.getConverter().fromString("17/11/2026"))) {
            throw new IllegalStateException("A data do movimento deve aceitar datas válidas e rejeitar dias impossíveis.");
        }
    }

    private void verificarHistorico(Scene cena) {
        aplicacao.navegar("movements", cena);
        desenhar(cena);
        vista(cena).lookup("#movement-row-salary").getOnMouseClicked().handle(null);
        desenhar(cena);
        if (!"Salário".equals(((Label) vista(cena).lookup("#movement-detail-name")).getText())
                || !TipoRubrica.RENDIMENTO.equals(((Label) vista(cena).lookup("#movement-detail-type")).getText())) {
            throw new IllegalStateException("O detalhe deve corresponder ao movimento selecionado no histórico.");
        }
    }

    private void verificarLimites(Scene cena) {
        aplicacao.navegar("settings", cena);
        desenhar(cena);
        TextField percentagem = (TextField) vista(cena).lookup("#budget-warning-percent");
        TextField excesso = (TextField) vista(cena).lookup("#budget-warning-euros");
        percentagem.setText("120");
        excesso.setText("150");
        percentagem.replaceText(0, percentagem.getLength(), "2147483648");
        excesso.replaceText(0, excesso.getLength(), "150,5");
        if (!"120".equals(percentagem.getText()) || !"150".equals(excesso.getText())) {
            throw new IllegalStateException("Os limiares têm de aceitar percentagens inteiras representáveis.");
        }

        aplicacao.navegar("perfil", cena);
        desenhar(cena);
        TextField nif = (TextField) vista(cena).lookup("#profile-nif");
        nif.replaceText(0, nif.getLength(), "1234567890");
        if (!nif.getText().isEmpty()) {
            throw new IllegalStateException("O NIF não deve aceitar mais de nove algarismos.");
        }
    }

    private void verificarLimpezaFiltros(BorderPane vista) {
        TextField pesquisa = (TextField) vista.lookup("#movement-search");
        @SuppressWarnings("unchecked")
        ComboBox<String> periodo = (ComboBox<String>) vista.lookup("#movement-period-filter");
        ComboBox<?> rubrica = (ComboBox<?>) vista.lookup("#movement-category-filter");
        periodo.getItems().add(FiltrosHistorico.INTERVALO);
        periodo.setValue(FiltrosHistorico.INTERVALO);
        pesquisa.setText("pesquisa");
        rubrica.getSelectionModel().selectLast();
        VBox painel = (VBox) vista.lookup(".filter-panel");
        FiltrosHistorico filtros = new FiltrosHistorico(painel, periodo, List.of());
        vista.applyCss();
        DatePicker inicio = (DatePicker) painel.lookup("#movement-start");
        inicio.setValue(LocalDate.now());
        SimpleIntegerProperty consultas = new javafx.beans.property.SimpleIntegerProperty();
        filtros.ligar(pesquisa, periodo, rubrica, () -> consultas.set(consultas.get() + 1));
        ((Button) painel.lookup("#movement-clear")).fire();
        if (consultas.get() != 1 || !pesquisa.getText().isEmpty() || inicio.getValue() != null
                || rubrica.getValue() != null || periodo.getSelectionModel().getSelectedIndex() != 0) {
            throw new IllegalStateException("Limpar filtros deve repor a pesquisa com uma única consulta.");
        }
        System.out.println("Limpeza dos filtros do histórico verificada");
    }

    private void verificarConteudoEcra(String nomeEcra, BorderPane vista) {
        for (Node elemento : vista.lookupAll("*")) {
            if (elemento.getId() != null && elemento.getId().startsWith("go-")
                    && elemento.getOnMouseClicked() == null) {
                throw new IllegalStateException("A rota " + elemento.getId() + " não foi ligada em " + nomeEcra);
            }
        }
        boolean acesso = ecraDeAcesso(nomeEcra);
        Node seletorContexto = vista.lookup("#active-context");
        if (acesso) {
            GridPane paineis = (GridPane) vista.lookup("#auth-panels");
            boolean estreita = vista.getStyleClass().contains("narrow");
            if (paineis.getColumnConstraints().size() != (estreita ? 1 : 2)
                    || vista.lookup("#auth-intro").isManaged() == estreita) {
                throw new IllegalStateException("O acesso não se adaptou à janela em " + nomeEcra);
            }
            for (Node elemento : vista.lookupAll(".field-label")) {
                if (((Label) elemento).getLabelFor() == null) {
                    throw new IllegalStateException("Rótulo sem campo em " + nomeEcra);
                }
            }
            if (seletorContexto != null || vista.lookup("#dashboard-sidebar") != null) {
                throw new IllegalStateException("O ecrã público não deve mostrar o menu de uma sessão iniciada.");
            }
        } else {
            if (vista.getStyleClass().contains("narrow") && vista.getLeft().getBoundsInParent().getWidth() > 100) {
                throw new IllegalStateException("O menu não recolheu em " + nomeEcra);
            }
            if (seletorContexto == null || seletorContexto.getOnMouseClicked() == null
                    || seletorContexto.getOnKeyPressed() == null) {
                throw new IllegalStateException("O seletor Pessoal/Agregado não está ativo em " + nomeEcra);
            }
            for (String id : List.of("nav-dashboard", "nav-movements", "nav-budget", "nav-goals", "nav-analysis", "nav-group", "nav-help")) {
                Node item = vista.lookup("#" + id);
                if (item == null || item.getOnMouseClicked() == null) {
                    throw new IllegalStateException("A navegação " + id + " não foi preparada em " + nomeEcra);
                }
            }
        }
        verificarCampos(nomeEcra, vista);
    }

    private void verificarCampos(String nomeEcra, BorderPane vista) {
        if (nomeEcra.equals("movements") && vista.lookup("#nav-movements") == null
                || nomeEcra.equals("budget") && vista.lookup("#budget-grid") == null
                || nomeEcra.equals("goals") && vista.lookup("#goals-grid") == null
                || nomeEcra.equals("analysis") && vista.lookup("#analysis-grid") == null
                || nomeEcra.equals("group") && (vista.lookup("#dashboard-grid") == null
                || vista.lookup("#dashboard-plot .bar-chart") == null || vista.lookup("#go-membros") == null)) {
            throw new IllegalStateException("O conteúdo principal não foi carregado em " + nomeEcra);
        }
        if (nomeEcra.equals("membros") && vista.lookup("#member-form-grid") == null) {
            throw new IllegalStateException("Os campos opcionais do membro não foram carregados.");
        }
        if (nomeEcra.equals("membros")
                && (!(vista.lookup("#member-role") instanceof ComboBox<?> papeis)
                || !papeis.getItems().containsAll(List.of("Gestor", "Membro", "Criança")))) {
            throw new IllegalStateException("A seleção de papel não cobre os tipos do agregado.");
        }
        if (nomeEcra.equals("registar-movimento")
                && (vista.lookup("#movement-necessary") == null
                || vista.lookup("#movement-visible") == null
                || vista.lookup("#movement-date") == null
                || vista.lookup("#movement-rubric") == null
                || vista.lookup("#movement-commercial-name") == null)) {
            throw new IllegalStateException("O formulário não tem todos os campos pedidos no cartão V04.");
        }
        if (nomeEcra.equals("analysis")
                && (!(vista.lookup("#monthly-expenses-chart") instanceof LineChart<?, ?> grafico)
                || grafico.getData().size() != 1 || grafico.getData().get(0).getData().size() != 6
                || grafico.lookupAll(".point-amount").size() != 6
                || vista.lookup("#analysis-totals") == null || vista.lookup("#analysis-flows .bar-chart") == null)) {
            throw new IllegalStateException("Faltam gráficos ou valores mensais na Análise.");
        }
        if (nomeEcra.equals("orcamento-detalhe")
                && (!(vista.lookup("#budget-detail-table .budget-columns") instanceof javafx.scene.layout.HBox cabecalho)
                || cabecalho.getChildren().size() != 4 || vista.lookup("#budget-detail-table .budget-row") == null)) {
            throw new IllegalStateException("Faltam as quatro colunas ou as categorias do orçamento.");
        }
    }

    private void guardarCaptura(Scene cena, File pasta, String nomeEcra, int largura) throws IOException {
        WritableImage captura = cena.snapshot(null);
        int larguraImagem = (int) captura.getWidth();
        int alturaImagem = (int) captura.getHeight();
        BufferedImage imagem = new BufferedImage(larguraImagem, alturaImagem, BufferedImage.TYPE_INT_ARGB);
        PixelReader leitor = captura.getPixelReader();
        for (int y = 0; y < alturaImagem; y++) {
            for (int x = 0; x < larguraImagem; x++) {
                imagem.setRGB(x, y, leitor.getArgb(x, y));
            }
        }
        ImageIO.write(imagem, "png", new File(pasta, nomeEcra + "-" + largura + ".png"));
    }

}
