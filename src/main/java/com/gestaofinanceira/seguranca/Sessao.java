package com.gestaofinanceira.seguranca;

/**
 * Credencial opaca de uma sessão autenticada.
 *
 * <p>Só o {@link RegistoSessoes} cria instâncias (construtor de pacote). O chamador não
 * consegue fabricar uma sessão válida: não tem como escolher o token, e um token inventado
 * não existe no registo. Os serviços NUNCA aceitam um {@code Utilizador} como prova de
 * identidade; recebem apenas esta credencial e resolvem-na no registo.
 */
public final class Sessao {

    private final String token;

    Sessao(String token) {
        this.token = token;
    }

    String token() {
        return token;
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof Sessao outra && token.equals(outra.token);
    }

    @Override
    public int hashCode() {
        return token.hashCode();
    }

    /** Não expõe o token, para não aparecer em logs. */
    @Override
    public String toString() {
        return "Sessao[ativa]";
    }
}