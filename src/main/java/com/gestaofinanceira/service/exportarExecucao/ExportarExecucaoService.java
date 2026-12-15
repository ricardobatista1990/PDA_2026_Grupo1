package com.gestaofinanceira.service.exportarExecucao;

import com.gestaofinanceira.controller.analise.AnaliseService;
import com.gestaofinanceira.controller.analise.IndicadorRubrica;
import com.gestaofinanceira.controller.analise.Indicadores;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.service.AgregadoService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.Collator;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Exportar a execução do orçamento (PK5 · D23 · UC41): orçamento, real e desvio por rubrica.
 * <p>
 * Regras (M18 e cartão D23):
 * <ul>
 *   <li>O orçamento é o <b>valor anual</b> de cada rubrica ({@code linha_orcamento.valor_previsto}).</li>
 *   <li>Os valores mensais só aparecem se forem pedidos ({@code detalheMensal}) e são
 *       <b>calculados</b> (anual ÷ 12, com os cêntimos acertados pelo Model); não se guardam.</li>
 *   <li><b>Todos os números vêm do {@link AnaliseService} (D20).</b> Este serviço não faz contas
 *       próprias: assim o Excel dá sempre o mesmo que o dashboard.</li>
 *   <li>{@link #guardar} grava <b>tudo ou nada</b> (temporário + mover).</li>
 * </ul>
 * Não altera orçamentos, linhas nem movimentos. Sem base de dados nesta fase.
 */
public class ExportarExecucaoService {

    private final AnaliseService analise;
    private final AgregadoService agregadoService;

    public ExportarExecucaoService(AgregadoService agregadoService) {
        this(new AnaliseService(), agregadoService);
    }

    public ExportarExecucaoService(AnaliseService analise, AgregadoService agregadoService) {
        if (analise == null) {
            throw new IllegalArgumentException("Indica o serviço de análise (D20).");
        }
        if (agregadoService == null) {
            throw new IllegalArgumentException("Indica o serviço de agregados para validar a participação.");
        }
        this.analise = analise;
        this.agregadoService = agregadoService;
    }

    /**
     * Monta a exportação da execução de um orçamento anual.
     *
     * @param membro        quem exporta: participação ativa no agregado do orçamento
     * @param orcamento     orçamento anual a exportar (ativo)
     * @param linhas        linhas de orçamento carregadas
     * @param movimentos    movimentos carregados
     * @param detalheMensal {@code false} = uma linha por rubrica (ano);
     *                      {@code true} = uma linha por rubrica e por mês (12 meses)
     * @throws SecurityException        se o membro não puder ver este orçamento
     * @throws IllegalArgumentException se faltarem dados ou o orçamento estiver eliminado
     */
    public ResultadoExecucao exportar(Membro membro, OrcamentoAnual orcamento, List<LinhaOrcamento> linhas,
                                      List<Movimento> movimentos, boolean detalheMensal) {
        if (orcamento == null || linhas == null || movimentos == null) {
            throw new IllegalArgumentException("Indica o orçamento, as linhas e os movimentos.");
        }
        if (!orcamento.isAtivo()) {
            throw new IllegalArgumentException("O orçamento foi eliminado e não pode ser exportado.");
        }
        validarMembro(membro, orcamento.getAgregado());

        Agregado agregado = orcamento.getAgregado();
        int ano = orcamento.getAno();
        Indicadores doAno = analise.doAno(agregado, ano, movimentos, linhas);

        StringBuilder csv = new StringBuilder(CelulaCsv.BOM_UTF8);
        csv.append(LinhaExecucaoCsv.cabecalho());
        int escritas = 0;
        if (!detalheMensal) {
            for (IndicadorRubrica indicador : ordenar(doAno.rubricas())) {
                csv.append(LinhaExecucaoCsv.de(LinhaExecucaoCsv.ano(ano), indicador));
                escritas++;
            }
        } else {
            for (int m = 1; m <= 12; m++) {
                YearMonth mes = YearMonth.of(ano, m);
                Indicadores doMes = analise.doMes(agregado, mes, movimentos, linhas);
                for (IndicadorRubrica indicador : ordenar(doMes.rubricas())) {
                    csv.append(LinhaExecucaoCsv.de(LinhaExecucaoCsv.mes(mes), indicador));
                    escritas++;
                }
            }
        }
        return new ResultadoExecucao(csv.toString(), ano, escritas, detalheMensal, doAno);
    }

    /**
     * Grava a exportação no ficheiro escolhido (ex.: {@code execucao_2026.csv}).
     * <p>
     * <b>Tudo ou nada:</b> escreve num temporário na mesma pasta e só no fim o move para o destino.
     * Se algo falhar, o temporário é apagado e o destino fica como estava.
     *
     * @throws IllegalArgumentException se faltar o resultado/ficheiro ou a pasta não existir
     * @throws IllegalStateException    se não for possível gravar
     */
    public Path guardar(ResultadoExecucao resultado, Path ficheiro) {
        if (resultado == null || ficheiro == null) {
            throw new IllegalArgumentException("Indica a exportação e o ficheiro.");
        }
        Path destino = ficheiro.toAbsolutePath();
        Path pasta = destino.getParent();
        if (pasta == null || !Files.isDirectory(pasta)) {
            throw new IllegalArgumentException("A pasta de destino não existe: " + pasta);
        }
        if (Files.isDirectory(destino)) {
            throw new IllegalArgumentException("O destino é uma pasta, não um ficheiro: " + destino);
        }
        Path temporario = null;
        try {
            temporario = Files.createTempFile(pasta, "exportacao-", ".tmp");
            Files.writeString(temporario, resultado.getConteudo(), StandardCharsets.UTF_8);
            mover(temporario, destino);
            return destino;
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível gravar o ficheiro " + destino + ".", e);
        } finally {
            apagarSeExistir(temporario);
        }
    }

    // ------------------------------------------------------------------ auxiliares

    /**
     * Valida a participação junto da fonte de autoridade ({@link AgregadoService}), confirmando
     * por identidade canónica que o membro pertence efetivamente ao agregado do orçamento e que
     * participação, conta, tipo de utilizador e agregado se encontram ativos e desbloqueados.
     */
    private void validarMembro(Membro membro, Agregado agregado) {
        if (membro == null || agregado == null) {
            throw new SecurityException("É necessária uma participação ativa no agregado.");
        }
        try {
            agregadoService.validarParticipacaoAtiva(membro, agregado);
        } catch (IllegalStateException | IllegalArgumentException e) {
            throw new SecurityException(e.getMessage(), e);
        }
    }

    /**
     * Rendimentos primeiro, depois gastos; dentro de cada grupo por nome da rubrica
     * (ordem alfabética portuguesa: "Água" vem antes de "Banco"). Lista nova.
     */
    static List<IndicadorRubrica> ordenar(List<IndicadorRubrica> indicadores) {
        Collator portugues = Collator.getInstance(Locale.forLanguageTag("pt-PT"));
        portugues.setStrength(Collator.SECONDARY);
        List<IndicadorRubrica> ordenados = new ArrayList<>();
        for (IndicadorRubrica indicador : indicadores) {
            int posicao = 0;
            while (posicao < ordenados.size() && !vemAntes(indicador, ordenados.get(posicao), portugues)) {
                posicao++;
            }
            ordenados.add(posicao, indicador);
        }
        return ordenados;
    }

    private static boolean vemAntes(IndicadorRubrica a, IndicadorRubrica b, Collator portugues) {
        if (a.rendimento() != b.rendimento()) {
            return a.rendimento();
        }
        return portugues.compare(nome(a), nome(b)) < 0;
    }

    private static String nome(IndicadorRubrica indicador) {
        return indicador.rubrica() == null || indicador.rubrica().getNome() == null ? "" : indicador.rubrica().getNome();
    }

    private static void mover(Path origem, Path destino) throws IOException {
        try {
            Files.move(origem, destino, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(origem, destino, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static void apagarSeExistir(Path ficheiro) {
        if (ficheiro == null) {
            return;
        }
        try {
            Files.deleteIfExists(ficheiro);
        } catch (IOException ignorado) {
            // o temporário fica para trás, mas o destino não foi afetado
        }
    }
}
