package com.gestaofinanceira.service.gerirconvites;

import com.gestaofinanceira.service.AgregadoService;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.agregado.AgregadoDaoImpl;
import com.gestaofinanceira.dao.agregado.PapelAgregadoDaoImpl;
import com.gestaofinanceira.dao.convite.ConviteDaoImpl;
import com.gestaofinanceira.dao.convite.EstadoConviteDaoImpl;
import com.gestaofinanceira.dao.membro.EstadoParticipacaoDaoImpl;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.utilizador.TipoUtilizadorDaoImpl;
import com.gestaofinanceira.dao.utilizador.UtilizadorDaoImpl;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.convite.EstadoConvite;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.service.ConviteService;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.CatalogoNotificacoes;
import com.gestaofinanceira.service.NotificacaoService;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.notificacao.TemplateNotificacao;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Gerir convites do agregado (PK6 · UC43 Convidar membro · UC44 Responder ao convite).
 * <p>
 * Esta classe só tem os passos dos casos de uso. O resto está dividido assim:
 * <ul>
 *   <li>{@link PermissoesConvite}: quem pode convidar, a quem, e quem pode responder;</li>
 *   <li>{@link ConviteService}: estados do convite e expiração (já existia);</li>
 *   <li>{@link EmailConvite}: envio do e-mail (usa o contrato {@link EmailConvite.EnvioEmail});</li>
 *   <li>{@link CatalogoConvites}: valores das tabelas de catálogo.</li>
 * </ul>
 * Regras (relatório RF-AGR-02, RF-AGR-03, RF-CRI-01 e SQL M05):
 * <ul>
 *   <li>Criança: o Gestor cria logo a conta e o membro <b>Pendente</b> (ligado ao convite).
 *       Se aceitar fica <b>Ativa</b>; se recusar, a conta é eliminada (lógico: {@code ativo = false}).</li>
 *   <li>Adulto: ao aceitar, é criado o membro <b>Pendente</b> (ligado ao convite), que depois
 *       responde à proposta de orçamento (UC09 a UC11).</li>
 *   <li>Cada convite dá origem, no máximo, a um membro ({@code UNIQUE(convite_id)}).</li>
 * </ul>
 * <b>Contrato dos métodos em memória</b>:
 * <ul>
 *   <li>as listas recebidas ({@code convites}, {@code membros}, {@code utilizadores}) são o
 *       armazenamento: o serviço acrescenta-lhes o que cria. Quando existir o DAO, cada operação
 *       corresponde a uma transação;</li>
 *   <li>cada operação é <b>tudo ou nada</b>: primeiro valida e cria os objetos, depois guarda
 *       (acrescenta às listas) e só no fim envia o e-mail ou muda o estado do convite. Se algum
 *       passo falhar (uma lista que não aceita alterações, o e-mail, o estado do convite), o que
 *       já entrou é retirado ({@link AlteracoesPendentes}) e nada fica a meio;</li>
 *   <li>o e-mail só é enviado depois de o convite estar guardado.</li>
 * </ul>
 */
public class GerirConvitesService {

    private final ConviteService conviteService;
    private final AuthService autenticacao;
    private final AgregadoService agregados;
    private final PermissoesConvite permissoes;
    private final EmailConvite email;
    private final CatalogoConvites catalogo;
    private final Clock relogio;

    public GerirConvitesService(ConviteService conviteService, AuthService authService,
                           AgregadoService agregadoService,
                           EmailConvite.EnvioEmail envioEmail,
                           TemplateNotificacao templateConvite, CatalogoConvites catalogo) {
        this(conviteService, authService, agregadoService, envioEmail,
                templateConvite, catalogo, Clock.systemDefaultZone());
    }

    public GerirConvitesService(ConviteService conviteService, AuthService authService,
                           AgregadoService agregadoService,
                           EmailConvite.EnvioEmail envioEmail,
                           TemplateNotificacao templateConvite, CatalogoConvites catalogo,
                           Clock relogio) {
        this(conviteService, authService, agregadoService,
                new EmailConvite(envioEmail, templateConvite), catalogo, relogio);
    }

