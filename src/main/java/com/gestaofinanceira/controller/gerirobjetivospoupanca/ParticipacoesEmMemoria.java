package com.gestaofinanceira.controller.gerirobjetivospoupanca;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Participações em memória para o D22, nesta fase sem SQL. Faz de tabela {@code membro}: é a fonte
 * de confiança que o serviço consulta em cada operação.
 *
 * <p>Guarda só valores (ids e booleanos), nunca objetos {@code Membro}, {@code Utilizador} ou
 * {@code Agregado}. Por isso nada do que existe fora desta classe consegue mudar um papel ou uma
 * participação: as alterações só entram pelos métodos abaixo, que representam o que a gestão de
 * membros faz (entrar num agregado, mudar de papel, sair, desativar o agregado). Tal como um DAO,
 * esta classe não decide permissões: deve ser criada no arranque e entregue apenas ao serviço e ao
 * fluxo de gestão de membros.
 *
 * <p>É segura para usar em várias threads.
 */
public class ParticipacoesEmMemoria implements FonteParticipacoes {

    private final List<Participacao> ativas = new ArrayList<>();

    /** Entrada (ou regresso) de um utilizador num agregado, com o papel indicado. */
    public synchronized void registar(Long utilizadorId, Long agregadoId, boolean gestor) {
        Objects.requireNonNull(utilizadorId, "O identificador do utilizador e obrigatorio.");
        Objects.requireNonNull(agregadoId, "O identificador do agregado e obrigatorio.");
        if (indice(utilizadorId, agregadoId) >= 0) {
            throw new IllegalStateException("O utilizador ja tem uma participacao ativa neste agregado.");
        }
        ativas.add(new Participacao(utilizadorId, agregadoId, gestor, agregadoAtivo(agregadoId)));
    }

    /** Muda o papel atual (Gestor ou Membro). Vale logo na operação seguinte do serviço. */
    public synchronized void alterarPapel(Long utilizadorId, Long agregadoId, boolean gestor) {
        int i = exigir(utilizadorId, agregadoId);
        Participacao atual = ativas.get(i);
        ativas.set(i, new Participacao(utilizadorId, agregadoId, gestor, atual.agregadoAtivo()));
    }

    /** Saída do agregado (ou participação removida). Vale logo na operação seguinte do serviço. */
    public synchronized void terminar(Long utilizadorId, Long agregadoId) {
        ativas.remove(exigir(utilizadorId, agregadoId));
    }

    /** Ativa ou desativa o agregado para todas as participações nele. */
    public synchronized void definirAgregadoAtivo(Long agregadoId, boolean ativo) {
        Objects.requireNonNull(agregadoId, "O identificador do agregado e obrigatorio.");
        for (int i = 0; i < ativas.size(); i++) {
            Participacao participacao = ativas.get(i);
            if (participacao.agregadoId().equals(agregadoId)) {
                ativas.set(i, new Participacao(participacao.utilizadorId(), agregadoId, participacao.gestor(), ativo));
            }
        }
    }

    @Override
    public synchronized List<Participacao> participacoesAtivasDe(Long utilizadorId) {
        if (utilizadorId == null) {
            return List.of();
        }
        return ativas.stream().filter(participacao -> participacao.utilizadorId().equals(utilizadorId)).toList();
    }

    private boolean agregadoAtivo(Long agregadoId) {
        for (Participacao participacao : ativas) {
            if (participacao.agregadoId().equals(agregadoId)) {
                return participacao.agregadoAtivo();
            }
        }
        return true;
    }

    private int indice(Long utilizadorId, Long agregadoId) {
        for (int i = 0; i < ativas.size(); i++) {
            Participacao participacao = ativas.get(i);
            if (participacao.utilizadorId().equals(utilizadorId) && participacao.agregadoId().equals(agregadoId)) {
                return i;
            }
        }
        return -1;
    }

    private int exigir(Long utilizadorId, Long agregadoId) {
        int i = indice(utilizadorId, agregadoId);
        if (i < 0) {
            throw new IllegalArgumentException("Nao existe participacao ativa deste utilizador neste agregado.");
        }
        return i;
    }
}