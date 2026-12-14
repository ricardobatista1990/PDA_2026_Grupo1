package com.gestaofinanceira.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.gestaofinanceira.model.ValidacaoId;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GestaoContasServiceTest {

    private static final String PASSE = "Password123";
    private static final String EMAIL_ADMIN = "admin@gestao.pt";
    private static final Instant INSTANTE_INICIAL = Instant.parse("2026-03-10T09:00:00Z");

    private MutableClock relogio;
    private TipoUtilizador tipoAdulto;
    private TipoUtilizador tipoAdministrador;
    private PapelAgregado papelGestor;
    private EstadoParticipacao estadoAtivo;
    private AuthService authService;
    private GestaoContasService servico;

    @BeforeEach
    void preparar() {
        relogio = new MutableClock(INSTANTE_INICIAL);
        tipoAdulto = new TipoUtilizador(1L, TipoUtilizador.DESIGNACAO_ADULTO, "Adulto", true);
        tipoAdministrador = new TipoUtilizador(2L, TipoUtilizador.DESIGNACAO_ADMINISTRADOR, "Administrador", true);
        papelGestor = new PapelAgregado(1L, PapelAgregado.GESTOR, "Gestor");
        estadoAtivo = new EstadoParticipacao(1L, EstadoParticipacao.DESIGNACAO_ATIVA, "Ativa");
        authService = new AuthService(tipoAdulto, papelGestor, estadoAtivo, relogio);
        servico = new GestaoContasService(authService, tipoAdministrador, tipoAdulto);
    }

    private Sessao bootstrapEIniciarSessaoAdmin() {
        servico.criarPrimeiroAdministrador("Admin Principal", EMAIL_ADMIN, "123456789", PASSE);
        return authService.iniciarSessao(EMAIL_ADMIN, PASSE);
    }

    // ---------- 1. Construtor e Bootstrap do 1.º Administrador ----------

    @Test
    void construtorValidaArgumentosETiposAtivos() {
        assertThrows(IllegalArgumentException.class,
                () -> new GestaoContasService(null, tipoAdministrador, tipoAdulto));
        assertThrows(IllegalArgumentException.class,
                () -> new GestaoContasService(authService, null, tipoAdulto));
        assertThrows(IllegalArgumentException.class,
                () -> new GestaoContasService(authService, tipoAdministrador, null));
        assertThrows(IllegalArgumentException.class,
                () -> new GestaoContasService(authService, tipoAdulto, tipoAdulto));
        assertThrows(IllegalArgumentException.class,
                () -> new GestaoContasService(authService, tipoAdministrador, tipoAdministrador));

        TipoUtilizador adminInativo = new TipoUtilizador(
                2L, TipoUtilizador.DESIGNACAO_ADMINISTRADOR, "Admin", false);
        TipoUtilizador adultoInativo = new TipoUtilizador(
                1L, TipoUtilizador.DESIGNACAO_ADULTO, "Adulto", false);
        assertThrows(IllegalStateException.class,
                () -> new GestaoContasService(authService, adminInativo, tipoAdulto));
        assertThrows(IllegalStateException.class,
                () -> new GestaoContasService(authService, tipoAdministrador, adultoInativo));
    }

    @Test
    void bootstrapPrimeiroAdministradorSucessoSemAgregadoELoginPosterior() {
        GestaoContasService.DadosConta dados = servico.criarPrimeiroAdministrador(
                "Admin Inicial", "  ADMIN@gestao.pt ", "123456789", PASSE);

        assertEquals("Admin Inicial", dados.getNome());
        assertEquals(EMAIL_ADMIN, dados.getEmail());
        assertEquals("123456789", dados.getNif());
        assertEquals(TipoUtilizador.DESIGNACAO_ADMINISTRADOR, dados.getTipo());
        assertTrue(dados.isAtivo());
        assertFalse(dados.isBloqueado());
        assertFalse(dados.isBloqueioAdministrativo());
        assertNull(dados.getDataBloqueio());
        assertEquals(LocalDateTime.ofInstant(INSTANTE_INICIAL, ZoneOffset.UTC), dados.getDataRegisto());
        assertTrue(authService.listarAgregados().isEmpty());
        assertTrue(authService.listarMembros().isEmpty());

        Sessao sessao = authService.iniciarSessao(EMAIL_ADMIN, PASSE);
        assertTrue(sessao.isAtiva());
        assertEquals(EMAIL_ADMIN, sessao.getUtilizador().getEmail());
    }

    @Test
    void bootstrapRejeitaSeJaExistirAdministradorMesmoInativo() {
        servico.criarPrimeiroAdministrador("Admin Um", EMAIL_ADMIN, null, PASSE);

        assertThrows(IllegalStateException.class,
                () -> servico.criarPrimeiroAdministrador("Admin Dois", "admin2@gestao.pt", null, PASSE));

        Utilizador adminUm = authService.procurarPorEmail(EMAIL_ADMIN).orElseThrow();
        authService.aplicarAtivoAdministrativo(adminUm, false);
        assertFalse(adminUm.isAtivo());

        assertThrows(IllegalStateException.class,
                () -> servico.criarPrimeiroAdministrador("Admin Tres", "admin3@gestao.pt", null, PASSE));
    }

    @Test
    void bootstrapValidaComprimentoPalavraPasse() {
        String passe7 = "1234567";
        String passe129 = "a".repeat(129);
        assertThrows(IllegalArgumentException.class,
                () -> servico.criarPrimeiroAdministrador("Admin", EMAIL_ADMIN, null, passe7));
        assertThrows(IllegalArgumentException.class,
                () -> servico.criarPrimeiroAdministrador("Admin", EMAIL_ADMIN, null, passe129));
        assertTrue(authService.listarUtilizadores().isEmpty());

        String passe128 = "a".repeat(128);
        assertDoesNotThrow(() -> servico.criarPrimeiroAdministrador("Admin", EMAIL_ADMIN, null, passe128));
    }

    // ---------- 2. Autorização (SecurityException) ----------

    @Test
    void operacoesExigemSessaoAtivaDeAdministradorValido() {
        Sessao sessaoAdmin = bootstrapEIniciarSessaoAdmin();
        servico.criarConta(sessaoAdmin, "Maria Adulto", "maria@gestao.pt", null, PASSE, tipoAdulto);

        // Sessão nula
        assertThrows(SecurityException.class,
                () -> servico.editarConta(null, "maria@gestao.pt", "Maria", "maria@gestao.pt", null));

        // Sessão terminada
        authService.terminarSessao();
        assertThrows(SecurityException.class,
                () -> servico.editarConta(sessaoAdmin, "maria@gestao.pt", "Maria", "maria@gestao.pt", null));

        // Sessão de outro AuthService
        AuthService outroAuth = new AuthService(tipoAdulto, papelGestor, estadoAtivo, relogio);
        GestaoContasService outroServico = new GestaoContasService(outroAuth, tipoAdministrador, tipoAdulto);
        outroServico.criarPrimeiroAdministrador("Outro Admin", "outro@gestao.pt", null, PASSE);
        Sessao sessaoOutroServico = outroAuth.iniciarSessao("outro@gestao.pt", PASSE);
        assertThrows(SecurityException.class,
                () -> servico.desativarConta(sessaoOutroServico, "maria@gestao.pt"));

        // Sessão de Adulto
        Sessao sessaoAdulto = authService.iniciarSessao("maria@gestao.pt", PASSE);
        assertThrows(SecurityException.class,
                () -> servico.criarConta(sessaoAdulto, "Joao", "joao@gestao.pt", null, PASSE, tipoAdulto));
        authService.terminarSessao();

        // Ator inativo
        Sessao sessaoAdmin2 = authService.iniciarSessao(EMAIL_ADMIN, PASSE);
        Utilizador admin = sessaoAdmin2.getUtilizador();
        authService.aplicarAtivoAdministrativo(admin, false);
        assertThrows(SecurityException.class,
                () -> servico.desativarConta(sessaoAdmin2, "maria@gestao.pt"));
        authService.aplicarAtivoAdministrativo(admin, true);

        // Ator bloqueado
        Sessao sessaoAdmin3 = authService.iniciarSessao(EMAIL_ADMIN, PASSE);
        authService.aplicarBloqueioAdministrativo(admin, true);
        assertThrows(SecurityException.class,
                () -> servico.desativarConta(sessaoAdmin3, "maria@gestao.pt"));
    }

    // ---------- 3. criarConta ----------

    @Test
    void criarContaAdultoEAdministradorValidacoesAtomicidadeEHash() {
        Sessao sessao = bootstrapEIniciarSessaoAdmin();

        // Adulto cria agregado individual + membro gestor
        GestaoContasService.DadosConta adulto = servico.criarConta(
                sessao, "Ana Costa", "Ana@Gestao.pt", "987654321", PASSE, tipoAdulto);
        assertEquals("ana@gestao.pt", adulto.getEmail());
        assertEquals(TipoUtilizador.DESIGNACAO_ADULTO, adulto.getTipo());
        assertEquals("987654321", adulto.getNif());
        assertEquals(1, authService.listarAgregados().size());
        assertEquals(1, authService.listarMembros().size());
        Utilizador uAdulto = authService.procurarPorEmail("ana@gestao.pt").orElseThrow();
        assertSame(uAdulto, authService.listarMembros().get(0).getUtilizador());
        assertNotEquals(PASSE, uAdulto.getPalavraPasse());
        assertTrue(AuthService.verificarPalavraPasse(PASSE, uAdulto.getPalavraPasse()));

        // Administrador sem agregado nem membro e com NIF vazio
        GestaoContasService.DadosConta admin2 = servico.criarConta(
                sessao, "Bruno Admin", "bruno@gestao.pt", "", PASSE, tipoAdministrador);
        assertEquals(TipoUtilizador.DESIGNACAO_ADMINISTRADOR, admin2.getTipo());
        assertNull(admin2.getNif());
        assertEquals(1, authService.listarAgregados().size());
        assertEquals(1, authService.listarMembros().size());

        // Criança rejeitada
        TipoUtilizador tipoCrianca = new TipoUtilizador(3L, "Crianca", "Crianca", true);
        assertThrows(IllegalArgumentException.class,
                () -> servico.criarConta(sessao, "Pedro", "pedro@gestao.pt", null, PASSE, tipoCrianca));

        // Tipo inativo rejeitado
        TipoUtilizador tipoInativo = new TipoUtilizador(
                2L, TipoUtilizador.DESIGNACAO_ADMINISTRADOR, "Admin", false);
        assertThrows(IllegalStateException.class,
                () -> servico.criarConta(sessao, "Pedro", "pedro@gestao.pt", null, PASSE, tipoInativo));

        // E-mail duplicado case-insensitive
        assertThrows(IllegalStateException.class,
                () -> servico.criarConta(sessao, "Outra Ana", "ANA@GESTAO.PT", null, PASSE, tipoAdulto));

        // NIF inválido mantém atomicidade
        int utilizadoresAntes = authService.listarUtilizadores().size();
        int agregadosAntes = authService.listarAgregados().size();
        int membrosAntes = authService.listarMembros().size();
        assertThrows(IllegalArgumentException.class,
                () -> servico.criarConta(sessao, "Carlos", "carlos@gestao.pt", "12345", PASSE, tipoAdulto));
        assertEquals(utilizadoresAntes, authService.listarUtilizadores().size());
        assertEquals(agregadosAntes, authService.listarAgregados().size());
        assertEquals(membrosAntes, authService.listarMembros().size());
        assertFalse(authService.existeEmail("carlos@gestao.pt"));
    }

    // ---------- 4. Isolamento defensivo de TipoUtilizador ----------

    @Test
    void mutarTiposOriginaisNaoAfetaContasRegistadas() {
        Sessao sessao = bootstrapEIniciarSessaoAdmin();

        // Mutar referências passadas ao construtor
        tipoAdministrador.setDesignacao("Outro");
        tipoAdministrador.setDescricao("Mutado");
        tipoAdministrador.desativar();
        tipoAdulto.setDesignacao("OutroAdulto");
        tipoAdulto.desativar();

        TipoUtilizador tipoAdminNovo = new TipoUtilizador(
                2L, TipoUtilizador.DESIGNACAO_ADMINISTRADOR, "Admin Local", true);
        TipoUtilizador tipoAdultoNovo = new TipoUtilizador(
                1L, TipoUtilizador.DESIGNACAO_ADULTO, "Adulto Local", true);

        servico.criarConta(sessao, "Eva Admin", "eva@gestao.pt", null, PASSE, tipoAdminNovo);
        servico.criarConta(sessao, "Joao Adulto", "joao@gestao.pt", null, PASSE, tipoAdultoNovo);

        // Mutar referências passadas a criarConta
        tipoAdminNovo.setDesignacao("Mutado");
        tipoAdminNovo.desativar();
        tipoAdultoNovo.setDesignacao("Mutado");
        tipoAdultoNovo.desativar();

        Utilizador eva = authService.procurarPorEmail("eva@gestao.pt").orElseThrow();
        Utilizador joao = authService.procurarPorEmail("joao@gestao.pt").orElseThrow();
        assertEquals(TipoUtilizador.DESIGNACAO_ADMINISTRADOR, eva.getTipoUtilizador().getDesignacao());
        assertTrue(eva.getTipoUtilizador().isAtivo());
        assertEquals(TipoUtilizador.DESIGNACAO_ADULTO, joao.getTipoUtilizador().getDesignacao());
        assertTrue(joao.getTipoUtilizador().isAtivo());

        // Mutar referência passada a alterarTipoUtilizador
        TipoUtilizador promocao = new TipoUtilizador(
                2L, TipoUtilizador.DESIGNACAO_ADMINISTRADOR, "Admin", true);
        servico.alterarTipoUtilizador(sessao, "joao@gestao.pt", promocao);
        promocao.setDesignacao("Corrompido");
        promocao.desativar();

        assertEquals(TipoUtilizador.DESIGNACAO_ADMINISTRADOR, joao.getTipoUtilizador().getDesignacao());
        assertTrue(joao.getTipoUtilizador().isAtivo());
    }

    // ---------- 5. editarConta ----------

    @Test
    void editarContaSemPalavraPasseSincronizaEmailEValidaColisaoEContaInativa() {
        Sessao sessao = bootstrapEIniciarSessaoAdmin();
        servico.criarConta(sessao, "Ana Silva", "ana@gestao.pt", "111222333", PASSE, tipoAdulto);
        servico.criarConta(sessao, "Rui Lopes", "rui@gestao.pt", null, PASSE, tipoAdulto);

        GestaoContasService.DadosConta editada = servico.editarConta(
                sessao, "ana@gestao.pt", "Ana Maria Silva", "ANA.NOVA@gestao.pt", "999888777");
        assertEquals("Ana Maria Silva", editada.getNome());
        assertEquals("ana.nova@gestao.pt", editada.getEmail());
        assertEquals("999888777", editada.getNif());
        assertTrue(authService.existeEmail("ana.nova@gestao.pt"));
        assertFalse(authService.existeEmail("ana@gestao.pt"));

        // Colisão de e-mail é atómica
        assertThrows(IllegalStateException.class, () -> servico.editarConta(
                sessao, "ana.nova@gestao.pt", "Nome Alterado", "rui@gestao.pt", "123123123"));
        Utilizador ana = authService.procurarPorEmail("ana.nova@gestao.pt").orElseThrow();
        assertEquals("Ana Maria Silva", ana.getNome());
        assertEquals("999888777", ana.getNif());

        // Edição do próprio administrador mantém sessão válida e coerente
        GestaoContasService.DadosConta proprioEditado = servico.editarConta(
                sessao, EMAIL_ADMIN, "Admin Atualizado", "admin.novo@gestao.pt", "555666777");
        assertEquals("admin.novo@gestao.pt", proprioEditado.getEmail());
        assertTrue(sessao.isAtiva());
        assertTrue(authService.temSessaoAtiva());
        assertEquals("admin.novo@gestao.pt", sessao.getUtilizador().getEmail());

        // Conta inativa rejeitada
        servico.desativarConta(sessao, "rui@gestao.pt");
        assertThrows(IllegalStateException.class, () -> servico.editarConta(
                sessao, "rui@gestao.pt", "Rui Novo", "rui@gestao.pt", null));
    }

    // ---------- 6. alterarTipoUtilizador ----------

    @Test
    void alterarTipoUtilizadorRegrasEProtecoes() {
        Sessao sessao = bootstrapEIniciarSessaoAdmin();
        servico.criarConta(sessao, "Sara", "sara@gestao.pt", null, PASSE, tipoAdulto);

        // Adulto -> Administrador
        GestaoContasService.DadosConta promovida = servico.alterarTipoUtilizador(
                sessao, "sara@gestao.pt", tipoAdministrador);
        assertEquals(TipoUtilizador.DESIGNACAO_ADMINISTRADOR, promovida.getTipo());

        // Mesmo tipo rejeitado
        assertThrows(IllegalStateException.class,
                () -> servico.alterarTipoUtilizador(sessao, "sara@gestao.pt", tipoAdministrador));

        // Auto-despromoção rejeitada (mesmo havendo outro administrador ativo)
        assertThrows(IllegalStateException.class,
                () -> servico.alterarTipoUtilizador(sessao, EMAIL_ADMIN, tipoAdulto));

        // Administrador -> Adulto (mantendo o ator como admin ativo)
        GestaoContasService.DadosConta despromovida = servico.alterarTipoUtilizador(
                sessao, "sara@gestao.pt", tipoAdulto);
        assertEquals(TipoUtilizador.DESIGNACAO_ADULTO, despromovida.getTipo());

        // Criança rejeitada
        TipoUtilizador tipoCrianca = new TipoUtilizador(3L, "Crianca", "Crianca", true);
        assertThrows(IllegalArgumentException.class,
                () -> servico.alterarTipoUtilizador(sessao, "sara@gestao.pt", tipoCrianca));

        // Tipo inativo rejeitado
        TipoUtilizador adminInativo = new TipoUtilizador(
                2L, TipoUtilizador.DESIGNACAO_ADMINISTRADOR, "Admin", false);
        assertThrows(IllegalStateException.class,
                () -> servico.alterarTipoUtilizador(sessao, "sara@gestao.pt", adminInativo));

        // Conta inativa rejeitada
        servico.desativarConta(sessao, "sara@gestao.pt");
        assertThrows(IllegalStateException.class,
                () -> servico.alterarTipoUtilizador(sessao, "sara@gestao.pt", tipoAdministrador));
    }

    private long contarAgregadosIndividuais(String nomeAgregado) {
        return authService.listarAgregados().stream()
                .filter(a -> nomeAgregado.equals(a.getNome())).count();
    }

    @Test
    void despromoverAdministradorSemAgregadoCriaAgregadoIndividual() {
        Sessao sessao = bootstrapEIniciarSessaoAdmin();
        servico.criarConta(sessao, "Rui", "rui@gestao.pt", null, PASSE, tipoAdministrador);
        assertEquals(0, contarAgregadosIndividuais("Agregado de Rui"));
        int agregadosAntes = authService.listarAgregados().size();
        int membrosAntes = authService.listarMembros().size();

        servico.alterarTipoUtilizador(sessao, "rui@gestao.pt", tipoAdulto);

        assertEquals(agregadosAntes + 1, authService.listarAgregados().size());
        assertEquals(membrosAntes + 1, authService.listarMembros().size());
        assertEquals(1, contarAgregadosIndividuais("Agregado de Rui"));
        Agregado agregado = authService.listarAgregados().stream()
                .filter(a -> "Agregado de Rui".equals(a.getNome())).findFirst().orElseThrow();
        assertTrue(agregado.isAtivo());
        assertEquals(LocalDateTime.now(relogio), agregado.getDataCriacao());

        List<Membro> doRui = authService.listarMembros().stream()
                .filter(m -> m.getAgregado() == agregado).toList();
        assertEquals(1, doRui.size());
        Membro membro = doRui.get(0);
        assertEquals("rui@gestao.pt", membro.getUtilizador().getEmail());
        assertEquals(PapelAgregado.GESTOR, membro.getPapelAgregado().getDesignacao());
        assertEquals(EstadoParticipacao.DESIGNACAO_ATIVA, membro.getEstadoParticipacao().getDesignacao());
        assertNull(membro.getConvite());
    }

    @Test
    void idaEVoltaAdultoAdministradorAdultoNaoDuplicaAgregadoIndividual() {
        Sessao sessao = bootstrapEIniciarSessaoAdmin();
        servico.criarConta(sessao, "Eva", "eva@gestao.pt", null, PASSE, tipoAdulto);
        List<Agregado> agregadosAntes = List.copyOf(authService.listarAgregados());
        List<Membro> membrosAntes = List.copyOf(authService.listarMembros());

        servico.alterarTipoUtilizador(sessao, "eva@gestao.pt", tipoAdministrador);
        servico.alterarTipoUtilizador(sessao, "eva@gestao.pt", tipoAdulto);

        assertEquals(agregadosAntes.size(), authService.listarAgregados().size());
        assertEquals(membrosAntes.size(), authService.listarMembros().size());
        assertEquals(1, contarAgregadosIndividuais("Agregado de Eva"));
        for (int i = 0; i < agregadosAntes.size(); i++) {
            assertSame(agregadosAntes.get(i), authService.listarAgregados().get(i));
        }
        for (int i = 0; i < membrosAntes.size(); i++) {
            assertSame(membrosAntes.get(i), authService.listarMembros().get(i));
        }
    }

    @Test
    void despromoverAdministradorComAgregadoIndividualInativoFalhaAtomicamente() {
        Sessao sessao = bootstrapEIniciarSessaoAdmin();
        servico.criarConta(sessao, "Ana", "ana@gestao.pt", null, PASSE, tipoAdulto);
        servico.alterarTipoUtilizador(sessao, "ana@gestao.pt", tipoAdministrador);

        Agregado agregado = authService.listarAgregados().stream()
                .filter(a -> "Agregado de Ana".equals(a.getNome())).findFirst().orElseThrow();
        agregado.setAtivo(false);
        int agregadosAntes = authService.listarAgregados().size();
        int membrosAntes = authService.listarMembros().size();

        assertThrows(IllegalStateException.class,
                () -> servico.alterarTipoUtilizador(sessao, "ana@gestao.pt", tipoAdulto));

        assertEquals(agregadosAntes, authService.listarAgregados().size());
        assertEquals(membrosAntes, authService.listarMembros().size());
        assertEquals(1, contarAgregadosIndividuais("Agregado de Ana"));
        Membro membroAna = authService.listarMembros().stream()
                .filter(m -> m.getAgregado() == agregado).findFirst().orElseThrow();
        assertEquals(TipoUtilizador.DESIGNACAO_ADMINISTRADOR,
                membroAna.getUtilizador().getTipoUtilizador().getDesignacao());
    }

    @Test
    void criarContaEAlterarTipoParaAdultoProduzemMembroGeridoProtegido() {
        Sessao sessao = bootstrapEIniciarSessaoAdmin();
        PapelAgregado outroPapel = new PapelAgregado(2L, PapelAgregado.MEMBRO, "Membro");
        EstadoParticipacao outroEstado = new EstadoParticipacao(
                3L, EstadoParticipacao.DESIGNACAO_SAIU, "Saiu");

        // 1. Via criarConta(..., tipoAdulto)
        servico.criarConta(sessao, "Eva", "eva@gestao.pt", null, PASSE, tipoAdulto);
        Membro membroEva = authService.listarMembros().stream()
                .filter(m -> "eva@gestao.pt".equals(m.getUtilizador().getEmail()))
                .findFirst().orElseThrow();
        assertTrue(membroEva instanceof MembroGerido);
        assertThrows(IllegalStateException.class, () -> membroEva.setPapelAgregado(outroPapel));
        assertThrows(IllegalStateException.class, () -> membroEva.setEstadoParticipacao(outroEstado));

        servico.alterarTipoUtilizador(sessao, "eva@gestao.pt", tipoAdministrador);
        servico.alterarTipoUtilizador(sessao, "eva@gestao.pt", tipoAdulto);
        assertEquals(1, contarAgregadosIndividuais("Agregado de Eva"));

        // 2. Via alterarTipoUtilizador(..., tipoAdulto) em Administrador sem agregado prévio
        servico.criarConta(sessao, "Rui", "rui@gestao.pt", null, PASSE, tipoAdministrador);
        servico.alterarTipoUtilizador(sessao, "rui@gestao.pt", tipoAdulto);
        Membro membroRui = authService.listarMembros().stream()
                .filter(m -> "rui@gestao.pt".equals(m.getUtilizador().getEmail()))
                .findFirst().orElseThrow();
        assertTrue(membroRui instanceof MembroGerido);
        assertThrows(IllegalStateException.class, () -> membroRui.setPapelAgregado(outroPapel));
        assertThrows(IllegalStateException.class, () -> membroRui.setEstadoParticipacao(outroEstado));

        servico.alterarTipoUtilizador(sessao, "rui@gestao.pt", tipoAdministrador);
        servico.alterarTipoUtilizador(sessao, "rui@gestao.pt", tipoAdulto);
        assertEquals(1, contarAgregadosIndividuais("Agregado de Rui"));
    }

    @Test
    void despromoverAdministradorComNomeDe100CaracteresTruncaNomeAgregadoSemErro() {
        Sessao sessao = bootstrapEIniciarSessaoAdmin();
        String nome100 = "A".repeat(100);
        servico.criarConta(sessao, nome100, "longo@gestao.pt", null, PASSE, tipoAdministrador);

        GestaoContasService.DadosConta despromovido = assertDoesNotThrow(
                () -> servico.alterarTipoUtilizador(sessao, "longo@gestao.pt", tipoAdulto));
        assertEquals(TipoUtilizador.DESIGNACAO_ADULTO, despromovido.getTipo());

        String nomeEsperado = "Agregado de " + "A".repeat(88);
        assertEquals(100, nomeEsperado.length());
        Agregado agregado = authService.listarAgregados().stream()
                .filter(a -> nomeEsperado.equals(a.getNome()))
                .findFirst().orElseThrow();
        assertTrue(agregado.isAtivo());
        assertEquals(100, agregado.getNome().codePointCount(0, agregado.getNome().length()));
    }

    @Test
    void despromoverAdministradorComAgregadoAtivoEParticipacaoInativaFalhaAtomicamente() {
        Sessao sessao = bootstrapEIniciarSessaoAdmin();
        servico.criarConta(sessao, "Bia", "bia@gestao.pt", null, PASSE, tipoAdulto);
        servico.alterarTipoUtilizador(sessao, "bia@gestao.pt", tipoAdministrador);

        MembroGerido membroBia = (MembroGerido) authService.listarMembros().stream()
                .filter(m -> "bia@gestao.pt".equals(m.getUtilizador().getEmail()))
                .findFirst().orElseThrow();
        assertTrue(membroBia.getAgregado().isAtivo());
        membroBia.registarSaidaInterno(
                new EstadoParticipacao(3L, EstadoParticipacao.DESIGNACAO_SAIU, "Saiu"),
                LocalDateTime.now(relogio));
        assertFalse(membroBia.isAtivo());
        assertNotNull(membroBia.getDataSaida());

        int agregadosAntes = authService.listarAgregados().size();
        int membrosAntes = authService.listarMembros().size();

        assertThrows(IllegalStateException.class,
                () -> servico.alterarTipoUtilizador(sessao, "bia@gestao.pt", tipoAdulto));

        assertEquals(agregadosAntes, authService.listarAgregados().size());
        assertEquals(membrosAntes, authService.listarMembros().size());
        assertEquals(TipoUtilizador.DESIGNACAO_ADMINISTRADOR,
                membroBia.getUtilizador().getTipoUtilizador().getDesignacao());
    }

    // ---------- 7. desativarConta / reativarConta ----------

    @Test
    void desativarEReativarContaPreservaAgregadoEImpedeAutoDesativacao() {
        Sessao sessao = bootstrapEIniciarSessaoAdmin();
        servico.criarConta(sessao, "Tiago", "tiago@gestao.pt", null, PASSE, tipoAdulto);

        List<Agregado> agregadosAntes = List.copyOf(authService.listarAgregados());
        List<Membro> membrosAntes = List.copyOf(authService.listarMembros());

        // Auto-desativação proibida
        assertThrows(IllegalStateException.class, () -> servico.desativarConta(sessao, EMAIL_ADMIN));

        // Reativar conta já ativa rejeitado
        assertThrows(IllegalStateException.class, () -> servico.reativarConta(sessao, "tiago@gestao.pt"));

        // Desativação lógica não toca em agregados nem membros
        GestaoContasService.DadosConta desativada = servico.desativarConta(sessao, "tiago@gestao.pt");
        assertFalse(desativada.isAtivo());
        assertEquals(agregadosAntes, authService.listarAgregados());
        assertEquals(membrosAntes, authService.listarMembros());

        // Repetir desativação rejeitado
        assertThrows(IllegalStateException.class, () -> servico.desativarConta(sessao, "tiago@gestao.pt"));

        // Login impedido enquanto inativa
        authService.terminarSessao();
        assertThrows(IllegalStateException.class, () -> authService.iniciarSessao("tiago@gestao.pt", PASSE));

        // Reativar permite login novamente
        Sessao novaSessaoAdmin = authService.iniciarSessao(EMAIL_ADMIN, PASSE);
        GestaoContasService.DadosConta reativada = servico.reativarConta(novaSessaoAdmin, "tiago@gestao.pt");
        assertTrue(reativada.isAtivo());
        authService.terminarSessao();
        assertTrue(authService.iniciarSessao("tiago@gestao.pt", PASSE).isAtiva());
    }

    // ---------- 8. bloquearConta / desbloquearConta ----------

    @Test
    void bloqueioAdministrativoPromocaoEDesbloqueio() {
        Sessao sessao = bootstrapEIniciarSessaoAdmin();
        servico.criarConta(sessao, "Luis", "luis@gestao.pt", null, PASSE, tipoAdulto);
        servico.criarConta(sessao, "Ines", "ines@gestao.pt", null, PASSE, tipoAdulto);

        // Auto-bloqueio proibido
        assertThrows(IllegalStateException.class, () -> servico.bloquearConta(sessao, EMAIL_ADMIN));

        // Desbloquear conta não bloqueada rejeitado
        assertThrows(IllegalStateException.class, () -> servico.desbloquearConta(sessao, "luis@gestao.pt"));

        // Bloqueio administrativo usa Clock e não expira
        relogio.avancar(Duration.ofMinutes(5));
        LocalDateTime instanteBloqueio = LocalDateTime.now(relogio);
        GestaoContasService.DadosConta bloqueado = servico.bloquearConta(sessao, "luis@gestao.pt");
        assertTrue(bloqueado.isBloqueado());
        assertTrue(bloqueado.isBloqueioAdministrativo());
        assertEquals(instanteBloqueio, bloqueado.getDataBloqueio());

        // Repetir bloqueio administrativo rejeitado
        assertThrows(IllegalStateException.class, () -> servico.bloquearConta(sessao, "luis@gestao.pt"));

        authService.terminarSessao();
        relogio.avancar(Duration.ofDays(3));
        assertThrows(IllegalStateException.class, () -> authService.iniciarSessao("luis@gestao.pt", PASSE));

        // Provocar bloqueio temporário por tentativas em Inês
        for (int i = 0; i < AuthService.MAX_TENTATIVAS_FALHADAS_PADRAO; i++) {
            assertThrows(IllegalStateException.class, () -> authService.iniciarSessao("ines@gestao.pt", "errada123"));
        }
        Utilizador uInes = authService.procurarPorEmail("ines@gestao.pt").orElseThrow();
        assertTrue(uInes.isBloqueado());
        assertFalse(authService.isBloqueioAdministrativo(uInes));

        // Promover bloqueio temporário para administrativo
        Sessao sessaoAdmin = authService.iniciarSessao(EMAIL_ADMIN, PASSE);
        GestaoContasService.DadosConta promovido = servico.bloquearConta(sessaoAdmin, "ines@gestao.pt");
        assertTrue(promovido.isBloqueado());
        assertTrue(promovido.isBloqueioAdministrativo());

        authService.terminarSessao();
        relogio.avancar(Duration.ofHours(2));
        assertThrows(IllegalStateException.class, () -> authService.iniciarSessao("ines@gestao.pt", PASSE));

        // Desbloquear levanta bloqueio e repõe tentativas falhadas
        Sessao sessaoAdmin2 = authService.iniciarSessao(EMAIL_ADMIN, PASSE);
        GestaoContasService.DadosConta desbloqueadoInes = servico.desbloquearConta(sessaoAdmin2, "ines@gestao.pt");
        assertFalse(desbloqueadoInes.isBloqueado());
        assertFalse(desbloqueadoInes.isBloqueioAdministrativo());
        assertNull(desbloqueadoInes.getDataBloqueio());
        assertEquals(0, uInes.getTentativasFalhadas());

        // Desbloquear bloqueio temporário diretamente também repõe tentativas
        authService.terminarSessao();
        for (int i = 0; i < AuthService.MAX_TENTATIVAS_FALHADAS_PADRAO; i++) {
            assertThrows(IllegalStateException.class, () -> authService.iniciarSessao("ines@gestao.pt", "errada123"));
        }
        Sessao sessaoAdmin3 = authService.iniciarSessao(EMAIL_ADMIN, PASSE);
        GestaoContasService.DadosConta desbloqueadoTemp = servico.desbloquearConta(sessaoAdmin3, "ines@gestao.pt");
        assertFalse(desbloqueadoTemp.isBloqueado());
        assertEquals(0, uInes.getTentativasFalhadas());

        // Conta inativa rejeita bloquear e desbloquear
        servico.desativarConta(sessaoAdmin3, "ines@gestao.pt");
        assertThrows(IllegalStateException.class, () -> servico.bloquearConta(sessaoAdmin3, "ines@gestao.pt"));
        assertThrows(IllegalStateException.class, () -> servico.desbloquearConta(sessaoAdmin3, "ines@gestao.pt"));
    }

    // ---------- 9. Guarda validarMinimoAdministradoresAtivos ----------

    @Test
    void guardaValidarMinimoAdministradoresAtivosProtegeUltimoAdmin() {
        Sessao sessao = bootstrapEIniciarSessaoAdmin();
        Utilizador admin1 = authService.procurarPorEmail(EMAIL_ADMIN).orElseThrow();

        // Apenas 1 admin ativo -> excluir admin1 falha
        assertThrows(IllegalStateException.class, () -> servico.validarMinimoAdministradoresAtivos(admin1));

        // Criar 2.º admin ativo -> excluir qualquer um dos dois passa
        servico.criarConta(sessao, "Admin Dois", "admin2@gestao.pt", null, PASSE, tipoAdministrador);
        Utilizador admin2 = authService.procurarPorEmail("admin2@gestao.pt").orElseThrow();
        assertDoesNotThrow(() -> servico.validarMinimoAdministradoresAtivos(admin1));
        assertDoesNotThrow(() -> servico.validarMinimoAdministradoresAtivos(admin2));

        // Bloquear admin2 -> excluir admin1 volta a falhar
        servico.bloquearConta(sessao, "admin2@gestao.pt");
        assertThrows(IllegalStateException.class, () -> servico.validarMinimoAdministradoresAtivos(admin1));
        assertDoesNotThrow(() -> servico.validarMinimoAdministradoresAtivos(admin2));

        // Desbloquear e desativar admin2 -> excluir admin1 continua a falhar
        servico.desbloquearConta(sessao, "admin2@gestao.pt");
        servico.desativarConta(sessao, "admin2@gestao.pt");
        assertThrows(IllegalStateException.class, () -> servico.validarMinimoAdministradoresAtivos(admin1));
    }

    // ---------- 10. Identificação normalizada, sobrecargas por ID e DadosConta ----------

    @Test
    void identificacaoPorEmailNormalizadoESobrecargasPorId() {
        Sessao sessao = bootstrapEIniciarSessaoAdmin();
        servico.criarConta(sessao, "Diogo", "diogo@gestao.pt", null, PASSE, tipoAdulto);
        Utilizador diogo = authService.procurarPorEmail("diogo@gestao.pt").orElseThrow();
        diogo.setId(42L);

        // E-mail normalizado
        GestaoContasService.DadosConta editEmail = servico.editarConta(
                sessao, "  DIOGO@GESTAO.PT ", "Diogo Silva", "diogo@gestao.pt", "123456789");
        assertEquals("Diogo Silva", editEmail.getNome());
        assertEquals(42L, editEmail.getId());

        // Sobrecargas por ID para as 6 operações
        GestaoContasService.DadosConta porIdEdit = servico.editarConta(
                sessao, 42L, "Diogo M. Silva", "diogo.m@gestao.pt", "987654321");
        assertEquals("diogo.m@gestao.pt", porIdEdit.getEmail());

        GestaoContasService.DadosConta porIdTipo = servico.alterarTipoUtilizador(sessao, 42L, tipoAdministrador);
        assertEquals(TipoUtilizador.DESIGNACAO_ADMINISTRADOR, porIdTipo.getTipo());

        GestaoContasService.DadosConta porIdBloq = servico.bloquearConta(sessao, 42L);
        assertTrue(porIdBloq.isBloqueado());
        assertTrue(porIdBloq.isBloqueioAdministrativo());

        GestaoContasService.DadosConta porIdDesbloq = servico.desbloquearConta(sessao, 42L);
        assertFalse(porIdDesbloq.isBloqueado());

        GestaoContasService.DadosConta porIdDesat = servico.desativarConta(sessao, 42L);
        assertFalse(porIdDesat.isAtivo());

        GestaoContasService.DadosConta porIdReat = servico.reativarConta(sessao, 42L);
        assertTrue(porIdReat.isAtivo());

        // ValidacaoId para null, <= 0, acima de INT UNSIGNED e ID inexistente
        assertThrows(IllegalArgumentException.class, () -> servico.desativarConta(sessao, (Long) null));
        assertThrows(IllegalArgumentException.class, () -> servico.desativarConta(sessao, 0L));
        assertThrows(IllegalArgumentException.class, () -> servico.desativarConta(sessao, -5L));
        assertThrows(IllegalArgumentException.class,
                () -> servico.desativarConta(sessao, ValidacaoId.MAX_INT_UNSIGNED + 1L));
        assertThrows(IllegalArgumentException.class, () -> servico.desativarConta(sessao, 999L));
    }

    @Test
    void dadosContaEhImutavelENaoExpoePalavraPasse() {
        Class<GestaoContasService.DadosConta> classe = GestaoContasService.DadosConta.class;
        assertTrue(Modifier.isFinal(classe.getModifiers()));

        for (Field campo : classe.getDeclaredFields()) {
            assertTrue(Modifier.isPrivate(campo.getModifiers()), "Campo deve ser private: " + campo.getName());
            assertTrue(Modifier.isFinal(campo.getModifiers()), "Campo deve ser final: " + campo.getName());
            String nome = campo.getName().toLowerCase(Locale.ROOT);
            assertFalse(nome.contains("passe") || nome.contains("password") || nome.contains("hash"),
                    "DadosConta não deve expor credenciais: " + campo.getName());
        }
        
        for (Method metodo : classe.getDeclaredMethods()) {
            String nome = metodo.getName().toLowerCase(Locale.ROOT);
            assertFalse(nome.startsWith("set"), "DadosConta não deve ter setters: " + metodo.getName());
            boolean ehHashCode = "hashCode".equals(metodo.getName());
            assertFalse(nome.contains("passe") || nome.contains("password")
                    || (!ehHashCode && nome.contains("hash")),
                    "DadosConta não deve expor credenciais: " + metodo.getName());
        }

        GestaoContasService.DadosConta d1 = servico.criarPrimeiroAdministrador(
                "Admin", EMAIL_ADMIN, "123456789", PASSE);
        GestaoContasService.DadosConta d2 = new GestaoContasService.DadosConta(
                d1.getId(), d1.getNome(), d1.getEmail(), d1.getNif(), d1.getTipo(),
                d1.isAtivo(), d1.isBloqueado(), d1.isBloqueioAdministrativo(),
                d1.getDataBloqueio(), d1.getDataRegisto(), d1.getUltimoLogin());
        assertEquals(d1, d2);
        assertEquals(d1.hashCode(), d2.hashCode());
        assertNotNull(d1.toString());
        assertFalse(d1.toString().contains(PASSE));
    }

    // ---------- 11. Interoperabilidade com AgregadoService ----------

    @Test
    void agregadoServiceCriadoAposAdministradoresEAdultosSincronizaNormalmente() {
        Sessao sessaoAdmin = bootstrapEIniciarSessaoAdmin();
        servico.criarConta(sessaoAdmin, "Admin Dois", "admin2@gestao.pt", null, PASSE, tipoAdministrador);
        servico.criarConta(sessaoAdmin, "Ana Adulto", "ana@gestao.pt", null, PASSE, tipoAdulto);
        AuthService.ResultadoRegisto registoBruno = authService.registarConta("Bruno Adulto", "bruno@gestao.pt", PASSE);

        assertEquals(4, authService.listarUtilizadores().size());
        assertEquals(2, authService.listarAgregados().size());
        assertEquals(2, authService.listarMembros().size());

        AgregadoService agregadoService = assertDoesNotThrow(
                () -> new AgregadoService(authService, papelGestor, estadoAtivo, relogio));

        Utilizador admin1 = authService.procurarPorEmail(EMAIL_ADMIN).orElseThrow();
        Utilizador admin2 = authService.procurarPorEmail("admin2@gestao.pt").orElseThrow();
        Utilizador ana = authService.procurarPorEmail("ana@gestao.pt").orElseThrow();
        Utilizador bruno = registoBruno.getUtilizador();

        Optional<Agregado> indAna = agregadoService.consultarAgregadoIndividual(ana);
        assertTrue(indAna.isPresent());
        assertEquals("Agregado de Ana Adulto", indAna.get().getNome());

        Optional<Agregado> indBruno = agregadoService.consultarAgregadoIndividual(bruno);
        assertTrue(indBruno.isPresent());
        assertEquals("Agregado de Bruno Adulto", indBruno.get().getNome());

        AgregadoService.ResultadoCriacaoAgregado partilhadoAna = agregadoService.criarAgregado(ana, "Casa Ana");
        assertFalse(partilhadoAna.isIndividual());
        assertEquals("Casa Ana", partilhadoAna.getAgregado().getNome());
        assertEquals(2, agregadoService.listarAgregadosDoUtilizador(ana).size());

        AgregadoService.ResultadoCriacaoAgregado partilhadoBruno = agregadoService.criarAgregado(bruno, "Ferias Bruno");
        assertFalse(partilhadoBruno.isIndividual());
        assertEquals(2, agregadoService.listarAgregadosDoUtilizador(bruno).size());

        assertTrue(agregadoService.consultarAgregadoIndividual(admin1).isEmpty());
        assertTrue(agregadoService.consultarAgregadoIndividual(admin2).isEmpty());
        assertTrue(agregadoService.listarAgregadosDoUtilizador(admin1).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> agregadoService.criarAgregado(admin1, "Agregado Admin 1"));
        assertThrows(IllegalArgumentException.class, () -> agregadoService.criarAgregado(admin2, "Agregado Admin 2"));
    }

    @Test
    void despromocaoAdministradorParaAdultoComIndicesDesalinhadosSincronizaComAgregadoService() {
        Sessao sessaoAdmin1 = bootstrapEIniciarSessaoAdmin();
        AuthService.ResultadoRegisto registoEva = authService.registarConta("Eva Silva", "eva@gestao.pt", PASSE);

        Utilizador admin1 = authService.procurarPorEmail(EMAIL_ADMIN).orElseThrow();
        Utilizador eva = registoEva.getUtilizador();

        servico.alterarTipoUtilizador(sessaoAdmin1, "eva@gestao.pt", tipoAdministrador);
        authService.terminarSessao();

        Sessao sessaoEva = authService.iniciarSessao("eva@gestao.pt", PASSE);
        servico.alterarTipoUtilizador(sessaoEva, EMAIL_ADMIN, tipoAdulto);

        // Índices propositadamente trocados entre utilizadores ([admin1, eva]) e membros ([eva, admin1])
        assertSame(admin1, authService.listarUtilizadores().get(0));
        assertSame(eva, authService.listarUtilizadores().get(1));
        assertSame(eva, authService.listarMembros().get(0).getUtilizador());
        assertSame(admin1, authService.listarMembros().get(1).getUtilizador());

        AgregadoService agregadoService = assertDoesNotThrow(
                () -> new AgregadoService(authService, papelGestor, estadoAtivo, relogio));

        Optional<Agregado> indAdmin1 = agregadoService.consultarAgregadoIndividual(admin1);
        assertTrue(indAdmin1.isPresent());
        assertEquals("Agregado de Admin Principal", indAdmin1.get().getNome());

        AgregadoService.ResultadoCriacaoAgregado partilhado = agregadoService.criarAgregado(admin1, "Familia Principal");
        assertFalse(partilhado.isIndividual());
        assertEquals("Familia Principal", partilhado.getAgregado().getNome());
        assertEquals(2, agregadoService.listarAgregadosDoUtilizador(admin1).size());
    }

    @Test
    void agregadoServiceInstanciadoAntesDeCriarAdministradoresMantemOperacoesParaAdultos() {
        AuthService.ResultadoRegisto registoClara = authService.registarConta("Clara Gomes", "clara@gestao.pt", PASSE);
        Utilizador clara = registoClara.getUtilizador();

        AgregadoService agregadoService = new AgregadoService(authService, papelGestor, estadoAtivo, relogio);

        Sessao sessaoAdmin = bootstrapEIniciarSessaoAdmin();
        servico.criarConta(sessaoAdmin, "Admin Extra", "admin.extra@gestao.pt", null, PASSE, tipoAdministrador);
        servico.criarConta(sessaoAdmin, "Diogo Adulto", "diogo@gestao.pt", null, PASSE, tipoAdulto);

        Utilizador diogo = authService.procurarPorEmail("diogo@gestao.pt").orElseThrow();
        Utilizador admin1 = authService.procurarPorEmail(EMAIL_ADMIN).orElseThrow();

        assertEquals(1, agregadoService.listarAgregadosDoUtilizador(clara).size());
        assertTrue(agregadoService.consultarAgregadoIndividual(clara).isPresent());
        AgregadoService.ResultadoCriacaoAgregado casaClara = agregadoService.criarAgregado(clara, "Casa Clara");
        assertFalse(casaClara.isIndividual());
        assertEquals(2, agregadoService.listarAgregadosDoUtilizador(clara).size());

        assertEquals(1, agregadoService.listarAgregadosDoUtilizador(diogo).size());
        assertTrue(agregadoService.consultarAgregadoIndividual(diogo).isPresent());
        AgregadoService.ResultadoCriacaoAgregado casaDiogo = agregadoService.criarAgregado(diogo, "Casa Diogo");
        assertFalse(casaDiogo.isIndividual());
        assertEquals(2, agregadoService.listarAgregadosDoUtilizador(diogo).size());

        assertTrue(agregadoService.consultarAgregadoIndividual(admin1).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> agregadoService.criarAgregado(admin1, "Agregado Admin"));
    }

    @Test
    void promocaoAdultoParaAdministradorAntesDaSincronizacaoNaoQuebraOutrosERecuperaAcessoAoDespromover() {
        Sessao sessaoAdmin = bootstrapEIniciarSessaoAdmin();
        AuthService.ResultadoRegisto registoInes = authService.registarConta("Ines Costa", "ines@gestao.pt", PASSE);
        AuthService.ResultadoRegisto registoMarco = authService.registarConta("Marco Reis", "marco@gestao.pt", PASSE);

        Utilizador ines = registoInes.getUtilizador();
        Utilizador marco = registoMarco.getUtilizador();

        servico.alterarTipoUtilizador(sessaoAdmin, "ines@gestao.pt", tipoAdministrador);

        AgregadoService agregadoService = assertDoesNotThrow(
                () -> new AgregadoService(authService, papelGestor, estadoAtivo, relogio));

        Optional<Agregado> indMarco = agregadoService.consultarAgregadoIndividual(marco);
        assertTrue(indMarco.isPresent());
        assertEquals("Agregado de Marco Reis", indMarco.get().getNome());
        AgregadoService.ResultadoCriacaoAgregado partilhadoMarco = agregadoService.criarAgregado(marco, "Casa Marco");
        assertFalse(partilhadoMarco.isIndividual());
        assertEquals(2, agregadoService.listarAgregadosDoUtilizador(marco).size());

        assertThrows(IllegalArgumentException.class, () -> agregadoService.criarAgregado(ines, "Invalido"));

        int agregadosAuthAntes = authService.listarAgregados().size();
        int membrosAuthAntes = authService.listarMembros().size();

        servico.alterarTipoUtilizador(sessaoAdmin, "ines@gestao.pt", tipoAdulto);

        assertEquals(agregadosAuthAntes, authService.listarAgregados().size());
        assertEquals(membrosAuthAntes, authService.listarMembros().size());

        Optional<Agregado> indInes = agregadoService.consultarAgregadoIndividual(ines);
        assertTrue(indInes.isPresent());
        assertEquals("Agregado de Ines Costa", indInes.get().getNome());
        assertEquals(1, agregadoService.listarAgregadosDoUtilizador(ines).size());

        AgregadoService.ResultadoCriacaoAgregado partilhadoInes = agregadoService.criarAgregado(ines, "Casa Ines");
        assertFalse(partilhadoInes.isIndividual());
        assertEquals(2, agregadoService.listarAgregadosDoUtilizador(ines).size());
    }

    /** Relógio de teste com avanço manual. */
    private static final class MutableClock extends Clock {
        private Instant agora;

        MutableClock(Instant inicio) {
            this.agora = inicio;
        }

        void avancar(Duration d) {
            agora = agora.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return agora;
        }
    }
}
