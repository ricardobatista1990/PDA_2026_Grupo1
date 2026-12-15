package com.gestaofinanceira.service.gerirConvites;

import com.gestaofinanceira.service.ConviteService;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.notificacao.TemplateNotificacao;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Gerir convites do agregado (PK6 · UC43 Convidar membro · UC44 Responder ao convite).
 * <p>
 * Esta classe só tem os passos dos casos de uso. O resto está dividido assim:
 * <ul>
 *   <li>{@link PermissoesConvite}: quem pode convidar, a quem, e quem pode responder;</li>
 *   <li>{@link ConviteService}: estados do convite e expiração (já existia);</li>
 *   <li>{@link EmailConvite}: envio do e-mail (usa o contrato {@link EmailConvite.EnvioEmail});</li>
 *   <li>{@link CatalogoConvites}: valores das tabelas de catálogo.</li>
 * </ul>
 * Regras (relatório RF-AGR-02, RF-AGR-03, RF-CRI-01 e SQL M05):
 * <ul>
 *   <li>Criança: o Gestor cria logo a conta e o membro <b>Pendente</b> (ligado ao convite).
 *       Se aceitar fica <b>Ativa</b>; se recusar, a conta é eliminada (lógico: {@code ativo = false}).</li>
 *   <li>Adulto: ao aceitar, é criado o membro <b>Pendente</b> (ligado ao convite), que depois
 *       responde à proposta de orçamento (UC09 a UC11).</li>
 *   <li>Cada convite dá origem, no máximo, a um membro ({@code UNIQUE(convite_id)}).</li>
 * </ul>
 * <b>Contrato de armazenamento</b> (sem JDBC/MySQL nesta fase):
 * <ul>
 *   <li>as listas recebidas ({@code convites}, {@code membros}, {@code utilizadores}) são o
 *       armazenamento: o serviço acrescenta-lhes o que cria. Quando existir o DAO, cada operação
 *       corresponde a uma transação;</li>
 *   <li>cada operação é <b>tudo ou nada</b>: primeiro valida e cria os objetos, depois guarda
 *       (acrescenta às listas) e só no fim envia o e-mail ou muda o estado do convite. Se algum
 *       passo falhar (uma lista que não aceita alterações, o e-mail, o estado do convite), o que
 *       já entrou é retirado ({@link AlteracoesPendentes}) e nada fica a meio;</li>
 *   <li>o e-mail só é enviado depois de o convite estar guardado.</li>
 * </ul>
 */
public class AgregadoService {

    private final ConviteService conviteService;
    private final PermissoesConvite permissoes;
    private final EmailConvite email;
    private final CatalogoConvites catalogo;
    private final Clock relogio;

    public AgregadoService(ConviteService conviteService, AuthService authService,
                           com.gestaofinanceira.service.AgregadoService agregadoService,
                           EmailConvite.EnvioEmail envioEmail,
                           TemplateNotificacao templateConvite, CatalogoConvites catalogo) {
        this(conviteService, authService, agregadoService, envioEmail,
                templateConvite, catalogo, Clock.systemDefaultZone());
    }

    public AgregadoService(ConviteService conviteService, AuthService authService,
                           com.gestaofinanceira.service.AgregadoService agregadoService,
                           EmailConvite.EnvioEmail envioEmail,
                           TemplateNotificacao templateConvite, CatalogoConvites catalogo,
                           Clock relogio) {
        if (conviteService == null || authService == null || agregadoService == null) {
            throw new IllegalArgumentException(
                    "Os serviços de convites, autenticação e agregados são obrigatórios.");
        }
        if (catalogo == null) {
            throw new IllegalArgumentException("O catálogo é obrigatório.");
        }
        if (relogio == null) {
            throw new IllegalArgumentException("O relógio é obrigatório.");
        }
        this.conviteService = conviteService;
        this.permissoes = new PermissoesConvite(conviteService, authService, agregadoService);
        this.email = new EmailConvite(envioEmail, templateConvite);
        this.catalogo = catalogo;
        this.relogio = relogio;
    }

    // ================================================================ UC43 · adulto

    /**
     * O Gestor convida um adulto. Cria o convite Pendente e envia o e-mail.
     * O membro só é criado quando o adulto aceitar ({@link #aceitar}).
     *
     * @return o convite criado (já acrescentado a {@code convites})
     */
    public Convite convidarAdulto(Membro gestor, String emailConvidado, List<Convite> convites, List<Membro> membros) {
        // 1) Validar e criar (nada guardado ainda)
        validarListas(convites, membros);
        Agregado agregado = permissoes.validarGestor(gestor);
        String emailLimpo = PermissoesConvite.normalizar(emailConvidado);
        permissoes.validarSemDuplicados(agregado, emailLimpo, convites, membros);
        LocalDateTime agora = LocalDateTime.now(relogio);
        Convite convite = new Convite(agregado.getId(), catalogo.getTipoAdulto(), catalogo.getConvitePendente(),
                emailLimpo, agora);

        // 2) Guardar primeiro, enviar depois. Se o envio falhar, o convite é retirado.
        AlteracoesPendentes alteracoes = new AlteracoesPendentes();
        try {
            alteracoes.acrescentar(convites, convite);
            email.enviar(convite, gestor);
        } catch (RuntimeException e) {
            alteracoes.desfazer();
            throw e;
        }
        return convite;
    }

