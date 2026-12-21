package com.gestaofinanceira.controller.orcamento;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.agregado.AgregadoDaoImpl;
import com.gestaofinanceira.dao.membro.MembroDao;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.orcamento.LinhaOrcamentoDao;
import com.gestaofinanceira.dao.orcamento.LinhaOrcamentoDaoImpl;
import com.gestaofinanceira.dao.orcamento.OrcamentoAnualDao;
import com.gestaofinanceira.dao.orcamento.OrcamentoAnualDaoImpl;
import com.gestaofinanceira.dao.rubrica.RubricaDao;
import com.gestaofinanceira.dao.rubrica.RubricaDaoImpl;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.Sessao;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Gerir o orçamento anual (PK2, cartão D08): UC07 Definir, UC15 Editar e UC16 Eliminar.
 *
 * <p>Regras que juntam vários objetos e que, por isso, não cabem no
 * {@link OrcamentoAnual} nem na {@link LinhaOrcamento} (M18):
 * <ul>
 *   <li>um só orçamento por ano em cada agregado, mesmo eliminado (UNIQUE no SQL);</li>
 *   <li>depois de confirmado (aceite), o orçamento já não pode ser alterado nem eliminado;</li>
 *   <li>uma só linha por rubrica em cada orçamento;</li>
 *   <li>totais, saldo previsto e aviso de orçamento deficitário (RF-ORC-06 e RF-ORC-07).</li>
 * </ul>
 *
 * <p>As operações JDBC carregam os dados pelos DAOs e aplicam as mesmas regras dos métodos
 * que recebem os dados em memória. A notificação dos membros (UC08) é do D11. As propostas automáticas e a cópia do ano
 * anterior estão no D09 ({@code PropostaOrcamento}).
 *
 * @author Ricardo Batista
 */
public final class OrcamentoService {

    private final AuthService autenticacao;
    private final OrcamentoAnualDao orcamentoDao;
    private final LinhaOrcamentoDao linhaDao;
    private final MembroDao membroDao;
    private final RubricaDao rubricaDao;

    public OrcamentoService() {
        this.autenticacao = null;
        this.orcamentoDao = null;
        this.linhaDao = null;
        this.membroDao = null;
        this.rubricaDao = null;
    }

    /** Permite ler e gravar os orçamentos a partir da sessão ativa. */
    public OrcamentoService(AuthService autenticacao) {
        this.autenticacao = Objects.requireNonNull(autenticacao, "Indica a autenticação.");
        this.orcamentoDao = new OrcamentoAnualDaoImpl();
        this.linhaDao = new LinhaOrcamentoDaoImpl();
        this.membroDao = new MembroDaoImpl();
        this.rubricaDao = new RubricaDaoImpl();
    }

    public OrcamentoAnual criarOrcamento(Long agregadoId, int ano) {
        exigirAutenticacao();
        return DatabaseConnection.inTransaction(() -> {
            bloquearAgregado(agregadoId);
            Membro gestor = exigirParticipacao(agregadoId, true);
            return orcamentoDao.inserir(criarOrcamento(gestor.getAgregado(), ano,
                    orcamentoDao.listarPorAgregado(agregadoId)));
        });
    }

    public LinhaOrcamento adicionarLinha(Long orcamentoId, Long rubricaId, BigDecimal valorAnual) {
        return alterarOrcamento(orcamentoId, orcamento -> {
            Rubrica rubrica = rubricaDao.procurarPorId(Objects.requireNonNull(rubricaId, "Indica a rubrica."))
                    .orElseThrow(() -> new IllegalArgumentException("A rubrica não existe."));
            return linhaDao.inserir(adicionarLinha(orcamento, linhaDao.listarPorOrcamento(orcamentoId),
                    rubrica, valorAnual));
        });
    }

    public ResumoOrcamento confirmarOrcamento(Long orcamentoId) {
        return alterarOrcamento(orcamentoId, orcamento -> {
            ResumoOrcamento resumo = confirmarOrcamento(orcamento, linhaDao.listarPorOrcamento(orcamentoId));
            if (!orcamentoDao.atualizar(orcamento)) {
                throw new DaoException("O orçamento deixou de existir.");
            }
            return resumo;
        });
    }

    public List<OrcamentoAnual> consultarOrcamentos(Long agregadoId) {
        return DatabaseConnection.inTransaction(() -> {
            Membro membro = exigirParticipacao(agregadoId, false);
            return consultarOrcamentos(membro, orcamentoDao.listarPorAgregado(agregadoId));
        });
    }

