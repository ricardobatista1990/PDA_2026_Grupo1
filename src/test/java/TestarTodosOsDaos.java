import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.dao.Ajuda_e_Suporte.CategoriaAjudaDaoImpl;
import com.gestaofinanceira.dao.Ajuda_e_Suporte.PerguntaFrequenteDaoImpl;
import com.gestaofinanceira.dao.Documento_PDF.DocumentoPdfDaoImpl;
import com.gestaofinanceira.dao.Justificacao_e_Motivo.JustificacaoDaoImpl;
import com.gestaofinanceira.dao.Justificacao_e_Motivo.MotivoJustificacaoDaoImpl;
import com.gestaofinanceira.dao.Objetivo_Poupanca.ObjetivoPoupancaDaoImpl;
import com.gestaofinanceira.dao.agregado.AgregadoDaoImpl;
import com.gestaofinanceira.dao.agregado.PapelAgregadoDaoImpl;
import com.gestaofinanceira.dao.alertas.ConfiguracaoAlertasDaoImpl;
import com.gestaofinanceira.dao.convite.ConviteDaoImpl;
import com.gestaofinanceira.dao.convite.EstadoConviteDaoImpl;
import com.gestaofinanceira.dao.fechomensal.FechoMensalDaoImpl;
import com.gestaofinanceira.dao.fornecedor.FornecedorDaoImpl;
import com.gestaofinanceira.dao.integracao.ConfiguracaoApiDaoImpl;
import com.gestaofinanceira.dao.integracao.ConfiguracaoServicoEmailDaoImpl;
import com.gestaofinanceira.dao.membro.EstadoParticipacaoDaoImpl;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.membro.TipoTrabalhadorDaoImpl;
import com.gestaofinanceira.dao.movimentos.DespesaDivididaDaoImpl;
import com.gestaofinanceira.dao.movimentos.DespesaRecorrenteDaoImpl;
import com.gestaofinanceira.dao.movimentos.EstadoDespesaDivididaDaoImpl;
import com.gestaofinanceira.dao.movimentos.MovimentoDaoImpl;
import com.gestaofinanceira.dao.movimentos.PeriodicidadeDaoImpl;
import com.gestaofinanceira.dao.notificacao.TemplateNotificacaoDaoImpl;
import com.gestaofinanceira.dao.notificacao.TipoNotificacaoDaoImpl;
import com.gestaofinanceira.dao.orcamento.LinhaOrcamentoDaoImpl;
import com.gestaofinanceira.dao.orcamento.OrcamentoAnualDaoImpl;
import com.gestaofinanceira.dao.rubrica.RubricaDaoImpl;
import com.gestaofinanceira.dao.rubrica.TipoRubricaDaoImpl;
import com.gestaofinanceira.dao.utilizador.CodigoRecuperacaoDaoImpl;
import com.gestaofinanceira.dao.utilizador.TipoUtilizadorDaoImpl;
import com.gestaofinanceira.dao.utilizador.UtilizadorDaoImpl;
import java.util.List;

public class TestarTodosOsDaos {

    private static int sucesso = 0;
    private static int falhas = 0;

    public static void main(String[] args) {

        System.out.println("======================================");
        System.out.println(" TESTE DE LEITURA DOS 32 DAOs");
        System.out.println(" Base de dados selecionada pela configuração JDBC");
        System.out.println("======================================");

        testar("CategoriaAjudaDaoImpl", new CategoriaAjudaDaoImpl());
        testar("PerguntaFrequenteDaoImpl", new PerguntaFrequenteDaoImpl());
        testar("DocumentoPdfDaoImpl", new DocumentoPdfDaoImpl());
        testar("JustificacaoDaoImpl", new JustificacaoDaoImpl());
        testar("MotivoJustificacaoDaoImpl", new MotivoJustificacaoDaoImpl());
        testar("ObjetivoPoupancaDaoImpl", new ObjetivoPoupancaDaoImpl());
        testar("AgregadoDaoImpl", new AgregadoDaoImpl());
        testar("PapelAgregadoDaoImpl", new PapelAgregadoDaoImpl());
        testar("ConfiguracaoAlertasDaoImpl", new ConfiguracaoAlertasDaoImpl());
        testar("ConviteDaoImpl", new ConviteDaoImpl());
        testar("EstadoConviteDaoImpl", new EstadoConviteDaoImpl());
        testar("FechoMensalDaoImpl", new FechoMensalDaoImpl());
        testar("FornecedorDaoImpl", new FornecedorDaoImpl());
        testar("ConfiguracaoApiDaoImpl", new ConfiguracaoApiDaoImpl());
        testar("ConfiguracaoServicoEmailDaoImpl", new ConfiguracaoServicoEmailDaoImpl());
        testar("EstadoParticipacaoDaoImpl", new EstadoParticipacaoDaoImpl());
        testar("MembroDaoImpl", new MembroDaoImpl());
        testar("TipoTrabalhadorDaoImpl", new TipoTrabalhadorDaoImpl());
        testar("DespesaDivididaDaoImpl", new DespesaDivididaDaoImpl());
        testar("DespesaRecorrenteDaoImpl", new DespesaRecorrenteDaoImpl());
        testar("EstadoDespesaDivididaDaoImpl", new EstadoDespesaDivididaDaoImpl());
        testar("MovimentoDaoImpl", new MovimentoDaoImpl());
        testar("PeriodicidadeDaoImpl", new PeriodicidadeDaoImpl());
        testar("TemplateNotificacaoDaoImpl", new TemplateNotificacaoDaoImpl());
        testar("TipoNotificacaoDaoImpl", new TipoNotificacaoDaoImpl());
        testar("LinhaOrcamentoDaoImpl", new LinhaOrcamentoDaoImpl());
        testar("OrcamentoAnualDaoImpl", new OrcamentoAnualDaoImpl());
        testar("RubricaDaoImpl", new RubricaDaoImpl());
        testar("TipoRubricaDaoImpl", new TipoRubricaDaoImpl());
        testar("CodigoRecuperacaoDaoImpl", new CodigoRecuperacaoDaoImpl());
        testar("TipoUtilizadorDaoImpl", new TipoUtilizadorDaoImpl());
        testar("UtilizadorDaoImpl", new UtilizadorDaoImpl());

        System.out.println();
        System.out.println("======================================");
        System.out.println(" RESULTADO FINAL");
        System.out.println(" Testes com sucesso: " + sucesso);
        System.out.println(" Testes com erro:    " + falhas);
        System.out.println("======================================");
    }

    private static void testar(String nome, GenericDao dao) {
        System.out.println();
        System.out.println("A testar: " + nome);

        try {
            List<?> resultados = dao.listarTodos();
            System.out.println("OK - Consulta executada. Registos: "
                    + resultados.size());
            sucesso++;
        } catch (Exception e) {
            System.out.println("ERRO - " + nome);
            System.out.println("Mensagem: " + e.getMessage());
            falhas++;
        }
    }
}
