import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.EntidadeIdentificavel;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

import com.gestaofinanceira.dao.integracao.ConfiguracaoApiDaoImpl;
import com.gestaofinanceira.dao.rubrica.RubricaDaoImpl;

public class TestarProcuraPorNome {
    private static int sucesso = 0;
    private static int falhas = 0;
    private static int ignorados = 0;

    public static void main(String[] args) {
        System.out.println("==============================================");
        System.out.println(" TESTARPROCURAPORNOME ");
        System.out.println(" Operacao: APENAS LEITURA");
        System.out.println("==============================================");

        ConfiguracaoApiDaoImpl d1 = new ConfiguracaoApiDaoImpl();
        testar("ConfiguracaoApi", d1, e -> e.getNome(), d1::procurarPorNome);
        RubricaDaoImpl d2 = new RubricaDaoImpl();
        testar("Rubrica", d2, e -> e.getNome(), d2::procurarPorNome);

        apresentarResumo();
    }

    private static <T extends EntidadeIdentificavel> void testar(
            String nome,
            GenericDao<T> dao,
            Function<T, String> obterChave,
            Function<String, Optional<T>> pesquisar) {
        System.out.println("\nA testar: " + nome);
        try {
            List<T> registos = dao.listarTodos();
            if (registos == null || registos.isEmpty()) {
                System.out.println("IGNORADO - Sem registos.");
                ignorados++;
                return;
            }
            T selecionado = null;
            String chave = null;
            for (T registo : registos) {
                if (registo == null) continue;
                String valor = obterChave.apply(registo);
                if (valor != null && !valor.trim().isEmpty()) {
                    selecionado = registo;
                    chave = valor;
                    break;
                }
            }
            if (selecionado == null || selecionado.getId() == null) {
                System.out.println("IGNORADO - Sem registo com chave e ID validos.");
                ignorados++;
                return;
            }
            Optional<T> resultado = pesquisar.apply(chave);
            if (resultado != null && resultado.isPresent()
                    && resultado.get().getId() != null
                    && selecionado.getId().equals(resultado.get().getId())) {
                System.out.println("OK - Encontrado: " + chave);
                sucesso++;
            } else {
                System.out.println("ERRO - Pesquisa nao devolveu o registo esperado: " + chave);
                falhas++;
            }
        } catch (Exception e) {
            System.out.println("ERRO - " + nome);
            System.out.println("Tipo: " + e.getClass().getSimpleName());
            System.out.println("Mensagem: " + e.getMessage());
            falhas++;
        }
    }

    private static void apresentarResumo() {
        System.out.println("\n==============================================");
        System.out.println(" RESUMO FINAL");
        System.out.println("==============================================");
        System.out.println("Sucesso:   " + sucesso);
        System.out.println("Falhas:    " + falhas);
        System.out.println("Ignorados: " + ignorados);
        System.out.println("Total:     " + (sucesso + falhas + ignorados));
        System.out.println(falhas == 0
                ? "RESULTADO: SEM ERROS NOS TESTES EXECUTADOS."
                : "RESULTADO: FORAM DETETADAS FALHAS.");
        System.out.println("==============================================");
    }
}
