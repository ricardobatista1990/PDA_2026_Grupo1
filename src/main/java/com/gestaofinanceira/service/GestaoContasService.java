package com.gestaofinanceira.service;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.dao.utilizador.TipoUtilizadorDaoImpl;
import com.gestaofinanceira.dao.utilizador.UtilizadorDaoImpl;
import com.gestaofinanceira.model.ValidacaoId;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Serviço de gestão administrativa de contas e permissões em memória (PK8 · UC63–UC67).
 * Permite o bootstrap do primeiro administrador, criação, edição, alteração de tipo de utilizador,
 * eliminação lógica (desativação/reativação) e bloqueio/desbloqueio administrativo de contas.
 */
public final class GestaoContasService {

    private static final String MENSAGEM_UTILIZADOR_NAO_ENCONTRADO = "Utilizador não encontrado.";

    private final AuthService authService;
    private final TipoUtilizador tipoAdministrador;
    private final TipoUtilizador tipoAdulto;

    /**
     * Construtor do serviço de gestão administrativa de contas.
     *
     * @param authService       serviço de autenticação que detém o estado das contas em memória
     * @param tipoAdministrador tipo de utilizador {@code Administrador} (ativo) do catálogo
     * @param tipoAdulto        tipo de utilizador {@code Adulto} (ativo) do catálogo
     * @throws IllegalArgumentException se algum argumento for nulo ou tiver designação inválida
     * @throws IllegalStateException    se algum dos tipos de utilizador indicados estiver inativo
     */
    public GestaoContasService(AuthService authService,
                               TipoUtilizador tipoAdministrador,
                               TipoUtilizador tipoAdulto) {
        if (authService == null) {
            throw new IllegalArgumentException("O serviço de autenticação é obrigatório.");
        }
        if (tipoAdministrador == null) {
            throw new IllegalArgumentException("O tipo de utilizador 'Administrador' é obrigatório.");
        }
        if (tipoAdulto == null) {
            throw new IllegalArgumentException("O tipo de utilizador 'Adulto' é obrigatório.");
        }
        if (!TipoUtilizador.DESIGNACAO_ADMINISTRADOR.equalsIgnoreCase(tipoAdministrador.getDesignacao())) {
            throw new IllegalArgumentException("Indica o tipo de utilizador 'Administrador' do catálogo.");
        }
        if (!TipoUtilizador.DESIGNACAO_ADULTO.equalsIgnoreCase(tipoAdulto.getDesignacao())) {
            throw new IllegalArgumentException("Indica o tipo de utilizador 'Adulto' do catálogo.");
        }
        if (!tipoAdministrador.isAtivo()) {
            throw new IllegalStateException("O tipo de utilizador 'Administrador' encontra-se inativo.");
        }
        if (!tipoAdulto.isAtivo()) {
            throw new IllegalStateException("O tipo de utilizador 'Adulto' encontra-se inativo.");
        }

        this.authService = authService;
        this.tipoAdministrador = AuthService.copiarTipoUtilizador(tipoAdministrador);
        this.tipoAdulto = AuthService.copiarTipoUtilizador(tipoAdulto);
    }

    /**
     * Cria a primeira conta de {@code Administrador} no sistema (bootstrap sem sessão prévia).
     * Só é permitido quando ainda não existe qualquer utilizador com o tipo {@code Administrador},
     * independentemente de estar ativo, inativo ou bloqueado.
     *
     * @param nome         nome do administrador (obrigatório)
     * @param email        e-mail único do administrador (obrigatório)
     * @param nif          NIF opcional (9 dígitos ou nulo/vazio)
     * @param palavraPasse palavra-passe em texto simples (8 a 128 caracteres)
     * @return representação imutável da conta criada
     * @throws IllegalArgumentException se algum dado for inválido
     * @throws IllegalStateException    se já existir algum administrador ou e-mail duplicado
     */
    public synchronized DadosConta criarPrimeiroAdministrador(String nome, String email,
                                                              String nif, String palavraPasse) {
        for (Utilizador utilizador : authService.listarUtilizadores()) {
            if (isAdministrador(utilizador)) {
                throw new IllegalStateException("Já existe pelo menos um administrador registado no sistema.");
            }
        }
        Utilizador criado = authService.registarContaAdministrativa(
                AuthService.copiarTipoUtilizador(tipoAdministrador),
                nome,
                email,
                nif,
                palavraPasse,
                false
        );
        return mapearDadosConta(criado);
    }