    private GerirConvitesService(ConviteService conviteService, AuthService authService,
                            AgregadoService agregadoService,
                            EmailConvite email, CatalogoConvites catalogo, Clock relogio) {
        if (conviteService == null || authService == null || agregadoService == null) {
            throw new IllegalArgumentException(
                    "Os serviços de convites, autenticação e agregados são obrigatórios.");
        }
        if (catalogo == null) {
            throw new IllegalArgumentException("O catálogo é obrigatório.");
        }
        if (relogio == null) {
            throw new IllegalArgumentException("O relógio é obrigatório.");
        }
        this.conviteService = conviteService;
        this.permissoes = new PermissoesConvite(conviteService, authService, agregadoService);
        this.autenticacao = authService;
        this.agregados = agregadoService;
        this.email = email;
        this.catalogo = catalogo;
        this.relogio = relogio;
    }

    /** Configura consulta e respostas JDBC com os catálogos existentes. */
    public static GerirConvitesService paraMySql(AuthService autenticacao) {
        return paraMySql(autenticacao, null);
    }

    public static GerirConvitesService paraMySql(AuthService autenticacao, EmailConvite canal) {
        return DatabaseConnection.inTransaction(() -> carregarCatalogos(autenticacao, canal));
    }

    private static GerirConvitesService carregarCatalogos(AuthService autenticacao, EmailConvite canal) {
        var tipos = new TipoUtilizadorDaoImpl();
        var papeis = new PapelAgregadoDaoImpl();
        var participacoes = new EstadoParticipacaoDaoImpl();
        var estados = new EstadoConviteDaoImpl();
        var catalogo = new CatalogoConvites(
                tipos.procurarPorDesignacao(TipoUtilizador.DESIGNACAO_ADULTO).orElseThrow(),
                tipos.procurarPorDesignacao(TipoUtilizador.DESIGNACAO_CRIANCA).orElseThrow(),
                papeis.procurarPorDesignacao(PapelAgregado.MEMBRO).orElseThrow(),
                papeis.procurarPorDesignacao(PapelAgregado.CRIANCA).orElseThrow(),
                participacoes.procurarPorDesignacao(EstadoParticipacao.DESIGNACAO_PENDENTE).orElseThrow(),
                participacoes.procurarPorDesignacao(EstadoParticipacao.DESIGNACAO_ATIVA).orElseThrow(),
                participacoes.procurarPorDesignacao(EstadoParticipacao.DESIGNACAO_SAIU).orElseThrow(),
                estados.procurarPorDesignacao(EstadoConvite.PENDENTE).orElseThrow(),
                estados.procurarPorDesignacao(EstadoConvite.ACEITE).orElseThrow(),
                estados.procurarPorDesignacao(EstadoConvite.RECUSADO).orElseThrow(),
                estados.procurarPorDesignacao(EstadoConvite.CANCELADO).orElseThrow());
        var expirado = estados.procurarPorDesignacao(EstadoConvite.EXPIRADO).orElseThrow();
        return new GerirConvitesService(new ConviteService(expirado), autenticacao,
                AgregadoService.paraMySql(autenticacao),
                canal, catalogo, Clock.systemDefaultZone());
    }

    public record ResultadoEnvio(Long conviteId, boolean enviado) {}
    private record Envio(Convite convite, Membro gestor) {}

    public ResultadoEnvio convidarAdultoPersistido(Long grupoId, String endereco) {
        return criarConvite(grupoId, endereco, false, null, null);
    }

    public ResultadoEnvio convidarCriancaPersistida(Long grupoId, String nome, String endereco, String senha) {
        return criarConvite(grupoId, endereco, true, nome, senha);
    }

    private Membro bloquearGestor(Long grupoId) {
        new AgregadoDaoImpl().procurarParaAlterar(grupoId).filter(Agregado::isAtivo)
                .orElseThrow(() -> new IllegalArgumentException("O agregado está indisponível."));
        var conta = exigirContaPersistida(true);
        var detalhe = agregados.consultarAgregadoPersistido(grupoId);
        var gestor = detalhe.getGestorAtivo();
        if (detalhe.isIndividual() || !conta.getId().equals(gestor.getUtilizador().getId())) {
            throw new SecurityException("Só o gestor de um agregado partilhado pode enviar convites.");
        }
        return gestor;
    }

