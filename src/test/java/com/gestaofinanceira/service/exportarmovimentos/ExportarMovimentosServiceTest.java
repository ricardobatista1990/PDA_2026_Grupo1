package com.gestaofinanceira.service.exportarmovimentos;

import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExportarMovimentosServiceTest {
    @Test
    void exportaNomeComercialSeparadoDaDenominacaoDoFornecedor(@TempDir Path pasta) throws IOException {
        Utilizador autor = new Utilizador();
        autor.setNome("Ana Silva");
        autor.setTipoUtilizador(new TipoUtilizador(1L, TipoUtilizador.DESIGNACAO_ADULTO, "Adulto", true));
        Agregado casa = new Agregado("Casa");
        Membro membro = new Membro(autor, casa, new PapelAgregado(1L, PapelAgregado.GESTOR, "Gestor"),
                new EstadoParticipacao(1L, EstadoParticipacao.DESIGNACAO_ATIVA, "Ativa"));
        Rubrica rubrica = new Rubrica("Alimentação", new TipoRubrica(1L, TipoRubrica.GASTO, "Despesas"));
        Movimento compra = new Movimento(autor, casa, rubrica, new BigDecimal("3.50"),
                LocalDate.of(2026, 4, 14), "Pequeno-almoço", true);
        compra.setNomeComercial("Café Central; Baixa");
        compra.setFornecedor(new Fornecedor("245190457", "Cafetaria, Lda.", "56301"));

        ExportarMovimentosService servico = new ExportarMovimentosService();
        ResultadoExportacao resultado = servico.exportar(membro, List.of(membro), List.of(compra), null);
        Path csv = servico.guardar(resultado, pasta.resolve("movimentos.csv"));

        assertEquals("\uFEFFData documento;Tipo;Categoria;Descrição;Nome comercial;Fornecedor;NIF fornecedor;Autor;Necessário;Valor\r\n"
                + "14/04/2026;Gasto;Alimentação;Pequeno-almoço;\"Café Central; Baixa\";Cafetaria, Lda.;245190457;Ana Silva;Sim;3,50\r\n",
                Files.readString(csv));
    }
}
