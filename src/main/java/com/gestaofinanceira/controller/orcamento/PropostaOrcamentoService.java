package com.gestaofinanceira.controller.orcamento;

import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Propostas de orçamento (cartão D09, UC09 a UC12, RF-ORC-02, 03, 05, 10, 11).
 *
 * <p><b>Sem persistência inventada:</b> o SQL não tem tabela de propostas. Por isso:</p>
 * <ul>
 *   <li>a <b>proposta</b> é o próprio {@link OrcamentoAnual} com as suas {@link LinhaOrcamento}
 *       (valores <b>anuais</b>);</li>
 *   <li>a <b>decisão</b> de cada membro fica no <b>estado de participação</b> do {@link Membro}
 *       (tabela {@code estado_participacao}): Pendente → Ativa (aceitar) ou Pendente → Saiu
 *       (eliminar a proposta);</li>
 *   <li>as <b>sugestões</b> não ficam guardadas: são devolvidas para seguirem por notificação.</li>
 * </ul>
 *
 * <p>Não grava nada: recebe os objetos já carregados e devolve os resultados.</p>
 *
 * @author Ricardo Batista
 */
public class PropostaOrcamentoService {

    private static final BigDecimal CEM = new BigDecimal("100");
    private static final int CASAS = 2;

    // ================================================================== UC12 · gerar a proposta

    /**
     * Opção 1: copia as linhas do orçamento do ano anterior (mesmos valores anuais).
     * Ficam de fora as rubricas desativadas (RN-12) e as que o orçamento novo já tem.
     */
    public List<LinhaOrcamento> gerarPeloAnoAnterior(OrcamentoAnual orcamento, List<LinhaOrcamento> linhasExistentes,
            List<LinhaOrcamento> linhasAnoAnterior) {
        exigirEmPreparacao(orcamento, linhasExistentes);
        if (linhasAnoAnterior == null || linhasAnoAnterior.isEmpty()) {
            throw new IllegalArgumentException("Não existe orçamento do ano anterior para usar como base.");
        }
        List<LinhaOrcamento> proposta = new ArrayList<>();
        for (LinhaOrcamento antiga : linhasAnoAnterior) {
            OrcamentoAnual anterior = antiga.getOrcamentoAnual();
            if (anterior.getAno() != orcamento.getAno() - 1 || !mesmo(anterior.getAgregado(), orcamento.getAgregado())) {
                throw new IllegalArgumentException("As linhas indicadas não são do ano anterior deste agregado.");
            }
            Rubrica rubrica = antiga.getRubrica();
            if (rubrica.isAtivo() && procurarLinha(linhasExistentes, rubrica) == null
                    && procurarLinha(proposta, rubrica) == null) {
                proposta.add(new LinhaOrcamento(orcamento, rubrica, antiga.getValorPrevisto(),
                        antiga.getPercentagemRendimento()));
            }
        }
        if (proposta.isEmpty()) {
            throw new IllegalArgumentException("Não há linhas do ano anterior que possam ser copiadas.");
        }
        return proposta;
    }

