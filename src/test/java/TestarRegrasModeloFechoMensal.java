import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.fechomensal.FechoMensal;

import java.time.LocalDateTime;

/** Testes unitários das validações do modelo FechoMensal. Não altera a BD. */
public class TestarRegrasModeloFechoMensal {
    public static void main(String[] args) {
        TestesRondaUtil.executar("Ronda 5 — regras do modelo Fecho Mensal", () -> {
            LocalDateTime fecho = LocalDateTime.of(2026, 5, 31, 23, 59);
            FechoMensal normal = new FechoMensal(new Agregado("Agregado de teste"), 2026, 5, fecho);
            if (normal.isReaberto() || !normal.isBloqueado()) throw new AssertionError("Um fecho sem data de reabertura deveria permanecer bloqueado.");
            normal.setDataReabertura(fecho.plusDays(1));
            if (!normal.isReaberto() || normal.isBloqueado()) throw new AssertionError("O fecho deveria ficar reaberto após definir uma data válida.");

            esperarExcecao(IllegalArgumentException.class,
                    () -> new FechoMensal(new Agregado("Agregado inválido"), 1999, 1, fecho),
                    "O ano fora do intervalo permitido deveria ser rejeitado.");
            esperarExcecao(IllegalArgumentException.class,
                    () -> new FechoMensal(new Agregado("Agregado inválido"), 2026, 13, fecho),
                    "O mês fora do intervalo 1-12 deveria ser rejeitado.");
            esperarExcecao(IllegalArgumentException.class,
                    () -> normal.setDataReabertura(fecho.minusSeconds(1)),
                    "A data de reabertura não pode anteceder a data de fecho.");
            System.out.println("OK — estado bloqueado/reaberto e validações de ano, mês e datas verificadas.");
        });
    }

    private static void esperarExcecao(Class<? extends Throwable> tipo, Runnable acao, String erro) {
        try { acao.run(); }
        catch (Throwable t) { if (tipo.isInstance(t)) return; throw new AssertionError(erro + " Exceção recebida: " + t, t); }
        throw new AssertionError(erro);
    }
}
