package com.gestaofinanceira.seguranca;

import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Fonte de confiança para a identidade.
 *
 * <ul>
 *   <li><b>Contas de confiança só no arranque.</b> Recebe as contas carregadas do repositório.
 *       Não há método público para acrescentar contas depois.</li>
 *   <li><b>Autenticação real.</b> {@link #iniciarSessao} exige email e palavra-passe, verificados
 *       pelo {@link VerificadorPalavraPasse} do módulo de login. O erro é sempre genérico.</li>
 *   <li><b>Bloqueio por tentativas.</b> Após {@value #MAX_TENTATIVAS_FALHADAS} palavras-passe erradas
 *       seguidas, a conta fica bloqueada (usa o estado de {@link Utilizador}). Uma conta bloqueada
 *       nem sequer chega a verificar a palavra-passe. Só um Administrador a desbloqueia.</li>
 *   <li><b>Expiração por inatividade.</b> Cada operação renova a sessão. Após o tempo de inatividade
 *       configurado, o token deixa de ser aceite.</li>
 *   <li><b>Estado sempre atual.</b> O email é lido no momento do login, e {@link #resolver} devolve
 *       uma {@link ContaAutenticada} imutável com o estado da conta nesse instante.</li>
 * </ul>
 */
public final class RegistoSessoes {

    public static final int MAX_TENTATIVAS_FALHADAS = 5;
    public static final Duration INATIVIDADE_PREDEFINIDA = Duration.ofMinutes(30);
    private static final int BYTES_TOKEN = 32;
    /** Hash usado quando não existe conta, para o tempo de verificação ser igual. Nunca corresponde a nada. */
    private static final String HASH_SENTINELA = "hash:sentinela-sem-conta";

    private static final class SessaoAtiva {
        private final Utilizador conta;
        private Instant ultimoAcesso;

        private SessaoAtiva(Utilizador conta, Instant ultimoAcesso) {
            this.conta = conta;
            this.ultimoAcesso = ultimoAcesso;
        }
    }

    private final List<Utilizador> contas;
    private final Map<String, SessaoAtiva> sessoes = new HashMap<>();
    private final VerificadorPalavraPasse verificador;
    private final Clock relogio;
    private final Duration inatividadeMaxima;
    private final SecureRandom aleatorio = new SecureRandom();

    public RegistoSessoes(Collection<Utilizador> contasDeConfianca, VerificadorPalavraPasse verificador) {
        this(contasDeConfianca, verificador, Clock.systemUTC(), INATIVIDADE_PREDEFINIDA);
    }

    public RegistoSessoes(
            Collection<Utilizador> contasDeConfianca,
            VerificadorPalavraPasse verificador,
            Clock relogio,
            Duration inatividadeMaxima
    ) {
        Objects.requireNonNull(contasDeConfianca, "As contas de confianca sao obrigatorias.");
        this.verificador = Objects.requireNonNull(verificador, "O verificador de palavra-passe e obrigatorio.");
        this.relogio = Objects.requireNonNull(relogio, "O relogio e obrigatorio.");
        this.inatividadeMaxima = Objects.requireNonNull(inatividadeMaxima, "A duracao de inatividade e obrigatoria.");
        if (inatividadeMaxima.isNegative() || inatividadeMaxima.isZero()) {
            throw new IllegalArgumentException("A duracao de inatividade tem de ser positiva.");
        }
        this.contas = new ArrayList<>();
        for (Utilizador conta : contasDeConfianca) {
            Objects.requireNonNull(conta, "Conta nula na lista de confianca.");
            for (Utilizador existente : contas) {
                if (normalizarEmail(existente.getEmail()).equals(normalizarEmail(conta.getEmail()))) {
                    throw new IllegalArgumentException("Email de conta duplicado: " + conta.getEmail());
                }
            }
            contas.add(conta);
        }
    }

    /**
     * Abre sessão após verificar email e palavra-passe.
     *
     * @throws SecurityException com mensagem genérica se as credenciais forem inválidas, se a conta
     *                           estiver inativa ou bloqueada, ou se for a palavra-passe que bloqueia a conta
     */
    public synchronized Sessao iniciarSessao(String email, String palavraPasseClara) {
        Optional<Utilizador> contaOpt = email == null ? Optional.empty() : procurarPorEmail(email);

        // A verificação corre SEMPRE, com a conta existindo ou não, bloqueada ou não. Assim o tempo
        // de resposta não revela se o email existe nem se a conta está bloqueada.
        String hashGuardado = contaOpt.map(Utilizador::getPalavraPasse).filter(Objects::nonNull)
                .orElse(HASH_SENTINELA);
        boolean verificacao = verificador.corresponde(
                palavraPasseClara == null ? "" : palavraPasseClara, hashGuardado);

        if (contaOpt.isEmpty()) {
            throw credenciaisInvalidas();
        }
        Utilizador conta = contaOpt.get();
        if (!conta.isAtivo() || conta.isBloqueado()) {
            throw credenciaisInvalidas();
        }
        if (palavraPasseClara == null || !verificacao) {
            conta.registarTentativaFalhada();
            if (conta.getTentativasFalhadas() >= MAX_TENTATIVAS_FALHADAS) {
                conta.bloquear(LocalDateTime.now(relogio));
            }
            throw credenciaisInvalidas();
        }

        conta.reiniciarTentativasFalhadas();
        String token = gerarToken();
        sessoes.put(token, new SessaoAtiva(conta, agora()));
        return new Sessao(token);
    }

    /**
     * Estado atual da conta associada à sessão. Vazio se a sessão for nula, desconhecida,
     * terminada ou expirada por inatividade. Uma utilização válida renova a sessão.
     */
    public synchronized Optional<ContaAutenticada> resolver(Sessao sessao) {
        if (sessao == null) {
            return Optional.empty();
        }
        SessaoAtiva ativa = sessoes.get(sessao.token());
        if (ativa == null) {
            return Optional.empty();
        }
        Instant agora = agora();
        if (Duration.between(ativa.ultimoAcesso, agora).compareTo(inatividadeMaxima) > 0) {
            sessoes.remove(sessao.token());
            return Optional.empty();
        }
        ativa.ultimoAcesso = agora;
        return Optional.of(vista(ativa.conta));
    }

    public synchronized void terminarSessao(Sessao sessao) {
        if (sessao != null) {
            sessoes.remove(sessao.token());
        }
    }

    private Optional<Utilizador> procurarPorEmail(String email) {
        String chave = normalizarEmail(email);
        for (Utilizador conta : contas) {
            if (normalizarEmail(conta.getEmail()).equals(chave)) {
                return Optional.of(conta);
            }
        }
        return Optional.empty();
    }

    private static ContaAutenticada vista(Utilizador conta) {
        TipoUtilizador tipo = conta.getTipoUtilizador();
        boolean administrador = tipo != null
                && tipo.isAtivo()
                && TipoUtilizador.DESIGNACAO_ADMINISTRADOR.equalsIgnoreCase(tipo.getDesignacao());
        return new ContaAutenticada(conta.getId(), conta.getNome(), conta.getEmail(),
                conta.isAtivo(), conta.isBloqueado(), administrador);
    }

    private static SecurityException credenciaisInvalidas() {
        return new SecurityException("Credenciais invalidas.");
    }

    private static String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private Instant agora() {
        return relogio.instant();
    }

    private String gerarToken() {
        String token;
        do {
            byte[] bytes = new byte[BYTES_TOKEN];
            aleatorio.nextBytes(bytes);
            token = HexFormat.of().formatHex(bytes);
        } while (sessoes.containsKey(token));
        return token;
    }
}