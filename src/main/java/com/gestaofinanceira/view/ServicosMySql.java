package com.gestaofinanceira.view;

import com.gestaofinanceira.model.rubrica.Rubrica;
import java.util.List;
import com.gestaofinanceira.controller.fecho.FechoService;
import com.gestaofinanceira.controller.gerirrubricas.CatalogoRubricasService;
import com.gestaofinanceira.controller.movimentos.DespesaRecorrenteService;
import com.gestaofinanceira.controller.orcamento.OrcamentoService;
import com.gestaofinanceira.controller.orcamento.PropostaOrcamentoService;
import com.gestaofinanceira.dao.movimentos.MovimentoDaoImpl;
import com.gestaofinanceira.dao.fechomensal.FechoMensalDaoImpl;
import com.gestaofinanceira.dao.movimentos.PeriodicidadeDaoImpl;
import com.gestaofinanceira.dao.justificacaoemotivo.MotivoJustificacaoDaoImpl;
import com.gestaofinanceira.dao.alertas.ConfiguracaoAlertasDaoImpl;
import com.gestaofinanceira.service.AgregadoService;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.ConsultaMovimentoService;
import com.gestaofinanceira.service.GestaoContasService;
import com.gestaofinanceira.service.MovimentoService;
import com.gestaofinanceira.service.exportarexecucao.ExportarExecucaoService;
import com.gestaofinanceira.service.exportarmovimentos.ExportarMovimentosService;
import com.gestaofinanceira.service.lerpdf.RegistoFaturaService;

/** Serviços da sessão persistida. As ligações JDBC continuam a pertencer a cada operação. */
final class ServicosMySql {
    private final AuthService autenticacao;
    final MovimentoDaoImpl movimentoDao = new MovimentoDaoImpl();
    final FechoMensalDaoImpl fechoDao = new FechoMensalDaoImpl();
    final PeriodicidadeDaoImpl periodicidadeDao = new PeriodicidadeDaoImpl();
    final MotivoJustificacaoDaoImpl motivoDao = new MotivoJustificacaoDaoImpl();
    final ConfiguracaoAlertasDaoImpl configuracaoDao = new ConfiguracaoAlertasDaoImpl();
    final ConsultaMovimentoService consultas;
    final MovimentoService movimentos;
    final RegistoFaturaService faturas;
    final ExportarMovimentosService exportarMovimentos;
    final ExportarExecucaoService exportarExecucao;
    final OrcamentoService orcamentos;
    final PropostaOrcamentoService propostas;
    final DespesaRecorrenteService recorrencias = new DespesaRecorrenteService(true);
    final FechoService fechos;

    // A instância pertence a uma única sessão. A atualização manual ignora a cache.
    private volatile List<Rubrica> ativas;
    private long ultimaLeitura;

    List<Rubrica> rubricasAtivas(boolean atualizar) {
        var lista = ativas;
        if (atualizar || lista == null || System.nanoTime() - ultimaLeitura >= 30_000_000_000L) {
            lista = rubricas().listar(false);
            ultimaLeitura = System.nanoTime();
            ativas = lista;
        }
        return lista;
    }

    void invalidarRubricas() {
        ativas = null;
    }

    private CatalogoRubricasService rubricas;
    private AgregadoService agregados;
    private GestaoContasService contas;

    ServicosMySql(AuthService autenticacao) {
        this.autenticacao = autenticacao;
        consultas = new ConsultaMovimentoService(autenticacao);
        movimentos = new MovimentoService(autenticacao);
        faturas = new RegistoFaturaService(autenticacao);
        exportarMovimentos = new ExportarMovimentosService(consultas);
        exportarExecucao = ExportarExecucaoService.comMySql(autenticacao);
        orcamentos = new OrcamentoService(autenticacao);
        propostas = new PropostaOrcamentoService(autenticacao);
        fechos = new FechoService(recorrencias, autenticacao);
    }

    // Estes construtores consultam catálogos. Só os carregamos quando o ecrã precisa deles.
    synchronized CatalogoRubricasService rubricas() {
        if (rubricas == null) rubricas = new CatalogoRubricasService(autenticacao);
        return rubricas;
    }

    synchronized AgregadoService agregados() {
        if (agregados == null) agregados = AgregadoService.paraMySql(autenticacao);
        return agregados;
    }

    synchronized GestaoContasService contas() {
        if (contas == null) contas = GestaoContasService.paraMySql(autenticacao);
        return contas;
    }
}
