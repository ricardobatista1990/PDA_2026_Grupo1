package com.gestaofinanceira.service;

import com.gestaofinanceira.dao.utilizador.UtilizadorDao;
import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.agregado.AgregadoDaoImpl;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.utilizador.UtilizadorDaoImpl;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Serviço de autenticação, registo de contas, edição de perfil e gestão de sessão em memória
 * (PK1 · UC01, UC02, UC03, UC04 e UC06).
 * Nesta fase opera em memória, sem persistência JDBC/MySQL.
 * <p>
 * As contas registadas geridas por este serviço protegem os dados de perfil (nome, e-mail e NIF),
 * o estado de autenticação, as credenciais, a desativação e a reativação direta, o bloqueio e o
 * tipo de utilizador (exposto através de uma representação imutável em {@code getTipoUtilizador()})
 * contra alterações diretas não autorizadas.
 */
public final class AuthService {

    public static final int MIN_TAMANHO_PALAVRA_PASSE = 8;
    public static final int MAX_TAMANHO_PALAVRA_PASSE_TEXTO = 128;
    public static final int MAX_TENTATIVAS_FALHADAS_PADRAO = 5;
    public static final Duration DURACAO_BLOQUEIO_PADRAO = Duration.ofMinutes(15);

    private static final String ALGORITMO_HASH = "PBKDF2WithHmacSHA256";
    private static final String PREFIXO_HASH = "pbkdf2_sha256";
    private static final int ITERACOES_HASH = 100_000;
    private static final int MAX_ITERACOES_HASH = 1_000_000;
    private static final int TAMANHO_SALT_BYTES = 16;
    private static final int TAMANHO_CHAVE_BITS = 256;
    private static final int MAX_TAMANHO_HASH_BYTES = 64;
    private static final int MAX_NOME_AGREGADO = 100;
    private static final String PREFIXO_AGREGADO_PADRAO = "Agregado de ";
    private static final String MENSAGEM_CREDENCIAIS_INVALIDAS = "Credenciais inválidas.";
    private static final String MENSAGEM_DESBLOQUEIO_NAO_AUTORIZADO =
            "O desbloqueio de uma conta registada só é permitido em fluxos autorizados.";
    private static final String MENSAGEM_DATA_BLOQUEIO_TEMPORARIO_PROTEGIDA =
            "Não é permitido alterar externamente a data de um bloqueio temporário por tentativas.";
    private static final String MENSAGEM_TENTATIVAS_GERIDAS_SERVICO =
            "As tentativas falhadas de uma conta registada são geridas exclusivamente pelo serviço de autenticação.";
    private static final String MENSAGEM_ULTIMO_LOGIN_GERIDO_SERVICO =
            "O último login de uma conta registada é gerido exclusivamente pelo serviço de autenticação.";
    private static final String MENSAGEM_REATIVACAO_NAO_AUTORIZADA =
            "A reativação de uma conta registada só é permitida em fluxos autorizados.";
    private static final String MENSAGEM_DESATIVACAO_NAO_AUTORIZADA =
            "A desativação de uma conta registada só é permitida em fluxos autorizados.";
    private static final String MENSAGEM_TIPO_UTILIZADOR_IMUTAVEL =
            "O tipo de utilizador de uma conta registada não pode ser alterado diretamente.";

    private static final SecureRandom RANDOM = new SecureRandom();

    private final TipoUtilizador tipoAdulto;
    private final PapelAgregado papelGestor;
    private final EstadoParticipacao estadoAtivo;
    private final EstadoParticipacao estadoRemovido;
    private final Clock relogio;
    private final int maxTentativasFalhadas;
    private final Duration duracaoBloqueio;

    private final List<UtilizadorRegistado> utilizadores;
    private final Map<String, UtilizadorRegistado> utilizadoresPorEmail;
    private final List<Agregado> agregados;
    private final List<Membro> membros;
    private Sessao sessaoAtual;

    /**
     * Construtor com relógio do sistema.
     *
     * @param tipoAdulto  tipo de utilizador {@code Adulto} (ativo) do catálogo
     * @param papelGestor papel {@code Gestor} do catálogo
     * @param estadoAtivo estado de participação {@code Ativa} do catálogo
     * @throws IllegalArgumentException se algum objeto de catálogo for nulo ou inválido
     */
    public AuthService(TipoUtilizador tipoAdulto, PapelAgregado papelGestor, EstadoParticipacao estadoAtivo) {
        this(tipoAdulto, papelGestor, estadoAtivo, Clock.systemDefaultZone());
    }

    /**
     * Construtor completo com relógio configurável (útil para testes).
     *
     * @param tipoAdulto  tipo de utilizador {@code Adulto} (ativo) do catálogo
     * @param papelGestor papel {@code Gestor} do catálogo
     * @param estadoAtivo estado de participação {@code Ativa} do catálogo
     * @param relogio     relógio utilizado para datas de registo, criação e entrada
     * @throws IllegalArgumentException se algum argumento for nulo ou inválido
     */
    public AuthService(TipoUtilizador tipoAdulto, PapelAgregado papelGestor,
                       EstadoParticipacao estadoAtivo, Clock relogio) {
        this(tipoAdulto, papelGestor, estadoAtivo, relogio,
                MAX_TENTATIVAS_FALHADAS_PADRAO, DURACAO_BLOQUEIO_PADRAO);
    }

    /**
     * Construtor com o estado {@code Removido} do catálogo, necessário para a eliminação lógica (UC06).
     * O catálogo é copiado para que alterações externas não mudem o estado usado pelo serviço.
     *
     * @param tipoAdulto tipo ativo {@code Adulto} do catálogo
     * @param papelGestor papel {@code Gestor} do catálogo
     * @param estadoAtivo estado {@code Ativa} do catálogo
     * @param relogio relógio utilizado pelo serviço
     * @param estadoRemovido estado {@code Removido} do catálogo
     * @throws IllegalArgumentException se o estado for nulo, não for {@code Removido} ou não tiver ID de catálogo
     */
    public AuthService(TipoUtilizador tipoAdulto, PapelAgregado papelGestor,
                       EstadoParticipacao estadoAtivo, Clock relogio,
                       EstadoParticipacao estadoRemovido) {
        this(tipoAdulto, papelGestor, estadoAtivo, relogio, validarEstadoRemovidoObrigatorio(estadoRemovido),
                MAX_TENTATIVAS_FALHADAS_PADRAO, DURACAO_BLOQUEIO_PADRAO);
    }

    /**
     * Construtor completo com relógio e política de bloqueio configuráveis.
     * <p>
     * O serviço mantém um catálogo interno isolado por cópia defensiva: alterações posteriores às
     * instâncias recebidas não afetam o serviço nem as contas registadas. As alterações autorizadas
     * ao catálogo chegam exclusivamente por {@code atualizarCatalogoTipoAdulto}.
     *
     * @param tipoAdulto            tipo de utilizador {@code Adulto} (ativo) do catálogo
     * @param papelGestor           papel {@code Gestor} do catálogo
     * @param estadoAtivo           estado de participação {@code Ativa} do catálogo
     * @param relogio               relógio utilizado para datas de registo, criação, entrada, login e bloqueio
     * @param maxTentativasFalhadas número máximo de tentativas falhadas até bloquear a conta (deve ser positivo)
     * @param duracaoBloqueio       duração do bloqueio temporário (obrigatória e positiva)
     * @throws IllegalArgumentException se algum argumento for nulo ou inválido
     */
    public AuthService(TipoUtilizador tipoAdulto, PapelAgregado papelGestor,
                       EstadoParticipacao estadoAtivo, Clock relogio,
                       int maxTentativasFalhadas, Duration duracaoBloqueio) {
        this(tipoAdulto, papelGestor, estadoAtivo, relogio, null,
                maxTentativasFalhadas, duracaoBloqueio);
    }

    /**
     * Construtor completo com os estados necessários aos fluxos de registo e eliminação lógica.
     *
     * @param tipoAdulto tipo ativo {@code Adulto} do catálogo
     * @param papelGestor papel {@code Gestor} do catálogo
     * @param estadoAtivo estado {@code Ativa} do catálogo
     * @param relogio relógio utilizado pelo serviço
     * @param estadoRemovido estado {@code Removido} do catálogo; pode ser {@code null} nos usos que não incluem UC06
     * @param maxTentativasFalhadas limite de tentativas falhadas
     * @param duracaoBloqueio duração do bloqueio temporário
     */
    public AuthService(TipoUtilizador tipoAdulto, PapelAgregado papelGestor,
                       EstadoParticipacao estadoAtivo, Clock relogio,
                       EstadoParticipacao estadoRemovido,
                       int maxTentativasFalhadas, Duration duracaoBloqueio) {
        validarCatalogo(tipoAdulto, papelGestor, estadoAtivo, false);
        validarCatalogoEstadoRemovidoSeDefinido(estadoRemovido);
        if (relogio == null) {
            throw new IllegalArgumentException("O relógio é obrigatório.");
        }
        if (maxTentativasFalhadas <= 0) {
            throw new IllegalArgumentException("O número máximo de tentativas falhadas deve ser positivo.");
        }
        if (duracaoBloqueio == null || duracaoBloqueio.isZero() || duracaoBloqueio.isNegative()) {
            throw new IllegalArgumentException("A duração do bloqueio é obrigatória e deve ser positiva.");
        }

        this.tipoAdulto = copiarTipoUtilizador(tipoAdulto);
        this.papelGestor = copiarPapel(papelGestor);
        this.estadoAtivo = copiarEstado(estadoAtivo);
        if (estadoRemovido == null) {
            this.estadoRemovido = null;
        } else {
            this.estadoRemovido = copiarEstado(estadoRemovido);
        }
        this.relogio = relogio;
        this.maxTentativasFalhadas = maxTentativasFalhadas;
        this.duracaoBloqueio = duracaoBloqueio;
        this.utilizadores = new ArrayList<>();
        this.utilizadoresPorEmail = new LinkedHashMap<>();
        this.agregados = new ArrayList<>();
        this.membros = new ArrayList<>();
        this.sessaoAtual = null;
    }

