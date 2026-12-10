package com.gestaofinanceira.service;

import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.fechomensal.FechoMensal;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

// Serviço responsável pelo registo e validação de movimentos financeiros
public class MovimentoService {

    // -- Métodos --

    // Valida as regras de negócio e cria um novo movimento financeiro
    public Movimento registarMovimento(
            Membro membro,
            Rubrica rubrica,
            BigDecimal valor,
            LocalDate dataDocumento,
            String descricao,
            String nomeComercial,
            boolean necessario,
            FechoMensal fechoMensal) {

        // O valor tem de ser positivo
        if (valor == null || valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("O valor do movimento tem de ser maior que zero.");
        }

        // A descrição é obrigatória
        if (descricao == null || descricao.isBlank()) {
            throw new IllegalArgumentException("A descrição do movimento é obrigatória.");
        }

        // A data do documento é obrigatória
        if (dataDocumento == null) {
            throw new IllegalArgumentException("A data do documento é obrigatória.");
        }

        // A rubrica tem de existir e estar ativa
        if (rubrica == null || !rubrica.isAtivo()) {
            throw new IllegalArgumentException("A rubrica tem de existir e estar ativa.");
        }

        // O membro tem de existir e ter participação ativa no agregado
        if (membro == null || !membro.isAtivo()) {
            throw new IllegalArgumentException("O membro tem de ter participação ativa no agregado.");
        }

        // Uma criança só pode registar despesas
        boolean eCrianca = PapelAgregado.CRIANCA.equalsIgnoreCase(membro.getPapelAgregado().getDesignacao());
        boolean eDespesa = TipoRubrica.GASTO.equalsIgnoreCase(rubrica.getTipoRubrica().getDesignacao());
        if (eCrianca && !eDespesa) {
            throw new IllegalArgumentException("Uma criança só pode registar rubricas do tipo Despesa.");
        }

        // Não se pode registar num mês fechado
        if (fechoMensal != null && fechoMensal.isBloqueado()) {
            throw new IllegalArgumentException("Não é possível registar movimentos num mês fechado.");
        }

        // Cria o movimento com a data de registo atual, ativo e visível
        return new Movimento(null, membro.getUtilizador(), membro.getAgregado(), rubrica,
                null, null, null, valor, dataDocumento, LocalDateTime.now(),
                descricao, nomeComercial, necessario, true, true);
    }
}