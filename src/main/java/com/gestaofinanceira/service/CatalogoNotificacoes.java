package com.gestaofinanceira.service;

import com.gestaofinanceira.dao.notificacao.TemplateNotificacaoDaoImpl;
import com.gestaofinanceira.dao.notificacao.TipoNotificacaoDaoImpl;
import com.gestaofinanceira.model.notificacao.TemplateNotificacao;
import com.gestaofinanceira.model.notificacao.TipoNotificacao;

import java.util.ArrayList;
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
        TipoNotificacao tipoGuardado = tipos.procurarPorDesignacao(tipo.strip()).orElse(null);
        if (tipoGuardado == null || !tipoGuardado.isAtivo()) {
            return List.of();
        }

        List<TemplateNotificacao> ativos = new ArrayList<>();
        for (TemplateNotificacao template : templates.listarPorTipo(tipoGuardado.getId())) {
            if (template.isAtivo()) {
                ativos.add(template);
            }
        }
        return List.copyOf(ativos);
    }

    /** Para um evento cujo catálogo deve disponibilizar um único template ativo. */
    public TemplateNotificacao exigirTemplateUnico(String tipo) {
        return exigirUnico(listarAtivos(tipo), tipo);
    }

    /** Para eventos de um mesmo tipo, distingue os templates pelo assunto definido pela equipa. */
    public TemplateNotificacao exigirTemplate(String tipo, String assunto) {
        String procurado = normalizarAssunto(assunto);
        return selecionar(listarAtivos(tipo), tipo, procurado);
    }

    /** Reutiliza a mesma leitura do catálogo ao selecionar vários assuntos. */
    public static TemplateNotificacao exigirTemplate(List<TemplateNotificacao> ativos, String tipo, String assunto) {
        return selecionar(ativos, tipo, normalizarAssunto(assunto));
    }

    private static String normalizarAssunto(String assunto) {
        if (assunto == null || assunto.isBlank()) {
            throw new IllegalArgumentException("Indica o assunto do template.");
        }
        return assunto.strip();
    }

    private static TemplateNotificacao selecionar(List<TemplateNotificacao> ativos, String tipo, String assuntoProcurado) {
        List<TemplateNotificacao> encontrados = new ArrayList<>();
        for (TemplateNotificacao template : ativos) {
            if (template.isAtivo() && assuntoProcurado.equals(template.getAssunto())) {
                encontrados.add(template);
            }
        }
        return exigirUnico(encontrados, tipo);
    }

    private static TemplateNotificacao exigirUnico(List<TemplateNotificacao> candidatos, String tipo) {
        if (candidatos.size() != 1) {
            throw new IllegalStateException("É necessário exatamente um template ativo correspondente ao tipo " + tipo + ".");
        }
        return candidatos.get(0);
    }
}
