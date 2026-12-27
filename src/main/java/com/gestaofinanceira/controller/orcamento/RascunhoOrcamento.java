package com.gestaofinanceira.controller.orcamento;

import com.gestaofinanceira.controller.orcamento.OrcamentoService.ValorLinha;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Edição de uma única abertura. Substituir uma linha nunca modifica a que foi lida. */
public final class RascunhoOrcamento {
    private final OrcamentoAnual plano;
    private final Map<Rubrica, LinhaOrcamento> iniciais = new LinkedHashMap<>();
    private final Map<Rubrica, LinhaOrcamento> atuais = new LinkedHashMap<>();
    private final List<ValorLinha> originais;

    public RascunhoOrcamento(OrcamentoAnual plano, List<LinhaOrcamento> linhas) {
        this.plano = plano;
        exigirEdicao();
        originais = OrcamentoService.valores(linhas);
        for (LinhaOrcamento linha : linhas) iniciais.put(linha.getRubrica(), linha);
        atuais.putAll(iniciais);
    }

    public List<ValorLinha> originais() {
        return originais;
    }

    public List<LinhaOrcamento> linhas() {
        return List.copyOf(atuais.values());
    }

    public LinhaOrcamento linha(Rubrica rubrica) {
        return atuais.get(rubrica);
    }

    public void definir(Rubrica rubrica, BigDecimal valor) {
        substituir(rubrica, valor, null);
    }

    public void importar(List<LinhaOrcamento> novas) {
        for (LinhaOrcamento nova : novas) {
            if (!atuais.containsKey(nova.getRubrica())) {
                substituir(nova.getRubrica(), nova.getValorPrevisto(), nova.getPercentagemRendimento());
            }
        }
    }

    private void exigirEdicao() {
        if (!plano.isEditavel() || plano.isConfirmado()) {
            throw new IllegalStateException("O orçamento já não permite edição.");
        }
    }

    private void substituir(Rubrica rubrica, BigDecimal valor, BigDecimal percentagem) {
        exigirEdicao();
        // Retirar e voltar a incluir a categoria conserva a identidade e a percentagem originais.
        LinhaOrcamento base = atuais.getOrDefault(rubrica, iniciais.get(rubrica));
        LinhaOrcamento nova = base == null
                ? new LinhaOrcamento(plano, rubrica, valor, percentagem)
                : new LinhaOrcamento(base.getId(), plano, rubrica, valor, base.getPercentagemRendimento());
        atuais.put(rubrica, nova);
    }

    public void retirar(Rubrica rubrica) {
        exigirEdicao();
        atuais.remove(rubrica);
    }

    public boolean alterado() {
        if (!iniciais.keySet().equals(atuais.keySet())) return true;
        for (LinhaOrcamento antes : iniciais.values()) {
            LinhaOrcamento agora = atuais.get(antes.getRubrica());
            if (!antes.getValorPrevisto().equals(agora.getValorPrevisto())
                    || !Objects.equals(antes.getPercentagemRendimento(), agora.getPercentagemRendimento())) return true;
        }
        return false;
    }
}
