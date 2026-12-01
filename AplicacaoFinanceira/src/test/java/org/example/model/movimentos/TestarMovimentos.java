package org.example.model.movimentos;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;

/**
 * Programa para testar as classes do PK3/PK4 Movimentos.
 * Como correr: botão direito neste ficheiro -> Run 'TestarMovimentos.main()'.
 * Cada linha mostra OK ou ERRO.
 *
 * @author Ricardo Batista
 */
public class TestarMovimentos {

    public static void main(String[] args) {
        System.out.println("=== Testes do PK3/PK4 Movimentos ===");

        GestorMovimentos gestor = new GestorMovimentos();

        // ---------- Movimento: criar, consultar, eliminar ----------
        Movimento compras = new Movimento(45.30, LocalDate.of(2026, 11, 12), LocalDateTime.now(), "Supermercado",
                true, true, true, 1, 1, 10, 0, 0);
        gestor.criarMovimento(compras);
        verificar("O gestor dá o id 1 ao primeiro movimento", compras.getId() == 1);
        verificar("Consultar pelo id encontra o movimento", gestor.consultarMovimento(1) == compras);
        verificar("Eliminar funciona", gestor.eliminarMovimento(1));
        verificar("Eliminado fica com ativo = false (não é apagado)", !compras.isAtivo() && gestor.consultarMovimento(1) != null);
        verificar("Eliminado já não aparece na lista", gestor.listarMovimentos().isEmpty());

        // ---------- DespesaRecorrente ----------
        DespesaRecorrente renda = new DespesaRecorrente(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 12, 31), true, 3);
        Movimento modelo = new Movimento(700, null, LocalDateTime.now(), "Renda", true, true, true, 1, 1, 11, 0, 0);
        ArrayList<Movimento> serie = renda.gerarMovimentos(modelo, "MENSAL");
        verificar("Renda mensal de janeiro a dezembro = 12 movimentos", serie.size() == 12);
        verificar("31 de janeiro passa para 28 de fevereiro", serie.get(1).getDataDocumento().equals(LocalDate.of(2026, 2, 28)));
        verificar("e volta a 31 de março", serie.get(2).getDataDocumento().equals(LocalDate.of(2026, 3, 31)));

        DespesaRecorrente longa = new DespesaRecorrente(LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 1), true, 3);
        verificar("Série de 1 ano ou mais não é válida", !longa.datasValidas());

        int criados = gestor.registarDespesaRecorrente(renda, modelo, "MENSAL");
        verificar("O gestor grava os 12 movimentos da série", criados == 12);

        // ---------- Fornecedor: NIF ----------
        verificar("NIF da Worten 503630330 é válido", Fornecedor.nifValido("503630330"));
        verificar("NIF com 5 dígitos não é válido", !Fornecedor.nifValido("12345"));
        verificar("NIF com letras não é válido", !Fornecedor.nifValido("50363033A"));
        verificar("NIF com espaços não é válido", !Fornecedor.nifValido("503 63033"));

        Fornecedor worten = new Fornecedor("503630330", "WORTEN Equipamentos para o Lar SA", "47410", true);
        gestor.criarFornecedor(worten);
        verificar("Procurar fornecedor pelo NIF", gestor.fornecedorPorNif("503630330") == worten);

        // ---------- DespesaDividida (Fase 2) ----------
        DespesaDividida parte = new DespesaDividida(25, 50, 1, 2, 1); // 1 = PENDENTE
        parte.aprovar(2);                                              // 2 = APROVADA
        verificar("Aprovar muda o estado para APROVADA", parte.getEstadoDespesaDivididaId() == 2);
    }

    /** Mostra OK se a condição for verdadeira, ERRO se for falsa. */
    private static void verificar(String descricao, boolean resultado) {
        if (resultado) {
            System.out.println("OK    " + descricao);
        } else {
            System.out.println("ERRO  " + descricao);
        }
    }
}
