package com.gestaofinanceira.view;

import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.movimentos.Periodicidade;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.service.AvisosFinanceiros;
import com.gestaofinanceira.service.MovimentoService;
import com.gestaofinanceira.service.RegistoMovimento;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Supplier;

/**
 * Valores de um movimento revisto. São recolhidos na interface antes de começar
 * a gravação, para que o trabalho em segundo plano não leia os campos do ecrã.
 */
final class GravacaoMovimento {
    private final MovimentoService servico;
    private final Membro participante;
    private final Agregado agregado;
    private final Rubrica rubrica;
    private final BigDecimal montante;
    private final LocalDate data;
    private final String descricao;
    private final String nomeComercial;
    private final boolean necessario;
    private final FornecedorView.Dados fornecedor;
    private final String nota;
    private String aviso;

    GravacaoMovimento(MovimentoService servico, Membro participante, Rubrica rubrica, BigDecimal montante,
                      LocalDate data, String descricao, String nomeComercial, boolean necessario,
                      FornecedorView.Dados fornecedor, String nota) {
        this.servico = servico;
        this.participante = participante;
        this.agregado = participante.getAgregado();
        this.rubrica = rubrica;
        this.montante = montante;
        this.data = data;
        this.descricao = descricao;
        this.nomeComercial = nomeComercial;
        this.necessario = necessario;
        this.fornecedor = fornecedor;
        this.nota = nota;
    }

    Membro getParticipante() {
        return participante;
    }

    LocalDate getData() {
        return data;
    }

    String getAviso() {
        return aviso;
    }

    Movimento guardarEmMemoria(Movimento original) {
        if (original != null) {
            return alterar(original);
        }
        return servico.registarMovimento(agregado, rubrica, montante, data, descricao, nomeComercial, necessario);
    }

    Movimento guardarNovo(ServicosMySql servicos, DocumentoView documento) {
        Supplier<Movimento> registar = () -> fornecedor.registar(servicos.faturas, agregado.getId(),
                this::registarComAlerta);
        return guardarNovoComAnexos(documento, registar);
    }

    private Movimento registarComAlerta(Fornecedor associado) {
        MovimentoService.MovimentoComAlerta resultado = servico.registarMovimentoComAlerta(
                agregado, rubrica, montante, data, descricao, nomeComercial, necessario, associado);
        aviso = resultado.mensagem();
        return resultado.movimento();
    }

    Movimento guardarAlteracao(Movimento original, DocumentoView documento, String notaOriginal,
                               ServicosMySql servicos) {
        // null mantém a nota atual. Uma cadeia vazia apaga a nota anterior.
        String alteracao = nota.equals(notaOriginal) ? null : nota;
        Supplier<Movimento> registar = () -> {
            if (documento.anexo() == null) return alterar(original);
            return fornecedor.registar(servicos.faturas, original.getAgregado().getId(), associado ->
                    servico.alterarMovimentoComFatura(original, rubrica, montante, data, descricao,
                            nomeComercial, necessario, associado));
        };
        return RegistoMovimento.comNota(alteracao, notaOriginal, () -> documento.guardar(registar));
    }

    private Movimento alterar(Movimento original) {
        return servico.alterarMovimento(original, rubrica, montante, data, descricao, nomeComercial, necessario);
    }

    Movimento guardarDivisao(ServicosMySql servicos, DocumentoView documento,
                             DivisaoView.Escolha escolha, boolean partesIguais) {
        Supplier<Movimento> registar = () -> fornecedor.registar(servicos.faturas, agregado.getId(),
                associado -> dividir(associado, escolha, partesIguais));
        Movimento movimento = guardarNovoComAnexos(documento, registar);
        aviso = AvisosFinanceiros.divisao(movimento);
        return movimento;
    }

    private Movimento dividir(Fornecedor associado, DivisaoView.Escolha escolha, boolean partesIguais) {
        MovimentoService.MovimentoDividido resultado;
        if (partesIguais) {
            resultado = servico.registarDespesaDivididaPorIgual(agregado, rubrica, montante, data,
                    descricao, nomeComercial, necessario, associado, escolha.pessoas());
        } else {
            resultado = servico.registarDespesaDividida(agregado, rubrica, montante, data,
                    descricao, nomeComercial, necessario, associado, escolha.percentagens());
        }
        return resultado.movimento();
    }

    // A nota abre a transação. Dentro dela, o PDF e o movimento ficam ligados ao mesmo registo.
    // Se um dos passos falhar, nenhum deles fica gravado.
    private Movimento guardarNovoComAnexos(DocumentoView documento, Supplier<Movimento> registar) {
        String texto = nota.isEmpty() ? null : nota;
        return RegistoMovimento.comNota(texto, () -> documento.guardar(registar));
    }

    List<Movimento> guardarSerie(ServicosMySql servicos, Periodicidade periodicidade, LocalDate fim) {
        Supplier<List<Movimento>> criarSerie = () -> fornecedor.registar(servicos.faturas, agregado.getId(),
                associado -> servico.registarSerie(agregado, rubrica, montante, descricao, nomeComercial,
                        necessario, periodicidade.getId(), data, fim, LocalDate.now(), servicos.recorrencias, associado));
        return RegistoMovimento.serieComNota(nota, criarSerie);
    }
}
