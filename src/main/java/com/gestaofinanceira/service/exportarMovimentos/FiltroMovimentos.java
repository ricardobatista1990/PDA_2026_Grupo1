package com.gestaofinanceira.service.exportarMovimentos;

import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.time.LocalDate;

/**
 * Filtros escolhidos no ecrã do histórico (D17) e usados na exportação (D19b · UC30–32).
 * <p>
 * Cada campo a {@code null} (ou texto vazio) significa <b>"todos"</b>. Os mesmos filtros são
 * passados ao {@code ConsultaMovimentoService}, por isso o ficheiro exportado tem exatamente
 * os movimentos que o utilizador vê no ecrã.
 */
public class FiltroMovimentos {

    private LocalDate inicio;
    private LocalDate fim;
    private Rubrica rubrica;
    private Fornecedor fornecedor;
    private Utilizador autor;
    private String tipo;
    private Boolean necessario;
    private String pesquisa;

    /** Sem filtros: exporta todos os movimentos visíveis para o membro. */
    public FiltroMovimentos() {
    }

    /**
     * Define o período (pela data do documento, datas incluídas).
     *
     * @throws IllegalArgumentException se o início for depois do fim
     */
    public FiltroMovimentos periodo(LocalDate inicio, LocalDate fim) {
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new IllegalArgumentException("O início não pode ser posterior ao fim.");
        }
        this.inicio = inicio;
        this.fim = fim;
        return this;
    }

    public FiltroMovimentos rubrica(Rubrica rubrica) {
        this.rubrica = rubrica;
        return this;
    }

    public FiltroMovimentos fornecedor(Fornecedor fornecedor) {
        this.fornecedor = fornecedor;
        return this;
    }

    public FiltroMovimentos autor(Utilizador autor) {
        this.autor = autor;
        return this;
    }

    /** "Gasto" ou "Rendimento" (designação do catálogo {@code tipo_rubrica}). */
    public FiltroMovimentos tipo(String tipo) {
        this.tipo = tipo == null || tipo.isBlank() ? null : tipo.strip();
        return this;
    }

    public FiltroMovimentos necessario(Boolean necessario) {
        this.necessario = necessario;
        return this;
    }

    /** Texto a procurar na descrição ou no nome comercial. */
    public FiltroMovimentos pesquisa(String pesquisa) {
        this.pesquisa = pesquisa == null || pesquisa.isBlank() ? null : pesquisa.strip();
        return this;
    }

    public LocalDate getInicio() {
        return inicio;
    }

    public LocalDate getFim() {
        return fim;
    }

    public Rubrica getRubrica() {
        return rubrica;
    }

    public Fornecedor getFornecedor() {
        return fornecedor;
    }

    public Utilizador getAutor() {
        return autor;
    }

    public String getTipo() {
        return tipo;
    }

    public Boolean getNecessario() {
        return necessario;
    }

    public String getPesquisa() {
        return pesquisa;
    }
}
