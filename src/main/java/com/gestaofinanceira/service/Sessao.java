package com.gestaofinanceira.service;

import com.gestaofinanceira.model.utilizador.Utilizador;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Representa uma sessão autenticada em memória (PK1 · UC03 e UC04).
 * <p>
 * Esta classe é um objeto apenas de execução (não corresponde a nenhuma tabela na base de dados)
 * e tem o seu ciclo de vida controlado pelo {@link AuthService}.
 */
public final class Sessao {

    private final String idSessao;
    private final Utilizador utilizador;
    private final LocalDateTime dataHoraInicio;
    private LocalDateTime dataHoraFim;
    private boolean ativa;

    /**
     * Cria uma nova sessão ativa em memória para um utilizador autenticado.
     *
     * @param utilizador     utilizador autenticado (obrigatório, ativo, com tipo ativo e não bloqueado)
     * @param dataHoraInicio data e hora de início da sessão (obrigatória)
     * @throws IllegalArgumentException se o utilizador ou a data/hora de início forem nulos
     * @throws IllegalStateException    se o utilizador ou o respetivo tipo estiverem inativos, ou se a conta estiver bloqueada
     */
    Sessao(Utilizador utilizador, LocalDateTime dataHoraInicio) {
        if (utilizador == null) {
            throw new IllegalArgumentException("O utilizador da sessão é obrigatório.");
        }
        if (dataHoraInicio == null) {
            throw new IllegalArgumentException("A data e hora de início da sessão são obrigatórias.");
        }
        if (!utilizador.isAtivo()) {
            throw new IllegalStateException("Não é possível criar sessão para uma conta inativa.");
        }
        if (utilizador.getTipoUtilizador() == null || !utilizador.getTipoUtilizador().isAtivo()) {
            throw new IllegalStateException("Não é possível criar sessão para um tipo de utilizador inativo.");
        }
        if (utilizador.isBloqueado()) {
            throw new IllegalStateException("Não é possível criar sessão para uma conta bloqueada.");
        }

        this.idSessao = UUID.randomUUID().toString();
        this.utilizador = utilizador;
        this.dataHoraInicio = dataHoraInicio;
        this.dataHoraFim = null;
        this.ativa = true;
    }

    /**
     * Devolve o identificador único desta sessão em memória.
     *
     * @return identificador de execução da sessão
     */
    public String getIdSessao() {
        return idSessao;
    }

    /**
     * Devolve o utilizador associado à sessão.
     *
     * @return utilizador autenticado
     */
    public Utilizador getUtilizador() {
        return utilizador;
    }

    /**
     * Devolve a data e hora de início da sessão.
     *
     * @return instante de início
     */
    public LocalDateTime getDataHoraInicio() {
        return dataHoraInicio;
    }

    /**
     * Devolve a data e hora de fim da sessão, ou {@code null} enquanto estiver ativa.
     *
     * @return instante de término ou {@code null}
     */
    public LocalDateTime getDataHoraFim() {
        return dataHoraFim;
    }

    /**
     * Indica se a sessão se encontra ativa.
     *
     * @return {@code true} se ativa; {@code false} se já foi terminada
     */
    public boolean isAtiva() {
        return ativa;
    }

    /**
     * Termina definitivamente a sessão num determinado instante.
     *
     * @param dataHoraFim data e hora de fim da sessão (obrigatória e não anterior ao início)
     * @throws IllegalArgumentException se {@code dataHoraFim} for nula ou anterior ao início da sessão
     * @throws IllegalStateException    se a sessão já tiver sido terminada
     */
    void terminar(LocalDateTime dataHoraFim) {
        if (dataHoraFim == null) {
            throw new IllegalArgumentException("A data e hora de fim da sessão são obrigatórias.");
        }
        if (dataHoraFim.isBefore(dataHoraInicio)) {
            throw new IllegalArgumentException(
                    "A data e hora de fim da sessão não podem ser anteriores à data de início.");
        }
        if (!ativa) {
            throw new IllegalStateException("A sessão já foi terminada.");
        }
        this.ativa = false;
        this.dataHoraFim = dataHoraFim;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Sessao outra)) {
            return false;
        }
        return Objects.equals(idSessao, outra.idSessao);
    }

    @Override
    public int hashCode() {
        return Objects.hash(idSessao);
    }

    @Override
    public String toString() {
        // Nao inclui palavra-passe nem hash do utilizador por seguranca
        return "Sessao{"
                + "idSessao='" + idSessao + '\''
                + ", utilizadorEmail='" + utilizador.getEmail() + '\''
                + ", dataHoraInicio=" + dataHoraInicio
                + ", dataHoraFim=" + dataHoraFim
                + ", ativa=" + ativa
                + '}';
    }
}
