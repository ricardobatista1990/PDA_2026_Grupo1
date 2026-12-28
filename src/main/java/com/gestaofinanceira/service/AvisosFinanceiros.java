package com.gestaofinanceira.service;

import com.gestaofinanceira.dao.AvisoDao;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.movimentos.DespesaDivididaDaoImpl;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.DespesaDividida;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.notificacao.TemplateNotificacao;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.notificarorcamento.NotificacaoOrcamentoService;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Chamar só depois do commit. Uma falha de e-mail não desfaz a operação financeira. */
public final class AvisosFinanceiros {
    public enum Evento { DEFINICAO, EDICAO, ELIMINACAO }
    private static final String AVISO = "Alteração guardada. Falha ao guardar avisos ou enviar e-mail.";

    private AvisosFinanceiros() {}

    public static AvisoDao.Pagina historico(AuthService auth, Long antesDe) {
        Sessao sessao = auth.obterSessaoAtiva().orElseThrow(() -> new SecurityException("Inicia sessão."));
        return new AvisoDao().listar(sessao.getUtilizador().getId(), antesDe);
    }

    public static List<AvisoDao.Aviso> recentes(AuthService auth) {
        Sessao sessao = auth.obterSessaoAtiva().orElseThrow(() -> new SecurityException("Inicia sessão."));
        return new AvisoDao().recentes(sessao.getUtilizador().getId());
    }

    private static boolean guardar(List<Utilizador> pessoas, String mensagem) {
        try {
            DatabaseConnection.inTransaction(() -> {
                for (Utilizador pessoa : pessoas) {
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
        // Nunca enviar correio enquanto a transação do plano ainda puder ser revertida.
        if (DatabaseConnection.emTransacao() || evento == null) return AVISO;
        String texto = switch (evento) {
            case DEFINICAO -> "Orçamento confirmado";
            case EDICAO -> "Orçamento alterado";
            case ELIMINACAO -> "Rascunho apagado";
        };
        // Se a escrita dos avisos falhar, os destinatários e modelos já lidos permitem tentar o e-mail.
        List<Membro> destinos = new ArrayList<>();
        List<TemplateNotificacao> modelos = new ArrayList<>();
        boolean falhou = false;
        try {
            DatabaseConnection.inTransaction(() -> {
                List<Membro> membros = new MembroDaoImpl().listarPorAgregado(plano.getAgregado().getId());
                destinos.addAll(NotificacaoOrcamentoService.destinatarios(plano, membros));
                if (destinos.isEmpty()) return null;
                modelos.addAll(modelosOrcamento());
                String mensagem = texto + " · " + plano.getAgregado().getNome() + " · " + plano.getAno();
                AvisoDao avisos = new AvisoDao();
                for (Membro membro : destinos) avisos.guardar(membro.getUtilizador().getId(), mensagem);
                return null;
            });
        } catch (RuntimeException erro) {
            falhou = true;
        }
        if (destinos.isEmpty()) return falhou ? AVISO : null;
        if (modelos.isEmpty()) return AVISO;

        try {
            NotificacaoOrcamentoService servico = NotificacaoOrcamentoService.comTemplatesGuardados(
                    NotificacaoService.paraSmtp(), modelos,
                    "Orçamento confirmado", "Orçamento alterado", "Rascunho apagado");
            for (Membro membro : destinos) {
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

    private static List<TemplateNotificacao> modelosOrcamento() {
        try {
            List<TemplateNotificacao> modelos = new CatalogoNotificacoes().listarAtivos(CatalogoNotificacoes.TIPO_ORCAMENTO);
            // Compatibilidade com o catálogo anterior, sem alterar a base de dados da equipa.
            if (modelos.stream().noneMatch(m -> "Rascunho apagado".equals(m.getAssunto()))) {
                for (TemplateNotificacao modelo : modelos) {
                    if ("Orçamento desativado".equals(modelo.getAssunto())) {
                        modelo.setAssunto("Rascunho apagado");
                        modelo.setConteudo("O rascunho de {ano} de {agregado} foi apagado.");
                    }
                }
            }
            return modelos;
        } catch (RuntimeException erro) {
            // A falta de modelos é assinalada após guardar os avisos internos.
            return List.of();
        }
    }

    public static String divisao(Movimento movimento) {
        try {
            List<DespesaDividida> parcelas = DatabaseConnection.inTransaction(() ->
                    new DespesaDivididaDaoImpl().listarPorMovimento(movimento.getId()));
            return avisar(parcelas.stream().map(DespesaDividida::getUtilizador).toList(),
                    "Recebeste uma parcela de um gasto dividido.");
        } catch (RuntimeException erro) {
            return AVISO;
        }
    }

    public static String resposta(DespesaDividida parcela) {
        return avisar(List.of(parcela.getMovimento().getUtilizador()),
                "Uma parcela do teu gasto foi respondida. Estado: " + parcela.getEstadoDespesaDividida().getDesignacao() + ".");
    }

    private static String avisar(List<Utilizador> pessoas, String evento) {
        boolean gravado = guardar(pessoas, evento);
        try {
            NotificacaoService smtp = NotificacaoService.paraSmtp();
            TemplateNotificacao modelo = DatabaseConnection.inTransaction(() ->
                    new CatalogoNotificacoes().exigirTemplateUnico("Movimento"));
            boolean falhou = !gravado;
            for (Utilizador pessoa : pessoas) {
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
