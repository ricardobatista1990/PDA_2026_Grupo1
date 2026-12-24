package com.gestaofinanceira.service;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.agregado.AgregadoDaoImpl;
import com.gestaofinanceira.dao.alertas.ConfiguracaoAlertasDaoImpl;
import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import com.gestaofinanceira.dao.convite.ConviteDaoImpl;
import com.gestaofinanceira.dao.convite.EstadoConviteDaoImpl;
import com.gestaofinanceira.dao.membro.EstadoParticipacaoDaoImpl;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.membro.TipoTrabalhadorDaoImpl;
import com.gestaofinanceira.dao.utilizador.UtilizadorDaoImpl;
import com.gestaofinanceira.model.ValidacaoId;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.model.convite.EstadoConvite;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.membro.TipoTrabalhador;
import com.gestaofinanceira.model.propostaorcamento.EstadoProposta;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Serviço de criação, consulta e gestão de agregados familiares/individuais e dos seus membros
 * (PK6 · UC42, UC45–46 da D05 e UC47–51 da D07).
 * <p>
 * Os percursos em memória e JDBC mantêm uma ligação explícita e única
 * ao {@link AuthService} (D01) como fonte das contas registadas e dos respetivos agregados individuais,
 * garantindo:
 * <ul>
 *   <li>que apenas utilizadores adultos ativos e não bloqueados podem criar ou gerir agregados;</li>
 *   <li>a criação atómica do {@link Agregado} e do respetivo {@link Membro} inicial com papel {@code Gestor}
 *       e estado {@code Ativa};</li>
 *   <li>a invariante de exatamente um gestor adulto ativo por agregado, com fonte de verdade única e
 *       proteção efetiva de todas as participações geridas ({@link MembroGerido}), partilhando a mesma
 *       instância com {@link AuthService} sem criar cópias divergentes;</li>
 *   <li>a validação explícita de que o gestor que cria um agregado tem conta registada no {@link AuthService}
 *       associado e possui o respetivo agregado individual ativo (RN-18);</li>
 *   <li>a exigência de identidade confiável (exclusivamente a instância canónica viva registada em {@link AuthService}
 *       ou em membros geridos no caso de {@code Crianca}), rejeitando cópias de leitura emitidas por este serviço
 *       bem como objetos {@link Utilizador} externos ou fabricados que apenas copiem o identificador;</li>
 *   <li>a sincronização automática e incremental com {@link AuthService}, sem estado {@code static} global,
 *       sem alterar a tabela {@code agregado} e sem criar vias paralelas que dupliquem o agregado individual;</li>
 *   <li>o respeito pela eliminação lógica ({@code ativo}) e filtragem apenas de participações ativas.</li>
 * </ul>
 */
public final class AgregadoService {

    private final AuthService authService;
    private final PapelAgregado papelGestor;
    private final EstadoParticipacao estadoAtivo;
    private final EstadoParticipacao estadoSaiu;
    private final EstadoParticipacao estadoRemovido;
    private final Clock relogio;

    private final List<Agregado> agregados;
    private final List<MembroGerido> membros;
    private final List<RegistoIndividual> agregadosIndividuais;
    private final Set<Membro> membrosExternosRegistados;
    private final Set<Convite> convitesExternosRegistados;
    private final IdentityHashMap<Agregado, Agregado> copiasAgregadoParaCanonico;
    private final Set<Utilizador> copiasUtilizadorEmitidas;
    private final IdentityHashMap<Membro, Membro> copiasMembroParaCanonico;
    private int indiceSincronizadoAuth;

    /**
     * Construtor com ligação explícita ao {@link AuthService} e relógio do sistema.
     *
     * @param authService serviço de autenticação (D01) que origina as contas e os respetivos agregados individuais
     * @param papelGestor papel {@code Gestor} do catálogo
     * @param estadoAtivo estado de participação {@code Ativa} do catálogo
     * @throws IllegalArgumentException se o {@code authService} ou algum objeto de catálogo for nulo ou inválido
     */
    public AgregadoService(AuthService authService, PapelAgregado papelGestor, EstadoParticipacao estadoAtivo) {
        this(authService, papelGestor, estadoAtivo, Clock.systemDefaultZone());
    }

    /**
     * Construtor completo com ligação explícita ao {@link AuthService} e relógio configurável
     * (útil para testes determinísticos).
     *
     * @param authService serviço de autenticação (D01) que origina as contas e os respetivos agregados individuais
     * @param papelGestor papel {@code Gestor} do catálogo
     * @param estadoAtivo estado de participação {@code Ativa} do catálogo
     * @param relogio     relógio utilizado para datas de criação e entrada
     * @throws IllegalArgumentException se algum argumento for nulo ou inválido
     */
    public AgregadoService(AuthService authService, PapelAgregado papelGestor,
                           EstadoParticipacao estadoAtivo, Clock relogio) {
        this(authService, papelGestor, estadoAtivo, null, null, relogio, false);
    }

    /**
     * Construtor completo da PK6 (D05 + D07) com ligação explícita ao {@link AuthService},
     * estados finais de participação ({@code Saiu} e {@code Removido}) e relógio do sistema.
     *
     * @param authService    serviço de autenticação (D01) que origina as contas e os respetivos agregados individuais
     * @param papelGestor    papel {@code Gestor} do catálogo
     * @param estadoAtivo    estado de participação {@code Ativa} do catálogo
     * @param estadoSaiu     estado de participação {@code Saiu} do catálogo
     * @param estadoRemovido estado de participação {@code Removido} do catálogo
     * @throws IllegalArgumentException se o {@code authService} ou algum objeto de catálogo for nulo ou inválido
     */
    public AgregadoService(AuthService authService, PapelAgregado papelGestor,
                           EstadoParticipacao estadoAtivo, EstadoParticipacao estadoSaiu,
                           EstadoParticipacao estadoRemovido) {
        this(authService, papelGestor, estadoAtivo, estadoSaiu, estadoRemovido, Clock.systemDefaultZone());
    }

    /**
     * Construtor completo da PK6 (D05 + D07) com ligação explícita ao {@link AuthService},
     * estados finais de participação ({@code Saiu} e {@code Removido}) e relógio configurável.
     *
     * @param authService    serviço de autenticação (D01) que origina as contas e os respetivos agregados individuais
     * @param papelGestor    papel {@code Gestor} do catálogo
     * @param estadoAtivo    estado de participação {@code Ativa} do catálogo
     * @param estadoSaiu     estado de participação {@code Saiu} do catálogo
     * @param estadoRemovido estado de participação {@code Removido} do catálogo
     * @param relogio        relógio utilizado para datas de criação, entrada e saída
     * @throws IllegalArgumentException se algum argumento for nulo ou inválido
     */
    public AgregadoService(AuthService authService, PapelAgregado papelGestor,
                           EstadoParticipacao estadoAtivo, EstadoParticipacao estadoSaiu,
                           EstadoParticipacao estadoRemovido, Clock relogio) {
        this(authService, papelGestor, estadoAtivo, estadoSaiu, estadoRemovido, relogio, true);
    }

    private AgregadoService(AuthService authService, PapelAgregado papelGestor,
                            EstadoParticipacao estadoAtivo, EstadoParticipacao estadoSaiu,
                            EstadoParticipacao estadoRemovido, Clock relogio, boolean exigirEstadosFinais) {
        if (authService == null) {
            throw new IllegalArgumentException("O serviço de autenticação é obrigatório.");
        }
        validarCatalogo(papelGestor, estadoAtivo, estadoSaiu, estadoRemovido, exigirEstadosFinais, false);
        if (relogio == null) {
            throw new IllegalArgumentException("O relógio é obrigatório.");
        }

        this.authService = authService;
        this.papelGestor = papelGestor;
        this.estadoAtivo = estadoAtivo;
        this.estadoSaiu = estadoSaiu;
        this.estadoRemovido = estadoRemovido;
        this.relogio = relogio;
        this.agregados = new ArrayList<>();
        this.membros = new ArrayList<>();
        this.agregadosIndividuais = new ArrayList<>();
        this.membrosExternosRegistados = Collections.newSetFromMap(new IdentityHashMap<>());
        this.convitesExternosRegistados = Collections.newSetFromMap(new IdentityHashMap<>());
        this.copiasAgregadoParaCanonico = new IdentityHashMap<>();
        this.copiasUtilizadorEmitidas = Collections.newSetFromMap(new IdentityHashMap<>());
        this.copiasMembroParaCanonico = new IdentityHashMap<>();
        this.indiceSincronizadoAuth = 0;

        sincronizarRegistosAuth();
    }

    /** Configura os catálogos JDBC sem depender de identificadores fixos. */
    public static AgregadoService paraMySql(AuthService autenticacao) {
        return DatabaseConnection.inTransaction(() -> carregarCatalogos(autenticacao));
    }

    private static AgregadoService carregarCatalogos(AuthService autenticacao) {
        var papeis = new com.gestaofinanceira.dao.agregado.PapelAgregadoDaoImpl();
        return new AgregadoService(autenticacao,
                papeis.procurarPorDesignacao(PapelAgregado.GESTOR).orElseThrow(
                        () -> new IllegalStateException("O catálogo não contém o papel Gestor.")),
                lerEstadoPersistido(EstadoParticipacao.DESIGNACAO_ATIVA),
                lerEstadoPersistido(EstadoParticipacao.DESIGNACAO_SAIU),
                lerEstadoPersistido(EstadoParticipacao.DESIGNACAO_REMOVIDO));
    }

    private static EstadoParticipacao lerEstadoPersistido(String designacao) {
        return new EstadoParticipacaoDaoImpl().procurarPorDesignacao(designacao)
                .orElseThrow(() -> new IllegalStateException("O catálogo não contém o estado " + designacao + "."));
    }

    /** Guarda o agregado partilhado e a primeira participação na mesma transação. */
    public ResultadoCriacaoAgregado criarAgregadoPersistido(String nome) {
        validarCatalogo(true);
        var agregadosDao = new AgregadoDaoImpl();
        var membrosDao = new MembroDaoImpl();
        var contas = new ContasMySql();
        var utilizadorId = exigirContaPersistida().getId();
        Long pessoalId = contas.consultarParticipacaoPessoal(utilizadorId).getAgregado().getId();
        return DatabaseConnection.inTransaction(() -> {
            var pessoal = agregadosDao.procurarParaAlterar(pessoalId).filter(Agregado::isAtivo)
                    .orElseThrow(() -> new IllegalStateException("O agregado pessoal não está ativo."));
            var contaBloqueada = contas.procurarParaEditar(utilizadorId);
            if (contaBloqueada == null || contaBloqueada.bloqueioAdministrativo()) {
                throw new SecurityException("A conta do gestor está indisponível.");
            }
            var gestor = contaBloqueada.utilizador();
            validarGestorAdulto(gestor);
            var participacaoPessoal = contas.consultarParticipacaoPessoal(utilizadorId);
            var atuais = membrosDao.listarPorAgregado(pessoalId);
            if (!pessoalId.equals(participacaoPessoal.getAgregado().getId())
                    || !utilizadorId.equals(validarEObterGestorAtivo(pessoal, atuais).getUtilizador().getId())) {
                throw new IllegalStateException("A conta não gere o seu agregado pessoal.");
            }

            var agora = LocalDateTime.now(relogio);
            var agregado = agregadosDao.inserir(new Agregado(null, nome, agora, true));
            if (agregado.getId() == null) {
                throw new DaoException("O MySQL não devolveu o ID do agregado.");
            }
            var membro = membrosDao.inserir(new Membro(null, gestor, agregado, papelGestor, estadoAtivo,
                    null, null, null, agora, null));
            if (membro.getId() == null) {
                throw new DaoException("O MySQL não devolveu o ID da participação.");
            }
            return new ResultadoCriacaoAgregado(agregado, membro, false);
        });
    }

    public List<Membro> destinosDeDespesa() {
        return DatabaseConnection.inTransaction(() -> new MembroDaoImpl()
                .listarPorUtilizador(exigirContaPersistida().getId()).stream()
                .filter(m -> m.isAtivo() && m.getAgregado().isAtivo()).toList());
    }

    /** Devolve os agregados da conta autenticada com participação ativa. */
    public List<Agregado> listarAgregadosPersistidos() {
        return DatabaseConnection.inTransaction(() -> {
            var conta = exigirContaPersistida();
            var membrosDao = new MembroDaoImpl();
            var agregados = new AgregadoDaoImpl().listarPorUtilizador(conta.getId());
            for (Agregado agregado : agregados) {
                validarEObterGestorAtivo(agregado, membrosDao.listarPorAgregado(agregado.getId()));
            }
            return List.copyOf(agregados);
        });
    }

    public DetalheAgregado consultarAgregadoPersistido(Long agregadoId) {
        return DatabaseConnection.inTransaction(() -> {
            var conta = exigirContaPersistida();
            var dao = new AgregadoDaoImpl();
            var agregado = dao.procurarPorId(agregadoId).filter(Agregado::isAtivo)
                    .orElseThrow(() -> new IllegalArgumentException("O agregado está indisponível."));
            var todos = new MembroDaoImpl().listarPorAgregado(agregadoId);
            var membrosAtivos = todos.stream().filter(Membro::isAtivo).toList();
            if (membrosAtivos.stream().noneMatch(m -> conta.getId().equals(m.getUtilizador().getId()))) {
                throw new SecurityException("Apenas membros ativos podem consultar este agregado.");
            }
            var gestor = validarEObterGestorAtivo(agregado, todos);
            boolean eGestor = conta.getId().equals(gestor.getUtilizador().getId());
            List<Membro> copias = new ArrayList<>();
            for (Membro membro : membrosAtivos) {
                copias.add(copiarMembroPersistido(membro, eGestor || conta.getId().equals(membro.getUtilizador().getId())));
            }
            return new DetalheAgregado(agregado, copiarMembroPersistido(gestor, eGestor), copias,
                    dao.isPessoal(agregadoId));
        });
    }

    /** Termina a própria participação sem eliminar o histórico. */
    public Membro sairDoAgregadoPersistido(Long agregadoId) {
        return encerrarParticipacaoPersistida(agregadoId, null);
    }

    /** Permite ao gestor encerrar uma participação do seu agregado. */
    public Membro removerMembroPersistido(Long agregadoId, Long membroId) {
        return encerrarParticipacaoPersistida(agregadoId, Objects.requireNonNull(membroId, "Indica o membro."));
    }

    private Membro encerrarParticipacaoPersistida(Long agregadoId, Long membroId) {
        var agregadosDao = new AgregadoDaoImpl();
        var membrosDao = new MembroDaoImpl();
        return DatabaseConnection.inTransaction(() -> {
            var agregado = agregadosDao.procurarParaAlterar(agregadoId).filter(Agregado::isAtivo)
                    .orElseThrow(() -> new IllegalArgumentException("O agregado está indisponível."));
            var conta = exigirContaPersistida();
            if (agregadosDao.isPessoal(agregadoId)) {
                throw new IllegalStateException("Não é possível encerrar participações no agregado pessoal.");
            }

            var participacoes = membrosDao.listarPorAgregado(agregadoId);
            var gestor = validarEObterGestorAtivo(agregado, participacoes);
            boolean remocao = membroId != null;
            boolean eGestor = conta.getId().equals(gestor.getUtilizador().getId());
            if (remocao && !eGestor) {
                throw new SecurityException("Apenas o gestor ativo pode remover membros.");
            }
            if (!remocao && !TipoUtilizador.DESIGNACAO_ADULTO.equalsIgnoreCase(
                    conta.getTipoUtilizador().getDesignacao())) {
                throw new SecurityException("Apenas um membro adulto pode sair autonomamente do agregado.");
            }
            var alvos = participacoes.stream().filter(AgregadoService::isParticipacaoAberta)
                    .filter(m -> remocao ? membroId.equals(m.getId()) : conta.getId().equals(m.getUtilizador().getId()))
                    .toList();
            if (alvos.size() != 1) {
                throw new IllegalStateException("É necessária exatamente uma participação aberta para esta operação.");
            }
            var alvo = alvos.get(0);
            if (isPapelGestor(alvo.getPapelAgregado())
                    || (!remocao && PapelAgregado.CRIANCA.equalsIgnoreCase(alvo.getPapelAgregado().getDesignacao()))) {
                throw new IllegalStateException("O papel desta participação não permite a operação.");
            }

            var estado = remocao ? exigirEstadoRemovidoConfigurado() : exigirEstadoSaiuConfigurado();
            alvo.registarSaida(estado, LocalDateTime.now(relogio));
            if (!membrosDao.guardarEstadoParticipacao(alvo)) {
                throw new DaoException("A participação deixou de estar aberta.");
            }
            var utilizador = alvo.getUtilizador();
            if (remocao && utilizador.isAtivo() && TipoUtilizador.DESIGNACAO_CRIANCA.equalsIgnoreCase(
                    utilizador.getTipoUtilizador().getDesignacao())) {
                if (!new UtilizadorDaoImpl().eliminar(utilizador.getId())) {
                    throw new DaoException("Não foi possível desativar a conta da criança.");
                }
                utilizador.desativar();
            }
            return copiarMembroDestacado(alvo);
        });
    }

