package com.gestaofinanceira.controller.movimentos;

import com.gestaofinanceira.model.movimentos.DespesaRecorrente;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.movimentos.Periodicidade;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Regras das despesas recorrentes (cartão D15, UC21, RF-REC-01..04, RN-08).
 *
 * <p>Tal como os outros serviços do grupo, esta classe não grava nada: recebe as
 * listas já carregadas, valida, e devolve os movimentos que o DAO deve gravar
 * (quando houver base de dados).</p>
 *
 * <p>A aplicação usa o calendário para os períodos mensais e anuais.
 * As datas são calculadas a partir do dia inicial, mesmo depois de um mês curto.</p>
 *
 * @author Ricardo Batista
 */
public class DespesaRecorrenteService {

    private static final String MENSAL = "Mensal";
    private static final String ANUAL = "Anual";

    private final boolean mensalEAnualPorCalendario;

    /**
     * @param mensalEAnualPorCalendario {@code true}: "Mensal" soma 1 mês e "Anual" soma 1 ano
     *                                  (calendário). {@code false}: todas as periodicidades
     *                                  somam {@code numeroDias} (30, 365...).
     */
    public DespesaRecorrenteService(boolean mensalEAnualPorCalendario) {
        this.mensalEAnualPorCalendario = mensalEAnualPorCalendario;
    }

    // ------------------------------------------------------------------ datas da série

    /**
     * Calcula todas as datas da série, da data de início até à data de fim (inclusive).
     */
    public List<LocalDate> calcularDatas(DespesaRecorrente serie) {
        exigirSerieValida(serie);
        List<LocalDate> datas = new ArrayList<>();
        int n = 0;
        LocalDate data = serie.getDataInicio();
        while (!data.isAfter(serie.getDataFim())) {
            datas.add(data);
            n++;
            data = dataDaOcorrencia(serie.getDataInicio(), serie.getPeriodicidade(), n);
        }
        return datas;
    }

    // Conta sempre a partir da data de início (evita o 31 jan -> 28 fev -> 28 mar).
    private LocalDate dataDaOcorrencia(LocalDate inicio, Periodicidade periodicidade, int n) {
        String nome = periodicidade.getDesignacao() == null ? "" : periodicidade.getDesignacao().trim();
        if (mensalEAnualPorCalendario && nome.equalsIgnoreCase(MENSAL)) {
            return inicio.plusMonths(n);
        }
        if (mensalEAnualPorCalendario && nome.equalsIgnoreCase(ANUAL)) {
            return inicio.plusYears(n);
        }
        return inicio.plusDays(periodicidade.getNumeroDias() * n);
    }

    // ------------------------------------------------------------------ UC21 · gerar a série

    /**
     * Gera os movimentos da série a partir do movimento preenchido no formulário (UC18).
     *
     * <ul>
     *   <li>Cada movimento fica ligado à série (RN-08: fica identificado como gerado).</li>
     *   <li>Visíveis: as ocorrências até hoje, inclusive.</li>
     *   <li>Sem duplicação: se já existe um movimento desta série nessa data (mesmo eliminado),
     *       não é gerado outra vez.</li>
     * </ul>
     *
     * @param modelo      movimento preenchido no formulário (não é gravado; serve de molde)
     * @param serie       série com periodicidade, data de início e data de fim
     * @param hoje        data de hoje (passada de fora para os testes não dependerem do relógio)
     * @param existentes  movimentos já gravados (podem ser de várias séries)
     * @return só os movimentos novos, que devem ser gravados todos ou nenhum (E1)
     */
    public List<Movimento> gerarMovimentos(Movimento modelo, DespesaRecorrente serie, LocalDate hoje,
            List<Movimento> existentes) {
        exigirSerieValida(serie);
        if (!Boolean.TRUE.equals(serie.isAtiva())) {
            throw new IllegalStateException("A série está terminada; não é possível gerar movimentos.");
        }
        if (modelo == null) {
            throw new IllegalArgumentException("O movimento de origem é obrigatório.");
        }
        if (hoje == null) {
            throw new IllegalArgumentException("A data de hoje é obrigatória.");
        }
        if (!serie.getDataInicio().equals(modelo.getDataDocumento())) {
            throw new IllegalArgumentException("A data de início da série tem de ser a data do movimento.");
        }
        List<Movimento> lista = existentes == null ? List.of() : existentes;

        List<Movimento> novos = new ArrayList<>();
        for (LocalDate data : calcularDatas(serie)) {
            if (jaExiste(serie, data, lista)) {
                continue;
            }
            Movimento movimento = new Movimento(modelo.getUtilizador(), modelo.getAgregado(), modelo.getRubrica(),
                    modelo.getValor(), data, modelo.getDescricao(), modelo.getNecessario());
            movimento.setFornecedor(modelo.getFornecedor());
            movimento.setNomeComercial(modelo.getNomeComercial());
            movimento.setDespesaRecorrente(serie);
            movimento.setVisivel(!data.isAfter(hoje));
            novos.add(movimento);
        }
        return novos;
    }

