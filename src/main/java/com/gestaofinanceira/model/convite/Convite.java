package com.gestaofinanceira.model.convite;

import java.time.LocalDateTime;
import java.util.Objects;

public final class Convite {
    private final long id;
    private final long agregadoId;
    private final long tipoUtilizadorId;
    private final String email;
    private final LocalDateTime dataEnvio;
    private LocalDateTime dataResposta;
    private EstadoConvite estado;

    public Convite(long id, long agregadoId, long tipoUtilizadorId, String designacaoTipo, EstadoConvite pendente, String email) {
        this(id, agregadoId, tipoUtilizadorId, designacaoTipo, pendente, email, LocalDateTime.now());
    }

    public Convite(long id, long agregadoId, long tipoUtilizadorId, String designacaoTipo, EstadoConvite pendente, String email, LocalDateTime dataEnvio) {
        if (id <= 0 || agregadoId <= 0 || tipoUtilizadorId <= 0) {
            throw new IllegalArgumentException("Os identificadores devem ser positivos.");
        }
        if (email == null || email.isBlank() || email.codePointCount(0, email.length()) > 255) {
            throw new IllegalArgumentException("Indica um e-mail com até 255 caracteres.");
        }
        if (!"Adulto".equals(designacaoTipo) && !"Crianca".equals(designacaoTipo)) {
            throw new IllegalArgumentException("O convite destina-se a um adulto ou a uma criança.");
        }
        if (pendente == null || !EstadoConvite.PENDENTE.equals(pendente.getDesignacao()) || !pendente.isAtivo()) {
            throw new IllegalArgumentException("O estado inicial deve ser Pendente e estar ativo.");
        }
        this.id = id;
        this.agregadoId = agregadoId;
        this.tipoUtilizadorId = tipoUtilizadorId;
        this.email = email;
        this.dataEnvio = Objects.requireNonNull(dataEnvio, "Indica a data de envio.");
        this.estado = pendente;
    }

    public void mudarEstado(EstadoConvite destino, LocalDateTime resposta) {
        Objects.requireNonNull(destino, "Indica o estado de destino.");
        if (!EstadoConvite.PENDENTE.equals(estado.getDesignacao())) {
            throw new IllegalStateException("O convite já está encerrado.");
        }
        String nome = destino.getDesignacao();
        if (!destino.isAtivo() || EstadoConvite.PENDENTE.equals(nome)) {
            throw new IllegalArgumentException("Destino inválido para o convite.");
        }
        boolean respondido = EstadoConvite.ACEITE.equals(nome) || EstadoConvite.RECUSADO.equals(nome);
        if (respondido != (resposta != null) || (resposta != null && resposta.isBefore(dataEnvio))) {
            throw new IllegalArgumentException("Data de resposta incompatível com o estado ou com o envio.");
        }
        estado = destino;
        dataResposta = resposta;
    }

    public long getId() {
        return id;
    }

    public long getAgregadoId() {
        return agregadoId;
    }

    public long getTipoUtilizadorId() {
        return tipoUtilizadorId;
    }

    public String getEmail() {
        return email;
    }

    public LocalDateTime getDataEnvio() {
        return dataEnvio;
    }

    public LocalDateTime getDataResposta() {
        return dataResposta;
    }

    public EstadoConvite getEstado() {
        return estado;
    }
}