    /**
     * Cria uma nova conta administrativa ({@code Administrador} sem agregado individual)
     * ou de utilizador {@code Adulto} (com agregado individual e participação {@code Gestor}).
     *
     * @param sessao       sessão ativa de um administrador
     * @param nome         nome do utilizador (obrigatório)
     * @param email        e-mail único (obrigatório)
     * @param nif          NIF opcional (9 dígitos ou nulo/vazio)
     * @param palavraPasse palavra-passe em texto simples (8 a 128 caracteres)
     * @param tipo         tipo de utilizador pretendido ({@code Administrador} ou {@code Adulto}, ativo)
     * @return representação imutável da conta criada
     * @throws SecurityException        se a sessão não pertencer a um administrador autenticado e válido
     * @throws IllegalArgumentException se o tipo for nulo, {@code Crianca} ou outro não suportado, ou dados inválidos
     * @throws IllegalStateException    se o tipo estiver inativo ou o e-mail já existir
     */
    public DadosConta criarConta(Sessao sessao, String nome, String email,
                                 String nif, String palavraPasse, TipoUtilizador tipo) {
        validarAtorAdministrador(sessao);
        if (tipo == null) {
            throw new IllegalArgumentException("O tipo de utilizador é obrigatório.");
        }
        boolean destinoAdmin = isTipoAdministrador(tipo);
        boolean destinoAdulto = isTipoAdulto(tipo);
        if (!destinoAdmin && !destinoAdulto) {
            throw new IllegalArgumentException(
                    "Apenas é permitido criar contas do tipo 'Administrador' ou 'Adulto'.");
        }
        if (!tipo.isAtivo()) {
            throw new IllegalStateException("O tipo de utilizador indicado encontra-se inativo.");
        }

        TipoUtilizador tipoControlado = destinoAdmin
                ? AuthService.copiarTipoUtilizador(tipoAdministrador)
                : AuthService.copiarTipoUtilizador(tipoAdulto);

        Utilizador criado = authService.registarContaAdministrativa(
                tipoControlado,
                nome,
                email,
                nif,
                palavraPasse,
                destinoAdulto
        );
        return mapearDadosConta(criado);
    }

    /**
     * Edita os dados de perfil (nome, e-mail e NIF) de uma conta identificada por e-mail.
     */
    public DadosConta editarConta(Sessao sessao, String emailAlvo,
                                  String nome, String novoEmail, String nif) {
        validarAtorAdministrador(sessao);
        Utilizador alvo = resolverAlvoPorEmail(emailAlvo);
        return aplicarEdicaoConta(alvo, nome, novoEmail, nif);
    }

    /**
     * Edita os dados de perfil (nome, e-mail e NIF) de uma conta identificada por ID.
     */
    public DadosConta editarConta(Sessao sessao, Long idUtilizador,
                                  String nome, String novoEmail, String nif) {
        validarAtorAdministrador(sessao);
        Utilizador alvo = resolverAlvoPorId(idUtilizador);
        return aplicarEdicaoConta(alvo, nome, novoEmail, nif);
    }

    /**
     * Altera o tipo de utilizador ({@code Adulto} ↔ {@code Administrador}) de uma conta identificada por e-mail.
     * <p>
     * A transição {@code Administrador} → {@code Adulto} garante a existência do agregado individual (RN-18)
     * em {@code AuthService}: cria-o atomicamente se a conta ainda não o tiver, não o duplica se já existir
     * e falha com {@link IllegalStateException} (sem alterar o tipo) se o agregado individual existente
     * estiver inativo.
     */
    public DadosConta alterarTipoUtilizador(Sessao sessao, String emailAlvo, TipoUtilizador novoTipo) {
        Utilizador ator = validarAtorAdministrador(sessao);
        Utilizador alvo = resolverAlvoPorEmail(emailAlvo);
        return aplicarAlteracaoTipo(ator, alvo, novoTipo);
    }

