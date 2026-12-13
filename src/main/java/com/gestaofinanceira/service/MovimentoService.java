package com.gestaofinanceira.service;

import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.fechomensal.FechoMensal;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// Serviço responsável pelo registo e validação de movimentos financeiros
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

        // Não se pode registar num mês fechado do agregado
        FechoMensal fecho = procurarFecho(agregado, dataDocumento);
        if (fecho != null && fecho.isBloqueado()) {
            throw new IllegalArgumentException("Não é possível registar movimentos num mês fechado.");
        }

        // Cria o movimento com a data de registo atual, ativo e visível
        return new Movimento(null, membro.getUtilizador(), agregado, rubrica,
                null, null, null, valor, dataDocumento, LocalDateTime.now(),
                descricao, nomeComercial, necessario, true, true);
    }

    // Procura a participação ativa do utilizador da sessão no agregado indicado
    private Membro procurarMembroAutenticado(Agregado agregado) {
        Sessao sessao = authService.obterSessaoAtiva()
                .orElseThrow(() -> new IllegalArgumentException("É preciso iniciar sessão para registar movimentos."));
        if (agregado == null) {
            throw new IllegalArgumentException("O agregado é obrigatório.");
        }

        for (Membro membro : membros) {
            if (sessao.getUtilizador().equals(membro.getUtilizador())
                    && agregado.equals(membro.getAgregado())
                    && membro.isAtivo()) {
                return membro;
            }
        }
        throw new IllegalArgumentException("O utilizador autenticado não tem participação ativa neste agregado.");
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
}