package com.gestaofinanceira.controller.orcamento;

import com.gestaofinanceira.dao.AvisoDao;
import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.agregado.AgregadoDaoImpl;
import com.gestaofinanceira.dao.membro.EstadoParticipacaoDao;
import com.gestaofinanceira.dao.membro.EstadoParticipacaoDaoImpl;
import com.gestaofinanceira.dao.membro.MembroDao;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.orcamento.LinhaOrcamentoDaoImpl;
import com.gestaofinanceira.dao.orcamento.OrcamentoAnualDao;
import com.gestaofinanceira.dao.orcamento.OrcamentoAnualDaoImpl;
import com.gestaofinanceira.dao.rubrica.RubricaDaoImpl;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.propostaorcamento.EstadoProposta;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.Sessao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;

/**
 * Propostas de orçamento (cartão D09: UC09 aceitar, UC11 recusar, UC12 gerar).
 *
 * <p><b>Sem persistência inventada:</b> o SQL não tem tabela de propostas. Por isso:</p>
 * <ul>
 *   <li>a <b>proposta</b> é o próprio {@link OrcamentoAnual} com as suas {@link LinhaOrcamento}
 *       (valores <b>anuais</b>);</li>
 *   <li>a <b>decisão</b> do adulto após aceitar o convite fica no <b>estado de participação</b> do {@link Membro}
 *       (tabela {@code estado_participacao}): Pendente → Ativa (aceitar) ou Pendente → Rejeitada
 *       (recusar). Recusar <b>não</b> é sair do agregado: não usa "Saiu" nem data de saída;</li>
 *   <li>o convidado consulta os valores confirmados e a sua resposta avisa o gestor sem alterar o plano.</li>
 * </ul>
 *
 * <p>As operações JDBC gravam as linhas no orçamento em preparação e a resposta no estado
 * da participação.</p>
 *
 * @author Ricardo Batista
 */
public class PropostaOrcamentoService {

    private static final BigDecimal CEM = new BigDecimal("100");
    private static final int CASAS = 2;

    private final AuthService autenticacao;
    private final MembroDao membroDao;
    private final OrcamentoAnualDao orcamentoDao;
    private final EstadoParticipacaoDao estadoDao;

    public PropostaOrcamentoService() {
        this.autenticacao = null;
        this.membroDao = null;
        this.orcamentoDao = null;
        this.estadoDao = null;
    }

    /** Usa a sessão ativa e as participações guardadas para gravar a resposta. */
    public PropostaOrcamentoService(AuthService autenticacao) {
        this.autenticacao = Objects.requireNonNull(autenticacao, "Indica a autenticação.");
        this.membroDao = new MembroDaoImpl();
        this.orcamentoDao = new OrcamentoAnualDaoImpl();
        this.estadoDao = new EstadoParticipacaoDaoImpl();
    }

    /** Cria o rascunho e as linhas numa só transação, após revisão pelo gestor. */
    public OrcamentoAnual criarRascunhoPeloAnoAnterior(Long agregadoId, int ano, List<LinhaOrcamento> revistas) {
        exigirSessaoAdulta();
        return DatabaseConnection.inTransaction(() -> {
            OrcamentoAnual destino = new OrcamentoService(autenticacao).criarOrcamento(agregadoId, ano);
            List<LinhaOrcamento> gravadas = guardarPropostaPeloAnoAnterior(destino.getId());
            // Se o catálogo mudou durante a revisão, reverter também a criação do orçamento.
            for (LinhaOrcamento linha : gravadas) {
                LinhaOrcamento revista = procurarLinha(revistas, linha.getRubrica());
                if (revistas.size() != gravadas.size() || revista == null
                        || revista.getValorPrevisto().compareTo(linha.getValorPrevisto()) != 0) {
                    throw new IllegalStateException("A proposta mudou. Revê os valores antes de guardar.");
                }
            }
            return destino;
        });
    }

