package com.gestaofinanceira.service;

import com.gestaofinanceira.model.ValidacaoId;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;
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
 * Serviço de criação e consulta de agregados familiares e individuais (PK6 · UC42, UC45–46).
 * <p>
 * Opera em memória nesta fase, sem persistência JDBC/MySQL, mantendo uma ligação explícita e única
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
 *   <li>a sincronização automática e incremental com {@link AuthService}, sem estado {@code static} global,
 *       sem alterar a tabela {@code agregado} e sem criar vias paralelas que dupliquem o agregado individual;</li>
 *   <li>o respeito pela eliminação lógica ({@code ativo}) e filtragem apenas de participações ativas.</li>
 * </ul>
 */
public final class AgregadoService {

    private final AuthService authService;
    private final PapelAgregado papelGestor;
    private final EstadoParticipacao estadoAtivo;
    private final Clock relogio;

    private final List<Agregado> agregados;
    private final List<MembroGerido> membros;
    private final List<RegistoIndividual> agregadosIndividuais;
    private final Set<Membro> membrosExternosRegistados;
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
        if (authService == null) {
            throw new IllegalArgumentException("O serviço de autenticação é obrigatório.");
        }
        validarCatalogo(papelGestor, estadoAtivo, false);
        if (relogio == null) {
            throw new IllegalArgumentException("O relógio é obrigatório.");
        }

        this.authService = authService;
        this.papelGestor = papelGestor;
        this.estadoAtivo = estadoAtivo;
        this.relogio = relogio;
        this.agregados = new ArrayList<>();
        this.membros = new ArrayList<>();
        this.agregadosIndividuais = new ArrayList<>();
        this.membrosExternosRegistados = Collections.newSetFromMap(new IdentityHashMap<>());
        this.indiceSincronizadoAuth = 0;

        sincronizarRegistosAuth();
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
     * @param gestor utilizador adulto, ativo, não bloqueado, registado no {@link AuthService} e com agregado individual ativo
     * @param nome   nome do agregado (obrigatório, 1 a 100 caracteres)
     * @return resultado contendo o agregado e o membro gestor criados atomicamente
     * @throws IllegalArgumentException se o gestor for nulo, não for {@code Adulto} ou o nome for inválido
     * @throws IllegalStateException    se o gestor não estiver registado no {@link AuthService}, não tiver agregado individual ativo,
     *                                  estiver inativo/bloqueado ou o catálogo estiver inválido
     */
    public ResultadoCriacaoAgregado criarAgregado(Utilizador gestor, String nome) {
        validarCatalogo(papelGestor, estadoAtivo, true);
        sincronizarRegistosAuth();
        validarGestorAdulto(gestor);
        Utilizador gestorRegistado = exigirContaRegistadaComAgregadoIndividualAtivo(gestor);

        LocalDateTime agora = LocalDateTime.now(relogio);
        Agregado agregado = new Agregado(null, nome, agora, true);
        MembroGerido membroGestor = criarMembroGestorGerido(gestorRegistado, agregado, agora);

        agregados.add(agregado);
        membros.add(membroGestor);

        return new ResultadoCriacaoAgregado(agregado, membroGestor, false);
    }

    // =========================================================================
    // Consulta e proteção do agregado individual (sincronizado com D01 / AuthService)
    // =========================================================================

    /**
     * Consulta o agregado individual ativo de um utilizador, sincronizando previamente
     * os registos de conta provenientes do {@link AuthService} associado.
     * Respeita a eliminação lógica: devolve vazio caso o agregado individual esteja inativo ou não exista.
     *
     * @param utilizador utilizador ativo e não bloqueado
     * @return {@link Optional} com o agregado individual ativo, ou vazio se não existir ou estiver inativo
     * @throws IllegalArgumentException se o utilizador ou o seu tipo forem nulos
     * @throws IllegalStateException    se a conta/tipo estiverem inativos/bloqueados ou se as invariantes do agregado estiverem corrompidas
     */
    public Optional<Agregado> consultarAgregadoIndividual(Utilizador utilizador) {
        validarCatalogo(papelGestor, estadoAtivo, true);
        sincronizarRegistosAuth();
        Utilizador titularEfetivo = validarUtilizadorAtivoComCanonico(utilizador);
        RegistoIndividual registo = procurarRegistoIndividualPorUtilizador(titularEfetivo);
        if (registo == null || !registo.agregado.isAtivo()) {
            return Optional.empty();
        }
        Membro gestorAtivo = validarEObterGestorAtivo(registo.agregado);
        if (!mesmoUtilizador(gestorAtivo.getUtilizador(), titularEfetivo)) {
            throw new IllegalStateException(
                    "Invariante violada: o gestor ativo do agregado individual não corresponde ao titular.");
        }
        return Optional.of(registo.agregado);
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
        validarCatalogo(papelGestor, estadoAtivo, true);
        sincronizarRegistosAuth();
        return isAgregadoIndividualInterno(agregado);
    }

