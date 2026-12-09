package com.gestaofinanceira.model.convite;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Objects;

public final class Convite implements EntidadeIdentificavel {
    private static final String REGEX_EMAIL = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";

    private Long id;
    private final Long agregadoId;
    private final Long tipoUtilizadorId;
    private final String email;
    private final LocalDateTime dataEnvio;
    private LocalDateTime dataResposta;
    private EstadoConvite estado;

    public Convite(Long agregadoId, TipoUtilizador tipoUtilizador, EstadoConvite pendente, String email) {
        this(agregadoId, tipoUtilizador, pendente, email, LocalDateTime.now());
    }

    public Convite(Long agregadoId, TipoUtilizador tipoUtilizador, EstadoConvite pendente, String email,
                   LocalDateTime dataEnvio) {
        this(null, agregadoId, tipoUtilizador, pendente, email, dataEnvio, null);
        if (!EstadoConvite.PENDENTE.equals(estado.getDesignacao()) || !estado.isAtivo()) {
            throw new IllegalArgumentException("O estado inicial deve ser Pendente e estar ativo.");
        }
    }

    public Convite(Long id, Long agregadoId, TipoUtilizador tipoUtilizador, EstadoConvite estado, String email,
                   LocalDateTime dataEnvio, LocalDateTime dataResposta) {
        ValidacaoId.validar(id);
        if (id != null) {
            setId(id);
        }
        ValidacaoId.validarObrigatorio(agregadoId, "O identificador do agregado é obrigatório.");
        this.agregadoId = agregadoId;
        this.tipoUtilizadorId = validarTipoUtilizador(tipoUtilizador);
        this.email = normalizarEmail(email);
        this.dataEnvio = Objects.requireNonNull(dataEnvio, "Indica a data de envio.");
        this.estado = Objects.requireNonNull(estado, "Indica o estado do convite.");
        validarDataResposta(estado.getDesignacao(), dataResposta);
        this.dataResposta = dataResposta;
    }

    private static Long validarTipoUtilizador(TipoUtilizador tipoUtilizador) {
        if (tipoUtilizador == null || tipoUtilizador.getId() == null || tipoUtilizador.getId() <= 0) {
            throw new IllegalArgumentException("Indica um tipo de utilizador registado no catálogo.");
        }
        String designacao = tipoUtilizador.getDesignacao();
        if (!TipoUtilizador.DESIGNACAO_ADULTO.equals(designacao)
                && !TipoUtilizador.DESIGNACAO_CRIANCA.equals(designacao)) {
            throw new IllegalArgumentException("O convite destina-se a um adulto ou a uma criança.");
        }
        return tipoUtilizador.getId();
    }

    private static String normalizarEmail(String email) {
        String normalizado = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (normalizado.length() > 255 || !normalizado.matches(REGEX_EMAIL)) {
            throw new IllegalArgumentException("Indica um e-mail válido com até 255 caracteres.");
        }
        return normalizado;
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
        validarDataResposta(nome, resposta);
        estado = destino;
        dataResposta = resposta;
    }

    private void validarDataResposta(String nome, LocalDateTime resposta) {
        boolean respondido = EstadoConvite.ACEITE.equals(nome) || EstadoConvite.RECUSADO.equals(nome);
        if (respondido != (resposta != null) || (resposta != null && resposta.isBefore(dataEnvio))) {
            throw new IllegalArgumentException("Data de resposta incompatível com o estado ou com o envio.");
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        this.id = id;
    }

    public Long getAgregadoId() {
        return agregadoId;
    }

    public Long getTipoUtilizadorId() {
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

    @Override
    public boolean equals(Object objeto) {
        if (this == objeto) {
            return true;
        }
        if (!(objeto instanceof Convite outro)) {
            return false;
        }
        return getId() != null && getId().equals(outro.getId());
    }

    @Override
    public int hashCode() {
        return Convite.class.hashCode();
    }
}
