package com.gestaofinanceira.controller.fecho;

import com.gestaofinanceira.controller.alertas.AlertaService;
import com.gestaofinanceira.controller.alertas.JustificacaoService;
import com.gestaofinanceira.controller.analise.AnaliseService;
import com.gestaofinanceira.controller.analise.Indicadores;
import com.gestaofinanceira.controller.movimentos.DespesaRecorrenteService;
import com.gestaofinanceira.controller.orcamento.OrcamentoService;
import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.justificacaoemotivo.JustificacaoDaoImpl;
import com.gestaofinanceira.dao.agregado.AgregadoDaoImpl;
import com.gestaofinanceira.dao.alertas.ConfiguracaoAlertasDaoImpl;
import com.gestaofinanceira.dao.fechomensal.FechoMensalDaoImpl;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.movimentos.MovimentoDaoImpl;
import com.gestaofinanceira.dao.orcamento.LinhaOrcamentoDaoImpl;
import com.gestaofinanceira.dao.orcamento.OrcamentoAnualDaoImpl;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.Sessao;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import com.gestaofinanceira.model.fechomensal.FechoMensal;
import com.gestaofinanceira.model.justificacaoemotivo.Justificacao;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Fecho do mês e fecho do ano (cartão D21, UC34, UC35, RN-10, M20).
 *
 * <p><b>Regras (definidas neste cartão):</b></p>
 * <ol>
 *   <li>Um só fecho por agregado, ano e mês (UNIQUE no SQL). Fechar um mês já fechado é
 *       recusado: assim os automatismos nunca correm duas vezes.</li>
 *   <li>Um mês reaberto ({@code dataReabertura}) volta a ser fechado no <b>mesmo</b> registo.</li>
 *   <li>Não se fecha um mês que ainda não começou.</li>
 *   <li>Enquanto o mês está fechado, os seus movimentos não se alteram ({@link #podeAlterar}).</li>
 *   <li>O fecho do ano ({@code OrcamentoAnual.dataFecho}) exige os 12 meses fechados e depois
 *       bloqueia tudo desse ano, incluindo reabrir meses (RN-10).</li>
 *   <li>No último ano aceite pelo modelo ({@link OrcamentoAnual#ANO_MAXIMO}) o ano fecha-se
 *       na mesma, mas <b>sem</b> proposta para o ano seguinte.</li>
 * </ol>
 *
 * <p><b>Atomicidade:</b> cada operação valida tudo primeiro e só depois altera os objetos.
 * Se alguma regra falhar, nada muda. O DAO, quando existir, deve gravar o resultado numa só
 * transação.</p>
 *
 * <p>Não repete código dos outros cartões: usa o D15 (recorrentes visíveis), o D14 (excessos por
 * justificar), o D20 (relatório e visão anual) e o D08 (proposta do ano seguinte).</p>
 *
 * @author Ricardo Batista
 */
public class FechoService {

    private final DespesaRecorrenteService recorrentes;
    private final JustificacaoService justificacoes;
    private final AnaliseService analise;
    private final OrcamentoService orcamentos;
    private final AuthService autenticacao;

    private final AgregadoDaoImpl agregadoDao = new AgregadoDaoImpl();
    private final MembroDaoImpl membroDao = new MembroDaoImpl();
    private final FechoMensalDaoImpl fechoDao = new FechoMensalDaoImpl();
    private final OrcamentoAnualDaoImpl orcamentoDao = new OrcamentoAnualDaoImpl();
    private final LinhaOrcamentoDaoImpl linhaDao = new LinhaOrcamentoDaoImpl();
    private final MovimentoDaoImpl movimentoDao = new MovimentoDaoImpl();
    private final ConfiguracaoAlertasDaoImpl configuracaoDao = new ConfiguracaoAlertasDaoImpl();
    private final JustificacaoDaoImpl justificacaoDao = new JustificacaoDaoImpl();

    public FechoService(DespesaRecorrenteService recorrentes, AuthService autenticacao) {
        this(recorrentes, new JustificacaoService(), new AnaliseService(), new OrcamentoService(),
                Objects.requireNonNull(autenticacao, "Indica a autenticação."));
    }

    /**
     * @param recorrentes serviço do D15 (o grupo escolhe aí o modo calendário / dias fixos)
     */
    public FechoService(DespesaRecorrenteService recorrentes) {
        this(recorrentes, new JustificacaoService(), new AnaliseService(), new OrcamentoService());
    }

    public FechoService(DespesaRecorrenteService recorrentes, JustificacaoService justificacoes,
            AnaliseService analise, OrcamentoService orcamentos) {
        this(recorrentes, justificacoes, analise, orcamentos, null);
    }

    private FechoService(DespesaRecorrenteService recorrentes, JustificacaoService justificacoes,
            AnaliseService analise, OrcamentoService orcamentos, AuthService autenticacao) {
        if (recorrentes == null || justificacoes == null || analise == null || orcamentos == null) {
            throw new IllegalArgumentException("Os serviços são obrigatórios.");
        }
        this.recorrentes = recorrentes;
        this.justificacoes = justificacoes;
        this.analise = analise;
        this.orcamentos = orcamentos;
        this.autenticacao = autenticacao;
    }

    /** Fecha o mês e guarda também as associações e as ocorrências que ficaram visíveis. */
    public ResultadoFechoMes fecharMes(Long agregadoId, YearMonth mes, LocalDateTime agora) {
        return DatabaseConnection.inTransaction(() -> {
            Membro gestor = bloquearAgregadoEValidarGestor(agregadoId);
            Agregado agregado = gestor.getAgregado();
            List<OrcamentoAnual> anuais = orcamentoDao.listarPorAgregado(agregadoId);
            List<Movimento> movimentos = movimentoDao.listarPorAgregado(agregadoId);
            List<Justificacao> gravadas = new ArrayList<>();
            for (Movimento movimento : movimentos) {
                if (YearMonth.from(movimento.getDataDocumento()).equals(mes)) {
                    gravadas.addAll(justificacaoDao.listarPorMovimento(movimento.getId()));
                }
            }
            var configuracoes = configuracaoDao.procurarPorMembro(gestor.getId()).stream().toList();
            var configuracao = new AlertaService().configuracaoDoMembro(gestor, configuracoes);
            ResultadoFechoMes resultado = fecharMes(agregado, mes, agora, fechoDao.listarPorAgregado(agregadoId),
                    anuais, movimentos, lerLinhas(anuais), configuracao, gravadas);
            if (resultado.novo()) {
                fechoDao.inserir(resultado.fecho());
            } else {
                guardarFecho(resultado.fecho());
            }
            List<Movimento> alterados = new ArrayList<>(resultado.movimentosAssociados());
            for (Movimento movimento : resultado.recorrentesVisiveis()) {
                if (!alterados.contains(movimento)) {
                    alterados.add(movimento);
                }
            }
            guardarMovimentos(alterados);
            return resultado;
        });
    }

    public FechoMensal reabrirMes(Long agregadoId, YearMonth mes, LocalDateTime agora) {
        return DatabaseConnection.inTransaction(() -> {
            Membro gestor = bloquearAgregadoEValidarGestor(agregadoId);
            FechoMensal fecho = reabrirMes(gestor.getAgregado(), mes, agora, fechoDao.listarPorAgregado(agregadoId),
                    orcamentoDao.listarPorAgregado(agregadoId));
            guardarFecho(fecho);
            return fecho;
        });
    }

    public ResultadoFechoAno fecharAno(Long agregadoId, int ano, LocalDateTime agora) {
        return DatabaseConnection.inTransaction(() -> {
            bloquearAgregadoEValidarGestor(agregadoId);
            OrcamentoAnual orcamento = orcamentoDao.procurarPorAgregadoEAno(agregadoId, ano)
                    .orElseThrow(() -> new IllegalArgumentException("Não existe orçamento para este ano."));
            orcamento = orcamentoDao.procurarParaAlterar(orcamento.getId())
                    .orElseThrow(() -> new IllegalArgumentException("O orçamento deixou de existir."));
            List<OrcamentoAnual> anuais = orcamentoDao.listarPorAgregado(agregadoId);
            ResultadoFechoAno resultado = fecharAno(orcamento, agora, linhaDao.listarPorOrcamento(orcamento.getId()),
                    lerLinhas(anuais), anuais, fechoDao.listarPorAgregado(agregadoId),
                    movimentoDao.listarPorAgregado(agregadoId));
            if (!orcamentoDao.atualizar(orcamento)) {
                throw new DaoException("O orçamento a fechar deixou de existir.");
            }
            return resultado;
        });
    }

    /** Atualiza as ocorrências em atraso de um agregado da sessão, sem fechar o mês. */
    public int tornarVisiveisNoArranque(Long agregadoId, LocalDate hoje) {
        Objects.requireNonNull(hoje, "Indica a data de hoje.");
        return DatabaseConnection.inTransaction(() -> {
            Membro membro = bloquearAgregadoEValidarParticipacao(agregadoId);
            List<Movimento> ocultos = movimentoDao.listarRecorrentesOcultosAte(
                    agregadoId, hoje);
            List<Movimento> alterados = tornarVisiveisNoArranque(membro.getAgregado(), hoje, ocultos);
            guardarMovimentos(alterados);
            return alterados.size();
        });
    }

    private Membro bloquearAgregadoEValidarGestor(Long agregadoId) {
        Membro membro = bloquearAgregadoEValidarParticipacao(agregadoId);
        if (!PapelAgregado.GESTOR.equalsIgnoreCase(membro.getPapelAgregado().getDesignacao())) {
            throw new SecurityException("Apenas o Gestor ativo pode gerir os fechos.");
        }
        return membro;
    }

    private Membro bloquearAgregadoEValidarParticipacao(Long agregadoId) {
        if (autenticacao == null) {
            throw new IllegalStateException("Usa o serviço de fechos ligado ao MySQL.");
        }
        Sessao sessao = autenticacao.obterSessaoAtiva()
                .orElseThrow(() -> new SecurityException("Inicia sessão para consultar o agregado."));
        if (agregadoId == null || sessao.getUtilizador().getId() == null) {
            throw new IllegalArgumentException("Indica o agregado e utiliza uma conta guardada.");
        }
        Agregado agregado = agregadoDao.procurarParaAlterar(agregadoId)
                .orElseThrow(() -> new IllegalArgumentException("O agregado não existe."));
        Membro membro = membroDao.procurarAtivoPorUtilizadorEAgregado(sessao.getUtilizador().getId(), agregadoId)
                .orElseThrow(() -> new SecurityException("É necessária uma participação ativa no agregado."));
        if (!agregado.isAtivo() || !membro.getUtilizador().podeManterSessao()) {
            throw new SecurityException("É necessária uma participação ativa no agregado.");
        }
        return membro;
    }

    private List<LinhaOrcamento> lerLinhas(List<OrcamentoAnual> anuais) {
        List<LinhaOrcamento> linhas = new ArrayList<>();
        for (OrcamentoAnual anual : anuais) {
            linhas.addAll(linhaDao.listarPorOrcamento(anual.getId()));
        }
        return linhas;
    }

    private void guardarFecho(FechoMensal fecho) {
        if (!fechoDao.atualizar(fecho)) {
            throw new DaoException("O fecho mensal deixou de existir.");
        }
    }

    private void guardarMovimentos(List<Movimento> movimentos) {
        for (Movimento movimento : movimentos) {
            if (!movimentoDao.atualizar(movimento)) {
                throw new DaoException("Um movimento a atualizar deixou de existir.");
            }
        }
    }

    // ------------------------------------------------------------------ UC34 · fechar o mês

    /**
     * Fecha o mês: cria (ou volta a fechar) o {@link FechoMensal}, liga-lhe os movimentos do mês,
     * torna visíveis as despesas recorrentes vencidas até hoje e prepara o relatório e os excessos
     * por justificar.
     */
    public ResultadoFechoMes fecharMes(Agregado agregado, YearMonth mes, LocalDateTime agora,
            List<FechoMensal> fechos, List<OrcamentoAnual> orcamentosDoAgregado,
            List<Movimento> movimentos, List<LinhaOrcamento> linhas,
            ConfiguracaoAlertas configuracao, List<Justificacao> justificacoesGravadas) {
        // 1) Validar tudo (nada muda se falhar)
        exigir(agregado, mes, agora);
        if (configuracao == null) {
            throw new IllegalArgumentException("A configuração dos alertas é obrigatória.");
        }
        if (mes.isAfter(YearMonth.from(agora))) {
            throw new IllegalStateException("Não se pode fechar um mês que ainda não começou.");
        }
        exigirAnoAberto(agregado, mes.getYear(), orcamentosDoAgregado);
        FechoMensal existente = procurarFecho(agregado, mes, fechos);
        if (existente != null && existente.isBloqueado()) {
            throw new IllegalStateException("O mês " + texto(mes) + " já está fechado.");
        }
        List<Movimento> doAgregado = doAgregado(agregado, movimentos);

        // A sessão pode ter ficado aberta durante o vencimento de uma mensalidade.
        List<Movimento> visiveis = recorrentes.tornarVisiveisAte(agora.toLocalDate(), doAgregado);
        Indicadores relatorio;
        List<Movimento> excessos;
        try {
            relatorio = analise.doMes(agregado, mes, doAgregado, linhas);
            excessos = justificacoes.excessosPorJustificar(agregado, mes, doAgregado, linhas,
                    configuracao, justificacoesGravadas);
        } catch (RuntimeException erro) {
            for (Movimento movimento : visiveis) movimento.setVisivel(false);
            throw erro;
        }

        // Associar os movimentos só depois de calcular o relatório.
        boolean novo = existente == null;
        FechoMensal fecho;
        if (novo) {
            fecho = new FechoMensal(agregado, mes.getYear(), mes.getMonthValue(), agora);
        } else {
            fecho = existente;
            fecho.setDatas(agora, null);          // volta a fechar o mesmo registo
        }
        List<Movimento> associados = new ArrayList<>();
        for (Movimento m : doAgregado) {
            if (Boolean.TRUE.equals(m.isAtivo()) && YearMonth.from(m.getDataDocumento()).equals(mes)
                    && m.getFechoMensal() == null) {
                m.setFechoMensal(fecho);
                associados.add(m);
            }
        }

        return new ResultadoFechoMes(fecho, novo, associados, visiveis, excessos, relatorio);
    }

    /**
     * Reabre um mês fechado (regista {@code dataReabertura}). Os movimentos continuam ligados ao
     * fecho; ao voltar a fechar, só se ligam os que entretanto foram criados.
     */
    public FechoMensal reabrirMes(Agregado agregado, YearMonth mes, LocalDateTime agora,
            List<FechoMensal> fechos, List<OrcamentoAnual> orcamentosDoAgregado) {
        exigir(agregado, mes, agora);
        exigirAnoAberto(agregado, mes.getYear(), orcamentosDoAgregado);
        FechoMensal fecho = procurarFecho(agregado, mes, fechos);
        if (fecho == null || !fecho.isBloqueado()) {
            throw new IllegalStateException("O mês " + texto(mes) + " não está fechado.");
        }
        fecho.setDataReabertura(agora);
        return fecho;
    }

    /**
     * Pode criar, editar ou eliminar um movimento com esta data? Não, se o mês estiver fechado
     * ou se o ano estiver fechado (RN-10). Para o MovimentoService chamar antes de gravar.
     */
    public boolean podeAlterar(Agregado agregado, LocalDate dataDocumento, List<FechoMensal> fechos,
            List<OrcamentoAnual> orcamentosDoAgregado) {
        if (agregado == null || dataDocumento == null) {
            throw new IllegalArgumentException("O agregado e a data são obrigatórios.");
        }
        return bloqueio(agregado, dataDocumento, false, fechos, orcamentosDoAgregado).isEmpty();
    }

    public enum AcaoFecho { REABRIR_MES, CONTACTAR_GESTOR, ANO_IRREVERSIVEL }

    public record BloqueioPeriodo(LocalDate data, boolean origem, AcaoFecho acao) {}

    /** Consulta pontual para a revisão. A gravação volta a validar os dois períodos na sua transação. */
    public Optional<BloqueioPeriodo> consultarBloqueio(Long agregadoId, LocalDate original, LocalDate destino) {
        if (destino == null) throw new IllegalArgumentException("Indica a data do documento.");
        return DatabaseConnection.inTransaction(() -> {
            var membro = bloquearAgregadoEValidarParticipacao(agregadoId);
            var grupo = membro.getAgregado();
            var meses = fechoDao.listarPorAgregado(agregadoId);
            var anos = orcamentoDao.listarPorAgregado(agregadoId);
            var impedimento = original == null ? Optional.<BloqueioPeriodo>empty()
                    : bloqueio(grupo, original, true, meses, anos);
            if (impedimento.isEmpty()) impedimento = bloqueio(grupo, destino, false, meses, anos);
            boolean gestor = PapelAgregado.GESTOR.equalsIgnoreCase(membro.getPapelAgregado().getDesignacao());
            return impedimento.map(b -> !gestor && b.acao() == AcaoFecho.REABRIR_MES
                    ? new BloqueioPeriodo(b.data(), b.origem(), AcaoFecho.CONTACTAR_GESTOR) : b);
        });
    }

    private Optional<BloqueioPeriodo> bloqueio(Agregado grupo, LocalDate data, boolean origem,
                                               List<FechoMensal> meses, List<OrcamentoAnual> anos) {
        if (anoFechado(grupo, data.getYear(), anos)) {
            return Optional.of(new BloqueioPeriodo(data, origem, AcaoFecho.ANO_IRREVERSIVEL));
        }
        var fecho = procurarFecho(grupo, YearMonth.from(data), meses);
        if (fecho == null || !fecho.isBloqueado()) return Optional.empty();
        return Optional.of(new BloqueioPeriodo(data, origem, AcaoFecho.REABRIR_MES));
    }

    // ------------------------------------------------------------------ arranque da aplicação

    /**
     * Meses já terminados que ainda não estão fechados (nunca fechados ou reabertos), desde
     * {@code desde} até ao mês anterior a hoje. Serve para avisar o Gestor ao abrir a aplicação.
     */
    public List<YearMonth> mesesPorFechar(Agregado agregado, YearMonth desde, LocalDate hoje, List<FechoMensal> fechos) {
        if (agregado == null || desde == null || hoje == null) {
            throw new IllegalArgumentException("O agregado, o mês inicial e a data de hoje são obrigatórios.");
        }
        List<YearMonth> resultado = new ArrayList<>();
        for (YearMonth m = desde; m.isBefore(YearMonth.from(hoje)); m = m.plusMonths(1)) {
            FechoMensal fecho = procurarFecho(agregado, m, fechos);
            if (fecho == null || !fecho.isBloqueado()) {
                resultado.add(m);
            }
        }
        return resultado;
    }

    /** O fecho anual exige todos os meses, incluindo os que ainda não começaram. */
    public List<YearMonth> mesesPorFecharNoAno(Agregado agregado, int ano, List<FechoMensal> fechos) {
        return mesesPorFechar(agregado, YearMonth.of(ano, 1), LocalDate.of(ano + 1, 1, 1), fechos);
    }

    /**
     * Ao abrir a aplicação com o fecho em atraso (AUTO-04, RF-REC-03): mostra as despesas
     * recorrentes até ao dia atual. Não fecha meses: isso é sempre o Gestor que faz.
     */
    public List<Movimento> tornarVisiveisNoArranque(Agregado agregado, LocalDate hoje, List<Movimento> movimentos) {
        if (agregado == null || hoje == null) {
            throw new IllegalArgumentException("O agregado e a data de hoje são obrigatórios.");
        }
        return recorrentes.tornarVisiveisAte(hoje, doAgregado(agregado, movimentos));
    }

    // ------------------------------------------------------------------ UC35 · fechar o ano

    /**
     * Fecha o ano: exige os 12 meses fechados, regista {@code dataFecho} no orçamento (RN-10),
     * calcula a visão anual e a comparação com o ano anterior, e propõe o orçamento do ano
     * seguinte com os mesmos valores, para o Gestor ajustar e confirmar (RF-ORC-04).
     *
     * <p><b>Tudo ou nada:</b> a proposta e as suas linhas são criadas <b>antes</b> de fechar o
     * orçamento. Se alguma falhar, o orçamento continua aberto. Fechar é o último passo.</p>
     *
     * <p>Sem proposta quando o ano seguinte já tem orçamento ou quando o ano é o
     * {@link OrcamentoAnual#ANO_MAXIMO} (o modelo não aceita o ano seguinte).</p>
     *
     * @param linhasDoAno  linhas do orçamento que se vai fechar (base da proposta)
     * @param todasLinhas  linhas de todos os anos (para a comparação com o ano anterior)
     */
    public ResultadoFechoAno fecharAno(OrcamentoAnual orcamento, LocalDateTime agora,
            List<LinhaOrcamento> linhasDoAno, List<LinhaOrcamento> todasLinhas,
            List<OrcamentoAnual> orcamentosDoAgregado, List<FechoMensal> fechos, List<Movimento> movimentos) {
        // 1) Validar tudo
        if (orcamento == null || agora == null) {
            throw new IllegalArgumentException("O orçamento e a data são obrigatórios.");
        }
        if (!orcamento.isAtivo()) {
            throw new IllegalStateException("O orçamento está eliminado.");
        }
        if (!orcamento.isConfirmado()) {
            throw new IllegalStateException("Só se fecha o ano de um orçamento confirmado.");
        }
        if (orcamento.isFechado()) {
            throw new IllegalStateException("O ano " + orcamento.getAno() + " já está fechado.");
        }
        if (agora.isBefore(orcamento.getDataConfirmacao())) {
            throw new IllegalArgumentException("A data de fecho não pode ser anterior à de confirmação.");
        }
        Agregado agregado = orcamento.getAgregado();
        var faltam = mesesPorFecharNoAno(agregado, orcamento.getAno(), fechos);
        if (!faltam.isEmpty()) {
            throw new IllegalStateException("Faltam fechar " + faltam.size() + " mês(es), a começar em "
                    + texto(faltam.get(0)) + ".");
        }
        List<LinhaOrcamento> linhasAno = linhasDoAno == null ? List.of() : linhasDoAno;
        List<Movimento> doAgregado = doAgregado(agregado, movimentos);

        // 2) Contas que não alteram nada
        Indicadores visao = analise.doAno(agregado, orcamento.getAno(), doAgregado, todasLinhas);
        Indicadores anterior = analise.doAnoAnterior(visao, agregado, doAgregado, todasLinhas);
        boolean ultimoAno = orcamento.getAno() >= OrcamentoAnual.ANO_MAXIMO;
        boolean jaHaSeguinte = !ultimoAno
                && procurarOrcamento(agregado, orcamento.getAno() + 1, orcamentosDoAgregado) != null;

        // 3) Preparar a proposta (objetos novos, ainda não gravados). Se falhar, nada foi alterado.
        OrcamentoAnual proposta = null;
        List<LinhaOrcamento> linhasPropostas = new ArrayList<>();
        if (!ultimoAno && !jaHaSeguinte) {
            proposta = orcamentos.criarOrcamento(agregado, orcamento.getAno() + 1,
                    orcamentosDoAgregado == null ? List.of() : orcamentosDoAgregado);
            for (LinhaOrcamento linha : linhasAno) {
                if (linha.getRubrica().isAtivo()) {          // RN-12: rubricas desativadas não passam
                    linhasPropostas.add(orcamentos.adicionarLinha(proposta, linhasPropostas,
                            linha.getRubrica(), linha.getValorPrevisto()));
                }
            }
        }

        // 4) Só agora se altera o orçamento: fechar é o último passo.
        orcamento.fecharAno(agora);
        return new ResultadoFechoAno(orcamento, visao, anterior, proposta, linhasPropostas);
    }

    // ------------------------------------------------------------------ auxiliares

    private FechoMensal procurarFecho(Agregado agregado, YearMonth mes, List<FechoMensal> fechos) {
        if (fechos == null) {
            return null;
        }
        for (FechoMensal f : fechos) {
            if (f != null && mesmo(f.getAgregado(), agregado)
                    && f.getAno() == mes.getYear() && f.getMes() == mes.getMonthValue()) {
                return f;
            }
        }
        return null;
    }

    private OrcamentoAnual procurarOrcamento(Agregado agregado, int ano, List<OrcamentoAnual> orcamentosDoAgregado) {
        if (orcamentosDoAgregado == null) {
            return null;
        }
        for (OrcamentoAnual o : orcamentosDoAgregado) {
            if (o != null && o.getAno() == ano && mesmo(o.getAgregado(), agregado)) {
                return o;   // conta mesmo eliminado: o SQL tem UNIQUE (agregado, ano)
            }
        }
        return null;
    }

    private boolean anoFechado(Agregado agregado, int ano, List<OrcamentoAnual> orcamentosDoAgregado) {
        OrcamentoAnual o = procurarOrcamento(agregado, ano, orcamentosDoAgregado);
        return o != null && o.isAtivo() && o.isFechado();
    }

    private void exigirAnoAberto(Agregado agregado, int ano, List<OrcamentoAnual> orcamentosDoAgregado) {
        if (anoFechado(agregado, ano, orcamentosDoAgregado)) {
            throw new IllegalStateException("O ano " + ano + " já está fechado: não se pode alterar (RN-10).");
        }
    }

    private static List<Movimento> doAgregado(Agregado agregado, List<Movimento> movimentos) {
        List<Movimento> lista = new ArrayList<>();
        if (movimentos != null) {
            for (Movimento m : movimentos) {
                if (m != null && mesmo(m.getAgregado(), agregado)) {
                    lista.add(m);
                }
            }
        }
        return lista;
    }

    private static void exigir(Agregado agregado, YearMonth mes, LocalDateTime agora) {
        if (agregado == null || mes == null || agora == null) {
            throw new IllegalArgumentException("O agregado, o mês e a data são obrigatórios.");
        }
    }

    private static String texto(YearMonth mes) {
        return String.format("%02d/%d", mes.getMonthValue(), mes.getYear());
    }

    /** Mesmo objeto, ou ambos gravados com o mesmo id (equals do model). */
    private static boolean mesmo(Object a, Object b) {
        return a == b || (a != null && a.equals(b));
    }
}
