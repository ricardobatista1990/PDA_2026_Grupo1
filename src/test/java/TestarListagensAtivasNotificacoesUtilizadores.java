public class TestarListagensAtivasNotificacoesUtilizadores {
    public static void main(String[] args) {
        TestesRondaUtil.executar("Teste — notificações e utilizadores", () -> {
            TestesRondaUtil.listarAtivos("com.gestaofinanceira.dao.notificacao.TemplateNotificacaoDaoImpl", "listarAtivos", "isAtivo");
            TestesRondaUtil.listarAtivos("com.gestaofinanceira.dao.notificacao.TipoNotificacaoDaoImpl", "listarAtivos", "isAtivo");
            TestesRondaUtil.listarAtivos("com.gestaofinanceira.dao.utilizador.TipoUtilizadorDaoImpl", "listarAtivos", "isAtivo");
            TestesRondaUtil.listarAtivos("com.gestaofinanceira.dao.utilizador.UtilizadorDaoImpl", "listarAtivos", "isAtivo");
        });
    }
}
