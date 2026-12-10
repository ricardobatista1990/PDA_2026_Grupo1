package com.gestaofinanceira.service;

import com.gestaofinanceira.model.ValidacaoId;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Serviço de criação e consulta de agregados familiares e individuais (PK6 · UC42, UC45–46).
 * <p>
 * Opera em memória nesta fase, sem persistência JDBC/MySQL, garantindo:
 * <ul>
 *   <li>que apenas utilizadores adultos ativos e não bloqueados podem criar ou gerir agregados;</li>
 *   <li>a criação atómica do {@link Agregado} e do respetivo {@link Membro} inicial com papel {@code Gestor}
 *       e estado {@code Ativa};</li>
 *   <li>a invariante de exatamente um gestor adulto ativo por agregado;</li>
 *   <li>a gestão em memória e proteção estrita do agregado individual (sem alterar a tabela {@code agregado});</li>
 *   <li>o respeito pela eliminação lógica ({@code ativo}) e filtragem apenas de participações ativas.</li>
 * </ul>
 */
public final class AgregadoService {

    private static final int MAX_NOME_AGREGADO = 100;
    private static final String PREFIXO_AGREGADO_PADRAO = "Agregado de ";

    private final PapelAgregado papelGestor;
    private final EstadoParticipacao estadoAtivo;
    private final Clock relogio;

    private final List<Agregado> agregados;
    private final List<Membro> membros;
    private final List<RegistoIndividual> agregadosIndividuais;

    /**
     * Construtor com relógio do sistema.
     *
     * @param papelGestor papel {@code Gestor} do catálogo
     * @param estadoAtivo estado de participação {@code Ativa} do catálogo
     * @throws IllegalArgumentException se algum objeto de catálogo for nulo ou inválido
     */
    public AgregadoService(PapelAgregado papelGestor, EstadoParticipacao estadoAtivo) {
        this(papelGestor, estadoAtivo, Clock.systemDefaultZone());
    }

    /**
     * Construtor completo com relógio configurável (útil para testes determinísticos).
     *
     * @param papelGestor papel {@code Gestor} do catálogo
     * @param estadoAtivo estado de participação {@code Ativa} do catálogo
     * @param relogio     relógio utilizado para datas de criação e entrada
     * @throws IllegalArgumentException se algum argumento for nulo ou inválido
     */
    public AgregadoService(PapelAgregado papelGestor, EstadoParticipacao estadoAtivo, Clock relogio) {
        validarCatalogo(papelGestor, estadoAtivo, false);
        if (relogio == null) {
            throw new IllegalArgumentException("O relógio é obrigatório.");
        }

        this.papelGestor = papelGestor;
        this.estadoAtivo = estadoAtivo;
        this.relogio = relogio;
        this.agregados = new ArrayList<>();
        this.membros = new ArrayList<>();
        this.agregadosIndividuais = new ArrayList<>();
    }

    // =========================================================================
    // UC42 · Criar agregado
    // =========================================================================

    /**
     * Cria um novo agregado familiar/partilhado com o utilizador adulto indicado como único gestor ativo (UC42).
     * <p>
     * Um utilizador adulto pode criar múltiplos agregados e são permitidos nomes repetidos
     * (alinhado com a tabela {@code agregado} no SQL). Não exige registo prévio do agregado individual.
     *
     * @param gestor utilizador adulto, ativo e não bloqueado que assume o papel de {@code Gestor}
     * @param nome   nome do agregado (obrigatório, 1 a 100 caracteres)
     * @return resultado contendo o agregado e o membro gestor criados atomicamente
     * @throws IllegalArgumentException se o gestor for nulo, não for {@code Adulto} ou o nome for inválido
     * @throws IllegalStateException    se o gestor, o seu tipo de utilizador ou o catálogo estiverem inválidos/inativos ou a conta estiver bloqueada
     */
    public ResultadoCriacaoAgregado criarAgregado(Utilizador gestor, String nome) {
        validarCatalogo(papelGestor, estadoAtivo, true);
        validarGestorAdulto(gestor);

        LocalDateTime agora = LocalDateTime.now(relogio);
        Agregado agregado = new Agregado(null, nome, agora, true);
        MembroGerido membroGestor = criarMembroGestorGerido(gestor, agregado, agora);

        agregados.add(agregado);
        membros.add(membroGestor);

        return new ResultadoCriacaoAgregado(agregado, membroGestor, false);
    }