    /**
     * Altera o tipo de utilizador ({@code Adulto} ↔ {@code Administrador}) de uma conta identificada por ID.
     * <p>
     * A transição {@code Administrador} → {@code Adulto} garante a existência do agregado individual (RN-18)
     * em {@code AuthService}: cria-o atomicamente se a conta ainda não o tiver, não o duplica se já existir
     * e falha com {@link IllegalStateException} (sem alterar o tipo) se o agregado individual existente
     * estiver inativo.
     */
    public DadosConta alterarTipoUtilizador(Sessao sessao, Long idUtilizador, TipoUtilizador novoTipo) {
        Utilizador ator = validarAtorAdministrador(sessao);
        Utilizador alvo = resolverAlvoPorId(idUtilizador);
        return aplicarAlteracaoTipo(ator, alvo, novoTipo);
    }

    /**
     * Aplica eliminação lógica ({@code ativo = false}) a uma conta identificada por e-mail.
     */
    public DadosConta desativarConta(Sessao sessao, String emailAlvo) {
        Utilizador ator = validarAtorAdministrador(sessao);
        Utilizador alvo = resolverAlvoPorEmail(emailAlvo);
        return aplicarDesativacao(ator, alvo);
    }

    /**
     * Aplica eliminação lógica ({@code ativo = false}) a uma conta identificada por ID.
     */
    public DadosConta desativarConta(Sessao sessao, Long idUtilizador) {
        Utilizador ator = validarAtorAdministrador(sessao);
        Utilizador alvo = resolverAlvoPorId(idUtilizador);
        return aplicarDesativacao(ator, alvo);
    }

    /**
     * Reativa uma conta previamente desativada identificada por e-mail.
     */
    public DadosConta reativarConta(Sessao sessao, String emailAlvo) {
        validarAtorAdministrador(sessao);
        Utilizador alvo = resolverAlvoPorEmail(emailAlvo);
        return aplicarReativacao(alvo);
    }

    /**
     * Reativa uma conta previamente desativada identificada por ID.
     */
    public DadosConta reativarConta(Sessao sessao, Long idUtilizador) {
        validarAtorAdministrador(sessao);
        Utilizador alvo = resolverAlvoPorId(idUtilizador);
        return aplicarReativacao(alvo);
    }

    /**
     * Aplica bloqueio administrativo permanente a uma conta identificada por e-mail.
     */
    public DadosConta bloquearConta(Sessao sessao, String emailAlvo) {
        Utilizador ator = validarAtorAdministrador(sessao);
        Utilizador alvo = resolverAlvoPorEmail(emailAlvo);
        return aplicarBloqueio(ator, alvo);
    }

    /**
     * Aplica bloqueio administrativo permanente a uma conta identificada por ID.
     */
    public DadosConta bloquearConta(Sessao sessao, Long idUtilizador) {
        Utilizador ator = validarAtorAdministrador(sessao);
        Utilizador alvo = resolverAlvoPorId(idUtilizador);
        return aplicarBloqueio(ator, alvo);
    }

    /**
     * Levanta o bloqueio (administrativo ou temporário) de uma conta identificada por e-mail.
     */
    public DadosConta desbloquearConta(Sessao sessao, String emailAlvo) {
        validarAtorAdministrador(sessao);
        Utilizador alvo = resolverAlvoPorEmail(emailAlvo);
        return aplicarDesbloqueio(alvo);
    }

    /**
     * Levanta o bloqueio (administrativo ou temporário) de uma conta identificada por ID.
     */
    public DadosConta desbloquearConta(Sessao sessao, Long idUtilizador) {
        validarAtorAdministrador(sessao);
        Utilizador alvo = resolverAlvoPorId(idUtilizador);
        return aplicarDesbloqueio(alvo);
    }

    public static GestaoContasService paraMySql(AuthService autenticacao) {
        var tipos = new TipoUtilizadorDaoImpl();
        return new GestaoContasService(autenticacao,
                tipos.procurarPorDesignacao(TipoUtilizador.DESIGNACAO_ADMINISTRADOR).orElseThrow(),
                tipos.procurarPorDesignacao(TipoUtilizador.DESIGNACAO_ADULTO).orElseThrow());
    }

    /** Cria o primeiro administrador apenas a partir de uma operação de preparação explícita. */
    public DadosConta criarPrimeiroAdministradorPersistido(String nome, String email, String nif, String palavraPasse) {
        return DatabaseConnection.inTransaction(() -> {
            var tipoId = tipoAdministrador.getId();
            if (!new TipoUtilizadorDaoImpl().bloquearTipo(tipoId)) {
                throw new IllegalStateException("O tipo de utilizador Administrador está indisponível.");
            }
            if (new UtilizadorDaoImpl().existeContaDoTipo(tipoId)) {
                throw new IllegalStateException("Já existe pelo menos um administrador registado no sistema.");
            }
            return mapearDadosConta(authService.registarContaAdministrativaPersistida(
                    tipoAdministrador, nome, email, nif, palavraPasse));
        });
    }

