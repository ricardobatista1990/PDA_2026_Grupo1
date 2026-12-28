package com.gestaofinanceira.model.movimentos;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.fechomensal.FechoMensal;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Entidade central transacional representando um ganho ou despesa real.
 * Mapeamento da tabela SQL: movimento
 */
public class Movimento implements EntidadeIdentificavel {

    // -- Atributos --

    // Dados que identificam e descrevem o movimento.
    private Long id;
    private Utilizador utilizador;
    private Agregado agregado;
    private Rubrica rubrica;
    private Fornecedor fornecedor;
    private DespesaRecorrente despesaRecorrente;
    private FechoMensal fechoMensal;
    private BigDecimal valor;
    private LocalDate dataDocumento;
    private LocalDateTime dataRegisto;
    private String descricao;
    private String nomeComercial;
    private Boolean necessario;
    private Boolean visivel = true;
    private Boolean ativo = true;

    // -- Construtores --

    // Cria um movimento vazio com a data atual e opções ativadas.
    public Movimento() {
        this.dataRegisto = LocalDateTime.now();
        this.visivel = true;
        this.ativo = true;
    }

    // Cria um movimento com todos os dados.
    public Movimento(Long id, Utilizador utilizador, Agregado agregado, Rubrica rubrica, Fornecedor fornecedor,
            DespesaRecorrente despesaRecorrente, FechoMensal fechoMensal, BigDecimal valor,
            LocalDate dataDocumento, LocalDateTime dataRegisto, String descricao, String nomeComercial,
            Boolean necessario, Boolean visivel, Boolean ativo) {
        ValidacaoId.validar(id);
        setId(id);
        setUtilizador(utilizador);
        setAgregado(agregado);
        setRubrica(rubrica);
        setFornecedor(fornecedor);
        setDespesaRecorrente(despesaRecorrente);
        setValor(valor);
        setDataDocumento(dataDocumento);
        setFechoMensal(fechoMensal);
        setDataRegisto(dataRegisto);
        setDescricao(descricao);
        setNomeComercial(nomeComercial);
        setNecessario(necessario);
        setVisivel(visivel);
        setAtivo(ativo);
    }

    // Cria um movimento simples sem dados opcionais.
    public Movimento(Utilizador utilizador, Agregado agregado, Rubrica rubrica, BigDecimal valor,
            LocalDate dataDocumento, String descricao, Boolean necessario) {
        this(null, utilizador, agregado, rubrica, null, null, null, valor, dataDocumento, LocalDateTime.now(),
                descricao, null, necessario, true, true);
    }

    // -- Getters e Setters --

    // Devolve o identificador do movimento.
    public Long getId() {
        return id;
    }

    // Guarda o identificador, impedindo valores inválidos ou alterações.
    public void setId(Long id) {
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        this.id = id;
    }

    // Devolve o utilizador que criou o movimento.
    public Utilizador getUtilizador() {
        return utilizador;
    }

    // Guarda o utilizador que criou o movimento.
    public void setUtilizador(Utilizador utilizador) {
        if (utilizador == null) {
            throw new IllegalArgumentException("O utilizador autor do movimento é obrigatório.");
        }
        this.utilizador = utilizador;
    }

    // Devolve o agregado associado ao movimento.
    public Agregado getAgregado() {
        return agregado;
    }

    // Guarda o agregado associado ao movimento.
    public void setAgregado(Agregado agregado) {
        if (agregado == null) {
            throw new IllegalArgumentException("O agregado associado ao movimento é obrigatório.");
        }
        validarAgregadoDoFecho(agregado, fechoMensal);
        this.agregado = agregado;
    }

    // Devolve a rubrica do movimento.
    public Rubrica getRubrica() {
        return rubrica;
    }

    // Guarda a rubrica do movimento.
    public void setRubrica(Rubrica rubrica) {
        if (rubrica == null) {
            throw new IllegalArgumentException("A categoria do movimento é obrigatória.");
        }
        this.rubrica = rubrica;
    }

    // Devolve o fornecedor do movimento.
    public Fornecedor getFornecedor() {
        return fornecedor;
    }

    // Guarda o fornecedor do movimento.
    public void setFornecedor(Fornecedor fornecedor) {
        this.fornecedor = fornecedor;
    }

    // Devolve a despesa recorrente associada.
    public DespesaRecorrente getDespesaRecorrente() {
        return despesaRecorrente;
    }

    // Guarda a despesa recorrente associada.
    public void setDespesaRecorrente(DespesaRecorrente despesaRecorrente) {
        this.despesaRecorrente = despesaRecorrente;
    }

    // Devolve o fecho mensal associado.
    public FechoMensal getFechoMensal() {
        return fechoMensal;
    }

    // Guarda o fecho mensal associado.
    public void setFechoMensal(FechoMensal fechoMensal) {
        validarAgregadoDoFecho(agregado, fechoMensal);
        validarPeriodoDoFecho(dataDocumento, fechoMensal);
        this.fechoMensal = fechoMensal;
    }

    private static void validarAgregadoDoFecho(Agregado agregado, FechoMensal fechoMensal) {
        if (fechoMensal != null && (agregado == null || !agregado.equals(fechoMensal.getAgregado()))) {
            throw new IllegalArgumentException("O fecho mensal deve pertencer ao agregado do movimento.");
        }
    }

