package com.gestaofinanceira.controller.gerirobjetivospoupanca;

import com.gestaofinanceira.controller.gerirobjetivospoupanca.FonteParticipacoes.Participacao;
import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.agregado.AgregadoDaoImpl;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.objetivopoupanca.ObjetivoPoupancaDao;
import com.gestaofinanceira.dao.objetivopoupanca.ObjetivoPoupancaDaoImpl;
import com.gestaofinanceira.dao.orcamento.OrcamentoAnualDao;
import com.gestaofinanceira.dao.orcamento.OrcamentoAnualDaoImpl;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.objetivopoupanca.ObjetivoPoupanca;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.Sessao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Serviço para Objetivos de Poupança (D22 / PK5).
 *
 * <ul>
 *   <li><b>Papel:</b> criar, editar e desativar objetivos é exclusivo do Gestor do agregado
 *       (UC36 e as extensões UC37/UC38). Membros comuns só consultam.</li>
 *   <li><b>Validação antes de mutar:</b> cada alteração constrói primeiro um objeto
 *       candidato completo (o construtor do modelo valida tudo); só depois substitui o
 *       armazenado. Uma edição rejeitada não deixa campos parcialmente alterados.</li>
 *   <li><b>Isolamento:</b> o serviço guarda cópias próprias e devolve sempre cópias novas.
 *       Quem recebe um objetivo, orçamento ou agregado não consegue alterar o estado interno;
 *       todas as alterações passam pelos métodos deste serviço, identificadas pelo id.</li>
 *   <li><b>Identidade:</b> cada operação recebe a {@link Sessao} do login acordado (PK1, PR #44).
 *       A sessão só é aceite se for a sessão ativa do {@link AuthService} nesse momento; o utilizador
 *       vem dela, nunca de um {@code Utilizador} passado pelo ecrã.</li>
 *   <li><b>Autorização atual:</b> o papel e a participação são confirmados na {@link FonteParticipacoes}
 *       em <b>cada</b> operação, e não numa cópia tirada na construção. Se alguém deixar de ser Gestor,
 *       sair do agregado ou o agregado for desativado, a operação seguinte já usa o estado novo.
 *       A fonte só devolve valores imutáveis, por isso não há referências que possam ser alteradas.</li>
 * </ul>
 *
 * Pode trabalhar sobre DAOs ou sobre as listas fornecidas pelos construtores existentes.
 */
public class ObjetivosPoupancaService {

    /** Limite de DECIMAL(12,2) na coluna valor_alvo. */
    public static final BigDecimal VALOR_MAXIMO = new BigDecimal("9999999999.99");
    private static final int CASAS_DECIMAIS = 2;
    private static final int DESCRICAO_MAX = 255;

    private static final String SESSAO_INVALIDA = "Sessao invalida ou terminada: inicia sessao para ";

    /**
     * Contrato para obter os dados de arranque (ex.: repositorio/BD) sem permitir
     * associacoes arbitrarias a partir de chamadores externos.
     */
    public interface FonteDadosObjetivos {
        List<OrcamentoAnual> listarOrcamentos();
        List<ObjetivoPoupanca> listarObjetivos();
    }

    /** Devolve a sessão ativa do login; na aplicação é sempre {@code AuthService::obterSessaoAtiva}. */
    private final Supplier<Optional<Sessao>> sessaoAtiva;
    /** Fonte de confiança das participações, consultada em cada operação. */
    private final FonteParticipacoes fonteParticipacoes;
    /** Cópias próprias: alterar o original fora do serviço não afeta o estado interno. */
    private final List<OrcamentoAnual> orcamentos = new ArrayList<>();
    private final List<ObjetivoPoupanca> objetivos = new ArrayList<>();
    private final AtomicLong proximoIdObjetivo;
    private final OrcamentoAnualDao orcamentoDao;
    private final ObjetivoPoupancaDao objetivoDao;

    /** Usa os orçamentos, objetivos e participações guardados no MySQL. */
    public ObjetivosPoupancaService(AuthService autenticacao) {
        this(autenticacao, FonteParticipacoes.doMembroDao(new MembroDaoImpl()),
                new OrcamentoAnualDaoImpl(), new ObjetivoPoupancaDaoImpl());
    }

    public ObjetivosPoupancaService(AuthService autenticacao, FonteParticipacoes fonteParticipacoes,
                                    OrcamentoAnualDao orcamentoDao, ObjetivoPoupancaDao objetivoDao) {
        this.sessaoAtiva = Objects.requireNonNull(autenticacao, "Indica a autenticação.")::obterSessaoAtiva;
        this.fonteParticipacoes = Objects.requireNonNull(fonteParticipacoes, "Indica a fonte de participações.");
        this.orcamentoDao = Objects.requireNonNull(orcamentoDao, "Indica o DAO dos orçamentos.");
        this.objetivoDao = Objects.requireNonNull(objetivoDao, "Indica o DAO dos objetivos.");
        this.proximoIdObjetivo = null;
    }

    /**
     * @param autenticacao       o {@code AuthService} do login (PK1), a mesma instância do ecrã de login
     * @param fonteParticipacoes participações atuais
     */
    public ObjetivosPoupancaService(
            AuthService autenticacao,
            FonteParticipacoes fonteParticipacoes,
            List<OrcamentoAnual> orcamentos,
            List<ObjetivoPoupanca> objetivos
    ) {
        this(Objects.requireNonNull(autenticacao, "O servico de autenticacao e obrigatorio.")::obterSessaoAtiva,
                fonteParticipacoes, orcamentos, objetivos);
    }

    public ObjetivosPoupancaService(
            AuthService autenticacao,
            FonteParticipacoes fonteParticipacoes,
            FonteDadosObjetivos fonteDados
    ) {
        this(autenticacao, fonteParticipacoes,
                Objects.requireNonNull(fonteDados, "A fonte de dados e obrigatoria.").listarOrcamentos(),
                fonteDados.listarObjetivos());
    }

    /**
     * Só para testes do pacote: permite indicar a fonte da sessão ativa. Fica visível apenas dentro do
     * pacote, por isso o ecrã e os outros serviços só conseguem usar os construtores com o {@code AuthService}.
     */
    ObjetivosPoupancaService(
            Supplier<Optional<Sessao>> sessaoAtiva,
            FonteParticipacoes fonteParticipacoes,
            List<OrcamentoAnual> orcamentos,
            List<ObjetivoPoupanca> objetivos
    ) {
        this.sessaoAtiva = Objects.requireNonNull(sessaoAtiva, "A fonte da sessao ativa e obrigatoria.");
        this.fonteParticipacoes = Objects.requireNonNull(fonteParticipacoes, "A fonte de participacoes e obrigatoria.");
        this.orcamentoDao = null;
        this.objetivoDao = null;
        Objects.requireNonNull(orcamentos, "A lista de orcamentos e obrigatoria.");
        Objects.requireNonNull(objetivos, "A lista de objetivos e obrigatoria.");

        Set<Long> idsOrcamentos = new HashSet<>();
        for (OrcamentoAnual orcamento : orcamentos) {
            OrcamentoAnual copia = copiarOrcamento(Objects.requireNonNull(orcamento, "Orcamento nulo na lista."));
            if (!idsOrcamentos.add(copia.getId())) {
                throw new IllegalArgumentException("Existem orcamentos com o mesmo identificador: " + copia.getId() + ".");
            }
            this.orcamentos.add(copia);
        }

        long maiorId = 0;
        for (ObjetivoPoupanca objetivo : objetivos) {
            Objects.requireNonNull(objetivo, "Objetivo nulo na lista.");
            if (objetivo.getId() != null) {
                maiorId = Math.max(maiorId, objetivo.getId());
            }
        }
        this.proximoIdObjetivo = new AtomicLong(maiorId + 1);

        Set<Long> idsObjetivos = new HashSet<>();
        for (ObjetivoPoupanca objetivoDaLista : objetivos) {
            Long id = objetivoDaLista.getId() != null ? objetivoDaLista.getId() : proximoIdObjetivo.getAndIncrement();
            if (!idsObjetivos.add(id)) {
                throw new IllegalArgumentException("Existem objetivos com o mesmo identificador: " + id + ".");
            }
            exigirOrcamentoExistente(objetivoDaLista.getOrcamentoAnual());
            this.objetivos.add(copiarObjetivo(objetivoDaLista, id));
        }
    }

    // ------------------------------------------------------------------ leitura (cópias)

    private <T> T ler(Supplier<T> consulta) {
        if (orcamentoDao == null) return consulta.get();
        return DatabaseConnection.inTransaction(consulta::get);
    }

    public synchronized List<OrcamentoAnual> listarOrcamentosAcessiveis(Sessao sessao) {
        return ler(() -> {
            List<Participacao> atuais = participacoesAtuais(sessao, "consultar orcamentos anuais");

            List<OrcamentoAnual> resultado = new ArrayList<>();
            for (OrcamentoAnual orcamento : lerOrcamentos(atuais)) {
                if (orcamento.isAtivo()
                        && orcamento.isEditavel()
                        && orcamento.getAgregado().isAtivo()
                        && participacaoNoAgregado(atuais, orcamento.getAgregado().getId()) != null) {
                    resultado.add(copiarOrcamento(orcamento));
                }
            }
            return List.copyOf(resultado);
        });
    }

    public synchronized List<ObjetivoPoupanca> listarObjetivos(
            Sessao sessao,
            Long agregadoFiltroId,
            boolean incluirInativos
    ) {
        return ler(() -> {
            List<Participacao> atuais = participacoesAtuais(sessao, "consultar objetivos de poupanca");
            if (agregadoFiltroId != null && participacaoNoAgregado(atuais, agregadoFiltroId) == null) {
                throw new SecurityException("Acesso negado: o utilizador nao tem participacao ativa no agregado "
                        + agregadoFiltroId + " ao consultar objetivos de poupanca.");
            }

            List<ObjetivoPoupanca> resultado = new ArrayList<>();
            for (ObjetivoPoupanca objetivo : lerObjetivos(atuais, agregadoFiltroId, incluirInativos)) {
                OrcamentoAnual orcamento = objetivoDao == null
                        ? exigirOrcamentoExistente(objetivo.getOrcamentoAnual()) : objetivo.getOrcamentoAnual();
                if (!orcamento.isAtivo()) {
                    continue;
                }
                Agregado agregado = orcamento.getAgregado();
                if (!agregado.isAtivo() || participacaoNoAgregado(atuais, agregado.getId()) == null) {
                    continue;
                }
                if (agregadoFiltroId != null && !agregadoFiltroId.equals(agregado.getId())) {
                    continue;
                }
                if (!incluirInativos && !objetivo.isAtivo()) {
                    continue;
                }
                resultado.add(copiarObjetivo(objetivo, objetivo.getId()));
            }
            return List.copyOf(resultado);
        });
    }

    // ------------------------------------------------------------------ escrita (só Gestor)

    /**
     * Cria um objetivo (UC36). Só o Gestor do agregado do orçamento pode criar.
     * Devolve uma cópia; o estado interno só muda aqui, depois de tudo validado.
     */
    public synchronized ObjetivoPoupanca criar(
            Sessao sessao,
            OrcamentoAnual orcamento,
            String descricao,
            BigDecimal valorAlvo,
            LocalDate prazo
    ) {
        if (orcamentoDao == null) {
            return criarInterno(sessao, orcamento, descricao, valorAlvo, prazo);
        }
        validarSessao(sessao, "criar objetivos de poupanca");
        OrcamentoAnual guardado = exigirOrcamentoExistente(orcamento);
        return gravarComBloqueios(List.of(guardado), () -> criarInterno(sessao, guardado, descricao, valorAlvo, prazo));
    }

    private ObjetivoPoupanca criarInterno(Sessao sessao, OrcamentoAnual orcamento, String descricao,
                                          BigDecimal valorAlvo, LocalDate prazo) {
        List<Participacao> atuais = participacoesAtuais(sessao, "criar objetivos de poupanca");
        OrcamentoAnual orcamentoInterno = exigirOrcamentoValido(orcamento);
        exigirGestor(atuais, orcamentoInterno.getAgregado(), "criar objetivos de poupanca");

        String descricaoLimpa = validarDescricao(descricao);
        BigDecimal valorValidado = validarValorAlvo(valorAlvo);
        LocalDate prazoValidado = validarPrazo(prazo);

        ObjetivoPoupanca candidato = new ObjetivoPoupanca(
                objetivoDao == null ? proximoIdObjetivo.getAndIncrement() : null,
                orcamentoInterno,
                descricaoLimpa,
                valorValidado,
                prazoValidado,
                true
        );
        if (objetivoDao == null) {
            objetivos.add(candidato);
        } else {
            candidato = objetivoDao.inserir(candidato);
        }
        return copiarObjetivo(candidato, candidato.getId());
    }

    /**
     * Edita um objetivo (UC37). Só o Gestor pode editar; se mudar de orçamento, tem de ser
     * Gestor também do agregado de destino. Tudo é validado e construído antes de alterar
     * o armazenado, por isso uma edição rejeitada não deixa nada parcialmente alterado.
     */
    public synchronized void editar(
            Sessao sessao,
            ObjetivoPoupanca objetivo,
            OrcamentoAnual novoOrcamento,
            String novaDescricao,
            BigDecimal novoValorAlvo,
            LocalDate novoPrazo
    ) {
        String acao = "editar objetivos de poupanca";
        validarSessao(sessao, acao);
        if (orcamentoDao == null) {
            editarInterno(sessao, exigirObjetivoExistente(objetivo), novoOrcamento, novaDescricao, novoValorAlvo, novoPrazo);
            return;
        }
        OrcamentoAnual destino = exigirOrcamentoExistente(novoOrcamento);
        alterarObjetivoGuardado(objetivo, List.of(destino), atual ->
                editarInterno(sessao, atual, destino, novaDescricao, novoValorAlvo, novoPrazo));
    }

    private void editarInterno(Sessao sessao, ObjetivoPoupanca atual, OrcamentoAnual novoOrcamento,
                               String novaDescricao, BigDecimal novoValorAlvo, LocalDate novoPrazo) {
        List<Participacao> atuais = participacoesAtuais(sessao, "editar objetivos de poupanca");
        OrcamentoAnual orcamentoAtual = exigirOrcamentoValido(atual.getOrcamentoAnual());
        exigirGestor(atuais, orcamentoAtual.getAgregado(), "editar objetivos de poupanca");

        OrcamentoAnual orcamentoDestino = exigirOrcamentoValido(novoOrcamento);
        if (!mesmoAgregado(orcamentoDestino.getAgregado(), orcamentoAtual.getAgregado())) {
            exigirGestor(atuais, orcamentoDestino.getAgregado(), "mover objetivos para outro agregado");
        }

        String descricaoLimpa = validarDescricao(novaDescricao);
        BigDecimal valorValidado = validarValorAlvo(novoValorAlvo);
        LocalDate prazoValidado = validarPrazo(novoPrazo);

        ObjetivoPoupanca candidato = new ObjetivoPoupanca(
                atual.getId(),
                orcamentoDestino,
                descricaoLimpa,
                valorValidado,
                prazoValidado,
                atual.isAtivo()
        );
        guardarAlteracao(candidato);
    }

    /** Ativa/desativa um objetivo (UC38). Só o Gestor. */
    public synchronized void alternarAtivo(Sessao sessao, ObjetivoPoupanca objetivo) {
        String acao = "alterar o estado de objetivos de poupanca";
        validarSessao(sessao, acao);
        if (orcamentoDao == null) {
            alternarAtivoInterno(sessao, exigirObjetivoExistente(objetivo));
            return;
        }
        alterarObjetivoGuardado(objetivo, List.of(), atual -> alternarAtivoInterno(sessao, atual));
    }

    private void alternarAtivoInterno(Sessao sessao, ObjetivoPoupanca atual) {
        List<Participacao> atuais = participacoesAtuais(sessao, "alterar o estado de objetivos de poupanca");
        OrcamentoAnual orcamento = exigirOrcamentoValido(atual.getOrcamentoAnual());
        exigirGestor(atuais, orcamento.getAgregado(), "alterar o estado de objetivos de poupanca");

        ObjetivoPoupanca candidato = new ObjetivoPoupanca(
                atual.getId(),
                orcamento,
                atual.getDescricao(),
                atual.getValorAlvo(),
                atual.getPrazo(),
                !atual.isAtivo()
        );
        guardarAlteracao(candidato);
    }

    private void alterarObjetivoGuardado(ObjetivoPoupanca objetivo, List<OrcamentoAnual> destinos,
                                        Consumer<ObjetivoPoupanca> gravar) {
        ObjetivoPoupanca anterior = exigirObjetivoExistente(objetivo);
        OrcamentoAnual origem = anterior.getOrcamentoAnual();
        List<OrcamentoAnual> aBloquear = new ArrayList<>(destinos);
        aBloquear.add(origem);
        gravarComBloqueios(aBloquear, () -> {
            ObjetivoPoupanca atual = exigirObjetivoExistente(anterior);
            if (!origem.getId().equals(atual.getOrcamentoAnual().getId())) {
                throw new IllegalStateException("O objetivo mudou de orçamento. Atualiza a lista e tenta novamente.");
            }
            gravar.accept(atual);
            return null;
        });
    }

    /** Segue a ordem dos fechos e das edições de orçamento. */
    private <T> T gravarComBloqueios(List<OrcamentoAnual> planos, Supplier<T> gravar) {
        return DatabaseConnection.inTransaction(() -> {
            AgregadoDaoImpl agregadoDao = new AgregadoDaoImpl();
            // O TreeSet elimina repetições e mantém os identificadores por ordem crescente.
            // Assim, duas operações que precisam dos mesmos registos pedem os bloqueios pela mesma ordem.
            TreeSet<Long> idsAgregados = new TreeSet<>();
            for (OrcamentoAnual plano : planos) {
                idsAgregados.add(plano.getAgregado().getId());
            }
            for (Long id : idsAgregados) {
                agregadoDao.procurarParaAlterar(id)
                        .orElseThrow(() -> new IllegalStateException("O agregado deixou de existir."));
            }
            TreeSet<Long> idsOrcamentos = new TreeSet<>();
            for (OrcamentoAnual plano : planos) {
                idsOrcamentos.add(plano.getId());
            }
            for (Long id : idsOrcamentos) {
                orcamentoDao.procurarParaAlterar(id)
                        .orElseThrow(() -> new IllegalStateException("O orçamento deixou de existir."));
            }
            return gravar.get();
        });
    }

    /**
     * Valida que a sessão é a sessão ativa do login e que a conta dela está ativa, não bloqueada e
     * gravada (com id). Devolve o utilizador da sessão ativa.
     */
    public Utilizador validarSessao(Sessao sessao, String acao) {
        Objects.requireNonNull(acao, "A acao e obrigatoria.");
        Sessao ativa = sessaoAtiva.get().orElse(null);
        if (sessao == null || ativa == null || ativa != sessao || !ativa.isAtiva()) {
            throw new SecurityException(SESSAO_INVALIDA + acao + ".");
        }
        Utilizador utilizador = ativa.getUtilizador();
        if (utilizador == null || utilizador.getId() == null) {
            throw new SecurityException(SESSAO_INVALIDA + acao + ".");
        }
        if (!utilizador.isAtivo()) {
            throw new SecurityException("Utilizador inativo sem permissao para " + acao + ".");
        }
        if (utilizador.isBloqueado()) {
            throw new SecurityException("Utilizador bloqueado sem permissao para " + acao + ".");
        }
        if (orcamentoDao != null) {
            Utilizador guardado = new com.gestaofinanceira.dao.utilizador.UtilizadorDaoImpl()
                    .procurarPorId(utilizador.getId()).orElse(null);
            if (guardado == null || !guardado.podeManterSessao()) {
                throw new SecurityException(SESSAO_INVALIDA + acao + ".");
            }
            return guardado;
        }
        return utilizador;
    }

    // ------------------------------------------------------------------ autorização

    /**
     * Valida a sessão e lê na fonte de confiança as participações ativas atuais do utilizador.
     * É chamado uma vez no início de cada operação; nada fica guardado entre operações.
     */
    private List<Participacao> participacoesAtuais(Sessao sessao, String acao) {
        Long utilizadorId = validarSessao(sessao, acao).getId();
        List<Participacao> lidas = fonteParticipacoes.participacoesAtivasDe(utilizadorId);
        if (lidas == null) {
            throw new IllegalStateException("A fonte de participacoes nao devolveu dados.");
        }
        List<Participacao> doUtilizador = new ArrayList<>();
        for (Participacao participacao : lidas) {
            if (participacao != null && utilizadorId.equals(participacao.utilizadorId())) { // defesa: so as do proprio utilizador
                doUtilizador.add(participacao);
            }
        }
        return List.copyOf(doUtilizador);
    }

    /** Participação ativa num agregado ativo, ou {@code null}. */
    private static Participacao participacaoNoAgregado(List<Participacao> atuais, Long agregadoId) {
        for (Participacao participacao : atuais) {
            if (participacao.agregadoAtivo() && participacao.agregadoId().equals(agregadoId)) {
                return participacao;
            }
        }
        return null;
    }

    /** Gestor atual do agregado, segundo a fonte de confiança lida nesta operação. */
    private static void exigirGestor(List<Participacao> atuais, Agregado agregado, String acao) {
        Objects.requireNonNull(agregado, "O agregado e obrigatorio.");
        if (!agregado.isAtivo()) {
            throw new IllegalStateException("O agregado selecionado esta desativado.");
        }
        Participacao participacao = participacaoNoAgregado(atuais, agregado.getId());
        if (participacao == null || !participacao.gestor()) {
            throw new SecurityException("Acesso negado: apenas o Gestor do agregado pode " + acao + ".");
        }
    }

    // ------------------------------------------------------------------ resolução interna

    private List<OrcamentoAnual> lerOrcamentos(List<Participacao> participacoes) {
        if (orcamentoDao == null) {
            return orcamentos;
        }
        List<OrcamentoAnual> resultado = new ArrayList<>();
        Set<Long> agregadosLidos = new HashSet<>();
        for (Participacao participacao : participacoes) {
            if (participacao.agregadoAtivo() && agregadosLidos.add(participacao.agregadoId())) {
                resultado.addAll(orcamentoDao.listarPorAgregado(participacao.agregadoId()));
            }
        }
        return resultado;
    }

    private List<ObjetivoPoupanca> lerObjetivos(List<Participacao> participacoes, Long agregadoId,
                                                boolean incluirInativos) {
        if (objetivoDao == null) {
            return objetivos;
        }
        List<ObjetivoPoupanca> resultado = new ArrayList<>();
        for (OrcamentoAnual orcamento : lerOrcamentos(participacoes)) {
            if (orcamento.isAtivo() && (agregadoId == null || agregadoId.equals(orcamento.getAgregado().getId()))) {
                if (incluirInativos) {
                    resultado.addAll(objetivoDao.listarPorOrcamento(orcamento.getId()));
                } else {
                    resultado.addAll(objetivoDao.listarAtivosPorOrcamento(orcamento.getId()));
                }
            }
        }
        return resultado;
    }

    private ObjetivoPoupanca exigirObjetivoExistente(ObjetivoPoupanca objetivo) {
        if (objetivo == null || objetivo.getId() == null) {
            throw new IllegalArgumentException("Seleciona um objetivo na tabela.");
        }
        if (objetivoDao != null) {
            Optional<ObjetivoPoupanca> guardado = objetivoDao.procurarPorId(objetivo.getId());
            if (guardado.isPresent()) {
                return guardado.get();
            }
            throw new IllegalArgumentException("Este objetivo de poupança não existe.");
        }
        for (ObjetivoPoupanca guardado : objetivos) {
            if (guardado.getId().equals(objetivo.getId())) {
                return guardado;
            }
        }
        throw new IllegalArgumentException("Este objetivo de poupança não pertence a este serviço.");
    }

    private void guardarAlteracao(ObjetivoPoupanca candidato) {
        if (objetivoDao != null) {
            if (!objetivoDao.atualizar(candidato)) {
                throw new DaoException("O objetivo de poupança deixou de existir.");
            }
            return;
        }
        for (int i = 0; i < objetivos.size(); i++) {
            if (objetivos.get(i).getId().equals(candidato.getId())) {
                objetivos.set(i, candidato);
                return;
            }
        }
        throw new IllegalStateException("O objetivo de poupança deixou de existir neste serviço.");
    }

    /** Lê o orçamento na fonte de confiança pelo ID recebido. */
    private OrcamentoAnual exigirOrcamentoExistente(OrcamentoAnual orcamento) {
        if (orcamento == null || orcamento.getId() == null) {
            throw new IllegalArgumentException("Seleciona um orcamento anual valido.");
        }
        if (orcamentoDao != null) {
            Optional<OrcamentoAnual> guardado = orcamentoDao.procurarPorId(orcamento.getId());
            if (guardado.isPresent()) {
                return guardado.get();
            }
            throw new IllegalArgumentException("O orçamento anual indicado não existe na base de dados.");
        }
        for (OrcamentoAnual interno : orcamentos) {
            if (interno.getId().equals(orcamento.getId())) {
                return interno;
            }
        }
        throw new IllegalArgumentException("O orcamento anual indicado nao existe na fonte de dados.");
    }

    private OrcamentoAnual exigirOrcamentoValido(OrcamentoAnual orcamento) {
        OrcamentoAnual interno = exigirOrcamentoExistente(orcamento);
        if (!interno.isAtivo() || !interno.isEditavel()) {
            throw new IllegalStateException("O orcamento anual selecionado esta inativo ou fechado.");
        }
        if (!interno.getAgregado().isAtivo()) {
            throw new IllegalStateException("O agregado do orcamento anual selecionado esta desativado.");
        }
        return interno;
    }

    // ------------------------------------------------------------------ cópias defensivas

    private static OrcamentoAnual copiarOrcamento(OrcamentoAnual orcamento) {
        if (orcamento.getId() == null) {
            throw new IllegalArgumentException("Os orcamentos anuais tem de ter identificador.");
        }
        return new OrcamentoAnual(
                orcamento.getId(),
                copiarAgregado(orcamento.getAgregado()),
                orcamento.getAno(),
                orcamento.getDataConfirmacao(),
                orcamento.getDataFecho(),
                orcamento.isAtivo()
        );
    }

    private static Agregado copiarAgregado(Agregado agregado) {
        return new Agregado(agregado.getId(), agregado.getNome(), agregado.getDataCriacao(), agregado.isAtivo());
    }

    private static ObjetivoPoupanca copiarObjetivo(ObjetivoPoupanca objetivo, Long id) {
        return new ObjetivoPoupanca(
                id,
                copiarOrcamento(objetivo.getOrcamentoAnual()),
                objetivo.getDescricao(),
                objetivo.getValorAlvo(),
                objetivo.getPrazo(),
                objetivo.isAtivo()
        );
    }

    // ------------------------------------------------------------------ validação dos campos

    private static boolean mesmoAgregado(Agregado agregadoA, Agregado agregadoB) {
        return agregadoA == agregadoB || (agregadoA != null && agregadoA.equals(agregadoB));
    }

    private static String validarDescricao(String descricao) {
        if (descricao == null || descricao.isBlank()) {
            throw new IllegalArgumentException("A descricao do objetivo e obrigatoria.");
        }
        String limpa = descricao.trim();
        if (limpa.length() > DESCRICAO_MAX) {
            throw new IllegalArgumentException("A descricao nao pode ter mais de " + DESCRICAO_MAX + " caracteres.");
        }
        return limpa;
    }

    /** Positivo, no máximo 2 casas decimais e até DECIMAL(12,2). Recusa 1.001 em vez de arredondar. */
    private static BigDecimal validarValorAlvo(BigDecimal valor) {
        if (valor == null) {
            throw new IllegalArgumentException("O valor alvo e obrigatorio.");
        }
        BigDecimal normalizado;
        try {
            normalizado = valor.setScale(CASAS_DECIMAIS, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("O valor alvo so pode ter " + CASAS_DECIMAIS + " casas decimais.", e);
        }
        if (normalizado.signum() <= 0) {
            throw new IllegalArgumentException("O valor alvo tem de ser maior que zero.");
        }
        if (normalizado.compareTo(VALOR_MAXIMO) > 0) {
            throw new IllegalArgumentException("O valor alvo nao pode ser superior a " + VALOR_MAXIMO + ".");
        }
        return normalizado;
    }

    private static LocalDate validarPrazo(LocalDate prazo) {
        if (prazo == null) {
            throw new IllegalArgumentException("O prazo do objetivo e obrigatorio.");
        }
        return prazo;
    }
}