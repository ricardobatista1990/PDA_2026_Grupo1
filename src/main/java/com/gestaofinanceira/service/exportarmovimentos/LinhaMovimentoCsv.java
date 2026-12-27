package com.gestaofinanceira.service.exportarmovimentos;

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
            "Data documento", "Tipo", "Categoria", "Descrição", "Nome comercial",
            "Fornecedor", "NIF fornecedor", "Autor", "Necessário", "Valor"
    };

    private LinhaMovimentoCsv() {
    }

    static String cabecalho() {
        return CelulaMovimentoCsv.linha(COLUNAS);
    }

    static String de(Movimento movimento) {
        return CelulaMovimentoCsv.linha(
                CelulaMovimentoCsv.data(movimento.getDataDocumento()),
                CelulaMovimentoCsv.texto(tipo(movimento)),
                CelulaMovimentoCsv.texto(movimento.getRubrica() == null ? null : movimento.getRubrica().getNome()),
                CelulaMovimentoCsv.texto(movimento.getDescricao()),
                CelulaMovimentoCsv.texto(movimento.getNomeComercial()),
                CelulaMovimentoCsv.texto(movimento.getFornecedor() == null ? null : movimento.getFornecedor().getDenominacao()),
                CelulaMovimentoCsv.texto(movimento.getFornecedor() == null ? null : movimento.getFornecedor().getNif()),
                CelulaMovimentoCsv.texto(movimento.getUtilizador() == null ? null : movimento.getUtilizador().getNome()),
                CelulaMovimentoCsv.simNao(movimento.getNecessario()),
                CelulaMovimentoCsv.dinheiro(movimento.getValor()));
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
