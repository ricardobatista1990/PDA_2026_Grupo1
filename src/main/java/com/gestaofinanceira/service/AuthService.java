package com.gestaofinanceira.service;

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
 * Serviço de autenticação e registo de contas (PK1 · UC01).
 * Nesta fase opera em memória, sem persistência JDBC/MySQL.
 */
public final class AuthService {

    public static final int MIN_TAMANHO_PALAVRA_PASSE = 8;
    public static final int MAX_TAMANHO_PALAVRA_PASSE_TEXTO = 128;

    private static final String ALGORITMO_HASH = "PBKDF2WithHmacSHA256";
    private static final String PREFIXO_HASH = "pbkdf2_sha256";
    private static final int ITERACOES_HASH = 100_000;
    private static final int MAX_ITERACOES_HASH = 1_000_000;
    private static final int TAMANHO_SALT_BYTES = 16;
    private static final int TAMANHO_CHAVE_BITS = 256;
    private static final int MAX_TAMANHO_HASH_BYTES = 64;
    private static final int MAX_NOME_AGREGADO = 100;
    private static final String PREFIXO_AGREGADO_PADRAO = "Agregado de ";

    private static final SecureRandom RANDOM = new SecureRandom();

    private final TipoUtilizador tipoAdulto;
    private final PapelAgregado papelGestor;
    private final EstadoParticipacao estadoAtivo;
    private final Clock relogio;

    private final List<Utilizador> utilizadores;
    private final Map<String, Utilizador> utilizadoresPorEmail;
    private final List<Agregado> agregados;
    private final List<Membro> membros;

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
        validarCatalogo(tipoAdulto, papelGestor, estadoAtivo, false);
        if (relogio == null) {
            throw new IllegalArgumentException("O relógio é obrigatório.");
        }

        this.tipoAdulto = tipoAdulto;
        this.papelGestor = papelGestor;
        this.estadoAtivo = estadoAtivo;
        this.relogio = relogio;
        this.utilizadores = new ArrayList<>();
        this.utilizadoresPorEmail = new LinkedHashMap<>();
        this.agregados = new ArrayList<>();
        this.membros = new ArrayList<>();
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
        validarCatalogo(tipoAdulto, papelGestor, estadoAtivo, true);
        validarPalavraPasseTexto(palavraPasse);
        sincronizarIndiceEmails();

        String emailNormalizado = normalizarEmail(email);
        if (emailNormalizado == null) {
            throw new IllegalArgumentException("O e-mail do utilizador é obrigatório.");
        }
        if (utilizadoresPorEmail.containsKey(emailNormalizado)) {
            throw new IllegalStateException("Já existe uma conta registada com o e-mail indicado.");
        }

        LocalDateTime agora = LocalDateTime.now(relogio);

        // Valida primeiro todos os campos de Utilizador e Agregado antes de calcular o hash PBKDF2
        Utilizador utilizador = new Utilizador();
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

        Membro membro = new Membro(
                null,
                utilizador,
                agregado,
                papelGestor,
                estadoAtivo,
                null,
                null,
                null,
                agora,
                null
        );

        // Só guarda em memória depois de todas as entidades estarem válidas (registo atómico)
        utilizadores.add(utilizador);
        utilizadoresPorEmail.put(utilizador.getEmail(), utilizador);
        agregados.add(agregado);
        membros.add(membro);