    // =========================================================================
    // Ponte com D01 (AuthService) e gestão do agregado individual
    // =========================================================================

    /**
     * Regista no {@link AgregadoService} o agregado individual e o membro gestor produzidos
     * pelo registo de conta da tarefa D01 ({@link AuthService#registarConta}).
     *
     * @param registo resultado devolvido por {@link AuthService}
     * @return resultado confirmando o registo do agregado individual
     * @throws IllegalArgumentException se o registo ou os seus elementos forem nulos ou incoerentes
     * @throws IllegalStateException    se o agregado ou utilizador não cumprirem as regras de estado ou já existir agregado individual registado
     */
    public ResultadoCriacaoAgregado registarAgregadoIndividual(AuthService.ResultadoRegisto registo) {
        if (registo == null) {
            throw new IllegalArgumentException("O resultado do registo é obrigatório.");
        }
        if (!mesmoUtilizador(registo.getUtilizador(), registo.getMembro().getUtilizador())) {
            throw new IllegalArgumentException("O utilizador do registo não coincide com o utilizador do membro gestor.");
        }
        return registarAgregadoIndividual(registo.getAgregado(), registo.getMembro());
    }

    /**
     * Regista em memória um agregado individual previamente criado e o respetivo membro gestor.
     *
     * @param agregadoIndividual agregado individual ativo
     * @param membroGestor       participação ativa de {@code Gestor} (sem convite) associada ao agregado
     * @return resultado confirmando o registo do agregado individual
     * @throws IllegalArgumentException se os argumentos forem nulos ou estruturalmente incoerentes
     * @throws IllegalStateException    se o agregado/utilizador/membro não estiverem ativos, se o agregado já existir ou se o utilizador já tiver agregado individual
     */
    public ResultadoCriacaoAgregado registarAgregadoIndividual(Agregado agregadoIndividual, Membro membroGestor) {
        validarCatalogo(papelGestor, estadoAtivo, true);
        if (agregadoIndividual == null) {
            throw new IllegalArgumentException("O agregado individual é obrigatório.");
        }
        if (membroGestor == null) {
            throw new IllegalArgumentException("O membro gestor é obrigatório.");
        }
        if (!agregadoIndividual.isAtivo()) {
            throw new IllegalStateException("O agregado individual tem de estar ativo.");
        }
        if (membroGestor.getAgregado() == null || !mesmoAgregado(membroGestor.getAgregado(), agregadoIndividual)) {
            throw new IllegalArgumentException("O membro gestor não pertence ao agregado individual indicado.");
        }

        Utilizador gestor = membroGestor.getUtilizador();
        validarGestorAdulto(gestor);

        if (!isPapelGestor(membroGestor.getPapelAgregado())) {
            throw new IllegalArgumentException("A participação inicial do agregado individual deve ter o papel 'Gestor'.");
        }
        if (!membroGestor.isAtivo()) {
            throw new IllegalStateException("A participação do gestor no agregado individual tem de estar ativa.");
        }
        if (membroGestor.getConvite() != null) {
            throw new IllegalArgumentException("O gestor do agregado individual não pode ter convite associado.");
        }
        if (membroGestor.getDataEntrada() == null) {
            throw new IllegalArgumentException("A data de entrada do membro gestor é obrigatória.");
        }
        if (procurarAgregadoRegistado(agregadoIndividual) != null) {
            throw new IllegalStateException("O agregado indicado já está registado neste serviço.");
        }
        if (contemMembro(membroGestor)) {
            throw new IllegalStateException("O membro indicado já está registado neste serviço.");
        }
        if (procurarRegistoIndividualPorUtilizador(gestor) != null) {
            throw new IllegalStateException("O utilizador já possui um agregado individual registado.");
        }

        agregados.add(agregadoIndividual);
        membros.add(membroGestor);
        agregadosIndividuais.add(new RegistoIndividual(gestor, agregadoIndividual));

        return new ResultadoCriacaoAgregado(agregadoIndividual, membroGestor, true);
    }

