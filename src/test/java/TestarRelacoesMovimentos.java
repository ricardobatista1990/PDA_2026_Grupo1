import java.time.LocalDate;

public class TestarRelacoesMovimentos {
    public static void main(String[] args) {
        TestesRondaUtil.executar("Ronda 2 — movimentos e respetivas relações", () -> {
            String movimentoDao = "com.gestaofinanceira.dao.movimentos.MovimentoDaoImpl";
            Object m = TestesRondaUtil.primeiro(movimentoDao);
            if (m == null) { System.out.println("Sem movimentos para testar estas relações."); return; }
            Long id = (Long) TestesRondaUtil.ler(m, "getId");
            Long agregado = TestesRondaUtil.id(m, "getAgregado");
            Long utilizador = TestesRondaUtil.id(m, "getUtilizador");
            Long rubrica = TestesRondaUtil.id(m, "getRubrica");
            LocalDate data = (LocalDate) TestesRondaUtil.ler(m, "getDataDocumento");
            TestesRondaUtil.consulta(movimentoDao, "listarPorAgregado", new Class<?>[]{Long.class}, agregado);
            TestesRondaUtil.consulta(movimentoDao, "listarPorAgregadoEPeriodo", new Class<?>[]{Long.class, LocalDate.class, LocalDate.class}, agregado, data.withDayOfMonth(1), data.withDayOfMonth(data.lengthOfMonth()));
            TestesRondaUtil.consulta(movimentoDao, "listarPorUtilizador", new Class<?>[]{Long.class}, utilizador);
            TestesRondaUtil.consulta(movimentoDao, "listarPorRubrica", new Class<?>[]{Long.class}, rubrica);
            String dividida = "com.gestaofinanceira.dao.movimentos.DespesaDivididaDaoImpl";
            Object d = TestesRondaUtil.primeiro(dividida);
            if (d != null) {
                TestesRondaUtil.consulta(dividida, "listarPorMovimento", new Class<?>[]{Long.class}, TestesRondaUtil.id(d, "getMovimento"));
                TestesRondaUtil.consulta(dividida, "listarPorUtilizador", new Class<?>[]{Long.class}, TestesRondaUtil.id(d, "getUtilizador"));
            } else System.out.println("IGNORADO despesas divididas — tabela sem registos.");
            String justificacao = "com.gestaofinanceira.dao.justificacaoemotivo.JustificacaoDaoImpl";
            Object j = TestesRondaUtil.primeiro(justificacao);
            if (j != null) TestesRondaUtil.consulta(justificacao, "listarPorMovimento", new Class<?>[]{Long.class}, TestesRondaUtil.id(j, "getMovimento"));
            else System.out.println("IGNORADO justificações — tabela sem registos.");
            TestesRondaUtil.consulta("com.gestaofinanceira.dao.documentopdf.DocumentoPdfDaoImpl", "procurarPorMovimento", new Class<?>[]{Long.class}, id);
        });
    }
}