    public DadosConta criarContaPersistida(Sessao sessao, String nome, String email,
                                           String nif, String palavraPasse, TipoUtilizador tipo) {
        var id = exigirSessaoPersistida(sessao);
        if ((!isTipoAdministrador(tipo) && !isTipoAdulto(tipo)) || !tipo.isAtivo()) {
            throw new IllegalArgumentException("Seleciona um tipo ativo: Adulto ou Administrador.");
        }
        var controlado = isTipoAdministrador(tipo) ? tipoAdministrador : tipoAdulto;
        return DatabaseConnection.inTransaction(() -> {
            var dao = new UtilizadorDaoImpl();
            bloquearContas(dao, id, id);
            exigirAdministradorGuardado(dao, id);
            return mapearDadosConta(authService.registarContaAdministrativaPersistida(
                    controlado, nome, email, nif, palavraPasse));
        });
    }

    public DadosConta editarContaPersistida(Sessao sessao, Long id, String nome, String email, String nif) {
        return atualizarContaPersistida(sessao, id, null, alvo -> {
            exigirContaAtiva(alvo);
            var perfil = AuthService.validarDadosPerfil(nome, email, nif);
            if (new UtilizadorDaoImpl().procurarPorEmail(perfil.getEmail())
                    .filter(conta -> !alvo.getId().equals(conta.getId())).isPresent()) {
                throw new IllegalStateException("Já existe uma conta registada com o e-mail indicado.");
            }
            alvo.setNome(perfil.getNome());
            alvo.setEmail(perfil.getEmail());
            alvo.setNif(perfil.getNif());
        });
    }

    public DadosConta alterarTipoPersistido(Sessao sessao, Long id, TipoUtilizador destino) {
        boolean paraAdulto = isTipoAdulto(destino);
        if ((!paraAdulto && !isTipoAdministrador(destino)) || !destino.isAtivo()) {
            throw new IllegalArgumentException("Seleciona um tipo ativo: Adulto ou Administrador.");
        }
        return atualizarContaPersistida(sessao, id, "O administrador não pode despromover a própria conta.", alvo -> {
            exigirContaAtiva(alvo);
            if (!isAdministrador(alvo) && !isAdulto(alvo)) {
                throw new IllegalArgumentException("Não é permitido alterar o tipo de utilizador desta conta.");
            }
            if (paraAdulto == isAdulto(alvo)) {
                throw new IllegalStateException("A conta já possui o tipo de utilizador indicado.");
            }
            if (paraAdulto) {
                alvo.setTipoUtilizador(tipoAdulto);
                authService.garantirAgregadoPessoalPersistido(alvo);
            } else {
                var pessoal = new ContasMySql().procurarIdAgregadoPessoal(alvo.getId());
                boolean gerePartilhado = new MembroDaoImpl().listarPorUtilizador(alvo.getId()).stream()
                        .anyMatch(m -> m.isAtivo() && m.getAgregado().isAtivo() && !Objects.equals(pessoal, m.getAgregado().getId())
                                && PapelAgregado.GESTOR.equalsIgnoreCase(m.getPapelAgregado().getDesignacao()));
                if (gerePartilhado) {
                    throw new IllegalStateException("A conta ainda gere um agregado partilhado ativo.");
                }
                alvo.setTipoUtilizador(tipoAdministrador);
            }
        });
    }

    public DadosConta desativarContaPersistida(Sessao sessao, Long id) {
        return atualizarContaPersistida(sessao, id, "O administrador não pode desativar a própria conta.", alvo -> {
            if (!alvo.isAtivo()) {
                throw new IllegalStateException("A conta já se encontra inativa.");
            }
            alvo.desativar();
        });
    }

    public DadosConta reativarContaPersistida(Sessao sessao, Long id) {
        return atualizarContaPersistida(sessao, id, null, alvo -> {
            if (alvo.isAtivo()) {
                throw new IllegalStateException("A conta já se encontra ativa.");
            }
            alvo.ativar();
        });
    }

