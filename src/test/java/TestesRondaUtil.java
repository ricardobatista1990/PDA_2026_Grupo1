import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;

/** Utilitário comum às rondas 2 e 3. Só executa consultas de leitura. */
public final class TestesRondaUtil {
    private TestesRondaUtil() {}

    public static Object dao(String classe) throws Exception {
        return Class.forName(classe).getDeclaredConstructor().newInstance();
    }

    public static Object primeiro(String classeDao) throws Exception {
        Object dao = dao(classeDao);
        Object resultado = dao.getClass().getMethod("listarTodos").invoke(dao);
        List<?> lista = (List<?>) resultado;
        return lista.isEmpty() ? null : lista.get(0);
    }

    public static Object ler(Object objeto, String getter) throws Exception {
        if (objeto == null) return null;
        return objeto.getClass().getMethod(getter).invoke(objeto);
    }

    public static Long id(Object objeto, String getterRelacao) throws Exception {
        Object relacionado = ler(objeto, getterRelacao);
        if (relacionado instanceof Number n) return n.longValue();
        Object id = ler(relacionado, "getId");
        return id == null ? null : ((Number) id).longValue();
    }

    public static void consulta(String classeDao, String metodo, Class<?>[] tipos, Object... args) throws Exception {
        Object dao = dao(classeDao);
        Method m = dao.getClass().getMethod(metodo, tipos);
        Object resultado = m.invoke(dao, args);
        if (resultado == null) throw new AssertionError(metodo + " devolveu null");
        if (resultado instanceof List<?> lista) {
            System.out.println("OK " + metodo + " — registos: " + lista.size());
        } else if (resultado instanceof Optional<?> optional) {
            System.out.println("OK " + metodo + " — encontrado: " + optional.isPresent());
        } else {
            System.out.println("OK " + metodo);
        }
    }

    public static void consultaSeExiste(Object amostra, String descricao, String classeDao,
            String metodo, Class<?>[] tipos, Object... args) throws Exception {
        if (amostra == null) {
            System.out.println("IGNORADO " + descricao + " — não existem registos de origem na tabela.");
            return;
        }
        consulta(classeDao, metodo, tipos, args);
    }

    public static void listarAtivos(String classeDao, String metodo, String getterAtivo) throws Exception {
        Object dao = dao(classeDao);
        List<?> lista = (List<?>) dao.getClass().getMethod(metodo).invoke(dao);
        for (Object registo : lista) {
            Object ativo = ler(registo, getterAtivo);
            if (!(ativo instanceof Boolean) || !((Boolean) ativo)) {
                throw new AssertionError(metodo + " devolveu um registo não ativo ou sem indicador booleano: " + registo);
            }
        }
        System.out.println("OK " + metodo + " — " + lista.size() + " registo(s), todos ativos.");
    }

    public static void executar(String titulo, RunnableComErro bloco) {
        System.out.println("\n=== " + titulo + " ===");
        try { bloco.run(); }
        catch (Exception e) {
            System.out.println("ERRO: " + e.getMessage());
            e.printStackTrace();
            throw new RuntimeException(e);
        }
    }

    @FunctionalInterface public interface RunnableComErro { void run() throws Exception; }
}
