public class TestarListagensAtivasAgregadosConvitesFornecedores {
    public static void main(String[] args) {
        TestesRondaUtil.executar("Teste — estados ativos, convites e fornecedores", () -> {
            TestesRondaUtil.listarAtivos("com.gestaofinanceira.dao.agregado.AgregadoDaoImpl", "listarAtivos", "isAtivo");
            TestesRondaUtil.listarAtivos("com.gestaofinanceira.dao.convite.EstadoConviteDaoImpl", "listarAtivos", "isAtivo");
            String fornecedor = "com.gestaofinanceira.dao.fornecedor.FornecedorDaoImpl";
            TestesRondaUtil.listarAtivos(fornecedor, "listarAtivos", "isAtivo");
            TestesRondaUtil.consulta(fornecedor, "listarPorValidacao", new Class<?>[]{boolean.class}, true);
            TestesRondaUtil.consulta(fornecedor, "listarPorValidacao", new Class<?>[]{boolean.class}, false);
        });
    }
}
