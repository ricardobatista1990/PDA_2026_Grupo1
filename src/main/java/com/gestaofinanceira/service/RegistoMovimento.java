package com.gestaofinanceira.service;

import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.movimentos.NotaMovimentoDao;
import com.gestaofinanceira.model.movimentos.Movimento;

import java.util.List;
import java.util.function.Supplier;

/** A operação original valida permissões e fechos antes de a nota ser gravada. */
public final class RegistoMovimento {
    private RegistoMovimento() {}

    public static Movimento comNota(String nota, Supplier<Movimento> operacao) {
        return comNota(nota, null, operacao);
    }

    public static Movimento comNota(String nota, String notaOriginal, Supplier<Movimento> operacao) {
        return DatabaseConnection.inTransaction(() -> {
            Movimento movimento = operacao.get();
            if (nota == null) return movimento;
            NotaMovimentoDao dao = new NotaMovimentoDao();
            if (notaOriginal != null && !notaOriginal.equals(dao.ler(movimento.getId()))) {
                throw new IllegalStateException("A nota foi alterada noutra sessão. Volta a abrir o movimento.");
            }
            dao.guardar(movimento.getId(), nota);
            return movimento;
        });
    }

    public static List<Movimento> serieComNota(String nota, Supplier<List<Movimento>> operacao) {
        return DatabaseConnection.inTransaction(() -> {
            List<Movimento> serie = operacao.get();
            NotaMovimentoDao dao = new NotaMovimentoDao();
            if (!nota.isBlank()) {
                for (Movimento movimento : serie) dao.guardar(movimento.getId(), nota);
            }
            return serie;
        });
    }
}