    /** Encerra o agregado partilhado e os seus convites sem apagar o histórico. */
    public Agregado eliminarAgregadoPersistido(Long agregadoId) {
        var agregadosDao = new AgregadoDaoImpl();
        return DatabaseConnection.inTransaction(() -> {
            var agregado = agregadosDao.procurarParaAlterar(agregadoId).filter(Agregado::isAtivo)
                    .orElseThrow(() -> new IllegalArgumentException("O agregado está indisponível."));
            var conta = exigirContaPersistida();
            if (agregadosDao.isPessoal(agregadoId)) {
                throw new IllegalStateException("Não é possível eliminar o agregado pessoal.");
            }
            var gestor = validarEObterGestorAtivo(agregado, new MembroDaoImpl().listarPorAgregado(agregadoId));
            if (!conta.getId().equals(gestor.getUtilizador().getId())) {
                throw new SecurityException("Apenas o gestor ativo pode encerrar o agregado.");
            }
            var convitesDao = new ConviteDaoImpl();
            var pendentes = convitesDao.listarPorAgregado(agregadoId).stream()
                    .filter(c -> EstadoConvite.PENDENTE.equals(c.getEstado().getDesignacao())).toList();
            if (!pendentes.isEmpty()) {
                var estados = new EstadoConviteDaoImpl();
                var expirado = estados.procurarPorDesignacao(EstadoConvite.EXPIRADO).orElseThrow();
                var cancelado = estados.procurarPorDesignacao(EstadoConvite.CANCELADO).orElseThrow();
                var servico = new ConviteService(expirado, relogio);
                for (Convite convite : pendentes) {
                    if (LocalDateTime.now(relogio).isBefore(convite.getDataEnvio())) {
                        throw new IllegalStateException("A data do convite é posterior à data de encerramento.");
                    }
                    if (EstadoConvite.PENDENTE.equals(servico.consultarEstado(convite).getDesignacao())) {
                        servico.cancelar(convite, cancelado);
                    }
                    if (!convitesDao.atualizarPendente(convite)) {
                        throw new IllegalStateException("O estado de um convite mudou. Volta a tentar.");
                    }
                }
            }
            if (!agregadosDao.eliminar(agregadoId)) {
                throw new DaoException("Não foi possível encerrar o agregado.");
            }
            agregado.desativar();
            return agregado;
        });
    }

    /** Executado na transação de eliminação da conta, com os agregados afetados bloqueados. */
    void encerrarParticipacoesPersistidas(Long utilizadorId, LocalDateTime agora, List<Long> agregadosBloqueados) {
        var dao = new MembroDaoImpl();
        var agregadosDao = new AgregadoDaoImpl();
        var estado = exigirEstadoRemovidoConfigurado();
        List<Membro> aEncerrar = new ArrayList<>();
        for (Membro membro : dao.listarPorUtilizador(utilizadorId)) {
            var designacao = membro.getEstadoParticipacao().getDesignacao();
            if (!EstadoParticipacao.DESIGNACAO_ATIVA.equalsIgnoreCase(designacao)
                    && !EstadoParticipacao.DESIGNACAO_PENDENTE.equalsIgnoreCase(designacao)) {
                if (!EstadoParticipacao.DESIGNACAO_SAIU.equalsIgnoreCase(designacao)
                        && !EstadoParticipacao.DESIGNACAO_REMOVIDO.equalsIgnoreCase(designacao)
                        && !EstadoProposta.REJEITADA.getEstadoParticipacao().equalsIgnoreCase(designacao)) {
                    throw new IllegalStateException("Uma participação tem um estado que não pode ser encerrado.");
                }
                continue;
            }

            var agregado = membro.getAgregado();
            if (!agregadosBloqueados.contains(agregado.getId())) {
                throw new IllegalStateException("As participações foram alteradas. Volta a tentar.");
            }
            AuthService.validarParticipacaoParaRemocao(membro, agora);
            if (agregado.isAtivo() && membro.isAtivo() && isPapelGestor(membro.getPapelAgregado())
                    && !agregadosDao.isPessoal(agregado.getId())) {
                long gestores = dao.listarPorAgregado(agregado.getId()).stream()
                        .filter(Membro::isAtivo).filter(m -> isPapelGestor(m.getPapelAgregado())).count();
                if (gestores == 1) {
                    throw new IllegalStateException(
                            "Não é possível eliminar esta conta enquanto for o único gestor ativo de um agregado partilhado.");
                }
            }
            aEncerrar.add(membro);
        }
        for (Membro membro : aEncerrar) {
            membro.registarSaida(estado, agora);
            if (!dao.guardarEstadoParticipacao(membro)) {
                throw new DaoException("A participação deixou de estar aberta.");
            }
        }
    }

    public record Preferencias(ConfiguracaoAlertas alertas, List<TipoTrabalhador> tipos) {}

    /** Lê as preferências atuais da participação selecionada, incluindo os campos opcionais. */
    public Preferencias consultarPreferenciasPersistidas(Long agregadoId, Long membroId) {
        return DatabaseConnection.inTransaction(() -> {
            var membro = participacaoDaConta(new MembroDaoImpl(), agregadoId, membroId);
            var alertas = new ConfiguracaoAlertasDaoImpl().procurarPorMembro(membroId)
                    .orElseGet(() -> new ConfiguracaoAlertas(membro));
            return new Preferencias(alertas, new TipoTrabalhadorDaoImpl().listarTodos());
        });
    }

    private Membro participacaoDaConta(MembroDaoImpl membros, Long agregadoId, Long membroId) {
        var conta = exigirContaPersistida();
        return membros.procurarAtivoPorUtilizadorEAgregado(conta.getId(), agregadoId)
                .filter(atual -> atual.getId().equals(membroId) && atual.getAgregado().isAtivo())
                .orElseThrow(() -> new SecurityException("A participação deixou de estar disponível."));
    }

    /** Relê a participação dentro da transação para não repor o estado antigo do formulário. */
    public void guardarPreferenciasPersistidas(Long agregadoId, Long membroId, TipoTrabalhador tipo,
                                              BigDecimal rendimento, int aviso, int excesso, boolean ativo) {
        DatabaseConnection.inTransaction(() -> {
            new AgregadoDaoImpl().procurarParaAlterar(agregadoId).filter(Agregado::isAtivo)
                    .orElseThrow(() -> new IllegalStateException("O agregado está indisponível."));
            var membros = new MembroDaoImpl();
            var membro = participacaoDaConta(membros, agregadoId, membroId);
            var alertas = new ConfiguracaoAlertasDaoImpl();
            var configuracao = alertas.procurarPorMembro(membroId).orElseGet(() -> new ConfiguracaoAlertas(membro));
            configuracao.definirLimiares(aviso, excesso);
            configuracao.setAtivo(ativo);
            membro.setRendimentoMensal(rendimento);
            membro.setTipoTrabalhador(tipo);
            if (!membros.atualizar(membro)) {
                throw new IllegalStateException("A participação deixou de existir.");
            }
            if (configuracao.getId() == null) {
                alertas.inserir(configuracao);
            } else if (!alertas.atualizar(configuracao)) {
                throw new IllegalStateException("A configuração de alertas deixou de existir.");
            }
            return null;
        });
    }

    private Utilizador exigirContaPersistida() {
        var sessao = authService.obterSessaoAtiva()
                .orElseThrow(() -> new SecurityException("Inicia sessão para gerir os agregados."));
        var id = sessao.getUtilizador().getId();
        if (id == null) {
            throw new SecurityException("É necessária uma conta guardada.");
        }
        return new UtilizadorDaoImpl().procurarPorId(id).filter(Utilizador::podeManterSessao)
                .orElseThrow(() -> new SecurityException("A conta está indisponível."));
    }

    private static Membro copiarMembroPersistido(Membro membro, boolean incluirDadosPrivados) {
        return construirCopiaMembro(membro, copiarUtilizadorDestacado(membro.getUtilizador()),
                copiarAgregadoDestacado(membro.getAgregado()), incluirDadosPrivados);
    }

    // =========================================================================
    // UC42 · Criar agregado
    // =========================================================================

    /**
     * Cria um novo agregado familiar/partilhado com o utilizador adulto indicado como único gestor ativo (UC42).
     * <p>
     * Um utilizador adulto pode criar múltiplos agregados e são permitidos nomes repetidos
     * (alinhado com a tabela {@code agregado} no SQL), desde que a sua conta esteja efetivamente
     * registada no {@link AuthService} associado e possua o respetivo agregado individual ativo (RN-18).
     *
     * @param gestor utilizador adulto com identidade confiável (exclusivamente a instância canónica viva do
     *               {@link AuthService}), ativo, não bloqueado e com agregado individual ativo
     * @param nome   nome do agregado (obrigatório, 1 a 100 caracteres)
     * @return resultado contendo o agregado e o membro gestor criados atomicamente
     * @throws IllegalArgumentException se o gestor for nulo, não for {@code Adulto} ou o nome for inválido
     * @throws IllegalStateException    se o gestor for uma cópia de leitura emitida pelo serviço, não tiver origem
     *                                  confiável registada no {@link AuthService}, reutilizar o {@code id} de uma
     *                                  identidade já registada, não tiver agregado individual ativo, estiver
     *                                  inativo/bloqueado ou o catálogo estiver inválido
     */
    public ResultadoCriacaoAgregado criarAgregado(Utilizador gestor, String nome) {
        validarCatalogo(true);
        sincronizarRegistosAuth();
        if (gestor == null) {
            throw new IllegalArgumentException("O utilizador gestor é obrigatório.");
        }
        if (copiasUtilizadorEmitidas.contains(gestor)) {
            throw new IllegalStateException(
                    "O gestor indicado é uma cópia de leitura e não pode ser usado como identidade confiável neste serviço.");
        }
        Utilizador confiavel = procurarUtilizadorConfiavel(gestor);
        if (confiavel == null && existeColisaoIdComUtilizadorCanonico(gestor.getId())) {
            throw new IllegalStateException(
                    "O utilizador indicado reutiliza o identificador " + gestor.getId()
                            + " de uma identidade já registada neste serviço.");
        }
        Utilizador gestorParaValidar = (confiavel != null) ? confiavel : gestor;
        validarGestorAdulto(gestorParaValidar);
        Utilizador gestorRegistado = exigirContaRegistadaComAgregadoIndividualAtivo(gestorParaValidar);

        LocalDateTime agora = LocalDateTime.now(relogio);
        Agregado agregado = new Agregado(null, nome, agora, true);
        MembroGerido membroGestor = criarMembroGestorGerido(gestorRegistado, agregado, agora);

        agregados.add(agregado);
        membros.add(membroGestor);

        return ResultadoCriacaoAgregado.deCopiasProntas(
                this,
                copiarAgregado(agregado),
                copiarMembro(membroGestor),
                false
        );
    }

    /**
     * Atribui de forma controlada o identificador persistente ({@code INT UNSIGNED}) a um agregado
     * registado neste serviço, impedindo duplicação de identificadores e reatribuição posterior.
     *
     * @param agregado agregado registado (referência canónica ou cópia devolvida pelo serviço)
     * @param id       identificador positivo a atribuir
     * @return cópia profunda atualizada do agregado com o identificador atribuído
     * @throws IllegalArgumentException se {@code agregado} ou {@code id} forem nulos ou inválidos
     * @throws IllegalStateException    se o agregado não estiver registado, já tiver identificador atribuído,
     *                                  se existir outro agregado com o mesmo {@code id} ou se o catálogo estiver inválido
     */
    public Agregado atribuirIdAgregado(Agregado agregado, Long id) {
        validarCatalogo(true);
        sincronizarRegistosAuth();
        if (agregado == null) {
            throw new IllegalArgumentException("O agregado é obrigatório.");
        }
        ValidacaoId.validarObrigatorio(id, "O identificador do agregado é obrigatório.");

        Agregado canonico = procurarAgregadoRegistado(agregado);
        if (canonico == null) {
            throw new IllegalStateException("O agregado indicado não está registado neste serviço.");
        }
        for (Agregado existente : agregados) {
            if (existente != canonico && id.equals(existente.getId())) {
                throw new IllegalStateException(
                        "Já existe outro agregado registado com o identificador " + id + ".");
            }
        }
        if (canonico.getId() != null) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        canonico.setId(id);
        return copiarAgregado(canonico);
    }

    /**
     * Atribui de forma controlada o identificador persistente ({@code INT UNSIGNED}) a uma participação
     * ({@link Membro}) registada neste serviço, impedindo duplicação de identificadores e reatribuição posterior.
     *
     * @param membro participação registada (referência canónica ou cópia devolvida pelo serviço)
     * @param id     identificador positivo a atribuir
     * @return cópia profunda atualizada do membro com o identificador atribuído
     * @throws IllegalArgumentException se {@code membro} ou {@code id} forem nulos ou inválidos
     * @throws IllegalStateException    se o membro não estiver registado, já tiver identificador atribuído,
     *                                  se existir outro membro com o mesmo {@code id} ou se o catálogo estiver inválido
     */
    public Membro atribuirIdMembro(Membro membro, Long id) {
        validarCatalogo(true);
        sincronizarRegistosAuth();
        if (membro == null) {
            throw new IllegalArgumentException("O membro é obrigatório.");
        }
        ValidacaoId.validarObrigatorio(id, "O identificador do membro é obrigatório.");

        MembroGerido canonico = procurarMembroRegistado(membro);
        if (canonico == null) {
            throw new IllegalStateException("O membro indicado não está registado neste serviço.");
        }
        for (MembroGerido existente : membros) {
            if (existente != canonico && id.equals(existente.getId())) {
                throw new IllegalStateException(
                        "Já existe outro membro registado com o identificador " + id + ".");
            }
        }
        if (canonico.getId() != null) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        canonico.setId(id);
        return copiarMembro(canonico);
    }

    // =========================================================================
    // Consulta e proteção do agregado individual (sincronizado com D01 / AuthService)
    // =========================================================================

    /**
     * Consulta o agregado individual ativo de um utilizador, sincronizando previamente
     * os registos de conta provenientes do {@link AuthService} associado.
     * Respeita a eliminação lógica: devolve vazio caso o agregado individual esteja inativo ou não exista.
     *
     * @param utilizador utilizador com identidade confiável (exclusivamente a instância canónica viva registada),
     *                   ativo e não bloqueado
     * @return {@link Optional} com o agregado individual ativo, ou vazio se não existir ou estiver inativo
     * @throws IllegalArgumentException se o utilizador for nulo ou se o tipo da conta canónica for nulo/inválido
     * @throws IllegalStateException    se o utilizador não tiver origem confiável registada neste serviço, se a conta/tipo
     *                                  estiverem inativos/bloqueados ou se as invariantes do agregado estiverem corrompidas
     */
    public Optional<Agregado> consultarAgregadoIndividual(Utilizador utilizador) {
        validarCatalogo(true);
        sincronizarRegistosAuth();
        Utilizador titularEfetivo = validarSolicitanteConfiavel(utilizador);
        RegistoIndividual registo = procurarRegistoIndividualPorUtilizador(titularEfetivo);
        if (registo == null || !registo.agregado.isAtivo()) {
            return Optional.empty();
        }
        Membro gestorAtivo = validarEObterGestorAtivo(registo.agregado);
        if (gestorAtivo.getUtilizador() != titularEfetivo) {
            throw new IllegalStateException(
                    "Invariante violada: o gestor ativo do agregado individual não corresponde ao titular.");
        }
        return Optional.of(copiarAgregado(registo.agregado));
    }

    /**
     * Indica se o agregado fornecido corresponde a um agregado individual sincronizado a partir do
     * {@link AuthService} associado (mesmo que o agregado tenha sido posteriormente desativado).
     *
     * @param agregado agregado a verificar
     * @return {@code true} se estiver marcado como agregado individual; {@code false} caso contrário
     * @throws IllegalArgumentException se o agregado for nulo
     * @throws IllegalStateException    se o catálogo ou o estado do {@link AuthService} estiverem inválidos
     */
    public boolean isAgregadoIndividual(Agregado agregado) {
        if (agregado == null) {
            throw new IllegalArgumentException("O agregado é obrigatório.");
        }
        validarCatalogo(true);
        sincronizarRegistosAuth();
        return isAgregadoIndividualInterno(agregado);
    }

