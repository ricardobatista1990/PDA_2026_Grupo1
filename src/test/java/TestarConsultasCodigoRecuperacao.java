import com.gestaofinanceira.dao.utilizador.CodigoRecuperacaoDao;
import com.gestaofinanceira.dao.utilizador.CodigoRecuperacaoDaoImpl;
import com.gestaofinanceira.model.utilizador.CodigoRecuperacao;

import java.util.List;
import java.util.Optional;

/** Testes de leitura das consultas específicas de códigos de recuperação. */
public class TestarConsultasCodigoRecuperacao {
    public static void main(String[] args) {
        TestesRondaUtil.executar("Ronda 4 — consultas de códigos de recuperação", () -> {
            CodigoRecuperacaoDao dao = new CodigoRecuperacaoDaoImpl();
            List<CodigoRecuperacao> todos = dao.listarTodos();
            if (todos.isEmpty()) {
                System.out.println("IGNORADO — não existem códigos de recuperação na base de dados.");
                return;
            }
            CodigoRecuperacao amostra = todos.get(0);
            Long utilizadorId = amostra.getUtilizadorId();
            if (utilizadorId == null) throw new AssertionError("O código não tem utilizador associado.");

            List<CodigoRecuperacao> porUtilizador = dao.listarPorUtilizador(utilizadorId);
            for (CodigoRecuperacao codigo : porUtilizador) {
                if (!utilizadorId.equals(codigo.getUtilizadorId()))
                    throw new AssertionError("listarPorUtilizador devolveu um código de outro utilizador.");
            }
            for (int i = 1; i < porUtilizador.size(); i++) {
                if (porUtilizador.get(i - 1).getId() < porUtilizador.get(i).getId())
                    throw new AssertionError("Os códigos não estão ordenados por ID decrescente.");
            }

            Optional<CodigoRecuperacao> ultimoValido = dao.procurarUltimoValidoPorUtilizador(utilizadorId);
            if (ultimoValido.isPresent()) {
                CodigoRecuperacao codigo = ultimoValido.get();
                if (!utilizadorId.equals(codigo.getUtilizadorId())) throw new AssertionError("O último código válido pertence a outro utilizador.");
                if (!codigo.isAtivo() || codigo.isUsado())
                    throw new AssertionError("A consulta devolveu um código inativo ou já utilizado.");
                System.out.println("OK procurarUltimoValidoPorUtilizador — encontrou um código válido.");
            } else {
                System.out.println("OK procurarUltimoValidoPorUtilizador — não existe código válido para este utilizador.");
            }
            System.out.println("OK listarPorUtilizador — " + porUtilizador.size() + " registo(s), associação e ordenação verificadas.");
        });
    }
}
