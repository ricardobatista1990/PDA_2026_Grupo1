package com.gestaofinanceira.service.notificarorcamento;

import com.gestaofinanceira.service.NotificacaoService;
import com.gestaofinanceira.service.CatalogoNotificacoes;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.notificacao.TemplateNotificacao;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Notificar os membros do orçamento anual (PK2 · UC08).
 * <p>
 * Incluído no UC07 (definir/confirmar), UC15 (editar) e UC16 (eliminar): o sistema avisa
 * <b>todos</b> os membros do agregado. Cada situação usa o seu template (tabela
 * {@code template_notificacao}, ligada a {@code tipo_notificacao} — M12).
 * <p>
 * Marcadores que os templates podem usar: {@code {nome}}, {@code {agregado}} e {@code {ano}}.
 * O envio é feito pelo {@link NotificacaoService} (nesta fase, sem SMTP).
 */
public class NotificacaoOrcamentoService {

    public static final String MARCADOR_NOME = "nome";
    public static final String MARCADOR_AGREGADO = "agregado";
    public static final String MARCADOR_ANO = "ano";

    private final NotificacaoService notificacaoService;
    private final TemplateNotificacao templateDefinicao;
    private final TemplateNotificacao templateEdicao;
    private final TemplateNotificacao templateEliminacao;

    /**
     * @param templateDefinicao  e-mail quando o orçamento é definido/confirmado (UC07)
     * @param templateEdicao     e-mail quando o orçamento é editado (UC15)
     * @param templateEliminacao e-mail quando o orçamento é eliminado (UC16)
     */
    public NotificacaoOrcamentoService(NotificacaoService notificacaoService, TemplateNotificacao templateDefinicao,
                                       TemplateNotificacao templateEdicao, TemplateNotificacao templateEliminacao) {
        if (notificacaoService == null) {
            throw new IllegalArgumentException("O serviço de notificações é obrigatório.");
        }
        validarTemplate(templateDefinicao, "definição");
        validarTemplate(templateEdicao, "edição");
        validarTemplate(templateEliminacao, "eliminação");
        this.notificacaoService = notificacaoService;
        this.templateDefinicao = templateDefinicao;
        this.templateEdicao = templateEdicao;
        this.templateEliminacao = templateEliminacao;
    }

    /** Liga os três eventos aos templates que a equipa identificou no catálogo. */
    public static NotificacaoOrcamentoService comTemplatesGuardados(NotificacaoService notificacoes,
            String assuntoDefinicao, String assuntoEdicao, String assuntoEliminacao) {
        var catalogo = new CatalogoNotificacoes();
        String tipo = CatalogoNotificacoes.TIPO_ORCAMENTO;
        var definicao = catalogo.exigirTemplate(tipo, assuntoDefinicao);
        var edicao = catalogo.exigirTemplate(tipo, assuntoEdicao);
        var eliminacao = catalogo.exigirTemplate(tipo, assuntoEliminacao);
        if (definicao.getId().equals(edicao.getId()) || definicao.getId().equals(eliminacao.getId())
                || edicao.getId().equals(eliminacao.getId())) {
            throw new IllegalArgumentException("É necessário um template distinto para cada evento do orçamento.");
        }
        return new NotificacaoOrcamentoService(notificacoes, definicao, edicao, eliminacao);
    }

    /** UC07 → UC08: o orçamento foi definido/confirmado; os membros ficam a conhecê-lo e podem aceitá-lo. */
    public List<NotificacaoService.EmailEnviado> notificarDefinicao(OrcamentoAnual orcamento, List<Membro> membros) {
        return notificar(orcamento, membros, templateDefinicao);
    }

    /** UC15 → UC08: o orçamento foi editado; os membros ficam a saber o que mudou. */
    public List<NotificacaoService.EmailEnviado> notificarEdicao(OrcamentoAnual orcamento, List<Membro> membros) {
        return notificar(orcamento, membros, templateEdicao);
    }

    /** UC16 → UC08: o orçamento foi eliminado. */
    public List<NotificacaoService.EmailEnviado> notificarEliminacao(OrcamentoAnual orcamento, List<Membro> membros) {
        return notificar(orcamento, membros, templateEliminacao);
    }

    /**
     * Quem recebe: os membros <b>deste agregado</b> que ainda lá estão, com conta ativa. Cada e-mail recebe
     * só uma mensagem.
     * <p>
     * "Ainda lá estão" quer dizer estado de participação <b>Pendente</b> ou <b>Ativa</b> e sem data de saída.
     * Os estados <b>Saiu</b> e <b>Removido</b>, um estado em falta ou desconhecido, ficam sempre de fora,
     * mesmo que a data de saída ainda não tenha sido registada.
     */
    public static List<Membro> destinatarios(OrcamentoAnual orcamento, List<Membro> membros) {
        if (orcamento == null || membros == null) {
            throw new IllegalArgumentException("O orçamento e a lista de membros são obrigatórios.");
        }
        List<Membro> resultado = new ArrayList<>();
        List<String> emailsJaIncluidos = new ArrayList<>();
        for (Membro membro : membros) {
            if (membro == null || !participacaoEmCurso(membro) || !mesmo(membro.getAgregado(), orcamento.getAgregado())) {
                continue;
            }
            Utilizador utilizador = membro.getUtilizador();
            if (utilizador == null || !utilizador.isAtivo() || utilizador.getEmail() == null) {
                continue;
            }
            String email = utilizador.getEmail().trim().toLowerCase(Locale.ROOT);
            if (!emailsJaIncluidos.contains(email)) {
                emailsJaIncluidos.add(email);
                resultado.add(membro);
            }
        }
        return resultado;
    }

    private List<NotificacaoService.EmailEnviado> notificar(OrcamentoAnual orcamento, List<Membro> membros,
                                                            TemplateNotificacao template) {
        List<NotificacaoService.EmailEnviado> enviados = new ArrayList<>();
        for (Membro membro : destinatarios(orcamento, membros)) {
            Utilizador utilizador = membro.getUtilizador();
            Map<String, String> valores = new LinkedHashMap<>();
            valores.put(MARCADOR_NOME, utilizador.getNome());
            valores.put(MARCADOR_AGREGADO, orcamento.getAgregado().getNome());
            valores.put(MARCADOR_ANO, String.valueOf(orcamento.getAno()));
            enviados.add(notificacaoService.enviarEmail(utilizador.getEmail(), template, valores));
        }
        return enviados;
    }

    /** Pendente ou Ativa, sem data de saída. Qualquer outro estado (Saiu, Removido, nulo) fica de fora. */
    private static boolean participacaoEmCurso(Membro membro) {
        if (membro.getDataSaida() != null) {
            return false;
        }
        EstadoParticipacao estado = membro.getEstadoParticipacao();
        if (estado == null || estado.getDesignacao() == null) {
            return false;
        }
        String designacao = estado.getDesignacao().trim();
        return EstadoParticipacao.DESIGNACAO_ATIVA.equalsIgnoreCase(designacao)
                || EstadoParticipacao.DESIGNACAO_PENDENTE.equalsIgnoreCase(designacao);
    }

    private static void validarTemplate(TemplateNotificacao template, String situacao) {
        if (template == null) {
            throw new IllegalArgumentException("O template de " + situacao + " do orçamento é obrigatório.");
        }
        if (template.getTipoNotificacao() == null) {
            throw new IllegalArgumentException("O template de " + situacao + " tem de ter um tipo de notificação.");
        }
    }

    private static boolean mesmo(Object a, Object b) {
        return a == b || (a != null && a.equals(b));
    }
}