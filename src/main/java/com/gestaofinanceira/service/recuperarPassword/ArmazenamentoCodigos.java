package com.gestaofinanceira.service.recuperarPassword;

import com.gestaofinanceira.model.utilizador.CodigoRecuperacao;

import java.util.List;

/**
 * Contrato de armazenamento dos códigos de recuperação (tabela {@code codigo_recuperacao}).
 * <p>
 * Hoje é usado {@link ArmazenamentoCodigosEmMemoria}. Quando existir o DAO, basta outra classe
 * que implemente esta interface, cumprindo as mesmas regras.
 * <p>
 * Um pedido passa por estes passos (com base de dados: uma só transação, do guardar ao confirmar):
 * <ol>
 *   <li>{@link #guardarPedido}: guarda o código novo. <b>Tudo ou nada</b>: se lançar uma exceção,
 *       nada ficou guardado;</li>
 *   <li>o serviço envia o e-mail;</li>
 *   <li>se o e-mail foi enviado, {@link #confirmarPedido} desativa os códigos anteriores;
 *       se falhou, {@link #anularPedido} retira o código novo (e os anteriores continuam a valer).</li>
 * </ol>
 * Os anteriores só são desativados depois do envio, porque um código desativado não pode voltar
 * a ser ativado ({@code CodigoRecuperacao.setAtivo}).
 */
public interface ArmazenamentoCodigos {

    /** Todos os códigos guardados (só para ler). */
    List<CodigoRecuperacao> listar();

    /**
     * Passo 1: guarda o código novo.
     *
     * @throws RuntimeException se não for possível guardar; nesse caso nada ficou guardado
     */
    void guardarPedido(CodigoRecuperacao novo);

    /**
     * Passo 3 (e-mail enviado): desativa os códigos anteriores do mesmo utilizador,
     * para só o último servir.
     */
    void confirmarPedido(CodigoRecuperacao novo, List<CodigoRecuperacao> anteriores);

    /**
     * Passo 3 (e-mail falhou): retira o código novo. Os anteriores não foram mexidos.
     */
    void anularPedido(CodigoRecuperacao novo);

    /**
     * Soma uma tentativa errada a este código e devolve o total de tentativas erradas.
     * <p>
     * Com base de dados precisa de uma coluna para o contador (por exemplo
     * {@code tentativas_falhadas} em {@code codigo_recuperacao}), que o SQL ainda não tem.
     */
    int registarTentativaFalhada(CodigoRecuperacao codigo);
}