    // ================================================================ UC43 · criança

    /**
     * O Gestor convida uma criança: cria a conta dela, o membro Pendente (ligado ao convite)
     * e o convite Pendente, e envia o e-mail. A criança não tem agregado individual (RN-18).
     *
     * @param palavraPasseTexto palavra-passe inicial que o Gestor define (regras do registo, via {@link AuthService})
     * @return o membro Pendente da criança (já acrescentado a {@code membros})
     */
    public Membro convidarCrianca(Membro gestor, String nome, String emailConvidado, String palavraPasseTexto,
                                  List<Convite> convites, List<Membro> membros, List<Utilizador> utilizadores) {
        // 1) Validar e criar os objetos (validam-se a si próprios; nada guardado ainda)
        validarListas(convites, membros);
        if (utilizadores == null) {
            throw new IllegalArgumentException("A lista de utilizadores é obrigatória.");
        }
        Agregado agregado = permissoes.validarGestor(gestor);
        String emailLimpo = PermissoesConvite.normalizar(emailConvidado);
        permissoes.validarSemDuplicados(agregado, emailLimpo, convites, membros);
        permissoes.validarEmailSemConta(emailLimpo, utilizadores);

        LocalDateTime agora = LocalDateTime.now(relogio);
        Utilizador crianca = new Utilizador(catalogo.getTipoCrianca(), nome, emailLimpo,
                AuthService.criarHashPalavraPasse(palavraPasseTexto));
        crianca.setDataRegisto(agora);
        Convite convite = new Convite(agregado.getId(), catalogo.getTipoCrianca(), catalogo.getConvitePendente(),
                emailLimpo, agora);
        Membro membro = new Membro(null, crianca, agregado, catalogo.getPapelCrianca(),
                catalogo.getParticipacaoPendente(), convite, null, null, agora, null);

        // 2) Guardar os três primeiro, enviar depois. Se algo falhar, retira-se o que já entrou.
        AlteracoesPendentes alteracoes = new AlteracoesPendentes();
        try {
            alteracoes.acrescentar(utilizadores, crianca);
            alteracoes.acrescentar(convites, convite);
            alteracoes.acrescentar(membros, membro);
            email.enviar(convite, gestor);
        } catch (RuntimeException e) {
            alteracoes.desfazer();
            throw e;
        }
        return membro;
    }

    // ================================================================ UC44 · aceitar

    /**
     * O convidado aceita o convite.
     * Adulto: cria o membro Pendente. Criança: o membro que já existia passa a Ativa.
     *
     * @return o membro do convidado nesse agregado
     * @throws IllegalStateException se o convite já estiver encerrado ou expirado, ou já tiver dado origem a um membro
     */
    public Membro aceitar(Convite convite, Utilizador convidado, Agregado agregado, List<Membro> membros) {
        // 1) Validar tudo (nada muda se falhar)
        permissoes.validarResposta(convite, convidado, agregado, membros);
        exigirPendente(convite);
        Membro existente = membroDoConvite(convite, membros);

        if (isConviteCrianca(convite)) {
            if (existente == null) {
                throw new IllegalStateException("Não foi encontrado o membro da criança associado a este convite.");
            }
            if (existente.getDataSaida() != null) {
                throw new IllegalStateException("A participação da criança já foi encerrada.");
            }
            // 2) Alterar: o convite (já confirmado Pendente) e depois o membro (já não pode falhar)
            conviteService.responder(convite, catalogo.getConviteAceite());
            existente.setEstadoParticipacao(catalogo.getParticipacaoAtiva());
            return existente;
        }

        if (existente != null) {
            throw new IllegalStateException("Este convite já deu origem a um membro.");
        }
        if (!agregado.isAtivo()) {
            throw new IllegalStateException("O agregado já não está ativo.");
        }
        LocalDateTime agora = LocalDateTime.now(relogio);
        Membro membro = new Membro(null, convidado, agregado, catalogo.getPapelMembro(),
                catalogo.getParticipacaoPendente(), convite, null, null, agora, null);

        // 2) Guardar o membro e só depois marcar o convite como Aceite. Se falhar, o membro sai.
        AlteracoesPendentes alteracoes = new AlteracoesPendentes();
        try {
            alteracoes.acrescentar(membros, membro);
            conviteService.responder(convite, catalogo.getConviteAceite());
        } catch (RuntimeException e) {
            alteracoes.desfazer();
            throw e;
        }
        return membro;
    }