    // =========================================================================
    // Registo controlado de participações (base para D06 / D07)
    // =========================================================================

    /**
     * Regista uma participação ({@link Membro}) num agregado já gerido pelo serviço,
     * preservando a proteção estrita do agregado individual, a regra de exatamente um gestor ativo
     * e a unicidade de identificador e de convite ({@code uq_membro_convite}).
     * <p>
     * Qualquer participação recebida (seja {@link Membro} comum ou {@link MembroGerido}) é sempre
     * encapsulada numa nova instância interna gerida e desacoplada (com cópia defensiva dos respetivos
     * objetos mutáveis), devolvendo uma cópia profunda destacada para não expor referências internas mutáveis.
     *
     * @param membro participação a registar (para {@code Adulto}, exige a instância canónica viva ligada ao {@link AuthService};
     *               para {@code Crianca}, aceita instância canónica já registada ou nova criança sem colisão de identificador,
     *               rejeitando cópias de leitura emitidas por este serviço)
     * @return cópia profunda defensiva da participação registada
     * @throws IllegalArgumentException se o membro, utilizador, agregado, papel, estado ou data de entrada forem nulos ou incompatíveis
     * @throws IllegalStateException    se o agregado não existir/estiver inativo, for individual, já tiver gestor ativo,
     *                                  se o utilizador não tiver origem confiável ou colidir no {@code id} com outra identidade registada,
     *                                  se o identificador ou o convite já estiverem associados a outra participação,
     *                                  ou se a participação/utilizador já estiverem ativos no mesmo agregado
     */
    public Membro registarMembro(Membro membro) {
        validarCatalogo(true);
        sincronizarRegistosAuth();
        if (membro == null) {
            throw new IllegalArgumentException("O membro é obrigatório.");
        }
        Utilizador utilizador = membro.getUtilizador();
        if (utilizador == null || utilizador.getTipoUtilizador() == null) {
            throw new IllegalArgumentException("O utilizador e o respetivo tipo de utilizador são obrigatórios.");
        }
        if (membro.getAgregado() == null) {
            throw new IllegalArgumentException("O agregado do membro é obrigatório.");
        }
        if (membro.getPapelAgregado() == null) {
            throw new IllegalArgumentException("O papel no agregado é obrigatório.");
        }
        validarDesignacaoEstadoParticipacao(membro.getEstadoParticipacao());
        if (membro.getDataEntrada() == null) {
            throw new IllegalArgumentException("A data de entrada do membro é obrigatória.");
        }

        Agregado agregadoRegistado = procurarAgregadoRegistado(membro.getAgregado());
        if (agregadoRegistado == null) {
            throw new IllegalStateException("O agregado indicado não está registado neste serviço.");
        }
        if (!agregadoRegistado.isAtivo()) {
            throw new IllegalStateException("Não é possível registar membros num agregado inativo.");
        }
        if (isAgregadoIndividualInterno(agregadoRegistado)) {
            throw new IllegalStateException("O agregado individual não permite a entrada de outros membros.");
        }

        // Garante que o agregado não se encontra previamente corrompido
        validarEObterGestorAtivo(agregadoRegistado);

        if (copiasUtilizadorEmitidas.contains(utilizador)) {
            throw new IllegalStateException(
                    "O utilizador indicado é uma cópia de leitura e não pode ser registado como identidade confiável.");
        }
        Utilizador utilizadorConfiavel = procurarUtilizadorConfiavel(utilizador);

        Utilizador utilizadorEfetivo;
        if (utilizadorConfiavel != null) {
            utilizadorEfetivo = utilizadorConfiavel;
            if (utilizadorEfetivo.getTipoUtilizador() == null) {
                throw new IllegalStateException(
                        "O utilizador canónico associado não possui tipo de utilizador válido.");
            }
            validarCompatibilidadeTipoEPapel(utilizadorEfetivo, membro.getPapelAgregado());
        } else {
            if (existeColisaoIdComUtilizadorCanonico(utilizador.getId())) {
                throw new IllegalStateException(
                        "O utilizador indicado reutiliza o identificador " + utilizador.getId()
                                + " de uma identidade já registada neste serviço.");
            }
            validarCompatibilidadeTipoEPapel(utilizador, membro.getPapelAgregado());
            if (!TipoUtilizador.DESIGNACAO_CRIANCA.equalsIgnoreCase(
                    utilizador.getTipoUtilizador().getDesignacao())) {
                throw new IllegalStateException(
                        "O utilizador adulto indicado não corresponde a uma conta confiável registada no AuthService associado.");
            }
            utilizadorEfetivo = utilizador;
        }

        if (membro.getId() != null) {
            for (MembroGerido existente : membros) {
                if (membro.getId().equals(existente.getId())) {
                    throw new IllegalStateException(
                            "Já existe uma participação registada com o identificador " + membro.getId() + ".");
                }
            }
        }
        if (membrosExternosRegistados.contains(membro) || contemMembro(membro)) {
            throw new IllegalStateException("A participação indicada já está registada neste serviço.");
        }

        Convite convite = membro.getConvite();
        if (convite != null) {
            if (convitesExternosRegistados.contains(convite)) {
                throw new IllegalStateException("O convite indicado já foi associado a outra participação.");
            }
            if (convite.getId() != null) {
                for (MembroGerido existente : membros) {
                    if (existente.getConvite() != null
                            && convite.getId().equals(existente.getConvite().getId())) {
                        throw new IllegalStateException(
                                "Já existe uma participação associada ao convite com identificador "
                                        + convite.getId() + ".");
                    }
                }
            }
        }

        if (isParticipacaoAberta(membro)) {
            validarUtilizadorAtivo(utilizadorEfetivo);
            if (isPapelGestor(membro.getPapelAgregado())) {
                throw new IllegalStateException("O agregado já possui um gestor ativo.");
            }
            if (procurarParticipacaoAberta(agregadoRegistado, utilizadorEfetivo) != null) {
                throw new IllegalStateException("O utilizador já possui uma participação aberta neste agregado.");
            }
        }

        MembroGerido membroGerido = criarMembroGeridoDe(membro, agregadoRegistado, utilizadorEfetivo);
        membros.add(membroGerido);
        membrosExternosRegistados.add(membro);
        if (convite != null) {
            convitesExternosRegistados.add(convite);
        }
        return copiarMembro(membroGerido);
    }

    // =========================================================================
    // UC45 e UC46 · Consultar agregados, detalhes e membros
    // =========================================================================

    /**
     * Lista todos os agregados ativos nos quais o utilizador possui participação ativa (UC45).
     * Exclui agregados desativados ({@code ativo == false}) e participações {@code Pendente}, {@code Saiu} ou {@code Removido}.
     *
     * @param utilizador utilizador com identidade confiável (exclusivamente a instância canónica viva registada),
     *                   ativo e não bloqueado
     * @return lista imutável de agregados ativos do utilizador
     * @throws IllegalArgumentException se o utilizador for nulo ou se o tipo da conta canónica for nulo/inválido
     * @throws IllegalStateException    se o utilizador não tiver origem confiável registada neste serviço,
     *                                  estiver inativo/bloqueado ou se algum agregado apresentar invariante corrompida
     */
    public List<Agregado> listarAgregadosDoUtilizador(Utilizador utilizador) {
        validarCatalogo(true);
        sincronizarRegistosAuth();
        Utilizador utilizadorEfetivo = validarSolicitanteConfiavel(utilizador);
        List<Agregado> resultado = new ArrayList<>();
        for (Agregado agregado : agregados) {
            if (!agregado.isAtivo()) {
                continue;
            }
            if (temParticipacaoAtiva(agregado, utilizadorEfetivo)) {
                validarEObterGestorAtivo(agregado);
                resultado.add(copiarAgregado(agregado));
            }
        }
        return Collections.unmodifiableList(resultado);
    }

    /**
     * Lista todos os agregados ativos em que o utilizador indicado é o gestor ativo (UC45).
     *
     * @param gestor utilizador com identidade confiável (exclusivamente a instância canónica viva registada),
     *               ativo e não bloqueado
     * @return lista imutável de agregados ativos geridos pelo utilizador
     * @throws IllegalArgumentException se o utilizador for nulo ou se o tipo da conta canónica for nulo/inválido
     * @throws IllegalStateException    se o utilizador não tiver origem confiável registada neste serviço,
     *                                  estiver inativo/bloqueado ou se algum agregado apresentar invariante corrompida
     */
    public List<Agregado> listarAgregadosGeridosPor(Utilizador gestor) {
        validarCatalogo(true);
        sincronizarRegistosAuth();
        Utilizador gestorEfetivo = validarSolicitanteConfiavel(gestor);
        List<Agregado> resultado = new ArrayList<>();
        for (Agregado agregado : agregados) {
            if (!agregado.isAtivo()) {
                continue;
            }
            if (temParticipacaoAtivaComoGestor(agregado, gestorEfetivo)) {
                validarEObterGestorAtivo(agregado);
                resultado.add(copiarAgregado(agregado));
            }
        }
        return Collections.unmodifiableList(resultado);
    }

    /**
     * Consulta o detalhe de um agregado ativo, incluindo o seu gestor ativo e a lista de membros ativos (UC46).
     * Apenas membros com participação ativa no agregado ({@code Gestor}, {@code Membro} ou {@code Crianca})
     * e identidade confiável registada neste serviço têm permissão de consulta; não-membros (incluindo
     * {@code Administrador}) e objetos externos/fabricados são rejeitados.
     *
     * @param agregado    agregado a consultar
     * @param solicitante utilizador com identidade confiável que solicita a consulta
     * @return detalhe imutável do agregado com gestor ativo, membros ativos e indicação se é individual
     * @throws IllegalArgumentException se o agregado ou o solicitante forem nulos
     * @throws IllegalStateException    se o agregado não existir/estiver inativo, se o solicitante não tiver origem confiável
     *                                  ou não estiver ativo/autorizado, ou se a invariante de gestor único estiver violada
     */
    public DetalheAgregado consultarAgregado(Agregado agregado, Utilizador solicitante) {
        validarCatalogo(true);
        sincronizarRegistosAuth();
        Utilizador solicitanteEfetivo = validarSolicitanteConfiavel(solicitante);
        Agregado agregadoRegistado = exigirAgregadoAtivo(agregado);
        exigirMembroAtivoNoAgregado(agregadoRegistado, solicitanteEfetivo);

        Membro gestorAtivo = validarEObterGestorAtivo(agregadoRegistado);
        List<Membro> membrosAtivos = obterMembrosAtivosInterno(agregadoRegistado);
        boolean individual = isAgregadoIndividualInterno(agregadoRegistado);

        List<Membro> membrosCopia = new ArrayList<>(membrosAtivos.size());
        for (Membro membro : membrosAtivos) {
            membrosCopia.add(copiarMembroParaSolicitante(membro, solicitanteEfetivo, gestorAtivo));
        }
        return DetalheAgregado.deCopiasProntas(
                this,
                copiarAgregado(agregadoRegistado),
                copiarMembroParaSolicitante(gestorAtivo, solicitanteEfetivo, gestorAtivo),
                membrosCopia,
                individual
        );
    }

    /**
     * Lista os membros com participação ativa ({@code Ativa} e sem data de saída) de um agregado ativo (UC46).
     * Apenas membros com participação ativa no agregado e identidade confiável registada neste serviço
     * têm permissão de consulta. Para solicitantes não-gestores ({@code Membro} ou {@code Crianca}),
     * os campos privados de terceiros ({@code tipoTrabalhador}, {@code rendimentoMensal} e {@code convite})
     * são omitidos.
     *
     * @param agregado    agregado a consultar
     * @param solicitante utilizador com identidade confiável que solicita a consulta
     * @return lista imutável de membros ativos do agregado
     * @throws IllegalArgumentException se o agregado ou o solicitante forem nulos
     * @throws IllegalStateException    se o agregado não existir/estiver inativo, se o solicitante não tiver origem confiável
     *                                  ou não estiver ativo/autorizado, ou se a invariante de gestor único estiver violada
     */
    public List<Membro> listarMembrosAtivos(Agregado agregado, Utilizador solicitante) {
        validarCatalogo(true);
        sincronizarRegistosAuth();
        Utilizador solicitanteEfetivo = validarSolicitanteConfiavel(solicitante);
        Agregado agregadoRegistado = exigirAgregadoAtivo(agregado);
        exigirMembroAtivoNoAgregado(agregadoRegistado, solicitanteEfetivo);
        Membro gestorAtivo = validarEObterGestorAtivo(agregadoRegistado);

        List<Membro> membrosAtivos = obterMembrosAtivosInterno(agregadoRegistado);
        List<Membro> copias = new ArrayList<>(membrosAtivos.size());
        for (Membro membro : membrosAtivos) {
            copias.add(copiarMembroParaSolicitante(membro, solicitanteEfetivo, gestorAtivo));
        }
        return Collections.unmodifiableList(copias);
    }

    // =========================================================================
    // D07 (UC48 e UC49 · Relatório v15) · Listar e detalhar membros do agregado
    // =========================================================================

    /**
     * Lista os membros de um agregado ativo para gestão pelo respetivo gestor (UC48 · Consultar membros do agregado).
     * <p>
     * Quando {@code incluirHistorico} é {@code false}, inclui participações abertas ({@code Ativa} e {@code Pendente},
     * sem data de saída); quando é {@code true}, inclui também o histórico ({@code Saiu} e {@code Removido}).
     * Por envolver participações pendentes e histórico, o acesso é exclusivo do {@code Gestor} ativo do agregado.
     *
     * @param agregado         agregado ativo a consultar
     * @param solicitante      gestor adulto ativo com identidade confiável
     * @param incluirHistorico {@code true} para incluir {@code Saiu} e {@code Removido}; {@code false} para apenas abertas
     * @return lista imutável de cópias profundas defensivas dos membros (sem palavra-passe)
     * @throws IllegalArgumentException se {@code agregado} ou {@code solicitante} forem nulos
     * @throws IllegalStateException    se o catálogo estiver inválido, se o agregado não existir/estiver inativo,
     *                                  se o solicitante não tiver identidade confiável ou não for o gestor ativo,
     *                                  ou se a invariante de gestor único estiver violada
     */
    public List<Membro> listarMembros(Agregado agregado, Utilizador solicitante, boolean incluirHistorico) {
        validarCatalogo(true);
        sincronizarRegistosAuth();
        if (agregado == null) {
            throw new IllegalArgumentException("O agregado é obrigatório.");
        }
        Utilizador solicitanteEfetivo = validarSolicitanteConfiavel(solicitante);
        Agregado agregadoRegistado = exigirAgregadoAtivo(agregado);
        Membro gestorAtivo = validarEObterGestorAtivo(agregadoRegistado);
        exigirGestorAtivoNoAgregado(gestorAtivo, solicitanteEfetivo,
                "Apenas o gestor ativo do agregado pode listar membros pendentes ou o histórico de participações.");

        List<Membro> copias = new ArrayList<>();
        for (MembroGerido membro : membros) {
            if (membro.getAgregado() != null && mesmoAgregado(membro.getAgregado(), agregadoRegistado)) {
                if (incluirHistorico || isParticipacaoAberta(membro)) {
                    copias.add(copiarMembro(membro));
                }
            }
        }
        return Collections.unmodifiableList(copias);
    }