    private DadosConta atualizarContaPersistida(Sessao sessao, Long id, String motivoProibirContaPropria,
                                                Consumer<Utilizador> alterar) {
        var ator = exigirSessaoPersistida(sessao);
        ValidacaoId.validarObrigatorio(id, "O identificador do utilizador é obrigatório.");
        if (motivoProibirContaPropria != null && ator.equals(id)) {
            throw new IllegalStateException(motivoProibirContaPropria);
        }
        var dao = new UtilizadorDaoImpl();
        return DatabaseConnection.inTransaction(() -> {
            bloquearContas(dao, ator, id);
            exigirAdministradorGuardado(dao, ator);
            var estado = new ContasMySql().procurarParaEditar(id);
            var alvo = estado.utilizador();
            alterar.accept(alvo);
            if (!dao.atualizar(alvo)) {
                throw new DaoException("Não foi possível guardar a conta.");
            }
            boolean bloqueioAdministrativo = estado.bloqueioAdministrativo()
                    || (alvo.isBloqueado() && estado.bloqueioTemporarioAte() == null);
            return mapearDadosConta(alvo, bloqueioAdministrativo);
        });
    }

    private static void exigirContaAtiva(Utilizador alvo) {
        if (!alvo.isAtivo()) {
            throw new IllegalStateException("Não é possível editar uma conta inativa.");
        }
    }

    public DadosConta bloquearContaPersistida(Sessao sessao, Long idUtilizador) {
        return alterarBloqueioPersistido(sessao, idUtilizador, true);
    }

    public DadosConta desbloquearContaPersistida(Sessao sessao, Long idUtilizador) {
        return alterarBloqueioPersistido(sessao, idUtilizador, false);
    }

    private DadosConta alterarBloqueioPersistido(Sessao sessao, Long idUtilizador, boolean bloquear) {
        var atorId = exigirSessaoPersistida(sessao);
        ValidacaoId.validarObrigatorio(idUtilizador, "O identificador do utilizador é obrigatório.");
        if (bloquear && atorId.equals(idUtilizador)) {
            throw new IllegalStateException("O administrador não pode bloquear a própria conta.");
        }
        var dao = new UtilizadorDaoImpl();
        var dados = new ContasMySql();
        return DatabaseConnection.inTransaction(() -> {
            // O ator permanece ativo durante a operação. A ordem comum evita bloqueios cruzados.
            bloquearContas(dao, atorId, idUtilizador);
            exigirAdministradorGuardado(dao, atorId);
            var atual = dados.procurarParaEditar(idUtilizador);
            var alvo = atual.utilizador();
            if (!alvo.isAtivo()) {
                throw new IllegalStateException("Não é possível alterar o bloqueio de uma conta inativa.");
            }
            if (bloquear) {
                if (atual.bloqueioAdministrativo() || (alvo.isBloqueado() && atual.bloqueioTemporarioAte() == null)) {
                    throw new IllegalStateException("A conta já se encontra sob bloqueio administrativo.");
                }
                alvo.bloquear(LocalDateTime.now());
            } else {
                if (!alvo.isBloqueado()) {
                    throw new IllegalStateException("A conta não se encontra bloqueada.");
                }
                alvo.desbloquear();
            }
            dados.guardarBloqueioAdministrativo(alvo, bloquear);
            return mapearDadosConta(alvo, bloquear);
        });
    }

    private Long exigirSessaoPersistida(Sessao sessao) {
        if (sessao == null || authService.obterSessaoAtiva().orElse(null) != sessao
                || sessao.getUtilizador().getId() == null) {
            throw new SecurityException("É necessária uma sessão ativa de uma conta guardada.");
        }
        return sessao.getUtilizador().getId();
    }

    private static void bloquearContas(UtilizadorDaoImpl dao, long ator, long alvo) {
        long primeiro = Math.min(ator, alvo);
        long segundo = Math.max(ator, alvo);
        if (!dao.bloquearParaAlterar(primeiro) || (segundo != primeiro && !dao.bloquearParaAlterar(segundo))) {
            throw new IllegalArgumentException(MENSAGEM_UTILIZADOR_NAO_ENCONTRADO);
        }
    }