    /**
     * Opção 2: distribui uma percentagem do rendimento em <b>partes iguais</b> pelas rubricas de
     * gasto escolhidas. Os cêntimos que sobram vão para as primeiras, para a soma dar certo.
     *
     * <p>Exemplo: rendimento 18 000 €, distribuir 80% = 14 400 € por 3 rubricas = 4 800 € cada.</p>
     */
    public List<LinhaOrcamento> gerarEmPartesIguais(OrcamentoAnual orcamento, List<LinhaOrcamento> linhasExistentes,
            BigDecimal percentagemADistribuir, List<Rubrica> rubricas) {
        exigirEmPreparacao(orcamento, linhasExistentes);
        BigDecimal rendimento = exigirRendimento(linhasExistentes);
        BigDecimal percentagem = validarPercentagem(percentagemADistribuir, "A percentagem a distribuir");
        if (rubricas == null || rubricas.isEmpty()) {
            throw new IllegalArgumentException("Escolha pelo menos uma rubrica de gasto.");
        }
        List<Rubrica> verificadas = new ArrayList<>();
        for (Rubrica rubrica : rubricas) {
            exigirRubricaNova(rubrica, linhasExistentes, verificadas);
            verificadas.add(rubrica);
        }

        BigDecimal total = rendimento.multiply(percentagem).divide(CEM, CASAS, RoundingMode.HALF_UP);
        int n = verificadas.size();
        BigDecimal base = total.divide(BigDecimal.valueOf(n), CASAS, RoundingMode.DOWN);
        int centimosQueSobram = total.subtract(base.multiply(BigDecimal.valueOf(n))).movePointRight(CASAS).intValueExact();
        BigDecimal percentagemDeCada = percentagem.divide(BigDecimal.valueOf(n), CASAS, RoundingMode.HALF_UP);

        List<LinhaOrcamento> proposta = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            BigDecimal valor = i < centimosQueSobram ? base.add(new BigDecimal("0.01")) : base;
            proposta.add(new LinhaOrcamento(orcamento, verificadas.get(i), valor, percentagemDeCada));
        }
        return proposta;
    }

    /**
     * Opção 3 (relatório, UC12): o Gestor indica a percentagem de cada rubrica. A soma não pode
     * passar a percentagem a distribuir. Usar um {@code LinkedHashMap} para manter a ordem.
     *
     * <p>Exemplo: rendimento 18 000 €, distribuir 80%: Habitação 30% → 5 400 €, Supermercado 20% →
     * 3 600 €, Lazer 30% → 5 400 €. Os outros 20% ficam para poupança.</p>
     */
    public List<LinhaOrcamento> gerarPorRubrica(OrcamentoAnual orcamento, List<LinhaOrcamento> linhasExistentes,
            BigDecimal percentagemADistribuir, Map<Rubrica, BigDecimal> percentagens) {
        exigirEmPreparacao(orcamento, linhasExistentes);
        BigDecimal rendimento = exigirRendimento(linhasExistentes);
        BigDecimal aDistribuir = validarPercentagem(percentagemADistribuir, "A percentagem a distribuir");
        if (percentagens == null || percentagens.isEmpty()) {
            throw new IllegalArgumentException("Escolha pelo menos uma rubrica de gasto.");
        }

        // 1.º ciclo: só verifica. Se houver um erro, nada é criado.
        List<Rubrica> verificadas = new ArrayList<>();
        BigDecimal soma = BigDecimal.ZERO;
        for (Map.Entry<Rubrica, BigDecimal> entrada : percentagens.entrySet()) {
            Rubrica rubrica = entrada.getKey();
            exigirRubricaNova(rubrica, linhasExistentes, verificadas);
            verificadas.add(rubrica);
            soma = soma.add(validarPercentagem(entrada.getValue(), "A percentagem de \"" + rubrica.getNome() + "\""));
        }
        if (soma.compareTo(aDistribuir) > 0) {
            throw new IllegalArgumentException("A soma das percentagens (" + soma.toPlainString()
                    + "%) passa a percentagem a distribuir (" + aDistribuir.toPlainString() + "%).");
        }

        // 2.º ciclo: cria. Arredonda o total acumulado, para cada cêntimo ser dado uma só vez.
        BigDecimal exatoAcumulado = BigDecimal.ZERO;
        BigDecimal atribuido = BigDecimal.ZERO;
        List<LinhaOrcamento> proposta = new ArrayList<>();
        for (Map.Entry<Rubrica, BigDecimal> entrada : percentagens.entrySet()) {
            BigDecimal p = paraDuasCasas(entrada.getValue(), "A percentagem");
            exatoAcumulado = exatoAcumulado.add(rendimento.multiply(p).divide(CEM));
            BigDecimal novoTotal = exatoAcumulado.setScale(CASAS, RoundingMode.HALF_UP);
            proposta.add(new LinhaOrcamento(orcamento, entrada.getKey(), novoTotal.subtract(atribuido), p));
            atribuido = novoTotal;
        }
        return proposta;
    }

    // ================================================================== UC09 · aceitar

    /**
     * O membro pendente aceita o orçamento confirmado: a participação passa a <b>Ativa</b>
     * (RF-ORC-05). Transição permitida: Pendente → Ativa.
     *
     * @param ativa o estado "Ativa" do catálogo {@code estado_participacao}
     */
    public void aceitarProposta(Membro membro, OrcamentoAnual orcamento, EstadoParticipacao ativa) {
        exigirRespostaPossivel(membro, orcamento);
        exigirEstado(ativa, EstadoParticipacao.DESIGNACAO_ATIVA);
        membro.setEstadoParticipacao(ativa);
    }

    // ================================================================== UC10 · sugerir alterações

    /**
     * Antes de aceitar, o membro sugere outros valores anuais para algumas rubricas. Nada é
     * alterado nem guardado: devolve as sugestões para seguirem por notificação ao Gestor.
     *
     * @param valoresSugeridos rubrica → novo valor anual (≥ 0, até 2 casas decimais)
     */
    public List<SugestaoAlteracao> sugerirAlteracoes(Membro membro, OrcamentoAnual orcamento,
            List<LinhaOrcamento> linhas, Map<Rubrica, BigDecimal> valoresSugeridos) {
        exigirRespostaPossivel(membro, orcamento);
        exigirLinhasDoOrcamento(orcamento, linhas);
        if (valoresSugeridos == null || valoresSugeridos.isEmpty()) {
            throw new IllegalArgumentException("Indique pelo menos um valor a sugerir.");
        }
        List<SugestaoAlteracao> sugestoes = new ArrayList<>();
        for (Map.Entry<Rubrica, BigDecimal> entrada : valoresSugeridos.entrySet()) {
            Rubrica rubrica = entrada.getKey();
            LinhaOrcamento linha = procurarLinha(linhas, rubrica);
            if (linha == null) {
                throw new IllegalArgumentException("A rubrica \"" + nome(rubrica) + "\" não está neste orçamento.");
            }
            BigDecimal valor = validarValor(entrada.getValue());
            if (valor.compareTo(linha.getValorPrevisto()) == 0) {
                throw new IllegalArgumentException("O valor sugerido para \"" + rubrica.getNome() + "\" é igual ao atual.");
            }
            sugestoes.add(new SugestaoAlteracao(membro, rubrica, linha.getValorPrevisto(), valor));
        }
        return sugestoes;
    }

    // ================================================================== UC11 · eliminar a proposta

    /**
     * O membro pendente elimina a proposta sem a aceitar: a participação termina (Pendente → Saiu,
     * com data de saída) e o Gestor deve ser avisado.
     *
     * @param saiu o estado "Saiu" do catálogo {@code estado_participacao}
     */
    public void eliminarProposta(Membro membro, OrcamentoAnual orcamento, EstadoParticipacao saiu,
            LocalDateTime quando) {
        exigirRespostaPossivel(membro, orcamento);
        exigirEstado(saiu, EstadoParticipacao.DESIGNACAO_SAIU);
        if (quando == null) {
            throw new IllegalArgumentException("A data é obrigatória.");
        }
        membro.registarSaida(saiu, quando);
    }

    // ================================================================== regras partilhadas

    /** Só um membro <b>Pendente</b> do mesmo agregado responde a um orçamento <b>confirmado</b> e aberto. */
    private void exigirRespostaPossivel(Membro membro, OrcamentoAnual orcamento) {
        if (membro == null || orcamento == null) {
            throw new IllegalArgumentException("O membro e o orçamento são obrigatórios.");
        }
        if (!mesmo(membro.getAgregado(), orcamento.getAgregado())) {
            throw new IllegalArgumentException("O orçamento não é do agregado deste membro.");
        }
        if (!orcamento.isAtivo() || !orcamento.isConfirmado() || orcamento.isFechado()) {
            throw new IllegalStateException("Só se responde a um orçamento confirmado, ativo e ainda aberto.");
        }
        EstadoParticipacao estado = membro.getEstadoParticipacao();
        if (estado == null || membro.getDataSaida() != null
                || !EstadoParticipacao.DESIGNACAO_PENDENTE.equalsIgnoreCase(estado.getDesignacao())) {
            throw new IllegalStateException("Só um membro pendente pode responder à proposta.");
        }
    }

    private static void exigirEstado(EstadoParticipacao estado, String designacao) {
        if (estado == null || !designacao.equalsIgnoreCase(estado.getDesignacao())) {
            throw new IllegalArgumentException("Indique o estado \"" + designacao + "\" do catálogo.");
        }
    }

    /** A proposta só se gera com o orçamento em preparação (por confirmar, ativo e aberto). */
    private static void exigirEmPreparacao(OrcamentoAnual orcamento, List<LinhaOrcamento> linhas) {
        if (orcamento == null) {
            throw new IllegalArgumentException("O orçamento é obrigatório.");
        }
        if (orcamento.isConfirmado() || !orcamento.isEditavel()) {
            throw new IllegalStateException("A proposta só pode ser gerada com o orçamento em preparação.");
        }
        exigirLinhasDoOrcamento(orcamento, linhas);
    }

    private static void exigirLinhasDoOrcamento(OrcamentoAnual orcamento, List<LinhaOrcamento> linhas) {
        if (linhas == null) {
            throw new IllegalArgumentException("Indique as linhas do orçamento (pode ser uma lista vazia).");
        }
        for (LinhaOrcamento linha : linhas) {
            if (!mesmo(linha.getOrcamentoAnual(), orcamento)) {
                throw new IllegalArgumentException("Há linhas que não pertencem a este orçamento.");
            }
        }
    }

    /** Soma dos rendimentos previstos (valores anuais). Dá erro se ainda não houver nenhum. */
    private static BigDecimal exigirRendimento(List<LinhaOrcamento> linhas) {
        BigDecimal total = BigDecimal.ZERO.setScale(CASAS);
        for (LinhaOrcamento linha : linhas) {
            if (isRendimento(linha.getRubrica())) {
                total = total.add(linha.getValorPrevisto());
            }
        }
        if (total.signum() <= 0) {
            throw new IllegalArgumentException("Indique primeiro os rendimentos previstos (rubricas de Rendimento).");
        }
        return total;
    }

    /** Rubrica de gasto, ativa, que ainda não está no orçamento nem foi repetida no pedido. */
    private static void exigirRubricaNova(Rubrica rubrica, List<LinhaOrcamento> linhas, List<Rubrica> jaEscolhidas) {
        if (rubrica == null) {
            throw new IllegalArgumentException("A rubrica é obrigatória.");
        }
        if (isRendimento(rubrica)) {
            throw new IllegalArgumentException("A rubrica \"" + rubrica.getNome() + "\" não é de gasto.");
        }
        if (!rubrica.isAtivo()) {
            throw new IllegalArgumentException("A rubrica \"" + rubrica.getNome() + "\" está desativada.");
        }
        if (procurarLinha(linhas, rubrica) != null) {
            throw new IllegalArgumentException("A rubrica \"" + rubrica.getNome() + "\" já tem linha neste orçamento.");
        }
        for (Rubrica r : jaEscolhidas) {
            if (mesmo(r, rubrica)) {
                throw new IllegalArgumentException("A rubrica \"" + rubrica.getNome() + "\" foi escolhida duas vezes.");
            }
        }
    }

    /** Percentagem maior que 0, no máximo 100, com até 2 casas decimais (DECIMAL(5,2) no SQL). */
    private static BigDecimal validarPercentagem(BigDecimal percentagem, String campo) {
        if (percentagem == null) {
            throw new IllegalArgumentException(campo + " é obrigatória.");
        }
        BigDecimal p = paraDuasCasas(percentagem, campo);
        if (p.signum() <= 0 || p.compareTo(CEM) > 0) {
            throw new IllegalArgumentException(campo + " deve ser maior que 0 e no máximo 100.");
        }
        return p;
    }

    /** Valor anual ≥ 0 com até 2 casas decimais. */
    private static BigDecimal validarValor(BigDecimal valor) {
        if (valor == null) {
            throw new IllegalArgumentException("O valor sugerido é obrigatório.");
        }
        BigDecimal v = paraDuasCasas(valor, "O valor sugerido");
        if (v.signum() < 0) {
            throw new IllegalArgumentException("O valor sugerido não pode ser negativo.");
        }
        return v;
    }

    /** Aceita 10, 10.5 ou 10.50, mas recusa 10.505. */
    private static BigDecimal paraDuasCasas(BigDecimal valor, String campo) {
        try {
            return valor.setScale(CASAS, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(campo + " só pode ter 2 casas decimais.", e);
        }
    }

    private static LinhaOrcamento procurarLinha(List<LinhaOrcamento> linhas, Rubrica rubrica) {
        for (LinhaOrcamento linha : linhas) {
            if (mesmo(linha.getRubrica(), rubrica)) {
                return linha;
            }
        }
        return null;
    }

    private static boolean isRendimento(Rubrica rubrica) {
        return rubrica.getTipoRubrica() != null
                && TipoRubrica.RENDIMENTO.equalsIgnoreCase(rubrica.getTipoRubrica().getDesignacao());
    }

    private static String nome(Rubrica rubrica) {
        return rubrica == null ? "?" : rubrica.getNome();
    }

    /** Mesmo objeto, ou ambos gravados com o mesmo id (equals do model). */
    private static boolean mesmo(Object a, Object b) {
        return a == b || (a != null && a.equals(b));
    }
}
