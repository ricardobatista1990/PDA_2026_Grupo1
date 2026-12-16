package com.gestaofinanceira.controller.movimentos;

import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.justificacaoemotivo.Justificacao;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.ConsultaMovimentoService;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/** Ponto de ligação do ecrã de histórico ao serviço de consulta. */
public class ConsultaMovimentosController {
    private final ConsultaMovimentoService service;

    public ConsultaMovimentosController(ConsultaMovimentoService service) {
        this.service = Objects.requireNonNull(service, "O serviço é obrigatório.");
    }

    public List<Movimento> consultar(Membro membro, List<Membro> participacoes, List<Movimento> movimentos,
            LocalDate inicio, LocalDate fim, Rubrica rubrica, Fornecedor fornecedor,
            Utilizador autor, String tipo, Boolean necessario, String pesquisa) {
        return service.consultar(membro, participacoes, movimentos, inicio, fim, rubrica, fornecedor, autor, tipo, necessario, pesquisa);
    }

    public List<Justificacao> justificacoes(Membro membro, List<Membro> participacoes, Movimento movimento, List<Justificacao> justificacoes) {
        return service.consultarJustificacoes(membro, participacoes, movimento, justificacoes);
    }
}
