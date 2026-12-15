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

    // Serviço de autenticação, de onde vem o utilizador da sessão ativa
    private final AuthService authService;

    // Participações conhecidas (enquanto não há repository, são indicadas ao criar o serviço)
    private final List<Membro> membros;

    // Fechos mensais conhecidos (enquanto não há repository, são indicados ao criar o serviço)
    private final List<FechoMensal> fechos;

    // -- Construtores --

    // Cria o serviço com a autenticação e as fontes de membros e de fechos mensais
    public MovimentoService(AuthService authService, List<Membro> membros, List<FechoMensal> fechos) {
        if (authService == null) {
            throw new IllegalArgumentException("Indica o serviço de autenticação.");
        }
        if (membros == null) {
            throw new IllegalArgumentException("Indica os membros.");
        }
        if (fechos == null) {
            throw new IllegalArgumentException("Indica os fechos mensais.");
        }
        this.authService = authService;
        this.membros = membros;
        this.fechos = fechos;
    }

    // -- Métodos --

    // Valida as regras de negócio e cria um novo movimento do utilizador da sessão ativa
    public Movimento registarMovimento(
            Agregado agregado,
            Rubrica rubrica,
            BigDecimal valor,
            LocalDate dataDocumento,
            String descricao,
            String nomeComercial,
            boolean necessario) {

        Membro membro = procurarMembroAutenticado(agregado);
        validarDados(agregado, membro, rubrica, valor, dataDocumento, descricao);

        // Cria o movimento com a data de registo atual, ativo e visível
        return new Movimento(null, membro.getUtilizador(), agregado, rubrica,
                null, null, null, valor, dataDocumento, LocalDateTime.now(),
                descricao, nomeComercial, necessario, true, true);
    }

    // Valida as regras de negócio e altera os dados de um movimento existente
    public Movimento alterarMovimento(
            Movimento movimento,
            Rubrica rubrica,
            BigDecimal valor,
            LocalDate dataDocumento,
            String descricao,
            String nomeComercial,
            boolean necessario) {

        validarAlteravel(movimento);
        Membro autor = procurarMembroAtivo(movimento.getAgregado(), movimento.getUtilizador());
        validarDados(movimento.getAgregado(), autor, rubrica, valor, dataDocumento, descricao);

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
    public void eliminarMovimento(Movimento movimento) {
        validarAlteravel(movimento);
        movimento.setAtivo(false);
    }

    // Procura a participação ativa do utilizador da sessão no agregado indicado
    private Membro procurarMembroAutenticado(Agregado agregado) {
        Sessao sessao = authService.obterSessaoAtiva()
                .orElseThrow(() -> new IllegalArgumentException("É preciso iniciar sessão para gerir movimentos."));
        if (agregado == null) {
            throw new IllegalArgumentException("O agregado é obrigatório.");
        }

        Membro membro = procurarMembroAtivo(agregado, sessao.getUtilizador());
        if (membro == null) {
            throw new IllegalArgumentException("O utilizador autenticado não tem participação ativa neste agregado.");
        }
        return membro;
    }

    // Procura a participação ativa de um utilizador no agregado (null se não existir)
    private Membro procurarMembroAtivo(Agregado agregado, Utilizador utilizador) {
        for (Membro membro : membros) {
            if (utilizador.equals(membro.getUtilizador()) && agregado.equals(membro.getAgregado()) && membro.isAtivo()) {
                return membro;
            }
        }
        return null;
    }

    // Valida os dados comuns ao registo e à alteração (autor é a participação de quem criou o movimento, se ainda ativa)
    private void validarDados(
            Agregado agregado,
            Membro autor,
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
        boolean eCrianca = autor != null && PapelAgregado.CRIANCA.equalsIgnoreCase(autor.getPapelAgregado().getDesignacao());
        boolean eDespesa = TipoRubrica.GASTO.equalsIgnoreCase(rubrica.getTipoRubrica().getDesignacao());
        if (eCrianca && !eDespesa) {
            throw new IllegalArgumentException("Uma criança só pode registar rubricas do tipo Despesa.");
        }

        // Não se pode registar nem alterar para um mês fechado do agregado
        FechoMensal fecho = procurarFecho(agregado, dataDocumento);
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

    // Valida que o movimento existe e que o utilizador da sessão o pode alterar ou eliminar
    private void validarAlteravel(Movimento movimento) {
        if (movimento == null || !movimento.isAtivo()) {
            throw new IllegalArgumentException("O movimento tem de existir e estar ativo.");
        }

        // Só o autor do movimento ou o Gestor do agregado o pode alterar ou eliminar
        Membro membro = procurarMembroAutenticado(movimento.getAgregado());
        boolean eAutor = membro.getUtilizador().equals(movimento.getUtilizador());
        boolean eGestor = PapelAgregado.GESTOR.equalsIgnoreCase(membro.getPapelAgregado().getDesignacao());
        if (!eAutor && !eGestor) {
            throw new IllegalArgumentException("Só o autor do movimento ou o Gestor do agregado o pode alterar ou eliminar.");
        }

        // O mês de origem não pode estar fechado (pela referência do movimento ou pelo fecho do agregado)
        if (movimento.getFechoMensal() != null && movimento.getFechoMensal().isBloqueado()) {
            throw new IllegalArgumentException("O movimento pertence a um mês fechado e não pode ser alterado.");
        }
        FechoMensal fechoOrigem = procurarFecho(movimento.getAgregado(), movimento.getDataDocumento());
        if (fechoOrigem != null && fechoOrigem.isBloqueado()) {
            throw new IllegalArgumentException("O movimento pertence a um mês fechado e não pode ser alterado.");
        }
    }
}