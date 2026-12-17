package com.gestaofinanceira.service.gerirconvites;

import com.gestaofinanceira.service.ConviteService;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.Sessao;
import com.gestaofinanceira.service.AgregadoService;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.model.convite.EstadoConvite;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.util.List;
import java.util.Locale;

/**
 * Permissões e verificações dos convites (quem pode convidar, a quem, e quem pode responder).
 * Não muda nada: só confirma e lança erro quando algo não é permitido.
 */
public class PermissoesConvite {

    private final ConviteService conviteService;
    private final AuthService authService;
    private final AgregadoService agregadoService;

    /**
     * @param conviteService serviço responsável pelos estados e validade dos convites
     * @param authService fonte da sessão autenticada
     * @param agregadoService fonte de verdade das participações atuais
     */
    public PermissoesConvite(ConviteService conviteService, AuthService authService,
                             AgregadoService agregadoService) {
        if (conviteService == null || authService == null || agregadoService == null) {
            throw new IllegalArgumentException(
                    "Os serviços de convites, autenticação e agregados são obrigatórios.");
        }
        this.conviteService = conviteService;
        this.authService = authService;
        this.agregadoService = agregadoService;
    }

    /**
     * Confirma que quem age é o Gestor ativo de um agregado ativo (e já com id).
     *
     * @return o agregado do gestor
     * @throws IllegalArgumentException se o gestor for nulo
     * @throws IllegalStateException    se não for Gestor ativo ou o agregado não estiver ativo
     */
    public Agregado validarGestor(Membro gestor) {
        if (gestor == null) {
            throw new IllegalArgumentException("O gestor é obrigatório.");
        }
        if (gestor.getUtilizador() == null || gestor.getAgregado() == null) {
            throw new IllegalStateException("O gestor tem de estar associado a um utilizador e agregado.");
        }

        Utilizador autenticado = exigirAtorAutenticado(gestor.getUtilizador());
        Agregado agregado = gestor.getAgregado();
        if (agregado.getId() == null || !agregado.isAtivo()) {
            throw new IllegalStateException("O agregado tem de estar ativo e identificado.");
        }

        // A participação recebida como argumento não é fonte de autorização.
        // Consultamos o serviço de agregados, que valida a identidade confiável
        // e devolve apenas as participações atualmente ativas.
        List<Membro> participacoesAtivas =
                agregadoService.listarMembrosAtivos(agregado, autenticado);

        boolean gestorAtual = participacoesAtivas.stream().anyMatch(membro ->
                membro != null
                        && membro.getUtilizador() != null
                        && mesmoUtilizador(membro.getUtilizador(), autenticado)
                        && membro.getPapelAgregado() != null
                        && PapelAgregado.GESTOR.equalsIgnoreCase(
                                membro.getPapelAgregado().getDesignacao())
                        && membro.isAtivo()
                        && membro.getDataSaida() == null);

        if (!gestorAtual) {
            throw new IllegalStateException(
                    "Só o Gestor atualmente ativo e autenticado deste agregado pode gerir convites.");
        }

        return agregado;
    }
    /**
     * Confirma que o gestor pode mexer neste convite (é do agregado dele).
     *
     * @throws IllegalStateException se o convite for de outro agregado
     */
    public void validarConviteDoGestor(Membro gestor, Convite convite) {
        Agregado agregado = validarGestor(gestor);
        if (convite == null) {
            throw new IllegalArgumentException("O convite é obrigatório.");
        }
        if (convite.getAgregadoId() != agregado.getId().longValue()) {
            throw new IllegalStateException("Só o Gestor do agregado do convite o pode cancelar.");
        }
    }

    /**
     * Confirma que a pessoa ainda não está no agregado e não tem já um convite pendente.
     * Um convite pendente fora do prazo passa a Expirado e deixa de contar.
     *
     * @throws IllegalStateException se já pertencer ao agregado ou já tiver convite pendente
     */
    public void validarSemDuplicados(Agregado agregado, String email, List<Convite> convites, List<Membro> membros) {
        for (Membro membro : membros) {
            if (membro != null && mesmo(membro.getAgregado(), agregado) && membro.getDataSaida() == null
                    && membro.getUtilizador() != null
                    && email.equals(normalizarOuNull(membro.getUtilizador().getEmail()))) {
                throw new IllegalStateException("Esta pessoa já pertence ao agregado.");
            }
        }
        for (Convite convite : convites) {
            if (convite != null && convite.getAgregadoId() == agregado.getId().longValue()
                    && email.equals(convite.getEmail()) && isPendente(convite)) {
                conviteService.consultarEstado(convite); // pode passar a Expirado
                if (isPendente(convite)) {
                    throw new IllegalStateException("Já existe um convite pendente para este e-mail.");
                }
            }
        }
    }

    /**
     * Confirma que o e-mail ainda não tem conta (o SQL tem {@code UNIQUE(email)}).
     *
     * @throws IllegalStateException se já existir uma conta com esse e-mail
     */
    public void validarEmailSemConta(String email, List<Utilizador> utilizadores) {
        for (Utilizador existente : utilizadores) {
            if (existente != null && email.equals(normalizarOuNull(existente.getEmail()))) {
                throw new IllegalStateException("Já existe uma conta com este e-mail.");
            }
        }
    }