    /** O gestor pode recuperar o rascunho desativado que ainda ocupa o ano no MySQL. */
    public Optional<OrcamentoAnual> consultarParaGestao(Long agregadoId, int ano) {
        return DatabaseConnection.inTransaction(() -> {
            exigirParticipacao(agregadoId, true);
            return orcamentoDao.procurarPorAgregadoEAno(agregadoId, ano);
        });
    }

    public List<LinhaOrcamento> consultarDetalhe(Long orcamentoId) {
        return DatabaseConnection.inTransaction(() -> {
            OrcamentoAnual orcamento = carregarOrcamento(orcamentoId, false);
            Membro membro = exigirParticipacao(orcamento.getAgregado().getId(), false);
            return consultarDetalhe(membro, orcamento, linhaDao.listarPorOrcamento(orcamentoId));
        });
    }

    public ResumoOrcamento alterarValor(Long orcamentoId, Long linhaId, BigDecimal novoValorAnual) {
        return alterarValores(orcamentoId, java.util.Collections.singletonMap(linhaId, novoValorAnual));
    }

    /** Erro de validação de uma célula, identificado mesmo após ordenar a tabela. */
    public static final class LinhaInvalida extends IllegalArgumentException {
        private final Long linhaId;

        private LinhaInvalida(Long linhaId, String mensagem, Throwable causa) {
            super(mensagem, causa);
            this.linhaId = linhaId;
        }

        public Long linhaId() { return linhaId; }
    }

    /** IDs das linhas e respetivos valores anuais. Valida o conjunto antes do primeiro UPDATE. */
    public ResumoOrcamento alterarValores(Long orcamentoId, Map<Long, BigDecimal> valoresPorLinha) {
        Objects.requireNonNull(valoresPorLinha, "Indica os valores anuais.");
        return alterarOrcamento(orcamentoId, orcamento -> {
            exigirEmPreparacao(orcamento);
            var linhas = linhaDao.listarPorOrcamento(orcamentoId);
            var alteradas = new ArrayList<LinhaOrcamento>();
            for (var entrada : valoresPorLinha.entrySet()) {
                var linha = exigirLinhaGuardada(linhas, entrada.getKey());
                var valor = entrada.getValue();
                String nome = linha.getRubrica().getNome();
                if (valor == null) throw new LinhaInvalida(linha.getId(), "Falta o valor anual de " + nome + ".", null);
                if (linha.getValorPrevisto().compareTo(valor) == 0) continue;
                try {
                    linha.setValorPrevisto(valor);
                } catch (IllegalArgumentException erro) {
                    throw new LinhaInvalida(linha.getId(), nome + " — " + erro.getMessage(), erro);
                }
                alteradas.add(linha);
            }
            for (var linha : alteradas) {
                if (!linhaDao.atualizar(linha)) {
                    throw new DaoException("A linha do orçamento deixou de existir.");
                }
            }
            return calcularResumo(linhas);
        });
    }

    public List<LinhaOrcamento> removerLinha(Long orcamentoId, Long linhaId) {
        return alterarOrcamento(orcamentoId, orcamento -> {
            List<LinhaOrcamento> linhas = linhaDao.listarPorOrcamento(orcamentoId);
            List<LinhaOrcamento> restantes = removerLinha(orcamento, linhas, exigirLinhaGuardada(linhas, linhaId));
            if (!linhaDao.eliminar(linhaId)) {
                throw new DaoException("A linha do orçamento deixou de existir.");
            }
            return restantes;
        });
    }

    public void eliminarOrcamentoGuardado(Long orcamentoId) {
        alterarOrcamento(orcamentoId, orcamento -> {
            eliminarOrcamento(orcamento);
            if (!orcamentoDao.eliminar(orcamentoId)) {
                throw new DaoException("O orçamento deixou de existir.");
            }
            return null;
        });
    }

    public void reativarOrcamentoGuardado(Long orcamentoId) {
        alterarOrcamento(orcamentoId, orcamento -> {
            reativarRascunho(orcamento);
            if (!orcamentoDao.atualizar(orcamento)) {
                throw new DaoException("O orçamento deixou de existir.");
            }
            return null;
        });
    }

    public void reativarRascunho(OrcamentoAnual orcamento) {
        Objects.requireNonNull(orcamento, "O orçamento é obrigatório.");
        if (orcamento.isAtivo() || orcamento.isConfirmado()) {
            throw new IllegalStateException("Só podes reativar um rascunho desativado.");
        }
        orcamento.ativar();
    }

