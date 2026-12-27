package com.gestaofinanceira.service.recuperarpassword;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.agregado.AgregadoDaoImpl;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.utilizador.CodigoRecuperacaoDaoImpl;
import com.gestaofinanceira.dao.utilizador.UtilizadorDaoImpl;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.notificacao.TemplateNotificacao;
import com.gestaofinanceira.model.utilizador.CodigoRecuperacao;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.CatalogoNotificacoes;
import com.gestaofinanceira.service.NotificacaoService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Recuperar palavra-passe (PK1 · UC05 · RF-AUT-03).
 * <p>
 * Fluxo:
 * <ol>
 *   <li>{@link #pedirRecuperacao}: gera um código de 6 dígitos, guarda só o HASH em
 *       {@link CodigoRecuperacao} (tabela {@code codigo_recuperacao}) e envia o código por e-mail;</li>
 *   <li>{@link #validarCodigo}: confirma que o código é do utilizador, está ativo, não foi usado e não expirou.
 *       Ao fim de {@link #MAX_TENTATIVAS_CODIGO} tentativas erradas o código fica desativado e é preciso
 *       pedir outro;</li>
 *   <li>{@link #redefinirPalavraPasse}: marca o código como usado e guarda o hash da nova palavra-passe.</li>
 * </ol>
 * No caso de uma criança, a recuperação é feita pelo Gestor do agregado
 * ({@link #redefinirPeloGestor}).
 * <p>
 * Os códigos são guardados através de um {@link ArmazenamentoCodigos} (contrato explícito).
 * Os percursos JDBC usam o DAO da aplicação, com o mesmo gerador e verificador HMAC.
 */
public class RecuperacaoPasswordService {

    /** Validade do código, em minutos (o relatório não indica valor; proposta a confirmar com o grupo). */
    public static final int VALIDADE_MINUTOS_PADRAO = 15;
    /** Número de dígitos do código enviado por e-mail. */
    public static final int TAMANHO_CODIGO = 6;
    /** Tentativas erradas permitidas por código; à 5.ª o código é desativado (como o limite do perfil no D01). */
    public static final int MAX_TENTATIVAS_CODIGO = 5;
    /** Marcadores que o template de e-mail pode usar. */
    public static final String MARCADOR_NOME = "nome";
    public static final String MARCADOR_CODIGO = "codigo";
    public static final String MARCADOR_MINUTOS = "minutos";

    private static final String PREFIXO_HASH = "hmac-sha256";
    private static final String PROPRIEDADE_SEGREDO_HMAC = "recuperacao.otp.hmac.secret";
    private static final String VARIAVEL_SEGREDO_HMAC = "RECUPERACAO_OTP_HMAC_SECRET";
    private static final String CONTEXTO_HMAC = "gestao-financeira:recuperacao-password:v1:";
    private static final int TAMANHO_MINIMO_SEGREDO_BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final NotificacaoService notificacaoService;
    private final TemplateNotificacao templateRecuperacao;
    private final ArmazenamentoCodigos armazenamento;
    private final int validadeMinutos;
    private final Clock relogio;
    private final SecretKeySpec chaveHmac;

    /**
     * Construtor com validade padrão (15 minutos) e relógio do sistema.
     */
    public RecuperacaoPasswordService(NotificacaoService notificacaoService,
                                      TemplateNotificacao templateRecuperacao,
                                      ArmazenamentoCodigos armazenamento) {
        this(notificacaoService, templateRecuperacao, armazenamento, VALIDADE_MINUTOS_PADRAO,
                Clock.systemDefaultZone(), obterSegredoHmacConfigurado());
    }

    /**
     * Construtor completo.
     *
     * @param notificacaoService  serviço que envia o e-mail
     * @param templateRecuperacao template do e-mail; o conteúdo tem de ter o marcador {@code {codigo}}
     * @param armazenamento       onde ficam os códigos (ver {@link ArmazenamentoCodigos})
     * @param validadeMinutos     minutos até o código expirar (maior que zero)
     * @param relogio             relógio (útil para testes)
     */
    public RecuperacaoPasswordService(NotificacaoService notificacaoService,
                                      TemplateNotificacao templateRecuperacao,
                                      ArmazenamentoCodigos armazenamento,
                                      int validadeMinutos, Clock relogio) {
        this(notificacaoService, templateRecuperacao, armazenamento, validadeMinutos, relogio,
                obterSegredoHmacConfigurado());
    }

    /** Construtor com segredo HMAC fornecido por configuração externa, nunca pela BD. */
    public RecuperacaoPasswordService(NotificacaoService notificacaoService,
                                      TemplateNotificacao templateRecuperacao,
                                      ArmazenamentoCodigos armazenamento,
                                      int validadeMinutos, Clock relogio, String segredoHmac) {
        this(notificacaoService, templateRecuperacao, armazenamento, validadeMinutos, relogio, criarChaveHmac(segredoHmac), false);
    }

    private RecuperacaoPasswordService(NotificacaoService notificacaoService, TemplateNotificacao templateRecuperacao,
                                       ArmazenamentoCodigos armazenamento, int validadeMinutos, Clock relogio,
                                       SecretKeySpec chaveHmac, boolean persistente) {
        if (notificacaoService == null) {
            throw new IllegalArgumentException("O serviço de notificações é obrigatório.");
        }
        validarTemplateRecuperacao(templateRecuperacao);
        if (!persistente && armazenamento == null) {
            throw new IllegalArgumentException("O armazenamento dos códigos é obrigatório.");
        }
        if (validadeMinutos <= 0) {
            throw new IllegalArgumentException("A validade do código tem de ser maior que zero.");
        }
        if (relogio == null) {
            throw new IllegalArgumentException("O relógio é obrigatório.");
        }
        this.chaveHmac = chaveHmac;
        this.notificacaoService = notificacaoService;
        this.templateRecuperacao = templateRecuperacao;
        this.armazenamento = armazenamento;
        this.validadeMinutos = validadeMinutos;
        this.relogio = relogio;
    }

    public static RecuperacaoPasswordService paraMySql() {
        SecretKeySpec chave;
        try {
            chave = criarChaveHmac(obterSegredoHmacConfigurado());
        } catch (IllegalArgumentException erro) {
            throw new IllegalStateException("A chave de recuperação deste computador é inválida. Contacta o administrador.");
        }
        NotificacaoService notificacoes;
        try {
            notificacoes = NotificacaoService.paraSmtp();
        } catch (IllegalArgumentException | IllegalStateException erro) {
            throw new IllegalStateException("O envio de e-mail não está configurado corretamente. Verifica as definições SMTP.");
        }
        TemplateNotificacao template;
        try {
            template = DatabaseConnection.inTransaction(RecuperacaoPasswordService::carregarTemplateGuardado);
        } catch (IllegalArgumentException | IllegalStateException erro) {
            throw new IllegalStateException("O modelo do e-mail de recuperação está indisponível. Contacta o administrador.");
        }
        return new RecuperacaoPasswordService(notificacoes, template,
                null, VALIDADE_MINUTOS_PADRAO, Clock.systemDefaultZone(), chave, true);
    }

    /** Resolve o template ativo de recuperação e confirma que ele inclui o código. */
    public static TemplateNotificacao carregarTemplateGuardado() {
        TemplateNotificacao template = new CatalogoNotificacoes().exigirTemplateUnico(CatalogoNotificacoes.TIPO_RECUPERACAO);
        validarTemplateRecuperacao(template);
        return template;
    }

    private static void validarTemplateRecuperacao(TemplateNotificacao template) {
        if (template == null || !template.isAtivo() || template.getConteudo() == null
                || !template.getConteudo().contains("{" + MARCADOR_CODIGO + "}")) {
            throw new IllegalArgumentException("O template de recuperação tem de estar ativo e conter o marcador {codigo}.");
        }
    }

    /** Guarda o pedido e confirma-o depois de o serviço de notificações aceitar o envio. */
    public CodigoRecuperacao pedirRecuperacaoPersistida(String email) {
        return DatabaseConnection.inTransaction(() -> {
            Utilizador conta = bloquearContaParaRecuperacao(email);
            if (conta == null) {
                throw new IllegalArgumentException("Esta conta não existe.");
            }
            if (!permiteRecuperacaoPorEmail(conta)) {
                throw new IllegalStateException("Esta conta não permite recuperar a palavra-passe por e-mail.");
            }
            Pedido pedido = prepararPedido(conta);
            CodigoRecuperacaoDaoImpl dao = new CodigoRecuperacaoDaoImpl();
            CodigoRecuperacao codigo = dao.inserir(pedido.codigo());
            if (codigo.getId() == null) {
                throw new DaoException("Não foi possível guardar o pedido de recuperação.");
            }
            notificacaoService.enviarEmail(conta.getEmail(), templateRecuperacao, pedido.marcadores());
            dao.desativarOutrosPedidos(conta.getId(), codigo.getId());
            return codigo;
        });
    }

    public CodigoRecuperacao validarCodigoPersistido(String email, String codigoTexto) {
        return DatabaseConnection.inTransaction(() ->
                validarCodigoGuardado(bloquearContaParaRecuperacao(email), codigoTexto, new CodigoRecuperacaoDaoImpl()));
    }

    /** Consome o código e grava o novo hash juntos. Uma tentativa incorreta é confirmada antes do erro. */
    public Utilizador redefinirPalavraPassePersistida(String email, String codigoTexto, String novaPalavraPasse,
                                                     String confirmacao) {
        Utilizador atualizado = DatabaseConnection.inTransaction(() -> {
            Utilizador conta = bloquearContaParaRecuperacao(email);
            CodigoRecuperacaoDaoImpl codigos = new CodigoRecuperacaoDaoImpl();
            CodigoRecuperacao codigo = validarCodigoGuardado(conta, codigoTexto, codigos);
            if (codigo == null) {
                return null;
            }
            String hash = validarNovaPalavraPasse(novaPalavraPasse, confirmacao);
            codigo.marcarComoUsado(LocalDateTime.now(relogio));
            if (!codigos.atualizar(codigo)) {
                throw new DaoException("Não foi possível consumir o código de recuperação.");
            }
            codigos.desativarOutrosPedidos(conta.getId(), codigo.getId());

            UtilizadorDaoImpl utilizadores = new UtilizadorDaoImpl();
            if (!utilizadores.redefinirPalavraPasse(conta.getId(), hash)) {
                throw new DaoException("Não foi possível gravar a nova palavra-passe.");
            }
            return utilizadores.procurarPorId(conta.getId()).orElseThrow();
        });
        if (atualizado == null) {
            throw new IllegalArgumentException("O código é inválido ou já expirou. Peça um novo código.");
        }
        return atualizado;
    }

    private Utilizador bloquearContaParaRecuperacao(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        UtilizadorDaoImpl dao = new UtilizadorDaoImpl();
        String endereco = email.trim().toLowerCase(Locale.ROOT);
        // Bloqueia a conta antes de ler o conjunto de códigos, também entre instâncias da aplicação.
        Optional<Long> id = dao.bloquearPorEmail(endereco);
        return id.flatMap(dao::procurarPorId)
                .filter(conta -> endereco.equalsIgnoreCase(conta.getEmail())).orElse(null);
    }

    private static boolean permiteRecuperacaoPorEmail(Utilizador conta) {
        return conta != null && conta.isAtivo() && conta.getTipoUtilizador().isAtivo() && !isCrianca(conta);
    }

    private CodigoRecuperacao validarCodigoGuardado(Utilizador conta, String texto, CodigoRecuperacaoDaoImpl dao) {
        if (!permiteRecuperacaoPorEmail(conta)) {
            return null;
        }
        LocalDateTime agora = LocalDateTime.now(relogio);
        List<CodigoRecuperacao> candidatos = new ArrayList<>();
        for (CodigoRecuperacao codigo : dao.listarPorUtilizador(conta.getId())) {
            if (codigo.isValido(agora)) candidatos.add(codigo);
        }
        String limpo = texto == null ? "" : texto.trim();
        for (CodigoRecuperacao codigo : candidatos) {
            if (verificarCodigo(limpo, codigo.getCodigo())) {
                return codigo;
            }
        }
        for (CodigoRecuperacao codigo : candidatos) {
            if (!dao.registarTentativaFalhada(codigo.getId(), MAX_TENTATIVAS_CODIGO)) {
                throw new IllegalStateException("O código deixou de estar disponível.");
            }
        }
        return null;
    }

    private record Pedido(CodigoRecuperacao codigo, Map<String, String> marcadores) {
    }

    private Pedido prepararPedido(Utilizador conta) {
        String texto = gerarCodigo();
        CodigoRecuperacao codigo = new CodigoRecuperacao(conta, gerarHashCodigo(texto),
                LocalDateTime.now(relogio).plusMinutes(validadeMinutos));
        Map<String, String> valores = new LinkedHashMap<>();
        valores.put(MARCADOR_NOME, conta.getNome());
        valores.put(MARCADOR_CODIGO, texto);
        valores.put(MARCADOR_MINUTOS, String.valueOf(validadeMinutos));
        return new Pedido(codigo, valores);
    }

    private static String validarNovaPalavraPasse(String novaPalavraPasse, String confirmacao) {
        if (novaPalavraPasse == null || !novaPalavraPasse.equals(confirmacao)) {
            throw new IllegalArgumentException("A nova palavra-passe e a confirmação não coincidem.");
        }
        return AuthService.criarHashPalavraPasse(novaPalavraPasse);
    }

    // ---------------------------------------------------------------- passo 1

    /**
     * Passo 1: o Visitante indica o e-mail e pede a recuperação (pedir outra vez = reenviar).
     * <p>
     * Nesta variante em memória, devolve {@code null} e não envia nada se a conta não existir,
     * estiver inativa ou for de uma criança. O formulário usa {@link #pedirRecuperacaoPersistida(String)}
     * para distinguir uma conta inexistente de uma conta sem recuperação por e-mail.
     * Os códigos anteriores ainda válidos do mesmo utilizador são desativados: só o último serve.
     * <p>
     * <b>Tudo ou nada</b>, por esta ordem:
     * <ol>
     *   <li>guarda o código novo ({@link ArmazenamentoCodigos#guardarPedido}). Se falhar, não envia nada;</li>
     *   <li>envia o e-mail. Se falhar, anula o pedido ({@link ArmazenamentoCodigos#anularPedido}):
     *       o código novo desaparece e os anteriores, que ainda não foram mexidos, continuam a valer;</li>
     *   <li>só com o e-mail enviado desativa os anteriores ({@link ArmazenamentoCodigos#confirmarPedido}).</li>
     * </ol>
     * Assim nunca fica um e-mail enviado com um código que não está guardado, nem um código
     * guardado que ninguém recebeu.
     *
     * @param email        e-mail indicado
     * @param utilizadores contas carregadas
     * @return o novo código (só com o hash) ou {@code null} se não houver nada a enviar
     * @throws IllegalStateException se não for possível guardar o pedido (nada foi enviado)
     */
    public CodigoRecuperacao pedirRecuperacao(String email, List<Utilizador> utilizadores) {
        validarUtilizadores(utilizadores);
        Utilizador utilizador = procurarContaAtiva(email, utilizadores);
        if (utilizador == null || isCrianca(utilizador)) {
            return null;
        }

        Pedido pedido = prepararPedido(utilizador);
        CodigoRecuperacao codigo = pedido.codigo();
        List<CodigoRecuperacao> anteriores = codigosValidos(utilizador, LocalDateTime.now(relogio));

        // 2) Guardar. Se falhar, nada foi enviado nem alterado.
        try {
            armazenamento.guardarPedido(codigo);
        } catch (RuntimeException e) {
            throw new IllegalStateException("Não foi possível guardar o pedido de recuperação. Tente novamente.", e);
        }

        // 3) Enviar. Se falhar, desfaz o passo 2 (os anteriores ainda não foram mexidos).
        try {
            notificacaoService.enviarEmail(utilizador.getEmail(), templateRecuperacao, pedido.marcadores());
        } catch (RuntimeException e) {
            armazenamento.anularPedido(codigo);
            throw e;
        }

        // 4) E-mail enviado: só o código novo passa a servir.
        armazenamento.confirmarPedido(codigo, anteriores);
        return codigo;
    }

    // ---------------------------------------------------------------- passo 2

    /**
     * Passo 2: verifica o código escrito pelo utilizador.
     * <p>
     * Cada código errado conta como uma tentativa falhada do pedido em curso. À
     * {@value #MAX_TENTATIVAS_CODIGO}.ª tentativa errada o código é desativado: mesmo que a seguir
     * se escreva o código certo, já não serve. Para continuar, o utilizador pede um código novo.
     *
     * @return o código válido correspondente, ou {@code null} se for errado, usado, inativo, expirado
     *         ou bloqueado por excesso de tentativas
     */
    public CodigoRecuperacao validarCodigo(String email, String codigoTexto, List<Utilizador> utilizadores) {
        validarUtilizadores(utilizadores);
        Utilizador utilizador = procurarContaAtiva(email, utilizadores);
        if (utilizador == null) {
            return null;
        }
        LocalDateTime agora = LocalDateTime.now(relogio);
        List<CodigoRecuperacao> validos = codigosValidos(utilizador, agora);
        String limpo = codigoTexto == null ? "" : codigoTexto.trim();
        for (CodigoRecuperacao codigo : validos) {
            if (verificarCodigo(limpo, codigo.getCodigo())) {
                return codigo;
            }
        }
        // Errado: conta a tentativa em cada código ainda válido deste utilizador
        for (CodigoRecuperacao codigo : validos) {
            if (armazenamento.registarTentativaFalhada(codigo) >= MAX_TENTATIVAS_CODIGO) {
                codigo.desativar();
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
                                            String confirmacao, List<Utilizador> utilizadores) {
        CodigoRecuperacao codigo = validarCodigo(email, codigoTexto, utilizadores);
        if (codigo == null) {
            throw new IllegalArgumentException("O código é inválido ou já expirou. Peça um novo código.");
        }
        String hash = validarNovaPalavraPasse(novaPalavraPasse, confirmacao);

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
        Utilizador utilizador = validarRecuperacaoPeloGestor(gestor, crianca);
        utilizador.setPalavraPasse(AuthService.criarHashPalavraPasse(novaPalavraPasse));
        utilizador.reiniciarTentativasFalhadas();
        if (utilizador.isBloqueado()) {
            utilizador.desbloquear();
        }
        return utilizador;
    }

    /** Confirma a autorização atual do gestor e grava o novo hash da criança. */
    public static Utilizador redefinirPeloGestorPersistido(AuthService autenticacao, Long agregadoId, Long criancaId,
                                                     String novaPalavraPasse) {
        Long gestorId = autenticacao.obterSessaoAtiva()
                .orElseThrow(() -> new SecurityException("Inicia sessão como gestor do agregado."))
                .getUtilizador().getId();
        if (gestorId == null || agregadoId == null || criancaId == null) {
            throw new IllegalArgumentException("São necessários o gestor, o agregado e a criança guardados.");
        }
        return DatabaseConnection.inTransaction(() -> {
            new AgregadoDaoImpl().procurarParaAlterar(agregadoId)
                    .filter(com.gestaofinanceira.model.agregado.Agregado::isAtivo)
                    .orElseThrow(() -> new IllegalArgumentException("O agregado está indisponível."));

            UtilizadorDaoImpl contas = new UtilizadorDaoImpl();
            long primeiro = Math.min(gestorId, criancaId);
            long segundo = Math.max(gestorId, criancaId);
            if (!contas.bloquearParaAlterar(primeiro) || (segundo != primeiro && !contas.bloquearParaAlterar(segundo))) {
                throw new SecurityException("O gestor ou a criança estão indisponíveis.");
            }

            MembroDaoImpl membros = new MembroDaoImpl();
            Membro gestor = membros.procurarAtivoPorUtilizadorEAgregado(gestorId, agregadoId)
                    .orElseThrow(() -> new SecurityException("Só o gestor ativo pode redefinir esta palavra-passe."));
            Utilizador contaGestor = gestor.getUtilizador();
            if (!contaGestor.podeManterSessao()
                    || !TipoUtilizador.DESIGNACAO_ADULTO.equalsIgnoreCase(contaGestor.getTipoUtilizador().getDesignacao())
                    || !PapelAgregado.GESTOR.equalsIgnoreCase(gestor.getPapelAgregado().getDesignacao())) {
                throw new SecurityException("Só o gestor adulto ativo pode redefinir esta palavra-passe.");
            }
            Membro crianca = membros.procurarAtivoPorUtilizadorEAgregado(criancaId, agregadoId)
                    .orElseThrow(() -> new IllegalArgumentException("A criança não tem participação ativa no agregado."));
            Utilizador conta = validarRecuperacaoPeloGestor(gestor, crianca);
            if (!conta.isAtivo() || !conta.getTipoUtilizador().isAtivo()
                    || !PapelAgregado.CRIANCA.equalsIgnoreCase(crianca.getPapelAgregado().getDesignacao())) {
                throw new IllegalStateException("A conta de criança está indisponível.");
            }

            String hash = AuthService.criarHashPalavraPasse(novaPalavraPasse);
            if (!contas.redefinirPalavraPasse(conta.getId(), hash)) {
                throw new DaoException("Não foi possível gravar a nova palavra-passe da criança.");
            }
            return contas.procurarPorId(conta.getId()).orElseThrow();
        });
    }

    private static Utilizador validarRecuperacaoPeloGestor(Membro gestor, Membro crianca) {
        if (gestor == null || crianca == null) {
            throw new IllegalArgumentException("O gestor e a criança são obrigatórios.");
        }
        Utilizador contaGestor = gestor.getUtilizador();
        if (contaGestor == null || !contaGestor.isAtivo() || contaGestor.isBloqueado()) {
            throw new IllegalStateException(
                    "A conta do Gestor tem de estar ativa e não pode estar bloqueada.");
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
        return utilizador;
    }

    // ---------------------------------------------------------------- hash do código

    /**
     * Calcula um verificador HMAC-SHA-256 do código.
     * Formato: {@code hmac-sha256$<digest-base64>}. Sem o segredo externo à BD,
     * a leitura da tabela não permite testar offline o espaço de um milhão de códigos.
     */
    private String gerarHashCodigo(String codigoTexto) {
        return PREFIXO_HASH + "$" + Base64.getEncoder().encodeToString(calcularHmac(codigoTexto));
    }

    /** Confirma o código com comparação em tempo constante. */
    private boolean verificarCodigo(String codigoTexto, String hashGuardado) {
        if (codigoTexto == null || !formatoHashSeguroValido(hashGuardado)) {
            return false;
        }
        try {
            byte[] esperado = Base64.getDecoder().decode(hashGuardado.substring(PREFIXO_HASH.length() + 1));
            return MessageDigest.isEqual(esperado, calcularHmac(codigoTexto));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Validação estrutural do valor persistido: exige HMAC-SHA-256 com digest de 256 bits.
     * O digest não permite verificar candidatos sem o segredo externo.
     */
    static boolean formatoHashSeguroValido(String hashGuardado) {
        if (hashGuardado == null) return false;
        String prefixo = PREFIXO_HASH + "$";
        if (!hashGuardado.startsWith(prefixo)) return false;
        try {
            return Base64.getDecoder().decode(hashGuardado.substring(prefixo.length())).length == 32;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private byte[] calcularHmac(String codigoTexto) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(chaveHmac);
            mac.update(CONTEXTO_HMAC.getBytes(StandardCharsets.UTF_8));
            return mac.doFinal(codigoTexto.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("Não foi possível calcular o verificador HMAC do código.", e);
        }
    }

    /** Usa a validação do serviço sem criar pedidos nem devolver o segredo. */
    public static boolean temSegredoConfigurado() {
        try {
            criarChaveHmac(obterSegredoHmacConfigurado());
            return true;
        } catch (IllegalStateException | IllegalArgumentException erro) {
            return false;
        }
    }

    private static String obterSegredoHmacConfigurado() {
        return lerConfiguracaoChave(System.getProperties(), System.getenv());
    }

    static String lerConfiguracaoChave(Properties sistema, Map<String, String> ambiente) {
        String segredo = sistema.getProperty(PROPRIEDADE_SEGREDO_HMAC);
        if (segredo == null || segredo.isBlank()) segredo = ambiente.get(VARIAVEL_SEGREDO_HMAC);
        if (segredo != null && !segredo.isBlank()) return segredo;

        // O IDE e os lançadores usam a mesma chave privada, fora do projeto.
        Path ficheiro = ficheiroDaChave(sistema.getProperty("os.name"), Path.of(sistema.getProperty("user.home")),
                ambiente.get("APPDATA"));
        try {
            if (Files.isRegularFile(ficheiro)) {
                String local = Files.readString(ficheiro, StandardCharsets.UTF_8).strip();
                if (!local.isEmpty()) return local;
            }
        } catch (IOException | SecurityException erro) {
            throw new IllegalStateException("Não foi possível ler a chave de recuperação neste computador.");
        }
        throw new IllegalStateException("Falta configurar a chave de recuperação neste computador. Contacta o administrador.");
    }

    private static Path ficheiroDaChave(String sistema, Path casa, String appData) {
        String nome = sistema.toLowerCase(Locale.ROOT);
        Path pasta;
        if (nome.startsWith("mac")) {
            pasta = casa.resolve("Library/Application Support");
        } else if (nome.startsWith("windows")) {
            pasta = appData == null || appData.isBlank() ? casa.resolve("AppData/Roaming") : Path.of(appData);
        } else {
            pasta = casa.resolve(".config");
        }
        return pasta.resolve("PDA/recuperacao.key");
    }

    private static SecretKeySpec criarChaveHmac(String segredo) {
        if (segredo == null || segredo.isBlank()) {
            throw new IllegalArgumentException("O segredo OTP HMAC é obrigatório.");
        }
        final byte[] chave;
        try {
            chave = Base64.getDecoder().decode(segredo.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "O segredo OTP HMAC tem de ser uma chave aleatória codificada em Base64.", e);
        }
        if (chave.length < TAMANHO_MINIMO_SEGREDO_BYTES) {
            throw new IllegalArgumentException(
                    "O segredo OTP HMAC tem de representar pelo menos 32 bytes aleatórios.");
        }
        return new SecretKeySpec(chave, "HmacSHA256");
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

    /** Códigos ativos, não usados e não expirados deste utilizador (normalmente só um). */
    private List<CodigoRecuperacao> codigosValidos(Utilizador utilizador, LocalDateTime agora) {
        List<CodigoRecuperacao> validos = new ArrayList<>();
        for (CodigoRecuperacao codigo : armazenamento.listar()) {
            if (codigo != null && mesmo(codigo.getUtilizador(), utilizador) && codigo.isValido(agora)) {
                validos.add(codigo);
            }
        }
        return validos;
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

    private void validarUtilizadores(List<Utilizador> utilizadores) {
        if (armazenamento == null) {
            throw new IllegalStateException("Usa os métodos de recuperação persistida com o MySQL.");
        }
        if (utilizadores == null) {
            throw new IllegalArgumentException("A lista de utilizadores é obrigatória.");
        }
    }

    private static boolean mesmo(Object a, Object b) {
        return a == b || (a != null && a.equals(b));
    }
}