    /**
     * Confirma que quem responde é a pessoa convidada, que o tipo de conta (Adulto ou Criança)
     * é o do convite e que o convite é deste agregado.
     *
     * @throws IllegalArgumentException se faltarem dados, o convite for de outro agregado ou de outra pessoa
     * @throws IllegalStateException    se a conta do convidado não estiver ativa
     */
    public void validarResposta(Convite convite, Utilizador convidado, Agregado agregado, List<Membro> membros) {
        if (convite == null || convidado == null || agregado == null || membros == null) {
            throw new IllegalArgumentException("O convite, o convidado, o agregado e a lista de membros são obrigatórios.");
        }
        exigirAtorAutenticado(convidado);
        validarDestinatario(convite, convidado, agregado, membros);
    }

    static void validarDestinatario(Convite convite, Utilizador convidado, Agregado agregado, List<Membro> membros) {
        if (agregado.getId() == null || convite.getAgregadoId() != agregado.getId().longValue()) {
            throw new IllegalArgumentException("O convite não é deste agregado.");
        }
        if (!convite.getEmail().equals(normalizarOuNull(convidado.getEmail()))) {
            throw new IllegalArgumentException("Este convite não foi enviado para esta pessoa.");
        }
        if (!convidado.isAtivo()) {
            throw new IllegalStateException("A conta do convidado não está ativa.");
        }
        // O tipo de conta tem de ser o do convite, nos dois sentidos (Adulto ↔ Criança)
        Long tipoDaConta = convidado.getTipoUtilizador() == null ? null : convidado.getTipoUtilizador().getId();
        if (tipoDaConta == null || !tipoDaConta.equals(convite.getTipoUtilizadorId())) {
            throw new IllegalArgumentException("O tipo de conta não corresponde ao convite: um convite de Adulto "
                    + "só serve uma conta de Adulto e um de Criança só serve uma conta de Criança.");
        }
        // No convite de Criança já existe uma participação Pendente.
        // Confirmamos que continua aberta e associada à mesma conta/agregado.
        for (Membro membro : membros) {
            if (membro != null && membro.getConvite() != null
                    && (membro.getConvite() == convite
                        || (convite.getId() != null && convite.getId().equals(membro.getConvite().getId())))) {
                if (membro.getUtilizador() == null
                        || !mesmoUtilizador(membro.getUtilizador(), convidado)
                        || membro.getAgregado() == null
                        || membro.getAgregado().getId() == null
                        || !membro.getAgregado().getId().equals(agregado.getId())
                        || membro.getDataSaida() != null
                        || membro.getEstadoParticipacao() == null
                        || !com.gestaofinanceira.model.membro.EstadoParticipacao.DESIGNACAO_PENDENTE
                                .equalsIgnoreCase(membro.getEstadoParticipacao().getDesignacao())) {
                    throw new IllegalStateException(
                            "A participação associada ao convite já não está pendente ou não corresponde ao convidado.");
                }
            }
        }
    }

    private Utilizador exigirAtorAutenticado(Utilizador utilizadorRecebido) {
        Sessao sessao = authService.obterSessaoAtiva()
                .orElseThrow(() -> new IllegalStateException("É necessária uma sessão autenticada ativa."));
        Utilizador autenticado = sessao.getUtilizador();
        if (autenticado == null || !autenticado.isAtivo() || autenticado.isBloqueado()) {
            throw new IllegalStateException("A conta autenticada não está ativa ou encontra-se bloqueada.");
        }
        if (utilizadorRecebido != autenticado) {
            throw new IllegalStateException("A operação só pode ser realizada pelo utilizador da sessão ativa.");
        }
        return autenticado;
    }

    private static boolean mesmoUtilizador(Utilizador a, Utilizador b) {
        if (a == b) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        if (a.getId() != null && b.getId() != null) {
            return a.getId().equals(b.getId());
        }
        return normalizarOuNull(a.getEmail()) != null
                && normalizarOuNull(a.getEmail()).equals(normalizarOuNull(b.getEmail()));
    }

    /**
     * Limpa o e-mail (sem espaços, minúsculas).
     *
     * @throws IllegalArgumentException se for nulo ou vazio
     */
    public static String normalizar(String email) {
        String limpo = normalizarOuNull(email);
        if (limpo == null) {
            throw new IllegalArgumentException("O e-mail do convidado é obrigatório.");
        }
        return limpo;
    }

    /** @return {@code true} se o convite ainda estiver Pendente */
    public static boolean isPendente(Convite convite) {
        return EstadoConvite.PENDENTE.equals(convite.getEstado().getDesignacao());
    }

    private static String normalizarOuNull(String email) {
        if (email == null || email.trim().isEmpty()) {
            return null;
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean mesmo(Object a, Object b) {
        return a == b || (a != null && a.equals(b));
    }
}
