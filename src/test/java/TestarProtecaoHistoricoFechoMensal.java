import com.gestaofinanceira.dao.fechomensal.FechoMensalDaoImpl;

/** Confirma que a API impede a eliminação de um registo de auditoria. Não altera a BD. */
public class TestarProtecaoHistoricoFechoMensal {
    public static void main(String[] args) {
        TestesRondaUtil.executar("Ronda 5 — proteção do histórico de fechos", () -> {
            FechoMensalDaoImpl dao = new FechoMensalDaoImpl();
            try {
                dao.eliminar(1L);
                throw new AssertionError("A eliminação de um fecho mensal deveria ser recusada.");
            } catch (UnsupportedOperationException esperado) {
                System.out.println("OK — eliminar() recusou a operação, preservando o histórico.");
            }
        });
    }
}
