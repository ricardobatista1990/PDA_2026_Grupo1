package com.gestaofinanceira.service.exportarexecucao;

import com.gestaofinanceira.controller.analise.AnaliseService;
import com.gestaofinanceira.controller.analise.Indicadores;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.AgregadoService.ResultadoCriacaoAgregado;
import com.gestaofinanceira.service.AgregadoService;
import com.gestaofinanceira.service.AmbienteExportacao;
import com.gestaofinanceira.service.AuthService.ResultadoRegisto;
import com.gestaofinanceira.service.AuthService;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Stream;

import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Suíte de testes unitários JUnit 5 para {@link ExportarExecucaoService} (D23 · PK5 · UC41),
 * cobrindo coerência com {@link AnaliseService} (D20), repartição anual/12 (M18), proteção
 * contra CSV injection, gravação atómica e controlo de autorização pela fonte de autoridade
 * ({@link AgregadoService} / {@link AuthService}).
 */
class ExportarExecucaoServiceTest {

    private static final Instant INSTANTE_BASE = Instant.parse("2026-04-10T10:00:00Z");
    private static final LocalDateTime DATA_BASE = LocalDateTime.ofInstant(INSTANTE_BASE, ZoneOffset.UTC);
    private static final String PASSWORD_VALIDA = "Segredo123!";
    private static final String CABECALHO_ESPERADO =
            "Período;Tipo;Categoria;Orçamentado;Real;Desvio;Execução (%);Situação";

    private Clock relogio;
    private TipoUtilizador tipoAdulto;
    private PapelAgregado papelGestor;
    private PapelAgregado papelMembro;
    private EstadoParticipacao estadoAtivo;
    private EstadoParticipacao estadoPendente;
    private EstadoParticipacao estadoSaiu;
    private EstadoParticipacao estadoRemovido;

    private TipoRubrica tipoRendimento;
    private TipoRubrica tipoGasto;
    private Rubrica rubricaSalario;
    private Rubrica rubricaAgua;
    private Rubrica rubricaBanco;
    private Rubrica rubricaAlimentacao;

    private AuthService authService;
    private AgregadoService agregadoService;
    private AnaliseService analiseService;
    private ExportarExecucaoService service;

    private Utilizador gestor;
    private Agregado agregadoCasa;
    private Membro membroGestorCasa;
    private OrcamentoAnual orcamento2026;

    @BeforeEach
    void configurarCenario() {
        relogio = Clock.fixed(INSTANTE_BASE, ZoneOffset.UTC);
        tipoAdulto = new TipoUtilizador(1L, TipoUtilizador.DESIGNACAO_ADULTO, "Utilizador adulto", true);
        papelGestor = new PapelAgregado(1L, PapelAgregado.GESTOR, "Gestor do agregado");
        papelMembro = new PapelAgregado(2L, PapelAgregado.MEMBRO, "Membro adulto do agregado");
        estadoAtivo = new EstadoParticipacao(1L, EstadoParticipacao.DESIGNACAO_ATIVA, "Participação ativa");
        estadoPendente = new EstadoParticipacao(2L, EstadoParticipacao.DESIGNACAO_PENDENTE, "Participação pendente");
        estadoSaiu = new EstadoParticipacao(3L, EstadoParticipacao.DESIGNACAO_SAIU, "Membro saiu");
        estadoRemovido = new EstadoParticipacao(4L, EstadoParticipacao.DESIGNACAO_REMOVIDO, "Membro removido");

        tipoRendimento = new TipoRubrica(1L, TipoRubrica.RENDIMENTO, "Rendimentos do agregado");
        tipoGasto = new TipoRubrica(2L, TipoRubrica.GASTO, "Gastos do agregado");
        rubricaSalario = new Rubrica(1L, "Salário", tipoRendimento, true);
        rubricaAgua = new Rubrica(2L, "Água", tipoGasto, true);
        rubricaBanco = new Rubrica(3L, "Banco", tipoGasto, true);
        rubricaAlimentacao = new Rubrica(4L, "Alimentação", tipoGasto, true);

        authService = new AuthService(tipoAdulto, papelGestor, estadoAtivo, relogio, estadoRemovido);
        agregadoService = new AgregadoService(
                authService, papelGestor, estadoAtivo, estadoSaiu, estadoRemovido, relogio);
        analiseService = new AnaliseService();
        service = new ExportarExecucaoService(analiseService, agregadoService);

        ResultadoRegisto registoGestor = authService.registarConta(
                "Ana Silva", "ana@exemplo.pt", PASSWORD_VALIDA);
        gestor = registoGestor.getUtilizador();

        ResultadoCriacaoAgregado criacao = agregadoService.criarAgregado(gestor, "Casa");
        agregadoCasa = criacao.getAgregado();
        membroGestorCasa = criacao.getMembroGestor();
        orcamento2026 = new OrcamentoAnual(agregadoCasa, 2026);
    }

