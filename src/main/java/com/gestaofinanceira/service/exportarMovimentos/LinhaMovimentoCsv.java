package com.gestaofinanceira.service.exportarMovimentos;

import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

/**
 * Sabe quais são as colunas do ficheiro e como se preenche uma linha a partir de um movimento.
 * <p>
 * Não exporta dados pessoais sensíveis: do autor só sai o <b>nome</b> (nada de email,
 * NIF pessoal ou palavra-passe).
 */
final class LinhaMovimentoCsv {

    static final String[] COLUNAS = {
            "Data documento", "Tipo", "Rubrica", "Descrição", "Nome comercial",
            "Fornecedor", "NIF fornecedor", "Autor", "Necessário", "Valor"
    };

    private LinhaMovimentoCsv() {
    }

    static String cabecalho() {
        return CelulaCsv.linha(COLUNAS);
    }

    static String de(Movimento movimento) {
        return CelulaCsv.linha(
                CelulaCsv.data(movimento.getDataDocumento()),
                CelulaCsv.texto(tipo(movimento)),
                CelulaCsv.texto(movimento.getRubrica() == null ? null : movimento.getRubrica().getNome()),
                CelulaCsv.texto(movimento.getDescricao()),
                CelulaCsv.texto(movimento.getNomeComercial()),
                CelulaCsv.texto(movimento.getFornecedor() == null ? null : movimento.getFornecedor().getDenominacao()),
                CelulaCsv.texto(movimento.getFornecedor() == null ? null : movimento.getFornecedor().getNif()),
                CelulaCsv.texto(movimento.getUtilizador() == null ? null : movimento.getUtilizador().getNome()),
                CelulaCsv.simNao(movimento.getNecessario()),
                CelulaCsv.dinheiro(movimento.getValor()));
    }

    /** Designação do catálogo {@code tipo_rubrica} ("Gasto"/"Rendimento"), ou {@code null}. */
    static String tipo(Movimento movimento) {
        if (movimento.getRubrica() == null) {
            return null;
        }
        TipoRubrica tipo = movimento.getRubrica().getTipoRubrica();
        return tipo == null ? null : tipo.getDesignacao();
    }
}
