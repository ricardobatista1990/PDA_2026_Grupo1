import com.gestaofinanceira.dao.fechomensal.FechoMensalDao;
import com.gestaofinanceira.dao.fechomensal.FechoMensalDaoImpl;
import com.gestaofinanceira.model.fechomensal.FechoMensal;

import java.util.List;

/** Testa a idempotência de reabrir apenas num fecho já reaberto; não altera dados. */
public class TestarReaberturaFechoJaReaberto {
    public static void main(String[] args) {
        TestesRondaUtil.executar("Ronda 5 — reabertura repetida sem alterações", () -> {
            FechoMensalDao dao = new FechoMensalDaoImpl();
            List<FechoMensal> fechos = dao.listarTodos();
            FechoMensal jaReaberto = fechos.stream().filter(FechoMensal::isReaberto).findFirst().orElse(null);
            if (jaReaberto == null) {
                System.out.println("IGNORADO — não existe um fecho já reaberto; não foi alterado nenhum registo.");
                return;
            }
            boolean resultado = dao.reabrir(jaReaberto.getId());
            if (resultado) throw new AssertionError("A segunda reabertura não deveria atualizar um fecho já reaberto.");
            FechoMensal depois = dao.procurarPorId(jaReaberto.getId()).orElseThrow(() -> new AssertionError("O fecho deixou de existir."));
            if (depois.getDataReabertura() == null) throw new AssertionError("A data de reabertura foi perdida.");
            System.out.println("OK — reabrir() não voltou a alterar um fecho já reaberto.");
        });
    }
}