    private ResultadoEnvio criarConvite(Long grupoId, String endereco, boolean crianca, String nome, String senha) {
        exigirTransacaoPropria();
        var envio = DatabaseConnection.inTransaction(() -> {
            var gestor = bloquearGestor(grupoId);
            var grupo = gestor.getAgregado();
            String destino = PermissoesConvite.normalizar(endereco);
            var convites = new ConviteDaoImpl();
            var membros = new MembroDaoImpl();
            permissoes.validarSemDuplicados(grupo, destino,
                    pendentesNoPrazo(convites, convites.listarPorAgregado(grupoId)), membros.listarPorAgregado(grupoId));
            // O DATETIME do MySQL arredondaria o envio para o futuro a partir de meio segundo.
            // A conta e a participação da criança usam o mesmo instante do convite.
            var agora = LocalDateTime.now(relogio).withNano(0);
            var tipo = crianca ? catalogo.getTipoCrianca() : catalogo.getTipoAdulto();
            var convite = convites.inserir(new Convite(grupoId, tipo, catalogo.getConvitePendente(), destino, agora));
            if (convite.getId() == null) throw new DaoException("Não foi possível guardar o convite.");
            if (crianca) {
                var contas = new UtilizadorDaoImpl();
                permissoes.validarEmailSemConta(destino, contas.procurarPorEmail(destino).stream().toList());
                var conta = contas.inserir(novaCrianca(nome, destino, senha, agora));
                membros.inserir(membroCrianca(conta, grupo, convite, agora));
            }
            new UtilizadorDaoImpl().procurarPorEmail(destino).ifPresent(conta ->
                    new com.gestaofinanceira.dao.AvisoDao().guardar(conta.getId(),
                            "Recebeste um convite para o agregado " + grupo.getNome() + "."));
            return new Envio(convite, gestor);
        });
        return enviarAposConfirmacao(envio);
    }

    public ResultadoEnvio reenviarConvitePersistido(Long grupoId, Long conviteId) {
        exigirTransacaoPropria();
        var envio = DatabaseConnection.inTransaction(() -> {
            var gestor = bloquearGestor(grupoId);
            var dao = new ConviteDaoImpl();
            var convite = dao.procurarPorId(conviteId).filter(c -> c.getAgregadoId() == grupoId.longValue())
                    .orElseThrow(() -> new IllegalArgumentException("O convite está indisponível."));
            if (pendentesNoPrazo(dao, List.of(convite)).isEmpty()) return null;
            return new Envio(convite, gestor);
        });
        if (envio == null) throw new IllegalStateException("O convite já não está pendente.");
        return enviarAposConfirmacao(envio);
    }

    private static void exigirTransacaoPropria() {
        if (DatabaseConnection.emTransacao()) {
            throw new IllegalStateException("O envio requer uma transação própria para confirmar primeiro o convite.");
        }
    }

    private ResultadoEnvio enviarAposConfirmacao(Envio envio) {
        Long id = envio.convite().getId();
        try {
            var canal = email;
            if (canal == null) {
                var modelo = DatabaseConnection.inTransaction(() ->
                        new CatalogoNotificacoes().exigirTemplateUnico(CatalogoNotificacoes.TIPO_CONVITE));
                canal = new EmailConvite(NotificacaoService.paraSmtp()::enviarEmail, modelo);
            }
            canal.enviar(envio.convite(), envio.gestor());
            return new ResultadoEnvio(id, true);
        } catch (RuntimeException falhaEnvio) {
            // O convite já foi confirmado. Um reenvio conserva o ID e a validade.
            return new ResultadoEnvio(id, false);
        }
    }

    private Utilizador novaCrianca(String nome, String destino, String senha, LocalDateTime agora) {
        var conta = new Utilizador(catalogo.getTipoCrianca(), nome, destino, AuthService.criarHashPalavraPasse(senha));
        conta.setDataRegisto(agora);
        return conta;
    }

    private Membro membroCrianca(Utilizador conta, Agregado grupo, Convite convite, LocalDateTime agora) {
        return new Membro(null, conta, grupo, catalogo.getPapelCrianca(),
                catalogo.getParticipacaoPendente(), convite, null, null, agora, null);
    }

    public List<Convite> listarConvitesPendentesPersistidos() {
        return DatabaseConnection.inTransaction(() -> {
            var conta = exigirContaPersistida(false);
            var dao = new ConviteDaoImpl();
            var recebidos = dao.listarPendentesPorEmail(conta.getEmail()).stream()
                    .filter(convite -> conta.getTipoUtilizador().getId().equals(convite.getTipoUtilizadorId()))
                    .toList();
            return pendentesNoPrazo(dao, recebidos);
        });
    }

    public record ConviteRecebido(Long id, String agregado, LocalDate dataEnvio) {}

