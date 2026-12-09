package com.gestaofinanceira.service.recuperarPassword;

import com.gestaofinanceira.service.NotificacaoService;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.notificacao.TemplateNotificacao;
import com.gestaofinanceira.model.utilizador.CodigoRecuperacao;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Recuperar palavra-passe (PK1 · UC05 · RF-AUT-03).
 * <p>
 * Fluxo:
 * <ol>
 *   <li>{@link #pedirRecuperacao}: gera um código de 6 dígitos, guarda só o HASH em
 *       {@link CodigoRecuperacao} (tabela {@code codigo_recuperacao}) e envia o código por e-mail;</li>
 *   <li>{@link #validarCodigo}: confirma que o código é do utilizador, está ativo, não foi usado e não expirou;</li>
 *   <li>{@link #redefinirPalavraPasse}: marca o código como usado e guarda o hash da nova palavra-passe.</li>
 * </ol>
 * No caso de uma criança, a recuperação é feita pelo Gestor do agregado
 * ({@link #redefinirPeloGestor}).
 * <p>
 * Sem JDBC/MySQL nesta fase: o serviço recebe as listas já carregadas e
 * acrescenta à lista de códigos o novo pedido (quem chama trata de o guardar).
 */
public class RecuperacaoPasswordService {

    /** Validade do código, em minutos (o relatório não indica valor; proposta a confirmar com o grupo). */
    public static final int VALIDADE_MINUTOS_PADRAO = 15;
    /** Número de dígitos do código enviado por e-mail. */
    public static final int TAMANHO_CODIGO = 6;
    /** Marcadores que o template de e-mail pode usar. */
    public static final String MARCADOR_NOME = "nome";
    public static final String MARCADOR_CODIGO = "codigo";
    public static final String MARCADOR_MINUTOS = "minutos";

    private static final String PREFIXO_HASH = "sha256";
    private static final int TAMANHO_SALT_BYTES = 16;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final NotificacaoService notificacaoService;
    private final TemplateNotificacao templateRecuperacao;
    private final int validadeMinutos;
    private final Clock relogio;

    /**
     * Construtor com validade padrão (15 minutos) e relógio do sistema.
     */
    public RecuperacaoPasswordService(NotificacaoService notificacaoService,
                                      TemplateNotificacao templateRecuperacao) {
        this(notificacaoService, templateRecuperacao, VALIDADE_MINUTOS_PADRAO, Clock.systemDefaultZone());
    }

    /**
     * Construtor completo.
     *
     * @param notificacaoService  serviço que envia o e-mail
     * @param templateRecuperacao template do e-mail; o conteúdo tem de ter o marcador {@code {codigo}}
     * @param validadeMinutos     minutos até o código expirar (maior que zero)
     * @param relogio             relógio (útil para testes)
     */
    public RecuperacaoPasswordService(NotificacaoService notificacaoService,
                                      TemplateNotificacao templateRecuperacao,
                                      int validadeMinutos, Clock relogio) {
        if (notificacaoService == null) {
            throw new IllegalArgumentException("O serviço de notificações é obrigatório.");
        }
        if (templateRecuperacao == null) {
            throw new IllegalArgumentException("O template do e-mail de recuperação é obrigatório.");
        }
        if (templateRecuperacao.getConteudo() == null
                || !templateRecuperacao.getConteudo().contains("{" + MARCADOR_CODIGO + "}")) {
            throw new IllegalArgumentException("O template de recuperação tem de conter o marcador {codigo}.");
        }
        if (validadeMinutos <= 0) {
            throw new IllegalArgumentException("A validade do código tem de ser maior que zero.");
        }
        if (relogio == null) {
            throw new IllegalArgumentException("O relógio é obrigatório.");
        }
        this.notificacaoService = notificacaoService;
        this.templateRecuperacao = templateRecuperacao;
        this.validadeMinutos = validadeMinutos;
        this.relogio = relogio;
    }

    // ---------------------------------------------------------------- passo 1

    /**
     * Passo 1: o Visitante indica o e-mail e pede a recuperação.
     * <p>
     * Se o e-mail não existir, a conta estiver inativa ou for de uma criança, devolve {@code null}
     * e não envia nada (o ecrã mostra sempre a mesma mensagem, para não revelar que contas existem).
     * Os códigos anteriores ainda válidos do mesmo utilizador são desativados: só o último serve.
     *
     * @param email        e-mail indicado
     * @param utilizadores contas carregadas
     * @param codigos      códigos de recuperação carregados (o novo código é acrescentado aqui)
     * @return o novo código (só com o hash) ou {@code null} se não houver nada a enviar
     */
    public CodigoRecuperacao pedirRecuperacao(String email, List<Utilizador> utilizadores,
                                              List<CodigoRecuperacao> codigos) {
        validarListas(utilizadores, codigos);
        Utilizador utilizador = procurarContaAtiva(email, utilizadores);
        if (utilizador == null || isCrianca(utilizador)) {
            return null;
        }

        LocalDateTime agora = LocalDateTime.now(relogio);
        String codigoTexto = gerarCodigo();
        CodigoRecuperacao codigo = new CodigoRecuperacao(utilizador, gerarHashCodigo(codigoTexto),
                agora.plusMinutes(validadeMinutos));

        // Envia primeiro: se o e-mail falhar, os códigos anteriores ficam como estavam
        Map<String, String> valores = new LinkedHashMap<>();
        valores.put(MARCADOR_NOME, utilizador.getNome());
        valores.put(MARCADOR_CODIGO, codigoTexto);
        valores.put(MARCADOR_MINUTOS, String.valueOf(validadeMinutos));
        notificacaoService.enviarEmail(utilizador.getEmail(), templateRecuperacao, valores);

        desativarCodigosValidos(utilizador, codigos, agora);
        codigos.add(codigo);
        return codigo;
    }

    // ---------------------------------------------------------------- passo 2

    /**
     * Passo 2: verifica o código escrito pelo utilizador.
     *
     * @return o código válido correspondente, ou {@code null} se for errado, usado, inativo ou expirado
     */
    public CodigoRecuperacao validarCodigo(String email, String codigoTexto, List<Utilizador> utilizadores,
                                           List<CodigoRecuperacao> codigos) {
        validarListas(utilizadores, codigos);
        Utilizador utilizador = procurarContaAtiva(email, utilizadores);
        if (utilizador == null || codigoTexto == null) {
            return null;
        }
        String limpo = codigoTexto.trim();
        LocalDateTime agora = LocalDateTime.now(relogio);
        for (CodigoRecuperacao codigo : codigos) {
            if (codigo != null && mesmo(codigo.getUtilizador(), utilizador)
                    && codigo.isValido(agora) && verificarCodigo(limpo, codigo.getCodigo())) {
                return codigo;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- passo 3

    /**
     * Passo 3: define a nova palavra-passe com um código válido.
     * O código fica usado (não serve uma segunda vez) e a conta é desbloqueada.
     *
     * @return o utilizador atualizado
     * @throws IllegalArgumentException se o código for inválido/expirado, as palavras-passe não coincidirem
     *                                  ou a nova palavra-passe não cumprir as regras do registo
     */
    public Utilizador redefinirPalavraPasse(String email, String codigoTexto, String novaPalavraPasse,
                                            String confirmacao, List<Utilizador> utilizadores,
                                            List<CodigoRecuperacao> codigos) {
        CodigoRecuperacao codigo = validarCodigo(email, codigoTexto, utilizadores, codigos);
        if (codigo == null) {
            throw new IllegalArgumentException("O código é inválido ou já expirou. Peça um novo código.");
        }
        if (novaPalavraPasse == null || !novaPalavraPasse.equals(confirmacao)) {
            throw new IllegalArgumentException("A nova palavra-passe e a confirmação não coincidem.");
        }
        // Calcula o hash antes de mexer em qualquer coisa (se a palavra-passe for fraca, nada muda)
        String hash = AuthService.criarHashPalavraPasse(novaPalavraPasse);

        codigo.marcarComoUsado(LocalDateTime.now(relogio));
        Utilizador utilizador = codigo.getUtilizador();
        utilizador.setPalavraPasse(hash);
        utilizador.reiniciarTentativasFalhadas();
        if (utilizador.isBloqueado()) {
            utilizador.desbloquear();
        }
        return utilizador;
    }

    // ---------------------------------------------------------------- criança

    /**
     * Recuperação para uma criança: o Gestor do agregado define a nova palavra-passe
     * (sem código por e-mail).
     *
     * @param gestor           participação ativa com papel Gestor
     * @param crianca          participação ativa da criança, no mesmo agregado
     * @param novaPalavraPasse nova palavra-passe em texto simples
     * @return o utilizador da criança atualizado
     * @throws IllegalArgumentException se faltarem dados ou a palavra-passe não cumprir as regras
     * @throws IllegalStateException    se o gestor não for Gestor ativo do mesmo agregado ou o utilizador não for criança
     */
    public Utilizador redefinirPeloGestor(Membro gestor, Membro crianca, String novaPalavraPasse) {
        if (gestor == null || crianca == null) {
            throw new IllegalArgumentException("O gestor e a criança são obrigatórios.");
        }
        if (!gestor.isAtivo() || gestor.getPapelAgregado() == null
                || !PapelAgregado.GESTOR.equalsIgnoreCase(gestor.getPapelAgregado().getDesignacao())) {
            throw new IllegalStateException("Só o Gestor ativo do agregado pode recuperar a palavra-passe de uma criança.");
        }
        if (!crianca.isAtivo() || !mesmo(gestor.getAgregado(), crianca.getAgregado())) {
            throw new IllegalStateException("A criança tem de pertencer (ativa) ao agregado do Gestor.");
        }
        Utilizador utilizador = crianca.getUtilizador();
        if (utilizador == null || !isCrianca(utilizador)) {
            throw new IllegalStateException("Este caminho só serve para contas de criança.");
        }
        utilizador.setPalavraPasse(AuthService.criarHashPalavraPasse(novaPalavraPasse));
        utilizador.reiniciarTentativasFalhadas();
        if (utilizador.isBloqueado()) {
            utilizador.desbloquear();
        }
        return utilizador;
    }

    // ---------------------------------------------------------------- hash do código

    /**
     * Calcula o hash de um código (SHA-256 com salt aleatório). Formato: {@code sha256$salt$hash}.
     * O código em texto simples nunca é guardado.
     */
    static String gerarHashCodigo(String codigoTexto) {
        byte[] salt = new byte[TAMANHO_SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] hash = sha256(salt, codigoTexto);
        return PREFIXO_HASH + "$" + Base64.getEncoder().encodeToString(salt)
                + "$" + Base64.getEncoder().encodeToString(hash);
    }

    /**
     * Confirma se o código escrito corresponde ao hash guardado.
     */
    static boolean verificarCodigo(String codigoTexto, String hashGuardado) {
        if (codigoTexto == null || hashGuardado == null) {
            return false;
        }
        String[] partes = hashGuardado.split("\\$", -1);
        if (partes.length != 3 || !PREFIXO_HASH.equals(partes[0])) {
            return false;
        }
        try {
            byte[] salt = Base64.getDecoder().decode(partes[1]);
            byte[] esperado = Base64.getDecoder().decode(partes[2]);
            return MessageDigest.isEqual(esperado, sha256(salt, codigoTexto));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static byte[] sha256(byte[] salt, String texto) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(salt);
            return digest.digest(texto.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 não está disponível.", e);
        }
    }

    // ---------------------------------------------------------------- auxiliares

    private static String gerarCodigo() {
        int numero = RANDOM.nextInt(1_000_000);
        String texto = String.valueOf(numero);
        while (texto.length() < TAMANHO_CODIGO) {
            texto = "0" + texto;
        }
        return texto;
    }

    private static void desativarCodigosValidos(Utilizador utilizador, List<CodigoRecuperacao> codigos,
                                                LocalDateTime agora) {
        for (CodigoRecuperacao codigo : codigos) {
            if (codigo != null && mesmo(codigo.getUtilizador(), utilizador) && codigo.isValido(agora)) {
                codigo.desativar();
            }
        }
    }

    private static Utilizador procurarContaAtiva(String email, List<Utilizador> utilizadores) {
        if (email == null || email.trim().isEmpty()) {
            return null;
        }
        String procurado = email.trim().toLowerCase(Locale.ROOT);
        for (Utilizador utilizador : utilizadores) {
            if (utilizador != null && utilizador.isAtivo() && utilizador.getEmail() != null
                    && utilizador.getEmail().trim().toLowerCase(Locale.ROOT).equals(procurado)) {
                return utilizador;
            }
        }
        return null;
    }

    private static boolean isCrianca(Utilizador utilizador) {
        return utilizador.getTipoUtilizador() != null
                && TipoUtilizador.DESIGNACAO_CRIANCA.equalsIgnoreCase(utilizador.getTipoUtilizador().getDesignacao());
    }

    private static void validarListas(List<Utilizador> utilizadores, List<CodigoRecuperacao> codigos) {
        if (utilizadores == null) {
            throw new IllegalArgumentException("A lista de utilizadores é obrigatória.");
        }
        if (codigos == null) {
            throw new IllegalArgumentException("A lista de códigos de recuperação é obrigatória.");
        }
    }

    private static boolean mesmo(Object a, Object b) {
        return a == b || (a != null && a.equals(b));
    }
}
