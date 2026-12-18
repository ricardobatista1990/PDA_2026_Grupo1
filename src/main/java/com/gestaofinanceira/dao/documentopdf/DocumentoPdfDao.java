package com.gestaofinanceira.dao.documentopdf;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.documentopdf.DocumentoPdf;
import java.util.Optional;

public interface DocumentoPdfDao extends GenericDao<DocumentoPdf> {
    Optional<DocumentoPdf> procurarPorMovimento(Long movimentoId);

    void guardarConteudo(Long id, byte[] pdf);
    Optional<byte[]> consultarConteudo(Long id);
}
