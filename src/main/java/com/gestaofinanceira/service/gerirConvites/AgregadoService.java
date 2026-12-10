package com.gestaofinanceira.service.gerirConvites;

import com.gestaofinanceira.service.ConviteService;
import com.gestaofinanceira.service.NotificacaoService;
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
 *   <li>{@link EmailConvite}: envio do e-mail (usa o {@link NotificacaoService});</li>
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
 * Sem JDBC/MySQL nesta fase: recebe as listas já carregadas e acrescenta-lhes o que cria.
 */
public class AgregadoService {

    private final ConviteService conviteService;
    private final PermissoesConvite permissoes;
    private final EmailConvite email;
    private final CatalogoConvites catalogo;
    private final Clock relogio;

    public AgregadoService(ConviteService conviteService, NotificacaoService notificacaoService,
                           TemplateNotificacao templateConvite, CatalogoConvites catalogo) {
        this(conviteService, notificacaoService, templateConvite, catalogo, Clock.systemDefaultZone());
    }

    public AgregadoService(ConviteService conviteService, NotificacaoService notificacaoService,
                           TemplateNotificacao templateConvite, CatalogoConvites catalogo, Clock relogio) {
        if (conviteService == null) {
            throw new IllegalArgumentException("O serviço de convites é obrigatório.");
        }
        if (catalogo == null) {
            throw new IllegalArgumentException("O catálogo é obrigatório.");
        }
        if (relogio == null) {
            throw new IllegalArgumentException("O relógio é obrigatório.");
        }
        this.conviteService = conviteService;
        this.permissoes = new PermissoesConvite(conviteService);
        this.email = new EmailConvite(notificacaoService, templateConvite);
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
        validarListas(convites, membros);
        Agregado agregado = permissoes.validarGestor(gestor);
        String emailLimpo = PermissoesConvite.normalizar(emailConvidado);
        permissoes.validarSemDuplicados(agregado, emailLimpo, convites, membros);

        LocalDateTime agora = LocalDateTime.now(relogio);
        Convite convite = new Convite(agregado.getId(), catalogo.getTipoAdulto(), catalogo.getConvitePendente(),
                emailLimpo, agora);

        email.enviar(convite, gestor);
        convites.add(convite);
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
        validarListas(convites, membros);
        if (utilizadores == null) {
            throw new IllegalArgumentException("A lista de utilizadores é obrigatória.");
        }
        Agregado agregado = permissoes.validarGestor(gestor);
        String emailLimpo = PermissoesConvite.normalizar(emailConvidado);
        permissoes.validarSemDuplicados(agregado, emailLimpo, convites, membros);
        permissoes.validarEmailSemConta(emailLimpo, utilizadores);

        LocalDateTime agora = LocalDateTime.now(relogio);
        // Cria tudo primeiro; só mexe nas listas no fim (se algo falhar, nada fica a meio)
        Utilizador crianca = new Utilizador(catalogo.getTipoCrianca(), nome, emailLimpo,
                AuthService.criarHashPalavraPasse(palavraPasseTexto));
        crianca.setDataRegisto(agora);
        Convite convite = new Convite(agregado.getId(), catalogo.getTipoCrianca(), catalogo.getConvitePendente(),
                emailLimpo, agora);
        Membro membro = new Membro(null, crianca, agregado, catalogo.getPapelCrianca(),
                catalogo.getParticipacaoPendente(), convite, null, null, agora, null);

        email.enviar(convite, gestor);
        utilizadores.add(crianca);
        convites.add(convite);
        membros.add(membro);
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
        permissoes.validarResposta(convite, convidado, agregado, membros);
        Membro existente = membroDoConvite(convite, membros);

        if (isConviteCrianca(convite)) {
            if (existente == null) {
                throw new IllegalStateException("Não foi encontrado o membro da criança associado a este convite.");
            }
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
        conviteService.responder(convite, catalogo.getConviteAceite());
        Membro membro = new Membro(null, convidado, agregado, catalogo.getPapelMembro(),
                catalogo.getParticipacaoPendente(), convite, null, null, agora, null);
        membros.add(membro);
        return membro;
    }

    // ================================================================ UC44 · recusar

    /**
     * O convidado recusa o convite. No caso da criança, a conta é eliminada (lógico)
     * e o membro pendente fica com saída registada.
     */
    public void recusar(Convite convite, Utilizador convidado, Agregado agregado, List<Membro> membros) {
        permissoes.validarResposta(convite, convidado, agregado, membros);
        conviteService.responder(convite, catalogo.getConviteRecusado());
        if (isConviteCrianca(convite)) {
            encerrarCrianca(convite, membros, LocalDateTime.now(relogio));
        }
    }

    // ================================================================ Gestor cancela

    /**
     * O Gestor cancela um convite ainda pendente. No caso da criança, a conta criada é eliminada (lógico).
     */
    public void cancelar(Membro gestor, Convite convite, List<Membro> membros) {
        permissoes.validarConviteDoGestor(gestor, convite);
        if (membros == null) {
            throw new IllegalArgumentException("A lista de membros é obrigatória.");
        }
        conviteService.cancelar(convite, catalogo.getConviteCancelado());
        if (isConviteCrianca(convite)) {
            encerrarCrianca(convite, membros, LocalDateTime.now(relogio));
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
