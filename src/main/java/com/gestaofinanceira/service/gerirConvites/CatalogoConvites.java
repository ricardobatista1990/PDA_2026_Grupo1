package com.gestaofinanceira.service.gerirConvites;

import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.convite.EstadoConvite;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;

/**
 * Valores de catálogo (lidos das tabelas {@code tipo_utilizador}, {@code papel_agregado},
 * {@code estado_participacao} e {@code estado_convite}) de que os convites precisam.
 * <p>
 * Confirma as designações ao construir, para não se trocar, por engano, um estado por outro.
 */
public final class CatalogoConvites {

    private final TipoUtilizador tipoAdulto;
    private final TipoUtilizador tipoCrianca;
    private final PapelAgregado papelMembro;
    private final PapelAgregado papelCrianca;
    private final EstadoParticipacao participacaoPendente;
    private final EstadoParticipacao participacaoAtiva;
    private final EstadoParticipacao participacaoSaiu;
    private final EstadoConvite convitePendente;
    private final EstadoConvite conviteAceite;
    private final EstadoConvite conviteRecusado;
    private final EstadoConvite conviteCancelado;

    public CatalogoConvites(TipoUtilizador tipoAdulto, TipoUtilizador tipoCrianca,
                            PapelAgregado papelMembro, PapelAgregado papelCrianca,
                            EstadoParticipacao participacaoPendente, EstadoParticipacao participacaoAtiva,
                            EstadoParticipacao participacaoSaiu,
                            EstadoConvite convitePendente, EstadoConvite conviteAceite,
                            EstadoConvite conviteRecusado, EstadoConvite conviteCancelado) {
        confirmarTipo(tipoAdulto, TipoUtilizador.DESIGNACAO_ADULTO);
        confirmarTipo(tipoCrianca, TipoUtilizador.DESIGNACAO_CRIANCA);
        confirmarPapel(papelMembro, PapelAgregado.MEMBRO);
        confirmarPapel(papelCrianca, PapelAgregado.CRIANCA);
        confirmarParticipacao(participacaoPendente, EstadoParticipacao.DESIGNACAO_PENDENTE);
        confirmarParticipacao(participacaoAtiva, EstadoParticipacao.DESIGNACAO_ATIVA);
        confirmarParticipacao(participacaoSaiu, EstadoParticipacao.DESIGNACAO_SAIU);
        confirmarConvite(convitePendente, EstadoConvite.PENDENTE);
        confirmarConvite(conviteAceite, EstadoConvite.ACEITE);
        confirmarConvite(conviteRecusado, EstadoConvite.RECUSADO);
        confirmarConvite(conviteCancelado, EstadoConvite.CANCELADO);
        this.tipoAdulto = tipoAdulto;
        this.tipoCrianca = tipoCrianca;
        this.papelMembro = papelMembro;
        this.papelCrianca = papelCrianca;
        this.participacaoPendente = participacaoPendente;
        this.participacaoAtiva = participacaoAtiva;
        this.participacaoSaiu = participacaoSaiu;
        this.convitePendente = convitePendente;
        this.conviteAceite = conviteAceite;
        this.conviteRecusado = conviteRecusado;
        this.conviteCancelado = conviteCancelado;
    }

    public TipoUtilizador getTipoAdulto() {
        return tipoAdulto;
    }

    public TipoUtilizador getTipoCrianca() {
        return tipoCrianca;
    }

    public PapelAgregado getPapelMembro() {
        return papelMembro;
    }

    public PapelAgregado getPapelCrianca() {
        return papelCrianca;
    }

    public EstadoParticipacao getParticipacaoPendente() {
        return participacaoPendente;
    }

    public EstadoParticipacao getParticipacaoAtiva() {
        return participacaoAtiva;
    }

    public EstadoParticipacao getParticipacaoSaiu() {
        return participacaoSaiu;
    }

    public EstadoConvite getConvitePendente() {
        return convitePendente;
    }

    public EstadoConvite getConviteAceite() {
        return conviteAceite;
    }

    public EstadoConvite getConviteRecusado() {
        return conviteRecusado;
    }

    public EstadoConvite getConviteCancelado() {
        return conviteCancelado;
    }

    private static void confirmarTipo(TipoUtilizador tipo, String designacao) {
        if (tipo == null || tipo.getId() == null || !designacao.equalsIgnoreCase(tipo.getDesignacao())) {
            throw new IllegalArgumentException("Indica o tipo de utilizador '" + designacao + "' do catálogo (com id).");
        }
    }

    private static void confirmarPapel(PapelAgregado papel, String designacao) {
        if (papel == null || !designacao.equalsIgnoreCase(papel.getDesignacao())) {
            throw new IllegalArgumentException("Indica o papel '" + designacao + "' do catálogo.");
        }
    }

    private static void confirmarParticipacao(EstadoParticipacao estado, String designacao) {
        if (estado == null || !designacao.equalsIgnoreCase(estado.getDesignacao())) {
            throw new IllegalArgumentException("Indica o estado de participação '" + designacao + "' do catálogo.");
        }
    }

    private static void confirmarConvite(EstadoConvite estado, String designacao) {
        if (estado == null || !designacao.equals(estado.getDesignacao()) || !estado.isAtivo()) {
            throw new IllegalArgumentException("Indica o estado de convite '" + designacao + "' ativo do catálogo.");
        }
    }
}