    private static void validarPeriodoDoFecho(LocalDate dataDocumento, FechoMensal fechoMensal) {
        if (fechoMensal == null) {
            return;
        }
        if (dataDocumento == null || !Integer.valueOf(dataDocumento.getYear()).equals(fechoMensal.getAno())
                || !Integer.valueOf(dataDocumento.getMonthValue()).equals(fechoMensal.getMes())) {
            throw new IllegalArgumentException("O fecho mensal deve corresponder ao mês da data do documento.");
        }
    }

    // Devolve o valor do movimento.
    public BigDecimal getValor() {
        return valor;
    }

    // Guarda um valor positivo para o movimento.
    public void setValor(BigDecimal valor) {
        if (valor == null) {
            throw new IllegalArgumentException("O valor do movimento é obrigatório.");
        }
        if (valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("O valor do movimento tem de ser maior que zero.");
        }
        if (valor.stripTrailingZeros().scale() > 2 || valor.compareTo(new BigDecimal("9999999999.99")) > 0) {
            throw new IllegalArgumentException("Verifica o valor do movimento. O máximo é 9 999 999 999,99 € e só podes usar duas casas decimais.");
        }
        this.valor = valor;
    }

    // Devolve a data do documento.
    public LocalDate getDataDocumento() {
        return dataDocumento;
    }

    // Guarda a data do documento.
    public void setDataDocumento(LocalDate dataDocumento) {
        if (dataDocumento == null) {
            throw new IllegalArgumentException("A data do documento (ótica económica) é obrigatória.");
        }
        validarPeriodoDoFecho(dataDocumento, fechoMensal);
        this.dataDocumento = dataDocumento;
    }

    // Devolve a data de registo.
    public LocalDateTime getDataRegisto() {
        return dataRegisto;
    }

    // Guarda a data de registo ou usa a data atual.
    public void setDataRegisto(LocalDateTime dataRegisto) {
        this.dataRegisto = dataRegisto != null ? dataRegisto : LocalDateTime.now();
    }

    // Devolve a descrição do movimento.
    public String getDescricao() {
        return descricao;
    }

    // Guarda uma descrição válida.
    public void setDescricao(String descricao) {
        if (descricao == null || descricao.trim().isEmpty()) {
            throw new IllegalArgumentException("A descrição do movimento é obrigatória.");
        }
        String texto = descricao.trim();
        if (texto != null && texto.codePointCount(0, texto.length()) > 255) {
            throw new IllegalArgumentException("A descrição não pode ter mais de 255 caracteres.");
        }
        this.descricao = texto;
    }

    // Devolve o nome comercial do movimento.
    public String getNomeComercial() {
        return nomeComercial;
    }

    // Guarda o nome comercial ou deixa-o vazio.
    public void setNomeComercial(String nomeComercial) {
        String texto = (nomeComercial != null && !nomeComercial.trim().isEmpty()) ? nomeComercial.trim() : null;
        if (texto != null && texto.codePointCount(0, texto.length()) > 255) {
            throw new IllegalArgumentException("O nome comercial não pode ter mais de 255 caracteres.");
        }
        this.nomeComercial = texto;
    }

    // Devolve a indicação de movimento necessário.
    public Boolean isNecessario() {
        return necessario;
    }

    // Devolve a indicação de movimento necessário.
    public Boolean getNecessario() {
        return necessario;
    }

    // Guarda a indicação de movimento necessário.
    public void setNecessario(Boolean necessario) {
        if (necessario == null) {
            throw new IllegalArgumentException("A indicação se o movimento é necessário ou supérfluo é obrigatória.");
        }
        this.necessario = necessario;
    }

    // Devolve a indicação de movimento visível.
    public Boolean isVisivel() {
        return visivel;
    }

    // Devolve a indicação de movimento visível.
    public Boolean getVisivel() {
        return visivel;
    }

    // Guarda a indicação de visibilidade.
    public void setVisivel(Boolean visivel) {
        this.visivel = visivel != null ? visivel : true;
    }

    // Devolve a indicação de movimento ativo.
    public Boolean isAtivo() {
        return ativo;
    }

    // Devolve a indicação de movimento ativo.
    public Boolean getAtivo() {
        return ativo;
    }

    // Guarda a indicação de atividade.
    public void setAtivo(Boolean ativo) {
        this.ativo = ativo != null ? ativo : true;
    }

    // -- Métodos Auxiliares --

    // Verifica se dois movimentos têm o mesmo identificador.
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Movimento outro
                && id != null
                && id.equals(outro.id);
    }

    // Devolve o código usado para organizar o movimento em listas.
    @Override
    public int hashCode() {
        return Movimento.class.hashCode();
    }

    // Devolve um texto simples com os dados principais do movimento.
    @Override
    public String toString() {
        return "Movimento{" +
                "id=" + id +
                ", valor=" + valor +
                ", dataDocumento=" + dataDocumento +
                ", descricao='" + descricao + '\'' +
                ", necessario=" + necessario +
                ", visivel=" + visivel +
                ", ativo=" + ativo +
                '}';
    }
}