    /**
     * Lista os membros de um agregado ativo filtrados por um estado de participação válido do SQL
     * ({@code Pendente}, {@code Ativa}, {@code Saiu} ou {@code Removido}) (UC48 · Consultar membros do agregado).
     * <p>
     * Para o estado {@code Ativa}, qualquer membro ativo do agregado ({@code Gestor}, {@code Membro} ou {@code Crianca})
     * tem permissão de consulta; para {@code Pendente}, {@code Saiu} e {@code Removido}, o acesso é restrito ao
     * {@code Gestor} ativo do agregado.
     *
     * @param agregado    agregado ativo a consultar
     * @param estado      estado de participação do catálogo pelo qual filtrar
     * @param solicitante utilizador ativo com identidade confiável que solicita a consulta
     * @return lista imutável de cópias profundas defensivas dos membros no estado indicado (sem palavra-passe)
     * @throws IllegalArgumentException se {@code agregado}, {@code estado} ou {@code solicitante} forem nulos
     *                                  ou se a designação do estado não corresponder aos estados do SQL
     * @throws IllegalStateException    se o catálogo estiver inválido, se o agregado não existir/estiver inativo,
     *                                  se o solicitante não tiver identidade confiável/autorização, ou se a invariante
     *                                  de gestor único estiver violada
     */
    public List<Membro> listarMembrosPorEstado(Agregado agregado, EstadoParticipacao estado, Utilizador solicitante) {
        validarCatalogo(true);
        sincronizarRegistosAuth();
        if (agregado == null) {
            throw new IllegalArgumentException("O agregado é obrigatório.");
        }
        String designacaoEstado = validarDesignacaoEstadoParticipacao(estado);
        Utilizador solicitanteEfetivo = validarSolicitanteConfiavel(solicitante);
        Agregado agregadoRegistado = exigirAgregadoAtivo(agregado);
        Membro gestorAtivo = validarEObterGestorAtivo(agregadoRegistado);

        if (EstadoParticipacao.DESIGNACAO_ATIVA.equalsIgnoreCase(designacaoEstado)) {
            exigirMembroAtivoNoAgregado(agregadoRegistado, solicitanteEfetivo);
        } else {
            exigirGestorAtivoNoAgregado(gestorAtivo, solicitanteEfetivo,
                    "Apenas o gestor ativo do agregado pode consultar participações no estado '"
                            + designacaoEstado + "'.");
        }

        List<Membro> copias = new ArrayList<>();
        for (MembroGerido membro : membros) {
            if (membro.getAgregado() != null
                    && mesmoAgregado(membro.getAgregado(), agregadoRegistado)
                    && correspondeAoEstado(membro, designacaoEstado)) {
                copias.add(copiarMembroParaSolicitante(membro, solicitanteEfetivo, gestorAtivo));
            }
        }
        return Collections.unmodifiableList(copias);
    }

    /**
     * Consulta o detalhe completo de um membro de um agregado ativo (UC49 · Visualizar detalhe do membro),
     * expondo papel, estado da participação, {@code tipoTrabalhador} e {@code rendimentoMensal} opcionais
     * diretamente a partir de {@link Membro} (M03, sem {@code PerfilMembro} separado) e omitindo credenciais.
     * <p>
     * Controlo de acesso:
     * <ul>
     *   <li>o {@code Gestor} ativo do agregado pode consultar qualquer membro do agregado (incluindo
     *       participações {@code Pendente} e histórico {@code Saiu}/{@code Removido});</li>
     *   <li>cada membro ativo não-gestor ({@code Membro} ou {@code Crianca}) pode consultar apenas o seu
     *       próprio detalhe ativo, sendo rejeitada a consulta de terceiros ou de histórico.</li>
     * </ul>
     *
     * @param agregado    agregado ativo ao qual o membro pertence
     * @param membroAlvo  participação a detalhar (referência canónica ou cópia emitida por este serviço)
     * @param solicitante utilizador ativo com identidade confiável que solicita a consulta
     * @return vista imutável {@link DetalheMembro} com cópias profundas defensivas (sem palavra-passe)
     * @throws IllegalArgumentException se {@code agregado}, {@code membroAlvo} ou {@code solicitante} forem nulos
     * @throws IllegalStateException    se o catálogo estiver inválido, se o agregado não existir/estiver inativo,
     *                                  se o solicitante não tiver identidade confiável ou autorização, se o membro
     *                                  não estiver registado ou não pertencer ao agregado, ou se a invariante de
     *                                  gestor único estiver violada
     */
    public DetalheMembro consultarDetalheMembro(Agregado agregado, Membro membroAlvo, Utilizador solicitante) {
        validarCatalogo(true);
        sincronizarRegistosAuth();
        if (agregado == null) {
            throw new IllegalArgumentException("O agregado é obrigatório.");
        }
        if (membroAlvo == null) {
            throw new IllegalArgumentException("O membro a consultar é obrigatório.");
        }
        Utilizador solicitanteEfetivo = validarSolicitanteConfiavel(solicitante);
        Agregado agregadoRegistado = exigirAgregadoAtivo(agregado);
        exigirMembroAtivoNoAgregado(agregadoRegistado, solicitanteEfetivo);
        Membro gestorAtivo = validarEObterGestorAtivo(agregadoRegistado);

        MembroGerido membroCanonico = procurarMembroConfiavel(membroAlvo);
        if (membroCanonico == null) {
            throw new IllegalStateException(
                    "O membro indicado não corresponde a uma participação confiável registada neste serviço.");
        }
        if (membroCanonico.getAgregado() == null
                || !mesmoAgregado(membroCanonico.getAgregado(), agregadoRegistado)) {
            throw new IllegalStateException("O membro indicado não pertence ao agregado especificado.");
        }

        boolean solicitanteEGestor = gestorAtivo.getUtilizador() == solicitanteEfetivo;
        if (!solicitanteEGestor) {
            if (membroCanonico.getUtilizador() != solicitanteEfetivo || !membroCanonico.isAtivo()) {
                throw new IllegalStateException(
                        "Apenas o gestor ativo pode consultar o detalhe de outros membros ou histórico de participações.");
            }
        }

        return DetalheMembro.deCopiasProntas(
                this,
                copiarMembro(membroCanonico),
                isPapelGestor(membroCanonico.getPapelAgregado()),
                isAgregadoIndividualInterno(agregadoRegistado)
        );
    }

    // =========================================================================
    // D07 (UC50 e UC51 · Relatório v15) · Remover membro e sair do agregado
    // =========================================================================

    /**
     * Encerra todas as participações pendentes ou ativas da conta indicada como {@code Removido}.
     * As participações já encerradas permanecem no histórico. O método valida a lista inteira antes
     * de alterar qualquer participação, e não desativa agregados nem elimina dados financeiros.
     * É chamado pelo fluxo UC06 de {@link AuthService}.
     *
     * @param utilizador conta canónica registada em {@link AuthService}
     * @param estadoRemovido estado carregado do catálogo
     * @param agora instante comum de encerramento
     * @throws IllegalStateException se houver uma participação inconsistente, num estado inesperado,
     *                               ou se a conta for o único gestor ativo de um agregado partilhado
     */
    void encerrarParticipacoesDaConta(Utilizador utilizador, EstadoParticipacao estadoRemovido,
                                      LocalDateTime agora) {
        if (utilizador == null || estadoRemovido == null || agora == null) {
            throw new IllegalArgumentException(
                    "Utilizador, estado 'Removido' e instante de encerramento são obrigatórios.");
        }
        if (!EstadoParticipacao.DESIGNACAO_REMOVIDO.equalsIgnoreCase(estadoRemovido.getDesignacao())
                || estadoRemovido.getId() == null) {
            throw new IllegalArgumentException("O estado 'Removido' tem de vir carregado do catálogo.");
        }

        sincronizarRegistosAuth();
        List<MembroGerido> participacoesAEncerrar = new ArrayList<>();
        for (MembroGerido membro : membros) {
            if (membro.getUtilizador() != utilizador) {
                continue;
            }

            EstadoParticipacao estado = membro.getEstadoParticipacao();
            String designacao = estado == null ? null : estado.getDesignacao();
            if (EstadoParticipacao.DESIGNACAO_PENDENTE.equalsIgnoreCase(designacao)
                    || EstadoParticipacao.DESIGNACAO_ATIVA.equalsIgnoreCase(designacao)) {
                AuthService.validarParticipacaoParaRemocao(membro, agora);
                participacoesAEncerrar.add(membro);
            } else if (!EstadoParticipacao.DESIGNACAO_SAIU.equalsIgnoreCase(designacao)
                    && !EstadoParticipacao.DESIGNACAO_REMOVIDO.equalsIgnoreCase(designacao)) {
                throw new IllegalStateException(
                        "Uma participação da conta tem um estado que não pode ser encerrado com segurança.");
            }
        }

        for (MembroGerido membro : participacoesAEncerrar) {
            if (membro.isAtivo() && isPapelGestor(membro.getPapelAgregado())
                    && membro.getAgregado().isAtivo()
                    && !isAgregadoIndividualInterno(membro.getAgregado())
                    && contarGestoresAtivos(membro.getAgregado()) == 1) {
                throw new IllegalStateException(
                        "Não é possível eliminar esta conta enquanto for o único gestor ativo de um agregado partilhado. "
                                + "A gestão tem de ser transferida antes da eliminação.");
            }
        }

        for (MembroGerido membro : participacoesAEncerrar) {
            membro.registarSaidaInterno(copiarEstadoParticipacao(estadoRemovido), agora);
        }
    }

    boolean pertenceA(AuthService servicoAuth) {
        return this.authService == servicoAuth;
    }

    /**
     * Remove um membro de um agregado partilhado ativo, encerrando a sua participação com o estado
     * {@code Removido} e {@code dataSaida} igual ao instante atual do relógio (UC50 · Remover membro).
     * <p>
     * Regras garantidas:
     * <ul>
     *   <li>apenas o único {@code Gestor} adulto ativo do agregado pode remover membros (RN-11);</li>
     *   <li>o gestor não se pode remover a si próprio (RN-11);</li>
     *   <li>não é permitido remover membros de um agregado individual (RN-18);</li>
     *   <li>o membro-alvo deve corresponder a uma participação confiável e aberta ({@code Ativa} ou
     *       {@code Pendente}, sem {@code dataSaida}) pertencente exatamente ao agregado indicado;</li>
     *   <li>a data de saída respeita {@code data_saida >= data_entrada} ({@code ck_membro_datas});</li>
     *   <li>preserva o registo histórico em memória (RN-12);</li>
     *   <li>se o membro removido for uma {@code Crianca}, aplica eliminação lógica à respetiva conta
     *       {@link Utilizador} ({@code ativo = false}, RN-12);</li>
     *   <li>se o membro removido for um {@code Adulto}, mantém intactas a sua conta {@link Utilizador}
     *       ({@code ativo = true}) e o respetivo agregado individual (RN-18).</li>
     * </ul>
     *
     * @param agregado    agregado partilhado ativo
     * @param membroAlvo  participação aberta a remover (instância canónica ou cópia emitida por este serviço)
     * @param solicitante gestor adulto ativo com identidade confiável
     * @return cópia profunda defensiva da participação atualizada com estado {@code Removido} (sem palavra-passe)
     * @throws IllegalArgumentException se {@code agregado}, {@code membroAlvo} ou {@code solicitante} forem nulos
     * @throws IllegalStateException    se o serviço não tiver {@code estadoRemovido} configurado/válido, se o catálogo
     *                                  estiver corrompido, se o agregado não existir/estiver inativo ou for individual,
     *                                  se o solicitante não for confiável ou não for o gestor ativo, se o alvo não for
     *                                  confiável/pertencer a outro agregado/for o gestor/já estiver encerrado, ou se
     *                                  o instante atual for anterior à data de entrada
     */
    public Membro removerMembro(Agregado agregado, Membro membroAlvo, Utilizador solicitante) {
        validarCatalogo(true);
        EstadoParticipacao estadoRemocao = exigirEstadoRemovidoConfigurado();
        sincronizarRegistosAuth();
        if (agregado == null) {
            throw new IllegalArgumentException("O agregado é obrigatório.");
        }
        if (membroAlvo == null) {
            throw new IllegalArgumentException("O membro a remover é obrigatório.");
        }
        Utilizador solicitanteEfetivo = validarSolicitanteConfiavel(solicitante);
        Agregado agregadoRegistado = exigirAgregadoAtivo(agregado);
        if (isAgregadoIndividualInterno(agregadoRegistado)) {
            throw new IllegalStateException("Não é possível remover membros do agregado individual (RN-18).");
        }
        Membro gestorAtivo = validarEObterGestorAtivo(agregadoRegistado);
        exigirGestorAtivoNoAgregado(gestorAtivo, solicitanteEfetivo,
                "Apenas o gestor ativo do agregado pode remover membros (RN-11).");

        MembroGerido membroCanonico = procurarMembroConfiavel(membroAlvo);
        if (membroCanonico == null) {
            throw new IllegalStateException(
                    "O membro indicado não corresponde a uma participação confiável registada neste serviço.");
        }
        if (membroCanonico.getAgregado() == null
                || !mesmoAgregado(membroCanonico.getAgregado(), agregadoRegistado)) {
            throw new IllegalStateException("O membro indicado não pertence ao agregado especificado.");
        }
        if (membroCanonico == gestorAtivo || isPapelGestor(membroCanonico.getPapelAgregado())) {
            throw new IllegalStateException(
                    "O gestor ativo não se pode remover a si próprio do agregado (RN-11).");
        }
        if (!isParticipacaoAberta(membroCanonico)) {
            throw new IllegalStateException("A participação do membro já se encontra encerrada.");
        }

        LocalDateTime agora = LocalDateTime.now(relogio);
        if (agora.isBefore(membroCanonico.getDataEntrada())) {
            throw new IllegalStateException(
                    "A data de saída não pode ser anterior à data de entrada do membro (ck_membro_datas).");
        }

        membroCanonico.registarSaidaInterno(copiarEstadoParticipacao(estadoRemocao), agora);
        Utilizador utilizadorAlvo = membroCanonico.getUtilizador();
        if (utilizadorAlvo != null
                && utilizadorAlvo.getTipoUtilizador() != null
                && TipoUtilizador.DESIGNACAO_CRIANCA.equalsIgnoreCase(
                        utilizadorAlvo.getTipoUtilizador().getDesignacao())
                && utilizadorAlvo.isAtivo()) {
            utilizadorAlvo.desativar();
        }
        return copiarMembro(membroCanonico);
    }

    /**
     * Regista a saída voluntária de um membro adulto de um agregado partilhado ativo, encerrando a sua
     * participação com o estado {@code Saiu} e {@code dataSaida} igual ao instante atual do relógio
     * (UC51 · Sair do agregado).
     * <p>
     * Regras garantidas:
     * <ul>
     *   <li>não é permitido sair do agregado individual (RN-18);</li>
     *   <li>o {@code Gestor} ativo não pode sair do agregado, devendo eliminá-lo no UC47 (RN-11);</li>
     *   <li>uma {@code Crianca} não pode sair autonomamente do agregado, sendo gerida/removida pelo
     *       {@code Gestor} no UC50 (RN-18);</li>
     *   <li>o solicitante deve possuir uma participação aberta ({@code Ativa} ou {@code Pendente}, sem
     *       {@code dataSaida}) no agregado indicado;</li>
     *   <li>a data de saída respeita {@code data_saida >= data_entrada} ({@code ck_membro_datas});</li>
     *   <li>preserva o registo histórico em memória (RN-12) e mantém intactas a conta e o agregado
     *       individual do adulto (RN-18).</li>
     * </ul>
     *
     * @param agregado    agregado partilhado ativo do qual o membro pretende sair
     * @param solicitante membro adulto com identidade confiável e participação aberta no agregado
     * @return cópia profunda defensiva da participação atualizada com estado {@code Saiu} (sem palavra-passe)
     * @throws IllegalArgumentException se {@code agregado} ou {@code solicitante} forem nulos
     * @throws IllegalStateException    se o serviço não tiver {@code estadoSaiu} configurado/válido, se o catálogo
     *                                  estiver corrompido, se o agregado não existir/estiver inativo ou for individual,
     *                                  se o solicitante não for confiável/for gestor/criança/administrador/não-membro
     *                                  ou não tiver participação aberta, ou se o instante atual for anterior à entrada
     */
    public Membro sairDoAgregado(Agregado agregado, Utilizador solicitante) {
        validarCatalogo(true);
        EstadoParticipacao estadoSaida = exigirEstadoSaiuConfigurado();
        sincronizarRegistosAuth();
        if (agregado == null) {
            throw new IllegalArgumentException("O agregado é obrigatório.");
        }
        Utilizador solicitanteEfetivo = validarSolicitanteConfiavel(solicitante);
        Agregado agregadoRegistado = exigirAgregadoAtivo(agregado);
        if (isAgregadoIndividualInterno(agregadoRegistado)) {
            throw new IllegalStateException("Não é possível sair do agregado individual (RN-18).");
        }
        Membro gestorAtivo = validarEObterGestorAtivo(agregadoRegistado);
        if (gestorAtivo.getUtilizador() == solicitanteEfetivo) {
            throw new IllegalStateException(
                    "O gestor ativo não pode sair do agregado; para o encerrar deve eliminar o agregado (RN-11).");
        }

        String designacaoTipo = solicitanteEfetivo.getTipoUtilizador().getDesignacao();
        if (TipoUtilizador.DESIGNACAO_CRIANCA.equalsIgnoreCase(designacaoTipo)) {
            throw new IllegalStateException(
                    "Uma criança não pode sair autonomamente do agregado; apenas o gestor a pode remover (RN-18).");
        }
        if (TipoUtilizador.DESIGNACAO_ADMINISTRADOR.equalsIgnoreCase(designacaoTipo)) {
            throw new IllegalStateException("Um administrador não participa como membro de um agregado.");
        }

        MembroGerido participacao = procurarParticipacaoAberta(agregadoRegistado, solicitanteEfetivo);
        if (participacao == null) {
            throw new IllegalStateException("O utilizador não possui uma participação aberta neste agregado.");
        }
        if (isPapelGestor(participacao.getPapelAgregado())) {
            throw new IllegalStateException(
                    "O gestor ativo não pode sair do agregado; para o encerrar deve eliminar o agregado (RN-11).");
        }
        if (participacao.getPapelAgregado() != null
                && PapelAgregado.CRIANCA.equalsIgnoreCase(participacao.getPapelAgregado().getDesignacao())) {
            throw new IllegalStateException(
                    "Uma criança não pode sair autonomamente do agregado; apenas o gestor a pode remover (RN-18).");
        }

        LocalDateTime agora = LocalDateTime.now(relogio);
        if (agora.isBefore(participacao.getDataEntrada())) {
            throw new IllegalStateException(
                    "A data de saída não pode ser anterior à data de entrada do membro (ck_membro_datas).");
        }

        participacao.registarSaidaInterno(copiarEstadoParticipacao(estadoSaida), agora);
        return copiarMembro(participacao);
    }

