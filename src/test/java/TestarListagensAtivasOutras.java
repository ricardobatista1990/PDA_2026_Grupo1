public class TestarListagensAtivasOutras {
    public static void main(String[] args) {
        TestesRondaUtil.executar("Teste — categorias de ajuda e objetivos ativos", () -> {
            TestesRondaUtil.consulta("com.gestaofinanceira.dao.ajudaesuporte.CategoriaAjudaDaoImpl", "listarTopoAtivas", new Class<?>[]{});
            String objetivoDao = "com.gestaofinanceira.dao.objetivopoupanca.ObjetivoPoupancaDaoImpl";
            Object objetivo = TestesRondaUtil.primeiro(objetivoDao);
            if (objetivo == null) {
                System.out.println("IGNORADO objetivos ativos — tabela sem registos.");
            } else {
                Long orcamentoId = TestesRondaUtil.id(objetivo, "getOrcamentoAnual");
                TestesRondaUtil.consulta(objetivoDao, "listarAtivosPorOrcamento", new Class<?>[]{Long.class}, orcamentoId);
            }
        });
    }
}