    /** Copia as linhas elegíveis do ano anterior para o orçamento em preparação. */
    public List<LinhaOrcamento> guardarPropostaPeloAnoAnterior(Long orcamentoId) {
        LinhaOrcamentoDaoImpl linhasDao = new LinhaOrcamentoDaoImpl();
        return guardarProposta(orcamentoId, (destino, existentes) -> {
            OrcamentoAnual anterior = orcamentoDao.procurarPorAgregadoEAno(destino.getAgregado().getId(), destino.getAno() - 1)
                    .filter(OrcamentoAnual::isAtivo)
                    .orElseThrow(() -> new IllegalArgumentException("Não existe orçamento ativo do ano anterior."));
            return gerarPeloAnoAnterior(destino, existentes, linhasDao.listarPorOrcamento(anterior.getId()));
        });
    }

    /** Grava as linhas geradas pelas partes iguais e os respetivos valores anuais. */
    public List<LinhaOrcamento> guardarPropostaEmPartesIguais(Long orcamentoId, BigDecimal percentagem,
                                                             List<Long> rubricas) {
        return guardarProposta(orcamentoId, (destino, existentes) -> {
            List<Long> ids = Objects.requireNonNull(rubricas, "Indica as categorias.");
            RubricaDaoImpl dao = new RubricaDaoImpl();
            List<Rubrica> guardadas = new ArrayList<>();
            for (Long id : ids) {
                guardadas.add(exigirRubricaGuardada(dao, id));
            }
            return gerarEmPartesIguais(destino, existentes, percentagem, guardadas);
        });
    }

    /** Grava a distribuição escolhida pelo gestor, pela ordem de rubricas recebida. */
    public List<LinhaOrcamento> guardarPropostaPorRubrica(Long orcamentoId, BigDecimal aDistribuir,
                                                         Map<Long, BigDecimal> percentagens) {
        return guardarProposta(orcamentoId, (destino, existentes) -> {
            RubricaDaoImpl dao = new RubricaDaoImpl();
            Map<Rubrica, BigDecimal> guardadas = new LinkedHashMap<>();
            Objects.requireNonNull(percentagens, "Indica as percentagens por categoria.");
            for (Map.Entry<Long, BigDecimal> entrada : percentagens.entrySet()) {
                Rubrica rubrica = exigirRubricaGuardada(dao, entrada.getKey());
                guardadas.put(rubrica, entrada.getValue());
            }
            return gerarPorRubrica(destino, existentes, aDistribuir, guardadas);
        });
    }

    private List<LinhaOrcamento> guardarProposta(Long orcamentoId,
            BiFunction<OrcamentoAnual, List<LinhaOrcamento>, List<LinhaOrcamento>> gerar) {
        exigirSessaoAdulta();
        LinhaOrcamentoDaoImpl linhasDao = new LinhaOrcamentoDaoImpl();
        return new OrcamentoService(autenticacao).alterarOrcamento(orcamentoId, destino -> {
            List<LinhaOrcamento> novas = gerar.apply(destino, linhasDao.listarPorOrcamento(orcamentoId));
            for (LinhaOrcamento linha : novas) {
                linhasDao.inserir(linha);
            }
            return List.copyOf(novas);
        });
    }

    public record PropostaPendente(Long membroId, Long orcamentoId, String agregado, int ano) {}

    public List<PropostaPendente> listarPropostasPendentes() {
        return DatabaseConnection.inTransaction(() -> {
            Sessao sessao = exigirSessao();
            if (!sessaoAdulta(sessao)) return List.of();
            ArrayList<PropostaPendente> resultado = new ArrayList<PropostaPendente>();
            for (Membro membro : membroDao.listarPorUtilizador(sessao.getUtilizador().getId())) {
                if (!membro.getUtilizador().podeManterSessao() || !membro.aguardaPropostaOrcamento()) continue;
                for (OrcamentoAnual plano : orcamentoDao.listarPorAgregado(membro.getAgregado().getId())) {
                    if (abertoParaResposta(plano)) {
                        resultado.add(new PropostaPendente(membro.getId(), plano.getId(),
                                plano.getAgregado().getNome(), plano.getAno()));
                    }
                }
            }
            return List.copyOf(resultado);
        });
    }

    private void avisarGestores(OrcamentoAnual plano, Membro autor, String texto) {
        Agregado grupo = plano.getAgregado();
        String aviso = grupo.getNome() + " · " + plano.getAno() + " · " + autor.getUtilizador().getNome() + " " + texto;
        boolean enviado = false;
        for (Membro membro : membroDao.listarPorAgregado(grupo.getId())) {
            if (membro.isAtivo() && PapelAgregado.GESTOR.equalsIgnoreCase(membro.getPapelAgregado().getDesignacao())) {
                new AvisoDao().guardar(membro.getUtilizador().getId(), aviso);
                enviado = true;
            }
        }
        if (!enviado) throw new IllegalStateException("Não há gestor ativo para receber o aviso.");
    }

