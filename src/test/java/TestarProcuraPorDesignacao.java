import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.EntidadeIdentificavel;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

import com.gestaofinanceira.dao.agregado.PapelAgregadoDaoImpl;
import com.gestaofinanceira.dao.convite.EstadoConviteDaoImpl;
import com.gestaofinanceira.dao.Justificacao_e_Motivo.MotivoJustificacaoDaoImpl;
import com.gestaofinanceira.dao.membro.EstadoParticipacaoDaoImpl;
import com.gestaofinanceira.dao.membro.TipoTrabalhadorDaoImpl;
import com.gestaofinanceira.dao.movimentos.EstadoDespesaDivididaDaoImpl;
import com.gestaofinanceira.dao.movimentos.PeriodicidadeDaoImpl;
import com.gestaofinanceira.dao.notificacao.TipoNotificacaoDaoImpl;
import com.gestaofinanceira.dao.rubrica.TipoRubricaDaoImpl;
import com.gestaofinanceira.dao.utilizador.TipoUtilizadorDaoImpl;

public class TestarProcuraPorDesignacao {
    private static int sucesso = 0;
    private static int falhas = 0;
    private static int ignorados = 0;

    public static void main(String[] args) {
        System.out.println("==============================================");
        System.out.println(" TESTARPROCURAPORDESIGNACAO ");
        System.out.println(" Operacao: APENAS LEITURA");
        System.out.println("==============================================");

        PapelAgregadoDaoImpl d1 = new PapelAgregadoDaoImpl();
        testar("PapelAgregado", d1, e -> e.getDesignacao(), d1::procurarPorDesignacao);
        EstadoConviteDaoImpl d2 = new EstadoConviteDaoImpl();
        testar("EstadoConvite", d2, e -> e.getDesignacao(), d2::procurarPorDesignacao);
        MotivoJustificacaoDaoImpl d3 = new MotivoJustificacaoDaoImpl();
        testar("MotivoJustificacao", d3, e -> e.getDesignacao(), d3::procurarPorDesignacao);
        EstadoParticipacaoDaoImpl d4 = new EstadoParticipacaoDaoImpl();
        testar("EstadoParticipacao", d4, e -> e.getDesignacao(), d4::procurarPorDesignacao);
        TipoTrabalhadorDaoImpl d5 = new TipoTrabalhadorDaoImpl();
        testar("TipoTrabalhador", d5, e -> e.getDesignacao(), d5::procurarPorDesignacao);
        EstadoDespesaDivididaDaoImpl d6 = new EstadoDespesaDivididaDaoImpl();
        testar("EstadoDespesaDividida", d6, e -> e.getDesignacao(), d6::procurarPorDesignacao);
        PeriodicidadeDaoImpl d7 = new PeriodicidadeDaoImpl();
        testar("Periodicidade", d7, e -> e.getDesignacao(), d7::procurarPorDesignacao);
        TipoNotificacaoDaoImpl d8 = new TipoNotificacaoDaoImpl();
        testar("TipoNotificacao", d8, e -> e.getDesignacao(), d8::procurarPorDesignacao);
        TipoRubricaDaoImpl d9 = new TipoRubricaDaoImpl();
        testar("TipoRubrica", d9, e -> e.getDesignacao(), d9::procurarPorDesignacao);
        TipoUtilizadorDaoImpl d10 = new TipoUtilizadorDaoImpl();
        testar("TipoUtilizador", d10, e -> e.getDesignacao(), d10::procurarPorDesignacao);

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