    private static void exigirAdministradorGuardado(UtilizadorDaoImpl dao, Long id) {
        dao.procurarPorId(id).filter(GestaoContasService::isAdministradorAtivoEDesbloqueado)
                .orElseThrow(() -> new SecurityException("Apenas administradores ativos podem executar esta operação."));
    }

    /**
     * Garante que permanece pelo menos um {@code Administrador} ativo e não bloqueado no sistema
     * após excluir {@code alvoAExcluir}.
     *
     * @param alvoAExcluir conta administrativa que se pretende desativar, bloquear ou despromover
     * @throws IllegalStateException se não restar nenhum outro administrador ativo e não bloqueado
     */
    void validarMinimoAdministradoresAtivos(Utilizador alvoAExcluir) {
        int restantes = 0;
        for (Utilizador utilizador : authService.listarUtilizadores()) {
            if (utilizador == alvoAExcluir) {
                continue;
            }
            if (isAdministradorAtivoEDesbloqueado(utilizador)) {
                restantes++;
            }
        }
        if (restantes < 1) {
            throw new IllegalStateException(
                    "Deve permanecer pelo menos um administrador ativo e não bloqueado no sistema.");
        }
    }

    private DadosConta aplicarEdicaoConta(Utilizador alvo, String nome, String novoEmail, String nif) {
        if (!alvo.isAtivo()) {
            throw new IllegalStateException("Não é possível editar uma conta inativa.");
        }
        authService.aplicarPerfilAdministrativo(alvo, nome, novoEmail, nif);
        return mapearDadosConta(alvo);
    }

    private DadosConta aplicarAlteracaoTipo(Utilizador ator, Utilizador alvo, TipoUtilizador novoTipo) {
        if (novoTipo == null) {
            throw new IllegalArgumentException("O novo tipo de utilizador é obrigatório.");
        }
        boolean destinoAdmin = isTipoAdministrador(novoTipo);
        boolean destinoAdulto = isTipoAdulto(novoTipo);
        if (!destinoAdmin && !destinoAdulto) {
            throw new IllegalArgumentException(
                    "Apenas é permitido alterar para o tipo 'Administrador' ou 'Adulto'.");
        }
        if (!isAdministrador(alvo) && !isAdulto(alvo)) {
            throw new IllegalArgumentException("Não é permitido alterar o tipo de utilizador desta conta.");
        }
        if (!novoTipo.isAtivo()) {
            throw new IllegalStateException("O tipo de utilizador indicado encontra-se inativo.");
        }
        if (!alvo.isAtivo()) {
            throw new IllegalStateException("Não é possível alterar o tipo de uma conta inativa.");
        }
        boolean alvoEhAdmin = isAdministrador(alvo);
        if (destinoAdmin == alvoEhAdmin) {
            throw new IllegalStateException("A conta já possui o tipo de utilizador indicado.");
        }
        if (alvo == ator && !destinoAdmin) {
            throw new IllegalStateException("O administrador não pode despromover a própria conta.");
        }
        if (alvoEhAdmin && !destinoAdmin) {
            validarMinimoAdministradoresAtivos(alvo);
        }

        TipoUtilizador tipoControlado = destinoAdmin
                ? AuthService.copiarTipoUtilizador(tipoAdministrador)
                : AuthService.copiarTipoUtilizador(tipoAdulto);

        authService.aplicarTipoAdministrativo(alvo, tipoControlado);
        return mapearDadosConta(alvo);
    }

    private DadosConta aplicarDesativacao(Utilizador ator, Utilizador alvo) {
        if (alvo == ator) {
            throw new IllegalStateException("O administrador não pode desativar a própria conta.");
        }
        if (!alvo.isAtivo()) {
            throw new IllegalStateException("A conta já se encontra inativa.");
        }
        if (isAdministrador(alvo)) {
            validarMinimoAdministradoresAtivos(alvo);
        }
        authService.aplicarAtivoAdministrativo(alvo, false);
        return mapearDadosConta(alvo);
    }

    private DadosConta aplicarReativacao(Utilizador alvo) {
        if (alvo.isAtivo()) {
            throw new IllegalStateException("A conta já se encontra ativa.");
        }
        authService.aplicarAtivoAdministrativo(alvo, true);
        return mapearDadosConta(alvo);
    }