    public void responderProposta(PropostaPendente proposta, boolean aceitar) {
        Membro membro = exigirMembroDaSessao(proposta.membroId(), exigirSessaoAdulta());
        OrcamentoAnual plano = procurarOrcamento(proposta.orcamentoId());
        responder(membro, plano, null, aceitar ? EstadoParticipacao.DESIGNACAO_ATIVA
                : EstadoProposta.REJEITADA.getEstadoParticipacao());
    }

    private static boolean sessaoAdulta(Sessao sessao) {
        TipoUtilizador tipo = sessao.getUtilizador().getTipoUtilizador();
        return tipo != null && TipoUtilizador.DESIGNACAO_ADULTO.equalsIgnoreCase(tipo.getDesignacao());
    }

    private Sessao exigirSessaoAdulta() {
        Sessao sessao = exigirSessao();
        if (!sessaoAdulta(sessao)) {
            throw new SecurityException("As propostas de orçamento estão disponíveis apenas para adultos.");
        }
        return sessao;
    }

    private boolean abertoParaResposta(OrcamentoAnual plano) {
        return plano.getAgregado().isAtivo() && plano.isAtivo() && plano.isConfirmado() && !plano.isFechado();
    }

    /** Permite ao próprio convidado ler as linhas antes de aceitar ou recusar a proposta confirmada. */
    public List<LinhaOrcamento> consultarPropostaPendente(Long membroId, Long orcamentoId) {
        Sessao sessao = exigirSessaoAdulta();
        return DatabaseConnection.inTransaction(() -> {
            OrcamentoAnual orcamento = procurarOrcamento(orcamentoId);
            Membro membro = exigirMembroDaSessao(membroId, sessao);
            exigirRespostaPossivel(membro, orcamento);
            return new LinhaOrcamentoDaoImpl().listarPorOrcamento(orcamentoId);
        });
    }

    private Sessao exigirSessao() {
        if (autenticacao == null) {
            throw new IllegalStateException("Usa o serviço de propostas ligado ao MySQL.");
        }
        Sessao sessao = autenticacao.obterSessaoAtiva()
                .orElseThrow(() -> new SecurityException("Inicia sessão para aceder à proposta."));
        if (sessao.getUtilizador().getId() == null) {
            throw new SecurityException("É necessária uma conta guardada.");
        }
        return sessao;
    }

    private OrcamentoAnual procurarOrcamento(Long id) {
        return orcamentoDao.procurarPorId(Objects.requireNonNull(id, "Indica o orçamento."))
                .orElseThrow(() -> new IllegalArgumentException("O orçamento não existe."));
    }

    private static void bloquearAgregado(Long agregadoId) {
        new AgregadoDaoImpl().procurarParaAlterar(agregadoId).filter(agregado -> agregado.isAtivo())
                .orElseThrow(() -> new IllegalArgumentException("O agregado está indisponível."));
    }

    private Membro exigirMembroDaSessao(Long id, Sessao sessao) {
        Membro membro = membroDao.procurarPorId(Objects.requireNonNull(id, "Indica a participação."))
                .orElseThrow(() -> new IllegalArgumentException("A participação não existe."));
        if (!sessao.getUtilizador().getId().equals(membro.getUtilizador().getId())
                || !membro.getUtilizador().podeManterSessao()) {
            throw new SecurityException("Só o próprio membro pode consultar ou responder à proposta.");
        }
        return membro;
    }

    private static Rubrica exigirRubricaGuardada(RubricaDaoImpl dao, Long id) {
        return dao.procurarPorId(Objects.requireNonNull(id, "Indica a categoria."))
                .orElseThrow(() -> new IllegalArgumentException("A categoria não existe."));
    }

    // ================================================================== UC12 · gerar a proposta

