package com.gestaofinanceira.model.movimentos;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

// Representa um ganho ou uma despesa registada.
public class Movimento {

    // === Atributos ===
    // Guardam os dados do movimento, como o valor, as datas e as pessoas ou categorias relacionadas.
    private Integer id;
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

    // === Construtores ===
    // Cria um movimento vazio e define a data e os estados padrão.
    public Movimento() {
        this.dataRegisto = LocalDateTime.now();
        this.visivel = true;
        this.ativo = true;
    }

    // Cria um movimento com todos os dados indicados.
    public Movimento(Integer id, Utilizador utilizador, Agregado agregado, Rubrica rubrica, Fornecedor fornecedor, DespesaRecorrente despesaRecorrente, FechoMensal fechoMensal, BigDecimal valor, LocalDate dataDocumento, LocalDateTime dataRegisto, String descricao, String nomeComercial, Boolean necessario, Boolean visivel, Boolean ativo) {
        setId(id);
        setUtilizador(utilizador);
        setAgregado(agregado);
        setRubrica(rubrica);
        setFornecedor(fornecedor);
        setDespesaRecorrente(despesaRecorrente);
        setFechoMensal(fechoMensal);
        setValor(valor);
        setDataDocumento(dataDocumento);
        setDataRegisto(dataRegisto != null ? dataRegisto : LocalDateTime.now());
        setDescricao(descricao);
        setNomeComercial(nomeComercial);
        setNecessario(necessario);
        setVisivel(visivel != null ? visivel : true);
        setAtivo(ativo != null ? ativo : true);
    }

    // Cria um movimento manual novo, sem ID nem dados opcionais.
    public Movimento(Utilizador utilizador, Agregado agregado, Rubrica rubrica, BigDecimal valor, LocalDate dataDocumento, String descricao, Boolean necessario) {
        this(null, utilizador, agregado, rubrica, null, null, null,
             valor, dataDocumento, LocalDateTime.now(), descricao, null, necessario, true, true);
    }

    // === Getters e Setters ===
    // Devolve ou guarda o ID do movimento.
    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    // Devolve ou guarda o utilizador que registou o movimento.
    public Utilizador getUtilizador() {
        return utilizador;
    }

    public void setUtilizador(Utilizador utilizador) {
        if (utilizador == null) {
            throw new IllegalArgumentException("O utilizador autor do movimento é obrigatório.");
        }
        this.utilizador = utilizador;
    }

    // Devolve ou guarda o agregado a que o movimento pertence.
    public Agregado getAgregado() {
        return agregado;
    }

    public void setAgregado(Agregado agregado) {
        if (agregado == null) {
            throw new IllegalArgumentException("O agregado associado ao movimento é obrigatório.");
        }
        this.agregado = agregado;
    }

    // Devolve ou guarda a rubrica usada para classificar o movimento.
    public Rubrica getRubrica() {
        return rubrica;
    }

    public void setRubrica(Rubrica rubrica) {
        if (rubrica == null) {
            throw new IllegalArgumentException("A rubrica do movimento é obrigatória.");
        }
        this.rubrica = rubrica;
    }

    // Devolve ou guarda o fornecedor, se existir.
    public Fornecedor getFornecedor() {
        return fornecedor;
    }

    public void setFornecedor(Fornecedor fornecedor) {
        this.fornecedor = fornecedor;
    }

    // Devolve ou guarda a despesa recorrente relacionada, se existir.
    public DespesaRecorrente getDespesaRecorrente() {
        return despesaRecorrente;
    }

    public void setDespesaRecorrente(DespesaRecorrente despesaRecorrente) {
        this.despesaRecorrente = despesaRecorrente;
    }

    // Devolve ou guarda o fecho mensal relacionado, se existir.
    public FechoMensal getFechoMensal() {
        return fechoMensal;
    }

    public void setFechoMensal(FechoMensal fechoMensal) {
        this.fechoMensal = fechoMensal;
    }

    // Devolve ou guarda o valor do movimento, que tem de ser maior que zero.
    public BigDecimal getValor() {
        return valor;
    }

    public void setValor(BigDecimal valor) {
        if (valor == null) {
            throw new IllegalArgumentException("O montante do movimento não pode ser nulo.");
        }
        if (valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("O montante do movimento deve ser estritamente superior a zero.");
        }
        this.valor = valor;
    }

    // Devolve ou guarda a data a que o movimento diz respeito.
    public LocalDate getDataDocumento() {
        return dataDocumento;
    }

    public void setDataDocumento(LocalDate dataDocumento) {
        if (dataDocumento == null) {
            throw new IllegalArgumentException("A data do documento (ótica económica) é obrigatória.");
        }
        this.dataDocumento = dataDocumento;
    }

    // Devolve ou guarda a data e a hora em que o movimento foi registado.
    public LocalDateTime getDataRegisto() {
        return dataRegisto;
    }

    public void setDataRegisto(LocalDateTime dataRegisto) {
        this.dataRegisto = (dataRegisto != null) ? dataRegisto : LocalDateTime.now();
    }

    // Devolve ou guarda a descrição, que não pode ficar vazia.
    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        if (descricao == null || descricao.trim().isEmpty()) {
            throw new IllegalArgumentException("A descrição do movimento é obrigatória.");
        }
        this.descricao = descricao.trim();
    }

    // Devolve ou guarda o nome comercial, se tiver sido indicado.
    public String getNomeComercial() {
        return nomeComercial;
    }

    public void setNomeComercial(String nomeComercial) {
        this.nomeComercial = (nomeComercial != null && !nomeComercial.trim().isEmpty())
                ? nomeComercial.trim()
                : null;
    }

    // Devolve ou guarda se o movimento é necessário.
    public Boolean isNecessario() {
        return necessario;
    }

    public Boolean getNecessario() {
        return necessario;
    }

    public void setNecessario(Boolean necessario) {
        if (necessario == null) {
            throw new IllegalArgumentException("A indicação se o movimento é necessário ou supérfluo é obrigatória.");
        }
        this.necessario = necessario;
    }

    // Devolve ou guarda se o movimento deve aparecer.
    public Boolean isVisivel() {
        return visivel;
    }

    public Boolean getVisivel() {
        return visivel;
    }

    public void setVisivel(Boolean visivel) {
        this.visivel = (visivel != null) ? visivel : true;
    }

    // Devolve ou guarda se o movimento está ativo.
    public Boolean isAtivo() {
        return ativo;
    }

    public Boolean getAtivo() {
        return ativo;
    }

    public void setAtivo(Boolean ativo) {
        this.ativo = (ativo != null) ? ativo : true;
    }

    // === Métodos ===
    // Compara dois movimentos através do seu ID.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Movimento movimento = (Movimento) o;
        return Objects.equals(id, movimento.id);
    }

    // Cria um valor usado para organizar e encontrar este movimento.
    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    // Junta alguns dos dados do movimento numa linha de texto.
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