    /**
     * Regista uma nova conta de utilizador adulto sem NIF e com agregado individual de nome padrão.
     *
     * @param nome         nome do utilizador (obrigatório, até 100 caracteres)
     * @param email        e-mail único do utilizador (obrigatório)
     * @param palavraPasse palavra-passe em texto simples (obrigatória, entre 8 e 128 caracteres)
     * @return resultado contendo o utilizador, o agregado individual e o membro criados
     * @throws IllegalArgumentException se algum dado obrigatório ou formato for inválido
     * @throws IllegalStateException    se já existir uma conta com o mesmo e-mail ou se o catálogo estiver inválido
     */
    public ResultadoRegisto registarConta(String nome, String email, String palavraPasse) {
        return registarConta(nome, email, null, palavraPasse, null);
    }

    /**
     * Regista uma nova conta de utilizador adulto com NIF opcional e agregado individual de nome padrão.
     *
     * @param nome         nome do utilizador (obrigatório, até 100 caracteres)
     * @param email        e-mail único do utilizador (obrigatório)
     * @param nif          NIF opcional (9 dígitos ou {@code null}/vazio)
     * @param palavraPasse palavra-passe em texto simples (obrigatória, entre 8 e 128 caracteres)
     * @return resultado contendo o utilizador, o agregado individual e o membro criados
     * @throws IllegalArgumentException se algum dado obrigatório ou formato for inválido
     * @throws IllegalStateException    se já existir uma conta com o mesmo e-mail ou se o catálogo estiver inválido
     */
    public ResultadoRegisto registarConta(String nome, String email, String nif, String palavraPasse) {
        return registarConta(nome, email, nif, palavraPasse, null);
    }

    /**
     * Regista uma nova conta de utilizador adulto e cria automaticamente o respetivo agregado individual
     * com o utilizador associado como {@code Gestor} em estado {@code Ativa}.
     * <p>
     * O {@link Utilizador} devolvido preserva a unicidade de e-mail e mantém o índice do serviço
     * sincronizado quando a alteração é confirmada em {@code editarPerfil}.
     * Os dados de perfil ({@code setNome}, {@code setEmail} e {@code setNif}), o estado de
     * autenticação, as credenciais, a desativação e a reativação direta ({@code desativar},
     * {@code ativar} e {@code setAtivo}), o bloqueio e o tipo de utilizador (exposto em
     * {@code getTipoUtilizador()} como representação imutável) da conta registada ficam protegidos
     * contra alterações diretas não autorizadas.
     *
     * @param nome         nome do utilizador (obrigatório)
     * @param email        e-mail único do utilizador (obrigatório)
     * @param nif          NIF opcional (9 dígitos ou {@code null}/vazio)
     * @param palavraPasse palavra-passe em texto simples (guardada apenas sob a forma de hash)
     * @param nomeAgregado nome opcional para o agregado individual (se nulo/vazio, usa nome padrão)
     * @return resultado contendo o utilizador, o agregado individual e o membro criados
     * @throws IllegalArgumentException se algum dado obrigatório ou formato for inválido
     * @throws IllegalStateException    se já existir uma conta com o mesmo e-mail ou se o catálogo estiver inválido
     */
    public ResultadoRegisto registarConta(String nome, String email, String nif,
                                          String palavraPasse, String nomeAgregado) {
        return registarConta(nome, email, nif, palavraPasse, nomeAgregado, false);
    }

    /** Cria os três registos numa transação com os catálogos e validações do registo normal. */
    public ResultadoRegisto registarContaPersistida(String nome, String email, String palavraPasse) {
        return registarConta(nome, email, null, palavraPasse, null, true);
    }

    private ResultadoRegisto registarConta(String nome, String email, String nif,
                                           String palavraPasse, String nomeAgregado, boolean persistir) {
        validarCatalogo(tipoAdulto, papelGestor, estadoAtivo, true);
        validarPalavraPasseTexto(palavraPasse);

        String emailNormalizado = normalizarEmail(email);
        if (emailNormalizado == null) {
            throw new IllegalArgumentException("O e-mail do utilizador é obrigatório.");
        }
        if (utilizadoresPorEmail.containsKey(emailNormalizado)) {
            throw new IllegalStateException("Já existe uma conta registada com o e-mail indicado.");
        }

        LocalDateTime agora = LocalDateTime.now(relogio);

        // Valida primeiro todos os campos de Utilizador e Agregado antes de calcular o hash PBKDF2
        UtilizadorRegistado utilizador = new UtilizadorRegistado();
        utilizador.setTipoUtilizador(tipoAdulto);
        utilizador.setNome(nome);
        utilizador.setEmail(emailNormalizado);
        utilizador.setNif(nif);
        utilizador.setDataRegisto(agora);

        String nomeAgregadoFinal = (nomeAgregado == null || nomeAgregado.isBlank())
                ? gerarNomeAgregadoPadrao(utilizador.getNome())
                : nomeAgregado;

        Agregado agregado = new Agregado(null, nomeAgregadoFinal, agora, true);

        String hashPalavraPasse = gerarHashPalavraPasse(palavraPasse);
        utilizador.setPalavraPasse(hashPalavraPasse);

        MembroGerido membro = new MembroGerido(
                utilizador,
                agregado,
                copiarPapel(papelGestor),
                copiarEstado(estadoAtivo),
                agora
        );

        if (persistir) {
            new ContasMySql().guardar(utilizador, agregado, membro);
            return new ResultadoRegisto(utilizador, agregado, membro);
        }

        // Só guarda em memória e ativa o controlo de unicidade depois de tudo estar válido (registo atómico)
        utilizadores.add(utilizador);
        utilizadoresPorEmail.put(normalizarEmail(utilizador.getEmail()), utilizador);
        utilizador.marcarComoRegistado();
        agregados.add(agregado);
        membro.marcarComoGerido();
        membros.add(membro);

        return new ResultadoRegisto(utilizador, agregado, membro);
    }

    /**
     * Altera os dados de uma conta registada depois de confirmar a palavra-passe atual (UC02).
     * A autenticação da sessão continua a ser responsabilidade do chamador.
     * A nova palavra-passe é opcional; se for nula, conserva-se a atual.
     * <p>
     * Em contas registadas, as alterações de nome, e-mail e NIF só podem ser aplicadas através
     * deste fluxo autorizado (os respetivos setters diretos {@code setNome}, {@code setEmail} e
     * {@code setNif} ficam protegidos).
     * <p>
     * Partilha com {@link #iniciarSessao(String, String)} a política de tentativas falhadas,
     * bloqueio temporário por excesso de tentativas e invalidação de sessão ativa.
     */
    public Utilizador editarPerfil(Utilizador utilizador, String palavraPasseAtual,
                                   String nome, String email, String nif, String novaPalavraPasse) {
        LocalDateTime agora = LocalDateTime.now(relogio);
        limparSessaoInvalidaSeNecessario(agora);

        UtilizadorRegistado registado = procurarInstanciaRegistada(utilizador);
        TipoUtilizador tipoUtilizador = registado != null ? registado.obterTipoUtilizadorInterno() : null;
        if (registado == null || !registado.isAtivo()
                || tipoUtilizador == null || !tipoUtilizador.isAtivo()
                || avaliarBloqueio(registado, agora) != EstadoBloqueio.NAO_BLOQUEADO) {
            throw new SecurityException("Conta indisponível para edição.");
        }
        if (!verificarPalavraPasse(palavraPasseAtual, registado.getPalavraPasse())) {
            registarTentativaFalhadaEVerificarBloqueio(registado, agora);
            throw new SecurityException("Palavra-passe atual incorreta.");
        }
        limparTentativasFalhadas(registado);

        Utilizador validacao = validarDadosPerfil(nome, email, nif);
        String emailNormalizado = validacao.getEmail();
        UtilizadorRegistado existente = utilizadoresPorEmail.get(emailNormalizado);
        if (existente != null && existente != registado) {
            throw new IllegalStateException("Já existe uma conta registada com o e-mail indicado.");
        }
        String novoHash = null;
        if (novaPalavraPasse != null) {
            validarPalavraPasseTexto(novaPalavraPasse);
            novoHash = gerarHashPalavraPasse(novaPalavraPasse);
        }

        atualizarEmailRegistado(registado, emailNormalizado);
        registado.definirNomeInterno(validacao.getNome());
        registado.definirNifInterno(validacao.getNif());
        if (novoHash != null) {
            atualizarPalavraPasseRegistado(registado, novoHash);
        }
        return registado;
    }

    /**
     * Verifica se uma palavra-passe em texto simples corresponde a um hash guardado.
     *
     * @param palavraPasseTexto palavra-passe em texto simples
     * @param hashGuardado      hash gerado por {@link #registarConta}
     * @return {@code true} se corresponder; {@code false} caso contrário
     */
    /**
     * Cria um hash seguro de uma palavra-passe para fluxos que criam contas fora do registo
     * padrão (por exemplo, criação de uma conta Criança pelo gestor).
     *
     * @param palavraPasse palavra-passe em texto simples
     * @return hash PBKDF2 com salt aleatório e parâmetros atuais do serviço
     * @throws IllegalArgumentException se a palavra-passe não cumprir os requisitos
     */
    