    private DadosConta aplicarBloqueio(Utilizador ator, Utilizador alvo) {
        if (alvo == ator) {
            throw new IllegalStateException("O administrador não pode bloquear a própria conta.");
        }
        if (!alvo.isAtivo()) {
            throw new IllegalStateException("Não é possível bloquear uma conta inativa.");
        }
        if (authService.isBloqueioAdministrativo(alvo)) {
            throw new IllegalStateException("A conta já se encontra sob bloqueio administrativo.");
        }
        if (isAdministrador(alvo)) {
            validarMinimoAdministradoresAtivos(alvo);
        }
        authService.aplicarBloqueioAdministrativo(alvo, true);
        return mapearDadosConta(alvo);
    }

    private DadosConta aplicarDesbloqueio(Utilizador alvo) {
        if (!alvo.isAtivo()) {
            throw new IllegalStateException("Não é possível desbloquear uma conta inativa.");
        }
        if (!alvo.isBloqueado()) {
            throw new IllegalStateException("A conta não se encontra bloqueada.");
        }
        authService.aplicarBloqueioAdministrativo(alvo, false);
        return mapearDadosConta(alvo);
    }

    private Utilizador validarAtorAdministrador(Sessao sessao) {
        if (sessao == null || !sessao.isAtiva()) {
            throw new SecurityException("É necessária uma sessão ativa de administrador.");
        }
        Optional<Sessao> sessaoAtiva = authService.obterSessaoAtiva();
        if (sessaoAtiva.isEmpty() || sessaoAtiva.get() != sessao) {
            throw new SecurityException("A sessão indicada não corresponde à sessão ativa do serviço.");
        }
        Utilizador ator = sessao.getUtilizador();
        if (ator == null || !isInstanciaCanonica(ator)) {
            throw new SecurityException("O utilizador da sessão não é uma conta registada válida.");
        }
        if (!ator.isAtivo() || ator.isBloqueado()) {
            throw new SecurityException("A conta do administrador não se encontra disponível.");
        }
        TipoUtilizador tipoAtor = ator.getTipoUtilizador();
        if (tipoAtor == null || !tipoAtor.isAtivo() || !isTipoAdministrador(tipoAtor)) {
            throw new SecurityException("Apenas administradores ativos podem executar esta operação.");
        }
        return ator;
    }

    private boolean isInstanciaCanonica(Utilizador candidato) {
        for (Utilizador registado : authService.listarUtilizadores()) {
            if (registado == candidato) {
                return true;
            }
        }
        return false;
    }

    private Utilizador resolverAlvoPorEmail(String emailAlvo) {
        if (emailAlvo == null || emailAlvo.isBlank()) {
            throw new IllegalArgumentException("O e-mail do utilizador alvo é obrigatório.");
        }
        return authService.procurarPorEmail(emailAlvo)
                .orElseThrow(() -> new IllegalArgumentException(MENSAGEM_UTILIZADOR_NAO_ENCONTRADO));
    }

    private Utilizador resolverAlvoPorId(Long idUtilizador) {
        ValidacaoId.validarObrigatorio(idUtilizador, "O identificador do utilizador é obrigatório.");
        Utilizador alvo = authService.procurarPorIdRegistado(idUtilizador);
        if (alvo == null) {
            throw new IllegalArgumentException(MENSAGEM_UTILIZADOR_NAO_ENCONTRADO);
        }
        return alvo;
    }

    private DadosConta mapearDadosConta(Utilizador utilizador) {
        return mapearDadosConta(utilizador, authService.isBloqueioAdministrativo(utilizador));
    }

    private DadosConta mapearDadosConta(Utilizador utilizador, boolean bloqueioAdministrativo) {
        TipoUtilizador tipo = utilizador.getTipoUtilizador();
        return new DadosConta(
                utilizador.getId(),
                utilizador.getNome(),
                utilizador.getEmail(),
                utilizador.getNif(),
                tipo != null ? tipo.getDesignacao() : null,
                utilizador.isAtivo(),
                utilizador.isBloqueado(),
                bloqueioAdministrativo,
                utilizador.getDataBloqueio(),
                utilizador.getDataRegisto(),
                utilizador.getUltimoLogin()
        );
    }

    private static boolean isAdministrador(Utilizador utilizador) {
        return utilizador != null && isTipoAdministrador(utilizador.getTipoUtilizador());
    }

    private static boolean isAdulto(Utilizador utilizador) {
        return utilizador != null && isTipoAdulto(utilizador.getTipoUtilizador());
    }

