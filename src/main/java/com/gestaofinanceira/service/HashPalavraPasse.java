package com.gestaofinanceira.service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Guarda o algoritmo, as iterações, o salt e o hash em quatro campos separados por $. */
final class HashPalavraPasse {

    private static final String ALGORITMO_HASH = "PBKDF2WithHmacSHA256";
    private static final String PREFIXO_HASH = "pbkdf2_sha256";
    private static final int ITERACOES_HASH = 100_000;
    private static final int MAX_ITERACOES_HASH = 1_000_000;
    private static final int TAMANHO_SALT_BYTES = 16;
    private static final int TAMANHO_CHAVE_BITS = 256;
    private static final int MAX_TAMANHO_HASH_BYTES = 64;
    private static final SecureRandom GERADOR_ALEATORIO = new SecureRandom();

    private HashPalavraPasse() {
    }

    // Cada registo recebe um salt aleatório, mesmo quando duas pessoas escolhem a mesma palavra-passe.
    static String gerar(String palavraPasse) {
        byte[] salt = new byte[TAMANHO_SALT_BYTES];
        GERADOR_ALEATORIO.nextBytes(salt);
        byte[] hash = calcularPbkdf2(
                palavraPasse.toCharArray(),
                salt,
                ITERACOES_HASH,
                TAMANHO_CHAVE_BITS
        );
        return PREFIXO_HASH
                + "$" + ITERACOES_HASH
                + "$" + Base64.getEncoder().encodeToString(salt)
                + "$" + Base64.getEncoder().encodeToString(hash);
    }

    // Para verificar, usamos o salt e o número de iterações guardados com a conta.
    static boolean verificar(String palavraPasseTexto, String hashGuardado) {
        if (palavraPasseTexto == null || hashGuardado == null || hashGuardado.isEmpty()) {
            return false;
        }
        String[] partes = hashGuardado.split("\\$", -1);
        if (partes.length != 4 || !PREFIXO_HASH.equals(partes[0])) {
            return false;
        }
        try {
            int iteracoes = Integer.parseInt(partes[1]);
            if (iteracoes <= 0 || iteracoes > MAX_ITERACOES_HASH) {
                return false;
            }
            byte[] salt = Base64.getDecoder().decode(partes[2]);
            byte[] hashEsperado = Base64.getDecoder().decode(partes[3]);
            if (salt.length == 0 || hashEsperado.length == 0 || hashEsperado.length > MAX_TAMANHO_HASH_BYTES) {
                return false;
            }
            byte[] hashCalculado = calcularPbkdf2(
                    palavraPasseTexto.toCharArray(),
                    salt,
                    iteracoes,
                    hashEsperado.length * 8
            );
            return MessageDigest.isEqual(hashEsperado, hashCalculado);
        } catch (IllegalArgumentException erro) {
            return false;
        }
    }

    private static byte[] calcularPbkdf2(char[] palavraPasse, byte[] salt, int iteracoes, int tamanhoBits) {
        PBEKeySpec parametros = new PBEKeySpec(palavraPasse, salt, iteracoes, tamanhoBits);
        try {
            SecretKeyFactory fabricaDeChaves = SecretKeyFactory.getInstance(ALGORITMO_HASH);
            return fabricaDeChaves.generateSecret(parametros).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException erro) {
            throw new IllegalStateException("Erro ao calcular o hash da palavra-passe.", erro);
        } finally {
            parametros.clearPassword();
        }
    }
}