    public static boolean verificarPalavraPasse(String palavraPasseTexto, String hashGuardado) {
        if (palavraPasseTexto == null || hashGuardado == null || hashGuardado.isEmpty()) {
            return false;
        }
        String[] partes = hashGuardado.split("\\$", -1);
        if (partes.length != 4 || !PREFIXO_HASH.equals(partes[0])) {
            return false;
        }
        try {
            int iteracoes = Integer.parseInt(partes[1]);
            if (iteracoes <= 0 || iteracoes > MAX_ITERACOES_HASH) {
                return false;
            }
            byte[] salt = Base64.getDecoder().decode(partes[2]);
            byte[] hashEsperado = Base64.getDecoder().decode(partes[3]);
            if (salt.length == 0 || hashEsperado.length == 0 || hashEsperado.length > MAX_TAMANHO_HASH_BYTES) {
                return false;
            }
            byte[] hashCalculado = calcularPbkdf2(
                    palavraPasseTexto.toCharArray(),
                    salt,
                    iteracoes,
                    hashEsperado.length * 8
            );
            return MessageDigest.isEqual(hashEsperado, hashCalculado);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Valida uma nova palavra-passe em texto simples e devolve o respetivo hash,
     * no mesmo formato usado no registo (UC01). Usado também na recuperação (UC05).
     *
     * @param palavraPasseTexto palavra-passe em texto simples (entre 8 e 128 caracteres)
     * @return hash pronto a guardar em {@code Utilizador.setPalavraPasse}
     * @throws IllegalArgumentException se a palavra-passe for nula, vazia ou tiver tamanho inválido
     */
    public static String criarHashPalavraPasse(String palavraPasseTexto) {
        validarPalavraPasseTexto(palavraPasseTexto);
        return gerarHashPalavraPasse(palavraPasseTexto);
    }

    /**
     * Verifica se já existe uma conta registada com o e-mail indicado.
     *
     * @param email endereço de e-mail a pesquisar
     * @return {@code true} se existir; {@code false} caso contrário
     */
    public boolean existeEmail(String email) {
        String emailNormalizado = normalizarEmail(email);
        return emailNormalizado != null && utilizadoresPorEmail.containsKey(emailNormalizado);
    }

    /**
     * Procura um utilizador registado pelo seu e-mail.
     *
     * @param email endereço de e-mail
     * @return {@link Optional} com o utilizador encontrado ou vazio se não existir
     */
    public Optional<Utilizador> procurarPorEmail(String email) {
        String emailNormalizado = normalizarEmail(email);
        if (emailNormalizado == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(utilizadoresPorEmail.get(emailNormalizado));
    }

    /**
     * Devolve uma vista não modificável dos utilizadores registados em memória.
     *
     * @return lista de utilizadores
     */
    public List<Utilizador> listarUtilizadores() {
        List<Utilizador> copia = new ArrayList<>(utilizadores);
        return Collections.unmodifiableList(copia);
    }

    /**
     * Devolve uma vista não modificável dos agregados criados em memória.
     *
     * @return lista de agregados
     */
    public List<Agregado> listarAgregados() {
        return Collections.unmodifiableList(new ArrayList<>(agregados));
    }

    /**
     * Devolve uma vista não modificável dos membros criados em memória.
     *
     * @return lista de membros
     */
    public List<Membro> listarMembros() {
        return Collections.unmodifiableList(new ArrayList<>(membros));
    }

    /**
     * Usa as mesmas regras de autenticação, lendo e gravando as tentativas sob bloqueio da conta.
     * A sessão só fica disponível depois de concluir a transação.
     */
    public Sessao iniciarSessaoPersistida(String email, String palavraPasse) {
        String endereco = normalizarEmail(email);
        if (endereco == null || palavraPasse == null || palavraPasse.isBlank()) {
            throw new IllegalArgumentException("Indica o e-mail e a palavra-passe.");
        }
        if (temSessaoAtiva()) {
            throw new IllegalStateException("Termina a sessão atual antes de iniciar outra.");
        }
        var dados = new ContasMySql();
        try {
            IllegalStateException recusada = DatabaseConnection.inTransaction(() -> {
                var conta = dados.procurarParaAutenticar(endereco);
                if (conta == null) {
                    return new IllegalStateException(MENSAGEM_CREDENCIAIS_INVALIDAS);
                }
                if (contaBloqueadaAdministrativamente(conta)) {
                    return new IllegalStateException("A conta encontra-se bloqueada.");
                }
                var utilizador = carregarContaPersistida(conta);

                utilizadoresPorEmail.put(endereco, utilizador);
                IllegalStateException falha = null;
                try {
                    iniciarSessao(endereco, palavraPasse);
                } catch (IllegalStateException erro) {
                    falha = erro;
                } finally {
                    utilizadoresPorEmail.remove(endereco, utilizador);
                }
                LocalDateTime novoLimite = utilizador.isBloqueioTemporarioPorTentativas()
                        ? utilizador.getDataBloqueio().plus(duracaoBloqueio) : null;
                dados.guardarAutenticacao(utilizador, novoLimite);
                return falha;
            });
            if (recusada != null) {
                throw recusada;
            }
            guardarUtilizadorPersistido((UtilizadorRegistado) sessaoAtual.getUtilizador());
            return sessaoAtual;
        } catch (RuntimeException erro) {
            sessaoAtual = null;
            throw erro;
        }
    }

    public Membro consultarParticipacaoPessoalPersistida() {
        var utilizador = obterSessaoAtiva().orElseThrow().getUtilizador();
        if (utilizador.getId() == null) {
            throw new IllegalStateException("A conta não está guardada na base de dados.");
        }
        return new ContasMySql().consultarParticipacaoPessoal(utilizador.getId());
    }

    /** Confirma a palavra-passe e grava o perfil com a conta bloqueada durante a transação. */
    public Utilizador editarPerfilPersistido(Utilizador utilizador, String palavraPasseAtual,
                                             String nome, String email, String nif, String novaPalavraPasse) {
        var sessao = obterSessaoAtiva().orElseThrow(() -> new SecurityException("Inicia sessão para editar o perfil."));
        if (sessao.getUtilizador() != utilizador || utilizador.getId() == null) {
            throw new SecurityException("Conta indisponível para edição.");
        }
        var dados = new ContasMySql();
        var atual = (UtilizadorRegistado) sessao.getUtilizador();
        var agora = LocalDateTime.now(relogio);
        ResultadoPerfil resultado = DatabaseConnection.inTransaction(() -> {
            var conta = dados.procurarParaEditar(atual.getId());
            if (conta == null || contaBloqueadaAdministrativamente(conta)) {
                return new ResultadoPerfil(null, "Conta indisponível para edição.", true);
            }
            var guardado = carregarContaPersistida(conta);
            if (!guardado.isAtivo() || !guardado.getTipoUtilizador().isAtivo()
                    || avaliarBloqueio(guardado, agora) != EstadoBloqueio.NAO_BLOQUEADO) {
                return new ResultadoPerfil(null, "Conta indisponível para edição.", true);
            }
            if (!verificarPalavraPasse(palavraPasseAtual, guardado.getPalavraPasse())) {
                boolean bloqueada = registarTentativaFalhadaEVerificarBloqueio(guardado, agora);
                dados.guardarAutenticacao(guardado, bloqueada ? agora.plus(duracaoBloqueio) : null);
                return new ResultadoPerfil(null, "Palavra-passe atual incorreta.", bloqueada);
            }

            var perfil = validarDadosPerfil(nome, email, nif);
            var dao = new UtilizadorDaoImpl();
            if (dao.procurarPorEmail(perfil.getEmail())
                    .filter(outra -> !outra.getId().equals(guardado.getId())).isPresent()) {
                throw new IllegalStateException("Já existe uma conta registada com o e-mail indicado.");
            }
            if (novaPalavraPasse != null) {
                guardado.definirPalavraPasseInterna(criarHashPalavraPasse(novaPalavraPasse));
            }
            guardado.definirNomeInterno(perfil.getNome());
            guardado.definirEmailInterno(perfil.getEmail());
            guardado.definirNifInterno(perfil.getNif());
            limparTentativasFalhadas(guardado);
            if (!dao.atualizar(guardado)) {
                throw new IllegalStateException("A conta deixou de existir na base de dados.");
            }
            dados.guardarAutenticacao(guardado, null);
            return new ResultadoPerfil(guardado, null, false);
        });
        if (resultado.erro() != null) {
            if (resultado.terminarSessao()) {
                terminarSessao();
            }
            throw new SecurityException(resultado.erro());
        }
        var guardado = resultado.perfil();
        atual.definirNomeInterno(guardado.getNome());
        atual.definirEmailInterno(guardado.getEmail());
        atual.definirNifInterno(guardado.getNif());
        atual.definirPalavraPasseInterna(guardado.getPalavraPasse());
        limparTentativasFalhadas(atual);
        guardarUtilizadorPersistido(atual);
        return atual;
    }

    private record ResultadoPerfil(UtilizadorRegistado perfil, String erro, boolean terminarSessao) {
    }

    static Utilizador validarDadosPerfil(String nome, String email, String nif) {
        var perfil = new Utilizador();
        perfil.setNome(nome);
        perfil.setEmail(normalizarEmail(email));
        perfil.setNif(nif);
        return perfil;
    }

    private boolean contaBloqueadaAdministrativamente(UtilizadorDao.Conta conta) {
        return conta.bloqueioAdministrativo()
                || (conta.utilizador().isBloqueado() && conta.bloqueioTemporarioAte() == null);
    }

    private UtilizadorRegistado carregarContaPersistida(UtilizadorDao.Conta conta) {
        var origem = conta.utilizador();
        var utilizador = new UtilizadorRegistado();
        utilizador.setId(origem.getId());
        utilizador.setNome(origem.getNome());
        utilizador.setEmail(origem.getEmail());
        utilizador.setNif(origem.getNif());
        utilizador.setTipoUtilizador(origem.getTipoUtilizador());
        utilizador.setPalavraPasse(origem.getPalavraPasse());
        utilizador.setDataRegisto(origem.getDataRegisto());
        utilizador.setUltimoLogin(origem.getUltimoLogin());
        utilizador.setTentativasFalhadas(origem.getTentativasFalhadas());
        LocalDateTime ate = conta.bloqueioTemporarioAte();
        if (ate != null) {
            utilizador.bloquearPorTentativas(ate.minus(duracaoBloqueio));
        }
        utilizador.setAtivo(origem.isAtivo());
        utilizador.marcarComoRegistado();
        return utilizador;
    }

    private void guardarUtilizadorPersistido(UtilizadorRegistado utilizador) {
        utilizadores.removeIf(existente -> utilizador.getId().equals(existente.getId()));
        utilizadoresPorEmail.entrySet().removeIf(entrada -> utilizador.getId().equals(entrada.getValue().getId()));
        utilizadores.add(utilizador);
        utilizadoresPorEmail.put(normalizarEmail(utilizador.getEmail()), utilizador);
    }

    /**
     * Inicia uma sessão autenticada em memória para uma conta registada (UC03).
     * <p>
     * Atualiza {@code ultimoLogin} e repõe {@code tentativasFalhadas} em caso de sucesso.
     * Em caso de palavra-passe errada, incrementa {@code tentativasFalhadas} e bloqueia
     * temporariamente a conta ao atingir {@code maxTentativasFalhadas}.
     * Apenas bloqueios temporários originados por excesso de tentativas falhadas expiram
     * automaticamente após {@code duracaoBloqueio}; qualquer outro bloqueio permanece ativo
     * até ser levantado por fluxo autorizado. O estado de autenticação, o bloqueio, a desativação
     * e a reativação direta das contas registadas estão protegidos contra alterações diretas não
     * autorizadas, e {@code getTipoUtilizador()} devolve uma representação imutável mantendo
     * internamente a referência de catálogo controlada pelo serviço.
     *
     * @param email        e-mail da conta registada (obrigatório)
     * @param palavraPasse palavra-passe em texto simples (obrigatória)
     * @return a nova {@link Sessao} ativa em memória
     * @throws IllegalArgumentException se o e-mail ou a palavra-passe forem nulos ou em branco
     * @throws IllegalStateException    se já existir uma sessão ativa, se as credenciais forem inválidas,
     *                                  se a conta ou o seu tipo estiverem inativos, ou se a conta estiver bloqueada
     */
    public Sessao iniciarSessao(String email, String palavraPasse) {
        String emailNormalizado = normalizarEmail(email);
        if (emailNormalizado == null) {
            throw new IllegalArgumentException("O e-mail do utilizador é obrigatório.");
        }
        if (palavraPasse == null || palavraPasse.isBlank()) {
            throw new IllegalArgumentException("A palavra-passe é obrigatória.");
        }

        LocalDateTime agora = LocalDateTime.now(relogio);
        limparSessaoInvalidaSeNecessario(agora);
        if (sessaoAtual != null) {
            throw new IllegalStateException(
                    "Já existe uma sessão ativa. Termina a sessão atual antes de iniciar outra.");
        }

        UtilizadorRegistado utilizador = utilizadoresPorEmail.get(emailNormalizado);
        if (utilizador == null) {
            throw new IllegalStateException(MENSAGEM_CREDENCIAIS_INVALIDAS);
        }
        if (!utilizador.isAtivo()) {
            throw new IllegalStateException("A conta de utilizador encontra-se inativa.");
        }
        TipoUtilizador tipoUtilizador = utilizador.obterTipoUtilizadorInterno();
        if (tipoUtilizador == null || !tipoUtilizador.isAtivo()) {
            throw new IllegalStateException("O tipo de utilizador associado à conta encontra-se inativo.");
        }

        EstadoBloqueio estadoBloqueio = avaliarBloqueio(utilizador, agora);
        if (estadoBloqueio == EstadoBloqueio.BLOQUEIO_ADMINISTRATIVO) {
            throw new IllegalStateException("A conta encontra-se bloqueada.");
        }
        if (estadoBloqueio == EstadoBloqueio.BLOQUEIO_TEMPORARIO_ATIVO) {
            throw new IllegalStateException("A conta encontra-se temporariamente bloqueada.");
        }

        if (!verificarPalavraPasse(palavraPasse, utilizador.getPalavraPasse())) {
            if (registarTentativaFalhadaEVerificarBloqueio(utilizador, agora)) {
                throw new IllegalStateException(
                        "A conta foi temporariamente bloqueada por excesso de tentativas falhadas.");
            }
            throw new IllegalStateException(MENSAGEM_CREDENCIAIS_INVALIDAS);
        }

        limparTentativasFalhadas(utilizador);
        utilizador.registarUltimoLoginInterno(agora);
        Sessao novaSessao = new Sessao(utilizador, agora);
        this.sessaoAtual = novaSessao;
        return novaSessao;
    }

    /**
     * Termina a sessão ativa atual em memória (UC04).
     *
     * @return a {@link Sessao} encerrada, com {@code ativa = false} e {@code dataHoraFim} preenchida
     * @throws IllegalStateException se não existir nenhuma sessão ativa válida
     */
    public Sessao terminarSessao() {
        LocalDateTime agora = LocalDateTime.now(relogio);
        limparSessaoInvalidaSeNecessario(agora);
        if (sessaoAtual == null) {
            throw new IllegalStateException("Não existe nenhuma sessão ativa.");
        }
        Sessao encerrada = this.sessaoAtual;
        encerrada.terminar(agora);
        this.sessaoAtual = null;
        return encerrada;
    }

    /**
     * Desativa logicamente a conta autenticada e encerra todas as suas participações ainda pendentes
     * ou ativas como {@code Removido}. Os agregados e os respetivos dados financeiros são preservados.
     * Uma reativação administrativa posterior da conta não reabre estas participações; será necessária
     * uma nova associação. Esta operação só altera o estado em memória nesta fase, sem acesso à BD.
     *
     * @param confirmada confirmação explícita da operação apresentada ao utilizador
     * @return o utilizador cuja conta foi desativada
     * @throws IllegalStateException se não existir sessão válida, faltar o estado Removido do catálogo,
     *                                alguma participação estiver inconsistente ou a operação não for confirmada
     */
    public Utilizador eliminarConta(boolean confirmada, AgregadoService agregadoService) {
        if (!confirmada) {
            throw new IllegalStateException("A eliminação da conta tem de ser confirmada.");
        }
        if (agregadoService == null || !agregadoService.pertenceA(this)) {
            throw new IllegalArgumentException(
                    "O serviço de agregados ligado a esta autenticação é obrigatório para encerrar todas as participações.");
        }
        LocalDateTime agora = LocalDateTime.now(relogio);
        limparSessaoInvalidaSeNecessario(agora);
        if (sessaoAtual == null) {
            throw new IllegalStateException("É necessário ter uma sessão ativa para eliminar a própria conta.");
        }
        if (estadoRemovido == null) {
            throw new IllegalStateException(
                    "O estado 'Removido' do catálogo é obrigatório para eliminar a conta.");
        }
        if (agora.isBefore(sessaoAtual.getDataHoraInicio())) {
            throw new IllegalStateException("A hora atual não pode ser anterior ao início da sessão.");
        }

        UtilizadorRegistado utilizador = procurarInstanciaRegistada(sessaoAtual.getUtilizador());
        if (utilizador == null || !utilizador.isAtivo()) {
            throw new IllegalStateException("A sessão não está associada a uma conta registada ativa.");
        }

        // O AgregadoService mantém a fonte de verdade de todas as participações, incluindo as partilhadas.
        // Valida todas antes de fechar qualquer uma, para evitar alterações parciais.
        agregadoService.encerrarParticipacoesDaConta(utilizador, copiarEstado(estadoRemovido), agora);
        utilizador.desativarInterno();
        Sessao sessaoEncerrada = sessaoAtual;
        sessaoEncerrada.terminar(agora);
        sessaoAtual = null;
        return utilizador;
    }

    /** Desativa a conta e encerra as suas participações numa única transação JDBC. */
    public Utilizador eliminarContaPersistida(boolean confirmada) {
        if (!confirmada) {
            throw new IllegalStateException("A eliminação da conta tem de ser confirmada.");
        }
        Sessao sessao = obterSessaoAtiva().orElseThrow(
                () -> new SecurityException("É necessário ter uma sessão ativa para eliminar a própria conta."));
        var atual = (UtilizadorRegistado) sessao.getUtilizador();
        Long id = atual.getId();
        if (id == null) {
            throw new SecurityException("É necessária uma conta guardada.");
        }
        var agora = LocalDateTime.now(relogio);
        if (agora.isBefore(sessao.getDataHoraInicio())) {
            throw new IllegalStateException("A hora atual não pode ser anterior ao início da sessão.");
        }
        var agregados = AgregadoService.paraMySql(this);
        var agregadosDao = new AgregadoDaoImpl();
        var ids = new MembroDaoImpl().listarPorUtilizador(id).stream()
                .map(m -> m.getAgregado().getId()).distinct().sorted().toList();
        DatabaseConnection.inTransaction(() -> {
            for (Long agregadoId : ids) {
                agregadosDao.procurarParaAlterar(agregadoId)
                        .orElseThrow(() -> new DaoException("Um agregado da conta deixou de existir."));
            }
            var conta = new ContasMySql().procurarParaEditar(id);
            if (conta == null || contaBloqueadaAdministrativamente(conta) || !conta.utilizador().podeManterSessao()) {
                throw new SecurityException("A conta está indisponível.");
            }
            // O papel pode ter mudado desde o login. Aplica a restrição também à conta relida.
            if (TipoUtilizador.DESIGNACAO_ADMINISTRADOR.equalsIgnoreCase(
                    conta.utilizador().getTipoUtilizador().getDesignacao())) {
                throw new IllegalStateException("O administrador não pode desativar a própria conta.");
            }
            agregados.encerrarParticipacoesPersistidas(id, agora, ids);
            if (!new UtilizadorDaoImpl().eliminar(id)) {
                throw new DaoException("Não foi possível desativar a conta.");
            }
            return null;
        });
        atual.desativarInterno();
        sessao.terminar(agora);
        sessaoAtual = null;
        return atual;
    }

    /**
     * Devolve a sessão ativa atual em memória, caso exista e permaneça válida.
     *
     * @return {@link Optional} com a sessão ativa ou vazio se não existir sessão válida
     */
    public Optional<Sessao> obterSessaoAtiva() {
        limparSessaoInvalidaSeNecessario(LocalDateTime.now(relogio));
        return Optional.ofNullable(sessaoAtual);
    }

    /**
     * Indica se existe atualmente uma sessão ativa válida em memória.
     *
     * @return {@code true} se existir sessão ativa válida; {@code false} caso contrário
     */
    public boolean temSessaoAtiva() {
        return obterSessaoAtiva().isPresent();
    }

    /**
     * Devolve o número máximo de tentativas falhadas configurado para bloqueio.
     *
     * @return máximo de tentativas falhadas
     */
    public int getMaxTentativasFalhadas() {
        return maxTentativasFalhadas;
    }

    /**
     * Devolve a duração configurada para o bloqueio temporário de contas.
     *
     * @return duração do bloqueio temporário
     */
    public Duration getDuracaoBloqueio() {
        return duracaoBloqueio;
    }

    /**
     * Atualiza o catálogo interno do tipo {@code Adulto}. É o único caminho autorizado para que
     * alterações ao catálogo cheguem ao serviço, que mantém um catálogo isolado por cópia defensiva.
     * Só aceita a designação {@code Adulto}; se o tipo ficar inativo, a sessão ativa é invalidada.
     *
     * @param tipoAtualizado estado atualizado do tipo {@code Adulto}
     * @throws IllegalArgumentException se for nulo, tiver outra designação ou outro identificador
     */
    void atualizarCatalogoTipoAdulto(TipoUtilizador tipoAtualizado) {
        if (tipoAtualizado == null
                || !TipoUtilizador.DESIGNACAO_ADULTO.equalsIgnoreCase(tipoAtualizado.getDesignacao())) {
            throw new IllegalArgumentException("Só é permitido atualizar o catálogo do tipo 'Adulto'.");
        }
        if (this.tipoAdulto.getId() != null && tipoAtualizado.getId() != null
                && !this.tipoAdulto.getId().equals(tipoAtualizado.getId())) {
            throw new IllegalArgumentException("O identificador do tipo de utilizador não corresponde.");
        }
        if (this.tipoAdulto.getId() == null && tipoAtualizado.getId() != null) {
            this.tipoAdulto.setId(tipoAtualizado.getId());
        }
        if (tipoAtualizado.getDescricao() != null) {
            this.tipoAdulto.setDescricao(tipoAtualizado.getDescricao());
        }
        this.tipoAdulto.setAtivo(tipoAtualizado.isAtivo());
        if (!this.tipoAdulto.isAtivo()) {
            limparSessaoInvalidaSeNecessario(LocalDateTime.now(relogio));
        }
    }

    /**
     * Regista uma conta através de fluxo administrativo (PK8), com ou sem agregado individual.
     */
    Utilizador registarContaAdministrativa(TipoUtilizador tipo, String nome, String email,
                                           String nif, String palavraPasse, boolean comAgregadoIndividual) {
        if (tipo == null) {
            throw new IllegalArgumentException("O tipo de utilizador é obrigatório.");
        }
        boolean isAdulto = TipoUtilizador.DESIGNACAO_ADULTO.equalsIgnoreCase(tipo.getDesignacao());
        boolean isAdmin = TipoUtilizador.DESIGNACAO_ADMINISTRADOR.equalsIgnoreCase(tipo.getDesignacao());
        if (!isAdulto && !isAdmin) {
            throw new IllegalArgumentException(
                    "Apenas é permitido registar contas do tipo 'Administrador' ou 'Adulto'.");
        }
        if (!tipo.isAtivo()) {
            throw new IllegalStateException("O tipo de utilizador encontra-se inativo.");
        }
        if (comAgregadoIndividual) {
            if (!isAdulto) {
                throw new IllegalArgumentException(
                        "Apenas contas do tipo 'Adulto' podem criar agregado individual.");
            }
            validarCatalogo(tipoAdulto, papelGestor, estadoAtivo, true);
        } else if (isAdulto && !this.tipoAdulto.isAtivo()) {
            throw new IllegalStateException("Indica o tipo de utilizador 'Adulto' ativo do catálogo.");
        }

        validarPalavraPasseTexto(palavraPasse);

        String emailNormalizado = normalizarEmail(email);
        if (emailNormalizado == null) {
            throw new IllegalArgumentException("O e-mail do utilizador é obrigatório.");
        }
        if (utilizadoresPorEmail.containsKey(emailNormalizado)) {
            throw new IllegalStateException("Já existe uma conta registada com o e-mail indicado.");
        }

        LocalDateTime agora = LocalDateTime.now(relogio);
        TipoUtilizador tipoAssociado = isAdulto ? this.tipoAdulto : copiarTipoUtilizador(tipo);

        UtilizadorRegistado utilizador = new UtilizadorRegistado();
        utilizador.setTipoUtilizador(tipoAssociado);
        utilizador.setNome(nome);
        utilizador.setEmail(emailNormalizado);
        utilizador.setNif(nif);
        utilizador.setDataRegisto(agora);

        Agregado agregado = null;
        if (comAgregadoIndividual) {
            String nomeAgregadoFinal = gerarNomeAgregadoPadrao(utilizador.getNome());
            agregado = new Agregado(null, nomeAgregadoFinal, agora, true);
        }

        String hashPalavraPasse = gerarHashPalavraPasse(palavraPasse);
        utilizador.setPalavraPasse(hashPalavraPasse);

        MembroGerido membro = null;
        if (comAgregadoIndividual) {
            membro = new MembroGerido(
                    utilizador,
                    agregado,
                    copiarPapel(papelGestor),
                    copiarEstado(estadoAtivo),
                    agora
            );
        }

        utilizadores.add(utilizador);
        utilizadoresPorEmail.put(normalizarEmail(utilizador.getEmail()), utilizador);
        utilizador.marcarComoRegistado();
        if (comAgregadoIndividual) {
            agregados.add(agregado);
            membro.marcarComoGerido();
            membros.add(membro);
        }

        return utilizador;
    }

    Utilizador registarContaAdministrativaPersistida(TipoUtilizador tipo, String nome, String email,
                                                     String nif, String palavraPasse) {
        if (TipoUtilizador.DESIGNACAO_ADULTO.equalsIgnoreCase(tipo.getDesignacao())) {
            return registarConta(nome, email, nif, palavraPasse, null, true).getUtilizador();
        }
        if (!tipo.isAtivo() || !TipoUtilizador.DESIGNACAO_ADMINISTRADOR.equalsIgnoreCase(tipo.getDesignacao())) {
            throw new IllegalArgumentException("Indica um tipo de conta ativo: Adulto ou Administrador.");
        }
        var conta = validarDadosPerfil(nome, email, nif);
        conta.setTipoUtilizador(tipo);
        conta.setPalavraPasse(criarHashPalavraPasse(palavraPasse));
        conta.setDataRegisto(LocalDateTime.now(relogio));
        new UtilizadorDaoImpl().inserir(conta);
        if (conta.getId() == null) {
            throw new DaoException("O MySQL não devolveu o ID da conta.");
        }
        return conta;
    }

    /** Garante a associação pessoal de uma conta que passa a Adulto, dentro da transação do chamador. */
    void garantirAgregadoPessoalPersistido(Utilizador adulto) {
        var dados = new ContasMySql();
        if (dados.procurarIdAgregadoPessoal(adulto.getId()) != null) {
            var membro = dados.consultarParticipacaoPessoal(adulto.getId());
            if (!membro.getAgregado().isAtivo() || !PapelAgregado.GESTOR.equalsIgnoreCase(
                    membro.getPapelAgregado().getDesignacao())) {
                throw new IllegalStateException("O agregado pessoal da conta não está disponível para a transição.");
            }
            return;
        }
        validarCatalogo(tipoAdulto, papelGestor, estadoAtivo, true);
        var agora = LocalDateTime.now(relogio);
        var agregado = new AgregadoDaoImpl().inserir(new Agregado(null, gerarNomeAgregadoPadrao(adulto.getNome()), agora, true));
        if (agregado.getId() == null) {
            throw new DaoException("O MySQL não devolveu o ID do agregado pessoal.");
        }
        var membro = new MembroDaoImpl().inserir(new Membro(null, adulto, agregado, papelGestor,
                estadoAtivo, null, null, null, agora, null));
        if (membro.getId() == null) {
            throw new DaoException("O MySQL não devolveu o ID da participação pessoal.");
        }
        dados.associarAgregadoPessoal(adulto, agregado);
    }

    /**
     * Localiza a instância canónica registada em memória pelo seu identificador.
     */
    Utilizador procurarPorIdRegistado(Long id) {
        if (id == null) {
            return null;
        }
        for (UtilizadorRegistado registado : utilizadores) {
            if (id.equals(registado.getId())) {
                return registado;
            }
        }
        return null;
    }

    /**
     * Atualiza nome, e-mail e NIF de uma conta registada por fluxo administrativo, sem exigir palavra-passe.
     */
    void aplicarPerfilAdministrativo(Utilizador alvo, String nome, String novoEmail, String nif) {
        UtilizadorRegistado registado = exigirInstanciaRegistada(alvo);

        Utilizador validacao = new Utilizador();
        validacao.setNome(nome);
        validacao.setEmail(novoEmail);
        validacao.setNif(nif);
        String emailNormalizado = normalizarEmail(validacao.getEmail());
        UtilizadorRegistado existente = utilizadoresPorEmail.get(emailNormalizado);
        if (existente != null && existente != registado) {
            throw new IllegalStateException("Já existe uma conta registada com o e-mail indicado.");
        }

        atualizarEmailRegistado(registado, emailNormalizado);
        registado.definirNomeInterno(validacao.getNome());
        registado.definirNifInterno(validacao.getNif());
        limparSessaoInvalidaSeNecessario(LocalDateTime.now(relogio));
    }

    /**
     * Altera o tipo de utilizador de uma conta registada por fluxo administrativo, garantindo isolamento defensivo.
     */
    void aplicarTipoAdministrativo(Utilizador alvo, TipoUtilizador novoTipo) {
        UtilizadorRegistado registado = exigirInstanciaRegistada(alvo);
        if (novoTipo == null) {
            throw new IllegalArgumentException("O tipo de utilizador é obrigatório.");
        }
        boolean isAdulto = TipoUtilizador.DESIGNACAO_ADULTO.equalsIgnoreCase(novoTipo.getDesignacao());
        boolean isAdmin = TipoUtilizador.DESIGNACAO_ADMINISTRADOR.equalsIgnoreCase(novoTipo.getDesignacao());
        if (!isAdulto && !isAdmin) {
            throw new IllegalArgumentException(
                    "Apenas é permitido associar o tipo 'Administrador' ou 'Adulto'.");
        }
        if (!novoTipo.isAtivo()) {
            throw new IllegalStateException("O tipo de utilizador encontra-se inativo.");
        }
        if (isAdulto && !this.tipoAdulto.isAtivo()) {
            throw new IllegalStateException("Indica o tipo de utilizador 'Adulto' ativo do catálogo.");
        }

        TipoUtilizador tipoAssociado = isAdulto ? this.tipoAdulto : copiarTipoUtilizador(novoTipo);

        TipoUtilizador tipoAnterior = registado.obterTipoUtilizadorInterno();
        boolean eraAdministrador = tipoAnterior != null
                && TipoUtilizador.DESIGNACAO_ADMINISTRADOR.equalsIgnoreCase(tipoAnterior.getDesignacao());

        if (isAdulto && eraAdministrador) {
            // RN-18: um Adulto tem de possuir agregado individual; garante-o na transição (sem duplicar).
            Membro existente = procurarParticipacaoIndividual(registado);
            if (existente != null) {
                if (!existente.isAtivo() || existente.getAgregado() == null
                        || !existente.getAgregado().isAtivo()) {
                    throw new IllegalStateException(
                            "O agregado individual da conta encontra-se inativo; não é possível "
                                    + "alterar o tipo para 'Adulto' sem violar a RN-18.");
                }
                registado.definirTipoUtilizadorInterno(tipoAssociado);
            } else {
                validarCatalogo(tipoAdulto, papelGestor, estadoAtivo, true);
                LocalDateTime agora = LocalDateTime.now(relogio);
                Agregado agregado = new Agregado(null, gerarNomeAgregadoPadrao(registado.getNome()), agora, true);
                MembroGerido membro = new MembroGerido(
                        registado,
                        agregado,
                        copiarPapel(papelGestor),
                        copiarEstado(estadoAtivo),
                        agora
                );
                // Tudo construído e válido: só agora se altera o estado (atomicidade)
                membro.marcarComoGerido();
                registado.definirTipoUtilizadorInterno(tipoAssociado);
                try {
                    agregados.add(agregado);
                    membros.add(membro);
                } catch (RuntimeException ex) {
                    agregados.remove(agregado);
                    membros.remove(membro);
                    registado.definirTipoUtilizadorInterno(tipoAnterior);
                    throw ex;
                }
            }
        } else {
            registado.definirTipoUtilizadorInterno(tipoAssociado);
        }
        limparSessaoInvalidaSeNecessario(LocalDateTime.now(relogio));
    }

    /**
     * Procura a participação individual do utilizador (sem convite e com papel Gestor), por referência canónica.
     */
    private Membro procurarParticipacaoIndividual(UtilizadorRegistado registado) {
        for (Membro m : membros) {
            if (m.getUtilizador() == registado
                    && m.getConvite() == null
                    && m.getPapelAgregado() != null
                    && PapelAgregado.GESTOR.equalsIgnoreCase(m.getPapelAgregado().getDesignacao())) {
                return m;
            }
        }
        return null;
    }

    /**
     * Ativa ou desativa logicamente uma conta registada por fluxo administrativo sem tocar em agregados ou membros.
     */
    void aplicarAtivoAdministrativo(Utilizador alvo, boolean ativo) {
        UtilizadorRegistado registado = exigirInstanciaRegistada(alvo);
        registado.definirAtivoInterno(ativo);
        limparSessaoInvalidaSeNecessario(LocalDateTime.now(relogio));
    }

    /**
     * Aplica ou levanta bloqueio administrativo sobre uma conta registada, respeitando o relógio injetado.
     */
    void aplicarBloqueioAdministrativo(Utilizador alvo, boolean bloquear) {
        UtilizadorRegistado registado = exigirInstanciaRegistada(alvo);
        LocalDateTime agora = LocalDateTime.now(relogio);
        if (bloquear) {
            registado.bloquear(agora);
        } else {
            registado.desbloquearAdministrativoInterno();
        }
        limparSessaoInvalidaSeNecessario(agora);
    }

    /**
     * Indica se a conta registada se encontra atualmente sob bloqueio administrativo (não temporário).
     */
    boolean isBloqueioAdministrativo(Utilizador alvo) {
        return alvo instanceof UtilizadorRegistado registado
                && registado.isBloqueado()
                && !registado.isBloqueioTemporarioPorTentativas();
    }

    private UtilizadorRegistado exigirInstanciaRegistada(Utilizador alvo) {
        UtilizadorRegistado registado = procurarInstanciaRegistada(alvo);
        if (registado == null) {
            throw new IllegalArgumentException("A conta indicada não está registada neste serviço.");
        }
        return registado;
    }

    static TipoUtilizador copiarTipoUtilizador(TipoUtilizador origem) {
        TipoUtilizador copia = new TipoUtilizador();
        if (origem.getId() != null) {
            copia.setId(origem.getId());
        }
        copia.setDesignacao(origem.getDesignacao());
        if (origem.getDescricao() != null) {
            copia.setDescricao(origem.getDescricao());
        }
        copia.setAtivo(origem.isAtivo());
        return copia;
    }

    private static PapelAgregado copiarPapel(PapelAgregado origem) {
        return new PapelAgregado(origem.getId(), origem.getDesignacao(), origem.getDescricao());
    }

    private static EstadoParticipacao copiarEstado(EstadoParticipacao origem) {
        return new EstadoParticipacao(origem.getId(), origem.getDesignacao(), origem.getDescricao());
    }

    private EstadoBloqueio avaliarBloqueio(UtilizadorRegistado utilizador, LocalDateTime agora) {
        if (!utilizador.isBloqueado()) {
            return EstadoBloqueio.NAO_BLOQUEADO;
        }
        if (!utilizador.isBloqueioTemporarioPorTentativas()) {
            return EstadoBloqueio.BLOQUEIO_ADMINISTRATIVO;
        }
        LocalDateTime dataBloqueio = utilizador.getDataBloqueio();
        if (dataBloqueio != null && !agora.isBefore(dataBloqueio.plus(duracaoBloqueio))) {
            utilizador.desbloquearBloqueioPorTentativas();
            return EstadoBloqueio.NAO_BLOQUEADO;
        }
        return EstadoBloqueio.BLOQUEIO_TEMPORARIO_ATIVO;
    }

    private boolean registarTentativaFalhadaEVerificarBloqueio(UtilizadorRegistado utilizador, LocalDateTime agora) {
        utilizador.registarTentativaFalhadaInterna();
        if (utilizador.getTentativasFalhadas() >= maxTentativasFalhadas) {
            utilizador.bloquearPorTentativas(agora);
            limparSessaoInvalidaSeNecessario(agora);
            return true;
        }
        return false;
    }

    private void limparTentativasFalhadas(UtilizadorRegistado utilizador) {
        utilizador.reiniciarTentativasFalhadasInterno();
    }

    private void atualizarPalavraPasseRegistado(UtilizadorRegistado utilizador, String novoHash) {
        utilizador.definirPalavraPasseInterna(novoHash);
    }

    private void limparSessaoInvalidaSeNecessario(LocalDateTime agora) {
        if (sessaoAtual == null) {
            return;
        }
        if (!sessaoAtual.isAtiva()) {
            sessaoAtual = null;
            return;
        }
        Utilizador utilizador = sessaoAtual.getUtilizador();
        TipoUtilizador tipoUtilizador = (utilizador instanceof UtilizadorRegistado registado)
                ? registado.obterTipoUtilizadorInterno()
                : utilizador.getTipoUtilizador();
        boolean valida = utilizador.isAtivo()
                && !utilizador.isBloqueado()
                && tipoUtilizador != null
                && tipoUtilizador.isAtivo();
        if (!valida) {
            sessaoAtual.terminar(agora);
            sessaoAtual = null;
        }
    }

    private UtilizadorRegistado procurarInstanciaRegistada(Utilizador alvo) {
        for (UtilizadorRegistado registado : utilizadores) {
            if (registado == alvo) {
                return registado;
            }
        }
        return null;
    }

    private void atualizarEmailRegistado(UtilizadorRegistado utilizador, String novoEmail) {
        String novoEmailNormalizado = normalizarEmail(novoEmail);
        if (novoEmailNormalizado == null) {
            throw new IllegalArgumentException("O e-mail do utilizador é obrigatório.");
        }

        UtilizadorRegistado existente = utilizadoresPorEmail.get(novoEmailNormalizado);
        if (existente != null && existente != utilizador) {
            throw new IllegalStateException("Já existe uma conta registada com o e-mail indicado.");
        }

        String emailAnterior = normalizarEmail(utilizador.getEmail());
        utilizador.definirEmailInterno(novoEmailNormalizado);
        String emailAtualizado = normalizarEmail(utilizador.getEmail());

        if (emailAnterior != null && !emailAnterior.equals(emailAtualizado)) {
            utilizadoresPorEmail.remove(emailAnterior);
        }
        utilizadoresPorEmail.put(emailAtualizado, utilizador);
    }

    private static void validarCatalogo(TipoUtilizador tipoAdulto, PapelAgregado papelGestor,
                                        EstadoParticipacao estadoAtivo, boolean erroComoEstado) {
        if (tipoAdulto == null || !tipoAdulto.isAtivo()
                || !TipoUtilizador.DESIGNACAO_ADULTO.equalsIgnoreCase(tipoAdulto.getDesignacao())) {
            lancarErroCatalogo("Indica o tipo de utilizador 'Adulto' ativo do catálogo.", erroComoEstado);
        }
        if (papelGestor == null
                || !PapelAgregado.GESTOR.equalsIgnoreCase(papelGestor.getDesignacao())) {
            lancarErroCatalogo("Indica o papel 'Gestor' do catálogo.", erroComoEstado);
        }
        if (estadoAtivo == null
                || !EstadoParticipacao.DESIGNACAO_ATIVA.equalsIgnoreCase(estadoAtivo.getDesignacao())) {
            lancarErroCatalogo("Indica o estado de participação 'Ativa' do catálogo.", erroComoEstado);
        }
    }

    private static void validarCatalogoEstadoRemovidoSeDefinido(EstadoParticipacao estadoRemovido) {
        if (estadoRemovido == null) {
            return;
        }
        if (!EstadoParticipacao.DESIGNACAO_REMOVIDO.equalsIgnoreCase(estadoRemovido.getDesignacao())) {
            throw new IllegalArgumentException("O estado de participação tem de ser 'Removido'.");
        }
        if (estadoRemovido.getId() == null) {
            throw new IllegalArgumentException(
                    "O estado 'Removido' tem de ter o ID do catálogo carregado.");
        }
    }

    private static EstadoParticipacao validarEstadoRemovidoObrigatorio(EstadoParticipacao estadoRemovido) {
        if (estadoRemovido == null) {
            throw new IllegalArgumentException("O estado 'Removido' do catálogo é obrigatório para UC06.");
        }
        validarCatalogoEstadoRemovidoSeDefinido(estadoRemovido);
        return estadoRemovido;
    }

    static void validarParticipacaoParaRemocao(Membro membro, LocalDateTime agora) {
        if (membro.getAgregado() == null || membro.getPapelAgregado() == null
                || membro.getDataEntrada() == null || membro.getDataSaida() != null) {
            throw new IllegalStateException(
                    "Uma participação da conta tem dados inconsistentes e não pode ser removida com segurança.");
        }
        if (membro.getDataEntrada().isAfter(agora)) {
            throw new IllegalStateException(
                    "A data de entrada de uma participação é posterior à data de remoção.");
        }
    }

    private static void lancarErroCatalogo(String mensagem, boolean erroComoEstado) {
        if (erroComoEstado) {
            throw new IllegalStateException(mensagem);
        }
        throw new IllegalArgumentException(mensagem);
    }

    private static void validarPalavraPasseTexto(String palavraPasse) {
        if (palavraPasse == null || palavraPasse.isBlank()) {
            throw new IllegalArgumentException("A palavra-passe é obrigatória.");
        }
        if (palavraPasse.length() < MIN_TAMANHO_PALAVRA_PASSE) {
            throw new IllegalArgumentException(
                    "A palavra-passe deve ter pelo menos " + MIN_TAMANHO_PALAVRA_PASSE + " caracteres.");
        }
        if (palavraPasse.length() > MAX_TAMANHO_PALAVRA_PASSE_TEXTO) {
            throw new IllegalArgumentException(
                    "A palavra-passe não pode exceder " + MAX_TAMANHO_PALAVRA_PASSE_TEXTO + " caracteres.");
        }
    }

    private static String normalizarEmail(String email) {
        if (email == null) {
            return null;
        }
        String limpo = email.trim().toLowerCase(Locale.ROOT);
        return limpo.isEmpty() ? null : limpo;
    }

    private static String gerarNomeAgregadoPadrao(String nomeUtilizador) {
        String sugerido = PREFIXO_AGREGADO_PADRAO + nomeUtilizador;
        if (sugerido.codePointCount(0, sugerido.length()) <= MAX_NOME_AGREGADO) {
            return sugerido;
        }
        int indiceCorte = sugerido.offsetByCodePoints(0, MAX_NOME_AGREGADO);
        return sugerido.substring(0, indiceCorte).stripTrailing();
    }

    private static String gerarHashPalavraPasse(String palavraPasse) {
        byte[] salt = new byte[TAMANHO_SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] hash = calcularPbkdf2(
                palavraPasse.toCharArray(),
                salt,
                ITERACOES_HASH,
                TAMANHO_CHAVE_BITS
        );
        return PREFIXO_HASH
                + "$" + ITERACOES_HASH
                + "$" + Base64.getEncoder().encodeToString(salt)
                + "$" + Base64.getEncoder().encodeToString(hash);
    }

    private static byte[] calcularPbkdf2(char[] palavraPasse, byte[] salt, int iteracoes, int tamanhoBits) {
        PBEKeySpec spec = new PBEKeySpec(palavraPasse, salt, iteracoes, tamanhoBits);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITMO_HASH);
            return factory.generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("Erro ao calcular o hash da palavra-passe.", e);
        } finally {
            spec.clearPassword();
        }
    }

    private enum EstadoBloqueio {
        NAO_BLOQUEADO,
        BLOQUEIO_TEMPORARIO_ATIVO,
        BLOQUEIO_ADMINISTRATIVO
    }

    /**
     * Representação imutável de um {@link TipoUtilizador} associado a uma conta registada.
     * <p>
     * Preserva {@code equals}, {@code hashCode} e {@code toString} herdados de {@link TipoUtilizador}
     * e bloqueia todos os mutadores após a cópia do estado atual do catálogo controlado pelo serviço.
     */
    private static final class TipoUtilizadorProtegido extends TipoUtilizador {

        private boolean imutavel;

        private TipoUtilizadorProtegido(TipoUtilizador origem) {
            super();
            if (origem.getId() != null) {
                super.setId(origem.getId());
            }
            if (origem.getDesignacao() != null) {
                super.setDesignacao(origem.getDesignacao());
            }
            if (origem.getDescricao() != null) {
                super.setDescricao(origem.getDescricao());
            }
            super.setAtivo(origem.isAtivo());
            this.imutavel = true;
        }

        private static TipoUtilizadorProtegido de(TipoUtilizador origem) {
            return origem == null ? null : new TipoUtilizadorProtegido(origem);
        }

        @Override
        public void setId(Long id) {
            if (imutavel) {
                throw new UnsupportedOperationException(MENSAGEM_TIPO_UTILIZADOR_IMUTAVEL);
            }
            super.setId(id);
        }

        @Override
        public void setDesignacao(String designacao) {
            if (imutavel) {
                throw new UnsupportedOperationException(MENSAGEM_TIPO_UTILIZADOR_IMUTAVEL);
            }
            super.setDesignacao(designacao);
        }

        @Override
        public void setDescricao(String descricao) {
            if (imutavel) {
                throw new UnsupportedOperationException(MENSAGEM_TIPO_UTILIZADOR_IMUTAVEL);
            }
            super.setDescricao(descricao);
        }

        @Override
        public void setAtivo(boolean ativo) {
            if (imutavel) {
                throw new UnsupportedOperationException(MENSAGEM_TIPO_UTILIZADOR_IMUTAVEL);
            }
            super.setAtivo(ativo);
        }

        @Override
        public void ativar() {
            if (imutavel) {
                throw new UnsupportedOperationException(MENSAGEM_TIPO_UTILIZADOR_IMUTAVEL);
            }
            super.ativar();
        }

        @Override
        public void desativar() {
            if (imutavel) {
                throw new UnsupportedOperationException(MENSAGEM_TIPO_UTILIZADOR_IMUTAVEL);
            }
            super.desativar();
        }
    }

    /**
     * Subclasse interna de {@link Utilizador} que garante, no momento da alteração de e-mail
     * através de fluxos autorizados, a validação de unicidade e a atualização imediata do índice
     * em memória do {@link AuthService}, distinguindo bloqueios temporários por tentativas falhadas
     * de bloqueios externos, expondo {@code getTipoUtilizador()} como representação imutável
     * (mantendo internamente a referência de catálogo controlada) e protegendo os dados de perfil
     * ({@code setNome}, {@code setEmail} e {@code setNif}), o estado de autenticação, as
     * credenciais, a desativação e a reativação direta e o desbloqueio contra alterações diretas
     * não autorizadas.
     */
    private final class UtilizadorRegistado extends Utilizador {

        private boolean registado;
        private boolean bloqueioTemporarioPorTentativas;
        private boolean alteracaoInternaEstado;

        private UtilizadorRegistado() {
            super();
        }

        private void marcarComoRegistado() {
            this.registado = true;
        }

        private void definirNomeInterno(String nome) {
            this.alteracaoInternaEstado = true;
            try {
                super.setNome(nome);
            } finally {
                this.alteracaoInternaEstado = false;
            }
        }

        private void definirEmailInterno(String email) {
            this.alteracaoInternaEstado = true;
            try {
                super.setEmail(email);
            } finally {
                this.alteracaoInternaEstado = false;
            }
        }

        private void definirNifInterno(String nif) {
            this.alteracaoInternaEstado = true;
            try {
                super.setNif(nif);
            } finally {
                this.alteracaoInternaEstado = false;
            }
        }

        private void definirPalavraPasseInterna(String hashPalavraPasse) {
            this.alteracaoInternaEstado = true;
            try {
                super.setPalavraPasse(hashPalavraPasse);
            } finally {
                this.alteracaoInternaEstado = false;
            }
        }

        private void desativarInterno() {
            this.alteracaoInternaEstado = true;
            try {
                super.desativar();
            } finally {
                this.alteracaoInternaEstado = false;
            }
        }

        private void registarTentativaFalhadaInterna() {
            this.alteracaoInternaEstado = true;
            try {
                super.registarTentativaFalhada();
            } finally {
                this.alteracaoInternaEstado = false;
            }
        }

        private void reiniciarTentativasFalhadasInterno() {
            this.alteracaoInternaEstado = true;
            try {
                super.reiniciarTentativasFalhadas();
            } finally {
                this.alteracaoInternaEstado = false;
            }
        }

        private void registarUltimoLoginInterno(LocalDateTime instante) {
            this.alteracaoInternaEstado = true;
            try {
                super.registarUltimoLogin(instante);
            } finally {
                this.alteracaoInternaEstado = false;
            }
        }

        private void bloquearPorTentativas(LocalDateTime instante) {
            this.alteracaoInternaEstado = true;
            try {
                super.bloquear(instante);
                this.bloqueioTemporarioPorTentativas = true;
            } finally {
                this.alteracaoInternaEstado = false;
            }
        }

        private void desbloquearBloqueioPorTentativas() {
            this.alteracaoInternaEstado = true;
            try {
                super.desbloquear();
                this.bloqueioTemporarioPorTentativas = false;
            } finally {
                this.alteracaoInternaEstado = false;
            }
        }

        private void desbloquearAdministrativoInterno() {
            this.alteracaoInternaEstado = true;
            try {
                super.desbloquear();
                super.reiniciarTentativasFalhadas();
                this.bloqueioTemporarioPorTentativas = false;
            } finally {
                this.alteracaoInternaEstado = false;
            }
        }

        private void definirTipoUtilizadorInterno(TipoUtilizador tipoUtilizador) {
            this.alteracaoInternaEstado = true;
            try {
                super.setTipoUtilizador(tipoUtilizador);
            } finally {
                this.alteracaoInternaEstado = false;
            }
        }

        private void definirAtivoInterno(boolean ativo) {
            this.alteracaoInternaEstado = true;
            try {
                super.setAtivo(ativo);
            } finally {
                this.alteracaoInternaEstado = false;
            }
        }

        private boolean isBloqueioTemporarioPorTentativas() {
            return bloqueioTemporarioPorTentativas;
        }

        private TipoUtilizador obterTipoUtilizadorInterno() {
            return super.getTipoUtilizador();
        }

        @Override
        public TipoUtilizador getTipoUtilizador() {
            TipoUtilizador tipoAtual = super.getTipoUtilizador();
            if (!registado) {
                return tipoAtual;
            }
            return TipoUtilizadorProtegido.de(tipoAtual);
        }

        @Override
        public void setNome(String nome) {
            if (!registado || alteracaoInternaEstado) {
                super.setNome(nome);
                return;
            }
            throw new SecurityException("Altera o nome através de editarPerfil com a palavra-passe atual.");
        }

        @Override
        public void setEmail(String email) {
            if (!registado || alteracaoInternaEstado) {
                super.setEmail(email);
                return;
            }
            throw new SecurityException("Altera o e-mail através de editarPerfil com a palavra-passe atual.");
        }

        @Override
        public void setNif(String nif) {
            if (!registado || alteracaoInternaEstado) {
                super.setNif(nif);
                return;
            }
            throw new SecurityException("Altera o NIF através de editarPerfil com a palavra-passe atual.");
        }

        @Override
        public void bloquear() {
            if (!registado || alteracaoInternaEstado) {
                super.bloquear();
                return;
            }
            this.alteracaoInternaEstado = true;
            try {
                super.bloquear();
                this.bloqueioTemporarioPorTentativas = false;
            } finally {
                this.alteracaoInternaEstado = false;
            }
        }

        @Override
        public void bloquear(LocalDateTime dataBloqueio) {
            if (!registado || alteracaoInternaEstado) {
                super.bloquear(dataBloqueio);
                return;
            }
            this.alteracaoInternaEstado = true;
            try {
                super.bloquear(dataBloqueio);
                this.bloqueioTemporarioPorTentativas = false;
            } finally {
                this.alteracaoInternaEstado = false;
            }
        }

        @Override
        public void setBloqueado(boolean bloqueado) {
            if (!registado || alteracaoInternaEstado) {
                super.setBloqueado(bloqueado);
                return;
            }
            if (!bloqueado) {
                throw new IllegalStateException(MENSAGEM_DESBLOQUEIO_NAO_AUTORIZADO);
            }
            this.alteracaoInternaEstado = true;
            try {
                super.setBloqueado(true);
                this.bloqueioTemporarioPorTentativas = false;
            } finally {
                this.alteracaoInternaEstado = false;
            }
        }

        @Override
        public void setDataBloqueio(LocalDateTime dataBloqueio) {
            if (!registado || alteracaoInternaEstado) {
                super.setDataBloqueio(dataBloqueio);
                return;
            }
            if (bloqueioTemporarioPorTentativas) {
                throw new IllegalStateException(MENSAGEM_DATA_BLOQUEIO_TEMPORARIO_PROTEGIDA);
            }
            super.setDataBloqueio(dataBloqueio);
        }

        @Override
        public void desbloquear() {
            if (!registado || alteracaoInternaEstado) {
                super.desbloquear();
                return;
            }
            throw new IllegalStateException(MENSAGEM_DESBLOQUEIO_NAO_AUTORIZADO);
        }

        @Override
        public void setTentativasFalhadas(int tentativasFalhadas) {
            if (!registado || alteracaoInternaEstado) {
                super.setTentativasFalhadas(tentativasFalhadas);
                return;
            }
            throw new IllegalStateException(MENSAGEM_TENTATIVAS_GERIDAS_SERVICO);
        }

        @Override
        public void registarTentativaFalhada() {
            if (!registado || alteracaoInternaEstado) {
                super.registarTentativaFalhada();
                return;
            }
            throw new IllegalStateException(MENSAGEM_TENTATIVAS_GERIDAS_SERVICO);
        }

        @Override
        public void reiniciarTentativasFalhadas() {
            if (!registado || alteracaoInternaEstado) {
                super.reiniciarTentativasFalhadas();
                return;
            }
            throw new IllegalStateException(MENSAGEM_TENTATIVAS_GERIDAS_SERVICO);
        }

        @Override
        public void setUltimoLogin(LocalDateTime ultimoLogin) {
            if (!registado || alteracaoInternaEstado) {
                super.setUltimoLogin(ultimoLogin);
                return;
            }
            throw new IllegalStateException(MENSAGEM_ULTIMO_LOGIN_GERIDO_SERVICO);
        }

        @Override
        public void registarUltimoLogin(LocalDateTime dataHora) {
            if (!registado || alteracaoInternaEstado) {
                super.registarUltimoLogin(dataHora);
                return;
            }
            throw new IllegalStateException(MENSAGEM_ULTIMO_LOGIN_GERIDO_SERVICO);
        }

        @Override
        public void setPalavraPasse(String palavraPasse) {
            if (!registado || alteracaoInternaEstado) {
                super.setPalavraPasse(palavraPasse);
                return;
            }
            throw new IllegalStateException(
                    "A alteração da palavra-passe de uma conta registada só é permitida em fluxos autorizados.");
        }

        @Override
        public void setTipoUtilizador(TipoUtilizador tipoUtilizador) {
            if (!registado || alteracaoInternaEstado) {
                super.setTipoUtilizador(tipoUtilizador);
                return;
            }
            throw new IllegalStateException(
                    "A alteração do tipo de utilizador de uma conta registada só é permitida em fluxos autorizados.");
        }

        @Override
        public void setDataRegisto(LocalDateTime dataRegisto) {
            if (!registado || alteracaoInternaEstado) {
                super.setDataRegisto(dataRegisto);
                return;
            }
            throw new IllegalStateException("A data de registo de uma conta registada não pode ser alterada.");
        }

        @Override
        public void setAtivo(boolean ativo) {
            if (!registado || alteracaoInternaEstado) {
                super.setAtivo(ativo);
                return;
            }
            throw new IllegalStateException(
                    ativo ? MENSAGEM_REATIVACAO_NAO_AUTORIZADA : MENSAGEM_DESATIVACAO_NAO_AUTORIZADA);
        }

        @Override
        public void ativar() {
            if (!registado || alteracaoInternaEstado) {
                super.ativar();
                return;
            }
            throw new IllegalStateException(MENSAGEM_REATIVACAO_NAO_AUTORIZADA);
        }

        @Override
        public void desativar() {
            if (!registado || alteracaoInternaEstado) {
                super.desativar();
                return;
            }
            throw new IllegalStateException(MENSAGEM_DESATIVACAO_NAO_AUTORIZADA);
        }
    }

    /**
     * Resultado imutável do registo de conta (UC01), agrupando a conta,
     * o agregado individual e a participação inicial de gestor.
     */
    public static final class ResultadoRegisto {

        private final Utilizador utilizador;
        private final Agregado agregado;
        private final Membro membro;

        public ResultadoRegisto(Utilizador utilizador, Agregado agregado, Membro membro) {
            if (utilizador == null || agregado == null || membro == null) {
                throw new IllegalArgumentException(
                        "Utilizador, agregado e membro são obrigatórios no resultado do registo.");
            }
            this.utilizador = utilizador;
            this.agregado = agregado;
            this.membro = membro;
        }

        public Utilizador getUtilizador() {
            return utilizador;
        }

        public Agregado getAgregado() {
            return agregado;
        }

        public Membro getMembro() {
            return membro;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (!(obj instanceof ResultadoRegisto outro)) {
                return false;
            }
            return Objects.equals(utilizador, outro.utilizador)
                    && Objects.equals(agregado, outro.agregado)
                    && Objects.equals(membro, outro.membro);
        }

        @Override
        public int hashCode() {
            return Objects.hash(utilizador, agregado, membro);
        }

        @Override
        public String toString() {
            return "ResultadoRegisto{"
                    + "utilizador=" + utilizador
                    + ", agregado=" + agregado
                    + ", membro=" + membro
                    + '}';
        }
    }
}