    private static boolean isTipoAdministrador(TipoUtilizador tipo) {
        return tipo != null && TipoUtilizador.DESIGNACAO_ADMINISTRADOR.equalsIgnoreCase(tipo.getDesignacao());
    }

    private static boolean isTipoAdulto(TipoUtilizador tipo) {
        return tipo != null && TipoUtilizador.DESIGNACAO_ADULTO.equalsIgnoreCase(tipo.getDesignacao());
    }

    private static boolean isAdministradorAtivoEDesbloqueado(Utilizador utilizador) {
        if (utilizador == null || !utilizador.isAtivo() || utilizador.isBloqueado()) {
            return false;
        }
        TipoUtilizador tipo = utilizador.getTipoUtilizador();
        return tipo != null && tipo.isAtivo() && isTipoAdministrador(tipo);
    }

    /**
     * DTO imutável que representa o estado administrativo de uma conta de utilizador,
     * sem nunca expor a palavra-passe, o hash nem referências mutáveis do domínio.
     */
    public static final class DadosConta {

        private final Long id;
        private final String nome;
        private final String email;
        private final String nif;
        private final String tipo;
        private final boolean ativo;
        private final boolean bloqueado;
        private final boolean bloqueioAdministrativo;
        private final LocalDateTime dataBloqueio;
        private final LocalDateTime dataRegisto;
        private final LocalDateTime ultimoLogin;

        public DadosConta(Long id, String nome, String email, String nif, String tipo,
                          boolean ativo, boolean bloqueado, boolean bloqueioAdministrativo,
                          LocalDateTime dataBloqueio, LocalDateTime dataRegisto,
                          LocalDateTime ultimoLogin) {
            this.id = id;
            this.nome = nome;
            this.email = email;
            this.nif = nif;
            this.tipo = tipo;
            this.ativo = ativo;
            this.bloqueado = bloqueado;
            this.bloqueioAdministrativo = bloqueioAdministrativo;
            this.dataBloqueio = dataBloqueio;
            this.dataRegisto = dataRegisto;
            this.ultimoLogin = ultimoLogin;
        }

        public Long getId() {
            return id;
        }

        public String getNome() {
            return nome;
        }

        public String getEmail() {
            return email;
        }

        public String getNif() {
            return nif;
        }

        public String getTipo() {
            return tipo;
        }

        public boolean isAtivo() {
            return ativo;
        }

        public boolean isBloqueado() {
            return bloqueado;
        }

        public boolean isBloqueioAdministrativo() {
            return bloqueioAdministrativo;
        }

        public LocalDateTime getDataBloqueio() {
            return dataBloqueio;
        }

        public LocalDateTime getDataRegisto() {
            return dataRegisto;
        }

        public LocalDateTime getUltimoLogin() {
            return ultimoLogin;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (!(obj instanceof DadosConta outro)) {
                return false;
            }
            return ativo == outro.ativo
                    && bloqueado == outro.bloqueado
                    && bloqueioAdministrativo == outro.bloqueioAdministrativo
                    && Objects.equals(id, outro.id)
                    && Objects.equals(nome, outro.nome)
                    && Objects.equals(email, outro.email)
                    && Objects.equals(nif, outro.nif)
                    && Objects.equals(tipo, outro.tipo)
                    && Objects.equals(dataBloqueio, outro.dataBloqueio)
                    && Objects.equals(dataRegisto, outro.dataRegisto)
                    && Objects.equals(ultimoLogin, outro.ultimoLogin);
        }

        @Override
        public int hashCode() {
            return Objects.hash(id, nome, email, nif, tipo, ativo, bloqueado,
                    bloqueioAdministrativo, dataBloqueio, dataRegisto, ultimoLogin);
        }

        @Override
        public String toString() {
            return "DadosConta{"
                    + "id=" + id
                    + ", nome='" + nome + '\''
                    + ", email='" + email + '\''
                    + ", nif='" + nif + '\''
                    + ", tipo='" + tipo + '\''
                    + ", ativo=" + ativo
                    + ", bloqueado=" + bloqueado
                    + ", bloqueioAdministrativo=" + bloqueioAdministrativo
                    + ", dataBloqueio=" + dataBloqueio
                    + ", dataRegisto=" + dataRegisto
                    + ", ultimoLogin=" + ultimoLogin
                    + '}';
        }
    }
}
