public class TestarRelacoesComplementares {
    public static void main(String[] args) {
        TestesRondaUtil.executar("Ronda 2 — fechos, alertas e ajuda", () -> {
            String fechoDao = "com.gestaofinanceira.dao.fechomensal.FechoMensalDaoImpl";
            Object f = TestesRondaUtil.primeiro(fechoDao);
            if (f != null) {
                Long agregado = TestesRondaUtil.id(f, "getAgregado");
                int ano = ((Number) TestesRondaUtil.ler(f, "getAno")).intValue();
                int mes = ((Number) TestesRondaUtil.ler(f, "getMes")).intValue();
                TestesRondaUtil.consulta(fechoDao, "listarPorAgregado", new Class<?>[]{Long.class}, agregado);
                TestesRondaUtil.consulta(fechoDao, "procurarPorAgregadoAnoMes", new Class<?>[]{Long.class, int.class, int.class}, agregado, ano, mes);
            } else System.out.println("IGNORADO fechos mensais — tabela sem registos.");
            String alertaDao = "com.gestaofinanceira.dao.alertas.ConfiguracaoAlertasDaoImpl";
            Object alerta = TestesRondaUtil.primeiro(alertaDao);
            if (alerta != null) TestesRondaUtil.consulta(alertaDao, "procurarPorMembro", new Class<?>[]{Long.class}, TestesRondaUtil.id(alerta, "getMembro"));
            else System.out.println("IGNORADO configurações de alertas — tabela sem registos.");
            String perguntaDao = "com.gestaofinanceira.dao.ajudaesuporte.PerguntaFrequenteDaoImpl";
            Object pergunta = TestesRondaUtil.primeiro(perguntaDao);
            if (pergunta != null) TestesRondaUtil.consulta(perguntaDao, "listarPorCategoria", new Class<?>[]{Long.class}, TestesRondaUtil.id(pergunta, "getCategoria"));
            else System.out.println("IGNORADO perguntas frequentes — tabela sem registos.");
            String categoriaDao = "com.gestaofinanceira.dao.ajudaesuporte.CategoriaAjudaDaoImpl";
            Object categoria = TestesRondaUtil.primeiro(categoriaDao);
            TestesRondaUtil.consulta(categoriaDao, "listarTopoAtivas", new Class<?>[]{});
            if (categoria != null) TestesRondaUtil.consulta(categoriaDao, "listarSubcategorias", new Class<?>[]{Long.class}, (Long) TestesRondaUtil.ler(categoria, "getId"));
        });
    }
}
