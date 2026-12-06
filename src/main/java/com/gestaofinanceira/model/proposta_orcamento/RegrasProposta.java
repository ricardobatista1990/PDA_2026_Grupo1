package com.gestaofinanceira.model.proposta_orcamento;

import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

/**
 * Verificações e comparações partilhadas pelas propostas de orçamento (cartão D09).
 *
 * <p>Só é usada dentro deste pacote (não é {@code public}): {@link PropostaOrcamento}
 * e {@link RespostaProposta} chamam estes métodos para não repetirem o mesmo código.
 *
 * @author Ricardo Batista
 */
final class RegrasProposta {

    static final BigDecimal CEM = new BigDecimal("100");
    static final int CASAS_DECIMAIS = 2;

    private RegrasProposta() {
        // só tem métodos static: não se criam objetos desta classe
    }

    // ---------------------------------------------------------------- orçamento e linhas

    /** As linhas indicadas pertencem mesmo a este orçamento? */
    static void exigirLinhasDoOrcamento(OrcamentoAnual orcamento, List<LinhaOrcamento> linhas) {
        for (LinhaOrcamento linha : linhas) {
            if (linha.getOrcamentoAnual() != orcamento && !mesmoId(linha.getOrcamentoAnual(), orcamento)) {
                throw new IllegalArgumentException("Há linhas que não pertencem a este orçamento.");
            }
        }
    }

    static boolean mesmoId(OrcamentoAnual a, OrcamentoAnual b) {
        return a.getId() != null && a.getId().equals(b.getId());
    }

    /** Os dois orçamentos são da mesma família? */
    static boolean mesmoAgregado(OrcamentoAnual a, OrcamentoAnual b) {
        return a.getAgregado() == b.getAgregado()
                || (a.getAgregado().getId() != null && a.getAgregado().getId().equals(b.getAgregado().getId()));
    }

    /** Procura a linha da rubrica; devolve null se não houver. */
    static LinhaOrcamento procurarLinha(List<LinhaOrcamento> linhas, Rubrica rubrica) {
        for (LinhaOrcamento linha : linhas) {
            if (mesmaRubrica(linha.getRubrica(), rubrica)) {
                return linha;
            }
        }
        return null;
    }

    /** A rubrica já está nesta lista? */
    static boolean contem(List<Rubrica> rubricas, Rubrica rubrica) {
        for (Rubrica r : rubricas) {
            if (mesmaRubrica(r, rubrica)) {
                return true;
            }
        }
        return false;
    }

    /** Mesmo objeto, ou ambas já gravadas com o mesmo id (equals, não ==: o id é um objeto). */
    static boolean mesmaRubrica(Rubrica a, Rubrica b) {
        return a == b || (a.getId() != null && a.getId().equals(b.getId()));
    }

    // ---------------------------------------------------------------- rubricas

    static boolean isGasto(Rubrica rubrica) {
        return TipoRubrica.GASTO.equals(rubrica.getTipoRubrica().getDesignacao());
    }

    static void exigirRubricaDeGastoAtiva(Rubrica rubrica) {
        if (!isGasto(rubrica)) {
            throw new IllegalArgumentException("A rubrica \"" + rubrica.getNome() + "\" não é de gasto.");
        }
        if (!rubrica.isAtivo()) {
            throw new IllegalArgumentException("A rubrica \"" + rubrica.getNome() + "\" está desativada.");
        }
    }

    // ---------------------------------------------------------------- números

    /** Percentagem maior que 0, no máximo 100, com até 2 casas decimais. */
    static BigDecimal validarPercentagem(BigDecimal percentagem, String campo) {
        Objects.requireNonNull(percentagem, campo + " é obrigatória.");
        BigDecimal p = paraDuasCasas(percentagem, campo);
        if (p.signum() <= 0 || p.compareTo(CEM) > 0) {
            throw new IllegalArgumentException(campo + " deve ser maior que 0 e no máximo 100.");
        }
        return p;
    }

    /** Aceita 10, 10.5 ou 10.50, mas recusa 10.505. */
    static BigDecimal paraDuasCasas(BigDecimal valor, String campo) {
        try {
            return valor.setScale(CASAS_DECIMAIS, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(campo + " só pode ter 2 casas decimais.", e);
        }
    }
}