    /**
     * Opção 1: copia as linhas do orçamento do ano anterior (mesmos valores anuais).
     * Ficam de fora as rubricas desativadas (RN-12) e as que o orçamento novo já tem.
     */
    public List<LinhaOrcamento> gerarPeloAnoAnterior(OrcamentoAnual orcamento, List<LinhaOrcamento> linhasExistentes,
            List<LinhaOrcamento> linhasAnoAnterior) {
        exigirEmPreparacao(orcamento, linhasExistentes);
        if (linhasAnoAnterior == null || linhasAnoAnterior.isEmpty()) {
            throw new IllegalArgumentException("Não existe orçamento do ano anterior para usar como base.");
        }
        List<LinhaOrcamento> proposta = new ArrayList<>();
        for (LinhaOrcamento antiga : linhasAnoAnterior) {
            OrcamentoAnual anterior = antiga.getOrcamentoAnual();
            if (anterior.getAno() != orcamento.getAno() - 1 || !mesmo(anterior.getAgregado(), orcamento.getAgregado())) {
                throw new IllegalArgumentException("As linhas indicadas não são do ano anterior deste agregado.");
            }
            Rubrica rubrica = antiga.getRubrica();
            if (rubrica.isAtivo() && procurarLinha(linhasExistentes, rubrica) == null
                    && procurarLinha(proposta, rubrica) == null) {
                proposta.add(new LinhaOrcamento(orcamento, rubrica, antiga.getValorPrevisto(),
                        antiga.getPercentagemRendimento()));
            }
        }
        if (proposta.isEmpty()) {
            throw new IllegalArgumentException("Não há linhas do ano anterior que possam ser copiadas.");
        }
        return proposta;
    }

    /**
     * Opção 2: distribui uma percentagem do rendimento em <b>partes iguais</b> pelas rubricas de
     * gasto escolhidas. As percentagens são repartidas primeiro; os valores monetários
     * são calculados a partir das percentagens acumuladas, com arredondamento a cêntimos.
     *
     * <p>Exemplo: rendimento 18 000 €, distribuir 80% por 3 rubricas:
     * 26,67% → 4 800,60 €, 26,67% → 4 800,60 € e 26,66% → 4 798,80 €.
     * Assim, cada valor corresponde à percentagem guardada e os totais fecham.</p>
     */
    public List<LinhaOrcamento> gerarEmPartesIguais(OrcamentoAnual orcamento, List<LinhaOrcamento> linhasExistentes,
            BigDecimal percentagemADistribuir, List<Rubrica> rubricas) {
        exigirEmPreparacao(orcamento, linhasExistentes);
        BigDecimal rendimento = exigirRendimento(linhasExistentes);
        BigDecimal percentagem = validarPercentagem(percentagemADistribuir, "A percentagem a distribuir");
        if (rubricas == null || rubricas.isEmpty()) {
            throw new IllegalArgumentException("Escolhe pelo menos uma categoria de gasto.");
        }
        List<Rubrica> verificadas = new ArrayList<>();
        for (Rubrica rubrica : rubricas) {
            exigirRubricaNova(rubrica, linhasExistentes, verificadas);
            verificadas.add(rubrica);
        }

        int quantidadeRubricas = verificadas.size();

        // A percentagem é a base da distribuição. Os valores são calculados a partir
        // das percentagens acumuladas, evitando divergências entre os dois campos.
        List<BigDecimal> percentagens = repartirEmPartesIguais(percentagem, quantidadeRubricas);
        BigDecimal percentagemAcumulada = BigDecimal.ZERO;
        BigDecimal valorAtribuido = BigDecimal.ZERO;

        List<LinhaOrcamento> proposta = new ArrayList<>();
        for (int i = 0; i < quantidadeRubricas; i++) {
            BigDecimal percentagemDaRubrica = percentagens.get(i);
            percentagemAcumulada = percentagemAcumulada.add(percentagemDaRubrica);

            BigDecimal novoTotal = rendimento.multiply(percentagemAcumulada)
                    .divide(CEM, CASAS, RoundingMode.HALF_UP);
            BigDecimal valorLinha = novoTotal.subtract(valorAtribuido);

            proposta.add(new LinhaOrcamento(orcamento, verificadas.get(i), valorLinha, percentagemDaRubrica));
            valorAtribuido = novoTotal;
        }
        return proposta;
    }