    // =========================================================================
    // Registo controlado de participações (base para D06 / D07)
    // =========================================================================

    /**
     * Regista uma participação ({@link Membro}) num agregado já gerido pelo serviço,
     * preservando a proteção estrita do agregado individual e a regra de exatamente um gestor ativo.
     * <p>
     * Se a participação recebida já for uma instância de {@link MembroGerido} compatível com o agregado registado,
     * essa mesma instância é reutilizada diretamente (e marcada como gerida caso ainda não o esteja).
     * Caso contrário, o serviço cria e regista uma participação gerida protegida e devolve-a: a referência
     * devolvida constitui a única fonte de verdade gerida pelo serviço (incluindo para atribuição posterior
     * de {@code id} via {@link Membro#setId(Long)}), evitando representações contraditórias.
     *
     * @param membro participação a registar
     * @return a participação gerida (fonte de verdade armazenada pelo serviço)
     * @throws IllegalArgumentException se o membro, utilizador, agregado, papel, estado ou data de entrada forem nulos ou incompatíveis
     * @throws IllegalStateException    se o agregado não existir/estiver inativo, for individual, já tiver gestor ativo,
     *                                  ou se a participação/utilizador já estiverem ativos no mesmo agregado
     */
    public Membro registarMembro(Membro membro) {
        validarCatalogo(papelGestor, estadoAtivo, true);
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
        if (membro.getEstadoParticipacao() == null
                || membro.getEstadoParticipacao().getDesignacao() == null
                || membro.getEstadoParticipacao().getDesignacao().isBlank()) {
            throw new IllegalArgumentException("O estado da participação é obrigatório.");
        }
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

        Utilizador utilizadorCanonico = procurarUtilizadorCanonico(utilizador);
        Utilizador utilizadorEfetivo = (utilizadorCanonico != null) ? utilizadorCanonico : utilizador;

        validarCompatibilidadeTipoEPapel(utilizador, membro.getPapelAgregado());
        if (utilizadorEfetivo != utilizador) {
            if (utilizadorEfetivo.getTipoUtilizador() == null) {
                throw new IllegalStateException(
                        "O utilizador canónico associado não possui tipo de utilizador válido.");
            }
            validarCompatibilidadeTipoEPapel(utilizadorEfetivo, membro.getPapelAgregado());
        }

        if (membrosExternosRegistados.contains(membro) || contemMembro(membro)) {
            throw new IllegalStateException("A participação indicada já está registada neste serviço.");
        }

        if (membro.isAtivo()) {
            validarUtilizadorAtivo(utilizador);
            if (utilizadorCanonico != null && utilizadorCanonico != utilizador) {
                validarUtilizadorAtivo(utilizadorCanonico);
            }
            if (isPapelGestor(membro.getPapelAgregado())) {
                throw new IllegalStateException("O agregado já possui um gestor ativo.");
            }
            if (temParticipacaoAtiva(agregadoRegistado, utilizadorEfetivo)) {
                throw new IllegalStateException("O utilizador já possui uma participação ativa neste agregado.");
            }
        }

        MembroGerido membroGerido;
        if (membro instanceof MembroGerido existente) {
            if (!existente.isGerido()) {
                if (existente.getAgregado() != agregadoRegistado) {
                    existente.setAgregado(agregadoRegistado);
                }
                if (existente.getUtilizador() != utilizadorEfetivo) {
                    existente.setUtilizador(utilizadorEfetivo);
                }
                existente.marcarComoGerido();
            } else {
                if (existente.getAgregado() != agregadoRegistado) {
                    throw new IllegalStateException(
                            "A participação gerida aponta para uma instância distinta do agregado registado.");
                }
                if (existente.getUtilizador() != utilizadorEfetivo) {
                    throw new IllegalStateException(
                            "A participação gerida aponta para uma instância distinta do utilizador canónico.");
                }
            }
            membroGerido = existente;
            membros.add(membroGerido);
        } else {
            membroGerido = criarMembroGeridoDe(membro, agregadoRegistado, utilizadorEfetivo);
            membros.add(membroGerido);
            membrosExternosRegistados.add(membro);
        }
        return membroGerido;
    }

