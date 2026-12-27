package com.gestaofinanceira.service.recuperarpassword;

import com.gestaofinanceira.model.utilizador.CodigoRecuperacao;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Códigos de recuperação guardados em memória (sem JDBC/MySQL nesta fase).
 * <p>
 * A lista é desta classe (nunca a de quem chama), por isso é sempre possível acrescentar:
 * não acontece receber uma lista que não se pode alterar a meio da operação.
 */
public class ArmazenamentoCodigosEmMemoria implements ArmazenamentoCodigos {

    private final List<CodigoRecuperacao> codigos = new ArrayList<>();
    private final Map<CodigoRecuperacao, Integer> tentativas = new IdentityHashMap<>();

    public ArmazenamentoCodigosEmMemoria() {
    }

    /** Começa com os códigos já carregados (são copiados para a lista desta classe). */
    public ArmazenamentoCodigosEmMemoria(List<CodigoRecuperacao> carregados) {
        if (carregados != null) {
            for (CodigoRecuperacao codigoRecuperacao : carregados) {
                if (codigoRecuperacao != null) {
                    codigos.add(codigoRecuperacao);
                }
            }
        }
    }

    @Override
    public List<CodigoRecuperacao> listar() {
        return Collections.unmodifiableList(codigos);
    }

    @Override
    public void guardarPedido(CodigoRecuperacao novo) {
        if (novo == null) {
            throw new IllegalArgumentException("O código novo é obrigatório.");
        }
        codigos.add(novo);                      // não falha: a lista é desta classe
    }

    @Override
    public void confirmarPedido(CodigoRecuperacao novo, List<CodigoRecuperacao> anteriores) {
        if (anteriores != null) {
            for (CodigoRecuperacao codigoRecuperacao : anteriores) {
                if (codigoRecuperacao != novo) {
                    codigoRecuperacao.desativar();
                }
            }
        }
    }

    @Override
    public void anularPedido(CodigoRecuperacao novo) {
        for (int i = codigos.size() - 1; i >= 0; i--) {
            if (codigos.get(i) == novo) {
                codigos.remove(i);
            }
        }
        tentativas.remove(novo);
    }

    @Override
    public int registarTentativaFalhada(CodigoRecuperacao codigo) {
        Integer atual = tentativas.get(codigo);
        int total = atual == null ? 1 : atual + 1;
        tentativas.put(codigo, total);
        return total;
    }
}