    private Movimento movimento(Agregado agregado, Rubrica rubrica, String valor, LocalDate data, String descricao) {
        return new Movimento(gestor, agregado, rubrica, new BigDecimal(valor), data, descricao, true);
    }

    private String[] linhasCsv(ResultadoExecucao resultado) {
        String semBom = resultado.getConteudo().startsWith(CelulaExecucaoCsv.BOM_UTF8)
                ? resultado.getConteudo().substring(1)
                : resultado.getConteudo();
        return semBom.split("\r\n");
    }

    private void verificarCabecalho(Sheet folha, String... colunas) {
        assertEquals(colunas.length, folha.getRow(0).getLastCellNum(), folha.getSheetName());
        for (int i = 0; i < colunas.length; i++) {
            assertEquals(colunas[i], folha.getRow(0).getCell(i).getStringCellValue(), folha.getSheetName());
        }
    }

    // =========================================================================
    // Exportação anual, mensal, ordenação e coerência com D20
    // =========================================================================

    @Nested
    @DisplayName("Exportação anual e mensal (UC41 · D23 · M18)")
    class ExportacaoFuncional {

        @Test
        void distingueMesAnoEPrevisao(@TempDir Path pasta) throws Exception {
            List<LinhaOrcamento> linhas = List.of(new LinhaOrcamento(orcamento2026, rubricaAgua, new BigDecimal("120.01")));
            List<Movimento> compras = List.of(
                    movimento(agregadoCasa, rubricaAgua, "10.00", LocalDate.of(2026, 1, 1), "Janeiro"),
                    movimento(agregadoCasa, rubricaAgua, "25.00", LocalDate.of(2026, 4, 30), "Abril"),
                    movimento(agregadoCasa, rubricaAgua, "40.00", LocalDate.of(2025, 12, 31), "Dezembro"));
            YearMonth abril = java.time.YearMonth.of(2026, 4);
            ResultadoExecucao dados = service.montarResultado(orcamento2026, linhas, compras, true, abril);
            assertEquals(new BigDecimal("35.00"), dados.getTotaisDoAno().gastos());
            assertEquals(new BigDecimal("120.01"), dados.getTotaisDoAno().gastosOrcamentados());
            assertEquals(new BigDecimal("365.00"), analiseService.previsaoFimDeAno(
                    agregadoCasa, LocalDate.of(2026, 1, 10), compras));
            assertEquals(2, linhasCsv(dados).length);
            assertTrue(linhasCsv(dados)[1].startsWith(CelulaExecucaoCsv.mes(abril) + ";"));
            assertEquals(new BigDecimal("25.00"), dados.getMeses().get(0).gastos());
            Path destino = service.guardar(dados, pasta.resolve("abril.xlsx"), AmbienteExportacao.AGREGADO);
            try (XSSFWorkbook livro = new org.apache.poi.xssf.usermodel.XSSFWorkbook(destino.toFile())) {
                XSSFSheet folha = livro.getSheet("Execução");
                assertEquals("FF172E43", folha.getRow(0).getCell(0).getCellStyle().getFillForegroundXSSFColor().getARGBHex());
                assertEquals("Poppins", folha.getRow(0).getCell(0).getCellStyle().getFont().getFontName());
                assertEquals("Inter", folha.getRow(1).getCell(2).getCellStyle().getFont().getFontName());
                for (Sheet pagina : livro) {
                    assertEquals(4, pagina.getLastRowNum()); // Uma rubrica e três totais
                    for (int i = 1; i <= pagina.getLastRowNum(); i++) {
                        assertEquals("2026-04", pagina.getRow(i).getCell(0).getStringCellValue());
                    }
                }
                assertEquals(25.0, folha.getRow(1).getCell(3).getNumericCellValue());
            }
        }

