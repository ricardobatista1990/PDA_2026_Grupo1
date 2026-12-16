
import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.EntidadeIdentificavel;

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
import java.util.Optional;

public class TestarProcuraPorId {

    private static int sucesso = 0;
    private static int falhas = 0;
    private static int ignorados = 0;

    public static void main(String[] args) {

        System.out.println("================================================");
        System.out.println(" TESTE DE PROCURAR POR ID - 32 DAOs");
        System.out.println(" Base de dados selecionada pela configuração JDBC");
        System.out.println(" Operacao: APENAS LEITURA");
        System.out.println("================================================");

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
        System.out.println("================================================");
        System.out.println(" RESULTADO FINAL");
        System.out.println("================================================");
        System.out.println("Testes com sucesso: " + sucesso);
        System.out.println("Testes com erro:    " + falhas);
        System.out.println("Testes ignorados:   " + ignorados);
        System.out.println("Total de DAOs:      "
                + (sucesso + falhas + ignorados));
        System.out.println("================================================");

        if (falhas == 0) {
            System.out.println("RESULTADO: TODOS OS TESTES EXECUTADOS PASSARAM.");
        } else {
            System.out.println("RESULTADO: EXISTEM TESTES COM ERRO.");
        }
    }

    private static <T extends EntidadeIdentificavel> void testar(
            String nome, GenericDao<T> dao) {

        System.out.println();
        System.out.println("----------------------------------------");
        System.out.println("A testar: " + nome);

        try {
            // Primeiro, obter os registos existentes.
            List<T> resultados = dao.listarTodos();

            if (resultados == null) {
                System.out.println("ERRO - listarTodos() devolveu null.");
                falhas++;
                return;
            }

            if (resultados.isEmpty()) {
                System.out.println("IGNORADO - A tabela nao tem registos.");
                ignorados++;
                return;
            }

            // Selecionar o primeiro registo encontrado.
            T primeiro = resultados.get(0);

            if (primeiro == null || primeiro.getId() == null) {
                System.out.println("ERRO - O registo nao tem ID valido.");
                falhas++;
                return;
            }

            Long id = primeiro.getId();

            System.out.println("Registo selecionado com ID: " + id);

            // Procurar o mesmo registo pelo ID.
            Optional<T> encontrado = dao.procurarPorId(id);

            if (encontrado == null) {
                System.out.println("ERRO - procurarPorId() devolveu null.");
                falhas++;
                return;
            }

            if (encontrado.isEmpty()) {
                System.out.println(
                        "ERRO - Nao encontrou o registo com ID: " + id);
                falhas++;
                return;
            }

            T entidadeEncontrada = encontrado.get();

            if (entidadeEncontrada.getId() != null
                    && id.equals(entidadeEncontrada.getId())) {

                System.out.println(
                        "OK - Registo encontrado corretamente pelo ID.");
                sucesso++;

            } else {
                System.out.println(
                        "ERRO - O ID devolvido nao corresponde ao procurado.");
                falhas++;
            }

        } catch (Exception e) {
            System.out.println("ERRO - " + nome);
            System.out.println("Tipo: " + e.getClass().getSimpleName());
            System.out.println("Mensagem: " + e.getMessage());
            falhas++;
        }
    }
}