    /**
     * Opção 3 (relatório, UC12): o Gestor indica a percentagem de cada rubrica. A soma não pode
     * passar a percentagem a distribuir. Usar um {@code LinkedHashMap} para manter a ordem.
     *
     * <percentagemDaRubrica>Exemplo: rendimento 18 000 €, distribuir 80%: Habitação 30% → 5 400 €, Supermercado 20% →
     * 3 600 €, Lazer 30% → 5 400 €. Os outros 20% ficam para poupança.</percentagemDaRubrica>
     */
    public List<LinhaOrcamento> gerarPorRubrica(OrcamentoAnual orcamento, List<LinhaOrcamento> linhasExistentes,
            BigDecimal percentagemADistribuir, Map<Rubrica, BigDecimal> percentagens) {
        exigirEmPreparacao(orcamento, linhasExistentes);
        BigDecimal rendimento = exigirRendimento(linhasExistentes);
        BigDecimal aDistribuir = validarPercentagem(percentagemADistribuir, "A percentagem a distribuir");
        if (percentagens == null || percentagens.isEmpty()) {
            throw new IllegalArgumentException("Escolhe pelo menos uma categoria de gasto.");
        }

        // 1.º ciclo: só verifica. Se houver um erro, nada é criado.
        List<Rubrica> verificadas = new ArrayList<>();
        BigDecimal soma = BigDecimal.ZERO;
        for (Map.Entry<Rubrica, BigDecimal> entrada : percentagens.entrySet()) {
            Rubrica rubrica = entrada.getKey();
            exigirRubricaNova(rubrica, linhasExistentes, verificadas);
            verificadas.add(rubrica);
            soma = soma.add(validarPercentagem(entrada.getValue(), "A percentagem de \"" + rubrica.getNome() + "\""));
        }
        if (soma.compareTo(aDistribuir) > 0) {
            throw new IllegalArgumentException("A soma das percentagens (" + soma.toPlainString()
                    + "%) passa a percentagem a distribuir (" + aDistribuir.toPlainString() + "%).");
        }

        // 2.º ciclo: cria. Arredonda o total acumulado, para cada cêntimo ser dado uma só vez.
        BigDecimal exatoAcumulado = BigDecimal.ZERO;
        BigDecimal atribuido = BigDecimal.ZERO;
        List<LinhaOrcamento> proposta = new ArrayList<>();
        for (Map.Entry<Rubrica, BigDecimal> entrada : percentagens.entrySet()) {
            BigDecimal percentagemDaRubrica = paraDuasCasas(entrada.getValue(), "A percentagem");
            exatoAcumulado = exatoAcumulado.add(rendimento.multiply(percentagemDaRubrica).divide(CEM));
            BigDecimal novoTotal = exatoAcumulado.setScale(CASAS, RoundingMode.HALF_UP);
            proposta.add(new LinhaOrcamento(orcamento, entrada.getKey(), novoTotal.subtract(atribuido), percentagemDaRubrica));
            atribuido = novoTotal;
        }
        return proposta;
    }

    // ================================================================== UC09 · aceitar

    /**
     * O membro pendente aceita o orçamento confirmado: a participação passa a <b>Ativa</b>
     * (RF-ORC-05). Transição permitida: Pendente → Ativa.
     *
     * @param ativa o estado "Ativa" do catálogo {@code estado_participacao}
     */
    public void aceitarProposta(Membro membro, OrcamentoAnual orcamento, EstadoParticipacao ativa) {
        responder(membro, orcamento, ativa, EstadoParticipacao.DESIGNACAO_ATIVA);
    }

    // ================================================================== UC11 · recusar a proposta

    /**
     * O membro pendente recusa o orçamento confirmado: a participação passa a <b>Rejeitada</b>
     * (Pendente → Rejeitada). Não é uma saída do agregado: não usa o estado "Saiu" nem regista
     * data de saída. O Gestor deve ser avisado (a notificação é do D11).
     *
     * <p>"Rejeitada" é a designação já usada por {@link EstadoProposta#REJEITADA}; tem de existir
     * no catálogo {@code estado_participacao}, como consta no dump da base atual.</p>
     *
     * @param rejeitada o estado "Rejeitada" do catálogo {@code estado_participacao}
     */
    public void recusarProposta(Membro membro, OrcamentoAnual orcamento, EstadoParticipacao rejeitada) {
        responder(membro, orcamento, rejeitada, EstadoProposta.REJEITADA.getEstadoParticipacao());
    }

