public class TestarListagensAtivasMovimentosRubricas {
    public static void main(String[] args) {
        TestesRondaUtil.executar("Teste — despesas recorrentes, rubricas e integrações", () -> {
            TestesRondaUtil.listarAtivos("com.gestaofinanceira.dao.movimentos.DespesaRecorrenteDaoImpl", "listarAtivas", "isAtiva");
            TestesRondaUtil.listarAtivos("com.gestaofinanceira.dao.rubrica.RubricaDaoImpl", "listarAtivas", "isAtivo");
            TestesRondaUtil.listarAtivos("com.gestaofinanceira.dao.integracao.ConfiguracaoApiDaoImpl", "listarAtivas", "isAtivo");
            TestesRondaUtil.consulta("com.gestaofinanceira.dao.integracao.ConfiguracaoServicoEmailDaoImpl", "procurarAtiva", new Class<?>[]{});
        });
    }
}