    /**
     * Garante, de forma idempotente, a existência do agregado individual de um utilizador adulto
     * com nome padrão ({@code "Agregado de <nome>"}).
     *
     * @param adulto utilizador adulto ativo e não bloqueado
     * @return resultado contendo o agregado individual (existente ou recém-criado) e o respetivo gestor
     * @throws IllegalArgumentException se o utilizador for nulo ou não for {@code Adulto}
     * @throws IllegalStateException    se a conta/tipo/catálogo estiverem inválidos ou se o agregado individual existente estiver corrompido/inativo
     */
    public ResultadoCriacaoAgregado garantirAgregadoIndividual(Utilizador adulto) {
        return garantirAgregadoIndividual(adulto, null);
    }

    /**
     * Garante, de forma idempotente, a existência do agregado individual de um utilizador adulto.
     * Se o utilizador já tiver um agregado individual registado, devolve-o após validar as invariantes;
     * caso contrário, cria-o atomicamente com o nome indicado (ou padrão se nulo/vazio).
     *
     * @param adulto       utilizador adulto ativo e não bloqueado
     * @param nomeAgregado nome opcional para criação do agregado individual (se nulo/vazio, usa nome padrão)
     * @return resultado contendo o agregado individual e o respetivo gestor ativo
     * @throws IllegalArgumentException se o utilizador for inválido ou o nome exceder os limites
     * @throws IllegalStateException    se a conta/tipo/catálogo estiverem inválidos ou se o agregado individual existente estiver corrompido/inativo
     */
    public ResultadoCriacaoAgregado garantirAgregadoIndividual(Utilizador adulto, String nomeAgregado) {
        validarCatalogo(papelGestor, estadoAtivo, true);
        validarGestorAdulto(adulto);

        RegistoIndividual existente = procurarRegistoIndividualPorUtilizador(adulto);
        if (existente != null) {
            if (!existente.agregado.isAtivo()) {
                throw new IllegalStateException("O agregado individual do utilizador encontra-se inativo.");
            }
            Membro gestorAtivo = validarEObterGestorAtivo(existente.agregado);
            if (!mesmoUtilizador(gestorAtivo.getUtilizador(), adulto)) {
                throw new IllegalStateException(
                        "Invariante violada: o gestor ativo do agregado individual não corresponde ao titular.");
            }
            return new ResultadoCriacaoAgregado(existente.agregado, gestorAtivo, true);
        }

        String nomeFinal = (nomeAgregado == null || nomeAgregado.isBlank())
                ? gerarNomeAgregadoPadrao(adulto.getNome())
                : nomeAgregado;

        LocalDateTime agora = LocalDateTime.now(relogio);
        Agregado agregado = new Agregado(null, nomeFinal, agora, true);
        MembroGerido membroGestor = criarMembroGestorGerido(adulto, agregado, agora);

        agregados.add(agregado);
        membros.add(membroGestor);
        agregadosIndividuais.add(new RegistoIndividual(adulto, agregado));

        return new ResultadoCriacaoAgregado(agregado, membroGestor, true);
    }

    /**
     * Consulta o agregado individual ativo de um utilizador.
     * Respeita a eliminação lógica: devolve vazio caso o agregado individual esteja inativo ou não exista.
     *
     * @param utilizador utilizador ativo e não bloqueado
     * @return {@link Optional} com o agregado individual ativo, ou vazio se não existir ou estiver inativo
     * @throws IllegalArgumentException se o utilizador ou o seu tipo forem nulos
     * @throws IllegalStateException    se a conta/tipo estiverem inativos/bloqueados ou se as invariantes do agregado estiverem corrompidas
     */
    public Optional<Agregado> consultarAgregadoIndividual(Utilizador utilizador) {
        validarCatalogo(papelGestor, estadoAtivo, true);
        validarUtilizadorAtivo(utilizador);
        RegistoIndividual registo = procurarRegistoIndividualPorUtilizador(utilizador);
        if (registo == null || !registo.agregado.isAtivo()) {
            return Optional.empty();
        }
        Membro gestorAtivo = validarEObterGestorAtivo(registo.agregado);
        if (!mesmoUtilizador(gestorAtivo.getUtilizador(), utilizador)) {
            throw new IllegalStateException(
                    "Invariante violada: o gestor ativo do agregado individual não corresponde ao titular.");
        }
        return Optional.of(registo.agregado);
    }

