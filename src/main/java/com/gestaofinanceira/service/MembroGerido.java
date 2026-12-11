package com.gestaofinanceira.service;

import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.membro.TipoTrabalhador;
import com.gestaofinanceira.model.utilizador.Utilizador;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Subclasse package-private de {@link Membro} partilhada pelos serviços do pacote
 * {@code com.gestaofinanceira.service} (nomeadamente {@link AuthService} e {@link AgregadoService})
 * para garantir uma única fonte de verdade protegida por participação.
 * <p>
 * Após {@link #marcarComoGerido()}:
 * <ul>
 *   <li>{@link #setId(Long)} continua funcional (atribuição única via {@link Membro#setId(Long)})
 *       sem enfraquecer a proteção estrutural;</li>
 *   <li>todos os mutadores estruturais ({@code setUtilizador}, {@code setAgregado}, {@code setPapelAgregado},
 *       {@code setEstadoParticipacao}, {@code setConvite}, {@code setDataEntrada}, {@code setDataSaida} e
 *       {@code registarSaida}) ficam bloqueados com {@link IllegalStateException}, tanto antes como depois
 *       de atribuir o identificador (o encerramento controlado é feito apenas pelos serviços deste pacote
 *       através de {@link #registarSaidaInterno(EstadoParticipacao, LocalDateTime)});</li>
 *   <li>{@link #setTipoTrabalhador(TipoTrabalhador)} e {@link #setRendimentoMensal(BigDecimal)} permanecem
 *       disponíveis, e {@code equals}, {@code hashCode} e {@code toString} mantêm simetria total com {@link Membro}.</li>
 * </ul>
 */
final class MembroGerido extends Membro {

    private boolean gerido;

    MembroGerido(Utilizador utilizador, Agregado agregado, PapelAgregado papelAgregado,
                 EstadoParticipacao estadoParticipacao, LocalDateTime dataEntrada) {
        super(null, utilizador, agregado, papelAgregado, estadoParticipacao,
                null, null, null, dataEntrada, null);
    }

    MembroGerido(Long id, Utilizador utilizador, Agregado agregado, PapelAgregado papelAgregado,
                 EstadoParticipacao estadoParticipacao, Convite convite,
                 TipoTrabalhador tipoTrabalhador, BigDecimal rendimentoMensal,
                 LocalDateTime dataEntrada, LocalDateTime dataSaida) {
        super(id, utilizador, agregado, papelAgregado, estadoParticipacao,
                convite, tipoTrabalhador, rendimentoMensal, dataEntrada, dataSaida);
    }

    void marcarComoGerido() {
        this.gerido = true;
    }

    boolean isGerido() {
        return gerido;
    }

    @Override
    public void setId(Long id) {
        // Permite atribuição única do identificador persistente mantendo o estado de proteção (gerido).
        super.setId(id);
    }

    @Override
    public void setUtilizador(Utilizador utilizador) {
        if (gerido) {
            throw new IllegalStateException(
                    "Não é permitido alterar diretamente o utilizador de uma participação gerida.");
        }
        super.setUtilizador(utilizador);
    }

    @Override
    public void setAgregado(Agregado agregado) {
        if (gerido) {
            throw new IllegalStateException(
                    "Não é permitido alterar diretamente o agregado de uma participação gerida.");
        }
        super.setAgregado(agregado);
    }

    @Override
    public void setPapelAgregado(PapelAgregado papelAgregado) {
        if (gerido) {
            throw new IllegalStateException(
                    "Não é permitido alterar diretamente o papel de uma participação gerida.");
        }
        super.setPapelAgregado(papelAgregado);
    }

    @Override
    public void setEstadoParticipacao(EstadoParticipacao estadoParticipacao) {
        if (gerido) {
            throw new IllegalStateException(
                    "Não é permitido alterar diretamente o estado de uma participação gerida.");
        }
        super.setEstadoParticipacao(estadoParticipacao);
    }

    @Override
    public void setConvite(Convite convite) {
        if (gerido) {
            throw new IllegalStateException(
                    "Não é permitido alterar diretamente o convite de uma participação gerida.");
        }
        super.setConvite(convite);
    }

    @Override
    public void setDataEntrada(LocalDateTime dataEntrada) {
        if (gerido) {
            throw new IllegalStateException(
                    "Não é permitido alterar diretamente a data de entrada de uma participação gerida.");
        }
        super.setDataEntrada(dataEntrada);
    }

    @Override
    public void setDataSaida(LocalDateTime dataSaida) {
        if (gerido) {
            throw new IllegalStateException(
                    "Não é permitido alterar diretamente a data de saída de uma participação gerida.");
        }
        super.setDataSaida(dataSaida);
    }

    @Override
    public void registarSaida(EstadoParticipacao estadoFinal, LocalDateTime dataSaida) {
        if (gerido) {
            throw new IllegalStateException(
                    "Não é permitido encerrar diretamente uma participação gerida fora do serviço.");
        }
        super.registarSaida(estadoFinal, dataSaida);
    }

    /**
     * Encerra a participação de forma controlada exclusivamente a partir dos serviços
     * do pacote {@code com.gestaofinanceira.service}, preservando todas as validações
     * de {@link Membro#registarSaida(EstadoParticipacao, LocalDateTime)}.
     */
    void registarSaidaInterno(EstadoParticipacao estadoFinal, LocalDateTime dataSaida) {
        super.registarSaida(estadoFinal, dataSaida);
    }
}