        return new ResultadoRegisto(utilizador, agregado, membro);
    }

    /**
     * Altera o e-mail de uma conta registada, garantindo a unicidade e mantendo o índice coerente.
     *
     * @param utilizador conta registada cujo e-mail será atualizado
     * @param novoEmail  novo endereço de e-mail único
     * @return o utilizador atualizado
     * @throws IllegalArgumentException se o utilizador for nulo ou o novo e-mail for inválido
     * @throws IllegalStateException    se o utilizador não estiver registado ou se o novo e-mail já estiver em uso por outra conta
     */
    public Utilizador alterarEmail(Utilizador utilizador, String novoEmail) {
        if (utilizador == null) {
            throw new IllegalArgumentException("O utilizador é obrigatório.");
        }
        sincronizarIndiceEmails();
        if (!estaRegistado(utilizador)) {
            throw new IllegalStateException("O utilizador indicado não está registado neste serviço.");
        }

        String novoEmailNormalizado = normalizarEmail(novoEmail);
        if (novoEmailNormalizado == null) {
            throw new IllegalArgumentException("O novo e-mail do utilizador é obrigatório.");
        }

        Utilizador existente = utilizadoresPorEmail.get(novoEmailNormalizado);
        if (existente != null && existente != utilizador) {
            throw new IllegalStateException("Já existe uma conta registada com o e-mail indicado.");
        }

        String emailAnterior = normalizarEmail(utilizador.getEmail());
        utilizador.setEmail(novoEmailNormalizado);
        String emailAtualizado = normalizarEmail(utilizador.getEmail());

        if (emailAnterior != null && !emailAnterior.equals(emailAtualizado)) {
            utilizadoresPorEmail.remove(emailAnterior);
        }
        utilizadoresPorEmail.put(emailAtualizado, utilizador);

        return utilizador;
    }

    /**
     * Altera o e-mail de uma conta registada identificada pelo seu e-mail atual,
     * garantindo a unicidade e mantendo o índice coerente.
     *
     * @param emailAtual endereço de e-mail atual da conta registada
     * @param novoEmail  novo endereço de e-mail único
     * @return o utilizador atualizado
     * @throws IllegalArgumentException se algum dos e-mails for nulo, vazio ou inválido
     * @throws IllegalStateException    se não existir conta com {@code emailAtual} ou se {@code novoEmail} já pertencer a outra conta
     */
    public Utilizador alterarEmail(String emailAtual, String novoEmail) {
        sincronizarIndiceEmails();
        String emailAtualNormalizado = normalizarEmail(emailAtual);
        if (emailAtualNormalizado == null) {
            throw new IllegalArgumentException("O e-mail atual do utilizador é obrigatório.");
        }
        Utilizador utilizador = utilizadoresPorEmail.get(emailAtualNormalizado);
        if (utilizador == null) {
            throw new IllegalStateException("Não existe nenhuma conta registada com o e-mail atual indicado.");
        }
        return alterarEmail(utilizador, novoEmail);
    }

    /**
     * Verifica se uma palavra-passe em texto simples corresponde a um hash guardado.
     *
     * @param palavraPasseTexto palavra-passe em texto simples
     * @param hashGuardado      hash gerado por {@link #registarConta}
     * @return {@code true} se corresponder; {@code false} caso contrário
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
     * @throws IllegalStateException se tiver ocorrido conflito de e-mail por mutação externa de contas registadas
     */
    public boolean existeEmail(String email) {
        sincronizarIndiceEmails();
        String emailNormalizado = normalizarEmail(email);
        return emailNormalizado != null && utilizadoresPorEmail.containsKey(emailNormalizado);
    }

    /**
     * Procura um utilizador registado pelo seu e-mail.
     *
     * @param email endereço de e-mail
     * @return {@link Optional} com o utilizador encontrado ou vazio se não existir
     * @throws IllegalStateException se tiver ocorrido conflito de e-mail por mutação externa de contas registadas
     */
    public Optional<Utilizador> procurarPorEmail(String email) {
        sincronizarIndiceEmails();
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
     * @throws IllegalStateException se tiver ocorrido conflito de e-mail por mutação externa de contas registadas
     */
    public List<Utilizador> listarUtilizadores() {
        sincronizarIndiceEmails();
        return Collections.unmodifiableList(new ArrayList<>(utilizadores));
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

    private boolean estaRegistado(Utilizador alvo) {
        for (Utilizador registado : utilizadores) {
            if (registado == alvo) {
                return true;
            }
        }
        return false;
    }

    private void sincronizarIndiceEmails() {
        boolean desatualizado = utilizadoresPorEmail.size() != utilizadores.size();
        if (!desatualizado) {
            for (Utilizador utilizador : utilizadores) {
                String emailAtual = normalizarEmail(utilizador.getEmail());
                if (emailAtual == null || utilizadoresPorEmail.get(emailAtual) != utilizador) {
                    desatualizado = true;
                    break;
                }
            }
        }
        if (!desatualizado) {
            return;
        }

        Map<String, Utilizador> novoIndice = new LinkedHashMap<>();
        for (Utilizador utilizador : utilizadores) {
            String emailAtual = normalizarEmail(utilizador.getEmail());
            if (emailAtual == null) {
                throw new IllegalStateException("Existe um utilizador registado sem e-mail válido.");
            }
            Utilizador existente = novoIndice.putIfAbsent(emailAtual, utilizador);
            if (existente != null && existente != utilizador) {
                throw new IllegalStateException(
                        "Conflito de unicidade detetado: existem múltiplas contas com o e-mail '" + emailAtual + "'.");
            }
        }

        utilizadoresPorEmail.clear();
        utilizadoresPorEmail.putAll(novoIndice);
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