        @Test
        void excelTemTresFolhasNumericasETotaisCoerentes(@TempDir Path pasta) throws Exception {
            List<LinhaOrcamento> linhas = List.of(new LinhaOrcamento(orcamento2026, rubricaAgua, new BigDecimal("120.00")));
            List<Movimento> compras = List.of(movimento(agregadoCasa, rubricaAgua, "15.25", LocalDate.of(2026, 1, 5), "Água"));
            for (boolean mensal : List.of(false, true)) {
                ResultadoExecucao dados = service.exportar(membroGestorCasa, orcamento2026, linhas, compras, mensal);
                Path destino = service.guardar(dados, pasta.resolve("execucao.xlsx"));
                try (XSSFWorkbook livro = new org.apache.poi.xssf.usermodel.XSSFWorkbook(destino.toFile())) {
                    assertEquals(3, livro.getNumberOfSheets());
                    assertEquals("FF005B55", livro.getSheetAt(0).getRow(0).getCell(0)
                            .getCellStyle().getFillForegroundXSSFColor().getARGBHex());
                    verificarCabecalho(livro.getSheet("Orçamento"), "Período", "Tipo", "Categoria", "Orçamentado (€)");
                    verificarCabecalho(livro.getSheet("Execução"), "Período", "Tipo", "Categoria", "Real (€)");
                    verificarCabecalho(livro.getSheet("Desvios"), "Período", "Tipo", "Categoria",
                            "Orçamentado (€)", "Real (€)", "Desvio (€)");
                    for (Sheet folha : livro) {
                        assertEquals("Gasto", folha.getRow(1).getCell(1).getStringCellValue());
                        assertEquals("Água", folha.getRow(1).getCell(2).getStringCellValue());
                        assertEquals("Rendimentos", folha.getRow(2).getCell(2).getStringCellValue());
                        assertEquals("Gastos", folha.getRow(3).getCell(2).getStringCellValue());
                    }
                    assertEquals(120.0, livro.getSheet("Orçamento").getRow(1).getCell(3).getNumericCellValue());
                    assertEquals(15.25, livro.getSheet("Execução").getRow(1).getCell(3).getNumericCellValue());
                    XSSFSheet desvios = livro.getSheet("Desvios");
                    assertEquals(104.75, desvios.getRow(1).getCell(5).getNumericCellValue());
                    assertEquals(mensal ? 52 : 4, desvios.getLastRowNum());
                    assertEquals("Saldo", desvios.getRow(4).getCell(2).getStringCellValue());
                    var saldoAnual = desvios.getRow(4).getCell(5);
                    assertEquals(104.75, saldoAnual.getNumericCellValue());
                    DataFormatter formato = new DataFormatter(java.util.Locale.US);
                    assertEquals("+104.75", formato.formatCellValue(saldoAnual));
                    if (mensal) {
                        assertEquals(-5.25, desvios.getRow(5).getCell(5).getNumericCellValue());
                        var saldoJaneiro = desvios.getRow(8).getCell(5);
                        assertEquals(-5.25, saldoJaneiro.getNumericCellValue());
                        assertEquals("-5.25", formato.formatCellValue(saldoJaneiro));
                    }
                }
            }
        }

        @Test
        @DisplayName("Exportação anual produz BOM, cabeçalho PT e números idênticos ao AnaliseService (D20)")
        void exportarAnualCoerenteComD20() {
            List<LinhaOrcamento> linhas = List.of(
                    new LinhaOrcamento(orcamento2026, rubricaSalario, new BigDecimal("24000.00")),
                    new LinhaOrcamento(orcamento2026, rubricaBanco, new BigDecimal("1200.00")),
                    new LinhaOrcamento(orcamento2026, rubricaAgua, new BigDecimal("600.00"))
            );
            List<Movimento> movimentos = List.of(
                    movimento(agregadoCasa, rubricaSalario, "25000.00", LocalDate.of(2026, 6, 1), "Vencimento"),
                    movimento(agregadoCasa, rubricaAgua, "500.00", LocalDate.of(2026, 3, 10), "Fatura água"),
                    movimento(agregadoCasa, rubricaBanco, "1500.00", LocalDate.of(2026, 4, 15), "Comissões")
            );

            ResultadoExecucao resultado = service.exportar(
                    membroGestorCasa, orcamento2026, linhas, movimentos, false);
            Indicadores esperadoD20 = analiseService.doAno(agregadoCasa, 2026, movimentos, linhas);

            assertEquals(2026, resultado.getAno());
            assertEquals(3, resultado.getLinhas());
            assertFalse(resultado.isDetalheMensal());
            assertEquals(esperadoD20, resultado.getTotaisDoAno());
            assertTrue(resultado.getConteudo().startsWith(CelulaExecucaoCsv.BOM_UTF8));

            String[] linhasTexto = linhasCsv(resultado);
            assertEquals(4, linhasTexto.length);
            assertEquals(CABECALHO_ESPERADO, linhasTexto[0]);
            // Rendimentos primeiro; dentro de gastos, "Água" vem antes de "Banco" (Collator pt-PT)
            assertEquals("2026;Rendimento;Salário;24000,00;25000,00;1000,00;104,17;Favorável", linhasTexto[1]);
            assertEquals("2026;Gasto;Água;600,00;500,00;100,00;83,33;Favorável", linhasTexto[2]);
            assertEquals("2026;Gasto;Banco;1200,00;1500,00;-300,00;125,00;Desfavorável", linhasTexto[3]);
        }

