package com.gestaofinanceira.seguranca;

/**
 * Verificação de palavra-passe fornecida pelo módulo de login (ex.: bcrypt/Argon2, com sal).
 * O registo não compara hashes diretamente, porque hashes com sal nunca são iguais.
 */
@FunctionalInterface
public interface VerificadorPalavraPasse {
    /**
     * @param palavraPasseClara palavra-passe introduzida
     * @param hashGuardado      hash guardado na conta
     * @return true se a palavra-passe corresponde ao hash
     */
    boolean corresponde(String palavraPasseClara, String hashGuardado);
}