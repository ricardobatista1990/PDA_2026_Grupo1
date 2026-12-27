import com.gestaofinanceira.model.utilizador.CodigoRecuperacao;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.time.LocalDateTime;

/** Testes unitários das regras de validade e das transições de estado do código. Não usa a BD. */
public class TestarRegrasModeloCodigoRecuperacao {
    public static void main(String[] args) {
        TestesRondaUtil.executar("Ronda 5 — regras do modelo Código de Recuperação", () -> {
            LocalDateTime agora = LocalDateTime.now();
            Utilizador utilizador = new Utilizador();
            CodigoRecuperacao valido = new CodigoRecuperacao(utilizador, "hash-teste-abc", agora.plusMinutes(10));
            if (!valido.isValido(agora)) throw new AssertionError("Um código ativo, por usar e dentro do prazo deveria ser válido.");
            if (valido.isExpirado(agora)) throw new AssertionError("O código não deveria estar expirado.");
            valido.marcarComoUsado(agora);
            if (!valido.isUsado() || valido.isValido(agora)) throw new AssertionError("O código usado não ficou corretamente inválido.");
            esperarExcecao(IllegalStateException.class, () -> valido.marcarComoUsado(agora), "Não deveria ser possível usar o código duas vezes.");

            CodigoRecuperacao expirado = new CodigoRecuperacao(new Utilizador(), "hash-expirado", agora.minusMinutes(1));
            if (!expirado.isExpirado(agora) || expirado.isValido(agora)) throw new AssertionError("O código expirado deveria ser inválido.");
            esperarExcecao(IllegalStateException.class, () -> expirado.marcarComoUsado(agora), "Não deveria ser possível usar um código expirado.");

            CodigoRecuperacao cancelado = new CodigoRecuperacao(new Utilizador(), "hash-cancelado", agora.plusMinutes(10));
            cancelado.desativar();
            if (cancelado.isValido(agora)) throw new AssertionError("Um código cancelado não pode ser válido.");
            esperarExcecao(IllegalStateException.class, () -> cancelado.setAtivo(true), "Um código cancelado não pode ser reativado.");
            System.out.println("OK — validade, expiração, utilização única e cancelamento verificados.");
        });
    }

    private static void esperarExcecao(Class<? extends Throwable> tipo, Runnable acao, String erro) {
        try { acao.run(); }
        catch (Throwable t) { if (tipo.isInstance(t)) return; throw new AssertionError(erro + " Exceção recebida: " + t, t); }
        throw new AssertionError(erro);
    }
}
