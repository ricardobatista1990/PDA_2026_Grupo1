public class TestarRelacoesOrcamento {
    public static void main(String[] args) {
        TestesRondaUtil.executar("Ronda 2 — orçamentos, linhas e objetivos", () -> {
            String orcDao = "com.gestaofinanceira.dao.orcamento.OrcamentoAnualDaoImpl";
            Object o = TestesRondaUtil.primeiro(orcDao);
            if (o == null) { System.out.println("Sem orçamentos para testar estas relações."); return; }
            Long orcId = (Long) TestesRondaUtil.ler(o, "getId");
            Long agregadoId = TestesRondaUtil.id(o, "getAgregado");
            int ano = ((Number) TestesRondaUtil.ler(o, "getAno")).intValue();
            TestesRondaUtil.consulta(orcDao, "procurarPorAgregadoEAno", new Class[]{Long.class, int.class}, agregadoId, ano);
            TestesRondaUtil.consulta(orcDao, "listarPorAgregado", new Class[]{Long.class}, agregadoId);
            String linhaDao = "com.gestaofinanceira.dao.orcamento.LinhaOrcamentoDaoImpl";
            Object linha = TestesRondaUtil.primeiro(linhaDao);
            if (linha != null) {
                Long linhaOrcId = TestesRondaUtil.id(linha, "getOrcamentoAnual");
                Long rubricaId = TestesRondaUtil.id(linha, "getRubrica");
                TestesRondaUtil.consulta(linhaDao, "listarPorOrcamento", new Class[]{Long.class}, linhaOrcId);
                TestesRondaUtil.consulta(linhaDao, "procurarPorOrcamentoERubrica", new Class[]{Long.class, Long.class}, linhaOrcId, rubricaId);
            } else System.out.println("IGNORADO linhas de orçamento — tabela sem registos.");
            String objetivoDao = "com.gestaofinanceira.dao.Objetivo_Poupanca.ObjetivoPoupancaDaoImpl";
            Object objetivo = TestesRondaUtil.primeiro(objetivoDao);
            if (objetivo != null) {
                Long objetivoOrc = TestesRondaUtil.id(objetivo, "getOrcamentoAnual");
                TestesRondaUtil.consulta(objetivoDao, "listarPorOrcamento", new Class[]{Long.class}, objetivoOrc);
                TestesRondaUtil.consulta(objetivoDao, "listarAtivosPorOrcamento", new Class[]{Long.class}, objetivoOrc);
            } else System.out.println("IGNORADO objetivos de poupança — tabela sem registos.");
        });
    }
}