    /** Todas as alterações bloqueiam o agregado antes do orçamento, tal como o fecho anual. */
    <T> T alterarOrcamento(Long id, Function<OrcamentoAnual, T> gravar) {
        Long agregadoId = carregarOrcamento(id, false).getAgregado().getId();
        return DatabaseConnection.inTransaction(() -> {
            bloquearAgregado(agregadoId);
            return gravar.apply(carregarOrcamento(id, true));
        });
    }

    private void bloquearAgregado(Long agregadoId) {
        Objects.requireNonNull(agregadoId, "Indica o agregado.");
        new AgregadoDaoImpl().procurarParaAlterar(agregadoId).filter(Agregado::isAtivo)
                .orElseThrow(() -> new SecurityException("O agregado está indisponível."));
    }

    private OrcamentoAnual carregarOrcamento(Long id, boolean paraEscrever) {
        exigirAutenticacao();
        Objects.requireNonNull(id, "Indica o orçamento.");
        OrcamentoAnual orcamento = (paraEscrever ? orcamentoDao.procurarParaAlterar(id) : orcamentoDao.procurarPorId(id))
                .orElseThrow(() -> new IllegalArgumentException("O orçamento não existe."));
        if (paraEscrever) {
            exigirParticipacao(orcamento.getAgregado().getId(), true);
        }
        return orcamento;
    }

    private Membro exigirParticipacao(Long agregadoId, boolean gestor) {
        Sessao sessao = exigirAutenticacao();
        Objects.requireNonNull(agregadoId, "Indica o agregado.");
        Membro membro = membroDao.procurarAtivoPorUtilizadorEAgregado(sessao.getUtilizador().getId(), agregadoId)
                .orElseThrow(() -> new SecurityException("É necessária uma participação ativa no agregado."));
        if (!membro.getAgregado().isAtivo() || !membro.getUtilizador().podeManterSessao()) {
            throw new SecurityException("O agregado ou a conta não permite esta operação.");
        }
        if (gestor && !PapelAgregado.GESTOR.equalsIgnoreCase(membro.getPapelAgregado().getDesignacao())) {
            throw new SecurityException("Apenas o Gestor pode alterar o orçamento.");
        }
        return membro;
    }

    private Sessao exigirAutenticacao() {
        if (autenticacao == null) {
            throw new IllegalStateException("Usa o serviço de orçamentos ligado ao MySQL.");
        }
        Sessao sessao = autenticacao.obterSessaoAtiva()
                .orElseThrow(() -> new SecurityException("Inicia sessão para aceder ao orçamento."));
        if (sessao.getUtilizador().getId() == null) {
            throw new SecurityException("A conta da sessão ainda não está guardada.");
        }
        return sessao;
    }

    private static LinhaOrcamento exigirLinhaGuardada(List<LinhaOrcamento> linhas, Long id) {
        if (id != null) {
            for (LinhaOrcamento linha : linhas) {
                if (id.equals(linha.getId())) {
                    return linha;
                }
            }
        }
        throw new LinhaInvalida(id, "A linha não pertence a este orçamento.", null);
    }

    // ================================================================ UC07 · Definir orçamento

    /**
     * Cria o orçamento de um ano (em preparação, ainda por confirmar).
     *
     * @param orcamentosDoAgregado os orçamentos que o agregado já tem (para não repetir o ano)
     */
    public OrcamentoAnual criarOrcamento(Agregado agregado, int ano, List<OrcamentoAnual> orcamentosDoAgregado) {
        Objects.requireNonNull(agregado, "O agregado é obrigatório.");
        Objects.requireNonNull(orcamentosDoAgregado, "Indica os orçamentos do agregado.");
        for (OrcamentoAnual existente : orcamentosDoAgregado) {
            if (!mesmoAgregado(existente.getAgregado(), agregado)) {
                throw new IllegalArgumentException("Há orçamentos que não são deste agregado.");
            }
            if (existente.getAno() == ano) {
                // UNIQUE (agregado_id, ano) no SQL: conta também os orçamentos eliminados (ativo = false)
                throw new IllegalStateException(existente.isAtivo()
                        ? "O agregado já tem um orçamento para " + ano + "."
                        : "O orçamento de " + ano + " foi eliminado; reative-o em vez de criar outro.");
            }
        }
        return new OrcamentoAnual(agregado, ano);   // valida o ano e se o agregado está ativo
    }