        @Test
        @DisplayName("Exportação mensal reparte anual/12 com acerto de cêntimos do Model (1000,00 = 4×83,34 + 8×83,33)")
        void exportarMensalReparteAnualPorDoze() {
            List<LinhaOrcamento> linhas = List.of(
                    new LinhaOrcamento(orcamento2026, rubricaAlimentacao, new BigDecimal("1000.00"))
            );
            List<Movimento> movimentos = List.of(
                    movimento(agregadoCasa, rubricaAlimentacao, "83.34", LocalDate.of(2026, 1, 15), "Supermercado jan"),
                    movimento(agregadoCasa, rubricaAlimentacao, "100.00", LocalDate.of(2026, 5, 20), "Supermercado mai")
            );

            ResultadoExecucao resultado = service.exportar(
                    membroGestorCasa, orcamento2026, linhas, movimentos, true);

            assertTrue(resultado.isDetalheMensal());
            assertEquals(12, resultado.getLinhas());

            String[] linhasTexto = linhasCsv(resultado);
            assertEquals(13, linhasTexto.length);
            assertEquals(CABECALHO_ESPERADO, linhasTexto[0]);
            // Janeiro: orçamento 83,34 e real 83,34 -> No orçamento
            assertEquals("01/2026;Gasto;Alimentação;83,34;83,34;0,00;100,00;No orçamento", linhasTexto[1]);
            // Abril (4.º mês ainda recebe +0,01): orçamento 83,34, real 0,00
            assertEquals("04/2026;Gasto;Alimentação;83,34;0,00;83,34;0,00;Favorável", linhasTexto[4]);
            // Maio (5.º mês): orçamento 83,33, real 100,00 -> desvio -16,67 Desfavorável
            assertEquals("05/2026;Gasto;Alimentação;83,33;100,00;-16,67;120,00;Desfavorável", linhasTexto[5]);
            // Dezembro: orçamento 83,33
            assertEquals("12/2026;Gasto;Alimentação;83,33;0,00;83,33;0,00;Favorável", linhasTexto[12]);

            // Totais do ano mantêm soma exata de 1000,00
            assertEquals(new BigDecimal("1000.00"), resultado.getTotaisDoAno().gastosOrcamentados());
            assertEquals(new BigDecimal("183.34"), resultado.getTotaisDoAno().gastos());
        }

        @Test
        @DisplayName("Rubrica sem orçamento apresenta taxa de execução vazia e desvio coerente")
        void rubricaSemOrcamentoTemExecucaoVazia() {
            List<Movimento> movimentos = List.of(
                    movimento(agregadoCasa, rubricaAgua, "45.50", LocalDate.of(2026, 2, 12), "Água")
            );

            ResultadoExecucao resultado = service.exportar(
                    membroGestorCasa, orcamento2026, List.of(), movimentos, false);

            String[] linhasTexto = linhasCsv(resultado);
            assertEquals(2, linhasTexto.length);
            assertEquals("2026;Gasto;Água;0,00;45,50;-45,50;;Desfavorável", linhasTexto[1]);
        }

        @Test
        @DisplayName("Rubrica com orçamento igual ao real apresenta situação 'No orçamento'")
        void rubricaNoOrcamento() {
            List<LinhaOrcamento> linhas = List.of(
                    new LinhaOrcamento(orcamento2026, rubricaAgua, new BigDecimal("300.00"))
            );
            List<Movimento> movimentos = List.of(
                    movimento(agregadoCasa, rubricaAgua, "300.00", LocalDate.of(2026, 7, 1), "Água")
            );

            ResultadoExecucao resultado = service.exportar(
                    membroGestorCasa, orcamento2026, linhas, movimentos, false);

            String[] linhasTexto = linhasCsv(resultado);
            assertEquals("2026;Gasto;Água;300,00;300,00;0,00;100,00;No orçamento", linhasTexto[1]);
        }

