package com.gestaofinanceira.service.gerirConvites;

import java.util.ArrayList;
import java.util.List;

/**
 * Regista o que uma operação já acrescentou às listas, para o poder desfazer se um passo
 * seguinte falhar (por exemplo, o envio do e-mail). Funciona como uma pequena transação.
 * <p>
 * Uso:
 * <pre>
 * AlteracoesPendentes alteracoes = new AlteracoesPendentes();
 * try {
 *     alteracoes.acrescentar(convites, convite);   // se a lista não aceitar, falha aqui
 *     email.enviar(...);                            // se falhar, desfaz-se o acrescentar
 * } catch (RuntimeException e) {
 *     alteracoes.desfazer();
 *     throw e;
 * }
 * </pre>
 */
final class AlteracoesPendentes {

    private final List<List<?>> listas = new ArrayList<>();
    private final List<Object> itens = new ArrayList<>();

    /** Acrescenta o item à lista e regista-o. Se a lista recusar, nada fica registado. */
    <T> void acrescentar(List<T> lista, T item) {
        lista.add(item);
        listas.add(lista);
        itens.add(item);
    }

    /** Retira, pela ordem inversa, tudo o que foi acrescentado (pelo próprio objeto, não pelo equals). */
    void desfazer() {
        for (int i = itens.size() - 1; i >= 0; i--) {
            List<?> lista = listas.get(i);
            Object item = itens.get(i);
            for (int j = lista.size() - 1; j >= 0; j--) {
                if (lista.get(j) == item) {
                    lista.remove(j);
                    break;
                }
            }
        }
        listas.clear();
        itens.clear();
    }
}