    private void responder(Membro membro, OrcamentoAnual orcamento, EstadoParticipacao estado, String designacao) {
        if (membroDao == null) {
            exigirRespostaPossivel(membro, orcamento);
            exigirEstado(estado, designacao);
            membro.setEstadoParticipacao(estado);
            return;
        }

        if (membro == null || membro.getId() == null || orcamento == null || orcamento.getId() == null) {
            throw new IllegalArgumentException("Indica o membro e o orçamento guardados.");
        }
        Sessao sessao = exigirSessaoAdulta();
        Long agregadoId = procurarOrcamento(orcamento.getId()).getAgregado().getId();
        DatabaseConnection.inTransaction(() -> {
            bloquearAgregado(agregadoId);
            OrcamentoAnual confirmado = orcamentoDao.procurarParaAlterar(orcamento.getId())
                    .orElseThrow(() -> new IllegalArgumentException("O orçamento não existe."));
            Membro guardado = exigirMembroDaSessao(membro.getId(), sessao);
            exigirRespostaPossivel(guardado, confirmado);
            EstadoParticipacao novo = estadoDao.procurarPorDesignacao(designacao)
                    .orElseThrow(() -> new DaoException("Falta o estado de participação " + designacao + "."));
            if (!membroDao.responderProposta(guardado.getId(), novo.getId())) {
                throw new IllegalStateException("A participação deixou de estar pendente.");
            }
            avisarGestores(confirmado, guardado, EstadoParticipacao.DESIGNACAO_ATIVA.equals(designacao)
                    ? "aceitou a proposta." : "recusou a proposta.");
            return null;
        });
    }

    // ================================================================== regras partilhadas

    /** Consultar e responder exigem um convite adulto aceite e um plano confirmado e aberto. */
    private void exigirRespostaPossivel(Membro membro, OrcamentoAnual orcamento) {
        if (membro == null || orcamento == null) {
            throw new IllegalArgumentException("O membro e o orçamento são obrigatórios.");
        }
        if (!membro.isAdultoNoAgregado()) {
            throw new SecurityException("As propostas de orçamento estão disponíveis apenas para adultos.");
        }
        if (!mesmo(membro.getAgregado(), orcamento.getAgregado())) {
            throw new IllegalArgumentException("O orçamento não é do agregado deste membro.");
        }
        if (!abertoParaResposta(orcamento)) {
            throw new IllegalStateException("Só se responde a um orçamento confirmado, ativo e ainda aberto.");
        }
        if (!membro.aguardaPropostaOrcamento()) {
            throw new IllegalStateException("Só pode responder quem já aceitou o convite e ainda aguarda o orçamento.");
        }
    }

    private static void exigirEstado(EstadoParticipacao estado, String designacao) {
        if (estado == null || !designacao.equalsIgnoreCase(estado.getDesignacao())) {
            throw new IllegalArgumentException("Indique o estado \"" + designacao + "\" do catálogo.");
        }
    }

    /** A proposta só se gera com o orçamento em preparação (por confirmar, ativo e aberto). */
    private static void exigirEmPreparacao(OrcamentoAnual orcamento, List<LinhaOrcamento> linhas) {
        if (orcamento == null) {
            throw new IllegalArgumentException("O orçamento é obrigatório.");
        }
        if (orcamento.isConfirmado() || !orcamento.isEditavel()) {
            throw new IllegalStateException("A proposta só pode ser gerada com o orçamento em preparação.");
        }
        exigirLinhasDoOrcamento(orcamento, linhas);
    }

    private static void exigirLinhasDoOrcamento(OrcamentoAnual orcamento, List<LinhaOrcamento> linhas) {
        if (linhas == null) {
            throw new IllegalArgumentException("Indique as linhas do orçamento (pode ser uma lista vazia).");
        }
        for (LinhaOrcamento linha : linhas) {
            if (!mesmo(linha.getOrcamentoAnual(), orcamento)) {
                throw new IllegalArgumentException("Há linhas que não pertencem a este orçamento.");
            }
        }
    }