    // =========================================================================
    // UC45 e UC46 · Consultar agregados, detalhes e membros
    // =========================================================================

    /**
     * Lista todos os agregados ativos nos quais o utilizador possui participação ativa (UC45).
     * Exclui agregados desativados ({@code ativo == false}) e participações {@code Pendente}, {@code Saiu} ou {@code Removido}.
     *
     * @param utilizador utilizador ativo e não bloqueado
     * @return lista imutável de agregados ativos do utilizador
     * @throws IllegalArgumentException se o utilizador ou o seu tipo forem nulos
     * @throws IllegalStateException    se o utilizador estiver inativo/bloqueado ou se algum agregado apresentar invariante corrompida
     */
    public List<Agregado> listarAgregadosDoUtilizador(Utilizador utilizador) {
        validarCatalogo(papelGestor, estadoAtivo, true);
        sincronizarRegistosAuth();
        Utilizador utilizadorEfetivo = validarUtilizadorAtivoComCanonico(utilizador);
        List<Agregado> resultado = new ArrayList<>();
        for (Agregado agregado : agregados) {
            if (!agregado.isAtivo()) {
                continue;
            }
            if (temParticipacaoAtiva(agregado, utilizadorEfetivo)) {
                validarEObterGestorAtivo(agregado);
                resultado.add(agregado);
            }
        }
        return Collections.unmodifiableList(resultado);
    }

    /**
     * Lista todos os agregados ativos em que o utilizador indicado é o gestor ativo (UC45).
     *
     * @param gestor utilizador ativo e não bloqueado
     * @return lista imutável de agregados ativos geridos pelo utilizador
     * @throws IllegalArgumentException se o utilizador ou o seu tipo forem nulos
     * @throws IllegalStateException    se o utilizador estiver inativo/bloqueado ou se algum agregado apresentar invariante corrompida
     */
    public List<Agregado> listarAgregadosGeridosPor(Utilizador gestor) {
        validarCatalogo(papelGestor, estadoAtivo, true);
        sincronizarRegistosAuth();
        Utilizador gestorEfetivo = validarUtilizadorAtivoComCanonico(gestor);
        List<Agregado> resultado = new ArrayList<>();
        for (Agregado agregado : agregados) {
            if (!agregado.isAtivo()) {
                continue;
            }
            if (temParticipacaoAtivaComoGestor(agregado, gestorEfetivo)) {
                validarEObterGestorAtivo(agregado);
                resultado.add(agregado);
            }
        }
        return Collections.unmodifiableList(resultado);
    }

    /**
     * Consulta o detalhe de um agregado ativo, incluindo o seu gestor ativo e a lista de membros ativos (UC46).
     * Apenas membros com participação ativa no agregado ({@code Gestor}, {@code Membro} ou {@code Crianca})
     * têm permissão de consulta; não-membros (incluindo {@code Administrador}) são rejeitados.
     *
     * @param agregado    agregado a consultar
     * @param solicitante utilizador que solicita a consulta
     * @return detalhe imutável do agregado com gestor ativo, membros ativos e indicação se é individual
     * @throws IllegalArgumentException se o agregado ou o solicitante forem nulos
     * @throws IllegalStateException    se o agregado não existir/estiver inativo, se o solicitante não estiver ativo/autorizado
     *                                  ou se a invariante de gestor único estiver violada
     */
    public DetalheAgregado consultarAgregado(Agregado agregado, Utilizador solicitante) {
        validarCatalogo(papelGestor, estadoAtivo, true);
        sincronizarRegistosAuth();
        Utilizador solicitanteEfetivo = validarUtilizadorAtivoComCanonico(solicitante);
        Agregado agregadoRegistado = exigirAgregadoAtivo(agregado);
        exigirMembroAtivoNoAgregado(agregadoRegistado, solicitanteEfetivo);

        Membro gestorAtivo = validarEObterGestorAtivo(agregadoRegistado);
        List<Membro> membrosAtivos = obterMembrosAtivosInterno(agregadoRegistado);
        boolean individual = isAgregadoIndividualInterno(agregadoRegistado);

        return new DetalheAgregado(agregadoRegistado, gestorAtivo, membrosAtivos, individual);
    }