    // ================================================================ UC44 · recusar

    /**
     * O convidado recusa o convite. No caso da criança, a conta é eliminada (lógico)
     * e o membro pendente fica com saída registada.
     */
    public void recusar(Convite convite, Utilizador convidado, Agregado agregado, List<Membro> membros) {
        // 1) Validar tudo, incluindo a saída da criança (para não falhar a meio)
        permissoes.validarResposta(convite, convidado, agregado, membros);
        exigirPendente(convite);
        LocalDateTime agora = LocalDateTime.now(relogio);
        if (isConviteCrianca(convite)) {
            exigirPodeEncerrar(convite, membros, agora);
        }
        // 2) Alterar
        conviteService.responder(convite, catalogo.getConviteRecusado());
        if (isConviteCrianca(convite)) {
            encerrarCrianca(convite, membros, agora);
        }
    }

    // ================================================================ Gestor cancela

    /**
     * O Gestor cancela um convite ainda pendente. No caso da criança, a conta criada é eliminada (lógico).
     */
    public void cancelar(Membro gestor, Convite convite, List<Membro> membros) {
        // 1) Validar tudo, incluindo a saída da criança (para não falhar a meio)
        permissoes.validarConviteDoGestor(gestor, convite);
        if (membros == null) {
            throw new IllegalArgumentException("A lista de membros é obrigatória.");
        }
        exigirPendente(convite);
        LocalDateTime agora = LocalDateTime.now(relogio);
        if (isConviteCrianca(convite)) {
            exigirPodeEncerrar(convite, membros, agora);
        }
        // 2) Alterar
        conviteService.cancelar(convite, catalogo.getConviteCancelado());
        if (isConviteCrianca(convite)) {
            encerrarCrianca(convite, membros, agora);
        }
    }

    // ================================================================ expiração

    /**
     * Passa a Expirado os convites pendentes fora do prazo e devolve quantos mudaram.
     */
    public int atualizarExpirados(List<Convite> convites) {
        if (convites == null) {
            throw new IllegalArgumentException("A lista de convites é obrigatória.");
        }
        int mudaram = 0;
        for (Convite convite : convites) {
            if (convite != null && PermissoesConvite.isPendente(convite)) {
                conviteService.consultarEstado(convite);
                if (!PermissoesConvite.isPendente(convite)) {
                    mudaram++;
                }
            }
        }
        return mudaram;
    }

    // ================================================================ auxiliares

    /** O convite tem de estar Pendente (um pendente fora do prazo passa aqui a Expirado). */
    private void exigirPendente(Convite convite) {
        conviteService.consultarEstado(convite);
        if (!PermissoesConvite.isPendente(convite)) {
            throw new IllegalStateException("O convite já está encerrado (" + convite.getEstado().getDesignacao() + ").");
        }
    }

    /**
     * Confirma, antes de mexer no convite, que a saída do membro da criança pode ser registada
     * (a regra do {@code Membro.registarSaida} sobre as datas), para depois não falhar a meio.
     */
    private static void exigirPodeEncerrar(Convite convite, List<Membro> membros, LocalDateTime agora) {
        Membro membro = membroDoConvite(convite, membros);
        if (membro != null && membro.getDataSaida() == null
                && membro.getDataEntrada() != null && agora.isBefore(membro.getDataEntrada())) {
            throw new IllegalStateException("A data de saída não pode ser anterior à data de entrada.");
        }
    }

    private void encerrarCrianca(Convite convite, List<Membro> membros, LocalDateTime agora) {
        Membro membro = membroDoConvite(convite, membros);
        if (membro == null) {
            return;
        }
        if (membro.getDataSaida() == null) {
            membro.registarSaida(catalogo.getParticipacaoSaiu(), agora);
        }
        if (membro.getUtilizador() != null) {
            membro.getUtilizador().desativar();
        }
    }

    private static Membro membroDoConvite(Convite convite, List<Membro> membros) {
        for (Membro membro : membros) {
            if (membro != null && membro.getConvite() == convite) {
                return membro;
            }
        }
        for (Membro membro : membros) {
            if (membro != null && membro.getConvite() != null && convite.getId() != null
                    && convite.getId().equals(membro.getConvite().getId())) {
                return membro;
            }
        }
        return null;
    }

    private boolean isConviteCrianca(Convite convite) {
        return catalogo.getTipoCrianca().getId().equals(convite.getTipoUtilizadorId());
    }

    private static void validarListas(List<Convite> convites, List<Membro> membros) {
        if (convites == null || membros == null) {
            throw new IllegalArgumentException("As listas de convites e de membros são obrigatórias.");
        }
    }
}
