package com.gestaofinanceira.service;

import com.gestaofinanceira.dao.notificacao.TemplateNotificacaoDaoImpl;
import com.gestaofinanceira.dao.notificacao.TipoNotificacaoDaoImpl;
import com.gestaofinanceira.model.notificacao.TemplateNotificacao;
import com.gestaofinanceira.model.notificacao.TipoNotificacao;

import java.util.List;

/** Seleciona templates do catálogo existente, sem depender de IDs fixos. */
public final class CatalogoNotificacoes {
    public static final String TIPO_RECUPERACAO = "RecuperacaoPassword";
    public static final String TIPO_CONVITE = "Convite";
    public static final String TIPO_ORCAMENTO = "Orcamento";

    private final TipoNotificacaoDaoImpl tipos = new TipoNotificacaoDaoImpl();
    private final TemplateNotificacaoDaoImpl templates = new TemplateNotificacaoDaoImpl();

    public List<TemplateNotificacao> listarAtivos(String tipo) {
        if (tipo == null || tipo.isBlank()) {
            throw new IllegalArgumentException("Indica o tipo de notificação.");
        }
        return tipos.procurarPorDesignacao(tipo.strip()).filter(TipoNotificacao::isAtivo)
                .map(guardado -> templates.listarPorTipo(guardado.getId()).stream()
                        .filter(TemplateNotificacao::isAtivo).toList())
                .orElseGet(List::of);
    }

    /** Para um evento cujo catálogo deve disponibilizar um único template ativo. */
    public TemplateNotificacao exigirTemplateUnico(String tipo) {
        return exigirUnico(listarAtivos(tipo), tipo);
    }

    /** Para eventos de um mesmo tipo, distingue os templates pelo assunto definido pela equipa. */
    public TemplateNotificacao exigirTemplate(String tipo, String assunto) {
        if (assunto == null || assunto.isBlank()) {
            throw new IllegalArgumentException("Indica o assunto do template.");
        }
        return exigirUnico(listarAtivos(tipo).stream()
                .filter(template -> assunto.strip().equals(template.getAssunto())).toList(), tipo);
    }

    private static TemplateNotificacao exigirUnico(List<TemplateNotificacao> candidatos, String tipo) {
        if (candidatos.size() != 1) {
            throw new IllegalStateException("É necessário exatamente um template ativo correspondente ao tipo " + tipo + ".");
        }
        return candidatos.get(0);
    }
}