    /**
     * Indica se o agregado fornecido corresponde a um agregado individual registado neste serviço.
     *
     * @param agregado agregado a verificar
     * @return {@code true} se estiver marcado como agregado individual; {@code false} caso contrário
     * @throws IllegalArgumentException se o agregado for nulo
     */
    public boolean isAgregadoIndividual(Agregado agregado) {
        if (agregado == null) {
            throw new IllegalArgumentException("O agregado é obrigatório.");
        }
        return isAgregadoIndividualInterno(agregado);
    }

    // =========================================================================
    // Registo controlado de participações (base para D06 / D07)
    // =========================================================================

    /**
     * Regista uma participação ({@link Membro}) num agregado já gerido pelo serviço,
     * preservando a proteção estrita do agregado individual e a regra de exatamente um gestor ativo.
     *
     * @param membro participação a registar
     * @throws IllegalArgumentException se o membro, agregado, utilizador, papel ou estado forem nulos ou incompatíveis
     * @throws IllegalStateException    se o agregado não existir/estiver inativo, for individual, já tiver gestor ativo,
     *                                  ou se o utilizador já tiver participação ativa no mesmo agregado
     */
    public void registarMembro(Membro membro) {
        validarCatalogo(papelGestor, estadoAtivo, true);
        if (membro == null) {
            throw new IllegalArgumentException("O membro é obrigatório.");
        }
        if (membro.getAgregado() == null) {
            throw new IllegalArgumentException("O agregado do membro é obrigatório.");
        }
        if (membro.getPapelAgregado() == null) {
            throw new IllegalArgumentException("O papel no agregado é obrigatório.");
        }
        if (membro.getEstadoParticipacao() == null) {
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

        Utilizador utilizador = membro.getUtilizador();
        if (utilizador == null || utilizador.getTipoUtilizador() == null) {
            throw new IllegalArgumentException("O utilizador e o respetivo tipo de utilizador são obrigatórios.");
        }
        validarCompatibilidadeTipoEPapel(utilizador, membro.getPapelAgregado());

        if (contemMembro(membro)) {
            throw new IllegalStateException("A participação indicada já está registada neste serviço.");
        }

        if (membro.isAtivo()) {
            validarUtilizadorAtivo(utilizador);
            if (isPapelGestor(membro.getPapelAgregado())) {
                throw new IllegalStateException("O agregado já possui um gestor ativo.");
            }
            if (temParticipacaoAtiva(agregadoRegistado, utilizador)) {
                throw new IllegalStateException("O utilizador já possui uma participação ativa neste agregado.");
            }
        }

        membros.add(membro);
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
        validarUtilizadorAtivo(utilizador);
        List<Agregado> resultado = new ArrayList<>();
        for (Agregado agregado : agregados) {
            if (!agregado.isAtivo()) {
                continue;
            }
            if (temParticipacaoAtiva(agregado, utilizador)) {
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
        validarUtilizadorAtivo(gestor);
        List<Agregado> resultado = new ArrayList<>();
        for (Agregado agregado : agregados) {
            if (!agregado.isAtivo()) {
                continue;
            }
            if (temParticipacaoAtivaComoGestor(agregado, gestor)) {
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
        validarUtilizadorAtivo(solicitante);
        Agregado agregadoRegistado = exigirAgregadoAtivo(agregado);
        exigirMembroAtivoNoAgregado(agregadoRegistado, solicitante);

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
        validarUtilizadorAtivo(solicitante);
        Agregado agregadoRegistado = exigirAgregadoAtivo(agregado);
        exigirMembroAtivoNoAgregado(agregadoRegistado, solicitante);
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

    private MembroGerido criarMembroGestorGerido(Utilizador gestor, Agregado agregado, LocalDateTime agora) {
        MembroGerido membro = new MembroGerido(gestor, agregado, papelGestor, estadoAtivo, agora);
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

    private static String gerarNomeAgregadoPadrao(String nomeUtilizador) {
        if (nomeUtilizador == null || nomeUtilizador.isBlank()) {
            throw new IllegalArgumentException(
                    "O nome do utilizador é obrigatório para gerar o nome padrão do agregado.");
        }
        String sugerido = PREFIXO_AGREGADO_PADRAO + nomeUtilizador.strip();
        if (sugerido.codePointCount(0, sugerido.length()) <= MAX_NOME_AGREGADO) {
            return sugerido;
        }
        int indiceCorte = sugerido.offsetByCodePoints(0, MAX_NOME_AGREGADO);
        return sugerido.substring(0, indiceCorte).stripTrailing();
    }

    // =========================================================================
    // Classes internas auxiliares e DTOs imutáveis
    // =========================================================================

    private static final class RegistoIndividual {
        private final Utilizador titular;
        private final Agregado agregado;

        private RegistoIndividual(Utilizador titular, Agregado agregado) {
            this.titular = titular;
            this.agregado = agregado;
        }
    }

    /**
     * Subclasse interna de {@link Membro} que protege os campos estruturais de uma participação
     * criada pelo {@link AgregadoService}, impedindo mutações externas que violem as invariantes
     * de associação e de gestor único.
     */
    private static final class MembroGerido extends Membro {

        private boolean gerido;

        private MembroGerido(Utilizador utilizador, Agregado agregado, PapelAgregado papelAgregado,
                             EstadoParticipacao estadoParticipacao, LocalDateTime dataEntrada) {
            super(null, utilizador, agregado, papelAgregado, estadoParticipacao,
                    null, null, null, dataEntrada, null);
        }

        private void marcarComoGerido() {
            this.gerido = true;
        }

        @Override
        public void setUtilizador(Utilizador utilizador) {
            if (gerido) {
                throw new IllegalStateException(
                        "Não é permitido alterar diretamente o utilizador de uma participação gerida.");
            }
            super.setUtilizador(utilizador);
        }

        @Override
        public void setAgregado(Agregado agregado) {
            if (gerido) {
                throw new IllegalStateException(
                        "Não é permitido alterar diretamente o agregado de uma participação gerida.");
            }
            super.setAgregado(agregado);
        }

        @Override
        public void setPapelAgregado(PapelAgregado papelAgregado) {
            if (gerido) {
                throw new IllegalStateException(
                        "Não é permitido alterar diretamente o papel de uma participação gerida.");
            }
            super.setPapelAgregado(papelAgregado);
        }

        @Override
        public void setEstadoParticipacao(EstadoParticipacao estadoParticipacao) {
            if (gerido) {
                throw new IllegalStateException(
                        "Não é permitido alterar diretamente o estado de uma participação gerida.");
            }
            super.setEstadoParticipacao(estadoParticipacao);
        }

        @Override
        public void setConvite(Convite convite) {
            if (gerido) {
                throw new IllegalStateException(
                        "Não é permitido alterar diretamente o convite de uma participação gerida.");
            }
            super.setConvite(convite);
        }

        @Override
        public void setDataEntrada(LocalDateTime dataEntrada) {
            if (gerido) {
                throw new IllegalStateException(
                        "Não é permitido alterar diretamente a data de entrada de uma participação gerida.");
            }
            super.setDataEntrada(dataEntrada);
        }

        @Override
        public void setDataSaida(LocalDateTime dataSaida) {
            if (gerido) {
                throw new IllegalStateException(
                        "Não é permitido alterar diretamente a data de saída de uma participação gerida.");
            }
            super.setDataSaida(dataSaida);
        }

        @Override
        public void registarSaida(EstadoParticipacao estadoFinal, LocalDateTime dataSaida) {
            if (gerido) {
                throw new IllegalStateException(
                        "Não é permitido encerrar diretamente uma participação gerida fora do serviço.");
            }
            super.registarSaida(estadoFinal, dataSaida);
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
