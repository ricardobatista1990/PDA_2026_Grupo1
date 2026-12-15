package com.gestaofinanceira.controller.gerirobjetivospoupanca;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.gestaofinanceira.dao.membro.MembroDao;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.membro.Membro;

/**
 * Fonte de confiança das participações em agregados, consultada pelo D22 em <b>cada</b> operação.
 *
 * <p>Devolve só valores imutáveis ({@link Participacao}): quem os recebe não consegue mudar papéis
 * nem participações. A implementação é escolhida uma única vez, no arranque da aplicação:
 * <ul>
 *   <li>nesta fase sem SQL, {@link ParticipacoesEmMemoria};</li>
 *   <li>quando houver base de dados, {@link #doMembroDao(MembroDao)}, sobre o contrato do {@code MembroDao}.</li>
 * </ul>
 */
@FunctionalInterface
public interface FonteParticipacoes {

    /**
     * Participação atual de um utilizador num agregado, só com valores.
     *
     * @param gestor        papel atual é Gestor
     * @param agregadoAtivo o agregado continua ativo
     */
    record Participacao(Long utilizadorId, Long agregadoId, boolean gestor, boolean agregadoAtivo) {
        public Participacao {
            Objects.requireNonNull(utilizadorId, "O identificador do utilizador e obrigatorio.");
            Objects.requireNonNull(agregadoId, "O identificador do agregado e obrigatorio.");
        }
    }

    /**
     * Participações <b>ativas</b> do utilizador neste momento (estado "Ativa" e sem data de saída).
     * Nunca devolve {@code null}.
     */
    List<Participacao> participacoesAtivasDe(Long utilizadorId);

    /**
     * Fonte sobre o {@code MembroDao} (PR #49). Cada chamada lê os membros atuais e converte-os
     * logo em valores; não guarda nenhuma referência aos objetos {@link Membro} devolvidos.
     */
    static FonteParticipacoes doMembroDao(MembroDao membroDao) {
        Objects.requireNonNull(membroDao, "O MembroDao e obrigatorio.");
        return utilizadorId -> {
            List<Participacao> resultado = new ArrayList<>();
            for (Membro membro : membroDao.listarPorUtilizador(utilizadorId)) {
                if (membro == null || !membro.isAtivo()) {
                    continue;
                }
                Agregado agregado = membro.getAgregado();
                if (membro.getUtilizador() == null || agregado == null || agregado.getId() == null
                        || !utilizadorId.equals(membro.getUtilizador().getId()) || !membro.getUtilizador().podeManterSessao()) {
                    continue;
                }
                PapelAgregado papel = membro.getPapelAgregado();
                boolean gestor = papel != null && PapelAgregado.GESTOR.equalsIgnoreCase(papel.getDesignacao());
                resultado.add(new Participacao(utilizadorId, agregado.getId(), gestor, agregado.isAtivo()));
            }
            return List.copyOf(resultado);
        };
    }
}