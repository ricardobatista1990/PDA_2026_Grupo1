package com.gestaofinanceira.service;

import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.model.convite.EstadoConvite;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;

public final class ConviteService {
    private static final int VALIDADE_DIAS = 21;
    private final Clock relogio;
    private final EstadoConvite expirado;

    public ConviteService(EstadoConvite expirado) {
        this(expirado, Clock.systemDefaultZone());
    }

    public ConviteService(EstadoConvite expirado, Clock relogio) {
        if (expirado == null || !EstadoConvite.EXPIRADO.equals(expirado.getDesignacao()) || !expirado.isAtivo()) {
            throw new IllegalArgumentException("Indica um estado Expirado ativo do catálogo.");
        }
        this.expirado = expirado;
        this.relogio = Objects.requireNonNull(relogio);
    }

    public EstadoConvite consultarEstado(Convite convite) {
        atualizarValidade(convite, LocalDateTime.now(relogio));
        return convite.getEstado();
    }

    public void responder(Convite convite, EstadoConvite resposta) {
        if (resposta == null) {
            throw new IllegalArgumentException("Indica o estado de resposta.");
        }
        String nome = resposta.getDesignacao();
        if (!EstadoConvite.ACEITE.equals(nome) && !EstadoConvite.RECUSADO.equals(nome)) {
            throw new IllegalArgumentException("A resposta deve ser Aceite ou Recusado.");
        }
        LocalDateTime agora = LocalDateTime.now(relogio);
        atualizarValidade(convite, agora);
        convite.mudarEstado(resposta, agora);
    }

    public void cancelar(Convite convite, EstadoConvite cancelado) {
        if (cancelado == null || !EstadoConvite.CANCELADO.equals(cancelado.getDesignacao())) {
            throw new IllegalArgumentException("Indica o estado Cancelado.");
        }
        consultarEstado(convite);
        convite.mudarEstado(cancelado, null);
    }

    private void atualizarValidade(Convite convite, LocalDateTime agora) {
        if (convite == null) {
            throw new IllegalArgumentException("Indica o convite.");
        }
        if (EstadoConvite.PENDENTE.equals(convite.getEstado().getDesignacao())
                && !agora.isBefore(convite.getDataEnvio().plusDays(VALIDADE_DIAS))) {
            convite.mudarEstado(expirado, null);
        }
    }
}