    /**
     * Lista os membros com participação ativa ({@code Ativa} e sem data de saída) de um agregado ativo (UC46).
     * Apenas membros com participação ativa no agregado têm permissão de consulta.
     *
     * @param agregado    agregado a consultar
     * @param solicitante utilizador que solicita a consulta
     * @return lista imutável de membros ativos do agregado
     * @throws IllegalArgumentException se o agregado ou o solicitante forem nulos
     * @throws IllegalStateException    se o agregado não existir/estiver inativo, se o solicitante não estiver ativo/autorizado
     *                                  ou se a invariante de gestor único estiver violada
     */
    public List<Membro> listarMembrosAtivos(Agregado agregado, Utilizador solicitante) {
        validarCatalogo(papelGestor, estadoAtivo, true);
        sincronizarRegistosAuth();
        Utilizador solicitanteEfetivo = validarUtilizadorAtivoComCanonico(solicitante);
        Agregado agregadoRegistado = exigirAgregadoAtivo(agregado);
        exigirMembroAtivoNoAgregado(agregadoRegistado, solicitanteEfetivo);
        validarEObterGestorAtivo(agregadoRegistado);

        return Collections.unmodifiableList(obterMembrosAtivosInterno(agregadoRegistado));
    }

    /**
     * Obtém o único gestor adulto ativo de um agregado ativo.
     *
     * @param agregado agregado a consultar
     * @return participação ativa do gestor
     * @throws IllegalArgumentException se o agregado for nulo
     * @throws IllegalStateException    se o agregado não existir/estiver inativo ou se não existir exatamente um gestor adulto ativo
     */
    public Membro obterGestorAtivo(Agregado agregado) {
        validarCatalogo(papelGestor, estadoAtivo, true);
        sincronizarRegistosAuth();
        Agregado agregadoRegistado = exigirAgregadoAtivo(agregado);
        return validarEObterGestorAtivo(agregadoRegistado);
    }

    /**
     * Procura um agregado ativo registado pelo seu identificador persistente ({@code INT UNSIGNED}).
     * Respeita a eliminação lógica, devolvendo vazio caso o agregado esteja inativo ou não exista.
     *
     * @param id identificador positivo do agregado
     * @return {@link Optional} com o agregado ativo encontrado ou vazio
     * @throws IllegalArgumentException se {@code id} for nulo ou fora do intervalo válido
     * @throws IllegalStateException    se o agregado encontrado apresentar invariante de gestor corrompida
     */
    public Optional<Agregado> procurarPorId(Long id) {
        validarCatalogo(papelGestor, estadoAtivo, true);
        sincronizarRegistosAuth();
        ValidacaoId.validarObrigatorio(id, "O identificador do agregado é obrigatório.");
        for (Agregado agregado : agregados) {
            if (id.equals(agregado.getId())) {
                if (!agregado.isAtivo()) {
                    return Optional.empty();
                }
                validarEObterGestorAtivo(agregado);
                return Optional.of(agregado);
            }
        }
        return Optional.empty();
    }

    // =========================================================================
    // Auxiliares internos e validações
    // =========================================================================