        @Test
        @DisplayName("Ignora movimentos inativos, invisíveis, de outro ano e de outro agregado")
        void filtraMovimentosInvalidosOuExternos() {
            ResultadoCriacaoAgregado outroAgregado = agregadoService.criarAgregado(gestor, "Férias");
            List<LinhaOrcamento> linhas = List.of(
                    new LinhaOrcamento(orcamento2026, rubricaAgua, new BigDecimal("200.00"))
            );

            Movimento valido = movimento(agregadoCasa, rubricaAgua, "50.00", LocalDate.of(2026, 2, 1), "Válido");
            Movimento inativo = movimento(agregadoCasa, rubricaAgua, "90.00", LocalDate.of(2026, 2, 2), "Inativo");
            inativo.setAtivo(false);
            Movimento invisivel = movimento(agregadoCasa, rubricaAgua, "80.00", LocalDate.of(2026, 2, 3), "Invisível");
            invisivel.setVisivel(false);
            Movimento outroAno = movimento(agregadoCasa, rubricaAgua, "70.00", LocalDate.of(2025, 12, 31), "2025");
            Movimento deOutroAgregado = movimento(
                    outroAgregado.getAgregado(), rubricaAgua, "60.00", LocalDate.of(2026, 2, 4), "Outro");

            ResultadoExecucao resultado = service.exportar(
                    membroGestorCasa,
                    orcamento2026,
                    linhas,
                    List.of(valido, inativo, invisivel, outroAno, deOutroAgregado),
                    false);

            assertEquals(new BigDecimal("50.00"), resultado.getTotaisDoAno().gastos());
            String[] linhasTexto = linhasCsv(resultado);
            assertEquals("2026;Gasto;Água;200,00;50,00;150,00;25,00;Favorável", linhasTexto[1]);
        }

        @Test
        @DisplayName("Orçamento sem linhas nem movimentos devolve apenas cabeçalho e 0 linhas")
        void orcamentoVazioProduzApenasCabecalho() {
            ResultadoExecucao resultado = service.exportar(
                    membroGestorCasa, orcamento2026, List.of(), List.of(), false);

            assertEquals(0, resultado.getLinhas());
            String[] linhasTexto = linhasCsv(resultado);
            assertEquals(1, linhasTexto.length);
            assertEquals(CABECALHO_ESPERADO, linhasTexto[0]);
        }

        @Test
        @DisplayName("Membro adulto ativo registado no agregado e titular do agregado individual conseguem exportar")
        void membroAtivoRegistadoEAgregadoIndividualExportam() {
            // Membro adulto ativo registado no agregado partilhado
            ResultadoRegisto registoBruno = authService.registarConta(
                    "Bruno Costa", "bruno@exemplo.pt", PASSWORD_VALIDA);
            Membro membroBruno = agregadoService.registarMembro(new Membro(
                    null, registoBruno.getUtilizador(), agregadoCasa, papelMembro, estadoAtivo,
                    null, null, null, DATA_BASE, null));

            ResultadoExecucao resultadoPartilhado = service.exportar(
                    membroBruno, orcamento2026, List.of(), List.of(), false);
            assertNotNull(resultadoPartilhado);

            // Titular no seu agregado individual sincronizado a partir do AuthService
            OrcamentoAnual orcamentoIndividual = new OrcamentoAnual(registoBruno.getAgregado(), 2026);
            ResultadoExecucao resultadoIndividual = service.exportar(
                    registoBruno.getMembro(), orcamentoIndividual, List.of(), List.of(), false);
            assertNotNull(resultadoIndividual);
        }
    }

    // =========================================================================
    // CSV injection e gravação atómica em ficheiro
    // =========================================================================

    @Nested
    @DisplayName("Proteção CSV Injection e gravação em ficheiro")
    class CsvEGravacao {

        @Test
        @DisplayName("Neutraliza células perigosas (CSV injection) e escapa separadores e aspas")
        void protegeContraCsvInjectionEEscapaTexto() {
            Rubrica formula = new Rubrica(10L, "=SUM(A1:A2)", tipoGasto, true);
            Rubrica mais = new Rubrica(11L, "+cmd", tipoGasto, true);
            Rubrica menosComEspacos = new Rubrica(12L, "  -2+3", tipoGasto, true);
            Rubrica arroba = new Rubrica(13L, "@evil", tipoGasto, true);
            Rubrica comSeparadorEAspas = new Rubrica(14L, "Café; \"Especial\"", tipoGasto, true);

            List<LinhaOrcamento> linhas = List.of(
                    new LinhaOrcamento(orcamento2026, formula, new BigDecimal("10.00")),
                    new LinhaOrcamento(orcamento2026, mais, new BigDecimal("10.00")),
                    new LinhaOrcamento(orcamento2026, menosComEspacos, new BigDecimal("10.00")),
                    new LinhaOrcamento(orcamento2026, arroba, new BigDecimal("10.00")),
                    new LinhaOrcamento(orcamento2026, comSeparadorEAspas, new BigDecimal("10.00"))
            );

            ResultadoExecucao resultado = service.exportar(
                    membroGestorCasa, orcamento2026, linhas, List.of(), false);
            String csv = resultado.getConteudo();

            assertTrue(csv.contains("\"'=SUM(A1:A2)\""));
            assertTrue(csv.contains("\"'+cmd\""));
            assertTrue(csv.contains("\"'-2+3\"") || csv.contains("\"'  -2+3\""));
            assertTrue(csv.contains("\"'@evil\""));
            assertTrue(csv.contains("\"Café; \"\"Especial\"\"\""));
            assertEquals("\"'=1+1\"", CelulaExecucaoCsv.texto("=1+1"));
            assertEquals("\"'\tcalc\"", CelulaExecucaoCsv.texto("\tcalc"));
        }