    /** Só resolve o nome do agregado após filtrar os convites da conta atual. */
    public List<ConviteRecebido> consultarConvitesRecebidos() {
        return DatabaseConnection.inTransaction(() -> {
            var dao = new AgregadoDaoImpl();
            var resultado = new ArrayList<ConviteRecebido>();
            for (var convite : listarConvitesPendentesPersistidos()) {
                dao.procurarPorId(convite.getAgregadoId()).filter(Agregado::isAtivo).ifPresent(grupo ->
                        resultado.add(new ConviteRecebido(convite.getId(), grupo.getNome(),
                                convite.getDataEnvio().toLocalDate())));
            }
            return List.copyOf(resultado);
        });
    }

    public List<Convite> listarConvitesEnviadosPendentesPersistidos(Long agregadoId) {
        return DatabaseConnection.inTransaction(() -> {
            var conta = exigirContaPersistida(false);
            var gestor = agregados.consultarAgregadoPersistido(agregadoId).getGestorAtivo();
            if (!conta.getId().equals(gestor.getUtilizador().getId())) {
                throw new SecurityException("Apenas o gestor ativo pode consultar os convites enviados.");
            }
            var dao = new ConviteDaoImpl();
            return pendentesNoPrazo(dao, dao.listarPorAgregado(agregadoId));
        });
    }

    private List<Convite> pendentesNoPrazo(ConviteDaoImpl dao, List<Convite> convites) {
        var pendentes = new ArrayList<Convite>();
        for (var convite : convites) {
            if (!PermissoesConvite.isPendente(convite)) continue;
            conviteService.consultarEstado(convite);
            if (PermissoesConvite.isPendente(convite)) {
                pendentes.add(convite);
            } else {
                // Se entretanto houve resposta, o UPDATE condicional mantém essa decisão.
                dao.atualizarPendente(convite);
            }
        }
        return List.copyOf(pendentes);
    }

    public void responderConvitePersistido(Long conviteId, boolean aceita) {
        alterarConvitePersistido(conviteId, aceita ? catalogo.getConviteAceite() : catalogo.getConviteRecusado());
    }

    public void cancelarConvitePersistido(Long conviteId) {
        alterarConvitePersistido(conviteId, catalogo.getConviteCancelado());
    }

    private void alterarConvitePersistido(Long conviteId, EstadoConvite destino) {
        var convites = new ConviteDaoImpl();
        var membrosDao = new MembroDaoImpl();
        Long agregadoId = convites.procurarPorId(conviteId)
                .orElseThrow(() -> new IllegalArgumentException("O convite está indisponível.")).getAgregadoId();
        var resultado = DatabaseConnection.inTransaction(() -> {
            var agregado = new AgregadoDaoImpl().procurarParaAlterar(agregadoId).filter(Agregado::isAtivo)
                    .orElseThrow(() -> new IllegalArgumentException("O agregado está indisponível."));
            var conta = exigirContaPersistida(true);
            var convite = convites.procurarPorId(conviteId)
                    .orElseThrow(() -> new IllegalArgumentException("O convite está indisponível."));
            var membros = membrosDao.listarPorAgregado(agregadoId);
            boolean cancelar = EstadoConvite.CANCELADO.equals(destino.getDesignacao());
            if (cancelar) {
                var gestor = agregados.consultarAgregadoPersistido(agregadoId).getGestorAtivo();
                if (!conta.getId().equals(gestor.getUtilizador().getId())) {
                    throw new SecurityException("Apenas o gestor ativo pode cancelar o convite.");
                }
            } else {
                PermissoesConvite.validarDestinatario(convite, conta, agregado, membros);
            }

            var anterior = convite.getEstado().getDesignacao();
            var atual = conviteService.consultarEstado(convite).getDesignacao();
            if (!EstadoConvite.PENDENTE.equals(atual)) {
                if (!anterior.equals(atual)) {
                    guardarEstadoConvite(convites, convite);
                }
                return new ResultadoConvite(atual, false);
            }

            boolean encerrarSessao = false;
            if (EstadoConvite.ACEITE.equals(destino.getDesignacao())) {
                var membro = prepararAceitacao(convite, conta, agregado, membros);
                conviteService.responder(convite, destino);
                if (membro.getId() == null) {
                    membrosDao.inserir(membro);
                    if (membro.getId() == null) {
                        throw new DaoException("O MySQL não devolveu o ID da participação.");
                    }
                } else {
                    membro.setEstadoParticipacao(catalogo.getParticipacaoAtiva());
                    guardarMembro(membrosDao, membro);
                }
            } else {
                var agora = LocalDateTime.now(relogio);
                if (isConviteCrianca(convite)) {
                    exigirPodeEncerrar(convite, membros, agora);
                }
                if (cancelar) {
                    conviteService.cancelar(convite, destino);
                } else {
                    conviteService.responder(convite, destino);
                }
                if (isConviteCrianca(convite)) {
                    var membro = membroDoConvite(convite, membros);
                    if (membro != null) {
                        boolean contaAtiva = membro.getUtilizador().isAtivo();
                        encerrarCrianca(convite, membros, agora);
                        encerrarSessao = !cancelar && conta.getId().equals(membro.getUtilizador().getId());
                        guardarMembro(membrosDao, membro);
                        if (contaAtiva && !new UtilizadorDaoImpl().eliminar(membro.getUtilizador().getId())) {
                            throw new DaoException("Não foi possível desativar a conta da criança.");
                        }
                    }
                }
            }
            guardarEstadoConvite(convites, convite);
            return new ResultadoConvite(null, encerrarSessao);
        });
        if (resultado.estadoEncerrado() != null) {
            throw new IllegalStateException("O convite já está encerrado (" + resultado.estadoEncerrado() + ").");
        }
        if (resultado.encerrarSessao() && autenticacao.temSessaoAtiva()) {
            autenticacao.terminarSessao();
        }
    }