    // =========================================================================
    // D07 (UC47 · Relatório v15) · Eliminar agregado (eliminação lógica RN-12)
    // =========================================================================

    /**
     * Elimina logicamente um agregado partilhado ativo ({@code ativo = false}, RN-12), preservando
     * todos os registos de {@link Agregado} e {@link Membro} em memória (UC47 · Eliminar agregado).
     * <p>
     * Regras garantidas:
     * <ul>
     *   <li>apenas o único {@code Gestor} adulto ativo do agregado pode eliminá-lo (RN-11);</li>
     *   <li>o agregado individual nunca pode ser eliminado através deste serviço (RN-18);</li>
     *   <li>funciona mesmo que o agregado ainda possua membros ativos, pendentes ou histórico;</li>
     *   <li>não apaga registos nem desativa contas {@link Utilizador} (adultos ou crianças), mantendo
     *       intactos os agregados individuais de todos os adultos (RN-12, RN-18);</li>
     *   <li>não exige {@code estadoSaiu} nem {@code estadoRemovido}, mantendo compatibilidade com os
     *       construtores da D05.</li>
     * </ul>
     *
     * @param agregado    agregado partilhado ativo a eliminar logicamente
     * @param solicitante gestor adulto ativo com identidade confiável
     * @return cópia profunda defensiva do agregado já desativado ({@code isAtivo() == false})
     * @throws IllegalArgumentException se {@code agregado} ou {@code solicitante} forem nulos
     * @throws IllegalStateException    se o catálogo estiver inválido, se o agregado não existir, já estiver
     *                                  inativo ou for individual (RN-18), se o solicitante não tiver identidade
     *                                  confiável ou não for o gestor ativo (RN-11), ou se a invariante de gestor
     *                                  único estiver violada
     */
    public Agregado eliminarAgregado(Agregado agregado, Utilizador solicitante) {
        Agregado agregadoRegistado = validarPreCondicoesEliminacao(agregado, solicitante);
        agregadoRegistado.desativar();
        return copiarAgregado(agregadoRegistado);
    }

    /**
     * Elimina logicamente um agregado partilhado ativo ({@code ativo = false}, RN-12) e cancela,
     * de forma atómica ("tudo ou nada"), os respetivos convites ainda {@code Pendente} através de
     * {@link ConviteService} (UC47 · Eliminar agregado, preparado para integração com D06).
     * <p>
     * Todas as pré-condições — incluindo o estado {@code Cancelado} ativo, a ausência de elementos nulos,
     * a pertença de todos os convites ao agregado alvo e a coerência temporal ({@code agora >= dataEnvio})
     * dos convites pendentes — são validadas antes de qualquer mutação no agregado ou nos convites.
     * Convites já em estado terminal ({@code Aceite}, {@code Recusado}, {@code Expirado}, {@code Cancelado})
     * permanecem inalterados; convites pendentes cujo prazo tenha expirado segundo o {@code conviteService}
     * transitam para {@code Expirado} sem bloquear a eliminação do agregado.
     *
     * @param agregado           agregado partilhado ativo a eliminar logicamente
     * @param solicitante        gestor adulto ativo com identidade confiável
     * @param convitesDoAgregado lista de convites associados ao agregado (pode ser vazia, mas não nula nem com nulos)
     * @param conviteService     serviço de convites usado para consultar validade e cancelar convites pendentes
     * @param estadoCancelado    estado de catálogo {@code Cancelado} ativo
     * @return cópia profunda defensiva do agregado já desativado ({@code isAtivo() == false})
     * @throws IllegalArgumentException se algum argumento obrigatório ou elemento da lista for nulo, ou se
     *                                  {@code estadoCancelado} não for o estado {@code Cancelado} ativo do catálogo
     * @throws IllegalStateException    se o catálogo estiver inválido, se o agregado não existir/estiver inativo/for
     *                                  individual (RN-18), se o solicitante não for confiável ou não for o gestor
     *                                  ativo (RN-11), se algum convite não pertencer ao agregado (ou este não tiver ID
     *                                  com lista não vazia), ou se o relógio for anterior à data de envio de um convite pendente
     */
    public Agregado eliminarAgregado(Agregado agregado, Utilizador solicitante,
                                     List<Convite> convitesDoAgregado,
                                     ConviteService conviteService,
                                     EstadoConvite estadoCancelado) {
        validarCatalogo(true);
        sincronizarRegistosAuth();
        if (agregado == null) {
            throw new IllegalArgumentException("O agregado é obrigatório.");
        }
        if (convitesDoAgregado == null) {
            throw new IllegalArgumentException("A lista de convites do agregado é obrigatória.");
        }
        if (conviteService == null) {
            throw new IllegalArgumentException("O serviço de convites é obrigatório.");
        }
        if (estadoCancelado == null
                || !EstadoConvite.CANCELADO.equals(estadoCancelado.getDesignacao())
                || !estadoCancelado.isAtivo()) {
            throw new IllegalArgumentException("Indica um estado de convite 'Cancelado' ativo do catálogo.");
        }
        for (Convite convite : convitesDoAgregado) {
            if (convite == null) {
                throw new IllegalArgumentException("A lista de convites não pode conter elementos nulos.");
            }
        }

        Agregado agregadoRegistado = validarPreCondicoesEliminacaoSemSincronizar(agregado, solicitante);
        LocalDateTime agora = LocalDateTime.now(relogio);

        List<Convite> pendentesParaCancelar = new ArrayList<>();
        Set<Convite> vistos = Collections.newSetFromMap(new IdentityHashMap<>());
        if (!convitesDoAgregado.isEmpty()) {
            Long agregadoId = agregadoRegistado.getId();
            if (agregadoId == null) {
                throw new IllegalStateException(
                        "O agregado não tem identificador atribuído para validar a pertença dos convites.");
            }
            for (Convite convite : convitesDoAgregado) {
                if (!agregadoId.equals(convite.getAgregadoId())) {
                    throw new IllegalStateException(
                            "Todos os convites indicados devem pertencer ao agregado a eliminar.");
                }
                if (convite.getEstado() == null) {
                    throw new IllegalStateException("O convite indicado não possui estado válido.");
                }
                if (EstadoConvite.PENDENTE.equals(convite.getEstado().getDesignacao()) && vistos.add(convite)) {
                    if (agora.isBefore(convite.getDataEnvio())) {
                        throw new IllegalStateException(
                                "A data atual não pode ser anterior à data de envio do convite.");
                    }
                    pendentesParaCancelar.add(convite);
                }
            }
        }

        // Passagem 1: atualizar validade de todos os convites pendentes antes de cancelar qualquer um,
        // garantindo que falhas no catálogo 'Expirado' do ConviteService abortam antes de qualquer cancelamento.
        List<Convite> aindaPendentes = new ArrayList<>();
        for (Convite convite : pendentesParaCancelar) {
            EstadoConvite estadoAtual = conviteService.consultarEstado(convite);
            if (EstadoConvite.PENDENTE.equals(estadoAtual.getDesignacao())) {
                aindaPendentes.add(convite);
            }
        }

        // Passagem 2: cancelar cada convite ainda pendente com cópia independente de estadoCancelado,
        // tolerando apenas a expiração ocorrida exatamente na fronteira dos 21 dias entre as duas passagens.
        for (Convite convite : aindaPendentes) {
            try {
                conviteService.cancelar(convite, copiarEstadoConvite(estadoCancelado));
            } catch (IllegalStateException e) {
                if (convite.getEstado() == null
                        || !EstadoConvite.EXPIRADO.equals(convite.getEstado().getDesignacao())) {
                    throw e;
                }
            }
        }

        agregadoRegistado.desativar();
        return copiarAgregado(agregadoRegistado);
    }

    /**
     * Obtém o único gestor adulto ativo de um agregado ativo.
     * Apenas membros com participação ativa no agregado ({@code Gestor}, {@code Membro} ou {@code Crianca})
     * e identidade confiável registada neste serviço têm permissão de consulta; não-membros (incluindo
     * {@code Administrador}), identidades externas/fabricadas, contas inativas/bloqueadas e membros históricos
     * ({@code Pendente}, {@code Saiu} ou {@code Removido}) são rejeitados.
     * A cópia devolvida omite credenciais ({@code palavraPasse == null}).
     *
     * @param agregado    agregado a consultar
     * @param solicitante utilizador ativo com identidade confiável que solicita a consulta
     * @return cópia profunda defensiva da participação ativa do gestor (sem palavra-passe)
     * @throws IllegalArgumentException se o agregado ou o solicitante forem nulos
     * @throws IllegalStateException    se o agregado não existir/estiver inativo, se o solicitante não tiver origem confiável
     *                                  ou não estiver ativo/autorizado, ou se não existir exatamente um gestor adulto ativo
     */
    public Membro obterGestorAtivo(Agregado agregado, Utilizador solicitante) {
        validarCatalogo(true);
        sincronizarRegistosAuth();
        Utilizador solicitanteCanonico = validarSolicitanteConfiavel(solicitante);
        Agregado agregadoRegistado = exigirAgregadoAtivo(agregado);
        exigirMembroAtivoNoAgregado(agregadoRegistado, solicitanteCanonico);
        Membro gestorAtivo = validarEObterGestorAtivo(agregadoRegistado);
        return copiarMembroParaSolicitante(gestorAtivo, solicitanteCanonico, gestorAtivo);
    }

    /**
     * Procura um agregado ativo registado pelo seu identificador persistente ({@code INT UNSIGNED}),
     * validando a identidade confiável e a autorização do utilizador solicitante.
     * Respeita a eliminação lógica e o controlo de acesso: exige um solicitante confiável e ativo;
     * para solicitantes confiáveis e ativos que não possuam participação ativa no agregado (ou quando o
     * agregado não existe/está inativo), devolve vazio para evitar enumeração de IDs.
     *
     * @param id          identificador positivo do agregado
     * @param solicitante utilizador ativo com identidade confiável que solicita a consulta
     * @return {@link Optional} com cópia defensiva do agregado ativo encontrado ou vazio se inacessível/inexistente
     * @throws IllegalArgumentException se {@code id} for nulo/fora do intervalo válido ou se {@code solicitante} for nulo
     * @throws IllegalStateException    se o solicitante não tiver origem confiável registada neste serviço, estiver
     *                                  inativo/bloqueado, se o catálogo estiver inválido ou se o agregado autorizado
     *                                  apresentar invariante de gestor corrompida
     */
    public Optional<Agregado> procurarPorId(Long id, Utilizador solicitante) {
        validarCatalogo(true);
        sincronizarRegistosAuth();
        ValidacaoId.validarObrigatorio(id, "O identificador do agregado é obrigatório.");
        Utilizador solicitanteCanonico = validarSolicitanteConfiavel(solicitante);
        for (Agregado agregado : agregados) {
            if (id.equals(agregado.getId())) {
                if (!agregado.isAtivo() || !temParticipacaoAtiva(agregado, solicitanteCanonico)) {
                    return Optional.empty();
                }
                validarEObterGestorAtivo(agregado);
                return Optional.of(copiarAgregado(agregado));
            }
        }
        return Optional.empty();
    }

    /**
     * Valida, junto da fonte de autoridade de participações deste serviço, que o {@link Membro}
     * indicado corresponde a uma participação confiável e ativa ({@code Ativa}, sem data de saída)
     * no {@link Agregado} especificado, com agregado, utilizador e tipo de utilizador ativos e conta
     * não bloqueada.
     * <p>
     * Rejeita participações fabricadas externamente (com ou sem identificador, mesmo que tenham estado
     * {@code Ativa} ou copiem o identificador de um membro real), participações de outros agregados,
     * participações pendentes ou encerradas ({@code Saiu}/{@code Removido}), agregados inativos e
     * contas inativas ou bloqueadas.
     *
     * @param membro   participação a validar (instância canónica ou cópia emitida por este serviço)
     * @param agregado agregado ativo ao qual a participação deve pertencer
     * @return cópia profunda defensiva da participação ativa validada (sem palavra-passe)
     * @throws IllegalArgumentException se {@code membro} ou {@code agregado} forem nulos
     * @throws IllegalStateException    se o catálogo estiver inválido, se o agregado não existir ou estiver
     *                                  inativo, se o membro não corresponder a uma participação confiável
     *                                  registada, não pertencer ao agregado, não estiver ativo, ou se a
     *                                  conta ou tipo do utilizador estiverem inativos ou bloqueados
     */
    public Membro validarParticipacaoAtiva(Membro membro, Agregado agregado) {
        validarCatalogo(true);
        sincronizarRegistosAuth();
        if (membro == null) {
            throw new IllegalArgumentException("O membro é obrigatório.");
        }
        if (agregado == null) {
            throw new IllegalArgumentException("O agregado é obrigatório.");
        }

        Agregado agregadoRegistado = exigirAgregadoAtivo(agregado);
        validarEObterGestorAtivo(agregadoRegistado);

        MembroGerido membroCanonico = procurarMembroConfiavel(membro);
        if (membroCanonico == null) {
            throw new IllegalStateException(
                    "O membro indicado não corresponde a uma participação confiável registada neste serviço.");
        }
        if (membroCanonico.getAgregado() == null
                || !mesmoAgregado(membroCanonico.getAgregado(), agregadoRegistado)) {
            throw new IllegalStateException("O membro indicado não pertence ao agregado especificado.");
        }
        if (!membroCanonico.isAtivo()) {
            throw new IllegalStateException("A participação do membro neste agregado não está ativa.");
        }
        validarUtilizadorAtivo(membroCanonico.getUtilizador());
        return copiarMembro(membroCanonico);
    }

    // =========================================================================
    // Auxiliares internos e validações
    // =========================================================================