    /**
     * Acrescenta uma linha introduzida à mão (valor ANUAL da rubrica).
     *
     * @param linhas as linhas que o orçamento já tem (para não repetir a rubrica)
     */
    public LinhaOrcamento adicionarLinha(OrcamentoAnual orcamento, List<LinhaOrcamento> linhas,
                                         Rubrica rubrica, BigDecimal valorAnual) {
        exigirLinhasDoOrcamento(orcamento, linhas);
        Objects.requireNonNull(rubrica, "A rubrica é obrigatória.");
        if (procurarLinha(linhas, rubrica) != null) {
            throw new IllegalArgumentException("A rubrica \"" + rubrica.getNome() + "\" já tem linha neste orçamento.");
        }
        exigirEmPreparacao(orcamento);
        // A LinhaOrcamento verifica: orçamento aberto e ativo, rubrica ativa, valor ≥ 0 com 2 casas.
        return new LinhaOrcamento(orcamento, rubrica, valorAnual);
    }

    /**
     * O Gestor confirma o orçamento (RF-ORC-05). Precisa de pelo menos uma linha.
     * Se for deficitário, confirma na mesma: o resumo devolvido serve para mostrar o aviso (RF-ORC-07).
     */
    public ResumoOrcamento confirmarOrcamento(OrcamentoAnual orcamento, List<LinhaOrcamento> linhas) {
        exigirLinhasDoOrcamento(orcamento, linhas);
        if (linhas.isEmpty()) {
            throw new IllegalStateException("O orçamento tem de ter pelo menos uma linha.");
        }
        orcamento.confirmar();   // recusa se já confirmado ou desativado
        return calcularResumo(linhas);
    }

    /** Totais de rendimentos e de gastos, saldo previsto e se é deficitário (RF-ORC-06). */
    public ResumoOrcamento calcularResumo(List<LinhaOrcamento> linhas) {
        Objects.requireNonNull(linhas, "Indica as linhas do orçamento.");
        BigDecimal rendimentos = BigDecimal.ZERO.setScale(LinhaOrcamento.CASAS_DECIMAIS);
        BigDecimal gastos = BigDecimal.ZERO.setScale(LinhaOrcamento.CASAS_DECIMAIS);
        for (LinhaOrcamento linha : linhas) {
            if (isRendimento(linha.getRubrica())) {
                rendimentos = rendimentos.add(linha.getValorPrevisto());
            } else {
                gastos = gastos.add(linha.getValorPrevisto());
            }
        }
        return new ResumoOrcamento(rendimentos, gastos);
    }

    /** Lista os orçamentos ativos do agregado em que o membro participa. */
    public List<OrcamentoAnual> consultarOrcamentos(Membro membro, List<OrcamentoAnual> orcamentos) {
        exigirMembroAtivo(membro);
        Objects.requireNonNull(orcamentos, "Indica os orçamentos disponíveis.");
        List<OrcamentoAnual> resultado = new ArrayList<>();
        for (OrcamentoAnual orcamento : orcamentos) {
            if (orcamento != null && orcamento.isAtivo()
                    && mesmoAgregado(membro.getAgregado(), orcamento.getAgregado())) {
                resultado.add(orcamento);
            }
        }
        return List.copyOf(resultado);
    }

    /** Devolve as linhas do orçamento escolhido, desde que pertença ao agregado do membro. */
    public List<LinhaOrcamento> consultarDetalhe(Membro membro, OrcamentoAnual orcamento,
                                               List<LinhaOrcamento> linhas) {
        exigirMembroAtivo(membro);
        Objects.requireNonNull(orcamento, "O orçamento é obrigatório.");
        if (!orcamento.isAtivo() || !mesmoAgregado(membro.getAgregado(), orcamento.getAgregado())) {
            throw new SecurityException("O orçamento não está disponível para este membro.");
        }
        exigirLinhasDoOrcamento(orcamento, linhas);
        return List.copyOf(linhas);
    }

    /** Valor mensal indicativo, arredondado aos cêntimos mais próximos. */
    public BigDecimal consultarValorMensal(Membro membro, OrcamentoAnual orcamento,
                                                     List<LinhaOrcamento> linhas, LinhaOrcamento linha) {
        List<LinhaOrcamento> autorizadas = consultarDetalhe(membro, orcamento, linhas);
        exigirLinhaNaLista(autorizadas, linha);
        return linha.getValorMensal();
    }

    private static void exigirMembroAtivo(Membro membro) {
        if (membro == null || !membro.isAtivo() || membro.getUtilizador() == null
                || !membro.getUtilizador().podeManterSessao()
                || membro.getAgregado() == null || !membro.getAgregado().isAtivo()) {
            throw new SecurityException("É necessária uma participação ativa no agregado.");
        }
    }

    // ================================================================ UC15 · Editar orçamento