    private record ResultadoConvite(String estadoEncerrado, boolean encerrarSessao) {
    }

    private static void guardarEstadoConvite(ConviteDaoImpl dao, Convite convite) {
        if (!dao.atualizarPendente(convite)) {
            throw new IllegalStateException("O convite deixou de estar pendente.");
        }
    }

    private static void guardarMembro(MembroDaoImpl dao, Membro membro) {
        if (!dao.guardarEstadoParticipacao(membro)) {
            throw new DaoException("A participação deixou de estar aberta.");
        }
    }

    private Utilizador exigirContaPersistida(boolean bloquear) {
        var conta = autenticacao.obterSessaoAtiva().orElseThrow(
                () -> new SecurityException("Inicia sessão para consultar ou responder a convites.")).getUtilizador();
        if (conta.getId() == null) {
            throw new SecurityException("É necessária uma conta guardada.");
        }
        var dao = new UtilizadorDaoImpl();
        if (bloquear && !dao.bloquearParaAlterar(conta.getId())) {
            throw new SecurityException("A conta está indisponível.");
        }
        return dao.procurarPorId(conta.getId()).filter(Utilizador::podeManterSessao)
                .orElseThrow(() -> new SecurityException("A conta está indisponível."));
    }

    private EmailConvite exigirEmail() {
        if (email == null) {
            throw new IllegalStateException("A criação requer um serviço e um template de envio de convites.");
        }
        return email;
    }

    // ================================================================ UC43 · adulto

    /**
     * O Gestor convida um adulto. Cria o convite Pendente e envia o e-mail.
     * O membro só é criado quando o adulto aceitar ({@link #aceitar}).
     *
     * @return o convite criado (já acrescentado a {@code convites})
     */
    public Convite convidarAdulto(Membro gestor, String emailConvidado, List<Convite> convites, List<Membro> membros) {
        // 1) Validar e criar (nada guardado ainda)
        validarListas(convites, membros);
        Agregado agregado = permissoes.validarGestor(gestor);
        String emailLimpo = PermissoesConvite.normalizar(emailConvidado);
        permissoes.validarSemDuplicados(agregado, emailLimpo, convites, membros);
        LocalDateTime agora = LocalDateTime.now(relogio);
        Convite convite = new Convite(agregado.getId(), catalogo.getTipoAdulto(), catalogo.getConvitePendente(),
                emailLimpo, agora);

        // 2) Guardar primeiro, enviar depois. Se o envio falhar, o convite é retirado.
        AlteracoesPendentes alteracoes = new AlteracoesPendentes();
        try {
            alteracoes.acrescentar(convites, convite);
            exigirEmail().enviar(convite, gestor);
        } catch (RuntimeException e) {
            alteracoes.desfazer();
            throw e;
        }
        return convite;
    }

    // ================================================================ UC43 · criança