    private void sincronizarRegistosAuth() {
        List<Utilizador> utilizadoresAuth = authService.listarUtilizadores();
        List<Agregado> agregadosAuth = authService.listarAgregados();
        List<Membro> membrosAuth = authService.listarMembros();

        int total = utilizadoresAuth.size();
        if (total != agregadosAuth.size() || total != membrosAuth.size()) {
            throw new IllegalStateException(
                    "Estado incoerente no AuthService: listas de utilizadores, agregados e membros desalinhadas.");
        }
        if (indiceSincronizadoAuth > total) {
            throw new IllegalStateException(
                    "Estado incoerente no AuthService: o número de registos diminuiu após sincronização anterior.");
        }

        for (int i = indiceSincronizadoAuth; i < total; i++) {
            Utilizador titular = utilizadoresAuth.get(i);
            Agregado agregadoIndividual = agregadosAuth.get(i);
            Membro membroOrigem = membrosAuth.get(i);

            if (titular == null || agregadoIndividual == null || membroOrigem == null) {
                throw new IllegalStateException(
                        "Estado incoerente no AuthService: registo de conta com elementos nulos.");
            }
            if (!(membroOrigem instanceof MembroGerido membroGestor) || !membroGestor.isGerido()) {
                throw new IllegalStateException(
                        "Estado incoerente no AuthService: a participação inicial não corresponde a um MembroGerido protegido.");
            }
            if (!mesmoUtilizador(membroGestor.getUtilizador(), titular)
                    || !mesmoAgregado(membroGestor.getAgregado(), agregadoIndividual)) {
                throw new IllegalStateException(
                        "Estado incoerente no AuthService: a participação inicial não coincide com o titular ou agregado individual.");
            }
            if (!membroGestor.isAtivo() || !isPapelGestor(membroGestor.getPapelAgregado())) {
                throw new IllegalStateException(
                        "Estado incoerente no AuthService: a participação inicial do agregado individual não está ativa como gestor.");
            }

            if (procurarRegistoIndividualPorUtilizador(titular) != null
                    || procurarAgregadoRegistado(agregadoIndividual) != null
                    || contemMembro(membroGestor)) {
                indiceSincronizadoAuth = i + 1;
                continue;
            }

            agregados.add(agregadoIndividual);
            membros.add(membroGestor);
            agregadosIndividuais.add(new RegistoIndividual(titular, agregadoIndividual, membroGestor));
            indiceSincronizadoAuth = i + 1;
        }
    }

