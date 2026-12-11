package com.gestaofinanceira.seguranca;

/**
 * Vista IMUTÁVEL do estado de uma conta, obtida do registo de confiança.
 *
 * <p>Os serviços só recebem esta vista, nunca o {@code Utilizador} interno. Assim, mesmo quem
 * tenha uma sessão válida não consegue alterar a conta (tipo, estado, palavra-passe) através
 * do que lhe foi devolvido.
 */
public record ContaAutenticada(
        Long id,
        String nome,
        String email,
        boolean ativa,
        boolean bloqueada,
        boolean administrador
) {
    /** Só uma conta ativa, não bloqueada e de tipo Administrador pode administrar. */
    public boolean podeAdministrar() {
        return ativa && !bloqueada && administrador;
    }
}