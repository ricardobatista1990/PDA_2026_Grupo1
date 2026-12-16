package com.gestaofinanceira.service;

import com.gestaofinanceira.dao.DatabaseConnection;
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
    private static final String AVISO = "Alteração guardada. Não foi possível enviar todos os avisos por e-mail.";

    private AvisosFinanceiros() {}

    public static String orcamento(OrcamentoAnual plano, Evento evento) {
        try {
            var smtp = NotificacaoService.paraSmtp();
            var servico = DatabaseConnection.inTransaction(() ->
                    NotificacaoOrcamentoService.comTemplatesGuardados(smtp,
                            "Orçamento confirmado", "Orçamento alterado", "Orçamento desativado"));
            var membros = DatabaseConnection.inTransaction(() ->
                    new MembroDaoImpl().listarPorAgregado(plano.getAgregado().getId()));
            boolean falhou = false;
            for (var membro : servico.destinatarios(plano, membros)) {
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
        try {
            var smtp = NotificacaoService.paraSmtp();
            var modelo = DatabaseConnection.inTransaction(() ->
                    new CatalogoNotificacoes().exigirTemplateUnico("Movimento"));
            boolean falhou = false;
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