    private void sincronizarRegistosAuth() {
        List<Utilizador> utilizadoresAuth = authService.listarUtilizadores();
        List<Agregado> agregadosAuth = authService.listarAgregados();
        List<Membro> membrosAuth = authService.listarMembros();

        int totalMembros = membrosAuth.size();
        if (indiceSincronizadoAuth > totalMembros) {
            throw new IllegalStateException(
                    "Estado incoerente no AuthService: o número de participações diminuiu após sincronização anterior.");
        }

        for (int i = indiceSincronizadoAuth; i < totalMembros; i++) {
            Membro membroOrigem = membrosAuth.get(i);
            if (membroOrigem == null) {
                throw new IllegalStateException(
                        "Estado incoerente no AuthService: participação individual nula.");
            }
            if (!(membroOrigem instanceof MembroGerido membroGestor) || !membroGestor.isGerido()) {
                throw new IllegalStateException(
                        "Estado incoerente no AuthService: a participação inicial não corresponde a um MembroGerido protegido.");
            }

            Utilizador titular = membroGestor.getUtilizador();
            Agregado agregadoIndividual = membroGestor.getAgregado();
            if (titular == null || agregadoIndividual == null) {
                throw new IllegalStateException(
                        "Estado incoerente no AuthService: participação individual sem titular ou agregado associado.");
            }
            if (!contemPorIdentidade(utilizadoresAuth, titular)) {
                throw new IllegalStateException(
                        "Estado incoerente no AuthService: o titular da participação individual não existe nas contas registadas.");
            }
            if (!contemPorIdentidade(agregadosAuth, agregadoIndividual)) {
                throw new IllegalStateException(
                        "Estado incoerente no AuthService: o agregado individual da participação não existe nos agregados registados.");
            }
            if (membroGestor.getConvite() != null) {
                throw new IllegalStateException(
                        "Estado incoerente no AuthService: a participação inicial do agregado individual não pode ter convite associado.");
            }
            EstadoParticipacao estadoIndividual = membroGestor.getEstadoParticipacao();
            String designacaoEstadoIndividual = estadoIndividual == null
                    ? null : estadoIndividual.getDesignacao();
            boolean gestorIndividualAtivo = membroGestor.isAtivo();
            boolean gestorIndividualRemovido = EstadoParticipacao.DESIGNACAO_REMOVIDO
                    .equalsIgnoreCase(designacaoEstadoIndividual)
                    && membroGestor.getDataSaida() != null;
            if ((!gestorIndividualAtivo && !gestorIndividualRemovido)
                    || !isPapelGestor(membroGestor.getPapelAgregado())) {
                throw new IllegalStateException(
                        "Estado incoerente no AuthService: a participação individual não está ativa como gestor nem foi removida com histórico.");
            }

            RegistoIndividual registoExistente = procurarRegistoIndividualPorUtilizador(titular);
            if (registoExistente != null) {
                if (registoExistente.agregado == agregadoIndividual
                        && registoExistente.membroGestor == membroGestor) {
                    indiceSincronizadoAuth = i + 1;
                    continue;
                }
                throw new IllegalStateException(
                        "Estado incoerente no AuthService: o titular já possui outro agregado individual registado.");
            }

            for (Agregado existente : agregados) {
                if (existente == agregadoIndividual) {
                    throw new IllegalStateException(
                            "Estado incoerente no AuthService: o agregado individual já se encontra registado.");
                }
                if (agregadoIndividual.getId() != null && agregadoIndividual.getId().equals(existente.getId())) {
                    throw new IllegalStateException(
                            "Estado incoerente no AuthService: colisão de identificador de agregado ("
                                    + agregadoIndividual.getId() + ").");
                }
            }

            if (membrosExternosRegistados.contains(membroGestor)) {
                throw new IllegalStateException(
                        "Estado incoerente no AuthService: a participação individual já se encontra registada.");
            }
            for (MembroGerido existente : membros) {
                if (existente == membroGestor) {
                    throw new IllegalStateException(
                            "Estado incoerente no AuthService: a participação individual já se encontra registada.");
                }
                if (membroGestor.getId() != null && membroGestor.getId().equals(existente.getId())) {
                    throw new IllegalStateException(
                            "Estado incoerente no AuthService: colisão de identificador de membro ("
                                    + membroGestor.getId() + ").");
                }
            }

            agregados.add(agregadoIndividual);
            membros.add(membroGestor);
            agregadosIndividuais.add(new RegistoIndividual(titular, agregadoIndividual, membroGestor));
            membrosExternosRegistados.add(membroGestor);
            indiceSincronizadoAuth = i + 1;
        }
    }

    private static <T> boolean contemPorIdentidade(List<T> lista, T alvo) {
        for (T elemento : lista) {
            if (elemento == alvo) {
                return true;
            }
        }
        return false;
    }

    private Utilizador exigirContaRegistadaComAgregadoIndividualAtivo(Utilizador gestor) {
        Utilizador contaRegistada = procurarUtilizadorRegistadoEmAuthConfiavel(gestor);
        if (contaRegistada == null) {
            throw new IllegalStateException(
                    "A conta do gestor não corresponde a uma identidade confiável registada no AuthService associado (RN-18).");
        }
        validarGestorAdulto(contaRegistada);
        RegistoIndividual registoIndividual = procurarRegistoIndividualPorUtilizador(contaRegistada);
        if (registoIndividual == null) {
            throw new IllegalStateException(
                    "O gestor indicado não possui um agregado individual registado (RN-18).");
        }
        if (!registoIndividual.agregado.isAtivo()) {
            throw new IllegalStateException(
                    "O agregado individual do gestor encontra-se inativo; não é possível criar um agregado (RN-18).");
        }
        Membro gestorIndividual = validarEObterGestorAtivo(registoIndividual.agregado);
        if (gestorIndividual.getUtilizador() != contaRegistada
                || gestorIndividual != registoIndividual.membroGestor) {
            throw new IllegalStateException(
                    "Invariante violada: o gestor ativo do agregado individual não corresponde ao titular.");
        }
        return contaRegistada;
    }

    private Utilizador procurarUtilizadorRegistadoEmAuthConfiavel(Utilizador alvo) {
        if (alvo == null || copiasUtilizadorEmitidas.contains(alvo)) {
            return null;
        }
        for (Utilizador registado : authService.listarUtilizadores()) {
            if (registado == alvo) {
                return registado;
            }
        }
        return null;
    }

    private Utilizador procurarUtilizadorEmMembrosConfiavel(Utilizador candidato) {
        if (candidato == null || copiasUtilizadorEmitidas.contains(candidato)) {
            return null;
        }
        for (MembroGerido membro : membros) {
            if (membro.getUtilizador() == candidato) {
                return membro.getUtilizador();
            }
        }
        return null;
    }

    private Utilizador procurarUtilizadorConfiavel(Utilizador alvo) {
        if (alvo == null || copiasUtilizadorEmitidas.contains(alvo)) {
            return null;
        }
        Utilizador registado = procurarUtilizadorRegistadoEmAuthConfiavel(alvo);
        if (registado != null) {
            return registado;
        }
        return procurarUtilizadorEmMembrosConfiavel(alvo);
    }

    private boolean existeColisaoIdComUtilizadorCanonico(Long id) {
        if (id == null) {
            return false;
        }
        for (Utilizador registado : authService.listarUtilizadores()) {
            if (id.equals(registado.getId())) {
                return true;
            }
        }
        for (MembroGerido membro : membros) {
            if (membro.getUtilizador() != null && id.equals(membro.getUtilizador().getId())) {
                return true;
            }
        }
        return false;
    }

    private Utilizador validarSolicitanteConfiavel(Utilizador solicitante) {
        if (solicitante == null) {
            throw new IllegalArgumentException("O utilizador é obrigatório.");
        }
        Utilizador canonico = procurarUtilizadorConfiavel(solicitante);
        if (canonico == null) {
            throw new IllegalStateException(
                    "O solicitante não corresponde a uma conta ou identidade confiável registada neste serviço.");
        }
        validarUtilizadorAtivo(canonico);
        return canonico;
    }

    private MembroGerido criarMembroGestorGerido(Utilizador gestor, Agregado agregado, LocalDateTime agora) {
        MembroGerido membro = new MembroGerido(gestor, agregado, papelGestor, estadoAtivo, agora);
        membro.marcarComoGerido();
        return membro;
    }

    private MembroGerido criarMembroGeridoDe(Membro origem, Agregado agregadoRegistado, Utilizador utilizadorEfetivo) {
        MembroGerido membro = new MembroGerido(
                origem.getId(),
                utilizadorEfetivo,
                agregadoRegistado,
                copiarPapelAgregado(origem.getPapelAgregado()),
                copiarEstadoParticipacao(origem.getEstadoParticipacao()),
                copiarConvite(origem.getConvite(), utilizadorEfetivo.getTipoUtilizador()),
                copiarTipoTrabalhador(origem.getTipoTrabalhador()),
                origem.getRendimentoMensal(),
                origem.getDataEntrada(),
                origem.getDataSaida()
        );
        membro.marcarComoGerido();
        return membro;
    }

    // =========================================================================
    // Cópias profundas defensivas (fronteira de leitura e retorno)
    // =========================================================================

    private Agregado copiarAgregado(Agregado original) {
        if (original == null) {
            return null;
        }
        Agregado canonico = copiasAgregadoParaCanonico.getOrDefault(original, original);
        Agregado copia = copiarAgregadoDestacado(original);
        copiasAgregadoParaCanonico.put(copia, canonico);
        return copia;
    }

    private Utilizador copiarUtilizador(Utilizador original) {
        if (original == null) {
            return null;
        }
        Utilizador copia = copiarUtilizadorDestacado(original);
        copiasUtilizadorEmitidas.add(copia);
        return copia;
    }

    private Membro copiarMembroParaSolicitante(Membro original, Utilizador solicitanteEfetivo, Membro gestorAtivo) {
        if (original == null) {
            return null;
        }
        boolean acessoCompleto = (gestorAtivo != null && gestorAtivo.getUtilizador() == solicitanteEfetivo)
                || original.getUtilizador() == solicitanteEfetivo;
        return acessoCompleto ? copiarMembro(original) : copiarMembroSemDadosPrivados(original);
    }

    private Membro copiarMembroSemDadosPrivados(Membro original) {
        if (original == null) {
            return null;
        }
        Membro canonico = copiasMembroParaCanonico.getOrDefault(original, original);
        Utilizador utilizadorCopia = copiarUtilizador(original.getUtilizador());
        Agregado agregadoCopia = copiarAgregado(original.getAgregado());
        Membro copia = construirCopiaMembro(original, utilizadorCopia, agregadoCopia, false);
        copiasMembroParaCanonico.put(copia, canonico);
        return copia;
    }

    private Membro copiarMembro(Membro original) {
        if (original == null) {
            return null;
        }
        Membro canonico = copiasMembroParaCanonico.getOrDefault(original, original);
        Utilizador utilizadorCopia = copiarUtilizador(original.getUtilizador());
        Agregado agregadoCopia = copiarAgregado(original.getAgregado());
        Membro copia = construirCopiaMembro(original, utilizadorCopia, agregadoCopia, true);
        copiasMembroParaCanonico.put(copia, canonico);
        if (copia.getConvite() != null) {
            convitesExternosRegistados.add(copia.getConvite());
        }
        return copia;
    }

    private static Agregado copiarAgregadoDestacado(Agregado original) {
        if (original == null) {
            return null;
        }
        return new Agregado(
                original.getId(),
                original.getNome(),
                original.getDataCriacao(),
                original.isAtivo()
        );
    }

    private static TipoUtilizador copiarTipoUtilizador(TipoUtilizador original) {
        if (original == null) {
            return null;
        }
        if (original.getDesignacao() != null && original.getDescricao() != null) {
            return new TipoUtilizador(
                    original.getId(),
                    original.getDesignacao(),
                    original.getDescricao(),
                    original.isAtivo()
            );
        }
        TipoUtilizador copia = new TipoUtilizador();
        if (original.getId() != null) {
            copia.setId(original.getId());
        }
        if (original.getDesignacao() != null) {
            copia.setDesignacao(original.getDesignacao());
        }
        if (original.getDescricao() != null) {
            copia.setDescricao(original.getDescricao());
        }
        copia.setAtivo(original.isAtivo());
        return copia;
    }

    private static Utilizador copiarUtilizadorDestacado(Utilizador original) {
        if (original == null) {
            return null;
        }
        TipoUtilizador tipoCopia = copiarTipoUtilizador(original.getTipoUtilizador());
        Utilizador copia = new Utilizador();
        if (original.getId() != null) {
            copia.setId(original.getId());
        }
        if (tipoCopia != null) {
            copia.setTipoUtilizador(tipoCopia);
        }
        if (original.getNome() != null) {
            copia.setNome(original.getNome());
        }
        if (original.getEmail() != null) {
            copia.setEmail(original.getEmail());
        }
        copia.setNif(original.getNif());
        // Nunca copiar palavraPasse (hash PBKDF2) para cópias devolvidas pela API pública.
        if (original.getDataRegisto() != null) {
            copia.setDataRegisto(original.getDataRegisto());
        }
        copia.setUltimoLogin(original.getUltimoLogin());
        copia.setTentativasFalhadas(original.getTentativasFalhadas());
        copia.setBloqueado(original.isBloqueado());
        copia.setDataBloqueio(original.getDataBloqueio());
        copia.setAtivo(original.isAtivo());
        return copia;
    }

    private static PapelAgregado copiarPapelAgregado(PapelAgregado original) {
        if (original == null) {
            return null;
        }
        return new PapelAgregado(
                original.getId(),
                original.getDesignacao(),
                original.getDescricao()
        );
    }

    private static EstadoParticipacao copiarEstadoParticipacao(EstadoParticipacao original) {
        if (original == null) {
            return null;
        }
        if (original.getDesignacao() != null && original.getDescricao() != null) {
            return new EstadoParticipacao(
                    original.getId(),
                    original.getDesignacao(),
                    original.getDescricao()
            );
        }
        EstadoParticipacao copia = new EstadoParticipacao();
        if (original.getId() != null) {
            copia.setId(original.getId());
        }
        if (original.getDesignacao() != null) {
            copia.setDesignacao(original.getDesignacao());
        }
        if (original.getDescricao() != null) {
            copia.setDescricao(original.getDescricao());
        }
        return copia;
    }

    private static TipoTrabalhador copiarTipoTrabalhador(TipoTrabalhador original) {
        if (original == null) {
            return null;
        }
        if (original.getDesignacao() != null && original.getDescricao() != null) {
            return new TipoTrabalhador(
                    original.getId(),
                    original.getDesignacao(),
                    original.getDescricao()
            );
        }
        TipoTrabalhador copia = new TipoTrabalhador();
        if (original.getId() != null) {
            copia.setId(original.getId());
        }
        if (original.getDesignacao() != null) {
            copia.setDesignacao(original.getDesignacao());
        }
        if (original.getDescricao() != null) {
            copia.setDescricao(original.getDescricao());
        }
        return copia;
    }

    private static EstadoConvite copiarEstadoConvite(EstadoConvite original) {
        if (original == null) {
            return null;
        }
        return new EstadoConvite(
                original.getId(),
                original.getDesignacao(),
                original.getDescricao(),
                original.isAtivo()
        );
    }

    private Convite copiarConviteRastreado(Convite original, TipoUtilizador tipoAssociado) {
        Convite copia = copiarConvite(original, tipoAssociado);
        if (copia != null) {
            convitesExternosRegistados.add(copia);
        }
        return copia;
    }

    private static Convite copiarConvite(Convite original, TipoUtilizador tipoAssociado) {
        if (original == null) {
            return null;
        }
        String designacaoTipo = resolverDesignacaoTipoConvite(tipoAssociado);
        String descricaoTipo = (tipoAssociado != null
                && tipoAssociado.getDescricao() != null
                && !tipoAssociado.getDescricao().isBlank()
                && designacaoTipo.equalsIgnoreCase(tipoAssociado.getDesignacao()))
                ? tipoAssociado.getDescricao()
                : "Tipo de utilizador do convite";
        TipoUtilizador tipoConvite = new TipoUtilizador(
                original.getTipoUtilizadorId(),
                designacaoTipo,
                descricaoTipo,
                true
        );
        return new Convite(
                original.getId(),
                original.getAgregadoId(),
                tipoConvite,
                copiarEstadoConvite(original.getEstado()),
                original.getEmail(),
                original.getDataEnvio(),
                original.getDataResposta()
        );
    }

    private static String resolverDesignacaoTipoConvite(TipoUtilizador tipoAssociado) {
        if (tipoAssociado != null
                && TipoUtilizador.DESIGNACAO_CRIANCA.equalsIgnoreCase(tipoAssociado.getDesignacao())) {
            return TipoUtilizador.DESIGNACAO_CRIANCA;
        }
        return TipoUtilizador.DESIGNACAO_ADULTO;
    }

    private static Membro copiarMembroDestacado(Membro original) {
        if (original == null) {
            return null;
        }
        return construirCopiaMembro(
                original,
                copiarUtilizadorDestacado(original.getUtilizador()),
                copiarAgregadoDestacado(original.getAgregado()),
                true
        );
    }

