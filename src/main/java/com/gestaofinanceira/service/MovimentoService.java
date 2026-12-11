package com.gestaofinanceira.service;

import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.fechomensal.FechoMensal;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.DespesaRecorrente;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// Serviço responsável pelo registo, alteração e eliminação de movimentos financeiros
public class MovimentoService {

    // -- Atributos --

    // Fechos mensais conhecidos (enquanto não há repository, são indicados ao criar o serviço)
    private final List<FechoMensal> fechos;

    // -- Construtores --

    // Cria o serviço com a fonte de fechos mensais
    public MovimentoService(List<FechoMensal> fechos) {
        if (fechos == null) {
            throw new IllegalArgumentException("Indica os fechos mensais.");
        }
        this.fechos = fechos;
    }

    // -- Métodos --

    // Valida as regras de negócio e cria um novo movimento financeiro
    public Movimento registarMovimento(
            Utilizador autenticado,
            Membro membro,
            Rubrica rubrica,
            BigDecimal valor,
            LocalDate dataDocumento,
            String descricao,
            String nomeComercial,
            boolean necessario) {

        validarMembro(autenticado, membro);
        validarDados(membro, rubrica, valor, dataDocumento, descricao);

        // Cria o movimento com a data de registo atual, ativo e visível
        return new Movimento(null, membro.getUtilizador(), membro.getAgregado(), rubrica,
                null, null, null, valor, dataDocumento, LocalDateTime.now(),
                descricao, nomeComercial, necessario, true, true);
    }

    // Valida as regras de negócio e altera os dados de um movimento existente
    public Movimento alterarMovimento(
            Utilizador autenticado,
            Movimento movimento,
            Membro membro,
            Rubrica rubrica,
            BigDecimal valor,
            LocalDate dataDocumento,
            String descricao,
            String nomeComercial,
            boolean necessario) {

        validarAlteravel(autenticado, movimento, membro);
        validarDados(membro, rubrica, valor, dataDocumento, descricao);

        // Num movimento recorrente, a data tem de ficar dentro do período da série
        DespesaRecorrente serie = movimento.getDespesaRecorrente();
        if (serie != null && (dataDocumento.isBefore(serie.getDataInicio()) || dataDocumento.isAfter(serie.getDataFim()))) {
            throw new IllegalArgumentException("A data do documento tem de estar dentro do período da despesa recorrente.");
        }

        // Valida todos os campos novos numa cópia: se o modelo os rejeitar, o original não é alterado
        new Movimento(movimento.getId(), movimento.getUtilizador(), movimento.getAgregado(), rubrica,
                movimento.getFornecedor(), serie, movimento.getFechoMensal(), valor, dataDocumento,
                movimento.getDataRegisto(), descricao, nomeComercial, necessario,
                movimento.isVisivel(), movimento.isAtivo());

        // Só depois de tudo validado é que o original é alterado
        movimento.setRubrica(rubrica);
        movimento.setValor(valor);
        movimento.setDataDocumento(dataDocumento);
        movimento.setDescricao(descricao);
        movimento.setNomeComercial(nomeComercial);
        movimento.setNecessario(necessario);
        return movimento;
    }

    // Elimina logicamente um movimento: fica inativo, mas não é apagado
    public void eliminarMovimento(Utilizador autenticado, Movimento movimento, Membro membro) {
        validarAlteravel(autenticado, movimento, membro);
        movimento.setAtivo(false);
    }

    // Valida que o membro tem participação ativa e é o utilizador autenticado
    private void validarMembro(Utilizador autenticado, Membro membro) {
        if (membro == null || !membro.isAtivo()) {
            throw new IllegalArgumentException("O membro tem de ter participação ativa no agregado.");
        }
        if (autenticado == null || !autenticado.equals(membro.getUtilizador())) {
            throw new IllegalArgumentException("O membro não corresponde ao utilizador autenticado.");
        }
    }

    // Valida os dados comuns ao registo e à alteração de um movimento
    private void validarDados(
            Membro membro,
            Rubrica rubrica,
            BigDecimal valor,
            LocalDate dataDocumento,
            String descricao) {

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

        // Uma criança só pode registar despesas
        boolean eCrianca = PapelAgregado.CRIANCA.equalsIgnoreCase(membro.getPapelAgregado().getDesignacao());
        boolean eDespesa = TipoRubrica.GASTO.equalsIgnoreCase(rubrica.getTipoRubrica().getDesignacao());
        if (eCrianca && !eDespesa) {
            throw new IllegalArgumentException("Uma criança só pode registar rubricas do tipo Despesa.");
        }

        // Não se pode registar nem alterar para um mês fechado do agregado
        FechoMensal fecho = procurarFecho(membro.getAgregado(), dataDocumento);
        if (fecho != null && fecho.isBloqueado()) {
            throw new IllegalArgumentException("Não é possível registar ou alterar movimentos num mês fechado.");
        }
    }

    // Procura o fecho do agregado no ano e mês da data (null se esse mês nunca foi fechado)
    private FechoMensal procurarFecho(Agregado agregado, LocalDate data) {
        for (FechoMensal fecho : fechos) {
            if (agregado.equals(fecho.getAgregado()) && fecho.getAno() == data.getYear() && fecho.getMes() == data.getMonthValue()) {
                return fecho;
            }
        }
        return null;
    }

    // Valida que o movimento existe, está ativo, não está bloqueado e pertence ao agregado do membro
    private void validarAlteravel(Utilizador autenticado, Movimento movimento, Membro membro) {
        validarMembro(autenticado, membro);

        if (movimento == null || !movimento.isAtivo()) {
            throw new IllegalArgumentException("O movimento tem de existir e estar ativo.");
        }
        if (!membro.getAgregado().equals(movimento.getAgregado())) {
            throw new IllegalArgumentException("O membro não pertence ao agregado do movimento.");
        }
        if (movimento.getFechoMensal() != null && movimento.getFechoMensal().isBloqueado()) {
            throw new IllegalArgumentException("O movimento pertence a um mês fechado e não pode ser alterado.");
        }
    }
}