        @Test
        @DisplayName("Grava ficheiro UTF-8 com BOM de forma atómica sem deixar temporários")
        void guardarGravaConteudoSemTemporarios(@TempDir Path pastaTemp) throws IOException {
            List<LinhaOrcamento> linhas = List.of(
                    new LinhaOrcamento(orcamento2026, rubricaAgua, new BigDecimal("120.00"))
            );
            ResultadoExecucao resultado = service.exportar(
                    membroGestorCasa, orcamento2026, linhas, List.of(), false);

            Path destino = pastaTemp.resolve("execucao_2026.csv");
            Path gravado = service.guardar(resultado, destino);

            assertEquals(destino.toAbsolutePath(), gravado);
            assertTrue(Files.isRegularFile(gravado));
            assertEquals(resultado.getConteudo(), Files.readString(gravado, StandardCharsets.UTF_8));

            try (Stream<Path> ficheiros = Files.list(pastaTemp)) {
                assertEquals(List.of(destino), ficheiros.toList());
            }
        }

        @Test
        @DisplayName("Substitui ficheiro já existente em guardar")
        void guardarSubstituiFicheiroExistente(@TempDir Path pastaTemp) throws IOException {
            Path destino = pastaTemp.resolve("execucao_2026.csv");
            Files.writeString(destino, "conteudo antigo", StandardCharsets.UTF_8);

            ResultadoExecucao resultado = service.exportar(
                    membroGestorCasa, orcamento2026, List.of(), List.of(), false);
            service.guardar(resultado, destino);

            assertEquals(resultado.getConteudo(), Files.readString(destino, StandardCharsets.UTF_8));
        }

        @Test
        @DisplayName("Rejeita argumentos inválidos em guardar (nulos, pasta inexistente, destino diretoria)")
        void guardarRejeitaArgumentosInvalidos(@TempDir Path pastaTemp) {
            ResultadoExecucao resultado = service.exportar(
                    membroGestorCasa, orcamento2026, List.of(), List.of(), false);

            assertThrows(IllegalArgumentException.class,
                    () -> service.guardar(null, pastaTemp.resolve("a.csv")));
            assertThrows(IllegalArgumentException.class,
                    () -> service.guardar(resultado, null));
            assertThrows(IllegalArgumentException.class,
                    () -> service.guardar(resultado, pastaTemp.resolve("nao-existe").resolve("a.csv")));
            assertThrows(IllegalArgumentException.class,
                    () -> service.guardar(resultado, pastaTemp));
        }
    }

    // =========================================================================
    // Validação de construtores e argumentos de exportar
    // =========================================================================

    @Nested
    @DisplayName("Validação de construtores e pré-condições de orçamento")
    class ValidacaoArgumentos {

        @Test
        @DisplayName("Construtores exigem AnaliseService e AgregadoService não nulos")
        void construtoresExigemDependenciasObrigatorias() {
            assertThrows(IllegalArgumentException.class, () -> new ExportarExecucaoService(null));
            assertThrows(IllegalArgumentException.class,
                    () -> new ExportarExecucaoService(null, agregadoService));
            assertThrows(IllegalArgumentException.class,
                    () -> new ExportarExecucaoService(analiseService, null));
        }

        @Test
        @DisplayName("Rejeita orçamento, linhas ou movimentos nulos")
        void exportarRejeitaArgumentosNulos() {
            assertThrows(IllegalArgumentException.class,
                    () -> service.exportar(membroGestorCasa, null, List.of(), List.of(), false));
            assertThrows(IllegalArgumentException.class,
                    () -> service.exportar(membroGestorCasa, orcamento2026, null, List.of(), false));
            assertThrows(IllegalArgumentException.class,
                    () -> service.exportar(membroGestorCasa, orcamento2026, List.of(), null, false));
        }

