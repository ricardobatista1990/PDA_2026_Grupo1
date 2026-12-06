package com.gestaofinanceira.model.proposta_orcamento;

/**
 * Estado da proposta de orçamento para um membro (PK2, cartão D09).
 *
 * <pre>
 * PENDENTE ──aceitar (UC09)──▶ ACEITE
 *     └──rejeitar (UC11)──▶ REJEITADA
 * </pre>
 *
 * <p>Não é guardado numa tabela própria (o SQL não tem tabela de propostas): cada estado
 * corresponde a uma designação da tabela estado_participacao do membro.
 * REJEITADA corresponde a "Rejeitada": é preciso acrescentar este valor ao INSERT de
 * estado_participacao no SQL (que hoje só tem Pendente/Ativa/Saiu/Removido).
 *
 * @author Ricardo Batista
 */
public enum EstadoProposta {

    PENDENTE("Pendente"),
    ACEITE("Ativa"),
    REJEITADA("Rejeitada");

    private final String estadoParticipacao;

    EstadoProposta(String estadoParticipacao) {
        this.estadoParticipacao = estadoParticipacao;
    }

    /** Designação a gravar no estado de participação do membro (Java → SQL). */
    public String getEstadoParticipacao() {
        return estadoParticipacao;
    }

    /** Estado da proposta a partir da designação do estado de participação (SQL → Java). */
    public static EstadoProposta doEstadoParticipacao(String designacao) {
        for (EstadoProposta estado : values()) {
            if (estado.estadoParticipacao.equals(designacao)) {
                return estado;
            }
        }
        throw new IllegalArgumentException("O estado de participação \"" + designacao
                + "\" não corresponde a uma resposta à proposta.");
    }
}
