import com.gestaofinanceira.dao.fechomensal.FechoMensalDao;
import com.gestaofinanceira.dao.fechomensal.FechoMensalDaoImpl;
import com.gestaofinanceira.model.fechomensal.FechoMensal;

import java.util.List;
import java.util.Optional;

/** Verifica a coerência das consultas de fechos sem modificar os registos. */
public class TestarConsistenciaFechosMensais {
    public static void main(String[] args) {
        TestesRondaUtil.executar("Ronda 4 — consistência das consultas de fechos mensais", () -> {
            FechoMensalDao dao = new FechoMensalDaoImpl();
            List<FechoMensal> todos = dao.listarTodos();
            if (todos.isEmpty()) {
                System.out.println("IGNORADO — não existem fechos mensais na base de dados.");
                return;
            }
            FechoMensal amostra = todos.get(0);
            Long agregadoId = amostra.getAgregadoId();
            List<FechoMensal> porAgregado = dao.listarPorAgregado(agregadoId);
            for (FechoMensal fecho : porAgregado) {
                if (!agregadoId.equals(fecho.getAgregadoId()))
                    throw new AssertionError("listarPorAgregado devolveu um fecho de outro agregado.");
            }
            Optional<FechoMensal> encontrado = dao.procurarPorAgregadoAnoMes(agregadoId, amostra.getAno(), amostra.getMes());
            if (encontrado.isEmpty()) throw new AssertionError("Não foi encontrado o fecho usado como origem.");
            FechoMensal obtido = encontrado.get();
            if (!agregadoId.equals(obtido.getAgregadoId()) || !amostra.getAno().equals(obtido.getAno()) || !amostra.getMes().equals(obtido.getMes()))
                throw new AssertionError("procurarPorAgregadoAnoMes devolveu um fecho com dados diferentes dos critérios.");
            System.out.println("OK — as consultas por agregado e por agregado/ano/mês respeitam os critérios.");
        });
    }
}
