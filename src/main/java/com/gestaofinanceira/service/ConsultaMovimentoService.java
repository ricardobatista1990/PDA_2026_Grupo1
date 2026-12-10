package com.gestaofinanceira.service;

import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.justificacaoemotivo.Justificacao;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.gestaofinanceira.model.utilizador.Utilizador;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Consulta de movimentos já carregados, sem ligação à base de dados. */
public class ConsultaMovimentoService {
    public List<Movimento> consultar(Membro membro, List<Movimento> movimentos,
            LocalDate inicio, LocalDate fim, Rubrica rubrica, Fornecedor fornecedor,
            Utilizador autor, String tipo, Boolean necessario, String pesquisa) {
        validarMembro(membro);
        Objects.requireNonNull(movimentos, "Indica os movimentos.");
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new IllegalArgumentException("O início não pode ser posterior ao fim.");
        }
        String termo = pesquisa == null ? "" : pesquisa.strip().toLowerCase(Locale.ROOT);
        List<Movimento> resultado = new ArrayList<>();
        for (Movimento movimento : movimentos) {
            if (!visivelPara(membro, movimento)) continue;
            if (inicio != null && movimento.getDataDocumento().isBefore(inicio)) continue;
            if (fim != null && movimento.getDataDocumento().isAfter(fim)) continue;
            if (rubrica != null && !mesmo(rubrica, movimento.getRubrica(), rubrica.getId(), movimento.getRubrica().getId())) continue;
            if (fornecedor != null && (movimento.getFornecedor() == null || !mesmo(fornecedor, movimento.getFornecedor(), fornecedor.getId(), movimento.getFornecedor().getId()))) continue;
            if (autor != null && !mesmo(autor, movimento.getUtilizador(), autor.getId(), movimento.getUtilizador().getId())) continue;
            if (tipo != null && !tipo.isBlank() && !tipo.strip().equalsIgnoreCase(movimento.getRubrica().getTipoRubrica().getDesignacao())) continue;
            if (necessario != null && !necessario.equals(movimento.getNecessario())) continue;
            String descricao = movimento.getDescricao().toLowerCase(Locale.ROOT);
            String comercial = movimento.getNomeComercial();
            if (!termo.isEmpty() && !descricao.contains(termo)
                    && (comercial == null || !comercial.toLowerCase(Locale.ROOT).contains(termo))) continue;
            resultado.add(movimento);
        }
        return List.copyOf(resultado);
    }

    /** Apenas devolve detalhe de movimentos que o membro pode consultar. */
    public List<Justificacao> consultarJustificacoes(Membro membro, Movimento movimento, List<Justificacao> justificacoes) {
        validarMembro(membro);
        if (!visivelPara(membro, movimento)) throw new SecurityException("Movimento indisponível neste agregado.");
        Objects.requireNonNull(justificacoes, "Indica as justificações.");
        List<Justificacao> resultado = new ArrayList<>();
        for (Justificacao j : justificacoes) {
            if (j != null && j.getMovimento() != null && mesmo(movimento, j.getMovimento(), movimento.getId(), j.getMovimento().getId())) resultado.add(j);
        }
        return List.copyOf(resultado);
    }

    private static void validarMembro(Membro membro) {
        if (membro == null || !membro.isAtivo() || membro.getUtilizador() == null
                || !membro.getUtilizador().isAtivo() || membro.getUtilizador().isBloqueado()
                || membro.getAgregado() == null || !membro.getAgregado().isAtivo()) {
            throw new SecurityException("É necessária uma participação ativa no agregado.");
        }
    }
    private static boolean visivelPara(Membro membro, Movimento movimento) {
        return movimento != null && Boolean.TRUE.equals(movimento.isAtivo())
                && Boolean.TRUE.equals(movimento.isVisivel()) && movimento.getAgregado() != null
                && mesmo(membro.getAgregado(), movimento.getAgregado(), membro.getAgregado().getId(), movimento.getAgregado().getId());
    }
    private static boolean mesmo(Object a, Object b, Number idA, Number idB) {
        return a == b || (idA != null && idB != null && idA.longValue() == idB.longValue());
    }
}