    /**
     * O Gestor convida uma criança: cria a conta dela, o membro Pendente (ligado ao convite)
     * e o convite Pendente, e envia o e-mail. A criança não tem agregado individual (RN-18).
     *
     * @param palavraPasseTexto palavra-passe inicial que o Gestor define (regras do registo, via {@link AuthService})
     * @return o membro Pendente da criança (já acrescentado a {@code membros})
     */
    public Membro convidarCrianca(Membro gestor, String nome, String emailConvidado, String palavraPasseTexto,
                                  List<Convite> convites, List<Membro> membros, List<Utilizador> utilizadores) {
        // 1) Validar e criar os objetos (validam-se a si próprios; nada guardado ainda)
        validarListas(convites, membros);
        if (utilizadores == null) {
            throw new IllegalArgumentException("A lista de utilizadores é obrigatória.");
        }
        Agregado agregado = permissoes.validarGestor(gestor);
        String emailLimpo = PermissoesConvite.normalizar(emailConvidado);
        permissoes.validarSemDuplicados(agregado, emailLimpo, convites, membros);
        permissoes.validarEmailSemConta(emailLimpo, utilizadores);

        LocalDateTime agora = LocalDateTime.now(relogio);
        Utilizador crianca = novaCrianca(nome, emailLimpo, palavraPasseTexto, agora);
        Convite convite = new Convite(agregado.getId(), catalogo.getTipoCrianca(), catalogo.getConvitePendente(),
                emailLimpo, agora);
        Membro membro = membroCrianca(crianca, agregado, convite, agora);

        // 2) Guardar os três primeiro, enviar depois. Se algo falhar, retira-se o que já entrou.
        AlteracoesPendentes alteracoes = new AlteracoesPendentes();
        try {
            alteracoes.acrescentar(utilizadores, crianca);
            alteracoes.acrescentar(convites, convite);
            alteracoes.acrescentar(membros, membro);
            exigirEmail().enviar(convite, gestor);
        } catch (RuntimeException e) {
            alteracoes.desfazer();
            throw e;
        }
        return membro;
    }

    // ================================================================ UC44 · aceitar

    /**
     * O convidado aceita o convite.
     * Adulto: cria o membro Pendente. Criança: o membro que já existia passa a Ativa.
     *
     * @return o membro do convidado nesse agregado
     * @throws IllegalStateException se o convite já estiver encerrado ou expirado, ou já tiver dado origem a um membro
     */
    public Membro aceitar(Convite convite, Utilizador convidado, Agregado agregado, List<Membro> membros) {
        // 1) Validar tudo (nada muda se falhar)
        permissoes.validarResposta(convite, convidado, agregado, membros);
        exigirPendente(convite);
        Membro membro = prepararAceitacao(convite, convidado, agregado, membros);
        if (isConviteCrianca(convite)) {
            conviteService.responder(convite, catalogo.getConviteAceite());
            membro.setEstadoParticipacao(catalogo.getParticipacaoAtiva());
            return membro;
        }

        // 2) Guardar o membro e só depois marcar o convite como Aceite. Se falhar, o membro sai.
        AlteracoesPendentes alteracoes = new AlteracoesPendentes();
        try {
            alteracoes.acrescentar(membros, membro);
            conviteService.responder(convite, catalogo.getConviteAceite());
        } catch (RuntimeException e) {
            alteracoes.desfazer();
            throw e;
        }
        return membro;
    }

    private Membro prepararAceitacao(Convite convite, Utilizador convidado, Agregado agregado, List<Membro> membros) {
        Membro existente = membroDoConvite(convite, membros);

        if (isConviteCrianca(convite)) {
            if (existente == null) {
                throw new IllegalStateException("Não foi encontrado o membro da criança associado a este convite.");
            }
            if (existente.getDataSaida() != null) {
                throw new IllegalStateException("A participação da criança já foi encerrada.");
            }
            return existente;
        }

        if (existente != null) {
            throw new IllegalStateException("Este convite já deu origem a um membro.");
        }
        if (!agregado.isAtivo()) {
            throw new IllegalStateException("O agregado já não está ativo.");
        }
        LocalDateTime agora = LocalDateTime.now(relogio);
        return new Membro(null, convidado, agregado, catalogo.getPapelMembro(),
                catalogo.getParticipacaoPendente(), convite, null, null, agora, null);

    }

    // ================================================================ UC44 · recusar

