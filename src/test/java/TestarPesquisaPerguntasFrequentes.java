import com.gestaofinanceira.dao.Ajuda_e_Suporte.PerguntaFrequenteDao;
import com.gestaofinanceira.dao.Ajuda_e_Suporte.PerguntaFrequenteDaoImpl;
import com.gestaofinanceira.model.ajudaesuporte.PerguntaFrequente;
import java.util.List;

/** Confirma que a pesquisa encontra texto presente na pergunta ou na resposta. */
public class TestarPesquisaPerguntasFrequentes {
    public static void main(String[] args) {
        TestesRondaUtil.executar("Ronda 4 — pesquisa textual de perguntas frequentes", () -> {
            PerguntaFrequenteDao dao = new PerguntaFrequenteDaoImpl();
            List<PerguntaFrequente> existentes = dao.listarTodos();
            PerguntaFrequente amostra = existentes.stream().filter(PerguntaFrequente::isAtivo).findFirst().orElse(null);
            if (amostra == null) {
                System.out.println("IGNORADO — não existem perguntas frequentes ativas para pesquisar.");
                return;
            }
            String texto = escolherTermo(amostra.getPergunta());
            List<PerguntaFrequente> resultados = dao.pesquisarPorTexto(texto);
            if (resultados.isEmpty()) throw new AssertionError("A pesquisa não encontrou a pergunta usada como origem. Termo: " + texto);
            for (PerguntaFrequente resultado : resultados) {
                if (!resultado.isAtivo()) throw new AssertionError("A pesquisa devolveu uma pergunta inativa.");
                if (!resultado.contemTexto(texto)) throw new AssertionError("A pesquisa devolveu um resultado sem o termo pesquisado.");
            }
            System.out.println("OK pesquisarPorTexto — termo '" + texto + "', " + resultados.size() + " resultado(s) válidos.");
        });
    }

    private static String escolherTermo(String pergunta) {
        for (String palavra : pergunta.trim().split("\\s+")) {
            String limpa = palavra.replaceAll("^[^\\p{L}\\p{N}]+|[^\\p{L}\\p{N}]+$", "");
            if (limpa.length() >= 3) return limpa;
        }
        return pergunta.trim().substring(0, Math.min(1, pergunta.trim().length()));
    }
}