    private static Membro construirCopiaMembro(Membro original, Utilizador utilizadorCopia,
                                               Agregado agregadoCopia, boolean incluirDadosPrivados) {
        PapelAgregado papelCopia = copiarPapelAgregado(original.getPapelAgregado());
        EstadoParticipacao estadoCopia = copiarEstadoParticipacao(original.getEstadoParticipacao());
        TipoUtilizador tipoUtilizador = (utilizadorCopia != null) ? utilizadorCopia.getTipoUtilizador() : null;
        Convite conviteCopia = incluirDadosPrivados ? copiarConvite(original.getConvite(), tipoUtilizador) : null;
        TipoTrabalhador tipoTrabalhadorCopia = incluirDadosPrivados
                ? copiarTipoTrabalhador(original.getTipoTrabalhador())
                : null;
        BigDecimal rendimentoCopia = incluirDadosPrivados ? original.getRendimentoMensal() : null;

        if (utilizadorCopia != null
                && agregadoCopia != null
                && papelCopia != null
                && estadoCopia != null
                && original.getDataEntrada() != null) {
            return new Membro(
                    original.getId(),
                    utilizadorCopia,
                    agregadoCopia,
                    papelCopia,
                    estadoCopia,
                    conviteCopia,
                    tipoTrabalhadorCopia,
                    rendimentoCopia,
                    original.getDataEntrada(),
                    original.getDataSaida()
            );
        }
        Membro copia = new Membro();
        if (original.getId() != null) {
            copia.setId(original.getId());
        }
        if (utilizadorCopia != null) {
            copia.setUtilizador(utilizadorCopia);
        }
        if (agregadoCopia != null) {
            copia.setAgregado(agregadoCopia);
        }
        if (papelCopia != null) {
            copia.setPapelAgregado(papelCopia);
        }
        if (estadoCopia != null) {
            copia.setEstadoParticipacao(estadoCopia);
        }
        if (conviteCopia != null) {
            copia.setConvite(conviteCopia);
        }
        copia.setTipoTrabalhador(tipoTrabalhadorCopia);
        copia.setRendimentoMensal(rendimentoCopia);
        if (original.getDataEntrada() != null) {
            copia.setDataEntrada(original.getDataEntrada());
        }
        if (original.getDataSaida() != null) {
            copia.setDataSaida(original.getDataSaida());
        }
        return copia;
    }

    private Agregado exigirAgregadoAtivo(Agregado agregado) {
        if (agregado == null) {
            throw new IllegalArgumentException("O agregado é obrigatório.");
        }
        Agregado registado = procurarAgregadoRegistado(agregado);
        if (registado == null) {
            throw new IllegalStateException("O agregado indicado não está registado neste serviço.");
        }
        if (!registado.isAtivo()) {
            throw new IllegalStateException("O agregado indicado encontra-se inativo.");
        }
        return registado;
    }

    private void exigirMembroAtivoNoAgregado(Agregado agregado, Utilizador solicitante) {
        if (!temParticipacaoAtiva(agregado, solicitante)) {
            throw new IllegalStateException(
                    "O utilizador não tem permissão para consultar este agregado por não ser membro ativo.");
        }
    }

    private static void exigirGestorAtivoNoAgregado(Membro gestorAtivo, Utilizador solicitante, String mensagem) {
        if (gestorAtivo == null || gestorAtivo.getUtilizador() != solicitante) {
            throw new IllegalStateException(mensagem);
        }
    }

    private static boolean isParticipacaoAberta(Membro membro) {
        if (membro == null || membro.getDataSaida() != null || membro.getEstadoParticipacao() == null) {
            return false;
        }
        String designacao = membro.getEstadoParticipacao().getDesignacao();
        return EstadoParticipacao.DESIGNACAO_ATIVA.equalsIgnoreCase(designacao)
                || EstadoParticipacao.DESIGNACAO_PENDENTE.equalsIgnoreCase(designacao);
    }

    private static boolean correspondeAoEstado(Membro membro, String designacaoEsperada) {
        if (membro == null || membro.getEstadoParticipacao() == null) {
            return false;
        }
        String designacaoMembro = membro.getEstadoParticipacao().getDesignacao();
        if (!designacaoEsperada.equalsIgnoreCase(designacaoMembro)) {
            return false;
        }
        if (EstadoParticipacao.DESIGNACAO_ATIVA.equalsIgnoreCase(designacaoEsperada)
                || EstadoParticipacao.DESIGNACAO_PENDENTE.equalsIgnoreCase(designacaoEsperada)) {
            return membro.getDataSaida() == null;
        }
        return true;
    }

    private static String validarDesignacaoEstadoParticipacao(EstadoParticipacao estado) {
        if (estado == null || estado.getDesignacao() == null || estado.getDesignacao().isBlank()) {
            throw new IllegalArgumentException("O estado de participação é obrigatório.");
        }
        String designacao = estado.getDesignacao().trim();
        if (EstadoParticipacao.DESIGNACAO_PENDENTE.equalsIgnoreCase(designacao)
                || EstadoParticipacao.DESIGNACAO_ATIVA.equalsIgnoreCase(designacao)
                || EstadoParticipacao.DESIGNACAO_SAIU.equalsIgnoreCase(designacao)
                || EstadoParticipacao.DESIGNACAO_REMOVIDO.equalsIgnoreCase(designacao)) {
            return designacao;
        }
        throw new IllegalArgumentException(
                "Estado de participação desconhecido: '" + designacao + "'.");
    }

    private Agregado validarPreCondicoesEliminacao(Agregado agregado, Utilizador solicitante) {
        validarCatalogo(true);
        sincronizarRegistosAuth();
        if (agregado == null) {
            throw new IllegalArgumentException("O agregado é obrigatório.");
        }
        return validarPreCondicoesEliminacaoSemSincronizar(agregado, solicitante);
    }

    private Agregado validarPreCondicoesEliminacaoSemSincronizar(Agregado agregado, Utilizador solicitante) {
        Utilizador solicitanteEfetivo = validarSolicitanteConfiavel(solicitante);
        Agregado agregadoRegistado = exigirAgregadoAtivo(agregado);
        if (isAgregadoIndividualInterno(agregadoRegistado)) {
            throw new IllegalStateException("Não é possível eliminar o agregado individual (RN-18).");
        }
        Membro gestorAtivo = validarEObterGestorAtivo(agregadoRegistado);
        exigirGestorAtivoNoAgregado(gestorAtivo, solicitanteEfetivo,
                "Apenas o gestor ativo do agregado pode eliminar o agregado (RN-11).");
        return agregadoRegistado;
    }

    private EstadoParticipacao exigirEstadoRemovidoConfigurado() {
        if (estadoRemovido == null
                || !EstadoParticipacao.DESIGNACAO_REMOVIDO.equalsIgnoreCase(estadoRemovido.getDesignacao())) {
            throw new IllegalStateException(
                    "O serviço não foi configurado com um estado de participação 'Removido' válido do catálogo.");
        }
        return estadoRemovido;
    }

    private EstadoParticipacao exigirEstadoSaiuConfigurado() {
        if (estadoSaiu == null
                || !EstadoParticipacao.DESIGNACAO_SAIU.equalsIgnoreCase(estadoSaiu.getDesignacao())) {
            throw new IllegalStateException(
                    "O serviço não foi configurado com um estado de participação 'Saiu' válido do catálogo.");
        }
        return estadoSaiu;
    }

    private MembroGerido procurarMembroConfiavel(Membro alvo) {
        if (alvo == null) {
            return null;
        }
        Membro candidato = copiasMembroParaCanonico.containsKey(alvo)
                ? copiasMembroParaCanonico.get(alvo)
                : alvo;
        if (candidato == null) {
            return null;
        }
        for (MembroGerido membro : membros) {
            if (membro == candidato) {
                return membro;
            }
        }
        return null;
    }

    private MembroGerido procurarParticipacaoAberta(Agregado agregado, Utilizador utilizadorCanonico) {
        if (utilizadorCanonico == null) {
            return null;
        }
        MembroGerido encontrada = null;
        for (MembroGerido membro : membros) {
            if (membro.getAgregado() != null
                    && mesmoAgregado(membro.getAgregado(), agregado)
                    && membro.getUtilizador() == utilizadorCanonico
                    && isParticipacaoAberta(membro)) {
                if (encontrada != null) {
                    throw new IllegalStateException(
                            "Invariante violada: o utilizador possui mais do que uma participação aberta neste agregado.");
                }
                encontrada = membro;
            }
        }
        return encontrada;
    }

    private Membro validarEObterGestorAtivo(Agregado agregado) {
        return validarEObterGestorAtivo(agregado, membros);
    }

    private Membro validarEObterGestorAtivo(Agregado agregado, List<? extends Membro> participacoes) {
        Membro gestorEncontrado = null;
        for (Membro membro : participacoes) {
            if (membro.getAgregado() != null
                    && mesmoAgregado(membro.getAgregado(), agregado)
                    && membro.isAtivo()
                    && isPapelGestor(membro.getPapelAgregado())) {
                if (gestorEncontrado != null) {
                    throw new IllegalStateException(
                            "Invariante violada: o agregado possui mais do que um gestor ativo.");
                }
                gestorEncontrado = membro;
            }
        }
        if (gestorEncontrado == null) {
            throw new IllegalStateException("Invariante violada: o agregado não possui um gestor ativo.");
        }
        if (!isGestorAdultoElegivel(gestorEncontrado.getUtilizador())) {
            throw new IllegalStateException(
                    "Invariante violada: o gestor ativo do agregado não cumpre os requisitos de utilizador adulto ativo.");
        }
        return gestorEncontrado;
    }

    private int contarGestoresAtivos(Agregado agregado) {
        int quantidade = 0;
        for (MembroGerido membro : membros) {
            if (membro.getAgregado() != null
                    && mesmoAgregado(membro.getAgregado(), agregado)
                    && membro.isAtivo()
                    && isPapelGestor(membro.getPapelAgregado())) {
                quantidade++;
            }
        }
        return quantidade;
    }

    private List<Membro> obterMembrosAtivosInterno(Agregado agregado) {
        List<Membro> ativos = new ArrayList<>();
        for (Membro membro : membros) {
            if (membro.getAgregado() != null
                    && mesmoAgregado(membro.getAgregado(), agregado)
                    && membro.isAtivo()) {
                ativos.add(membro);
            }
        }
        return ativos;
    }

    private boolean temParticipacaoAtiva(Agregado agregado, Utilizador utilizadorCanonico) {
        if (utilizadorCanonico == null) {
            return false;
        }
        for (Membro membro : membros) {
            if (membro.getAgregado() != null
                    && mesmoAgregado(membro.getAgregado(), agregado)
                    && membro.getUtilizador() == utilizadorCanonico
                    && membro.isAtivo()) {
                return true;
            }
        }
        return false;
    }

    private boolean temParticipacaoAtivaComoGestor(Agregado agregado, Utilizador utilizadorCanonico) {
        if (utilizadorCanonico == null) {
            return false;
        }
        for (Membro membro : membros) {
            if (membro.getAgregado() != null
                    && mesmoAgregado(membro.getAgregado(), agregado)
                    && membro.getUtilizador() == utilizadorCanonico
                    && membro.isAtivo()
                    && isPapelGestor(membro.getPapelAgregado())) {
                return true;
            }
        }
        return false;
    }

    private Agregado procurarAgregadoRegistado(Agregado alvo) {
        if (alvo == null) {
            return null;
        }
        Agregado canonicoDeCopia = copiasAgregadoParaCanonico.get(alvo);
        if (canonicoDeCopia != null) {
            for (Agregado agregado : agregados) {
                if (agregado == canonicoDeCopia) {
                    return agregado;
                }
            }
        }
        for (Agregado agregado : agregados) {
            if (mesmoAgregado(agregado, alvo)) {
                return agregado;
            }
        }
        return null;
    }

    private MembroGerido procurarMembroRegistado(Membro alvo) {
        if (alvo == null) {
            return null;
        }
        Membro canonicoDeCopia = copiasMembroParaCanonico.get(alvo);
        if (canonicoDeCopia != null) {
            for (MembroGerido membro : membros) {
                if (membro == canonicoDeCopia) {
                    return membro;
                }
            }
        }
        for (MembroGerido membro : membros) {
            if (mesmoMembro(membro, alvo)) {
                return membro;
            }
        }
        return null;
    }

    private boolean contemMembro(Membro alvo) {
        return procurarMembroRegistado(alvo) != null;
    }

    private RegistoIndividual procurarRegistoIndividualPorUtilizador(Utilizador utilizadorCanonico) {
        if (utilizadorCanonico == null) {
            return null;
        }
        for (RegistoIndividual registo : agregadosIndividuais) {
            if (registo.titular == utilizadorCanonico) {
                return registo;
            }
        }
        return null;
    }

    private boolean isAgregadoIndividualInterno(Agregado agregado) {
        Agregado alvoResolvido = copiasAgregadoParaCanonico.getOrDefault(agregado, agregado);
        for (RegistoIndividual registo : agregadosIndividuais) {
            if (mesmoAgregado(registo.agregado, alvoResolvido)) {
                return true;
            }
        }
        return false;
    }

    private void validarCatalogo(boolean erroComoEstado) {
        validarCatalogo(papelGestor, estadoAtivo, estadoSaiu, estadoRemovido, false, erroComoEstado);
    }

    private static void validarCatalogo(PapelAgregado papelGestor, EstadoParticipacao estadoAtivo,
                                        EstadoParticipacao estadoSaiu, EstadoParticipacao estadoRemovido,
                                        boolean exigirEstadosFinais, boolean erroComoEstado) {
        if (papelGestor == null || !PapelAgregado.GESTOR.equalsIgnoreCase(papelGestor.getDesignacao())) {
            lancarErroCatalogo("Indica o papel 'Gestor' do catálogo.", erroComoEstado);
        }
        if (estadoAtivo == null || !EstadoParticipacao.DESIGNACAO_ATIVA.equalsIgnoreCase(estadoAtivo.getDesignacao())) {
            lancarErroCatalogo("Indica o estado de participação 'Ativa' do catálogo.", erroComoEstado);
        }
        if (exigirEstadosFinais || estadoSaiu != null) {
            if (estadoSaiu == null
                    || !EstadoParticipacao.DESIGNACAO_SAIU.equalsIgnoreCase(estadoSaiu.getDesignacao())) {
                lancarErroCatalogo("Indica o estado de participação 'Saiu' do catálogo.", erroComoEstado);
            }
        }
        if (exigirEstadosFinais || estadoRemovido != null) {
            if (estadoRemovido == null
                    || !EstadoParticipacao.DESIGNACAO_REMOVIDO.equalsIgnoreCase(estadoRemovido.getDesignacao())) {
                lancarErroCatalogo("Indica o estado de participação 'Removido' do catálogo.", erroComoEstado);
            }
        }
    }

    private static void lancarErroCatalogo(String mensagem, boolean erroComoEstado) {
        if (erroComoEstado) {
            throw new IllegalStateException(mensagem);
        }
        throw new IllegalArgumentException(mensagem);
    }

    private static void validarUtilizadorAtivo(Utilizador utilizador) {
        if (utilizador == null) {
            throw new IllegalArgumentException("O utilizador é obrigatório.");
        }
        TipoUtilizador tipo = utilizador.getTipoUtilizador();
        if (tipo == null) {
            throw new IllegalArgumentException("O tipo de utilizador é obrigatório.");
        }
        if (tipo.getDesignacao() == null || tipo.getDesignacao().isBlank()) {
            throw new IllegalArgumentException("A designação do tipo de utilizador é obrigatória.");
        }
        if (!tipo.isAtivo()) {
            throw new IllegalStateException("O tipo de utilizador associado não está ativo.");
        }
        if (!utilizador.isAtivo()) {
            throw new IllegalStateException("A conta de utilizador não está ativa.");
        }
        if (utilizador.isBloqueado()) {
            throw new IllegalStateException("A conta de utilizador está bloqueada.");
        }
    }

    private static void validarGestorAdulto(Utilizador utilizador) {
        if (utilizador == null) {
            throw new IllegalArgumentException("O utilizador gestor é obrigatório.");
        }
        TipoUtilizador tipo = utilizador.getTipoUtilizador();
        if (tipo == null) {
            throw new IllegalArgumentException("O tipo de utilizador do gestor é obrigatório.");
        }
        if (!TipoUtilizador.DESIGNACAO_ADULTO.equalsIgnoreCase(tipo.getDesignacao())) {
            throw new IllegalArgumentException(
                    "Apenas utilizadores do tipo 'Adulto' podem criar ou gerir um agregado.");
        }
        if (!tipo.isAtivo()) {
            throw new IllegalStateException("O tipo de utilizador 'Adulto' não está ativo.");
        }
        if (!utilizador.isAtivo()) {
            throw new IllegalStateException("A conta do gestor não está ativa.");
        }
        if (utilizador.isBloqueado()) {
            throw new IllegalStateException("A conta do gestor está bloqueada.");
        }
    }

    private static boolean isGestorAdultoElegivel(Utilizador utilizador) {
        if (utilizador == null || !utilizador.isAtivo() || utilizador.isBloqueado()) {
            return false;
        }
        TipoUtilizador tipo = utilizador.getTipoUtilizador();
        return tipo != null
                && tipo.isAtivo()
                && TipoUtilizador.DESIGNACAO_ADULTO.equalsIgnoreCase(tipo.getDesignacao());
    }