    private boolean jaExiste(DespesaRecorrente serie, LocalDate data, List<Movimento> existentes) {
        for (Movimento movimento : existentes) {
            if (movimento != null && serie.equals(movimento.getDespesaRecorrente()) && data.equals(movimento.getDataDocumento())) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ RF-REC-03 · mostrar ocorrências vencidas

    /**
     * No fecho do mês (UC34) ou ao abrir a aplicação com meses em atraso: mostra os movimentos
     * recorrentes ocultos até ao dia indicado (inclusive), respeitando os meses fechados.
     *
     * @return os movimentos que mudaram (para o DAO gravar)
     */
    public List<Movimento> tornarVisiveisAte(LocalDate limite, List<Movimento> movimentos) {
        if (limite == null) {
            throw new IllegalArgumentException("A data limite é obrigatória.");
        }
        List<Movimento> alterados = new ArrayList<>();
        if (movimentos == null) {
            return alterados;
        }
        for (Movimento movimento : movimentos) {
            if (movimento != null && isGeradoPorSerie(movimento) && Boolean.TRUE.equals(movimento.isAtivo())
                    && !Boolean.TRUE.equals(movimento.isVisivel())
                    && (movimento.getFechoMensal() == null || !movimento.getFechoMensal().isBloqueado())
                    && !movimento.getDataDocumento().isAfter(limite)) {
                movimento.setVisivel(true);
                alterados.add(movimento);
            }
        }
        return alterados;
    }

    // ------------------------------------------------------------------ RF-REC-04 · alterar

    /**
     * Opção "só este": altera apenas este movimento. Valores {@code null} não mudam nada.
     *
     * <p><b>Tudo ou nada:</b> o valor e a descrição são validados antes de mexer no movimento.
     * Se algum for inválido, o movimento fica exatamente como estava.</p>
     */
    public void alterarSoEste(Movimento movimento, BigDecimal novoValor, String novaDescricao) {
        exigirMovimentoDeSerie(movimento);
        validarAlteracao(novoValor, novaDescricao);
        List<Movimento> destino = new ArrayList<>();
        destino.add(movimento);
        aplicarATodos(destino, novoValor, novaDescricao);
    }

    /**
     * Opção "este e os seguintes": altera este movimento e os da mesma série com data igual ou
     * posterior. Os anteriores não mudam.
     *
     * <p><b>Tudo ou nada:</b> primeiro valida os dados e escolhe todos os movimentos a alterar;
     * só depois altera. Se algo falhar a meio, os movimentos já alterados voltam ao que eram,
     * para a série nunca ficar meio alterada.</p>
     *
     * @return os movimentos alterados (para o DAO gravar)
     */
    public List<Movimento> alterarEsteESeguintes(Movimento movimento, List<Movimento> movimentosDaSerie,
            BigDecimal novoValor, String novaDescricao) {
        // 1) Validar tudo (nada muda se falhar)
        exigirMovimentoDeSerie(movimento);
        validarAlteracao(novoValor, novaDescricao);

        // 2) Escolher os destinatários (ainda sem alterar)
        List<Movimento> alterados = new ArrayList<>();
        alterados.add(movimento);
        for (Movimento movimentoDaLista : seguintes(movimento.getDespesaRecorrente(), movimentosDaSerie,
                movimento.getDataDocumento())) {
            if (movimentoDaLista != movimento) {
                alterados.add(movimentoDaLista);
            }
        }

        // 3) Alterar
        aplicarATodos(alterados, novoValor, novaDescricao);
        return alterados;
    }

    /**
     * Valida o novo valor e a nova descrição com as regras do próprio {@link Movimento}
     * (num movimento de rascunho, que é deitado fora). Assim as regras não ficam repetidas aqui.
     */
    private void validarAlteracao(BigDecimal novoValor, String novaDescricao) {
        if (novoValor == null && novaDescricao == null) {
            throw new IllegalArgumentException("Indique o novo valor e/ou a nova descrição.");
        }
        Movimento rascunho = new Movimento();
        if (novoValor != null) {
            rascunho.setValor(novoValor);
        }
        if (novaDescricao != null) {
            rascunho.setDescricao(novaDescricao);
        }
    }

    /**
     * Aplica as alterações a todos. Guarda antes o valor e a descrição de cada um: se alguma
     * alteração falhar, repõe os que já tinham sido alterados e volta a lançar o erro.
     */
    private void aplicarATodos(List<Movimento> destino, BigDecimal novoValor, String novaDescricao) {
        List<BigDecimal> valoresAntes = new ArrayList<>();
        List<String> descricoesAntes = new ArrayList<>();
        for (Movimento movimento : destino) {
            valoresAntes.add(movimento.getValor());
            descricoesAntes.add(movimento.getDescricao());
        }
        int feitos = 0;
        try {
            for (Movimento movimentoDaLista : destino) {
                if (novoValor != null) {
                    movimentoDaLista.setValor(novoValor);
                }
                if (novaDescricao != null) {
                    movimentoDaLista.setDescricao(novaDescricao);
                }
                feitos++;
            }
        } catch (RuntimeException e) {
            for (int i = 0; i <= feitos && i < destino.size(); i++) {
                repor(destino.get(i), valoresAntes.get(i), descricoesAntes.get(i));
            }
            throw e;
        }
    }

    private void repor(Movimento movimento, BigDecimal valor, String descricao) {
        if (valor != null) {
            movimento.setValor(valor);
        }
        if (descricao != null) {
            movimento.setDescricao(descricao);
        }
    }

    // ------------------------------------------------------------------ terminar a série

    /**
     * Termina a série: elimina (lógico) os movimentos a partir da data indicada e marca a série
     * como inativa. Os movimentos anteriores ficam como estão.
     *
     * @return os movimentos eliminados (para o DAO gravar)
     */
    public List<Movimento> terminarSerie(DespesaRecorrente serie, List<Movimento> movimentos, LocalDate aPartirDe) {
        exigirSerieValida(serie);
        if (aPartirDe == null) {
            throw new IllegalArgumentException("A data a partir da qual a série termina é obrigatória.");
        }
        List<Movimento> eliminados = seguintes(serie, movimentos, aPartirDe);
        for (Movimento movimento : eliminados) {
            movimento.setAtivo(false);
        }
        LocalDate novoFim = aPartirDe.minusDays(1);
        if (!novoFim.isBefore(serie.getDataInicio()) && novoFim.isBefore(serie.getDataFim())) {
            serie.setDataFim(novoFim);
        }
        serie.setAtiva(false);
        return eliminados;
    }

    // ------------------------------------------------------------------ RN-08

    /** Indica se o movimento foi gerado por uma despesa recorrente. */
    public boolean isGeradoPorSerie(Movimento movimento) {
        return movimento != null && movimento.getDespesaRecorrente() != null;
    }

    // ------------------------------------------------------------------ auxiliares

    // Movimentos ativos da série com data igual ou posterior a "desde".
    private List<Movimento> seguintes(DespesaRecorrente serie, List<Movimento> movimentos, LocalDate desde) {
        List<Movimento> resultado = new ArrayList<>();
        if (movimentos == null) {
            return resultado;
        }
        for (Movimento movimento : movimentos) {
            if (movimento != null && serie.equals(movimento.getDespesaRecorrente()) && Boolean.TRUE.equals(movimento.isAtivo())
                    && !movimento.getDataDocumento().isBefore(desde)) {
                resultado.add(movimento);
            }
        }
        return resultado;
    }

    private void exigirSerieValida(DespesaRecorrente serie) {
        if (serie == null) {
            throw new IllegalArgumentException("O gasto recorrente é obrigatório.");
        }
        if (serie.getPeriodicidade() == null || serie.getDataInicio() == null || serie.getDataFim() == null) {
            throw new IllegalArgumentException("A série precisa de periodicidade, data de início e data de fim.");
        }
        Long dias = serie.getPeriodicidade().getNumeroDias();
        if (dias == null || dias <= 0) {
            throw new IllegalArgumentException("A periodicidade precisa de um número de dias positivo.");
        }
    }

    private void exigirMovimentoDeSerie(Movimento movimento) {
        if (movimento == null) {
            throw new IllegalArgumentException("O movimento é obrigatório.");
        }
        if (!isGeradoPorSerie(movimento)) {
            throw new IllegalArgumentException("O movimento não pertence a nenhum gasto recorrente.");
        }
        if (!Boolean.TRUE.equals(movimento.isAtivo())) {
            throw new IllegalStateException("O movimento foi eliminado e não pode ser alterado.");
        }
    }
}