    private Utilizador exigirContaRegistadaComAgregadoIndividualAtivo(Utilizador gestor) {
        Utilizador contaRegistada = procurarUtilizadorRegistadoEmAuth(gestor);
        if (contaRegistada == null) {
            throw new IllegalStateException(
                    "A conta do gestor não está registada no AuthService associado (RN-18).");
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
        if (!mesmoUtilizador(gestorIndividual.getUtilizador(), contaRegistada)
                || gestorIndividual != registoIndividual.membroGestor) {
            throw new IllegalStateException(
                    "Invariante violada: o gestor ativo do agregado individual não corresponde ao titular.");
        }
        return contaRegistada;
    }

    private Utilizador procurarUtilizadorRegistadoEmAuth(Utilizador alvo) {
        for (Utilizador registado : authService.listarUtilizadores()) {
            if (mesmoUtilizador(registado, alvo)) {
                return registado;
            }
        }
        return null;
    }

    private Utilizador procurarUtilizadorCanonico(Utilizador alvo) {
        Utilizador registadoAuth = procurarUtilizadorRegistadoEmAuth(alvo);
        if (registadoAuth != null) {
            return registadoAuth;
        }
        for (Membro membro : membros) {
            if (membro.getUtilizador() != null && mesmoUtilizador(membro.getUtilizador(), alvo)) {
                return membro.getUtilizador();
            }
        }
        return null;
    }

    private Utilizador validarUtilizadorAtivoComCanonico(Utilizador utilizador) {
        validarUtilizadorAtivo(utilizador);
        Utilizador canonico = procurarUtilizadorCanonico(utilizador);
        if (canonico != null && canonico != utilizador) {
            validarUtilizadorAtivo(canonico);
            return canonico;
        }
        return utilizador;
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
                origem.getPapelAgregado(),
                origem.getEstadoParticipacao(),
                origem.getConvite(),
                origem.getTipoTrabalhador(),
                origem.getRendimentoMensal(),
                origem.getDataEntrada(),
                origem.getDataSaida()
        );
        membro.marcarComoGerido();
        return membro;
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

    private Membro validarEObterGestorAtivo(Agregado agregado) {
        Membro gestorEncontrado = null;
        for (Membro membro : membros) {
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

    private boolean temParticipacaoAtiva(Agregado agregado, Utilizador utilizador) {
        for (Membro membro : membros) {
            if (membro.getAgregado() != null
                    && mesmoAgregado(membro.getAgregado(), agregado)
                    && membro.getUtilizador() != null
                    && mesmoUtilizador(membro.getUtilizador(), utilizador)
                    && membro.isAtivo()) {
                return true;
            }
        }
        return false;
    }

    private boolean temParticipacaoAtivaComoGestor(Agregado agregado, Utilizador utilizador) {
        for (Membro membro : membros) {
            if (membro.getAgregado() != null
                    && mesmoAgregado(membro.getAgregado(), agregado)
                    && membro.getUtilizador() != null
                    && mesmoUtilizador(membro.getUtilizador(), utilizador)
                    && membro.isAtivo()
                    && isPapelGestor(membro.getPapelAgregado())) {
                return true;
            }
        }
        return false;
    }

    private Agregado procurarAgregadoRegistado(Agregado alvo) {
        for (Agregado agregado : agregados) {
            if (mesmoAgregado(agregado, alvo)) {
                return agregado;
            }
        }
        return null;
    }

    private boolean contemMembro(Membro alvo) {
        for (Membro membro : membros) {
            if (mesmoMembro(membro, alvo)) {
                return true;
            }
        }
        return false;
    }

    private RegistoIndividual procurarRegistoIndividualPorUtilizador(Utilizador utilizador) {
        for (RegistoIndividual registo : agregadosIndividuais) {
            if (mesmoUtilizador(registo.titular, utilizador)) {
                return registo;
            }
        }
        return null;
    }

    private boolean isAgregadoIndividualInterno(Agregado agregado) {
        for (RegistoIndividual registo : agregadosIndividuais) {
            if (mesmoAgregado(registo.agregado, agregado)) {
                return true;
            }
        }
        return false;
    }

    private static void validarCatalogo(PapelAgregado papelGestor, EstadoParticipacao estadoAtivo,
                                        boolean erroComoEstado) {
        if (papelGestor == null || !PapelAgregado.GESTOR.equalsIgnoreCase(papelGestor.getDesignacao())) {
            lancarErroCatalogo("Indica o papel 'Gestor' do catálogo.", erroComoEstado);
        }
        if (estadoAtivo == null || !EstadoParticipacao.DESIGNACAO_ATIVA.equalsIgnoreCase(estadoAtivo.getDesignacao())) {
            lancarErroCatalogo("Indica o estado de participação 'Ativa' do catálogo.", erroComoEstado);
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

    private static boolean mesmoUtilizador(Utilizador a, Utilizador b) {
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
            this.agregado = agregado;
            this.membroGestor = membroGestor;
            this.individual = individual;
        }

        /**
         * Devolve o agregado criado ou registado.
         *
         * @return agregado associado
         */
        public Agregado getAgregado() {
            return agregado;
        }

        /**
         * Devolve a participação de gestor ativo associada ao agregado.
         *
         * @return membro gestor
         */
        public Membro getMembroGestor() {
            return membroGestor;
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
                copia.add(membro);
            }
            this.agregado = agregado;
            this.gestorAtivo = gestorAtivo;
            this.membrosAtivos = Collections.unmodifiableList(copia);
            this.individual = individual;
        }

        /**
         * Devolve o agregado consultado.
         *
         * @return agregado consultado
         */
        public Agregado getAgregado() {
            return agregado;
        }

        /**
         * Devolve o único gestor ativo do agregado.
         *
         * @return membro gestor ativo
         */
        public Membro getGestorAtivo() {
            return gestorAtivo;
        }

        /**
         * Devolve uma vista imutável dos membros com participação ativa no agregado.
         *
         * @return lista imutável de membros ativos
         */
        public List<Membro> getMembrosAtivos() {
            return membrosAtivos;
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
}