        @Test
        @DisplayName("Rejeita orçamento eliminado logicamente")
        void exportarRejeitaOrcamentoEliminado() {
            orcamento2026.desativar();
            assertThrows(IllegalArgumentException.class,
                    () -> service.exportar(membroGestorCasa, orcamento2026, List.of(), List.of(), false));
        }
    }

    // =========================================================================
    // Autorização via fonte de autoridade (correção do bloqueio da revisão PR #52)
    // =========================================================================

    @Nested
    @DisplayName("Autorização de participação (fonte de autoridade AgregadoService)")
    class AutorizacaoParticipacao {

        @Test
        @DisplayName("Rejeita membro inventado (new Membro sem ID) com estado Ativa associado ao agregado do orçamento")
        void rejeitaMembroInventadoSemId(@TempDir Path pastaTemp) {
            List<LinhaOrcamento> linhas = List.of(
                    new LinhaOrcamento(orcamento2026, rubricaSalario, new BigDecimal("24000.00"))
            );
            // Reprodução exata do ataque reportado na revisão:
            // novo Membro sem ID, estado "Ativa", apontando para o utilizador e agregado reais
            Membro membroInventado = new Membro(
                    null, gestor, agregadoCasa, papelMembro, estadoAtivo,
                    null, null, null, DATA_BASE, null);
            Path ficheiroDestino = pastaTemp.resolve("nao_deve_ser_criado.csv");

            assertThrows(SecurityException.class, () -> {
                ResultadoExecucao resultado = service.exportar(
                        membroInventado, orcamento2026, linhas, List.of(), false);
                service.guardar(resultado, ficheiroDestino);
            });
            assertFalse(Files.exists(ficheiroDestino), "Nenhum ficheiro pode ser criado para membro inventado.");
        }

        @Test
        @DisplayName("Rejeita membro inventado com ID copiado de um membro real mas não registado na fonte de autoridade")
        void rejeitaMembroInventadoComIdCopiado() {
            Membro gestorComId = agregadoService.atribuirIdMembro(membroGestorCasa, 100L);
            List<LinhaOrcamento> linhas = List.of(
                    new LinhaOrcamento(orcamento2026, rubricaAgua, new BigDecimal("600.00"))
            );

            Membro membroForjadoComIdReal = new Membro(
                    gestorComId.getId(),
                    gestor,
                    agregadoCasa,
                    papelGestor,
                    estadoAtivo,
                    null,
                    null,
                    null,
                    DATA_BASE,
                    null);

            assertThrows(SecurityException.class,
                    () -> service.exportar(membroForjadoComIdReal, orcamento2026, linhas, List.of(), false));
        }

        @Test
        @DisplayName("Rejeita membro ativo registado noutro agregado diferente")
        void rejeitaMembroAtivoDeOutroAgregado() {
            ResultadoRegisto registoOutro = authService.registarConta(
                    "Carlos Mendes", "carlos@exemplo.pt", PASSWORD_VALIDA);
            ResultadoCriacaoAgregado outroAgregado = agregadoService.criarAgregado(
                    registoOutro.getUtilizador(), "Outro Agregado");

            assertThrows(SecurityException.class,
                    () -> service.exportar(outroAgregado.getMembroGestor(), orcamento2026, List.of(), List.of(), false));
        }

        @Test
        @DisplayName("Rejeita membro registado no agregado mas em estado Pendente")
        void rejeitaMembroPendente() {
            ResultadoRegisto registoPendente = authService.registarConta(
                    "Diana Lopes", "diana@exemplo.pt", PASSWORD_VALIDA);
            Membro membroPendente = agregadoService.registarMembro(new Membro(
                    null, registoPendente.getUtilizador(), agregadoCasa, papelMembro, estadoPendente,
                    null, null, null, DATA_BASE, null));

            assertThrows(SecurityException.class,
                    () -> service.exportar(membroPendente, orcamento2026, List.of(), List.of(), false));
        }

        @Test
        @DisplayName("Rejeita membro que saiu do agregado (tanto pela cópia antiga como pela atualizada)")
        void rejeitaMembroQueSaiu() {
            ResultadoRegisto registoBruno = authService.registarConta(
                    "Bruno Costa", "bruno@exemplo.pt", PASSWORD_VALIDA);
            Membro copiaQuandoAtivo = agregadoService.registarMembro(new Membro(
                    null, registoBruno.getUtilizador(), agregadoCasa, papelMembro, estadoAtivo,
                    null, null, null, DATA_BASE, null));

            Membro membroAposSaida = agregadoService.sairDoAgregado(agregadoCasa, registoBruno.getUtilizador());

            assertThrows(SecurityException.class,
                    () -> service.exportar(membroAposSaida, orcamento2026, List.of(), List.of(), false));
            assertThrows(SecurityException.class,
                    () -> service.exportar(copiaQuandoAtivo, orcamento2026, List.of(), List.of(), false));
        }