    /**
     * O convidado recusa o convite. No caso da criança, a conta é eliminada (lógico)
     * e o membro pendente fica com saída registada.
     */
    public void recusar(Convite convite, Utilizador convidado, Agregado agregado, List<Membro> membros) {
        // 1) Validar tudo, incluindo a saída da criança (para não falhar a meio)
        permissoes.validarResposta(convite, convidado, agregado, membros);
        exigirPendente(convite);
        LocalDateTime agora = LocalDateTime.now(relogio);
        if (isConviteCrianca(convite)) {
            exigirPodeEncerrar(convite, membros, agora);
        }
        // 2) Alterar
        conviteService.responder(convite, catalogo.getConviteRecusado());
        if (isConviteCrianca(convite)) {
            encerrarCrianca(convite, membros, agora);
        }
    }

    // ================================================================ Gestor cancela

    /**
     * O Gestor cancela um convite ainda pendente. No caso da criança, a conta criada é eliminada (lógico).
     */
    public void cancelar(Membro gestor, Convite convite, List<Membro> membros) {
        // 1) Validar tudo, incluindo a saída da criança (para não falhar a meio)
        permissoes.validarConviteDoGestor(gestor, convite);
        if (membros == null) {
            throw new IllegalArgumentException("A lista de membros é obrigatória.");
        }
        exigirPendente(convite);
        LocalDateTime agora = LocalDateTime.now(relogio);
        if (isConviteCrianca(convite)) {
            exigirPodeEncerrar(convite, membros, agora);
        }
        // 2) Alterar
        conviteService.cancelar(convite, catalogo.getConviteCancelado());
        if (isConviteCrianca(convite)) {
            encerrarCrianca(convite, membros, agora);
        }
    }

    // ================================================================ expiração

    /**
     * Passa a Expirado os convites pendentes fora do prazo e devolve quantos mudaram.
     */
    public int atualizarExpirados(List<Convite> convites) {
        if (convites == null) {
            throw new IllegalArgumentException("A lista de convites é obrigatória.");
        }
        int mudaram = 0;
        for (Convite convite : convites) {
            if (convite != null && PermissoesConvite.isPendente(convite)) {
                conviteService.consultarEstado(convite);
                if (!PermissoesConvite.isPendente(convite)) {
                    mudaram++;
                }
            }
        }
        return mudaram;
    }

    // ================================================================ auxiliares

    /** O convite tem de estar Pendente (um pendente fora do prazo passa aqui a Expirado). */
    private void exigirPendente(Convite convite) {
        conviteService.consultarEstado(convite);
        if (!PermissoesConvite.isPendente(convite)) {
            throw new IllegalStateException("O convite já está encerrado (" + convite.getEstado().getDesignacao() + ").");
        }
    }

    /**
     * Confirma, antes de mexer no convite, que a saída do membro da criança pode ser registada
     * (a regra do {@code Membro.registarSaida} sobre as datas), para depois não falhar a meio.
     */
    private static void exigirPodeEncerrar(Convite convite, List<Membro> membros, LocalDateTime agora) {
        Membro membro = membroDoConvite(convite, membros);
        if (membro != null && membro.getDataSaida() == null
                && membro.getDataEntrada() != null && agora.isBefore(membro.getDataEntrada())) {
            throw new IllegalStateException("A data de saída não pode ser anterior à data de entrada.");
        }
    }

    private void encerrarCrianca(Convite convite, List<Membro> membros, LocalDateTime agora) {
        Membro membro = membroDoConvite(convite, membros);
        if (membro == null) {
            return;
        }
        if (membro.getDataSaida() == null) {
            membro.registarSaida(catalogo.getParticipacaoSaiu(), agora);
        }
        if (membro.getUtilizador() != null) {
            membro.getUtilizador().desativar();
        }
    }

    private static Membro membroDoConvite(Convite convite, List<Membro> membros) {
        for (Membro membro : membros) {
            if (membro != null && membro.getConvite() == convite) {
                return membro;
            }
        }
        for (Membro membro : membros) {
            if (membro != null && membro.getConvite() != null && convite.getId() != null
                    && convite.getId().equals(membro.getConvite().getId())) {
                return membro;
            }
        }
        return null;
    }

    public boolean isConviteCrianca(Convite convite) {
        return catalogo.getTipoCrianca().getId().equals(convite.getTipoUtilizadorId());
    }

    private static void validarListas(List<Convite> convites, List<Membro> membros) {
        if (convites == null || membros == null) {
            throw new IllegalArgumentException("As listas de convites e de membros são obrigatórias.");
        }
    }
}