    private static void validarCompatibilidadeTipoEPapel(Utilizador utilizador, PapelAgregado papel) {
        String designacaoTipo = utilizador.getTipoUtilizador().getDesignacao();
        String designacaoPapel = papel.getDesignacao();

        if (TipoUtilizador.DESIGNACAO_ADMINISTRADOR.equalsIgnoreCase(designacaoTipo)) {
            throw new IllegalArgumentException("Um administrador não pode participar como membro de um agregado.");
        }
        if (PapelAgregado.GESTOR.equalsIgnoreCase(designacaoPapel)
                || PapelAgregado.MEMBRO.equalsIgnoreCase(designacaoPapel)) {
            if (!TipoUtilizador.DESIGNACAO_ADULTO.equalsIgnoreCase(designacaoTipo)) {
                throw new IllegalArgumentException(
                        "O papel '" + designacaoPapel + "' exige um utilizador do tipo 'Adulto'.");
            }
            return;
        }
        if (PapelAgregado.CRIANCA.equalsIgnoreCase(designacaoPapel)) {
            if (!TipoUtilizador.DESIGNACAO_CRIANCA.equalsIgnoreCase(designacaoTipo)) {
                throw new IllegalArgumentException("O papel 'Crianca' exige um utilizador do tipo 'Crianca'.");
            }
            return;
        }
        throw new IllegalArgumentException("Papel de agregado desconhecido: " + designacaoPapel + ".");
    }

    private static boolean isPapelGestor(PapelAgregado papel) {
        return papel != null && PapelAgregado.GESTOR.equalsIgnoreCase(papel.getDesignacao());
    }

    private static boolean mesmoAgregado(Agregado a, Agregado b) {
        return a == b || (a != null && b != null && a.getId() != null && a.getId().equals(b.getId()));
    }

    private static boolean mesmoMembro(Membro a, Membro b) {
        return a == b || (a != null && b != null && a.getId() != null && a.getId().equals(b.getId()));
    }

    // =========================================================================
    // Classes internas auxiliares e DTOs imutáveis
    // =========================================================================

    private static final class RegistoIndividual {
        private final Utilizador titular;
        private final Agregado agregado;
        private final MembroGerido membroGestor;

        private RegistoIndividual(Utilizador titular, Agregado agregado, MembroGerido membroGestor) {
            this.titular = titular;
            this.agregado = agregado;
            this.membroGestor = membroGestor;
        }
    }

    /**
     * Resultado imutável da criação ou registo de um agregado (UC42 / agregado individual),
     * agrupando o {@link Agregado}, a participação de {@link Membro} gestor e se é individual.
     */
    public static final class ResultadoCriacaoAgregado {

        private final AgregadoService servicoOrigem;
        private final Agregado agregado;
        private final Membro membroGestor;
        private final boolean individual;

        /**
         * Constrói o resultado da criação ou registo de um agregado.
         *
         * @param agregado     agregado criado ou registado
         * @param membroGestor participação inicial de gestor ativo
         * @param individual   {@code true} se for o agregado individual do utilizador
         * @throws IllegalArgumentException se {@code agregado} ou {@code membroGestor} forem nulos
         */
        public ResultadoCriacaoAgregado(Agregado agregado, Membro membroGestor, boolean individual) {
            if (agregado == null || membroGestor == null) {
                throw new IllegalArgumentException(
                        "Agregado e membro gestor são obrigatórios no resultado da criação.");
            }
            this.servicoOrigem = null;
            this.agregado = copiarAgregadoDestacado(agregado);
            this.membroGestor = copiarMembroDestacado(membroGestor);
            this.individual = individual;
        }

        private ResultadoCriacaoAgregado(AgregadoService servicoOrigem, Agregado agregadoCopia,
                                         Membro membroGestorCopia, boolean individual) {
            this.servicoOrigem = servicoOrigem;
            this.agregado = agregadoCopia;
            this.membroGestor = membroGestorCopia;
            this.individual = individual;
        }

        private static ResultadoCriacaoAgregado deCopiasProntas(AgregadoService servicoOrigem,
                                                                Agregado agregadoCopia,
                                                                Membro membroGestorCopia,
                                                                boolean individual) {
            return new ResultadoCriacaoAgregado(servicoOrigem, agregadoCopia, membroGestorCopia, individual);
        }

        /**
         * Devolve uma cópia profunda defensiva do agregado criado ou registado.
         *
         * @return cópia profunda do agregado associado
         */
        public Agregado getAgregado() {
            return (servicoOrigem != null)
                    ? servicoOrigem.copiarAgregado(agregado)
                    : copiarAgregadoDestacado(agregado);
        }

        /**
         * Devolve uma cópia profunda defensiva da participação de gestor ativo associada ao agregado.
         *
         * @return cópia profunda do membro gestor
         */
        public Membro getMembroGestor() {
            return (servicoOrigem != null)
                    ? servicoOrigem.copiarMembro(membroGestor)
                    : copiarMembroDestacado(membroGestor);
        }

        /**
         * Indica se este agregado é o agregado individual do utilizador.
         *
         * @return {@code true} se for agregado individual; {@code false} caso contrário
         */
        public boolean isIndividual() {
            return individual;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (!(obj instanceof ResultadoCriacaoAgregado outro)) {
                return false;
            }
            return individual == outro.individual
                    && Objects.equals(agregado, outro.agregado)
                    && Objects.equals(membroGestor, outro.membroGestor);
        }

        @Override
        public int hashCode() {
            return Objects.hash(agregado, membroGestor, individual);
        }

        @Override
        public String toString() {
            return "ResultadoCriacaoAgregado{"
                    + "agregado=" + agregado
                    + ", membroGestor=" + membroGestor
                    + ", individual=" + individual
                    + '}';
        }
    }

    /**
     * Vista imutável de detalhe de um agregado ativo (UC46), incluindo o gestor ativo,
     * a lista imutável de membros ativos e a indicação de agregado individual.
     */
    public static final class DetalheAgregado {

        private final AgregadoService servicoOrigem;
        private final Agregado agregado;
        private final Membro gestorAtivo;
        private final List<Membro> membrosAtivos;
        private final boolean individual;

        /**
         * Constrói o detalhe imutável de um agregado ativo.
         *
         * @param agregado      agregado consultado
         * @param gestorAtivo   único gestor adulto ativo do agregado
         * @param membrosAtivos lista de membros com participação ativa no agregado
         * @param individual    {@code true} se o agregado for individual
         * @throws IllegalArgumentException se algum argumento obrigatório for nulo ou se a lista contiver elementos nulos
         */
        public DetalheAgregado(Agregado agregado, Membro gestorAtivo, List<Membro> membrosAtivos, boolean individual) {
            if (agregado == null || gestorAtivo == null || membrosAtivos == null) {
                throw new IllegalArgumentException(
                        "Agregado, gestor ativo e lista de membros ativos são obrigatórios no detalhe.");
            }
            List<Membro> copia = new ArrayList<>(membrosAtivos.size());
            for (Membro membro : membrosAtivos) {
                if (membro == null) {
                    throw new IllegalArgumentException("A lista de membros ativos não pode conter elementos nulos.");
                }
                copia.add(copiarMembroDestacado(membro));
            }
            this.servicoOrigem = null;
            this.agregado = copiarAgregadoDestacado(agregado);
            this.gestorAtivo = copiarMembroDestacado(gestorAtivo);
            this.membrosAtivos = Collections.unmodifiableList(copia);
            this.individual = individual;
        }

        private DetalheAgregado(AgregadoService servicoOrigem, Agregado agregadoCopia, Membro gestorCopia,
                                List<Membro> membrosCopia, boolean individual) {
            this.servicoOrigem = servicoOrigem;
            this.agregado = agregadoCopia;
            this.gestorAtivo = gestorCopia;
            this.membrosAtivos = Collections.unmodifiableList(membrosCopia);
            this.individual = individual;
        }

        private static DetalheAgregado deCopiasProntas(AgregadoService servicoOrigem, Agregado agregadoCopia,
                                                       Membro gestorCopia, List<Membro> membrosCopia,
                                                       boolean individual) {
            return new DetalheAgregado(servicoOrigem, agregadoCopia, gestorCopia, membrosCopia, individual);
        }

        /**
         * Devolve uma cópia profunda defensiva do agregado consultado.
         *
         * @return cópia profunda do agregado consultado
         */
        public Agregado getAgregado() {
            return (servicoOrigem != null)
                    ? servicoOrigem.copiarAgregado(agregado)
                    : copiarAgregadoDestacado(agregado);
        }

        /**
         * Devolve uma cópia profunda defensiva do único gestor ativo do agregado.
         *
         * @return cópia profunda do membro gestor ativo
         */
        public Membro getGestorAtivo() {
            return (servicoOrigem != null)
                    ? servicoOrigem.copiarMembro(gestorAtivo)
                    : copiarMembroDestacado(gestorAtivo);
        }

        /**
         * Devolve uma nova lista imutável contendo cópias profundas defensivas dos membros com participação ativa no agregado.
         *
         * @return lista imutável de cópias profundas dos membros ativos
         */
        public List<Membro> getMembrosAtivos() {
            List<Membro> copias = new ArrayList<>(membrosAtivos.size());
            for (Membro membro : membrosAtivos) {
                copias.add((servicoOrigem != null)
                        ? servicoOrigem.copiarMembro(membro)
                        : copiarMembroDestacado(membro));
            }
            return Collections.unmodifiableList(copias);
        }

        /**
         * Indica se este agregado é um agregado individual.
         *
         * @return {@code true} se for individual; {@code false} caso contrário
         */
        public boolean isIndividual() {
            return individual;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (!(obj instanceof DetalheAgregado outro)) {
                return false;
            }
            return individual == outro.individual
                    && Objects.equals(agregado, outro.agregado)
                    && Objects.equals(gestorAtivo, outro.gestorAtivo)
                    && Objects.equals(membrosAtivos, outro.membrosAtivos);
        }

        @Override
        public int hashCode() {
            return Objects.hash(agregado, gestorAtivo, membrosAtivos, individual);
        }

        @Override
        public String toString() {
            return "DetalheAgregado{"
                    + "agregado=" + agregado
                    + ", gestorAtivo=" + gestorAtivo
                    + ", membrosAtivos=" + membrosAtivos
                    + ", individual=" + individual
                    + '}';
        }
    }

    /**
     * Vista imutável de detalhe de um membro num agregado ativo (UC49 · Visualizar detalhe do membro),
     * expondo os dados de participação, {@code tipoTrabalhador} e {@code rendimentoMensal} opcionais
     * diretamente a partir de {@link Membro} (M03, sem {@code PerfilMembro} separado) e omitindo
     * credenciais ({@code palavraPasse == null}).
     */
    public static final class DetalheMembro {

        private final AgregadoService servicoOrigem;
        private final Membro membro;
        private final boolean gestor;
        private final boolean agregadoIndividual;

        /**
         * Constrói o detalhe imutável de um membro.
         *
         * @param membro             participação do membro consultado
         * @param gestor             {@code true} se o papel do membro for {@code Gestor}
         * @param agregadoIndividual {@code true} se o agregado associado for individual
         * @throws IllegalArgumentException se {@code membro} for nulo
         */
        public DetalheMembro(Membro membro, boolean gestor, boolean agregadoIndividual) {
            if (membro == null) {
                throw new IllegalArgumentException("O membro é obrigatório no detalhe.");
            }
            this.servicoOrigem = null;
            this.membro = copiarMembroDestacado(membro);
            this.gestor = gestor;
            this.agregadoIndividual = agregadoIndividual;
        }

        private DetalheMembro(AgregadoService servicoOrigem, Membro membroCopia,
                              boolean gestor, boolean agregadoIndividual) {
            this.servicoOrigem = servicoOrigem;
            this.membro = membroCopia;
            this.gestor = gestor;
            this.agregadoIndividual = agregadoIndividual;
        }

        private static DetalheMembro deCopiasProntas(AgregadoService servicoOrigem, Membro membroCopia,
                                                     boolean gestor, boolean agregadoIndividual) {
            return new DetalheMembro(servicoOrigem, membroCopia, gestor, agregadoIndividual);
        }

        /**
         * Devolve uma cópia profunda defensiva da participação {@link Membro} (sem palavra-passe).
         *
         * @return cópia profunda do membro
         */
        public Membro getMembro() {
            return (servicoOrigem != null)
                    ? servicoOrigem.copiarMembro(membro)
                    : copiarMembroDestacado(membro);
        }

        /**
         * Devolve uma cópia profunda defensiva do utilizador associado (sem palavra-passe).
         *
         * @return cópia profunda do utilizador
         */
        public Utilizador getUtilizador() {
            return (servicoOrigem != null)
                    ? servicoOrigem.copiarUtilizador(membro.getUtilizador())
                    : copiarUtilizadorDestacado(membro.getUtilizador());
        }

        /**
         * Devolve uma cópia profunda defensiva do agregado associado.
         *
         * @return cópia profunda do agregado
         */
        public Agregado getAgregado() {
            return (servicoOrigem != null)
                    ? servicoOrigem.copiarAgregado(membro.getAgregado())
                    : copiarAgregadoDestacado(membro.getAgregado());
        }

        /**
         * Devolve uma cópia defensiva do papel do membro no agregado.
         *
         * @return cópia do papel no agregado
         */
        public PapelAgregado getPapelAgregado() {
            return copiarPapelAgregado(membro.getPapelAgregado());
        }

        /**
         * Devolve uma cópia defensiva do estado da participação do membro.
         *
         * @return cópia do estado da participação
         */
        public EstadoParticipacao getEstadoParticipacao() {
            return copiarEstadoParticipacao(membro.getEstadoParticipacao());
        }

        /**
         * Devolve uma cópia defensiva do tipo de trabalhador opcional do membro, ou {@code null}.
         *
         * @return cópia do tipo de trabalhador ou {@code null}
         */
        public TipoTrabalhador getTipoTrabalhador() {
            return copiarTipoTrabalhador(membro.getTipoTrabalhador());
        }

        /**
         * Devolve o rendimento mensal opcional do membro, ou {@code null}.
         *
         * @return rendimento mensal ou {@code null}
         */
        public BigDecimal getRendimentoMensal() {
            return membro.getRendimentoMensal();
        }

        /**
         * Devolve uma cópia defensiva do convite opcional que originou a participação, ou {@code null}.
         *
         * @return cópia do convite associado ou {@code null}
         */
        public Convite getConvite() {
            TipoUtilizador tipo = (membro.getUtilizador() != null)
                    ? membro.getUtilizador().getTipoUtilizador()
                    : null;
            return (servicoOrigem != null)
                    ? servicoOrigem.copiarConviteRastreado(membro.getConvite(), tipo)
                    : copiarConvite(membro.getConvite(), tipo);
        }

        /**
         * Devolve a data e hora de entrada do membro no agregado.
         *
         * @return data de entrada
         */
        public LocalDateTime getDataEntrada() {
            return membro.getDataEntrada();
        }

        /**
         * Devolve a data e hora de saída do membro do agregado, ou {@code null} se a participação estiver aberta.
         *
         * @return data de saída ou {@code null}
         */
        public LocalDateTime getDataSaida() {
            return membro.getDataSaida();
        }

        /**
         * Indica se a participação se encontra ativa ({@code Ativa} e sem data de saída).
         *
         * @return {@code true} se estiver ativa; {@code false} caso contrário
         */
        public boolean isAtivo() {
            return membro.isAtivo();
        }

        /**
         * Indica se a participação corresponde ao papel {@code Gestor}.
         *
         * @return {@code true} se for gestor; {@code false} caso contrário
         */
        public boolean isGestor() {
            return gestor;
        }

        /**
         * Indica se o agregado associado é um agregado individual.
         *
         * @return {@code true} se for individual; {@code false} caso contrário
         */
        public boolean isAgregadoIndividual() {
            return agregadoIndividual;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (!(obj instanceof DetalheMembro outro)) {
                return false;
            }
            return gestor == outro.gestor
                    && agregadoIndividual == outro.agregadoIndividual
                    && Objects.equals(membro, outro.membro);
        }

        @Override
        public int hashCode() {
            return Objects.hash(membro, gestor, agregadoIndividual);
        }

        @Override
        public String toString() {
            return "DetalheMembro{"
                    + "membro=" + membro
                    + ", gestor=" + gestor
                    + ", agregadoIndividual=" + agregadoIndividual
                    + '}';
        }
    }
}
