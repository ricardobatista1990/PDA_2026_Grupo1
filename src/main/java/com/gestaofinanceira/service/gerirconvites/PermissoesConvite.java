package com.gestaofinanceira.service.gerirconvites;

import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.model.convite.EstadoConvite;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.propostaorcamento.EstadoProposta;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.AgregadoService;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.ConviteService;
import com.gestaofinanceira.service.Sessao;

import java.util.List;
import java.util.Locale;

/**
 * Confirma quem pode convidar e responder. A verificação de duplicados também
 * atualiza os convites pendentes que tenham ultrapassado o prazo.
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

        // Confirmamos o papel atual na lista do serviço, mesmo que o formulário indique Gestor.
        List<Membro> participacoesAtivas = agregadoService.listarMembrosAtivos(agregado, autenticado);
        for (Membro membro : participacoesAtivas) {
            if (eGestorAtivo(membro, autenticado)) {
                return agregado;
            }
        }
        throw new IllegalStateException(
                "Só o Gestor atualmente ativo e autenticado deste agregado pode gerir convites.");
    }

    private boolean eGestorAtivo(Membro membro, Utilizador autenticado) {
        if (membro == null || membro.getUtilizador() == null) {
            return false;
        }
        if (!mesmoUtilizador(membro.getUtilizador(), autenticado) || membro.getPapelAgregado() == null) {
            return false;
        }
        String papel = membro.getPapelAgregado().getDesignacao();
        return PapelAgregado.GESTOR.equalsIgnoreCase(papel) && membro.isAtivo() && membro.getDataSaida() == null;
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
            if (membro == null || !mesmo(membro.getAgregado(), agregado) || membro.getDataSaida() != null) {
                continue;
            }
            // Quem recusou a proposta nunca entrou, por isso a recusa fica sem data de saída.
            EstadoParticipacao estado = membro.getEstadoParticipacao();
            if (estado != null
                    && EstadoProposta.REJEITADA.getEstadoParticipacao().equalsIgnoreCase(estado.getDesignacao())) {
                continue;
            }
            Utilizador utilizador = membro.getUtilizador();
            if (utilizador != null && email.equals(normalizarOuNull(utilizador.getEmail()))) {
                throw new IllegalStateException("Esta pessoa já pertence ao agregado.");
            }
        }
        for (Convite convite : convites) {
            if (convite == null || convite.getAgregadoId() != agregado.getId().longValue()) {
                continue;
            }
            if (!email.equals(convite.getEmail()) || !isPendente(convite)) {
                continue;
            }
            conviteService.consultarEstado(convite);
            if (isPendente(convite)) {
                throw new IllegalStateException("Já existe um convite pendente para este e-mail.");
            }
        }
    }

    /** Um novo convite de criança cria uma conta. Reenviar usa a conta já criada. */
    void validarEmailParaCrianca(Utilizador conta) {
        if (conta == null) return;

        TipoUtilizador tipo = conta.getTipoUtilizador();
        if (tipo != null && TipoUtilizador.DESIGNACAO_ADULTO.equalsIgnoreCase(tipo.getDesignacao())) {
            throw new IllegalStateException("Este e-mail já pertence a uma conta de adulto. Usa outro e-mail.");
        }
        if (tipo != null && TipoUtilizador.DESIGNACAO_CRIANCA.equalsIgnoreCase(tipo.getDesignacao())) {
            throw new IllegalStateException("Este e-mail já pertence a uma conta de criança. Usa outro e-mail.");
        }
        throw new IllegalStateException("Já existe uma conta com este e-mail. Usa outro e-mail.");
    }

    /**
     * Confirma que o e-mail ainda não tem conta (o SQL tem {@code UNIQUE(email)}).
     *
     * @throws IllegalStateException se já existir uma conta com esse e-mail
     */
    public void validarEmailSemConta(String email, List<Utilizador> utilizadores) {
        for (Utilizador existente : utilizadores) {
            if (existente != null && email.equals(normalizarOuNull(existente.getEmail()))) {
                validarEmailParaCrianca(existente);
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
            if (!associadoAoConvite(membro, convite)) {
                continue;
            }
            if (!participacaoPendenteDoConvidado(membro, convidado, agregado)) {
                throw new IllegalStateException(
                        "A participação associada ao convite já não está pendente ou não corresponde ao convidado.");
            }
        }
    }

    private static boolean associadoAoConvite(Membro membro, Convite convite) {
        if (membro == null || membro.getConvite() == null) {
            return false;
        }
        Convite associado = membro.getConvite();
        return associado == convite || (convite.getId() != null && convite.getId().equals(associado.getId()));
    }

    private static boolean participacaoPendenteDoConvidado(Membro membro, Utilizador convidado, Agregado agregado) {
        if (membro.getUtilizador() == null || !mesmoUtilizador(membro.getUtilizador(), convidado)) {
            return false;
        }
        Agregado agregadoDoMembro = membro.getAgregado();
        if (agregadoDoMembro == null || agregadoDoMembro.getId() == null
                || !agregadoDoMembro.getId().equals(agregado.getId())) {
            return false;
        }
        if (membro.getDataSaida() != null || membro.getEstadoParticipacao() == null) {
            return false;
        }
        String estado = membro.getEstadoParticipacao().getDesignacao();
        return EstadoParticipacao.DESIGNACAO_PENDENTE.equalsIgnoreCase(estado);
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

    private static boolean mesmoUtilizador(Utilizador primeiro, Utilizador segundo) {
        if (primeiro == segundo) {
            return true;
        }
        if (primeiro == null || segundo == null) {
            return false;
        }
        if (primeiro.getId() != null && segundo.getId() != null) {
            return primeiro.getId().equals(segundo.getId());
        }
        String emailDoPrimeiro = normalizarOuNull(primeiro.getEmail());
        return emailDoPrimeiro != null && emailDoPrimeiro.equals(normalizarOuNull(segundo.getEmail()));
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

    private static boolean mesmo(Object primeiro, Object segundo) {
        return primeiro == segundo || (primeiro != null && primeiro.equals(segundo));
    }
}
