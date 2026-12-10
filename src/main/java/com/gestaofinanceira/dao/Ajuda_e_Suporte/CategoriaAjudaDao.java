package com.gestaofinanceira.dao.Ajuda_e_Suporte;

import com.gestaofinanceira.dao.GenericDao;
import com.gestaofinanceira.model.ajudaesuporte.CategoriaAjuda;
import java.util.List;

public interface CategoriaAjudaDao extends GenericDao<CategoriaAjuda> {
    List<CategoriaAjuda> listarTopoAtivas();
    List<CategoriaAjuda> listarSubcategorias(Long categoriaPaiId);
}
