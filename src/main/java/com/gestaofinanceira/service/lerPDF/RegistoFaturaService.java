package com.gestaofinanceira.service.lerPDF;

import com.gestaofinanceira.service.validarNIF.NifService;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.documentopdf.DocumentoPdf;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.util.List;

/**
 * Confirmar e gravar o movimento lido de uma fatura (PK3 · UC18 com UC19 · RF-DOC-06 e RF-DOC-07).
 * <p>
 * Nada é gravado sem o utilizador confirmar: o ecrã mostra a {@link LeituraFatura}, o utilizador
 * corrige o que for preciso, escolhe a rubrica e a classificação, e só então chama {@link #confirmar}.
 * <p>
 * Regras do SQL (M08, M13, M15):
 * <ul>
 *   <li>O documento PDF pertence sempre a um movimento e há no máximo um por movimento;</li>
 *   <li>O fornecedor é opcional no movimento;</li>
 *   <li>O nome comercial fica no movimento; NIF, denominação e CAE ficam no fornecedor.</li>
 * </ul>
 */
public class RegistoFaturaService {

    /**
     * Sugestão para o formulário: a rubrica e a classificação usadas no último movimento
     * deste fornecedor (RF-DOC-06). O utilizador pode mudar.
     *
     * @return o último movimento ativo deste fornecedor (o mais recente pela data do documento),
     *         ou {@code null} se for a primeira vez
     */
    public Movimento ultimoMovimentoDoFornecedor(Fornecedor fornecedor, List<Movimento> movimentos) {
        if (fornecedor == null || movimentos == null) {
            return null;
        }
        Movimento ultimo = null;
        for (Movimento movimento : movimentos) {
            if (movimento == null || !Boolean.TRUE.equals(movimento.getAtivo())
                    || !mesmoFornecedor(movimento.getFornecedor(), fornecedor)) {
                continue;
            }
            if (ultimo == null || !movimento.getDataDocumento().isBefore(ultimo.getDataDocumento())) {
                ultimo = movimento;
            }
        }
        return ultimo;
    }

    /**
     * O utilizador confirmou: cria o movimento (com o fornecedor, se houver) e o documento PDF.
     *
     * @param leitura     dados revistos pelo utilizador (data e total obrigatórios)
     * @param fornecedor  fornecedor obtido pelo {@link NifService} (pode ser {@code null})
     * @param descricao   descrição do movimento
     * @param necessario  classificação necessário/supérfluo
     * @param nomeFicheiro nome do PDF (ex.: "fatura_continente.pdf")
     * @param caminho     onde o PDF ficou guardado
     * @param movimentos  movimentos carregados (o novo é acrescentado)
     * @param documentos  documentos carregados (o novo é acrescentado)
     * @return o documento criado (com {@code getMovimento()} chega-se ao movimento)
     * @throws IllegalArgumentException se faltar a data/total ou algum dado obrigatório for inválido
     */
    public DocumentoPdf confirmar(LeituraFatura leitura, Utilizador utilizador, Agregado agregado, Rubrica rubrica,
                                  Fornecedor fornecedor, String descricao, boolean necessario,
                                  String nomeFicheiro, String caminho,
                                  List<Movimento> movimentos, List<DocumentoPdf> documentos) {
        if (leitura == null || movimentos == null || documentos == null) {
            throw new IllegalArgumentException("A leitura e as listas de movimentos e documentos são obrigatórias.");
        }
        if (!leitura.isCompleta()) {
            throw new IllegalArgumentException("Falta preencher: " + String.join(", ", leitura.camposEmFalta()) + ".");
        }
        if (fornecedor != null && leitura.getNif() != null
                && !NifService.limpar(leitura.getNif()).equals(NifService.limpar(fornecedor.getNif()))) {
            throw new IllegalArgumentException("O fornecedor escolhido não tem o NIF da fatura.");
        }

        // Cria tudo primeiro; só mexe nas listas no fim (se algo falhar, nada fica a meio)
        Movimento movimento = new Movimento(utilizador, agregado, rubrica, leitura.getTotal(), leitura.getData(),
                descricao, necessario);
        movimento.setFornecedor(fornecedor);
        movimento.setNomeComercial(leitura.getNomeComercial());
        DocumentoPdf documento = new DocumentoPdf(movimento, nomeFicheiro, caminho);

        movimentos.add(movimento);
        documentos.add(documento);
        return documento;
    }

    /**
     * Junta um PDF a um movimento que já existe (ex.: registado à mão antes).
     *
     * @throws IllegalStateException se esse movimento já tiver um documento (no máximo um por movimento)
     */
    public DocumentoPdf anexarDocumento(Movimento movimento, String nomeFicheiro, String caminho,
                                        List<DocumentoPdf> documentos) {
        if (movimento == null || documentos == null) {
            throw new IllegalArgumentException("O movimento e a lista de documentos são obrigatórios.");
        }
        for (DocumentoPdf existente : documentos) {
            if (existente != null && existente.getMovimento() == movimento) {
                throw new IllegalStateException("Este movimento já tem um documento PDF.");
            }
        }
        DocumentoPdf documento = new DocumentoPdf(movimento, nomeFicheiro, caminho);
        documentos.add(documento);
        return documento;
    }

    private static boolean mesmoFornecedor(Fornecedor a, Fornecedor b) {
        if (a == null || b == null) {
            return false;
        }
        if (a == b) {
            return true;
        }
        String nifA = NifService.limpar(a.getNif());
        return nifA != null && nifA.equals(NifService.limpar(b.getNif()));
    }
}