        @Test
        @DisplayName("Rejeita membro removido do agregado (tanto pela cópia antiga como pela atualizada)")
        void rejeitaMembroRemovido() {
            ResultadoRegisto registoBruno = authService.registarConta(
                    "Bruno Costa", "bruno@exemplo.pt", PASSWORD_VALIDA);
            Membro copiaQuandoAtivo = agregadoService.registarMembro(new Membro(
                    null, registoBruno.getUtilizador(), agregadoCasa, papelMembro, estadoAtivo,
                    null, null, null, DATA_BASE, null));

            Membro membroRemovido = agregadoService.removerMembro(agregadoCasa, copiaQuandoAtivo, gestor);

            assertThrows(SecurityException.class,
                    () -> service.exportar(membroRemovido, orcamento2026, List.of(), List.of(), false));
            assertThrows(SecurityException.class,
                    () -> service.exportar(copiaQuandoAtivo, orcamento2026, List.of(), List.of(), false));
        }

        @Test
        @DisplayName("Rejeita membro cuja conta foi bloqueada ou eliminada logicamente")
        void rejeitaContaBloqueadaOuEliminada() {
            // 1. Bloqueio por tentativas falhadas no AuthService
            ResultadoRegisto registoBruno = authService.registarConta(
                    "Bruno Costa", "bruno@exemplo.pt", PASSWORD_VALIDA);
            Membro membroBruno = agregadoService.registarMembro(new Membro(
                    null, registoBruno.getUtilizador(), agregadoCasa, papelMembro, estadoAtivo,
                    null, null, null, DATA_BASE, null));

            for (int i = 0; i < authService.getMaxTentativasFalhadas(); i++) {
                assertThrows(IllegalStateException.class,
                        () -> authService.iniciarSessao("bruno@exemplo.pt", "Errada123!"));
            }

            assertThrows(SecurityException.class,
                    () -> service.exportar(membroBruno, orcamento2026, List.of(), List.of(), false));

            // 2. Conta eliminada logicamente (UC06)
            ResultadoRegisto registoEva = authService.registarConta(
                    "Eva Martins", "eva@exemplo.pt", PASSWORD_VALIDA);
            Membro membroEva = agregadoService.registarMembro(new Membro(
                    null, registoEva.getUtilizador(), agregadoCasa, papelMembro, estadoAtivo,
                    null, null, null, DATA_BASE, null));
            authService.iniciarSessao("eva@exemplo.pt", PASSWORD_VALIDA);
            authService.eliminarConta(true, agregadoService);

            assertThrows(SecurityException.class,
                    () -> service.exportar(membroEva, orcamento2026, List.of(), List.of(), false));
        }

        @Test
        @DisplayName("Rejeita exportação quando o agregado foi eliminado logicamente na fonte de autoridade")
        void rejeitaQuandoAgregadoFoiEliminado() {
            agregadoService.eliminarAgregado(agregadoCasa, gestor);

            assertThrows(SecurityException.class,
                    () -> service.exportar(membroGestorCasa, orcamento2026, List.of(), List.of(), false));
        }

        @Test
        @DisplayName("Rejeita membro nulo ou membro registado noutro AgregadoService")
        void rejeitaMembroNuloOuDeOutroServico() {
            assertThrows(SecurityException.class,
                    () -> service.exportar(null, orcamento2026, List.of(), List.of(), false));

            AuthService outroAuth = new AuthService(tipoAdulto, papelGestor, estadoAtivo, relogio, estadoRemovido);
            AgregadoService outroAgregadoService = new AgregadoService(
                    outroAuth, papelGestor, estadoAtivo, estadoSaiu, estadoRemovido, relogio);
            ResultadoRegisto outroRegisto = outroAuth.registarConta(
                    "Ana Silva", "ana@exemplo.pt", PASSWORD_VALIDA);
            ResultadoCriacaoAgregado outraCasa = outroAgregadoService.criarAgregado(
                    outroRegisto.getUtilizador(), "Casa");

            assertThrows(SecurityException.class,
                    () -> service.exportar(outraCasa.getMembroGestor(), orcamento2026, List.of(), List.of(), false));
        }
    }
}
