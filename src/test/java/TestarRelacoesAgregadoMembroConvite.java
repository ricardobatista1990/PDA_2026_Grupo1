import java.util.List;

public class TestarRelacoesAgregadoMembroConvite {
    public static void main(String[] args) {
        TestesRondaUtil.executar("Ronda 2 — agregado, membros e convites", () -> {
            String membroDao = "com.gestaofinanceira.dao.membro.MembroDaoImpl";
            Object membro = TestesRondaUtil.primeiro(membroDao);
            if (membro == null) { System.out.println("Sem membros para testar estas relações."); return; }
            Long agregadoId = TestesRondaUtil.id(membro, "getAgregado");
            Long utilizadorId = TestesRondaUtil.id(membro, "getUtilizador");
            TestesRondaUtil.consultaSeExiste(membro, "membros por agregado", membroDao, "listarPorAgregado", new Class[]{Long.class}, agregadoId);
            TestesRondaUtil.consultaSeExiste(membro, "membros por utilizador", membroDao, "listarPorUtilizador", new Class[]{Long.class}, utilizadorId);
            TestesRondaUtil.consultaSeExiste(membro, "membro ativo por utilizador e agregado", membroDao, "procurarAtivoPorUtilizadorEAgregado", new Class[]{Long.class, Long.class}, utilizadorId, agregadoId);
            TestesRondaUtil.consultaSeExiste(membro, "agregados por utilizador", "com.gestaofinanceira.dao.agregado.AgregadoDaoImpl", "listarPorUtilizador", new Class[]{Long.class}, utilizadorId);
            Object convite = TestesRondaUtil.primeiro("com.gestaofinanceira.dao.convite.ConviteDaoImpl");
            if (convite != null) {
                Long conviteAgregado = (Long) TestesRondaUtil.ler(convite, "getAgregadoId");
                String email = (String) TestesRondaUtil.ler(convite, "getEmail");
                TestesRondaUtil.consulta("com.gestaofinanceira.dao.convite.ConviteDaoImpl", "listarPorAgregado", new Class[]{Long.class}, conviteAgregado);
                TestesRondaUtil.consulta("com.gestaofinanceira.dao.convite.ConviteDaoImpl", "listarPendentesPorEmail", new Class[]{String.class}, email);
            } else System.out.println("IGNORADO convites — tabela sem registos.");
        });
    }
}
