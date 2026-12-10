import com.gestaofinanceira.dao.Ajuda_e_Suporte.PerguntaFrequenteDaoImpl;
import com.gestaofinanceira.dao.utilizador.CodigoRecuperacaoDaoImpl;
import java.util.Optional;

/** Verifica que consultas sem correspondências devolvem coleções/opcionais vazios, nunca null. */
public class TestarConsultasSemResultados {
    public static void main(String[] args) {
        TestesRondaUtil.executar("Ronda 4 — consultas sem resultados", () -> {
            PerguntaFrequenteDaoImpl perguntas = new PerguntaFrequenteDaoImpl();
            if (perguntas.pesquisarPorTexto("__termo_de_teste_sem_correspondencia_9f31c7__") == null)
                throw new AssertionError("pesquisarPorTexto devolveu null.");
            if (!perguntas.pesquisarPorTexto("__termo_de_teste_sem_correspondencia_9f31c7__").isEmpty())
                throw new AssertionError("A pesquisa textual encontrou inesperadamente um resultado.");
            if (!perguntas.listarPorCategoria(0L).isEmpty())
                throw new AssertionError("listarPorCategoria deveria devolver uma lista vazia para o ID 0.");

            CodigoRecuperacaoDaoImpl codigos = new CodigoRecuperacaoDaoImpl();
            if (!codigos.listarPorUtilizador(0L).isEmpty())
                throw new AssertionError("listarPorUtilizador deveria devolver uma lista vazia para o ID 0.");
            Optional<?> ultimo = codigos.procurarUltimoValidoPorUtilizador(0L);
            if (ultimo == null || ultimo.isPresent())
                throw new AssertionError("procurarUltimoValidoPorUtilizador deveria devolver Optional.empty().");
            System.out.println("OK — consultas sem correspondências devolvem resultados vazios de forma consistente.");
        });
    }
}