    /** Soma dos rendimentos previstos (valores anuais). Dá erro se ainda não houver nenhum. */
    private static BigDecimal exigirRendimento(List<LinhaOrcamento> linhas) {
        BigDecimal total = BigDecimal.ZERO.setScale(CASAS);
        for (LinhaOrcamento linha : linhas) {
            if (isRendimento(linha.getRubrica())) {
                total = total.add(linha.getValorPrevisto());
            }
        }
        if (total.signum() <= 0) {
            throw new IllegalArgumentException("Indica primeiro os rendimentos orçamentados.");
        }
        return total;
    }

    /** Rubrica de gasto, ativa, que ainda não está no orçamento nem foi repetida no pedido. */
    private static void exigirRubricaNova(Rubrica rubrica, List<LinhaOrcamento> linhas, List<Rubrica> jaEscolhidas) {
        if (rubrica == null) {
            throw new IllegalArgumentException("A categoria é obrigatória.");
        }
        if (isRendimento(rubrica)) {
            throw new IllegalArgumentException("A categoria \"" + rubrica.getNome() + "\" não é de gasto.");
        }
        if (!rubrica.isAtivo()) {
            throw new IllegalArgumentException("A categoria \"" + rubrica.getNome() + "\" está desativada.");
        }
        if (procurarLinha(linhas, rubrica) != null) {
            throw new IllegalArgumentException("A categoria \"" + rubrica.getNome() + "\" já tem linha neste orçamento.");
        }
        for (Rubrica rubricaDaLista : jaEscolhidas) {
            if (mesmo(rubricaDaLista, rubrica)) {
                throw new IllegalArgumentException("A categoria \"" + rubrica.getNome() + "\" foi escolhida duas vezes.");
            }
        }
    }

    /**
     * Divide um total (com 2 casas) em partes iguais. O que sobra (0,01 de cada vez) vai para as
     * primeiras partes, para a soma dar exatamente o total. Ex.: 100 por 3 → 33,34 + 33,33 + 33,33.
     */
    private static List<BigDecimal> repartirEmPartesIguais(BigDecimal total, int partes) {
        BigDecimal numeroDePartes = BigDecimal.valueOf(partes);
        BigDecimal base = total.divide(numeroDePartes, CASAS, RoundingMode.DOWN);
        int sobra = total.subtract(base.multiply(numeroDePartes)).movePointRight(CASAS).intValueExact();
        List<BigDecimal> resultado = new ArrayList<>();
        for (int i = 0; i < partes; i++) {
            resultado.add(i < sobra ? base.add(new BigDecimal("0.01")) : base);
        }
        return resultado;
    }

    /** Percentagem maior que 0, no máximo 100, com até 2 casas decimais (DECIMAL(5,2) no SQL). */
    private static BigDecimal validarPercentagem(BigDecimal percentagem, String campo) {
        if (percentagem == null) {
            throw new IllegalArgumentException(campo + " é obrigatória.");
        }
        BigDecimal percentagemValidada = paraDuasCasas(percentagem, campo);
        if (percentagemValidada.signum() <= 0 || percentagemValidada.compareTo(CEM) > 0) {
            throw new IllegalArgumentException(campo + " deve ser maior que 0 e no máximo 100.");
        }
        return percentagemValidada;
    }

    /** Aceita 10, 10.5 ou 10.50, mas recusa 10.505. */
    private static BigDecimal paraDuasCasas(BigDecimal valor, String campo) {
        try {
            return valor.setScale(CASAS, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(campo + " só pode ter 2 casas decimais.", e);
        }
    }

    private static LinhaOrcamento procurarLinha(List<LinhaOrcamento> linhas, Rubrica rubrica) {
        for (LinhaOrcamento linha : linhas) {
            if (mesmo(linha.getRubrica(), rubrica)) {
                return linha;
            }
        }
        return null;
    }

    private static boolean isRendimento(Rubrica rubrica) {
        return rubrica.getTipoRubrica() != null
                && TipoRubrica.RENDIMENTO.equalsIgnoreCase(rubrica.getTipoRubrica().getDesignacao());
    }

    /** Mesmo objeto, ou ambos gravados com o mesmo id (equals do model). */
    private static boolean mesmo(Object a, Object b) {
        return a == b || (a != null && a.equals(b));
    }
}
