package com.gestaofinanceira.dao.fornecedor;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import java.util.List;
import java.util.Optional;

public interface FornecedorDao extends GenericDao<Fornecedor> {
    Optional<Fornecedor> procurarPorNif(String nif);
    List<Fornecedor> listarAtivos();
    List<Fornecedor> listarPorValidacao(boolean validado);
}
