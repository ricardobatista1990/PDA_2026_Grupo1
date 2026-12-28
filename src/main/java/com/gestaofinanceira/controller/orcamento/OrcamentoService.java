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
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.Sessao;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
 *   <li>um só orçamento por ano em cada agregado até o rascunho ser apagado;</li>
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
            Rubrica rubrica = rubricaDao.procurarPorId(Objects.requireNonNull(rubricaId, "Indica a categoria."))
                    .orElseThrow(() -> new IllegalArgumentException("A categoria não existe."));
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

    /** Cópia independente das linhas mutáveis do editor. Uma nova linha ainda não tem ID. */
    public record ValorLinha(Long linhaId, Long rubricaId, BigDecimal valor, BigDecimal percentagem) {
        private static ValorLinha de(LinhaOrcamento linha) {
            return new ValorLinha(linha.getId(), linha.getRubrica().getId(),
                    linha.getValorPrevisto(), linha.getPercentagemRendimento());
        }
    }

    public static List<ValorLinha> valores(List<LinhaOrcamento> linhas) {
        return linhas.stream().map(ValorLinha::de).toList();
    }

    private enum AcaoEdicao { GUARDAR, CONFIRMAR, APAGAR }

    /** Grava as diferenças do rascunho e, se pedido, confirma o plano na mesma transação. */
    public OrcamentoAnual guardarEdicao(Long agregadoId, Long orcamentoId, List<ValorLinha> originais,
                                         List<ValorLinha> finais, boolean confirmar) {
        return concluirEdicao(agregadoId, orcamentoId, originais, finais,
                confirmar ? AcaoEdicao.CONFIRMAR : AcaoEdicao.GUARDAR);
    }

    /** Só apaga a versão que o gestor abriu, sem gravar as alterações pendentes do editor. */
    public void apagarRascunho(Long agregadoId, Long orcamentoId, List<ValorLinha> originais) {
        concluirEdicao(agregadoId, orcamentoId, originais, List.of(), AcaoEdicao.APAGAR);
    }

    private OrcamentoAnual concluirEdicao(Long agregadoId, Long orcamentoId, List<ValorLinha> originais,
                                          List<ValorLinha> finais, AcaoEdicao acao) {
        exigirAutenticacao();
        Map<Long, ValorLinha> aoAbrir = porCategoria(originais);
        Map<Long, ValorLinha> pretendidas = porCategoria(finais);
        return DatabaseConnection.inTransaction(() -> {
            // Bloquear primeiro para ler as linhas já com as alterações da transação anterior.
            bloquearAgregado(Objects.requireNonNull(agregadoId, "Indica o agregado."));
            OrcamentoAnual plano = carregarOrcamento(orcamentoId, true);
            if (!agregadoId.equals(plano.getAgregado().getId())) {
                throw new SecurityException("O orçamento não pertence ao agregado selecionado.");
            }
            exigirEmPreparacao(plano);
            if (plano.isFechado()) throw new IllegalStateException("O orçamento já foi fechado.");

            List<Rubrica> catalogo = rubricaDao.listarTodos();
            List<LinhaOrcamento> atuais = linhaDao.listarPorOrcamentos(List.of(plano), catalogo).get(orcamentoId);
            if (!aoAbrir.equals(porCategoria(valores(atuais)))) {
                throw new IllegalStateException("O orçamento foi alterado noutra sessão. "
                        + "As tuas alterações não foram guardadas. Revê os valores antes de continuar.");
            }
            if (acao == AcaoEdicao.APAGAR) {
                apagarPlanoBloqueado(plano);
                return plano;
            }
            List<LinhaOrcamento> resultado = aplicarEdicao(plano, atuais, pretendidas, catalogo);
            if (acao == AcaoEdicao.CONFIRMAR) {
                confirmarOrcamento(plano, resultado);
                if (!orcamentoDao.atualizar(plano)) throw new DaoException("O orçamento deixou de existir.");
            }
            return plano;
        });
    }

    private static Map<Long, ValorLinha> porCategoria(List<ValorLinha> linhas) {
        Map<Long, ValorLinha> categorias = new LinkedHashMap<>();
        for (ValorLinha linha : linhas) {
            if (linha.rubricaId() == null || linha.valor() == null) {
                throw new IllegalArgumentException("Indica a categoria e o valor anual.");
            }
            if (categorias.put(linha.rubricaId(), linha) != null) {
                throw new IllegalArgumentException("Uma categoria só pode aparecer uma vez no orçamento.");
            }
        }
        return categorias;
    }

    private List<LinhaOrcamento> aplicarEdicao(OrcamentoAnual plano, List<LinhaOrcamento> atuais,
            Map<Long, ValorLinha> pretendidas, List<Rubrica> catalogo) {
        List<LinhaOrcamento> resultado = new ArrayList<>();
        for (LinhaOrcamento linha : atuais) {
            ValorLinha nova = pretendidas.remove(linha.getRubrica().getId());
            if (nova == null) {
                if (!linhaDao.eliminar(linha.getId())) throw new DaoException("A linha deixou de existir.");
                continue;
            }
            if (nova.linhaId() != null && !nova.linhaId().equals(linha.getId())) {
                throw new IllegalArgumentException("A linha não corresponde à categoria do orçamento.");
            }
            // Retirar e repor a mesma categoria no editor conserva a identidade da linha.
            ValorLinha anterior = ValorLinha.de(linha);
            linha.setValorPrevisto(nova.valor());
            linha.setPercentagemRendimento(nova.percentagem());
            if (!anterior.equals(ValorLinha.de(linha)) && !linhaDao.atualizar(linha)) {
                throw new DaoException("A linha deixou de existir.");
            }
            resultado.add(linha);
        }
        for (ValorLinha nova : pretendidas.values()) {
            if (nova.linhaId() != null) throw new IllegalArgumentException("A linha não pertence ao orçamento.");
            Rubrica rubrica = catalogo.stream().filter(r -> nova.rubricaId().equals(r.getId())).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("A categoria já não existe."));
            resultado.add(linhaDao.inserir(new LinhaOrcamento(plano, rubrica, nova.valor(), nova.percentagem())));
        }
        return resultado;
    }

    public List<OrcamentoAnual> consultarOrcamentos(Long agregadoId) {
        return DatabaseConnection.inTransaction(() -> {
            Membro membro = exigirParticipacao(agregadoId, false);
            return consultarOrcamentos(membro, orcamentoDao.listarPorAgregado(agregadoId));
        });
    }

    public record OrcamentosComLinhas(List<OrcamentoAnual> ativos, List<LinhaOrcamento> linhas) {}

    /** A Visão geral e a Análise usam a mesma participação e o mesmo catálogo para todos os anos. */
    public OrcamentosComLinhas consultarComLinhas(Long agregadoId) {
        return DatabaseConnection.inTransaction(() -> {
            Membro membro = exigirParticipacao(agregadoId, false);
            List<OrcamentoAnual> ativos = consultarOrcamentos(membro, orcamentoDao.listarPorAgregado(agregadoId));
            if (ativos.isEmpty()) return new OrcamentosComLinhas(ativos, List.of());
            return new OrcamentosComLinhas(ativos, consultarLinhas(membro, ativos, rubricaDao.listarTodos()));
        });
    }

    public enum ConsultaAno { RESUMO, DETALHE, GESTAO }

    public record OrcamentoDoAno(List<OrcamentoAnual> ativos, OrcamentoAnual orcamento,
                                 List<LinhaOrcamento> linhas, List<Rubrica> rubricasAtivas,
                                 List<Integer> anosDesativados, Map<Integer, List<Rubrica>> categoriasParaCopia) {}

    /** A lista de propostas do gestor inclui os rascunhos que ainda pode recuperar. */
    public List<OrcamentoAnual> consultarRascunhos(Long agregadoId) {
        return DatabaseConnection.inTransaction(() -> {
            exigirParticipacao(agregadoId, true);
            List<OrcamentoAnual> rascunhos = new ArrayList<>();
            for (OrcamentoAnual plano : orcamentoDao.listarPorAgregado(agregadoId)) {
                if (!plano.isConfirmado() && !plano.isFechado()) rascunhos.add(plano);
            }
            return List.copyOf(rascunhos);
        });
    }

    public List<Integer> anosDesativados(Membro membro, List<OrcamentoAnual> planos) {
        exigirMembroAtivo(membro);
        if (!PapelAgregado.GESTOR.equalsIgnoreCase(membro.getPapelAgregado().getDesignacao())) return List.of();
        List<Integer> anos = new ArrayList<>();
        for (OrcamentoAnual plano : planos) {
            if (!plano.isAtivo() && !plano.isConfirmado() && !plano.isFechado()
                    && mesmoAgregado(membro.getAgregado(), plano.getAgregado())) {
                anos.add(plano.getAno());
            }
        }
        return List.copyOf(anos);
    }

    /** Só o resumo passa ao ano ativo mais recente quando o ano pedido não está disponível. */
    public OrcamentoDoAno consultarAno(Long agregadoId, int ano, ConsultaAno consulta) {
        Objects.requireNonNull(consulta, "Indica o tipo de consulta.");
        return DatabaseConnection.inTransaction(() -> {
            boolean gerir = consulta == ConsultaAno.GESTAO;
            Membro membro = exigirParticipacao(agregadoId, gerir);
            List<OrcamentoAnual> todos = orcamentoDao.listarPorAgregado(agregadoId);
            List<OrcamentoAnual> ativos = consultarOrcamentos(membro, todos);
            List<Integer> desativados = consulta == ConsultaAno.RESUMO ? anosDesativados(membro, todos) : List.of();
            // O gestor pode reativar o rascunho do ano pedido, mas as linhas continuam ocultas.
            OrcamentoAnual escolhido = null;
            for (OrcamentoAnual plano : gerir ? todos : ativos) {
                if (plano.getAno() == ano) {
                    escolhido = plano;
                    break;
                }
            }
            if (escolhido == null && consulta == ConsultaAno.RESUMO && !ativos.isEmpty()) {
                escolhido = ativos.get(0); // O DAO devolve os anos por ordem decrescente.
            }
            if (escolhido == null || !escolhido.isAtivo()) {
                return new OrcamentoDoAno(ativos, escolhido, List.of(), List.of(), desativados, Map.of());
            }
            List<Rubrica> catalogo = rubricaDao.listarTodos();
            boolean editar = gerir && escolhido.isEditavel() && !escolhido.isConfirmado();
            boolean criar = consulta == ConsultaAno.RESUMO
                    && PapelAgregado.GESTOR.equalsIgnoreCase(membro.getPapelAgregado().getDesignacao());
            // Uma única leitura para o ano apresentado e as possíveis origens da cópia.
            List<OrcamentoAnual> aLer = List.of(escolhido);
            if (criar) aLer = ativos;
            else if (editar) aLer = ativos.stream().filter(p -> p.getAno() == ano || p.getAno() == ano - 1).toList();
            Map<Long, List<LinhaOrcamento>> grupos = linhaDao.listarPorOrcamentos(aLer, catalogo);
            List<LinhaOrcamento> linhas = consultarDetalhe(membro, escolhido, grupos.get(escolhido.getId()));
            Map<Integer, List<Rubrica>> paraCopia = new LinkedHashMap<>();
            for (OrcamentoAnual base : aLer) {
                if (!criar && base.getAno() == escolhido.getAno()) continue;
                List<Rubrica> categorias = grupos.get(base.getId()).stream()
                        .map(LinhaOrcamento::getRubrica).filter(Rubrica::isAtivo).toList();
                if (!categorias.isEmpty()) paraCopia.put(base.getAno(), categorias);
            }
            List<Rubrica> disponiveis = new ArrayList<>();
            if (editar) {
                for (Rubrica rubrica : catalogo) {
                    if (rubrica.isAtivo()) disponiveis.add(rubrica);
                }
            }
            return new OrcamentoDoAno(ativos, escolhido, linhas, List.copyOf(disponiveis), desativados,
                    Map.copyOf(paraCopia));
        });
    }

    private List<LinhaOrcamento> consultarLinhas(Membro membro, List<OrcamentoAnual> orcamentos,
                                                 List<Rubrica> catalogo) {
        Map<Long, List<LinhaOrcamento>> porOrcamento = linhaDao.listarPorOrcamentos(orcamentos, catalogo);
        List<LinhaOrcamento> linhas = new ArrayList<>();
        // A ordem dos anos é a dos orçamentos autorizados, independentemente da ordem do IN.
        for (OrcamentoAnual plano : orcamentos) {
            linhas.addAll(consultarDetalhe(membro, plano, porOrcamento.get(plano.getId())));
        }
        return List.copyOf(linhas);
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
            return consultarLinhas(membro, List.of(orcamento), rubricaDao.listarTodos());
        });
    }

    public ResumoOrcamento alterarValor(Long orcamentoId, Long linhaId, BigDecimal novoValorAnual) {
        return alterarOrcamento(orcamentoId, orcamento -> {
            List<LinhaOrcamento> linhas = linhaDao.listarPorOrcamento(orcamentoId);
            LinhaOrcamento linha = exigirLinhaGuardada(linhas, linhaId);
            ResumoOrcamento resumo = alterarValor(orcamento, linhas, linha, novoValorAnual);
            if (!linhaDao.atualizar(linha)) {
                throw new DaoException("A linha do orçamento deixou de existir.");
            }
            return resumo;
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
            exigirEmPreparacao(orcamento);
            apagarPlanoBloqueado(orcamento);
            return null;
        });
    }

    private void apagarPlanoBloqueado(OrcamentoAnual plano) {
        // Já verificámos o estado e bloqueámos o orçamento. Os objetivos têm de ficar intactos.
        if (!orcamentoDao.eliminar(plano.getId())) {
            throw new IllegalStateException("Não podes apagar um rascunho com objetivos associados.");
        }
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
        throw new IllegalArgumentException("A linha não pertence a este orçamento.");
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
                // Os rascunhos desativados por versões anteriores ainda ocupam o ano.
                throw new IllegalStateException(existente.isAtivo()
                        ? "O agregado já tem um orçamento para " + ano + "."
                        : "O rascunho de " + ano + " está desativado. Abre-o em Propostas para o reativar.");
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
        Objects.requireNonNull(rubrica, "A categoria é obrigatória.");
        if (procurarLinha(linhas, rubrica) != null) {
            throw new IllegalArgumentException("A categoria \"" + rubrica.getNome() + "\" já tem linha neste orçamento.");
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
        for (LinhaOrcamento linhaOrcamento : linhas) {
            if (linhaOrcamento != linha) {
                restantes.add(linhaOrcamento);
            }
        }
        return List.copyOf(restantes);
    }

    // ================================================================ UC16 · Eliminar orçamento

    /** No modo em memória, invalida a referência antes de remover o rascunho das listas. */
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
        for (LinhaOrcamento linhaOrcamento : linhas) {
            if (linhaOrcamento == linha) {
                return;
            }
        }
        throw new IllegalArgumentException("A linha não faz parte deste orçamento.");
    }

    /** Procura a linha da rubrica; devolve null se não houver. */
    private static LinhaOrcamento procurarLinha(List<LinhaOrcamento> linhas, Rubrica rubrica) {
        for (LinhaOrcamento linha : linhas) {
            Rubrica rubricaDaLista = linha.getRubrica();
            if (rubricaDaLista == rubrica || mesmoId(rubricaDaLista.getId(), rubrica.getId())) {
                return linha;
            }
        }
        return null;
    }

    private static boolean mesmoAgregado(Agregado agregadoA, Agregado agregadoB) {
        return agregadoA == agregadoB || mesmoId(agregadoA.getId(), agregadoB.getId());
    }

    /** Ids iguais e já gravados (equals, não ==: o id é um objeto Long). */
    private static boolean mesmoId(Long a, Long b) {
        return a != null && a.equals(b);
    }

    private static boolean isRendimento(Rubrica rubrica) {
        return TipoRubrica.RENDIMENTO.equals(rubrica.getTipoRubrica().getDesignacao());
    }
}
