package org.example.model.movimentos;

import java.time.LocalDate;
import java.util.ArrayList;

/**
 * DESPESA RECORRENTE — diagrama PK3 (caso de uso UC21).
 *
 * O que é: uma despesa que se repete sempre igual (renda, ginásio, Netflix...).
 * O utilizador regista-a UMA vez, com data de início, data de fim e periodicidade,
 * e o método gerarMovimentos() cria logo todos os movimentos da série.
 *
 * Regras:
 *   - a data de fim é obrigatória e tem de ser depois da data de início;
 *   - a série não pode ter mais de 5 anos;
 *   - ativa = false quando o utilizador termina a série antes do fim.
 *
 * Ligações a outras classes (pelo número de id):
 *   - periodicidadeId: a Periodicidade (SEMANAL, QUINZENAL, MENSAL, ANUAL);
 *   - cada Movimento gerado guarda o id desta despesa em despesaRecorrenteId.
 *
 * @author Ricardo Batista
 */
public class DespesaRecorrente {

    // ---------- atributos (iguais ao diagrama de classes) ----------
    private int id;              
    private LocalDate dataInicio; // data do primeiro movimento
    private LocalDate dataFim;    // data limite da série
    private boolean ativa;        // false = série terminada
    private int periodicidadeId;  // id da Periodicidade

    // ---------- construtores ----------

    /** Construtor vazio: cria o objeto sem dados (preenche-se depois com os set...). */
    public DespesaRecorrente() {
    }

    /** Construtor com todos os dados, exceto o id (o id é dado pelo Gestor quando se grava). */
    public DespesaRecorrente(LocalDate dataInicio, LocalDate dataFim, boolean ativa, int periodicidadeId) {
        this.dataInicio = dataInicio;
        this.dataFim = dataFim;
        this.ativa = ativa;
        this.periodicidadeId = periodicidadeId;
    }

    // ---------- métodos do diagrama ----------

    /**
     * Verifica as datas da série:
     *  - início e fim são obrigatórios;
     *  - o fim tem de ser depois do início;
     *  - a série dura no máximo 1 ano (ex.: de 01/01/2026 até 31/12/2026, no máximo 12 rendas).
     *
     * @return true se as datas estiverem corretas
     */
    public boolean datasValidas() {
        if (dataInicio == null || dataFim == null) {
            return false;
        }
        if (!dataFim.isAfter(dataInicio)) {
            return false;
        }
        if (!dataFim.isBefore(dataInicio.plusYears(1))) {
            return false; // chega ou passa 1 ano depois do início
        }
        return true;
    }

    /**
     * Cria os movimentos da série, desde a dataInicio até à dataFim.
     * Os que têm data no futuro ficam com visivel = false.
     *
     * Exemplo: renda de 700 euros, MENSAL, de 01/01/2026 a 31/12/2026 -> 12 movimentos.
     *
     * @param modelo        o movimento preenchido no ecrã (valor, rubrica, descrição...)
     * @param periodicidade "SEMANAL", "QUINZENAL", "MENSAL" ou "ANUAL"
     * @return a lista de movimentos (vazia se as datas ou a periodicidade estiverem erradas)
     */
    public ArrayList<Movimento> gerarMovimentos(Movimento modelo, String periodicidade) {
        ArrayList<Movimento> lista = new ArrayList<>();
        if (!datasValidas()) {
            return lista;
        }
        if (calcularData(periodicidade, 1) == null) {
            return lista; // periodicidade desconhecida
        }
        LocalDate hoje = LocalDate.now();
        int n = 0;
        LocalDate data = dataInicio;
        while (data != null && !data.isAfter(dataFim)) {
            Movimento m = modelo.copiar();
            m.setDataDocumento(data);
            m.setVisivel(!data.isAfter(hoje)); // futuro = escondido
            m.setAtivo(true);
            m.setDespesaRecorrenteId(id);
            lista.add(m);

            n = n + 1;
            data = calcularData(periodicidade, n);
        }
        return lista;
    }

    /**
     * Data do movimento número n da série, contada sempre a partir da dataInicio.
     * (Assim uma renda a 31/01 fica a 28/02 e volta a 31/03.)
     * Devolve null se a periodicidade não for conhecida.
     */
    private LocalDate calcularData(String periodicidade, int n) {
        if (periodicidade.equals("SEMANAL")) {
            return dataInicio.plusWeeks(n);
        } else if (periodicidade.equals("QUINZENAL")) {
            return dataInicio.plusWeeks(2 * n);
        } else if (periodicidade.equals("MENSAL")) {
            return dataInicio.plusMonths(n);
        } else if (periodicidade.equals("ANUAL")) {
            return dataInicio.plusYears(n);
        } else {
            return null;
        }
    }

    // ---------- getters e setters ----------

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public LocalDate getDataInicio() {
        return dataInicio;
    }

    public void setDataInicio(LocalDate dataInicio) {
        this.dataInicio = dataInicio;
    }

    public LocalDate getDataFim() {
        return dataFim;
    }

    public void setDataFim(LocalDate dataFim) {
        this.dataFim = dataFim;
    }

    public boolean isAtiva() {
        return ativa;
    }

    public void setAtiva(boolean ativa) {
        this.ativa = ativa;
    }

    public int getPeriodicidadeId() {
        return periodicidadeId;
    }

    public void setPeriodicidadeId(int periodicidadeId) {
        this.periodicidadeId = periodicidadeId;
    }

    /** Texto que aparece quando se mostra o objeto (por exemplo numa lista do ecrã). */
    @Override
    public String toString() {
        return "De " + dataInicio + " a " + dataFim;
    }
}