    /**
     * Muda o valor anual de uma linha e devolve o resumo atualizado (RF-ORC-06).
     * Só enquanto o orçamento está em preparação: depois de confirmado é recusado.
     */
    public ResumoOrcamento alterarValor(OrcamentoAnual orcamento, List<LinhaOrcamento> linhas,
                                        LinhaOrcamento linha, BigDecimal novoValorAnual) {
        exigirLinhasDoOrcamento(orcamento, linhas);
        exigirLinhaNaLista(linhas, linha);
        exigirEmPreparacao(orcamento);
        linha.setValorPrevisto(novoValorAnual);
        return calcularResumo(linhas);
    }

    /**
     * Tira uma linha do orçamento. Devolve a lista nova; a lista recebida não é alterada.
     * O repository apaga depois a linha (no SQL, linha_orcamento não tem coluna ativo).
     */
    public List<LinhaOrcamento> removerLinha(OrcamentoAnual orcamento, List<LinhaOrcamento> linhas,
                                             LinhaOrcamento linha) {
        exigirLinhasDoOrcamento(orcamento, linhas);
        exigirLinhaNaLista(linhas, linha);
        exigirEmPreparacao(orcamento);
        List<LinhaOrcamento> restantes = new ArrayList<>();
        for (LinhaOrcamento l : linhas) {
            if (l != linha) {
                restantes.add(l);
            }
        }
        return List.copyOf(restantes);
    }

    // ================================================================ UC16 · Eliminar orçamento

    /** Eliminação lógica (RF-ORC-09, RN-12). Depois de confirmado já não pode ser eliminado. */
    public void eliminarOrcamento(OrcamentoAnual orcamento) {
        Objects.requireNonNull(orcamento, "O orçamento é obrigatório.");
        if (!orcamento.isAtivo()) {
            throw new IllegalStateException("O orçamento já está eliminado.");
        }
        if (orcamento.isConfirmado()) {
            throw new IllegalStateException("O orçamento já foi confirmado; não pode ser eliminado.");
        }
        orcamento.desativar();
    }

    // ================================================================ ajudantes

    /** Só se mexe num orçamento ativo e ainda por confirmar (depois de aceite fica fixo). */
    private static void exigirEmPreparacao(OrcamentoAnual orcamento) {
        if (!orcamento.isAtivo()) {
            throw new IllegalStateException("O orçamento foi eliminado; não pode ser alterado.");
        }
        if (orcamento.isConfirmado()) {
            throw new IllegalStateException("O orçamento já foi confirmado; não pode ser alterado.");
        }
    }

    /** As linhas pertencem mesmo a este orçamento? */
    private static void exigirLinhasDoOrcamento(OrcamentoAnual orcamento, List<LinhaOrcamento> linhas) {
        Objects.requireNonNull(orcamento, "O orçamento é obrigatório.");
        Objects.requireNonNull(linhas, "Indica as linhas do orçamento.");
        for (LinhaOrcamento linha : linhas) {
            OrcamentoAnual dono = linha.getOrcamentoAnual();
            if (dono != orcamento && !mesmoId(dono.getId(), orcamento.getId())) {
                throw new IllegalArgumentException("Há linhas que não pertencem a este orçamento.");
            }
        }
    }

    private static void exigirLinhaNaLista(List<LinhaOrcamento> linhas, LinhaOrcamento linha) {
        Objects.requireNonNull(linha, "A linha é obrigatória.");
        for (LinhaOrcamento l : linhas) {
            if (l == linha) {
                return;
            }
        }
        throw new IllegalArgumentException("A linha não faz parte deste orçamento.");
    }

    /** Procura a linha da rubrica; devolve null se não houver. */
    private static LinhaOrcamento procurarLinha(List<LinhaOrcamento> linhas, Rubrica rubrica) {
        for (LinhaOrcamento linha : linhas) {
            Rubrica r = linha.getRubrica();
            if (r == rubrica || mesmoId(r.getId(), rubrica.getId())) {
                return linha;
            }
        }
        return null;
    }

    private static boolean mesmoAgregado(Agregado a, Agregado b) {
        return a == b || mesmoId(a.getId(), b.getId());
    }

    /** Ids iguais e já gravados (equals, não ==: o id é um objeto Long). */
    private static boolean mesmoId(Long a, Long b) {
        return a != null && a.equals(b);
    }

    private static boolean isRendimento(Rubrica rubrica) {
        return TipoRubrica.RENDIMENTO.equals(rubrica.getTipoRubrica().getDesignacao());
    }
}
