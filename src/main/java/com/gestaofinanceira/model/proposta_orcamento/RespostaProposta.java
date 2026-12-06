package com.gestaofinanceira.model.proposta_orcamento;

import com.gestaofinanceira.model.orcamento.OrcamentoAnual;

import java.util.Objects;

/**
 * Resposta do membro à proposta de orçamento (PK2, cartão D09).
 *
 * <p>A proposta é feita pelo Gestor do agregado ({@link PropostaOrcamento}). Os restantes
 * membros só respondem, aceitando ou rejeitando; não sugerem alterações.
 * <ul>
 *   <li><b>UC09 Aceitar</b> ({@link #aceitarProposta}): PENDENTE → ACEITE.</li>
 *   <li><b>UC11 Eliminar</b> ({@link #rejeitarProposta}): PENDENTE → REJEITADA.</li>
 * </ul>
 *
 * <p>Os métodos devolvem o novo estado; quem chama grava-o no membro
 * ({@code estado.getEstadoParticipacao()}), quando existir o M03.
 *
 * @author Ricardo Batista
 */
public final class RespostaProposta {

    /**
     * UC09: o membro aceita o orçamento confirmado pelo Gestor e entra no agregado.
     *
     * @param estadoAtual estado atual da proposta para este membro (tem de ser PENDENTE)
     * @return ACEITE (gravar no membro: "Ativa")
     */
    public EstadoProposta aceitarProposta(OrcamentoAnual orcamento, EstadoProposta estadoAtual) {
        exigirRespostaPossivel(orcamento, estadoAtual);
        return EstadoProposta.ACEITE;
    }

    /**
     * UC11: o membro rejeita a proposta; não entra no agregado e o Gestor
     * deve ser avisado (a notificação é do D11).
     *
     * @param estadoAtual estado atual da proposta para este membro (tem de ser PENDENTE)
     * @return REJEITADA (gravar no membro: "Rejeitada")
     */
    public EstadoProposta rejeitarProposta(OrcamentoAnual orcamento, EstadoProposta estadoAtual) {
        exigirRespostaPossivel(orcamento, estadoAtual);
        return EstadoProposta.REJEITADA;
    }

    /** Só se responde a uma proposta PENDENTE, e só se o orçamento está confirmado, ativo e aberto. */
    private static void exigirRespostaPossivel(OrcamentoAnual orcamento, EstadoProposta estadoAtual) {
        Objects.requireNonNull(orcamento, "O orçamento é obrigatório.");
        if (estadoAtual != EstadoProposta.PENDENTE) {
            throw new IllegalStateException("Esta proposta já foi respondida (" + estadoAtual + ").");
        }
        if (!orcamento.isConfirmado()) {
            throw new IllegalStateException("O orçamento ainda não foi confirmado pelo Gestor.");
        }
        if (!orcamento.isEditavel()) {
            throw new IllegalStateException("O orçamento está fechado ou desativado.");
        }
    }
}
