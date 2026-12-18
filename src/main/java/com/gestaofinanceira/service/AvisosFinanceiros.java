package com.gestaofinanceira.service;

import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.AvisoDao;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.movimentos.DespesaDivididaDaoImpl;
import com.gestaofinanceira.model.movimentos.DespesaDividida;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.notificarorcamento.NotificacaoOrcamentoService;

import java.util.List;
import java.util.Map;

/** Chamar só depois do commit. Uma falha de e-mail não desfaz a operação financeira. */
public final class AvisosFinanceiros {
    public enum Evento { DEFINICAO, EDICAO, ELIMINACAO }
    private static final String AVISO = "Alteração guardada. Falha ao guardar avisos ou enviar e-mail.";

    private AvisosFinanceiros() {}

    public static AvisoDao.Pagina historico(AuthService auth, Long antesDe) {
        var sessao = auth.obterSessaoAtiva().orElseThrow(() -> new SecurityException("Inicia sessão."));
        return new AvisoDao().listar(sessao.getUtilizador().getId(), antesDe);
    }

    public static List<AvisoDao.Aviso> recentes(AuthService auth) {
        var sessao = auth.obterSessaoAtiva().orElseThrow(() -> new SecurityException("Inicia sessão."));
        return new AvisoDao().recentes(sessao.getUtilizador().getId());
    }

    private static boolean guardar(List<Utilizador> pessoas, String mensagem) {
        try {
            DatabaseConnection.inTransaction(() -> {
                for (var pessoa : pessoas) {
                    if (pessoa.isAtivo()) new AvisoDao().guardar(pessoa.getId(), mensagem);
                }
                return null;
            });
            return true;
        } catch (RuntimeException erro) {
            return false;
        }
    }

    public static String orcamento(OrcamentoAnual plano, Evento evento) {
        try {
            var membros = DatabaseConnection.inTransaction(() ->
                    new MembroDaoImpl().listarPorAgregado(plano.getAgregado().getId()));
            var destinos = NotificacaoOrcamentoService.destinatarios(plano, membros);
            String texto = switch (evento) {
                case DEFINICAO -> "Orçamento confirmado";
                case EDICAO -> "Orçamento alterado";
                case ELIMINACAO -> "Orçamento desativado";
            };
            boolean gravado = guardar(destinos.stream().map(m -> m.getUtilizador()).toList(),
                    texto + " · " + plano.getAgregado().getNome() + " · " + plano.getAno());
            var smtp = NotificacaoService.paraSmtp();
            var servico = DatabaseConnection.inTransaction(() ->
                    NotificacaoOrcamentoService.comTemplatesGuardados(smtp,
                            "Orçamento confirmado", "Orçamento alterado", "Orçamento desativado"));
            boolean falhou = !gravado;
            for (var membro : destinos) {
                try {
                    switch (evento) {
                        case DEFINICAO -> servico.notificarDefinicao(plano, List.of(membro));
                        case EDICAO -> servico.notificarEdicao(plano, List.of(membro));
                        case ELIMINACAO -> servico.notificarEliminacao(plano, List.of(membro));
                    }
                } catch (RuntimeException erro) {
                    falhou = true;
                }
            }
            return falhou ? AVISO : null;
        } catch (RuntimeException erro) {
            return AVISO;
        }
    }

    public static String divisao(Movimento movimento) {
        try {
            var parcelas = DatabaseConnection.inTransaction(() ->
                    new DespesaDivididaDaoImpl().listarPorMovimento(movimento.getId()));
            return avisar(parcelas.stream().map(DespesaDividida::getUtilizador).toList(),
                    "Recebeste uma parcela de uma despesa dividida.");
        } catch (RuntimeException erro) {
            return AVISO;
        }
    }

    public static String resposta(DespesaDividida parcela) {
        return avisar(List.of(parcela.getMovimento().getUtilizador()),
                "Uma parcela da tua despesa foi respondida. Estado: " + parcela.getEstadoDespesaDividida().getDesignacao() + ".");
    }

    private static String avisar(List<Utilizador> pessoas, String evento) {
        boolean gravado = guardar(pessoas, evento);
        try {
            var smtp = NotificacaoService.paraSmtp();
            var modelo = DatabaseConnection.inTransaction(() ->
                    new CatalogoNotificacoes().exigirTemplateUnico("Movimento"));
            boolean falhou = !gravado;
            for (var pessoa : pessoas) {
                if (!pessoa.isAtivo()) continue;
                try {
                    smtp.enviarEmail(pessoa.getEmail(), modelo, Map.of("evento", evento));
                } catch (RuntimeException erro) {
                    falhou = true;
                }
            }
            return falhou ? AVISO : null;
        } catch (RuntimeException erro) {
            return AVISO;
        }
    }
}
