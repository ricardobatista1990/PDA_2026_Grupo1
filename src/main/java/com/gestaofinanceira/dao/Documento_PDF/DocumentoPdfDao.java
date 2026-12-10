package com.gestaofinanceira.dao.Documento_PDF;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.documentopdf.DocumentoPdf;
import java.util.Optional;

public interface DocumentoPdfDao extends GenericDao<DocumentoPdf> {
    Optional<DocumentoPdf> procurarPorMovimento(Long movimentoId);
}
