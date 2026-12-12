package com.gestaofinanceira.controller.orcamento;

import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/** Operações de consulta a ligar ao ecrã de orçamento. */
public class ConsultarOrcamentoController {
    private final OrcamentoService service;

    public ConsultarOrcamentoController(OrcamentoService service) {
        this.service = Objects.requireNonNull(service, "O serviço é obrigatório.");
    }

    public List<OrcamentoAnual> consultar(Membro membro, List<OrcamentoAnual> orcamentos) {
        return service.consultarOrcamentos(membro, orcamentos);
    }

    public List<LinhaOrcamento> detalhe(Membro membro, OrcamentoAnual orcamento,
                                        List<LinhaOrcamento> linhas) {
        return service.consultarDetalhe(membro, orcamento, linhas);
    }

    public BigDecimal valorMensal(Membro membro, OrcamentoAnual orcamento,
                                           List<LinhaOrcamento> linhas, LinhaOrcamento linha) {
        return service.consultarValorMensal(membro, orcamento, linhas, linha);
    }
}
