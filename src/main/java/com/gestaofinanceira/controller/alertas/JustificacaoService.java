package com.gestaofinanceira.controller.alertas;

import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.agregado.AgregadoDaoImpl;
import com.gestaofinanceira.dao.justificacaoemotivo.JustificacaoDaoImpl;
import com.gestaofinanceira.dao.justificacaoemotivo.MotivoJustificacaoDaoImpl;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.movimentos.MovimentoDaoImpl;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import com.gestaofinanceira.model.justificacaoemotivo.Justificacao;
import com.gestaofinanceira.model.justificacaoemotivo.MotivoJustificacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.ConsultaMovimentoService;
import com.gestaofinanceira.service.Sessao;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Justificação de movimentos (cartão D14, UC22, RF-DES-03, RF-DES-04, RF-DES-05, RN-06).
 *
 * <ul>
 *   <li>Motivo obrigatório (lista de {@link MotivoJustificacao}), nota opcional (M09).</li>
 *   <li>Nunca é obrigatório justificar e pode ser adiado (RN-06).</li>
 *   <li>Pode justificar-se qualquer movimento, mesmo sem excesso.</li>
 *   <li>Multiplicidade (M09, "a confirmar"): o SQL não tem UNIQUE em
 *       {@code justificacao.movimento_id}, por isso um movimento pode ter
 *       várias justificações (justificação adicional, UC27).</li>
 * </ul>
 *
 * @author Ricardo Batista
 */
public class JustificacaoService {

    private final AlertaService alertas;
    private final AuthService autenticacao;
    private final MovimentoDaoImpl movimentoDao = new MovimentoDaoImpl();
    private final JustificacaoDaoImpl justificacaoDao = new JustificacaoDaoImpl();
    private final MotivoJustificacaoDaoImpl motivoDao = new MotivoJustificacaoDaoImpl();
    private final MembroDaoImpl membroDao = new MembroDaoImpl();
    private final AgregadoDaoImpl agregadoDao = new AgregadoDaoImpl();

    public JustificacaoService() {
        this(new AlertaService());
    }

    public JustificacaoService(AlertaService alertas) {
        this(alertas, null);
    }

    /** Permite ao membro da sessão justificar movimentos do seu agregado. */
    public JustificacaoService(AlertaService alertas, AuthService autenticacao) {
        if (alertas == null) {
            throw new IllegalArgumentException("O serviço de alertas é obrigatório.");
        }
        this.alertas = alertas;
        this.autenticacao = autenticacao;
    }

    // ------------------------------------------------------------------ UC22 · justificar

    /** Guarda uma justificação sem alterar os valores do movimento. */
    public Justificacao justificar(Long agregadoId, Long movimentoId, Long motivoId, String nota) {
        if (autenticacao == null) {
            throw new IllegalStateException("Usa o serviço de justificações ligado ao MySQL.");
        }
        Sessao sessao = autenticacao.obterSessaoAtiva()
                .orElseThrow(() -> new SecurityException("Inicia sessão para justificar o movimento."));
        if (sessao.getUtilizador().getId() == null) {
            throw new SecurityException("A conta da sessão ainda não está guardada.");
        }
        Objects.requireNonNull(agregadoId, "Indica o agregado.");
        Objects.requireNonNull(movimentoId, "Indica o movimento.");
        Objects.requireNonNull(motivoId, "Escolhe um motivo da lista.");
        return DatabaseConnection.inTransaction(() -> {
            Agregado agregado = agregadoDao.procurarParaAlterar(agregadoId)
                    .orElseThrow(() -> new IllegalArgumentException("O agregado não existe."));
            Membro membro = membroDao.procurarAtivoPorUtilizadorEAgregado(sessao.getUtilizador().getId(), agregadoId)
                    .orElseThrow(() -> new SecurityException("É necessária uma participação ativa no agregado."));
            if (!agregado.isAtivo() || !membro.getUtilizador().podeManterSessao()) {
                throw new SecurityException("O agregado ou a conta não permite esta operação.");
            }
            Movimento movimento = movimentoDao.procurarParaAlterar(movimentoId)
                    .orElseThrow(() -> new IllegalArgumentException("O movimento não existe."));
            ConsultaMovimentoService.validarAcesso(membro, movimento, membroDao.listarPorAgregado(agregadoId));
            MotivoJustificacao motivo = motivoDao.procurarPorId(motivoId)
                    .orElseThrow(() -> new IllegalArgumentException("O motivo não existe."));
            return justificacaoDao.inserir(justificar(movimento, motivo, nota));
        });
    }

