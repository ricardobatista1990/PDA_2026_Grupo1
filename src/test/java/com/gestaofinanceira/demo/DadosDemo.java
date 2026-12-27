package com.gestaofinanceira.demo;

import com.gestaofinanceira.controller.gerirobjetivospoupanca.ObjetivosPoupancaService;
import com.gestaofinanceira.controller.orcamento.OrcamentoService;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.agregado.PapelAgregadoDaoImpl;
import com.gestaofinanceira.dao.membro.EstadoParticipacaoDaoImpl;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.rubrica.RubricaDaoImpl;
import com.gestaofinanceira.dao.utilizador.TipoUtilizadorDaoImpl;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.orcamento.OrcamentoAnual;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.AgregadoService;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.DespesaDivididaService;
import com.gestaofinanceira.service.MovimentoService;
import com.gestaofinanceira.service.MovimentoService.MovimentoDividido;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

/** Dados fictícios numa instalação local vazia, fora da aplicação distribuída. */
public class DadosDemo {
    private static final LocalDate HOJE = LocalDate.now();
    private final HashMap<String, Rubrica> rubricas = new HashMap<>();
    private final List<AuthService> contas = new ArrayList<>();
    private final List<String> acessos = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        if (!DatabaseConnection.demonstracaoLocal()) throw new IllegalStateException("Usa DEMO_PDA.command.");
        Path ficheiro = Path.of(System.getProperty("user.home"), ".pda-margem", "demo", "contas.txt");
        DatabaseConnection.inTransaction(() -> {
            try (Connection db = DatabaseConnection.getConnection(); Statement st = db.createStatement();
                 ResultSet r = st.executeQuery("SELECT COUNT(*) FROM utilizador")) {
                r.next();
                if (r.getInt(1) != 0) throw new IllegalStateException("Base ocupada. Nenhum dado alterado.");
            }
            DadosDemo demo = new DadosDemo();
            demo.preencher();
            Files.write(ficheiro, demo.acessos);
            return null;
        });
    }

    private void preencher() {
        for (Rubrica rubrica : new RubricaDaoImpl().listarAtivas()) rubricas.put(rubrica.getNome(), rubrica);
        TipoUtilizador adulto = new TipoUtilizadorDaoImpl().procurarPorDesignacao("Adulto").orElseThrow();
        PapelAgregado gestor = new PapelAgregadoDaoImpl().procurarPorDesignacao("Gestor").orElseThrow();
        EstadoParticipacao ativo = new EstadoParticipacaoDaoImpl().procurarPorDesignacao("Ativa").orElseThrow();
        for (String nome : List.of("Ana Martins", "Bruno Reis", "Clara Silva")) {
            String email = nome.split(" ")[0].toLowerCase(java.util.Locale.ROOT) + "@pda.invalid";
            String senha = "Pd7!" + UUID.randomUUID().toString().substring(0, 12);
            AuthService auth = new AuthService(adulto, gestor, ativo);
            Agregado pessoal = auth.registarContaPersistida(nome, email, senha).getAgregado();
            auth.iniciarSessaoPersistida(email, senha);
            acessos.add(nome + "    " + email + "    " + senha);
            contas.add(auth);
            historico(auth, pessoal, contas.size());
        }
        AuthService ana = contas.get(0);
        Agregado casa = AgregadoService.paraMySql(ana).criarAgregadoPersistido("Casa da Ria").getAgregado();
        PapelAgregado papel = new PapelAgregadoDaoImpl().procurarPorDesignacao("Membro").orElseThrow();
        List<Utilizador> outros = contas.subList(1, 3).stream()
                .map(authService -> authService.obterSessaoAtiva().orElseThrow().getUtilizador()).toList();
        for (Utilizador pessoa : outros) new MembroDaoImpl().inserir(new Membro(pessoa, casa, papel, ativo));
        historico(ana, casa, 4);
        MovimentoService movimentos = new MovimentoService(ana);
        for (int i = 0; i < 12; i++) {
            MovimentoDividido compra = movimentos.registarDespesaDivididaPorIgual(casa, rubricas.get("Supermercado"),
                    BigDecimal.valueOf(90 + 3 * i), HOJE.minusMonths(i), "Compras da casa", null, true, null, outros);
            if (i > 0) {
                new DespesaDivididaService(contas.get(1)).responder(compra.movimento(), true);
                new DespesaDivididaService(contas.get(2)).responder(compra.movimento(), i % 4 != 0);
            }
        }
    }

    private void historico(AuthService auth, Agregado casa, int perfil) {
        OrcamentoService orcamentos = new OrcamentoService(auth);
        OrcamentoAnual plano = orcamentos.criarOrcamento(casa.getId(), HOJE.getYear());
        MovimentoService movimentos = new MovimentoService(auth);
        String[] nomes = {"Salário", "Subsídio de alimentação", "Renda da casa", "Água", "Eletricidade",
                "Internet e telefone", "Supermercado", "Restaurantes", "Transportes públicos", "Lazer",
                "Saúde e farmácia", "Subscrições"};
        int[] euros = {1100 + 180 * perfil, 140, 540 + 50 * perfil, 25, 55, 37, 240, 90, 40, 100, 45, 18};
        for (int i = 0; i < nomes.length; i++) {
            Rubrica rubrica = rubricas.get(nomes[i]);
            orcamentos.adicionarLinha(plano.getId(), rubrica.getId(), BigDecimal.valueOf(12L * euros[i]));
            for (int m = 0; m < 12; m++) {
                YearMonth mes = YearMonth.from(HOJE).minusMonths(m);
                int dia = Math.min(1 + i * 2, m == 0 ? HOJE.getDayOfMonth() : mes.lengthOfMonth());
                int centimos = euros[i] * 100;
                if (i > 2) centimos += (m * 719 + perfil * 251 + i * 93) % 2600 - 1200;
                if (i == 9 && m == perfil) centimos += 85000;
                movimentos.registarMovimento(casa, rubrica, BigDecimal.valueOf(centimos, 2),
                        mes.atDay(dia), nomes[i] + " · " + mes, null, i >= 2 && i != 7 && i != 9, null);
            }
        }
        if (perfil != 3) orcamentos.confirmarOrcamento(plano.getId());
        ObjetivosPoupancaService objetivos = new ObjetivosPoupancaService(auth);
        objetivos.criar(auth.obterSessaoAtiva().orElseThrow(), plano, "Fundo de emergência",
                BigDecimal.valueOf(2500L * perfil), HOJE.withMonth(12).withDayOfMonth(31));
    }
}
