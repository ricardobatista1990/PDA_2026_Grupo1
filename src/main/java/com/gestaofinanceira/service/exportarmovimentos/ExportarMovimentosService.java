package com.gestaofinanceira.service.exportarmovimentos;

import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.service.ConsultaMovimentoService;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * ExportarOrcamentoService dos movimentos (PK4 · D19b · UC30–32, parte de exportação).
 * <p>
 * Passos:
 * <ol>
 *   <li>pede ao {@link ConsultaMovimentoService} (D17) os movimentos com os filtros do ecrã —
 *       assim as regras de visibilidade e de participação são as mesmas do histórico;</li>
 *   <li>ordena por data do documento (e id) para o ficheiro sair sempre igual;</li>
 *   <li>monta o CSV e calcula os totais em {@link BigDecimal};</li>
 *   <li>{@link #guardar} grava <b>tudo ou nada</b>: escreve num ficheiro temporário e só no fim o
 *       põe no sítio. Se falhar, o ficheiro de destino fica como estava.</li>
 * </ol>
 * Usa a mesma consulta para exportar movimentos recebidos em listas ou guardados no MySQL.
 */
public class ExportarMovimentosService {

    private final ConsultaMovimentoService consulta;

    public ExportarMovimentosService() {
        this(new ConsultaMovimentoService());
    }

    public ExportarMovimentosService(ConsultaMovimentoService consulta) {
        if (consulta == null) {
            throw new IllegalArgumentException("Indica o serviço de consulta de movimentos.");
        }
        this.consulta = consulta;
    }

    /**
     * Monta a exportação dos movimentos filtrados.
     *
     * @param membro        quem exporta (tem de ter participação ativa — validado pela consulta)
     * @param participacoes participações do agregado (para saber que movimentos pode ver)
     * @param movimentos    movimentos carregados
     * @param filtro        filtros do ecrã ({@code null} = sem filtros)
     * @throws SecurityException        se o membro não puder consultar
     * @throws IllegalArgumentException se faltar uma lista ou os filtros forem inválidos
     */
    public ResultadoExportacao exportar(Membro membro, List<Membro> participacoes,
                                        List<Movimento> movimentos, FiltroMovimentos filtro) {
        if (participacoes == null || movimentos == null) {
            throw new IllegalArgumentException("Indica as participações e os movimentos.");
        }
        FiltroMovimentos filtroMovimentos = filtro == null ? new FiltroMovimentos() : filtro;
        List<Movimento> filtrados = consulta.consultar(membro, participacoes, movimentos,
                filtroMovimentos.getInicio(), filtroMovimentos.getFim(), filtroMovimentos.getRubrica(), filtroMovimentos.getFornecedor(), filtroMovimentos.getAutor(),
                filtroMovimentos.getTipo(), filtroMovimentos.getNecessario(), filtroMovimentos.getPesquisa());

        return montarResultado(filtrados);
    }

    /** Exporta os movimentos do agregado que a conta da sessão pode consultar. */
    public ResultadoExportacao exportar(Long agregadoId, FiltroMovimentos filtro) {
        FiltroMovimentos filtroMovimentos = filtro == null ? new FiltroMovimentos() : filtro;
        List<Movimento> filtrados = consulta.consultar(agregadoId, filtroMovimentos.getInicio(), filtroMovimentos.getFim(), filtroMovimentos.getRubrica(),
                filtroMovimentos.getFornecedor(), filtroMovimentos.getAutor(), filtroMovimentos.getTipo(), filtroMovimentos.getNecessario(), filtroMovimentos.getPesquisa());
        return montarResultado(filtrados);
    }

    private ResultadoExportacao montarResultado(List<Movimento> filtrados) {
        StringBuilder csv = new StringBuilder(CelulaMovimentoCsv.BOM_UTF8);
        csv.append(LinhaMovimentoCsv.cabecalho());
        BigDecimal gastos = BigDecimal.ZERO;
        BigDecimal rendimentos = BigDecimal.ZERO;
        for (Movimento movimento : ordenar(filtrados)) {
            csv.append(LinhaMovimentoCsv.de(movimento));
            String tipo = LinhaMovimentoCsv.tipo(movimento);
            if (TipoRubrica.GASTO.equalsIgnoreCase(tipo)) {
                gastos = gastos.add(movimento.getValor());
            } else if (TipoRubrica.RENDIMENTO.equalsIgnoreCase(tipo)) {
                rendimentos = rendimentos.add(movimento.getValor());
            }
        }
        return new ResultadoExportacao(csv.toString(), filtrados, gastos, rendimentos);
    }

    /**
     * Grava a exportação no ficheiro escolhido (por exemplo {@code movimentos_2026.csv}).
     * <p>
     * <b>Tudo ou nada:</b> escreve primeiro num temporário na mesma pasta e só depois o move para
     * o destino. Se algo falhar, o temporário é apagado e o destino não fica meio escrito.
     *
     * @throws IllegalArgumentException se faltar o resultado/ficheiro ou a pasta não existir
     * @throws IllegalStateException    se não for possível gravar
     */
    public Path guardar(ResultadoExportacao resultado, Path ficheiro) {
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

    /** Ordena por data do documento e depois por id (sem data/sem id no fim), numa lista nova. */
    static List<Movimento> ordenar(List<Movimento> movimentos) {
        List<Movimento> ordenados = new ArrayList<>();
        for (Movimento movimento : movimentos) {
            int posicao = 0;
            while (posicao < ordenados.size() && !vemAntes(movimento, ordenados.get(posicao))) {
                posicao++;
            }
            ordenados.add(posicao, movimento);
        }
        return ordenados;
    }

    private static boolean vemAntes(Movimento movimentoA, Movimento movimentoB) {
        if (movimentoA.getDataDocumento() == null || movimentoB.getDataDocumento() == null) {
            return movimentoA.getDataDocumento() != null; // sem data fica no fim
        }
        int porData = movimentoA.getDataDocumento().compareTo(movimentoB.getDataDocumento());
        if (porData != 0) {
            return porData < 0;
        }
        if (movimentoA.getId() == null) {
            return false;
        }
        return movimentoB.getId() == null || movimentoA.getId() < movimentoB.getId();
    }
}