    /**
     * Cria a justificação de um movimento (não grava: devolve-a para o DAO gravar).
     */
    public Justificacao justificar(Movimento movimento, MotivoJustificacao motivo, String nota) {
        if (movimento == null) {
            throw new IllegalArgumentException("O movimento é obrigatório.");
        }
        if (!Boolean.TRUE.equals(movimento.isAtivo())) {
            throw new IllegalStateException("O movimento foi eliminado e não pode ser justificado.");
        }
        if (motivo == null) {
            throw new IllegalArgumentException("Escolha um motivo da lista.");
        }
        return new Justificacao(movimento, motivo, nota);
    }

    /** {@code true} se o movimento já tem pelo menos uma justificação. */
    public boolean estaJustificado(Movimento movimento, List<Justificacao> justificacoes) {
        if (movimento == null || justificacoes == null) {
            return false;
        }
        for (Justificacao justificacao : justificacoes) {
            if (justificacao != null && AlertaService.mesmo(justificacao.getMovimento(), movimento)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ RF-DES-04 · fecho do mês

    /**
     * Excessos ainda por justificar num mês, para o fecho do mês (UC34) lembrar.
     *
     * <p>Em cada rubrica de gasto, os movimentos são somados por ordem (data do documento
     * e, no mesmo dia, data de registo). O movimento com que o gasto <b>atinge</b> o limiar de
     * excesso (≥, sem arredondar) e todos os seguintes contam como excesso. Os já justificados ficam de fora.</p>
     *
     * @return os movimentos em excesso sem justificação (não obriga a justificá-los)
     */
    public List<Movimento> excessosPorJustificar(Agregado agregado, YearMonth mes, List<Movimento> movimentos,
            List<LinhaOrcamento> linhas, ConfiguracaoAlertas configuracao, List<Justificacao> justificacoes) {
        if (agregado == null || mes == null || configuracao == null) {
            throw new IllegalArgumentException("O agregado, o mês e a configuração são obrigatórios.");
        }
        List<Movimento> resultado = new ArrayList<>();
        if (movimentos == null) {
            return resultado;
        }

        for (Rubrica rubrica : rubricasDeGasto(agregado, mes, movimentos)) {
            BigDecimal orcamentado = alertas.orcamentadoDoMes(agregado, rubrica, mes, linhas);
            if (!AlertaService.temOrcamento(orcamentado)) {
                continue;
            }
            List<Movimento> daRubrica = new ArrayList<>();
            for (Movimento movimento : movimentos) {
                if (alertas.conta(movimento, agregado, rubrica, mes)) {
                    daRubrica.add(movimento);
                }
            }
            daRubrica.sort(Comparator.comparing(Movimento::getDataDocumento)
                    .thenComparing(Movimento::getDataRegisto));

            BigDecimal acumulado = BigDecimal.ZERO;
            for (Movimento movimentoDaLista : daRubrica) {
                acumulado = acumulado.add(movimentoDaLista.getValor());
                boolean emExcesso = AlertaService.atingiu(acumulado, orcamentado, configuracao.getLimiarExcesso());
                if (emExcesso && !estaJustificado(movimentoDaLista, justificacoes)) {
                    resultado.add(movimentoDaLista);
                }
            }
        }
        return resultado;
    }

    // ------------------------------------------------------------------ RF-DES-05 · histórico

    /**
     * Histórico de justificações de um mês, opcionalmente só de uma rubrica, da mais antiga
     * para a mais recente.
     *
     * @param rubrica {@code null} para todas as rubricas
     */
    public List<Justificacao> historico(YearMonth mes, Rubrica rubrica, List<Justificacao> justificacoes) {
        if (mes == null) {
            throw new IllegalArgumentException("O mês é obrigatório.");
        }
        List<Justificacao> resultado = new ArrayList<>();
        if (justificacoes == null) {
            return resultado;
        }
        for (Justificacao justificacao : justificacoes) {
            Movimento movimento = justificacao == null ? null : justificacao.getMovimento();
            if (movimento != null
                    && YearMonth.from(movimento.getDataDocumento()).equals(mes)
                    && (rubrica == null || AlertaService.mesmo(movimento.getRubrica(), rubrica))) {
                resultado.add(justificacao);
            }
        }
        resultado.sort(Comparator.comparing(Justificacao::getData));
        return resultado;
    }

    // ------------------------------------------------------------------ auxiliares

    private List<Rubrica> rubricasDeGasto(Agregado agregado, YearMonth mes, List<Movimento> movimentos) {
        List<Rubrica> lista = new ArrayList<>();
        for (Movimento movimento : movimentos) {
            if (movimento == null) continue;
            Rubrica rubrica = movimento.getRubrica();
            if (rubrica == null || AlertaService.isRendimento(rubrica)) continue;
            if (alertas.conta(movimento, agregado, rubrica, mes) && !lista.contains(rubrica)) {
                lista.add(rubrica);
            }
        }
        return lista;
    }
}
