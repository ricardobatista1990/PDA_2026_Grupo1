package com.gestaofinanceira.service;

import com.gestaofinanceira.model.ValidacaoId;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.model.convite.EstadoConvite;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.membro.TipoTrabalhador;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.AgregadoService.DetalheAgregado;
import com.gestaofinanceira.service.AgregadoService.DetalheMembro;
import com.gestaofinanceira.service.AgregadoService.ResultadoCriacaoAgregado;
import com.gestaofinanceira.service.AuthService.ResultadoRegisto;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Suíte de testes unitários JUnit 5 para {@link AgregadoService} (D05 + D07 · PK6 · UC42, UC45–51),
 * sem dependências externas nem base de dados.
 */
class AgregadoServiceTest {

    private static final Instant INSTANTE_BASE = Instant.parse("2026-04-10T10:00:00Z");
    private static final LocalDateTime DATA_BASE = LocalDateTime.ofInstant(INSTANTE_BASE, ZoneOffset.UTC);

    private Clock relogio;
    private TipoUtilizador tipoAdulto;
    private TipoUtilizador tipoCrianca;
    private TipoUtilizador tipoAdmin;
    private PapelAgregado papelGestor;
    private PapelAgregado papelMembro;
    private PapelAgregado papelCrianca;
    private EstadoParticipacao estadoAtivo;
    private EstadoParticipacao estadoPendente;
    private EstadoParticipacao estadoSaiu;
    private EstadoParticipacao estadoRemovido;
    private EstadoConvite estadoConvitePendente;
    private EstadoConvite estadoConviteAceite;
    private TipoTrabalhador tipoContaOutrem;

    private AuthService authService;
    private AgregadoService agregadoService;

    @BeforeEach
    void configurarCenario() {
        relogio = Clock.fixed(INSTANTE_BASE, ZoneOffset.UTC);
        tipoAdulto = new TipoUtilizador(1L, TipoUtilizador.DESIGNACAO_ADULTO, "Utilizador adulto", true);
        tipoCrianca = new TipoUtilizador(2L, TipoUtilizador.DESIGNACAO_CRIANCA, "Utilizador criança", true);
        tipoAdmin = new TipoUtilizador(3L, TipoUtilizador.DESIGNACAO_ADMINISTRADOR, "Administrador do sistema", true);

        papelGestor = new PapelAgregado(1L, PapelAgregado.GESTOR, "Gestor do agregado");
        papelMembro = new PapelAgregado(2L, PapelAgregado.MEMBRO, "Membro adulto do agregado");
        papelCrianca = new PapelAgregado(3L, PapelAgregado.CRIANCA, "Criança do agregado");

        estadoAtivo = new EstadoParticipacao(1L, EstadoParticipacao.DESIGNACAO_ATIVA, "Participação ativa");
        estadoPendente = new EstadoParticipacao(2L, EstadoParticipacao.DESIGNACAO_PENDENTE, "Participação pendente");
        estadoSaiu = new EstadoParticipacao(3L, EstadoParticipacao.DESIGNACAO_SAIU, "Membro saiu");
        estadoRemovido = new EstadoParticipacao(4L, EstadoParticipacao.DESIGNACAO_REMOVIDO, "Membro removido");

        estadoConvitePendente = new EstadoConvite(1L, EstadoConvite.PENDENTE, "Convite pendente", true);
        estadoConviteAceite = new EstadoConvite(2L, EstadoConvite.ACEITE, "Convite aceite", true);
        tipoContaOutrem = new TipoTrabalhador(1L, TipoTrabalhador.DESIGNACAO_CONTA_OUTREM, "Por conta de outrem");

        authService = new AuthService(tipoAdulto, papelGestor, estadoAtivo, relogio);
        agregadoService = new AgregadoService(authService, papelGestor, estadoAtivo, relogio);
    }

    private static void verificarSemCredenciais(Membro membro, String hashProibido) {
        assertNotNull(membro);
        Utilizador utilizador = membro.getUtilizador();
        assertNotNull(utilizador);
        assertNull(utilizador.getPalavraPasse(), "A cópia de Utilizador nunca pode expor palavraPasse.");
        assertFalse(utilizador.toString().contains("pbkdf2_sha256"),
                "toString() do Utilizador não pode conter hash.");
        assertFalse(membro.toString().contains("pbkdf2_sha256"),
                "toString() do Membro não pode conter hash.");
        if (hashProibido != null) {
            assertFalse(utilizador.toString().contains(hashProibido));
            assertFalse(membro.toString().contains(hashProibido));
        }
    }

    private Utilizador criarCrianca(Long id, String nome, String email) {
        return new Utilizador(
                id,
                tipoCrianca,
                nome,
                email,
                null,
                "pbkdf2_sha256$100000$c2FsdA==$aGFzaA==",
                DATA_BASE,
                null,
                0,
                false,
                null,
                true
        );
    }

    private Utilizador criarAdministrador(Long id, String nome, String email) {
        return new Utilizador(
                id,
                tipoAdmin,
                nome,
                email,
                null,
                "pbkdf2_sha256$100000$YWRtaW5zYWx0$YWRtaW5oYXNo",
                DATA_BASE,
                null,
                0,
                false,
                null,
                true
        );
    }

    // =========================================================================
    // 1. Confidencialidade e autorização (revisão de segurança do PR)
    // =========================================================================

    @Nested
    @DisplayName("Confidencialidade e autorização da API pública")
    class ConfidencialidadeEAutorizacaoTests {

        @Test
        @DisplayName("Nenhum método público nem DTO expõe palavraPasse (hash PBKDF2) nos Membros devolvidos")
        void nenhumResultadoExpoeCredenciais() {
            ResultadoRegisto regGestor = authService.registarConta(
                    "Ana Gestora", "ana@exemplo.pt", "123456789", "SegredoForte123!");
            ResultadoRegisto regMembro = authService.registarConta(
                    "Bruno Membro", "bruno@exemplo.pt", "987654321", "OutraSenhaForte1!");
            Utilizador gestorCanonico = regGestor.getUtilizador();
            Utilizador membroCanonico = regMembro.getUtilizador();
            String hashGestor = gestorCanonico.getPalavraPasse();
            String hashMembro = membroCanonico.getPalavraPasse();
            assertNotNull(hashGestor);
            assertTrue(hashGestor.startsWith("pbkdf2_sha256$"));

            ResultadoCriacaoAgregado criacao = agregadoService.criarAgregado(gestorCanonico, "Casa Silva");
            verificarSemCredenciais(criacao.getMembroGestor(), hashGestor);
            assertFalse(criacao.toString().contains(hashGestor));

            Agregado agregadoComId = agregadoService.atribuirIdAgregado(criacao.getAgregado(), 10L);
            Membro gestorComId = agregadoService.atribuirIdMembro(criacao.getMembroGestor(), 100L);
            verificarSemCredenciais(gestorComId, hashGestor);

            Membro entradaMembro = new Membro(
                    101L,
                    membroCanonico,
                    agregadoComId,
                    papelMembro,
                    estadoAtivo,
                    null,
                    tipoContaOutrem,
                    new BigDecimal("1500.00"),
                    DATA_BASE,
                    null
            );
            Membro membroRegistado = agregadoService.registarMembro(entradaMembro);
            verificarSemCredenciais(membroRegistado, hashMembro);

            Membro gestorViaConsulta = agregadoService.obterGestorAtivo(agregadoComId, gestorCanonico);
            verificarSemCredenciais(gestorViaConsulta, hashGestor);
            Membro gestorViaOutroMembro = agregadoService.obterGestorAtivo(agregadoComId, membroCanonico);
            verificarSemCredenciais(gestorViaOutroMembro, hashGestor);

            DetalheAgregado detalhe = agregadoService.consultarAgregado(agregadoComId, membroCanonico);
            verificarSemCredenciais(detalhe.getGestorAtivo(), hashGestor);
            assertEquals(2, detalhe.getMembrosAtivos().size());
            for (Membro membro : detalhe.getMembrosAtivos()) {
                verificarSemCredenciais(membro, hashGestor);
                verificarSemCredenciais(membro, hashMembro);
            }
            assertFalse(detalhe.toString().contains(hashGestor));
            assertFalse(detalhe.toString().contains(hashMembro));

            List<Membro> membrosAtivos = agregadoService.listarMembrosAtivos(agregadoComId, gestorCanonico);
            assertEquals(2, membrosAtivos.size());
            for (Membro membroDaLista : membrosAtivos) {
                verificarSemCredenciais(membroDaLista, hashGestor);
                verificarSemCredenciais(membroDaLista, hashMembro);
            }

            // Construtores públicos dos DTOs também sanitizam Membro com Utilizador que traga hash
            ResultadoCriacaoAgregado dtoCriacaoPublico = new ResultadoCriacaoAgregado(
                    agregadoComId, regGestor.getMembro(), true);
            verificarSemCredenciais(dtoCriacaoPublico.getMembroGestor(), hashGestor);

            DetalheAgregado dtoDetalhePublico = new DetalheAgregado(
                    agregadoComId, regGestor.getMembro(), List.of(regGestor.getMembro(), entradaMembro), false);
            verificarSemCredenciais(dtoDetalhePublico.getGestorAtivo(), hashGestor);
            for (Membro m : dtoDetalhePublico.getMembrosAtivos()) {
                verificarSemCredenciais(m, hashGestor);
                verificarSemCredenciais(m, hashMembro);
            }

            // O Utilizador canónico no AuthService mantém o seu hash PBKDF2 intacto e funcional
            assertEquals(hashGestor, gestorCanonico.getPalavraPasse());
            assertTrue(AuthService.verificarPalavraPasse("SegredoForte123!", gestorCanonico.getPalavraPasse()));
            authService.editarPerfil(gestorCanonico, "SegredoForte123!",
                    "Ana Atualizada", "ana.nova@exemplo.pt", "123456789", null);
            assertEquals("Ana Atualizada", gestorCanonico.getNome());
            assertEquals(hashGestor, gestorCanonico.getPalavraPasse());
        }

        @Test
        @DisplayName("Cópia de Utilizador sem credenciais preserva todos os estados válidos, equals, hashCode e toString")
        void copiaUtilizadorPreservaTodosOsEstadosValidos() {
            Agregado agregado = new Agregado(1L, "Agregado Teste", DATA_BASE, true);

            Utilizador completoBloqueado = new Utilizador(
                    42L,
                    tipoAdulto,
                    "Carlos Bloqueado",
                    "carlos@exemplo.pt",
                    "222333444",
                    "pbkdf2_sha256$100000$c2FsdA==$aGFzaA==",
                    DATA_BASE,
                    DATA_BASE.plusHours(1),
                    5,
                    true,
                    DATA_BASE.plusHours(2),
                    false
            );
            Utilizador semOpcionais = new Utilizador(
                    null,
                    tipoAdulto,
                    "Diana Sem Opcionais",
                    "diana@exemplo.pt",
                    null,
                    "pbkdf2_sha256$100000$c2FsdA==$aGFzaA==",
                    DATA_BASE,
                    null,
                    0,
                    true,
                    null,
                    true
            );
            Utilizador parcial = new Utilizador();

            Membro m1 = new Membro(1L, completoBloqueado, agregado, papelGestor, estadoAtivo,
                    null, null, null, DATA_BASE, null);
            Membro m2 = new Membro(null, semOpcionais, agregado, papelMembro, estadoAtivo,
                    null, null, null, DATA_BASE, null);
            Membro m3 = new Membro();
            m3.setUtilizador(parcial);

            DetalheAgregado detalhe = new DetalheAgregado(agregado, m1, List.of(m1, m2, m3), false);
            List<Membro> copias = detalhe.getMembrosAtivos();

            Utilizador u1 = copias.get(0).getUtilizador();
            assertNull(u1.getPalavraPasse());
            assertEquals(completoBloqueado, u1);
            assertEquals(completoBloqueado.hashCode(), u1.hashCode());
            assertEquals(completoBloqueado.toString(), u1.toString());
            assertEquals(42L, u1.getId());
            assertEquals("222333444", u1.getNif());
            assertEquals(DATA_BASE.plusHours(1), u1.getUltimoLogin());
            assertEquals(5, u1.getTentativasFalhadas());
            assertTrue(u1.isBloqueado());
            assertEquals(DATA_BASE.plusHours(2), u1.getDataBloqueio());
            assertFalse(u1.isAtivo());

            Utilizador u2 = copias.get(1).getUtilizador();
            assertNull(u2.getPalavraPasse());
            assertNull(u2.getId());
            assertNull(u2.getNif());
            assertNull(u2.getUltimoLogin());
            assertTrue(u2.isBloqueado());
            assertNull(u2.getDataBloqueio());
            assertTrue(u2.isAtivo());
            assertEquals(semOpcionais.toString(), u2.toString());

            Utilizador u3 = copias.get(2).getUtilizador();
            assertNull(u3.getPalavraPasse());
            assertNull(u3.getId());
            assertNull(u3.getTipoUtilizador());
            assertNull(u3.getNome());
            assertNull(u3.getEmail());
            assertEquals(parcial.toString(), u3.toString());
        }

        @Test
        @DisplayName("Chamador sem autorização não obtém agregado nem dados/credenciais de membros")
        void chamadorNaoAutorizadoBloqueadoEmTodasAsConsultas() {
            ResultadoRegisto regGestor = authService.registarConta("Gestor", "gestor@exemplo.pt", "SenhaSegura1!");
            ResultadoRegisto regOutro = authService.registarConta("Outro", "outro@exemplo.pt", "SenhaSegura2!");
            ResultadoRegisto regPendente = authService.registarConta("Pendente", "pendente@exemplo.pt", "SenhaSegura3!");
            ResultadoRegisto regSaiu = authService.registarConta("Saiu", "saiu@exemplo.pt", "SenhaSegura4!");
            ResultadoRegisto regRemovido = authService.registarConta("Removido", "removido@exemplo.pt", "SenhaSegura5!");
            Utilizador criancaInativa = criarCrianca(null, "Inativo", "inativo@exemplo.pt");
            ResultadoRegisto regBloqueado = authService.registarConta("Bloqueado", "bloqueado@exemplo.pt", "SenhaSegura7!");

            ResultadoCriacaoAgregado criacao = agregadoService.criarAgregado(regGestor.getUtilizador(), "Família Privada");
            Agregado agregado = agregadoService.atribuirIdAgregado(criacao.getAgregado(), 50L);

            agregadoService.registarMembro(new Membro(null, regPendente.getUtilizador(), agregado,
                    papelMembro, estadoPendente, null, null, null, DATA_BASE, null));
            agregadoService.registarMembro(new Membro(null, regSaiu.getUtilizador(), agregado,
                    papelMembro, estadoSaiu, null, null, null, DATA_BASE, DATA_BASE.plusDays(1)));
            agregadoService.registarMembro(new Membro(null, regRemovido.getUtilizador(), agregado,
                    papelMembro, estadoRemovido, null, null, null, DATA_BASE, DATA_BASE.plusDays(2)));
            agregadoService.registarMembro(new Membro(null, criancaInativa, agregado,
                    papelCrianca, estadoAtivo, null, null, null, DATA_BASE, null));
            agregadoService.registarMembro(new Membro(null, regBloqueado.getUtilizador(), agregado,
                    papelMembro, estadoAtivo, null, null, null, DATA_BASE, null));

            criancaInativa.desativar();
            regBloqueado.getUtilizador().bloquear(DATA_BASE);

            Utilizador externo = new Utilizador(999L, tipoAdulto, "Externo", "externo@exemplo.pt",
                    null, "pbkdf2_sha256$100000$c2FsdA==$aGFzaA==", DATA_BASE, null, 0, false, null, true);
            Utilizador admin = criarAdministrador(888L, "Admin", "admin@exemplo.pt");

            // Solicitantes confiáveis e ativos sem participação ativa -> procurarPorId devolve Optional.empty() (sem enumeração de IDs)
            List<Utilizador> semAcessoConfiaveis = List.of(
                    regOutro.getUtilizador(),
                    regPendente.getUtilizador(),
                    regSaiu.getUtilizador(),
                    regRemovido.getUtilizador()
            );
            for (Utilizador solicitante : semAcessoConfiaveis) {
                assertTrue(agregadoService.procurarPorId(50L, solicitante).isEmpty(),
                        "procurarPorId deve devolver vazio para " + solicitante.getEmail());
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.obterGestorAtivo(agregado, solicitante),
                        "obterGestorAtivo deve rejeitar " + solicitante.getEmail());
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.consultarAgregado(agregado, solicitante),
                        "consultarAgregado deve rejeitar " + solicitante.getEmail());
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.listarMembrosAtivos(agregado, solicitante),
                        "listarMembrosAtivos deve rejeitar " + solicitante.getEmail());
            }

            // Identidades externas / não registadas neste serviço -> IllegalStateException em todas as consultas
            for (Utilizador naoConfiavel : List.of(externo, admin)) {
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.procurarPorId(50L, naoConfiavel),
                        "procurarPorId deve rejeitar identidade não confiável " + naoConfiavel.getEmail());
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.obterGestorAtivo(agregado, naoConfiavel),
                        "obterGestorAtivo deve rejeitar identidade não confiável " + naoConfiavel.getEmail());
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.consultarAgregado(agregado, naoConfiavel),
                        "consultarAgregado deve rejeitar identidade não confiável " + naoConfiavel.getEmail());
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.listarMembrosAtivos(agregado, naoConfiavel),
                        "listarMembrosAtivos deve rejeitar identidade não confiável " + naoConfiavel.getEmail());
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.listarAgregadosDoUtilizador(naoConfiavel),
                        "listarAgregadosDoUtilizador deve rejeitar identidade não confiável " + naoConfiavel.getEmail());
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.listarAgregadosGeridosPor(naoConfiavel),
                        "listarAgregadosGeridosPor deve rejeitar identidade não confiável " + naoConfiavel.getEmail());
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.consultarAgregadoIndividual(naoConfiavel),
                        "consultarAgregadoIndividual deve rejeitar identidade não confiável " + naoConfiavel.getEmail());
            }

            // Contas inativa e bloqueada (mesmo tendo participação ativa) -> IllegalStateException em tudo
            for (Utilizador contaIndisponivel : List.of(criancaInativa, regBloqueado.getUtilizador())) {
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.procurarPorId(50L, contaIndisponivel));
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.obterGestorAtivo(agregado, contaIndisponivel));
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.consultarAgregado(agregado, contaIndisponivel));
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.listarMembrosAtivos(agregado, contaIndisponivel));
            }

            // Solicitante nulo e ID inválido -> IllegalArgumentException
            assertThrows(IllegalArgumentException.class, () -> agregadoService.procurarPorId(50L, null));
            assertThrows(IllegalArgumentException.class, () -> agregadoService.procurarPorId(null, regGestor.getUtilizador()));
            assertThrows(IllegalArgumentException.class, () -> agregadoService.procurarPorId(0L, regGestor.getUtilizador()));
            assertThrows(IllegalArgumentException.class,
                    () -> agregadoService.procurarPorId(ValidacaoId.MAX_INT_UNSIGNED + 1, regGestor.getUtilizador()));
            assertThrows(IllegalArgumentException.class, () -> agregadoService.obterGestorAtivo(agregado, null));
            assertThrows(IllegalArgumentException.class, () -> agregadoService.obterGestorAtivo(null, regGestor.getUtilizador()));

            // Membro autorizado (gestor) acede com sucesso e sem credenciais
            Optional<Agregado> encontrado = agregadoService.procurarPorId(50L, regGestor.getUtilizador());
            assertTrue(encontrado.isPresent());
            assertEquals("Família Privada", encontrado.get().getNome());
            Membro gestor = agregadoService.obterGestorAtivo(agregado, regGestor.getUtilizador());
            verificarSemCredenciais(gestor, regGestor.getUtilizador().getPalavraPasse());
        }

        @Test
        @DisplayName("Contrato público por reflexão: sem sobrecargas sem solicitante e sem estado static mutável")
        void contratoPublicoSemSobrecargasInsegurasESemStaticMutavel() {
            boolean temProcurarComSolicitante = false;
            boolean temObterGestorComSolicitante = false;

            for (Method metodo : AgregadoService.class.getMethods()) {
                if ("procurarPorId".equals(metodo.getName())) {
                    assertEquals(2, metodo.getParameterCount(),
                            "Não pode existir procurarPorId público sem solicitante.");
                    assertEquals(Long.class, metodo.getParameterTypes()[0]);
                    assertEquals(Utilizador.class, metodo.getParameterTypes()[1]);
                    temProcurarComSolicitante = true;
                }
                if ("obterGestorAtivo".equals(metodo.getName())) {
                    assertEquals(2, metodo.getParameterCount(),
                            "Não pode existir obterGestorAtivo público sem solicitante.");
                    assertEquals(Agregado.class, metodo.getParameterTypes()[0]);
                    assertEquals(Utilizador.class, metodo.getParameterTypes()[1]);
                    temObterGestorComSolicitante = true;
                }
            }
            assertTrue(temProcurarComSolicitante, "Deve existir procurarPorId(Long, Utilizador).");
            assertTrue(temObterGestorComSolicitante, "Deve existir obterGestorAtivo(Agregado, Utilizador).");

            for (Field campo : AgregadoService.class.getDeclaredFields()) {
                assertFalse(Modifier.isStatic(campo.getModifiers()),
                        "AgregadoService não deve manter estado static: " + campo.getName());
            }
        }

        @Test
        @DisplayName("Bypass por ID fabricado (gestor, membro adulto e criança) rejeitado em todas as consultas, criarAgregado e registarMembro")
        void utilizadorFabricadoComIdDeMembroRejeitadoEmTodasAsOperacoes() {
            ResultadoRegisto regGestor = authService.registarConta("Ana Gestora", "ana@exemplo.pt", "SenhaForte1!");
            ResultadoRegisto regMembro = authService.registarConta("Bruno Membro", "bruno@exemplo.pt", "SenhaForte2!");
            Utilizador gestor = regGestor.getUtilizador();
            Utilizador membroAdulto = regMembro.getUtilizador();
            gestor.setId(1L);
            membroAdulto.setId(2L);

            ResultadoCriacaoAgregado criacaoPrincipal = agregadoService.criarAgregado(gestor, "Casa Principal");
            Agregado agregado = agregadoService.atribuirIdAgregado(criacaoPrincipal.getAgregado(), 60L);
            ResultadoCriacaoAgregado criacaoSecundaria = agregadoService.criarAgregado(gestor, "Casa Férias");
            Agregado agregadoSecundario = agregadoService.atribuirIdAgregado(criacaoSecundaria.getAgregado(), 61L);

            agregadoService.registarMembro(new Membro(null, membroAdulto, agregado,
                    papelMembro, estadoAtivo, null, null, null, DATA_BASE, null));
            Utilizador crianca = criarCrianca(3L, "Inês Criança", "ines@exemplo.pt");
            agregadoService.registarMembro(new Membro(null, crianca, agregado,
                    papelCrianca, estadoAtivo, null, null, null, DATA_BASE, null));

            // Reprodução exata do bypass: objetos Utilizador novos e ativos com o mesmo ID e dados diferentes
            Utilizador gestorFabricado = new Utilizador(
                    1L, tipoAdulto, "Impostor Gestor", "impostor.gestor@exemplo.pt",
                    null, "pbkdf2_sha256$100000$c2FsdA==$aGFzaA==", DATA_BASE, null, 0, false, null, true);
            Utilizador membroAdultoFabricado = new Utilizador(
                    2L, tipoAdulto, "Impostor Membro", "impostor.membro@exemplo.pt",
                    null, "pbkdf2_sha256$100000$c2FsdA==$aGFzaA==", DATA_BASE, null, 0, false, null, true);
            Utilizador criancaFabricada = criarCrianca(3L, "Impostor Criança", "impostor.crianca@exemplo.pt");
            Utilizador adultoComIdCrianca = new Utilizador(
                    3L, tipoAdulto, "Impostor Adulto Criança", "impostor.adulto.crianca@exemplo.pt",
                    null, "pbkdf2_sha256$100000$c2FsdA==$aGFzaA==", DATA_BASE, null, 0, false, null, true);

            List<Utilizador> fabricados = List.of(
                    gestorFabricado,
                    membroAdultoFabricado,
                    criancaFabricada,
                    adultoComIdCrianca
            );
            for (Utilizador fabricado : fabricados) {
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.consultarAgregado(agregado, fabricado),
                        "consultarAgregado deve rejeitar " + fabricado.getEmail());
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.listarMembrosAtivos(agregado, fabricado),
                        "listarMembrosAtivos deve rejeitar " + fabricado.getEmail());
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.obterGestorAtivo(agregado, fabricado),
                        "obterGestorAtivo deve rejeitar " + fabricado.getEmail());
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.procurarPorId(60L, fabricado),
                        "procurarPorId deve rejeitar " + fabricado.getEmail());
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.listarAgregadosDoUtilizador(fabricado),
                        "listarAgregadosDoUtilizador deve rejeitar " + fabricado.getEmail());
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.listarAgregadosGeridosPor(fabricado),
                        "listarAgregadosGeridosPor deve rejeitar " + fabricado.getEmail());
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.consultarAgregadoIndividual(fabricado),
                        "consultarAgregadoIndividual deve rejeitar " + fabricado.getEmail());
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.criarAgregado(fabricado, "Agregado Indevido"),
                        "criarAgregado deve rejeitar " + fabricado.getEmail());
            }

            // registarMembro rejeita falsificação de identidade por ID (mesmo num agregado onde o real ainda não participa)
            assertThrows(IllegalStateException.class, () -> agregadoService.registarMembro(
                    new Membro(null, gestorFabricado, agregadoSecundario, papelMembro, estadoAtivo,
                            null, null, null, DATA_BASE, null)));
            assertThrows(IllegalStateException.class, () -> agregadoService.registarMembro(
                    new Membro(null, membroAdultoFabricado, agregadoSecundario, papelMembro, estadoAtivo,
                            null, null, null, DATA_BASE, null)));
            assertThrows(IllegalStateException.class, () -> agregadoService.registarMembro(
                    new Membro(null, criancaFabricada, agregadoSecundario, papelCrianca, estadoAtivo,
                            null, null, null, DATA_BASE, null)));
            assertThrows(IllegalStateException.class, () -> agregadoService.registarMembro(
                    new Membro(null, adultoComIdCrianca, agregadoSecundario, papelMembro, estadoAtivo,
                            null, null, null, DATA_BASE, null)));

            // Confirma que as instâncias canónicas continuam a consultar normalmente
            assertEquals(3, agregadoService.consultarAgregado(agregado, gestor).getMembrosAtivos().size());
            assertEquals(3, agregadoService.consultarAgregado(agregado, membroAdulto).getMembrosAtivos().size());
            assertEquals(3, agregadoService.consultarAgregado(agregado, crianca).getMembrosAtivos().size());
        }

        @Test
        @DisplayName("Cópia emitida por outro AgregadoService ou via new DetalheAgregado/ResultadoCriacaoAgregado é rejeitada")
        void copiaDeOutroServicoOuDtoPublicoRejeitada() {
            ResultadoRegisto regGestor = authService.registarConta("Carla", "carla@exemplo.pt", "SenhaForte1!");
            ResultadoRegisto regMembro = authService.registarConta("Diogo", "diogo@exemplo.pt", "SenhaForte2!");
            Utilizador gestor = regGestor.getUtilizador();
            Utilizador membro = regMembro.getUtilizador();

            AgregadoService outroServico = new AgregadoService(authService, papelGestor, estadoAtivo, relogio);

            ResultadoCriacaoAgregado criacao = agregadoService.criarAgregado(gestor, "Casa Carla");
            Agregado agregado = agregadoService.atribuirIdAgregado(criacao.getAgregado(), 70L);
            ResultadoCriacaoAgregado criacaoSecundaria = agregadoService.criarAgregado(gestor, "Casa Secundária");
            Agregado agregadoSecundario = agregadoService.atribuirIdAgregado(criacaoSecundaria.getAgregado(), 71L);
            agregadoService.registarMembro(new Membro(null, membro, agregado,
                    papelMembro, estadoAtivo, null, null, null, DATA_BASE, null));

            // 1) Cópias sem ID (id == null) obtidas de outro AgregadoService e de DTOs públicos
            Utilizador copiaGestorOutroServicoSemId = outroServico
                    .criarAgregado(gestor, "Outro Serviço").getMembroGestor().getUtilizador();
            Utilizador copiaMembroOutroServicoSemId = outroServico
                    .consultarAgregado(regMembro.getAgregado(), membro).getGestorAtivo().getUtilizador();
            Utilizador copiaDetalhePublicoSemId = new DetalheAgregado(
                    agregado, regGestor.getMembro(), List.of(regGestor.getMembro()), false)
                    .getGestorAtivo().getUtilizador();
            Utilizador copiaResultadoPublicoSemId = new ResultadoCriacaoAgregado(
                    agregado, regGestor.getMembro(), false)
                    .getMembroGestor().getUtilizador();

            // 2) Cópias com ID (id != null) obtidas de outro AgregadoService e de DTOs públicos
            gestor.setId(11L);
            membro.setId(12L);
            Utilizador copiaGestorOutroServicoComId = outroServico
                    .consultarAgregado(regGestor.getAgregado(), gestor).getGestorAtivo().getUtilizador();
            Utilizador copiaMembroOutroServicoComId = outroServico
                    .consultarAgregado(regMembro.getAgregado(), membro).getGestorAtivo().getUtilizador();
            Utilizador copiaDetalhePublicoComId = new DetalheAgregado(
                    agregado, regGestor.getMembro(), List.of(regGestor.getMembro()), false)
                    .getGestorAtivo().getUtilizador();

            List<Utilizador> copiasNaoConfiaveis = List.of(
                    copiaGestorOutroServicoSemId,
                    copiaMembroOutroServicoSemId,
                    copiaDetalhePublicoSemId,
                    copiaResultadoPublicoSemId,
                    copiaGestorOutroServicoComId,
                    copiaMembroOutroServicoComId,
                    copiaDetalhePublicoComId
            );

            for (Utilizador copia : copiasNaoConfiaveis) {
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.consultarAgregado(agregado, copia));
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.listarMembrosAtivos(agregado, copia));
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.obterGestorAtivo(agregado, copia));
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.procurarPorId(70L, copia));
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.listarAgregadosDoUtilizador(copia));
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.listarAgregadosGeridosPor(copia));
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.consultarAgregadoIndividual(copia));
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.criarAgregado(copia, "Tentativa Indevida"));
                assertThrows(IllegalStateException.class, () -> agregadoService.registarMembro(
                        new Membro(null, copia, agregadoSecundario, papelMembro, estadoAtivo,
                                null, null, null, DATA_BASE, null)));
            }
        }

        @Test
        @DisplayName("Apenas instâncias canónicas vivas são aceites (inclusive com cópias de Agregado); cópias de Utilizador emitidas são sempre rejeitadas")
        void origensConfiaveisAceitesERespeitamDesativacaoEBloqueio() {
            ResultadoRegisto regGestor = authService.registarConta("Eva", "eva@exemplo.pt", "SenhaForte1!");
            ResultadoRegisto regMembro = authService.registarConta("Filipe", "filipe@exemplo.pt", "SenhaForte2!");
            Utilizador gestor = regGestor.getUtilizador();
            Utilizador membro = regMembro.getUtilizador();
            assertNull(gestor.getId());
            assertNull(membro.getId());

            ResultadoCriacaoAgregado criacao = agregadoService.criarAgregado(gestor, "Casa Eva");
            Agregado ag = agregadoService.atribuirIdAgregado(criacao.getAgregado(), 80L);
            ResultadoCriacaoAgregado criacaoSecundaria = agregadoService.criarAgregado(gestor, "Casa Secundária Eva");
            Agregado agSecundario = agregadoService.atribuirIdAgregado(criacaoSecundaria.getAgregado(), 81L);

            Membro membroAdultoCopiaSemId = agregadoService.registarMembro(new Membro(
                    null, membro, ag, papelMembro, estadoAtivo, null, null, null, DATA_BASE, null));
            Utilizador criancaSemId = criarCrianca(null, "Gabi", "gabi@exemplo.pt");
            Membro criancaCopiaSemId = agregadoService.registarMembro(new Membro(
                    null, criancaSemId, ag, papelCrianca, estadoAtivo, null, null, null, DATA_BASE, null));
            Utilizador criancaComId = criarCrianca(801L, "Hugo", "hugo@exemplo.pt");
            Membro criancaCopiaComId = agregadoService.registarMembro(new Membro(
                    null, criancaComId, ag, papelCrianca, estadoAtivo, null, null, null, DATA_BASE, null));

            Utilizador copiaGestorSemId = criacao.getMembroGestor().getUtilizador();
            Utilizador copiaMembroSemId = membroAdultoCopiaSemId.getUtilizador();
            Utilizador copiaCriancaSemId = criancaCopiaSemId.getUtilizador();
            Utilizador copiaCriancaComId = criancaCopiaComId.getUtilizador();
            Utilizador copiaGestorAtribuirId = agregadoService
                    .atribuirIdMembro(criacao.getMembroGestor(), 810L).getUtilizador();

            // 1) Todas as instâncias canónicas vivas funcionam (inclusive com cópias de Agregado)
            for (Utilizador canonico : List.of(gestor, membro, criancaSemId, criancaComId)) {
                assertEquals(4, agregadoService.consultarAgregado(ag, canonico).getMembrosAtivos().size());
                assertEquals(4, agregadoService.listarMembrosAtivos(ag, canonico).size());
                assertEquals("Eva", agregadoService.obterGestorAtivo(ag, canonico).getUtilizador().getNome());
                assertTrue(agregadoService.procurarPorId(80L, canonico).isPresent());
                assertFalse(agregadoService.listarAgregadosDoUtilizador(canonico).isEmpty());
                assertNotNull(agregadoService.listarAgregadosGeridosPor(canonico));
            }
            assertTrue(agregadoService.consultarAgregadoIndividual(gestor).isPresent());
            assertTrue(agregadoService.consultarAgregadoIndividual(membro).isPresent());
            assertTrue(agregadoService.consultarAgregadoIndividual(criancaSemId).isEmpty());

            // 2) Atribuir IDs aos canónicos e obter novas cópias com id != null
            gestor.setId(800L);
            membro.setId(802L);
            Utilizador copiaGestorComId = agregadoService.obterGestorAtivo(ag, gestor).getUtilizador();
            assertEquals(800L, copiaGestorComId.getId());
            Utilizador copiaMembroComId = agregadoService.listarMembrosAtivos(ag, gestor).stream()
                    .map(Membro::getUtilizador)
                    .filter(utilizador -> "filipe@exemplo.pt".equals(utilizador.getEmail()))
                    .findFirst()
                    .orElseThrow();
            assertEquals(802L, copiaMembroComId.getId());

            // Canónicos continuam a funcionar com IDs atribuídos e cópia de Agregado
            assertEquals(4, agregadoService.consultarAgregado(ag, gestor).getMembrosAtivos().size());
            assertEquals(4, agregadoService.consultarAgregado(ag, membro).getMembrosAtivos().size());
            assertTrue(agregadoService.procurarPorId(80L, gestor).isPresent());
            assertTrue(agregadoService.procurarPorId(80L, membro).isPresent());
            assertTrue(agregadoService.consultarAgregadoIndividual(gestor).isPresent());
            assertEquals("Casa Canónica",
                    agregadoService.criarAgregado(gestor, "Casa Canónica").getAgregado().getNome());

            // Cópia emitida de Utilizador (com ou sem ID, adulto ou criança) é SEMPRE rejeitada
            for (Utilizador copiaEmitida : List.of(copiaGestorSemId, copiaGestorAtribuirId, copiaGestorComId,
                    copiaMembroSemId, copiaMembroComId, copiaCriancaSemId, copiaCriancaComId)) {
                assertThrows(IllegalStateException.class, () -> agregadoService.consultarAgregado(ag, copiaEmitida));
                assertThrows(IllegalStateException.class, () -> agregadoService.listarMembrosAtivos(ag, copiaEmitida));
                assertThrows(IllegalStateException.class, () -> agregadoService.obterGestorAtivo(ag, copiaEmitida));
                assertThrows(IllegalStateException.class, () -> agregadoService.procurarPorId(80L, copiaEmitida));
                assertThrows(IllegalStateException.class, () -> agregadoService.listarAgregadosDoUtilizador(copiaEmitida));
                assertThrows(IllegalStateException.class, () -> agregadoService.listarAgregadosGeridosPor(copiaEmitida));
                assertThrows(IllegalStateException.class, () -> agregadoService.consultarAgregadoIndividual(copiaEmitida));
                assertThrows(IllegalStateException.class, () -> agregadoService.criarAgregado(copiaEmitida, "Indevido"));
                PapelAgregado papelCompat = TipoUtilizador.DESIGNACAO_CRIANCA.equalsIgnoreCase(
                        copiaEmitida.getTipoUtilizador().getDesignacao()) ? papelCrianca : papelMembro;
                assertThrows(IllegalStateException.class, () -> agregadoService.registarMembro(
                        new Membro(null, copiaEmitida, agSecundario, papelCompat, estadoAtivo,
                                null, null, null, DATA_BASE, null)));
            }

            // 3) Bloquear conta canónica adulta -> canónico (e cópias) são rejeitados
            gestor.bloquear(DATA_BASE);
            for (Utilizador refGestor : List.of(gestor, copiaGestorSemId, copiaGestorComId)) {
                assertThrows(IllegalStateException.class, () -> agregadoService.consultarAgregado(ag, refGestor));
                assertThrows(IllegalStateException.class, () -> agregadoService.listarMembrosAtivos(ag, refGestor));
                assertThrows(IllegalStateException.class, () -> agregadoService.obterGestorAtivo(ag, refGestor));
                assertThrows(IllegalStateException.class, () -> agregadoService.procurarPorId(80L, refGestor));
                assertThrows(IllegalStateException.class, () -> agregadoService.listarAgregadosDoUtilizador(refGestor));
                assertThrows(IllegalStateException.class, () -> agregadoService.listarAgregadosGeridosPor(refGestor));
                assertThrows(IllegalStateException.class, () -> agregadoService.consultarAgregadoIndividual(refGestor));
                assertThrows(IllegalStateException.class, () -> agregadoService.criarAgregado(refGestor, "Bloqueado"));
            }

            // O bloqueio é reversível. A desativação da conta é definitiva.
            criancaSemId.bloquear(DATA_BASE);
            for (Utilizador refCrianca : List.of(criancaSemId, copiaCriancaSemId)) {
                assertThrows(IllegalStateException.class, () -> agregadoService.consultarAgregado(ag, refCrianca));
                assertThrows(IllegalStateException.class, () -> agregadoService.procurarPorId(80L, refCrianca));
            }
            criancaSemId.desbloquear();
            criancaSemId.desativar();
            assertThrows(IllegalStateException.class, () -> criancaSemId.setAtivo(true));
            assertFalse(criancaSemId.isAtivo());
            for (Utilizador refCrianca : List.of(criancaSemId, copiaCriancaSemId)) {
                assertThrows(IllegalStateException.class, () -> agregadoService.consultarAgregado(ag, refCrianca));
                assertThrows(IllegalStateException.class, () -> agregadoService.listarMembrosAtivos(ag, refCrianca));
                assertThrows(IllegalStateException.class, () -> agregadoService.obterGestorAtivo(ag, refCrianca));
                assertThrows(IllegalStateException.class, () -> agregadoService.procurarPorId(80L, refCrianca));
                assertThrows(IllegalStateException.class, () -> agregadoService.listarAgregadosDoUtilizador(refCrianca));
                assertThrows(IllegalStateException.class, () -> agregadoService.listarAgregadosGeridosPor(refCrianca));
                assertThrows(IllegalStateException.class, () -> agregadoService.consultarAgregadoIndividual(refCrianca));
            }
        }

        @Test
        @DisplayName("Ataque por escalonamento de privilégios: membro ativo extrai getUtilizador() do gestor e de membros via leitura e é bloqueado em todas as operações")
        void membroNaoConsegueEscalarPrivilegiosComCopiaDeUtilizadorExtraidaDeLeitura() {
            ResultadoRegisto regAna = authService.registarConta("Ana Gestora", "ana.ataque@exemplo.pt", "SenhaForte1!");
            ResultadoRegisto regBruno = authService.registarConta("Bruno Membro", "bruno.ataque@exemplo.pt", "SenhaForte2!");
            ResultadoRegisto regCarla = authService.registarConta("Carla Membro", "carla.ataque@exemplo.pt", "SenhaForte3!");
            Utilizador ana = regAna.getUtilizador();
            Utilizador bruno = regBruno.getUtilizador();
            Utilizador carla = regCarla.getUtilizador();
            Utilizador criancaSemId = criarCrianca(null, "Inês Criança", "ines.ataque@exemplo.pt");

            ResultadoCriacaoAgregado criacaoCasa = agregadoService.criarAgregado(ana, "Casa");
            Agregado casa = agregadoService.atribuirIdAgregado(criacaoCasa.getAgregado(), 90L);
            ResultadoCriacaoAgregado criacaoSecundaria = agregadoService.criarAgregado(ana, "Casa Privada Ana");
            Agregado casaPrivada = agregadoService.atribuirIdAgregado(criacaoSecundaria.getAgregado(), 91L);

            agregadoService.registarMembro(new Membro(
                    null, bruno, casa, papelMembro, estadoAtivo, null, null, null, DATA_BASE, null));
            agregadoService.registarMembro(new Membro(
                    null, carla, casa, papelMembro, estadoAtivo, null, null, null, DATA_BASE, null));
            agregadoService.registarMembro(new Membro(
                    null, criancaSemId, casa, papelCrianca, estadoAtivo, null, null, null, DATA_BASE, null));

            int totalAgregadosAnaAntes = agregadoService.listarAgregadosDoUtilizador(ana).size();
            int totalGeridosAnaAntes = agregadoService.listarAgregadosGeridosPor(ana).size();

            // Bruno (membro ativo) obtém cópias de leitura através dos 3 métodos de consulta do agregado
            Membro gestorLido = agregadoService.obterGestorAtivo(casa, bruno);
            DetalheAgregado detalheLido = agregadoService.consultarAgregado(casa, bruno);
            List<Membro> membrosLidos = agregadoService.listarMembrosAtivos(casa, bruno);

            Utilizador copiaAnaObterGestor = gestorLido.getUtilizador();
            Utilizador copiaAnaDetalheGestor = detalheLido.getGestorAtivo().getUtilizador();
            Utilizador copiaAnaDetalheMembros = detalheLido.getMembrosAtivos().stream()
                    .map(Membro::getUtilizador)
                    .filter(utilizador -> "ana.ataque@exemplo.pt".equals(utilizador.getEmail()))
                    .findFirst()
                    .orElseThrow();
            Utilizador copiaAnaListarMembros = membrosLidos.stream()
                    .map(Membro::getUtilizador)
                    .filter(u -> "ana.ataque@exemplo.pt".equals(u.getEmail()))
                    .findFirst()
                    .orElseThrow();

            Utilizador copiaBrunoDetalhe = detalheLido.getMembrosAtivos().stream()
                    .map(Membro::getUtilizador)
                    .filter(u -> "bruno.ataque@exemplo.pt".equals(u.getEmail()))
                    .findFirst()
                    .orElseThrow();
            Utilizador copiaBrunoListar = membrosLidos.stream()
                    .map(Membro::getUtilizador)
                    .filter(u -> "bruno.ataque@exemplo.pt".equals(u.getEmail()))
                    .findFirst()
                    .orElseThrow();

            Utilizador copiaCarlaDetalhe = detalheLido.getMembrosAtivos().stream()
                    .map(Membro::getUtilizador)
                    .filter(u -> "carla.ataque@exemplo.pt".equals(u.getEmail()))
                    .findFirst()
                    .orElseThrow();
            Utilizador copiaCriancaDetalhe = detalheLido.getMembrosAtivos().stream()
                    .map(Membro::getUtilizador)
                    .filter(u -> "ines.ataque@exemplo.pt".equals(u.getEmail()))
                    .findFirst()
                    .orElseThrow();
            Utilizador copiaCriancaListar = membrosLidos.stream()
                    .map(Membro::getUtilizador)
                    .filter(u -> "ines.ataque@exemplo.pt".equals(u.getEmail()))
                    .findFirst()
                    .orElseThrow();

            List<Utilizador> copiasExtraidas = List.of(
                    copiaAnaObterGestor,
                    copiaAnaDetalheGestor,
                    copiaAnaDetalheMembros,
                    copiaAnaListarMembros,
                    copiaBrunoDetalhe,
                    copiaBrunoListar,
                    copiaCarlaDetalhe,
                    copiaCriancaDetalhe,
                    copiaCriancaListar
            );

            for (Utilizador copia : copiasExtraidas) {
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.criarAgregado(copia, "Agregado em Nome de Outro"));
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.consultarAgregadoIndividual(copia));
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.listarAgregadosDoUtilizador(copia));
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.listarAgregadosGeridosPor(copia));
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.consultarAgregado(casa, copia));
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.listarMembrosAtivos(casa, copia));
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.obterGestorAtivo(casa, copia));
                assertThrows(IllegalStateException.class,
                        () -> agregadoService.procurarPorId(90L, copia));

                PapelAgregado papel = TipoUtilizador.DESIGNACAO_CRIANCA.equalsIgnoreCase(
                        copia.getTipoUtilizador().getDesignacao()) ? papelCrianca : papelMembro;
                assertThrows(IllegalStateException.class, () -> agregadoService.registarMembro(
                        new Membro(null, copia, casaPrivada, papel, estadoAtivo,
                                null, null, null, DATA_BASE, null)));
            }

            // Os agregados e membros do gestor permanecem completamente inalterados
            assertEquals(totalAgregadosAnaAntes, agregadoService.listarAgregadosDoUtilizador(ana).size());
            assertEquals(totalGeridosAnaAntes, agregadoService.listarAgregadosGeridosPor(ana).size());
            assertEquals(1, agregadoService.listarMembrosAtivos(casaPrivada, ana).size());
            assertEquals(4, agregadoService.consultarAgregado(casa, ana).getMembrosAtivos().size());
        }
    }

    // =========================================================================
    // 2. Isolamento por cópias profundas defensivas
    // =========================================================================

    @Nested
    @DisplayName("Isolamento por cópias profundas defensivas")
    class IsolamentoCopiasDefensivasTests {

        @Test
        @DisplayName("Mutações em resultados e chamadas repetidas aos DTOs não corrompem AuthService nem AgregadoService")
        void mutacoesEmCopiasNaoAlteramEstadoInterno() {
            ResultadoRegisto reg = authService.registarConta("Maria Original", "maria@exemplo.pt", "SenhaForte123!");
            Utilizador maria = reg.getUtilizador();

            ResultadoCriacaoAgregado criacao = agregadoService.criarAgregado(maria, "Casa Original");
            Agregado agCopia1 = criacao.getAgregado();
            Agregado agCopia2 = criacao.getAgregado();
            assertNotSame(agCopia1, agCopia2);

            agCopia1.setNome("Hacked Agregado");
            agCopia1.desativar();
            assertEquals("Casa Original", criacao.getAgregado().getNome());
            assertTrue(criacao.getAgregado().isAtivo());

            Membro mCopia1 = criacao.getMembroGestor();
            Membro mCopia2 = criacao.getMembroGestor();
            assertNotSame(mCopia1, mCopia2);
            mCopia1.getUtilizador().setNome("Hacked Nome");
            mCopia1.getUtilizador().setEmail("hacked@exemplo.pt");
            mCopia1.getUtilizador().desativar();

            // AuthService e AgregadoService permanecem intactos
            assertEquals("Maria Original", maria.getNome());
            assertEquals("maria@exemplo.pt", maria.getEmail());
            assertTrue(maria.isAtivo());
            assertTrue(authService.existeEmail("maria@exemplo.pt"));
            assertFalse(authService.existeEmail("hacked@exemplo.pt"));

            DetalheAgregado detalhe = agregadoService.consultarAgregado(criacao.getAgregado(), maria);
            assertEquals("Casa Original", detalhe.getAgregado().getNome());
            assertEquals("Maria Original", detalhe.getGestorAtivo().getUtilizador().getNome());
            assertEquals("maria@exemplo.pt", detalhe.getGestorAtivo().getUtilizador().getEmail());

            // Mutações nos resultados do DetalheAgregado não afetam chamadas seguintes ao mesmo DTO
            detalhe.getAgregado().setNome("Outro Hack");
            detalhe.getGestorAtivo().getUtilizador().setNome("Outro Nome Hack");
            detalhe.getMembrosAtivos().get(0).getUtilizador().desativar();

            assertEquals("Casa Original", detalhe.getAgregado().getNome());
            assertEquals("Maria Original", detalhe.getGestorAtivo().getUtilizador().getNome());
            assertTrue(detalhe.getMembrosAtivos().get(0).getUtilizador().isAtivo());

            // editarPerfil exige palavra-passe atual e reflete-se nas consultas seguintes (sem expor hash)
            assertThrows(SecurityException.class, () -> authService.editarPerfil(
                    maria, "SenhaErrada!", "Maria Nova", "maria.nova@exemplo.pt", null, null));

            authService.editarPerfil(maria, "SenhaForte123!", "Maria Editada",
                    "maria.editada@exemplo.pt", "111222333", "NovaSenhaForte9!");

            DetalheAgregado detalheAtualizado = agregadoService.consultarAgregado(criacao.getAgregado(), maria);
            Utilizador utilizadorAtualizado = detalheAtualizado.getGestorAtivo().getUtilizador();
            assertEquals("Maria Editada", utilizadorAtualizado.getNome());
            assertEquals("maria.editada@exemplo.pt", utilizadorAtualizado.getEmail());
            assertEquals("111222333", utilizadorAtualizado.getNif());
            assertNull(utilizadorAtualizado.getPalavraPasse());
            assertTrue(AuthService.verificarPalavraPasse("NovaSenhaForte9!", maria.getPalavraPasse()));
        }

        @Test
        @DisplayName("Isolamento de PapelAgregado (id==null), TipoUtilizador, EstadoParticipacao, TipoTrabalhador, Convite e EstadoConvite")
        void isolamentoEntidadesAssociadasAoMembro() {
            ResultadoRegisto regGestor = authService.registarConta("Gestor", "g@exemplo.pt", "SenhaForte1!");
            ResultadoRegisto regMembro = authService.registarConta("Membro", "m@exemplo.pt", "SenhaForte2!");
            ResultadoCriacaoAgregado criacao = agregadoService.criarAgregado(regGestor.getUtilizador(), "Casa Isolada");
            Agregado agregado = agregadoService.atribuirIdAgregado(criacao.getAgregado(), 20L);

            PapelAgregado papelSemId = new PapelAgregado(null, PapelAgregado.MEMBRO, "Membro sem ID");
            EstadoParticipacao estadoSemId = new EstadoParticipacao(null, EstadoParticipacao.DESIGNACAO_ATIVA, "Ativa");
            TipoTrabalhador trabSemId = new TipoTrabalhador(null, TipoTrabalhador.DESIGNACAO_INDEPENDENTE, "Independente");
            EstadoConvite estConvite = new EstadoConvite(null, EstadoConvite.PENDENTE, "Pendente", true);
            Convite conviteEntrada = new Convite(20L, tipoAdulto, estConvite, "m@exemplo.pt", DATA_BASE);

            Membro entrada = new Membro(
                    null,
                    regMembro.getUtilizador(),
                    agregado,
                    papelSemId,
                    estadoSemId,
                    conviteEntrada,
                    trabSemId,
                    new BigDecimal("2100.50"),
                    DATA_BASE,
                    null
            );

            Membro registadoCopia = agregadoService.registarMembro(entrada);
            assertNull(registadoCopia.getUtilizador().getPalavraPasse());

            // Mutar objetos originais após o registo
            papelSemId.setId(777L);
            estadoSemId.setDesignacao("Saiu");
            trabSemId.setDesignacao("Outro Trabalho");
            estConvite.setAtivo(false);
            conviteEntrada.setId(888L);
            conviteEntrada.mudarEstado(estadoConviteAceite, DATA_BASE.plusMinutes(5));

            // Mutar cópias devolvidas pelo serviço
            registadoCopia.getPapelAgregado().setId(555L);
            registadoCopia.getUtilizador().getTipoUtilizador().desativar();
            registadoCopia.getEstadoParticipacao().setDesignacao("Removido");
            registadoCopia.getTipoTrabalhador().setDesignacao("Modificado");
            registadoCopia.getConvite().setId(666L);
            registadoCopia.getConvite().getEstado().setAtivo(false);
            registadoCopia.getConvite().mudarEstado(estadoConviteAceite, DATA_BASE.plusMinutes(10));

            // Consulta posterior deve manter estado interno completamente preservado
            List<Membro> ativos = agregadoService.listarMembrosAtivos(agregado, regGestor.getUtilizador());
            Membro membroConsultado = ativos.stream()
                    .filter(membro -> "m@exemplo.pt".equals(membro.getUtilizador().getEmail()))
                    .findFirst()
                    .orElseThrow();

            assertNull(membroConsultado.getPapelAgregado().getId());
            assertEquals(PapelAgregado.MEMBRO, membroConsultado.getPapelAgregado().getDesignacao());
            assertTrue(membroConsultado.getUtilizador().getTipoUtilizador().isAtivo());
            assertEquals(EstadoParticipacao.DESIGNACAO_ATIVA, membroConsultado.getEstadoParticipacao().getDesignacao());
            assertEquals(TipoTrabalhador.DESIGNACAO_INDEPENDENTE, membroConsultado.getTipoTrabalhador().getDesignacao());
            assertNull(membroConsultado.getConvite().getId());
            assertEquals(EstadoConvite.PENDENTE, membroConsultado.getConvite().getEstado().getDesignacao());
            assertTrue(membroConsultado.getConvite().getEstado().isAtivo());
            assertNull(membroConsultado.getUtilizador().getPalavraPasse());
        }
    }

    // =========================================================================
    // 3. Regressão completa da D05
    // =========================================================================

    @Nested
    @DisplayName("Regressão D05: sincronização AuthService, MembroGerido, RN-18, IDs, Convite, Criança, UC42/45/46")
    class RegressaoD05Tests {

        @Test
        @DisplayName("Ligação única a AuthService sem duplicar agregado individual entre múltiplas instâncias")
        void ligacaoUnicaAuthSemDuplicarAgregadoIndividual() {
            ResultadoRegisto reg1 = authService.registarConta("João", "joao@exemplo.pt", "SenhaForte1!");
            AgregadoService servico2 = new AgregadoService(authService, papelGestor, estadoAtivo, relogio);

            ResultadoRegisto reg2 = authService.registarConta("Sofia", "sofia@exemplo.pt", "SenhaForte2!");

            List<Agregado> agregadosJoaoS1 = agregadoService.listarAgregadosDoUtilizador(reg1.getUtilizador());
            List<Agregado> agregadosJoaoS2 = servico2.listarAgregadosDoUtilizador(reg1.getUtilizador());
            assertEquals(1, agregadosJoaoS1.size());
            assertEquals(1, agregadosJoaoS2.size());

            Optional<Agregado> indSofiaS1 = agregadoService.consultarAgregadoIndividual(reg2.getUtilizador());
            Optional<Agregado> indSofiaS2 = servico2.consultarAgregadoIndividual(reg2.getUtilizador());
            assertTrue(indSofiaS1.isPresent());
            assertTrue(indSofiaS2.isPresent());
            assertEquals("Agregado de Sofia", indSofiaS1.get().getNome());
            assertTrue(agregadoService.isAgregadoIndividual(indSofiaS1.get()));
            assertEquals(2, authService.listarAgregados().size());
        }

        @Test
        @DisplayName("Partilha == de MembroGerido e bloqueio dos 8 mutadores estruturais antes e depois de setId")
        void partilhaMembroGeridoEBloqueioOitoMutadoresAntesEDepoisDeSetId() {
            ResultadoRegisto reg = authService.registarConta("Rita", "rita@exemplo.pt", "SenhaForte1!");
            Membro membroAuth = reg.getMembro();

            assertSame(membroAuth, authService.listarMembros().get(0));
            MembroGerido gerido = assertInstanceOf(MembroGerido.class, membroAuth);
            assertTrue(gerido.isGerido());

            Utilizador outroUser = authService.registarConta("Pedro", "pedro@exemplo.pt", "SenhaForte2!").getUtilizador();
            Agregado outroAg = new Agregado(99L, "Outro", DATA_BASE, true);
            Convite convite = new Convite(1L, 99L, tipoAdulto, estadoConvitePendente, "rita@exemplo.pt", DATA_BASE, null);

            // Antes de setId: todos os 8 mutadores estruturais bloqueados
            verificarOitoMutadoresBloqueados(gerido, outroUser, outroAg, convite);

            // setId funciona (atribuição única) e não enfraquece a proteção
            gerido.setId(500L);
            assertEquals(500L, gerido.getId());
            assertThrows(IllegalStateException.class, () -> gerido.setId(501L));

            // Depois de setId: os 8 mutadores continuam bloqueados
            verificarOitoMutadoresBloqueados(gerido, outroUser, outroAg, convite);

            // Campos de perfil continuam editáveis e simetria de equals/hashCode com Membro mantida
            gerido.setTipoTrabalhador(tipoContaOutrem);
            gerido.setRendimentoMensal(new BigDecimal("1800.00"));
            assertEquals(new BigDecimal("1800.00"), gerido.getRendimentoMensal());

            Membro membroComumMesmoId = new Membro();
            membroComumMesmoId.setId(500L);
            assertEquals(gerido, membroComumMesmoId);
            assertEquals(membroComumMesmoId, gerido);
            assertEquals(gerido.hashCode(), membroComumMesmoId.hashCode());
        }

        private void verificarOitoMutadoresBloqueados(MembroGerido gerido, Utilizador outroUser,
                                                      Agregado outroAg, Convite convite) {
            assertThrows(IllegalStateException.class, () -> gerido.setUtilizador(outroUser));
            assertThrows(IllegalStateException.class, () -> gerido.setAgregado(outroAg));
            assertThrows(IllegalStateException.class, () -> gerido.setPapelAgregado(papelMembro));
            assertThrows(IllegalStateException.class, () -> gerido.setEstadoParticipacao(estadoSaiu));
            assertThrows(IllegalStateException.class, () -> gerido.setConvite(convite));
            assertThrows(IllegalStateException.class, () -> gerido.setDataEntrada(DATA_BASE.plusDays(1)));
            assertThrows(IllegalStateException.class, () -> gerido.setDataSaida(DATA_BASE.plusDays(2)));
            assertThrows(IllegalStateException.class, () -> gerido.registarSaida(estadoSaiu, DATA_BASE.plusDays(2)));
        }

        @Test
        @DisplayName("RN-18 e UC42: criarAgregado valida conta registada, agregado individual ativo e permite nomes repetidos")
        void rn18ECriacaoDeAgregados() {
            ResultadoRegisto reg = authService.registarConta("Tiago", "tiago@exemplo.pt", "SenhaForte1!");
            Utilizador tiago = reg.getUtilizador();

            // Múltiplos agregados e nomes repetidos permitidos
            ResultadoCriacaoAgregado c1 = agregadoService.criarAgregado(tiago, "Férias");
            ResultadoCriacaoAgregado c2 = agregadoService.criarAgregado(tiago, "Férias");
            assertFalse(c1.isIndividual());
            assertFalse(c2.isIndividual());
            assertFalse(agregadoService.isAgregadoIndividual(c1.getAgregado()));
            assertEquals(3, agregadoService.listarAgregadosGeridosPor(tiago).size());

            // Conta não registada no AuthService -> RN-18
            Utilizador naoRegistado = new Utilizador(77L, tipoAdulto, "Fora", "fora@exemplo.pt",
                    null, "pbkdf2_sha256$100000$c2FsdA==$aGFzaA==", DATA_BASE, null, 0, false, null, true);
            assertThrows(IllegalStateException.class, () -> agregadoService.criarAgregado(naoRegistado, "Teste"));

            // Criança e Administrador não podem criar agregado
            assertThrows(IllegalArgumentException.class,
                    () -> agregadoService.criarAgregado(criarCrianca(78L, "Leo", "leo@exemplo.pt"), "Teste"));
            assertThrows(IllegalArgumentException.class,
                    () -> agregadoService.criarAgregado(criarAdministrador(79L, "Admin", "admin@exemplo.pt"), "Teste"));

            // Desativar agregado individual impede criar novo agregado (RN-18), exclui de consultas e procurarPorId devolve vazio
            agregadoService.atribuirIdAgregado(reg.getAgregado(), 15L);
            assertTrue(agregadoService.procurarPorId(15L, tiago).isPresent());
            reg.getAgregado().desativar();
            assertTrue(agregadoService.consultarAgregadoIndividual(tiago).isEmpty());
            assertTrue(agregadoService.procurarPorId(15L, tiago).isEmpty());
            assertEquals(2, agregadoService.listarAgregadosDoUtilizador(tiago).size());
            assertTrue(agregadoService.isAgregadoIndividual(reg.getAgregado()));
            assertThrows(IllegalStateException.class, () -> agregadoService.criarAgregado(tiago, "Novo"));
        }

        @Test
        @DisplayName("atribuirIdAgregado, atribuirIdMembro, procurarPorId, registarMembro com Convite e uq_membro_convite")
        void atribuirIdsProcurarPorIdEUnicidadeConvite() {
            ResultadoRegisto regGestor = authService.registarConta("Gestor", "gestor@exemplo.pt", "SenhaForte1!");
            ResultadoRegisto regM1 = authService.registarConta("M1", "m1@exemplo.pt", "SenhaForte2!");
            ResultadoRegisto regM2 = authService.registarConta("M2", "m2@exemplo.pt", "SenhaForte3!");

            ResultadoCriacaoAgregado c1 = agregadoService.criarAgregado(regGestor.getUtilizador(), "Casa 1");
            ResultadoCriacaoAgregado c2 = agregadoService.criarAgregado(regGestor.getUtilizador(), "Casa 2");

            Agregado ag1 = agregadoService.atribuirIdAgregado(c1.getAgregado(), 10L);
            assertEquals(10L, ag1.getId());
            // Reatribuição e duplicação rejeitadas
            assertThrows(IllegalStateException.class, () -> agregadoService.atribuirIdAgregado(ag1, 11L));
            assertThrows(IllegalStateException.class, () -> agregadoService.atribuirIdAgregado(c2.getAgregado(), 10L));
            assertThrows(IllegalArgumentException.class, () -> agregadoService.atribuirIdAgregado(c2.getAgregado(), 0L));

            Membro g1 = agregadoService.atribuirIdMembro(c1.getMembroGestor(), 100L);
            assertEquals(100L, g1.getId());
            assertNull(g1.getUtilizador().getPalavraPasse());
            assertThrows(IllegalStateException.class, () -> agregadoService.atribuirIdMembro(g1, 101L));
            assertThrows(IllegalStateException.class, () -> agregadoService.atribuirIdMembro(c2.getMembroGestor(), 100L));

            // Convite sem ID (id == null): uq_membro_convite bloqueia reutilização da instância original e da cópia devolvida
            Convite conviteSemId = new Convite(10L, tipoAdulto, estadoConvitePendente, "m1@exemplo.pt", DATA_BASE);
            Membro m1Reg = agregadoService.registarMembro(new Membro(null, regM1.getUtilizador(), ag1,
                    papelMembro, estadoAtivo, conviteSemId, tipoContaOutrem, new BigDecimal("1200.00"), DATA_BASE, null));
            assertNull(m1Reg.getUtilizador().getPalavraPasse());

            assertThrows(IllegalStateException.class, () -> agregadoService.registarMembro(
                    new Membro(null, regM2.getUtilizador(), ag1, papelMembro, estadoAtivo,
                            conviteSemId, null, null, DATA_BASE, null)));
            assertThrows(IllegalStateException.class, () -> agregadoService.registarMembro(
                    new Membro(null, regM2.getUtilizador(), ag1, papelMembro, estadoAtivo,
                            m1Reg.getConvite(), null, null, DATA_BASE, null)));

            // Convite com ID: bloqueia outra instância com o mesmo ID
            Convite conviteComId1 = new Convite(500L, 10L, tipoAdulto, estadoConviteAceite,
                    "m2@exemplo.pt", DATA_BASE, DATA_BASE.plusMinutes(1));
            agregadoService.registarMembro(new Membro(200L, regM2.getUtilizador(), ag1,
                    papelMembro, estadoAtivo, conviteComId1, null, null, DATA_BASE, null));

            ResultadoRegisto regM3 = authService.registarConta("M3", "m3@exemplo.pt", "SenhaForte4!");
            Convite conviteComIdDuplicado = new Convite(500L, 10L, tipoAdulto, estadoConviteAceite,
                    "m3@exemplo.pt", DATA_BASE, DATA_BASE.plusMinutes(2));
            assertThrows(IllegalStateException.class, () -> agregadoService.registarMembro(
                    new Membro(201L, regM3.getUtilizador(), ag1, papelMembro, estadoAtivo,
                            conviteComIdDuplicado, null, null, DATA_BASE, null)));

            // Agregado individual não aceita outros membros, nem segundo gestor, nem duplicação de membro ativo
            assertThrows(IllegalStateException.class, () -> agregadoService.registarMembro(
                    new Membro(null, regM3.getUtilizador(), regGestor.getAgregado(), papelMembro, estadoAtivo,
                            null, null, null, DATA_BASE, null)));
            assertThrows(IllegalStateException.class, () -> agregadoService.registarMembro(
                    new Membro(null, regM3.getUtilizador(), ag1, papelGestor, estadoAtivo,
                            null, null, null, DATA_BASE, null)));
            assertThrows(IllegalStateException.class, () -> agregadoService.registarMembro(
                    new Membro(null, regM1.getUtilizador(), ag1, papelMembro, estadoAtivo,
                            null, null, null, DATA_BASE, null)));

            // procurarPorId funciona para membros ativos e devolve vazio para não-membros ou inexistente
            assertTrue(agregadoService.procurarPorId(10L, regGestor.getUtilizador()).isPresent());
            assertTrue(agregadoService.procurarPorId(10L, regM1.getUtilizador()).isPresent());
            assertTrue(agregadoService.procurarPorId(10L, regM3.getUtilizador()).isEmpty());
            assertTrue(agregadoService.procurarPorId(999L, regGestor.getUtilizador()).isEmpty());
        }

        @Test
        @DisplayName("Cópias destacadas de contas são sempre rejeitadas; instância canónica respeita desativação/bloqueio mesmo com cópia de Agregado")
        void canonizacaoCopiasDestacadasDeContasInativasOuBloqueadas() {
            ResultadoRegisto reg = authService.registarConta("Luís", "luis@exemplo.pt", "SenhaForte1!");
            ResultadoCriacaoAgregado criacao = agregadoService.criarAgregado(reg.getUtilizador(), "Casa Luís");
            Agregado ag = agregadoService.atribuirIdAgregado(criacao.getAgregado(), 30L);

            // Obter cópia destacada do utilizador enquanto estava ativo (sem palavraPasse)
            Utilizador copiaDesatualizada = criacao.getMembroGestor().getUtilizador();
            assertNull(copiaDesatualizada.getPalavraPasse());
            assertTrue(copiaDesatualizada.isAtivo());
            assertFalse(copiaDesatualizada.isBloqueado());

            // Mesmo ativo -> cópia emitida de Utilizador é rejeitada, enquanto canónico funciona com cópia de Agregado
            assertTrue(agregadoService.procurarPorId(30L, reg.getUtilizador()).isPresent());
            assertEquals("Luís", agregadoService.obterGestorAtivo(ag, reg.getUtilizador()).getUtilizador().getNome());
            assertThrows(IllegalStateException.class, () -> agregadoService.criarAgregado(copiaDesatualizada, "Nova"));
            assertThrows(IllegalStateException.class, () -> agregadoService.consultarAgregado(ag, copiaDesatualizada));
            assertThrows(IllegalStateException.class, () -> agregadoService.listarMembrosAtivos(ag, copiaDesatualizada));
            assertThrows(IllegalStateException.class, () -> agregadoService.obterGestorAtivo(ag, copiaDesatualizada));
            assertThrows(IllegalStateException.class, () -> agregadoService.procurarPorId(30L, copiaDesatualizada));
            assertThrows(IllegalStateException.class, () -> agregadoService.listarAgregadosDoUtilizador(copiaDesatualizada));
            assertThrows(IllegalStateException.class, () -> agregadoService.listarAgregadosGeridosPor(copiaDesatualizada));
            assertThrows(IllegalStateException.class, () -> agregadoService.consultarAgregadoIndividual(copiaDesatualizada));

            // Desativar utilizador canónico não registado (Criança) -> canónico e cópia são bloqueados
            Utilizador crianca = criarCrianca(null, "Sofia", "sofia.inativa@exemplo.pt");
            Utilizador copiaCrianca = agregadoService.registarMembro(
                    new Membro(null, crianca, ag, papelCrianca, estadoAtivo, null, null, null, DATA_BASE, null))
                    .getUtilizador();
            crianca.desativar();
            for (Utilizador alvo : List.of(crianca, copiaCrianca)) {
                assertThrows(IllegalStateException.class, () -> agregadoService.consultarAgregado(ag, alvo));
                assertThrows(IllegalStateException.class, () -> agregadoService.listarMembrosAtivos(ag, alvo));
                assertThrows(IllegalStateException.class, () -> agregadoService.obterGestorAtivo(ag, alvo));
                assertThrows(IllegalStateException.class, () -> agregadoService.procurarPorId(30L, alvo));
                assertThrows(IllegalStateException.class, () -> agregadoService.listarAgregadosDoUtilizador(alvo));
                assertThrows(IllegalStateException.class, () -> agregadoService.listarAgregadosGeridosPor(alvo));
                assertThrows(IllegalStateException.class, () -> agregadoService.consultarAgregadoIndividual(alvo));
            }

            // Bloquear conta canónica registada -> canónico e cópia são bloqueados
            reg.getUtilizador().bloquear(DATA_BASE);
            for (Utilizador alvo : List.of(reg.getUtilizador(), copiaDesatualizada)) {
                assertThrows(IllegalStateException.class, () -> agregadoService.criarAgregado(alvo, "Nova"));
                assertThrows(IllegalStateException.class, () -> agregadoService.consultarAgregado(ag, alvo));
                assertThrows(IllegalStateException.class, () -> agregadoService.listarMembrosAtivos(ag, alvo));
                assertThrows(IllegalStateException.class, () -> agregadoService.obterGestorAtivo(ag, alvo));
                assertThrows(IllegalStateException.class, () -> agregadoService.procurarPorId(30L, alvo));
                assertThrows(IllegalStateException.class, () -> agregadoService.listarAgregadosDoUtilizador(alvo));
                assertThrows(IllegalStateException.class, () -> agregadoService.listarAgregadosGeridosPor(alvo));
                assertThrows(IllegalStateException.class, () -> agregadoService.consultarAgregadoIndividual(alvo));
            }
        }

        @Test
        @DisplayName("Criança participa como membro ativo em UC45–46 sem poder gerir nem criar agregados")
        void criancaConsultaAgregadoEmUC45e46() {
            ResultadoRegisto regPai = authService.registarConta("Pai", "pai@exemplo.pt", "SenhaForte1!");
            ResultadoCriacaoAgregado criacao = agregadoService.criarAgregado(regPai.getUtilizador(), "Casa Família");
            Agregado ag = agregadoService.atribuirIdAgregado(criacao.getAgregado(), 40L);

            Utilizador crianca = criarCrianca(400L, "Inês", "ines@exemplo.pt");

            // Papel incompatível com tipo de utilizador
            assertThrows(IllegalArgumentException.class, () -> agregadoService.registarMembro(
                    new Membro(null, crianca, ag, papelMembro, estadoAtivo, null, null, null, DATA_BASE, null)));
            assertThrows(IllegalArgumentException.class, () -> agregadoService.registarMembro(
                    new Membro(null, regPai.getUtilizador(), ag, papelCrianca, estadoAtivo, null, null, null, DATA_BASE, null)));

            Membro membroCrianca = agregadoService.registarMembro(
                    new Membro(null, crianca, ag, papelCrianca, estadoAtivo, null, null, null, DATA_BASE, null));
            verificarSemCredenciais(membroCrianca, crianca.getPalavraPasse());

            // UC45 e UC46 para a criança
            List<Agregado> agregadosCrianca = agregadoService.listarAgregadosDoUtilizador(crianca);
            assertEquals(1, agregadosCrianca.size());
            assertEquals("Casa Família", agregadosCrianca.get(0).getNome());
            assertTrue(agregadoService.listarAgregadosGeridosPor(crianca).isEmpty());
            assertTrue(agregadoService.procurarPorId(40L, crianca).isPresent());

            DetalheAgregado detalhe = agregadoService.consultarAgregado(ag, crianca);
            assertEquals(2, detalhe.getMembrosAtivos().size());
            verificarSemCredenciais(detalhe.getGestorAtivo(), regPai.getUtilizador().getPalavraPasse());
            for (Membro membro : detalhe.getMembrosAtivos()) {
                verificarSemCredenciais(membro, crianca.getPalavraPasse());
                verificarSemCredenciais(membro, regPai.getUtilizador().getPalavraPasse());
            }

            Membro gestorVistoPorCrianca = agregadoService.obterGestorAtivo(ag, crianca);
            assertEquals("Pai", gestorVistoPorCrianca.getUtilizador().getNome());
            verificarSemCredenciais(gestorVistoPorCrianca, regPai.getUtilizador().getPalavraPasse());

            // Listas devolvidas são imutáveis
            assertThrows(UnsupportedOperationException.class, () -> agregadosCrianca.clear());
            assertThrows(UnsupportedOperationException.class, () -> detalhe.getMembrosAtivos().clear());
            assertThrows(UnsupportedOperationException.class,
                    () -> agregadoService.listarMembrosAtivos(ag, crianca).clear());
            assertNotEquals(detalhe.getGestorAtivo().getUtilizador().getEmail(), crianca.getEmail());
        }
    }

    // =========================================================================
    // 4. D07 · Etapa 1: Construtores completos, MembroGerido, copiarConvite,
    //    UC48 (listar membros) e UC49 (detalhar membro)
    // =========================================================================

    @Nested
    @DisplayName("D07 · Etapa 1: base, catálogo, copiarConvite (Criança) e listagem/detalhe de membros (UC48–49)")
    class Etapa1GerirMembrosTests {

        private AgregadoService criarServicoCompleto() {
            return new AgregadoService(authService, papelGestor, estadoAtivo, estadoSaiu, estadoRemovido, relogio);
        }

        private Utilizador fabricarSpoofComMesmoId(Utilizador original) {
            return new Utilizador(
                    original.getId(),
                    original.getTipoUtilizador(),
                    original.getNome(),
                    original.getEmail(),
                    original.getNif(),
                    "pbkdf2_sha256$100000$ZmFrZXNhbHQ=$ZmFrZWhhc2g=",
                    DATA_BASE,
                    null,
                    0,
                    false,
                    null,
                    true
            );
        }

        @Test
        @DisplayName("Construtores completos D07 validam estadoSaiu/estadoRemovido e detetam mutação externa de catálogo")
        void construtoresCompletosEMutacaoCatalogo() {
            // Validação no construtor -> IllegalArgumentException
            assertThrows(IllegalArgumentException.class, () -> new AgregadoService(
                    authService, papelGestor, estadoAtivo, null, estadoRemovido, relogio));
            assertThrows(IllegalArgumentException.class, () -> new AgregadoService(
                    authService, papelGestor, estadoAtivo, estadoSaiu, null, relogio));
            assertThrows(IllegalArgumentException.class, () -> new AgregadoService(
                    authService, papelGestor, estadoAtivo, estadoRemovido, estadoRemovido, relogio));
            assertThrows(IllegalArgumentException.class, () -> new AgregadoService(
                    authService, papelGestor, estadoAtivo, estadoSaiu, estadoSaiu, relogio));
            assertThrows(IllegalArgumentException.class, () -> new AgregadoService(
                    authService, papelGestor, estadoAtivo, estadoSaiu, estadoRemovido, null));

            // Construtor sem Clock funciona normalmente
            AgregadoService servicoSemClock = new AgregadoService(
                    authService, papelGestor, estadoAtivo, estadoSaiu, estadoRemovido);
            ResultadoRegisto reg = authService.registarConta("Marta", "marta@exemplo.pt", "SenhaForte1!");
            assertEquals(1, servicoSemClock.listarAgregadosDoUtilizador(reg.getUtilizador()).size());

            // Mutação posterior de estadoSaiu -> IllegalStateException nas operações
            EstadoParticipacao saiuMutavel = new EstadoParticipacao(
                    3L, EstadoParticipacao.DESIGNACAO_SAIU, "Membro saiu");
            EstadoParticipacao removidoMutavel = new EstadoParticipacao(
                    4L, EstadoParticipacao.DESIGNACAO_REMOVIDO, "Membro removido");
            AgregadoService servico = new AgregadoService(
                    authService, papelGestor, estadoAtivo, saiuMutavel, removidoMutavel, relogio);
            ResultadoCriacaoAgregado criacao = servico.criarAgregado(reg.getUtilizador(), "Casa Marta");

            saiuMutavel.setDesignacao("Corrompido");
            assertThrows(IllegalStateException.class,
                    () -> servico.listarMembros(criacao.getAgregado(), reg.getUtilizador(), true));
            assertThrows(IllegalStateException.class,
                    () -> servico.consultarDetalheMembro(
                            criacao.getAgregado(), criacao.getMembroGestor(), reg.getUtilizador()));

            // Restaurar saiu e corromper removido -> também detetado
            saiuMutavel.setDesignacao(EstadoParticipacao.DESIGNACAO_SAIU);
            removidoMutavel.setDesignacao("Invalido");
            assertThrows(IllegalStateException.class,
                    () -> servico.listarMembrosPorEstado(criacao.getAgregado(), estadoAtivo, reg.getUtilizador()));
            assertThrows(IllegalStateException.class,
                    () -> servico.criarAgregado(reg.getUtilizador(), "Outra Casa"));
        }

        @Test
        @DisplayName("MembroGerido.registarSaidaInterno é package-private, encerra corretamente e mantém mutadores públicos bloqueados")
        void membroGeridoRegistarSaidaInternoEVisibilidade() throws Exception {
            Method metodo = MembroGerido.class.getDeclaredMethod(
                    "registarSaidaInterno", EstadoParticipacao.class, LocalDateTime.class);
            int mods = metodo.getModifiers();
            assertFalse(Modifier.isPublic(mods), "registarSaidaInterno não pode ser public.");
            assertFalse(Modifier.isProtected(mods), "registarSaidaInterno não pode ser protected.");
            assertFalse(Modifier.isPrivate(mods), "registarSaidaInterno deve ser package-private.");

            ResultadoRegisto reg = authService.registarConta("Diogo", "diogo@exemplo.pt", "SenhaForte1!");
            MembroGerido gerido = assertInstanceOf(MembroGerido.class, reg.getMembro());

            // Método público continua bloqueado
            assertThrows(IllegalStateException.class,
                    () -> gerido.registarSaida(estadoSaiu, DATA_BASE.plusHours(1)));

            // Validações preservadas via super.registarSaida
            assertThrows(IllegalArgumentException.class,
                    () -> gerido.registarSaidaInterno(estadoPendente, DATA_BASE.plusHours(1)));
            assertThrows(IllegalArgumentException.class,
                    () -> gerido.registarSaidaInterno(estadoSaiu, DATA_BASE.minusMinutes(1)));

            // Encerramento válido com dataSaida >= dataEntrada
            LocalDateTime saida = DATA_BASE.plusHours(2);
            gerido.registarSaidaInterno(estadoRemovido, saida);
            assertEquals(EstadoParticipacao.DESIGNACAO_REMOVIDO, gerido.getEstadoParticipacao().getDesignacao());
            assertEquals(saida, gerido.getDataSaida());
            assertFalse(gerido.isAtivo());

            // Não permite encerrar duas vezes
            assertThrows(IllegalStateException.class,
                    () -> gerido.registarSaidaInterno(estadoSaiu, DATA_BASE.plusHours(3)));
        }

        @Test
        @DisplayName("copiarConvite preserva TipoUtilizador Crianca e mantém uq_membro_convite incluindo DetalheMembro.getConvite()")
        void copiarConvitePreservaCriancaEUnicidadeConvite() {
            AgregadoService servico = criarServicoCompleto();
            ResultadoRegisto regPai = authService.registarConta("Pai", "pai@exemplo.pt", "SenhaForte1!");
            ResultadoCriacaoAgregado criacao = servico.criarAgregado(regPai.getUtilizador(), "Casa Família");
            Agregado ag = servico.atribuirIdAgregado(criacao.getAgregado(), 50L);

            Utilizador crianca1 = criarCrianca(501L, "Tomás", "tomas@exemplo.pt");
            Utilizador crianca2 = criarCrianca(502L, "Bia", "bia@exemplo.pt");
            Convite conviteCrianca = new Convite(
                    700L,
                    50L,
                    tipoCrianca,
                    estadoConviteAceite,
                    "tomas@exemplo.pt",
                    DATA_BASE,
                    DATA_BASE.plusMinutes(5)
            );

            Membro membroCrianca = servico.registarMembro(new Membro(
                    601L,
                    crianca1,
                    ag,
                    papelCrianca,
                    estadoAtivo,
                    conviteCrianca,
                    null,
                    null,
                    DATA_BASE,
                    null
            ));

            assertNotNull(membroCrianca.getConvite());
            assertNotSame(conviteCrianca, membroCrianca.getConvite());
            assertEquals(tipoCrianca.getId(), membroCrianca.getConvite().getTipoUtilizadorId());
            assertEquals("tomas@exemplo.pt", membroCrianca.getConvite().getEmail());
            assertEquals(EstadoConvite.ACEITE, membroCrianca.getConvite().getEstado().getDesignacao());

            // Também preservado em DetalheMembro e com unicidade uq_membro_convite mantida
            DetalheMembro detalhe = servico.consultarDetalheMembro(ag, membroCrianca, regPai.getUtilizador());
            Convite conviteDoDetalhe = detalhe.getConvite();
            assertNotNull(conviteDoDetalhe);
            assertNotSame(membroCrianca.getConvite(), conviteDoDetalhe);
            assertEquals(tipoCrianca.getId(), conviteDoDetalhe.getTipoUtilizadorId());

            // Convite sem ID (rastreio por referência): também não pode ser reutilizado a partir de DetalheMembro
            Convite conviteCriancaSemId = new Convite(50L, tipoCrianca, estadoConvitePendente, "bia@exemplo.pt", DATA_BASE);
            Membro membroCrianca2 = servico.registarMembro(new Membro(
                    null,
                    crianca2,
                    ag,
                    papelCrianca,
                    estadoPendente,
                    conviteCriancaSemId,
                    null,
                    null,
                    DATA_BASE,
                    null
            ));
            DetalheMembro detalhe2 = servico.consultarDetalheMembro(ag, membroCrianca2, regPai.getUtilizador());
            Convite copiaConviteSemId = detalhe2.getConvite();
            assertNotNull(copiaConviteSemId);
            assertEquals(tipoCrianca.getId(), copiaConviteSemId.getTipoUtilizadorId());

            Utilizador crianca3 = criarCrianca(503L, "Rui", "rui@exemplo.pt");
            assertThrows(IllegalStateException.class, () -> servico.registarMembro(new Membro(
                    null, crianca3, ag, papelCrianca, estadoPendente, conviteCriancaSemId, null, null, DATA_BASE, null)));
            assertThrows(IllegalStateException.class, () -> servico.registarMembro(new Membro(
                    null, crianca3, ag, papelCrianca, estadoPendente, copiaConviteSemId, null, null, DATA_BASE, null)));
        }

        @Test
        void recusaFicaNoHistoricoQuandoOAdultoVoltaASerConvidado() {
            AgregadoService servico = criarServicoCompleto();
            Utilizador gestor = authService.registarConta("Ana", "ana@exemplo.pt", "SenhaForte1!").getUtilizador();
            Utilizador adulto = authService.registarConta("Bruno", "bruno@exemplo.pt", "SenhaForte2!").getUtilizador();
            Agregado casa = servico.atribuirIdAgregado(servico.criarAgregado(gestor, "Casa").getAgregado(), 60L);
            EstadoParticipacao rejeitada = new EstadoParticipacao(5L, "Rejeitada", "Recusou a proposta");
            Convite primeiro = new Convite(1L, casa.getId(), tipoAdulto, estadoConviteAceite,
                    adulto.getEmail(), DATA_BASE.minusDays(1), DATA_BASE);
            Convite segundo = new Convite(2L, casa.getId(), tipoAdulto, estadoConviteAceite,
                    adulto.getEmail(), DATA_BASE, DATA_BASE.plusMinutes(1));
            servico.registarMembro(new Membro(101L, adulto, casa, papelMembro, rejeitada,
                    primeiro, null, null, DATA_BASE, null));
            servico.registarMembro(new Membro(102L, adulto, casa, papelMembro, estadoPendente,
                    segundo, null, null, DATA_BASE.plusMinutes(1), null));

            assertEquals(2, servico.listarMembros(casa, gestor, false).size());
            assertEquals(3, servico.listarMembros(casa, gestor, true).size());
            assertEquals(102L, servico.listarMembrosPorEstado(casa, estadoPendente, gestor).get(0).getId());
            servico.encerrarParticipacoesDaConta(adulto, estadoRemovido, DATA_BASE.plusDays(1));
            Membro historico = servico.listarMembrosPorEstado(casa, rejeitada, gestor).get(0);
            assertEquals(101L, historico.getId());
            assertNull(historico.getDataSaida());
            assertEquals(102L, servico.listarMembrosPorEstado(casa, estadoRemovido, gestor).get(0).getId());
        }

        @Test
        @DisplayName("UC48: listarMembros e listarMembrosPorEstado respeitam visibilidade (Gestor vs Membro/Criança) e estados SQL")
        void uc48ListarMembrosEPorEstadoComPermissoes() {
            AgregadoService servico = criarServicoCompleto();
            ResultadoRegisto regGestor = authService.registarConta("Ana", "ana@exemplo.pt", "SenhaForte1!");
            ResultadoRegisto regAtivo = authService.registarConta("Bruno", "bruno@exemplo.pt", "SenhaForte2!");
            ResultadoRegisto regPendente = authService.registarConta("Carla", "carla@exemplo.pt", "SenhaForte3!");
            ResultadoRegisto regSaiu = authService.registarConta("David", "david@exemplo.pt", "SenhaForte4!");
            ResultadoRegisto regRemovido = authService.registarConta("Eva", "eva@exemplo.pt", "SenhaForte5!");
            ResultadoRegisto regExterno = authService.registarConta("Fábio", "fabio@exemplo.pt", "SenhaForte6!");

            regGestor.getUtilizador().setId(1L);
            regAtivo.getUtilizador().setId(2L);
            Utilizador crianca = criarCrianca(3L, "Inês", "ines@exemplo.pt");
            Utilizador admin = criarAdministrador(99L, "Admin", "admin@exemplo.pt");

            ResultadoCriacaoAgregado criacao = servico.criarAgregado(regGestor.getUtilizador(), "Casa Completa");
            Agregado ag = servico.atribuirIdAgregado(criacao.getAgregado(), 60L);

            servico.registarMembro(new Membro(101L, regAtivo.getUtilizador(), ag, papelMembro, estadoAtivo,
                    null, tipoContaOutrem, new BigDecimal("1750.50"), DATA_BASE, null));
            servico.registarMembro(new Membro(102L, crianca, ag, papelCrianca, estadoAtivo,
                    null, null, null, DATA_BASE, null));
            servico.registarMembro(new Membro(103L, regPendente.getUtilizador(), ag, papelMembro, estadoPendente,
                    null, null, null, DATA_BASE, null));
            servico.registarMembro(new Membro(104L, regSaiu.getUtilizador(), ag, papelMembro, estadoSaiu,
                    null, null, null, DATA_BASE, DATA_BASE.plusDays(1)));
            servico.registarMembro(new Membro(105L, regRemovido.getUtilizador(), ag, papelMembro, estadoRemovido,
                    null, null, null, DATA_BASE, DATA_BASE.plusDays(2)));

            // Gestor: listarMembros sem histórico = Ativa (3) + Pendente (1) = 4
            List<Membro> abertos = servico.listarMembros(ag, regGestor.getUtilizador(), false);
            assertEquals(4, abertos.size());
            assertThrows(UnsupportedOperationException.class, abertos::clear);
            for (Membro membro : abertos) {
                verificarSemCredenciais(membro, regGestor.getUtilizador().getPalavraPasse());
            }

            // Gestor: listarMembros com histórico = todos (6)
            List<Membro> todos = servico.listarMembros(ag, regGestor.getUtilizador(), true);
            assertEquals(6, todos.size());
            assertThrows(UnsupportedOperationException.class, todos::clear);

            // Gestor: listarMembrosPorEstado para cada estado SQL
            assertEquals(3, servico.listarMembrosPorEstado(ag, estadoAtivo, regGestor.getUtilizador()).size());
            assertEquals(1, servico.listarMembrosPorEstado(ag, estadoPendente, regGestor.getUtilizador()).size());
            assertEquals(1, servico.listarMembrosPorEstado(ag, estadoSaiu, regGestor.getUtilizador()).size());
            assertEquals(1, servico.listarMembrosPorEstado(ag, estadoRemovido, regGestor.getUtilizador()).size());

            // Membro adulto e Criança ativos: podem listar Ativa, mas NÃO Pendente nem histórico
            assertEquals(3, servico.listarMembrosAtivos(ag, regAtivo.getUtilizador()).size());
            assertEquals(3, servico.listarMembrosAtivos(ag, crianca).size());
            assertEquals(3, servico.listarMembrosPorEstado(ag, estadoAtivo, regAtivo.getUtilizador()).size());
            assertEquals(3, servico.listarMembrosPorEstado(ag, estadoAtivo, crianca).size());

            assertThrows(IllegalStateException.class, () -> servico.listarMembros(ag, regAtivo.getUtilizador(), false));
            assertThrows(IllegalStateException.class, () -> servico.listarMembros(ag, regAtivo.getUtilizador(), true));
            assertThrows(IllegalStateException.class, () -> servico.listarMembros(ag, crianca, false));
            assertThrows(IllegalStateException.class, () -> servico.listarMembros(ag, crianca, true));
            assertThrows(IllegalStateException.class,
                    () -> servico.listarMembrosPorEstado(ag, estadoPendente, regAtivo.getUtilizador()));
            assertThrows(IllegalStateException.class,
                    () -> servico.listarMembrosPorEstado(ag, estadoSaiu, regAtivo.getUtilizador()));
            assertThrows(IllegalStateException.class,
                    () -> servico.listarMembrosPorEstado(ag, estadoRemovido, crianca));

            // Estado inválido / não existente no SQL (ex.: antigo "Recusado") -> IllegalArgumentException
            EstadoParticipacao estadoDesconhecido = new EstadoParticipacao(99L, "Recusado", "Estado antigo");
            assertThrows(IllegalArgumentException.class,
                    () -> servico.listarMembrosPorEstado(ag, estadoDesconhecido, regGestor.getUtilizador()));
            assertThrows(IllegalArgumentException.class,
                    () -> servico.listarMembrosPorEstado(ag, null, regGestor.getUtilizador()));
            assertThrows(IllegalArgumentException.class,
                    () -> servico.listarMembros(null, regGestor.getUtilizador(), false));
            assertThrows(IllegalArgumentException.class,
                    () -> servico.listarMembros(ag, null, false));

            // Não-membros, pendentes, ex-membros, Administrador e spoof por ID -> IllegalStateException
            assertThrows(IllegalStateException.class, () -> servico.listarMembros(ag, regExterno.getUtilizador(), false));
            assertThrows(IllegalStateException.class, () -> servico.listarMembros(ag, regPendente.getUtilizador(), false));
            assertThrows(IllegalStateException.class, () -> servico.listarMembros(ag, regSaiu.getUtilizador(), false));
            assertThrows(IllegalStateException.class, () -> servico.listarMembros(ag, regRemovido.getUtilizador(), false));
            assertThrows(IllegalStateException.class, () -> servico.listarMembros(ag, admin, false));
            assertThrows(IllegalStateException.class,
                    () -> servico.listarMembrosPorEstado(ag, estadoAtivo, regPendente.getUtilizador()));

            Utilizador spoofGestor = fabricarSpoofComMesmoId(regGestor.getUtilizador());
            assertThrows(IllegalStateException.class, () -> servico.listarMembros(ag, spoofGestor, false));
            assertThrows(IllegalStateException.class,
                    () -> servico.listarMembrosPorEstado(ag, estadoAtivo, spoofGestor));
        }

        @Test
        @DisplayName("UC49: consultarDetalheMembro expõe tipoTrabalhador/rendimentoMensal opcionais, aplica privacidade e isola cópias 2-hop")
        void uc49ConsultarDetalheMembroPrivacidadeECopiasProfundas() {
            AgregadoService servico = criarServicoCompleto();
            ResultadoRegisto regGestor = authService.registarConta("Ana", "ana@exemplo.pt", "SenhaForte1!");
            ResultadoRegisto regAdulto = authService.registarConta("Bruno", "bruno@exemplo.pt", "SenhaForte2!");
            ResultadoRegisto regPendente = authService.registarConta("Carla", "carla@exemplo.pt", "SenhaForte3!");
            ResultadoRegisto regEx = authService.registarConta("David", "david@exemplo.pt", "SenhaForte4!");

            regGestor.getUtilizador().setId(10L);
            regAdulto.getUtilizador().setId(11L);
            Utilizador crianca = criarCrianca(12L, "Inês", "ines@exemplo.pt");

            ResultadoCriacaoAgregado criacao = servico.criarAgregado(regGestor.getUtilizador(), "Casa Principal");
            Agregado ag = servico.atribuirIdAgregado(criacao.getAgregado(), 70L);
            ResultadoCriacaoAgregado outroAg = servico.criarAgregado(regGestor.getUtilizador(), "Outra Casa");

            Membro mAdulto = servico.registarMembro(new Membro(201L, regAdulto.getUtilizador(), ag, papelMembro,
                    estadoAtivo, null, tipoContaOutrem, new BigDecimal("2100.75"), DATA_BASE, null));
            Membro mCrianca = servico.registarMembro(new Membro(202L, crianca, ag, papelCrianca,
                    estadoAtivo, null, null, null, DATA_BASE, null));
            Membro mPendente = servico.registarMembro(new Membro(203L, regPendente.getUtilizador(), ag, papelMembro,
                    estadoPendente, null, null, null, DATA_BASE, null));
            Membro mHistorico = servico.registarMembro(new Membro(204L, regEx.getUtilizador(), ag, papelMembro,
                    estadoRemovido, null, tipoContaOutrem, new BigDecimal("950.00"), DATA_BASE, DATA_BASE.plusDays(3)));

            // Gestor consulta adulto com tipoTrabalhador e rendimentoMensal preenchidos
            DetalheMembro detAdulto = servico.consultarDetalheMembro(ag, mAdulto, regGestor.getUtilizador());
            verificarSemCredenciais(detAdulto.getMembro(), regAdulto.getUtilizador().getPalavraPasse());
            assertNull(detAdulto.getUtilizador().getPalavraPasse());
            assertEquals(PapelAgregado.MEMBRO, detAdulto.getPapelAgregado().getDesignacao());
            assertEquals(EstadoParticipacao.DESIGNACAO_ATIVA, detAdulto.getEstadoParticipacao().getDesignacao());
            assertEquals(TipoTrabalhador.DESIGNACAO_CONTA_OUTREM, detAdulto.getTipoTrabalhador().getDesignacao());
            assertEquals(new BigDecimal("2100.75"), detAdulto.getRendimentoMensal());
            assertEquals(DATA_BASE, detAdulto.getDataEntrada());
            assertNull(detAdulto.getDataSaida());
            assertTrue(detAdulto.isAtivo());
            assertFalse(detAdulto.isGestor());
            assertFalse(detAdulto.isAgregadoIndividual());
            assertFalse(detAdulto.toString().contains("pbkdf2_sha256"));

            // Gestor consulta criança com tipoTrabalhador e rendimentoMensal nulos (opcionais)
            DetalheMembro detCrianca = servico.consultarDetalheMembro(ag, mCrianca, regGestor.getUtilizador());
            assertNull(detCrianca.getTipoTrabalhador());
            assertNull(detCrianca.getRendimentoMensal());
            assertEquals(PapelAgregado.CRIANCA, detCrianca.getPapelAgregado().getDesignacao());
            assertTrue(detCrianca.isAtivo());

            // Gestor consulta Pendente e histórico Removido
            DetalheMembro detPendente = servico.consultarDetalheMembro(ag, mPendente, regGestor.getUtilizador());
            assertEquals(EstadoParticipacao.DESIGNACAO_PENDENTE, detPendente.getEstadoParticipacao().getDesignacao());
            assertFalse(detPendente.isAtivo());

            DetalheMembro detHist = servico.consultarDetalheMembro(ag, mHistorico, regGestor.getUtilizador());
            assertEquals(EstadoParticipacao.DESIGNACAO_REMOVIDO, detHist.getEstadoParticipacao().getDesignacao());
            assertEquals(DATA_BASE.plusDays(3), detHist.getDataSaida());
            assertFalse(detHist.isAtivo());

            // Gestor consulta o seu próprio detalhe no agregado individual
            DetalheMembro detInd = servico.consultarDetalheMembro(
                    regGestor.getAgregado(), regGestor.getMembro(), regGestor.getUtilizador());
            assertTrue(detInd.isGestor());
            assertTrue(detInd.isAgregadoIndividual());

            // Membro adulto e Criança ativos podem consultar apenas o seu próprio detalhe ativo
            DetalheMembro proprioAdulto = servico.consultarDetalheMembro(ag, mAdulto, regAdulto.getUtilizador());
            assertEquals(new BigDecimal("2100.75"), proprioAdulto.getRendimentoMensal());
            DetalheMembro propriaCrianca = servico.consultarDetalheMembro(ag, mCrianca, crianca);
            assertEquals("Inês", propriaCrianca.getUtilizador().getNome());

            // Não-gestores NÃO podem consultar detalhe de terceiros (rendimento/perfil/histórico)
            assertThrows(IllegalStateException.class,
                    () -> servico.consultarDetalheMembro(ag, criacao.getMembroGestor(), regAdulto.getUtilizador()));
            assertThrows(IllegalStateException.class,
                    () -> servico.consultarDetalheMembro(ag, mCrianca, regAdulto.getUtilizador()));
            assertThrows(IllegalStateException.class,
                    () -> servico.consultarDetalheMembro(ag, mPendente, regAdulto.getUtilizador()));
            assertThrows(IllegalStateException.class,
                    () -> servico.consultarDetalheMembro(ag, mHistorico, regAdulto.getUtilizador()));
            assertThrows(IllegalStateException.class,
                    () -> servico.consultarDetalheMembro(ag, mAdulto, crianca));
            assertThrows(IllegalStateException.class,
                    () -> servico.consultarDetalheMembro(ag, mHistorico, crianca));

            // Membro pertencente a outro agregado ou não registado -> IllegalStateException
            assertThrows(IllegalStateException.class,
                    () -> servico.consultarDetalheMembro(ag, outroAg.getMembroGestor(), regGestor.getUtilizador()));
            Membro naoRegistado = new Membro(999L, regAdulto.getUtilizador(), ag, papelMembro, estadoAtivo,
                    null, null, null, DATA_BASE, null);
            assertThrows(IllegalStateException.class,
                    () -> servico.consultarDetalheMembro(ag, naoRegistado, regGestor.getUtilizador()));

            // Spoofing de solicitante por ID -> IllegalStateException
            Utilizador spoofAdulto = fabricarSpoofComMesmoId(regAdulto.getUtilizador());
            Utilizador spoofGestor = fabricarSpoofComMesmoId(regGestor.getUtilizador());
            assertThrows(IllegalStateException.class, () -> servico.consultarDetalheMembro(ag, mAdulto, spoofAdulto));
            assertThrows(IllegalStateException.class, () -> servico.consultarDetalheMembro(ag, mAdulto, spoofGestor));

            // Isolamento de cópias profundas em DetalheMembro (2-hop)
            Membro copiaM1 = detAdulto.getMembro();
            Utilizador copiaU1 = detAdulto.getUtilizador();
            Agregado copiaA1 = detAdulto.getAgregado();
            TipoTrabalhador copiaTT1 = detAdulto.getTipoTrabalhador();
            EstadoParticipacao copiaEP1 = detAdulto.getEstadoParticipacao();

            copiaM1.setRendimentoMensal(BigDecimal.ZERO);
            copiaU1.setNome("Adulterado");
            copiaA1.setNome("Adulterado");
            copiaTT1.setDesignacao("Adulterado");
            copiaEP1.setDesignacao("Adulterado");

            // Segunda leitura do mesmo DetalheMembro e nova consulta no serviço mantêm estado intacto
            assertEquals(new BigDecimal("2100.75"), detAdulto.getMembro().getRendimentoMensal());
            assertEquals("Bruno", detAdulto.getUtilizador().getNome());
            assertEquals("Casa Principal", detAdulto.getAgregado().getNome());
            assertEquals(TipoTrabalhador.DESIGNACAO_CONTA_OUTREM, detAdulto.getTipoTrabalhador().getDesignacao());
            assertEquals(EstadoParticipacao.DESIGNACAO_ATIVA, detAdulto.getEstadoParticipacao().getDesignacao());

            // Cópias 2-hop de Agregado e Membro continuam rastreadas, exigindo a instância canónica viva como solicitante
            DetalheMembro segundaHop = servico.consultarDetalheMembro(
                    proprioAdulto.getAgregado(), proprioAdulto.getMembro(), regAdulto.getUtilizador());
            assertEquals("Bruno", segundaHop.getUtilizador().getNome());

            // Cópias de leitura de Utilizador extraídas de consultarDetalheMembro, listarMembrosAtivos e obterGestorAtivo
            // são rejeitadas como solicitante nas operações de consulta da D07 (D05: copiasUtilizadorEmitidas)
            Utilizador copiaAdultoDetalhe = proprioAdulto.getUtilizador();
            Utilizador copiaGestorDetalhe = detInd.getUtilizador();
            Utilizador copiaGestorObter = servico.obterGestorAtivo(ag, regGestor.getUtilizador()).getUtilizador();
            Utilizador copiaGestorLista = servico.listarMembrosAtivos(ag, regGestor.getUtilizador()).stream()
                    .map(Membro::getUtilizador)
                    .filter(utilizador -> "ana@exemplo.pt".equals(utilizador.getEmail()))
                    .findFirst()
                    .orElseThrow();
            Utilizador copiaAdultoLista = servico.listarMembrosAtivos(ag, regAdulto.getUtilizador()).stream()
                    .map(Membro::getUtilizador)
                    .filter(u -> "bruno@exemplo.pt".equals(u.getEmail()))
                    .findFirst()
                    .orElseThrow();
            for (Utilizador copiaLeitura : List.of(copiaAdultoDetalhe, copiaAdultoLista)) {
                assertThrows(IllegalStateException.class,
                        () -> servico.consultarDetalheMembro(
                                proprioAdulto.getAgregado(), proprioAdulto.getMembro(), copiaLeitura));
                assertThrows(IllegalStateException.class,
                        () -> servico.listarMembrosPorEstado(ag, estadoAtivo, copiaLeitura));
            }
            for (Utilizador copiaGestor : List.of(copiaGestorDetalhe, copiaGestorObter, copiaGestorLista)) {
                assertThrows(IllegalStateException.class,
                        () -> servico.consultarDetalheMembro(ag, mAdulto, copiaGestor));
                assertThrows(IllegalStateException.class,
                        () -> servico.listarMembros(ag, copiaGestor, false));
                assertThrows(IllegalStateException.class,
                        () -> servico.listarMembros(ag, copiaGestor, true));
                assertThrows(IllegalStateException.class,
                        () -> servico.listarMembrosPorEstado(ag, estadoAtivo, copiaGestor));
                assertThrows(IllegalStateException.class,
                        () -> servico.listarMembrosPorEstado(ag, estadoPendente, copiaGestor));
            }

            // Construtor público de DetalheMembro valida nulo, sanitiza credenciais e preserva equals/hashCode com ID
            assertThrows(IllegalArgumentException.class, () -> new DetalheMembro(null, false, false));
            DetalheMembro dtoPublico = new DetalheMembro(regGestor.getMembro(), true, true);
            verificarSemCredenciais(dtoPublico.getMembro(), regGestor.getUtilizador().getPalavraPasse());
            assertNull(dtoPublico.getUtilizador().getPalavraPasse());
            DetalheMembro dtoComId1 = new DetalheMembro(mAdulto, false, false);
            DetalheMembro dtoComId2 = new DetalheMembro(mAdulto, false, false);
            assertEquals(dtoComId1, dtoComId2);
            assertEquals(dtoComId1.hashCode(), dtoComId2.hashCode());

            // Argumentos nulos -> IllegalArgumentException
            assertThrows(IllegalArgumentException.class,
                    () -> servico.consultarDetalheMembro(null, mAdulto, regGestor.getUtilizador()));
            assertThrows(IllegalArgumentException.class,
                    () -> servico.consultarDetalheMembro(ag, null, regGestor.getUtilizador()));
            assertThrows(IllegalArgumentException.class,
                    () -> servico.consultarDetalheMembro(ag, mAdulto, null));
        }
    }

    // =========================================================================
    // 5. D07 · Etapa 2: UC50 (Remover membro) e UC51 (Sair do agregado)
    // =========================================================================

    @Nested
    @DisplayName("D07 · Etapa 2: UC50 (Remover membro) e UC51 (Sair do agregado)")
    class Etapa2RemoverESairTests {

        private AgregadoService criarServicoCompleto(Clock clock) {
            return new AgregadoService(authService, papelGestor, estadoAtivo, estadoSaiu, estadoRemovido, clock);
        }

        private Utilizador fabricarSpoofComMesmoId(Utilizador original) {
            return new Utilizador(
                    original.getId(),
                    original.getTipoUtilizador(),
                    original.getNome(),
                    original.getEmail(),
                    original.getNif(),
                    "pbkdf2_sha256$100000$ZmFrZXNhbHQ=$ZmFrZWhhc2g=",
                    DATA_BASE,
                    null,
                    0,
                    false,
                    null,
                    true
            );
        }

        @Test
        @DisplayName("UC50: gestor remove adulto (mantém conta/agregado individual) e criança (eliminação lógica da conta), preservando histórico (RN-12, RN-18)")
        void uc50RemoverMembrosAtivaPendenteECriancaComConsistenciaPosRemocao() {
            Clock relogioSaida = Clock.fixed(INSTANTE_BASE.plusSeconds(3600), ZoneOffset.UTC);
            LocalDateTime dataSaidaEsperada = DATA_BASE.plusHours(1);
            AgregadoService servico = criarServicoCompleto(relogioSaida);

            ResultadoRegisto regGestor = authService.registarConta("Ana", "ana@exemplo.pt", "SenhaForte1!");
            ResultadoRegisto regAdulto = authService.registarConta("Bruno", "bruno@exemplo.pt", "SenhaForte2!");
            ResultadoRegisto regPendente = authService.registarConta("Carla", "carla@exemplo.pt", "SenhaForte3!");
            Utilizador criancaAtiva = criarCrianca(301L, "Inês", "ines@exemplo.pt");
            Utilizador criancaPendente = criarCrianca(302L, "Tomás", "tomas@exemplo.pt");

            ResultadoCriacaoAgregado criacao = servico.criarAgregado(regGestor.getUtilizador(), "Casa Família");
            Agregado ag = servico.atribuirIdAgregado(criacao.getAgregado(), 80L);

            Membro mAdulto = servico.registarMembro(new Membro(401L, regAdulto.getUtilizador(), ag, papelMembro,
                    estadoAtivo, null, tipoContaOutrem, new BigDecimal("1850.25"), DATA_BASE, null));
            Membro mPendente = servico.registarMembro(new Membro(402L, regPendente.getUtilizador(), ag, papelMembro,
                    estadoPendente, null, null, null, DATA_BASE, null));
            Membro mCriancaAtiva = servico.registarMembro(new Membro(null, criancaAtiva, ag, papelCrianca,
                    estadoAtivo, null, null, null, DATA_BASE, null));
            Membro mCriancaPendente = servico.registarMembro(new Membro(null, criancaPendente, ag, papelCrianca,
                    estadoPendente, null, null, null, DATA_BASE, null));

            // 1) Remover membro adulto Ativa (com perfil preenchido)
            Membro removidoAdulto = servico.removerMembro(ag, mAdulto, regGestor.getUtilizador());
            verificarSemCredenciais(removidoAdulto, regAdulto.getUtilizador().getPalavraPasse());
            assertEquals(EstadoParticipacao.DESIGNACAO_REMOVIDO,
                    removidoAdulto.getEstadoParticipacao().getDesignacao());
            assertEquals(dataSaidaEsperada, removidoAdulto.getDataSaida());
            assertFalse(removidoAdulto.isAtivo());

            // Consistência pós-remoção do adulto
            assertEquals(2, servico.listarMembrosAtivos(ag, regGestor.getUtilizador()).size()); // Gestor + Criança ativa
            List<Agregado> agregadosBruno = servico.listarAgregadosDoUtilizador(regAdulto.getUtilizador());
            assertEquals(1, agregadosBruno.size());
            assertTrue(servico.isAgregadoIndividual(agregadosBruno.get(0)));
            assertTrue(servico.consultarAgregadoIndividual(regAdulto.getUtilizador()).isPresent());
            assertTrue(regAdulto.getUtilizador().isAtivo());
            assertTrue(removidoAdulto.getUtilizador().isAtivo());

            // Ex-membro perde acesso ao agregado partilhado
            assertThrows(IllegalStateException.class,
                    () -> servico.consultarAgregado(ag, regAdulto.getUtilizador()));
            assertThrows(IllegalStateException.class,
                    () -> servico.listarMembrosAtivos(ag, regAdulto.getUtilizador()));
            assertThrows(IllegalStateException.class,
                    () -> servico.consultarDetalheMembro(ag, mAdulto, regAdulto.getUtilizador()));

            // Gestor continua a ver no histórico preservando dataSaida, tipoTrabalhador e rendimentoMensal (RN-12)
            DetalheMembro detHist = servico.consultarDetalheMembro(ag, mAdulto, regGestor.getUtilizador());
            assertEquals(EstadoParticipacao.DESIGNACAO_REMOVIDO, detHist.getEstadoParticipacao().getDesignacao());
            assertEquals(dataSaidaEsperada, detHist.getDataSaida());
            assertEquals(TipoTrabalhador.DESIGNACAO_CONTA_OUTREM, detHist.getTipoTrabalhador().getDesignacao());
            assertEquals(new BigDecimal("1850.25"), detHist.getRendimentoMensal());
            assertTrue(detHist.getUtilizador().isAtivo());

            // Segunda remoção do mesmo membro -> IllegalStateException
            assertThrows(IllegalStateException.class,
                    () -> servico.removerMembro(ag, mAdulto, regGestor.getUtilizador()));

            // 2) Remover adulto Pendente (conta e agregado individual permanecem ativos)
            Membro removidoPendente = servico.removerMembro(ag, mPendente, regGestor.getUtilizador());
            assertEquals(EstadoParticipacao.DESIGNACAO_REMOVIDO,
                    removidoPendente.getEstadoParticipacao().getDesignacao());
            assertEquals(dataSaidaEsperada, removidoPendente.getDataSaida());
            assertTrue(regPendente.getUtilizador().isAtivo());
            assertTrue(removidoPendente.getUtilizador().isAtivo());
            assertTrue(servico.consultarAgregadoIndividual(regPendente.getUtilizador()).isPresent());

            // 3) Remover Criança Ativa (usando cópia 2-hop via DetalheMembro e id == null) e Criança Pendente:
            //    eliminação lógica da conta da criança (RN-12), mantendo histórico consultável pelo gestor
            Membro copia2HopCrianca = servico.consultarDetalheMembro(ag, mCriancaAtiva, regGestor.getUtilizador())
                    .getMembro();
            Membro removidaCrianca = servico.removerMembro(ag, copia2HopCrianca, regGestor.getUtilizador());
            assertEquals(EstadoParticipacao.DESIGNACAO_REMOVIDO,
                    removidaCrianca.getEstadoParticipacao().getDesignacao());
            assertEquals(dataSaidaEsperada, removidaCrianca.getDataSaida());
            assertFalse(criancaAtiva.isAtivo());
            assertFalse(removidaCrianca.getUtilizador().isAtivo());
            DetalheMembro detHistCriancaAtiva = servico.consultarDetalheMembro(
                    ag, mCriancaAtiva, regGestor.getUtilizador());
            assertEquals(EstadoParticipacao.DESIGNACAO_REMOVIDO,
                    detHistCriancaAtiva.getEstadoParticipacao().getDesignacao());
            assertEquals(dataSaidaEsperada, detHistCriancaAtiva.getDataSaida());
            assertFalse(detHistCriancaAtiva.getUtilizador().isAtivo());
            assertThrows(IllegalStateException.class, () -> servico.consultarAgregado(ag, criancaAtiva));
            assertThrows(IllegalStateException.class, () -> servico.registarMembro(new Membro(null, criancaAtiva, ag,
                    papelCrianca, estadoAtivo, null, null, null, DATA_BASE, null)));

            Membro removidaCriancaPend = servico.removerMembro(ag, mCriancaPendente, regGestor.getUtilizador());
            assertEquals(EstadoParticipacao.DESIGNACAO_REMOVIDO,
                    removidaCriancaPend.getEstadoParticipacao().getDesignacao());
            assertEquals(dataSaidaEsperada, removidaCriancaPend.getDataSaida());
            assertFalse(criancaPendente.isAtivo());
            assertFalse(removidaCriancaPend.getUtilizador().isAtivo());
            assertThrows(IllegalStateException.class, () -> servico.consultarAgregado(ag, criancaPendente));
            assertThrows(IllegalStateException.class, () -> servico.registarMembro(new Membro(null, criancaPendente, ag,
                    papelCrianca, estadoAtivo, null, null, null, DATA_BASE, null)));

            // Histórico completo mantido no serviço (1 Gestor ativo + 4 Removidos = 5)
            assertEquals(1, servico.listarMembrosAtivos(ag, regGestor.getUtilizador()).size());
            List<Membro> removidosHistorico = servico.listarMembrosPorEstado(
                    ag, estadoRemovido, regGestor.getUtilizador());
            assertEquals(4, removidosHistorico.size());
            for (Membro mHist : removidosHistorico) {
                boolean isCriancaHist = TipoUtilizador.DESIGNACAO_CRIANCA.equalsIgnoreCase(
                        mHist.getUtilizador().getTipoUtilizador().getDesignacao());
                assertEquals(!isCriancaHist, mHist.getUtilizador().isAtivo());
            }
            assertEquals(5, servico.listarMembros(ag, regGestor.getUtilizador(), true).size());
        }

        @Test
        @DisplayName("UC50: bloqueia auto-remoção do gestor (RN-11), agregado individual (RN-18), não-gestores, alvo fabricado, ck_membro_datas e catálogo ausente/mutado")
        void uc50ValidacoesNegativasSegurancaECatalogo() {
            EstadoParticipacao saiuMutavel = new EstadoParticipacao(
                    3L, EstadoParticipacao.DESIGNACAO_SAIU, "Membro saiu");
            EstadoParticipacao removidoMutavel = new EstadoParticipacao(
                    4L, EstadoParticipacao.DESIGNACAO_REMOVIDO, "Membro removido");
            AgregadoService servico = new AgregadoService(
                    authService, papelGestor, estadoAtivo, saiuMutavel, removidoMutavel, relogio);

            ResultadoRegisto regGestor = authService.registarConta("Ana", "ana@exemplo.pt", "SenhaForte1!");
            ResultadoRegisto regMembro = authService.registarConta("Bruno", "bruno@exemplo.pt", "SenhaForte2!");
            ResultadoRegisto regExterno = authService.registarConta("Fábio", "fabio@exemplo.pt", "SenhaForte3!");
            regGestor.getUtilizador().setId(1L);
            regMembro.getUtilizador().setId(2L);
            Utilizador crianca = criarCrianca(3L, "Inês", "ines@exemplo.pt");
            Utilizador admin = criarAdministrador(99L, "Admin", "admin@exemplo.pt");

            ResultadoCriacaoAgregado criacao = servico.criarAgregado(regGestor.getUtilizador(), "Casa 1");
            Agregado ag = servico.atribuirIdAgregado(criacao.getAgregado(), 81L);
            ResultadoCriacaoAgregado outroAg = servico.criarAgregado(regGestor.getUtilizador(), "Casa 2");

            Membro mAdulto = servico.registarMembro(new Membro(501L, regMembro.getUtilizador(), ag, papelMembro,
                    estadoAtivo, null, tipoContaOutrem, new BigDecimal("1200.00"), DATA_BASE, null));
            Membro mCrianca = servico.registarMembro(new Membro(502L, crianca, ag, papelCrianca,
                    estadoAtivo, null, null, null, DATA_BASE, null));

            // Argumentos nulos -> IllegalArgumentException
            assertThrows(IllegalArgumentException.class,
                    () -> servico.removerMembro(null, mAdulto, regGestor.getUtilizador()));
            assertThrows(IllegalArgumentException.class,
                    () -> servico.removerMembro(ag, null, regGestor.getUtilizador()));
            assertThrows(IllegalArgumentException.class,
                    () -> servico.removerMembro(ag, mAdulto, null));

            // Construtor antigo da D05 sem estadoRemovido -> IllegalStateException
            AgregadoService servicoD05 = new AgregadoService(authService, papelGestor, estadoAtivo, relogio);
            ResultadoCriacaoAgregado cD05 = servicoD05.criarAgregado(regGestor.getUtilizador(), "Casa D05");
            Membro mD05 = servicoD05.registarMembro(new Membro(null, regMembro.getUtilizador(), cD05.getAgregado(),
                    papelMembro, estadoAtivo, null, null, null, DATA_BASE, null));
            assertThrows(IllegalStateException.class,
                    () -> servicoD05.removerMembro(cD05.getAgregado(), mD05, regGestor.getUtilizador()));

            // Agregado individual -> IllegalStateException (RN-18)
            assertThrows(IllegalStateException.class,
                    () -> servico.removerMembro(
                            regGestor.getAgregado(), regGestor.getMembro(), regGestor.getUtilizador()));

            // Auto-remoção do gestor -> IllegalStateException (RN-11)
            assertThrows(IllegalStateException.class,
                    () -> servico.removerMembro(ag, criacao.getMembroGestor(), regGestor.getUtilizador()));

            // Não-gestores e spoofing por ID -> IllegalStateException
            assertThrows(IllegalStateException.class,
                    () -> servico.removerMembro(ag, mCrianca, regMembro.getUtilizador()));
            assertThrows(IllegalStateException.class,
                    () -> servico.removerMembro(ag, mAdulto, crianca));
            assertThrows(IllegalStateException.class,
                    () -> servico.removerMembro(ag, mAdulto, admin));
            assertThrows(IllegalStateException.class,
                    () -> servico.removerMembro(ag, mAdulto, regExterno.getUtilizador()));
            assertThrows(IllegalStateException.class,
                    () -> servico.removerMembro(ag, mAdulto, fabricarSpoofComMesmoId(regGestor.getUtilizador())));

            // Membro de outro agregado ou fabricado externamente (mesmo copiando ID 501L) -> IllegalStateException
            assertThrows(IllegalStateException.class,
                    () -> servico.removerMembro(ag, outroAg.getMembroGestor(), regGestor.getUtilizador()));
            Membro membroFabricadoMesmoId = new Membro(501L, regMembro.getUtilizador(), ag, papelMembro,
                    estadoAtivo, null, null, null, DATA_BASE, null);
            assertThrows(IllegalStateException.class,
                    () -> servico.removerMembro(ag, membroFabricadoMesmoId, regGestor.getUtilizador()));

            // ck_membro_datas: relógio anterior à dataEntrada -> IllegalStateException sem alterar membro
            Clock relogioRecuado = Clock.fixed(INSTANTE_BASE.minusSeconds(60), ZoneOffset.UTC);
            AgregadoService servicoRecuado = criarServicoCompleto(relogioRecuado);
            ResultadoCriacaoAgregado cRec = servicoRecuado.criarAgregado(regGestor.getUtilizador(), "Casa Relógio");
            Membro mEntradaFutura = servicoRecuado.registarMembro(new Membro(null, regMembro.getUtilizador(),
                    cRec.getAgregado(), papelMembro, estadoAtivo, null, null, null, DATA_BASE, null));
            assertThrows(IllegalStateException.class,
                    () -> servicoRecuado.removerMembro(
                            cRec.getAgregado(), mEntradaFutura, regGestor.getUtilizador()));
            assertEquals(2, servicoRecuado.listarMembrosAtivos(cRec.getAgregado(), regGestor.getUtilizador()).size());

            // Catálogo mutado ANTES -> bloqueia; mutado DEPOIS e mutação da cópia devolvida não corrompem o histórico
            removidoMutavel.setDesignacao("Corrompido");
            assertThrows(IllegalStateException.class,
                    () -> servico.removerMembro(ag, mAdulto, regGestor.getUtilizador()));
            removidoMutavel.setDesignacao(EstadoParticipacao.DESIGNACAO_REMOVIDO);

            Membro copiaRemovida = servico.removerMembro(ag, mAdulto, regGestor.getUtilizador());
            copiaRemovida.setRendimentoMensal(BigDecimal.ZERO);
            copiaRemovida.getUtilizador().setNome("Adulterado");
            removidoMutavel.setDesignacao("AlteradoDepois");
            // Restaurar apenas para permitir consultar histórico e verificar cópia defensiva interna intacta
            removidoMutavel.setDesignacao(EstadoParticipacao.DESIGNACAO_REMOVIDO);

            DetalheMembro det = servico.consultarDetalheMembro(ag, mAdulto, regGestor.getUtilizador());
            assertEquals(EstadoParticipacao.DESIGNACAO_REMOVIDO, det.getEstadoParticipacao().getDesignacao());
            assertEquals(new BigDecimal("1200.00"), det.getRendimentoMensal());
            assertEquals("Bruno", det.getUtilizador().getNome());
        }

        @Test
        @DisplayName("UC51: adulto Ativa e Pendente saem voluntariamente, mantendo histórico (RN-12) e agregado individual (RN-18)")
        void uc51SaidaVoluntariaAdultoAtivaEPendente() {
            Clock relogioSaida = Clock.fixed(INSTANTE_BASE.plusSeconds(7200), ZoneOffset.UTC);
            LocalDateTime dataSaidaEsperada = DATA_BASE.plusHours(2);
            AgregadoService servico = criarServicoCompleto(relogioSaida);

            ResultadoRegisto regGestor = authService.registarConta("Ana", "ana@exemplo.pt", "SenhaForte1!");
            ResultadoRegisto regAtivo = authService.registarConta("Bruno", "bruno@exemplo.pt", "SenhaForte2!");
            ResultadoRegisto regPendente = authService.registarConta("Carla", "carla@exemplo.pt", "SenhaForte3!");

            ResultadoCriacaoAgregado criacao = servico.criarAgregado(regGestor.getUtilizador(), "Casa Partilhada");
            Agregado ag = servico.atribuirIdAgregado(criacao.getAgregado(), 82L);

            Membro mAtivo = servico.registarMembro(new Membro(601L, regAtivo.getUtilizador(), ag, papelMembro,
                    estadoAtivo, null, tipoContaOutrem, new BigDecimal("1600.00"), DATA_BASE, null));
            Membro mPendente = servico.registarMembro(new Membro(602L, regPendente.getUtilizador(), ag, papelMembro,
                    estadoPendente, null, null, null, DATA_BASE, null));

            // 1) Cópias de leitura de Utilizador (consultarDetalheMembro / listarMembrosAtivos / obterGestorAtivo)
            //    são rejeitadas como solicitante em sairDoAgregado e removerMembro (D05: copiasUtilizadorEmitidas)
            DetalheMembro detProprio = servico.consultarDetalheMembro(ag, mAtivo, regAtivo.getUtilizador());
            DetalheMembro detGestor = servico.consultarDetalheMembro(
                    ag, criacao.getMembroGestor(), regGestor.getUtilizador());
            Utilizador copiaAtivoLista = servico.listarMembrosAtivos(ag, regAtivo.getUtilizador()).stream()
                    .map(Membro::getUtilizador)
                    .filter(utilizador -> "bruno@exemplo.pt".equals(utilizador.getEmail()))
                    .findFirst()
                    .orElseThrow();
            Utilizador copiaGestorObter = servico.obterGestorAtivo(ag, regGestor.getUtilizador()).getUtilizador();
            Utilizador copiaGestorLista = servico.listarMembrosAtivos(ag, regGestor.getUtilizador()).stream()
                    .map(Membro::getUtilizador)
                    .filter(u -> "ana@exemplo.pt".equals(u.getEmail()))
                    .findFirst()
                    .orElseThrow();
            assertThrows(IllegalStateException.class,
                    () -> servico.sairDoAgregado(detProprio.getAgregado(), detProprio.getUtilizador()));
            assertThrows(IllegalStateException.class,
                    () -> servico.sairDoAgregado(ag, copiaAtivoLista));
            assertThrows(IllegalStateException.class,
                    () -> servico.sairDoAgregado(ag, copiaGestorObter));
            assertThrows(IllegalStateException.class,
                    () -> servico.removerMembro(ag, mAtivo, detGestor.getUtilizador()));
            assertThrows(IllegalStateException.class,
                    () -> servico.removerMembro(ag, mAtivo, copiaGestorObter));
            assertThrows(IllegalStateException.class,
                    () -> servico.removerMembro(ag, mAtivo, copiaGestorLista));

            // Adulto Ativa sai usando cópia 2-hop de Agregado vinda de DetalheMembro e instância canónica viva
            Membro saiuAtivo = servico.sairDoAgregado(detProprio.getAgregado(), regAtivo.getUtilizador());
            verificarSemCredenciais(saiuAtivo, regAtivo.getUtilizador().getPalavraPasse());
            assertEquals(EstadoParticipacao.DESIGNACAO_SAIU, saiuAtivo.getEstadoParticipacao().getDesignacao());
            assertEquals(dataSaidaEsperada, saiuAtivo.getDataSaida());
            assertFalse(saiuAtivo.isAtivo());

            // Consistência pós-saída
            assertEquals(1, servico.listarMembrosAtivos(ag, regGestor.getUtilizador()).size());
            List<Agregado> agregadosBruno = servico.listarAgregadosDoUtilizador(regAtivo.getUtilizador());
            assertEquals(1, agregadosBruno.size());
            assertTrue(servico.isAgregadoIndividual(agregadosBruno.get(0)));
            assertTrue(servico.consultarAgregadoIndividual(regAtivo.getUtilizador()).isPresent());
            assertTrue(regAtivo.getUtilizador().isAtivo());

            assertThrows(IllegalStateException.class, () -> servico.consultarAgregado(ag, regAtivo.getUtilizador()));
            assertThrows(IllegalStateException.class, () -> servico.listarMembrosAtivos(ag, regAtivo.getUtilizador()));
            assertThrows(IllegalStateException.class,
                    () -> servico.consultarDetalheMembro(ag, mAtivo, regAtivo.getUtilizador()));
            assertThrows(IllegalStateException.class, () -> servico.sairDoAgregado(ag, regAtivo.getUtilizador()));

            // Gestor vê histórico com tipoTrabalhador, rendimentoMensal e dataSaida preservados
            DetalheMembro histBruno = servico.consultarDetalheMembro(ag, mAtivo, regGestor.getUtilizador());
            assertEquals(EstadoParticipacao.DESIGNACAO_SAIU, histBruno.getEstadoParticipacao().getDesignacao());
            assertEquals(dataSaidaEsperada, histBruno.getDataSaida());
            assertEquals(TipoTrabalhador.DESIGNACAO_CONTA_OUTREM, histBruno.getTipoTrabalhador().getDesignacao());
            assertEquals(new BigDecimal("1600.00"), histBruno.getRendimentoMensal());

            // 2) Adulto Pendente também pode sair voluntariamente
            Membro saiuPendente = servico.sairDoAgregado(ag, regPendente.getUtilizador());
            assertEquals(EstadoParticipacao.DESIGNACAO_SAIU, saiuPendente.getEstadoParticipacao().getDesignacao());
            assertEquals(dataSaidaEsperada, saiuPendente.getDataSaida());
            assertEquals(2, servico.listarMembrosPorEstado(ag, estadoSaiu, regGestor.getUtilizador()).size());
            assertEquals(3, servico.listarMembros(ag, regGestor.getUtilizador(), true).size());
            assertNotNull(mPendente.getDataEntrada());
        }

        @Test
        @DisplayName("UC51: bloqueia saída do gestor (RN-11), de Criança (RN-18), agregado individual, spoofing, ck_membro_datas e catálogo ausente/mutado")
        void uc51ValidacoesNegativasSegurancaECatalogo() {
            EstadoParticipacao saiuMutavel = new EstadoParticipacao(
                    3L, EstadoParticipacao.DESIGNACAO_SAIU, "Membro saiu");
            EstadoParticipacao removidoMutavel = new EstadoParticipacao(
                    4L, EstadoParticipacao.DESIGNACAO_REMOVIDO, "Membro removido");
            AgregadoService servico = new AgregadoService(
                    authService, papelGestor, estadoAtivo, saiuMutavel, removidoMutavel, relogio);

            ResultadoRegisto regGestor = authService.registarConta("Ana", "ana@exemplo.pt", "SenhaForte1!");
            ResultadoRegisto regAdulto = authService.registarConta("Bruno", "bruno@exemplo.pt", "SenhaForte2!");
            ResultadoRegisto regExterno = authService.registarConta("Fábio", "fabio@exemplo.pt", "SenhaForte3!");
            regAdulto.getUtilizador().setId(22L);
            Utilizador criancaAtiva = criarCrianca(23L, "Inês", "ines@exemplo.pt");
            Utilizador criancaPendente = criarCrianca(24L, "Leo", "leo@exemplo.pt");
            Utilizador admin = criarAdministrador(99L, "Admin", "admin@exemplo.pt");

            ResultadoCriacaoAgregado criacao = servico.criarAgregado(regGestor.getUtilizador(), "Casa 2");
            Agregado ag = servico.atribuirIdAgregado(criacao.getAgregado(), 83L);
            Membro mAdulto = servico.registarMembro(new Membro(701L, regAdulto.getUtilizador(), ag, papelMembro,
                    estadoAtivo, null, tipoContaOutrem, new BigDecimal("1400.00"), DATA_BASE, null));
            servico.registarMembro(new Membro(702L, criancaAtiva, ag, papelCrianca,
                    estadoAtivo, null, null, null, DATA_BASE, null));
            servico.registarMembro(new Membro(703L, criancaPendente, ag, papelCrianca,
                    estadoPendente, null, null, null, DATA_BASE, null));

            // Argumentos nulos -> IllegalArgumentException
            assertThrows(IllegalArgumentException.class, () -> servico.sairDoAgregado(null, regAdulto.getUtilizador()));
            assertThrows(IllegalArgumentException.class, () -> servico.sairDoAgregado(ag, null));

            // Construtor antigo da D05 sem estadoSaiu -> IllegalStateException
            AgregadoService servicoD05 = new AgregadoService(authService, papelGestor, estadoAtivo, relogio);
            ResultadoCriacaoAgregado cD05 = servicoD05.criarAgregado(regGestor.getUtilizador(), "Casa D05");
            servicoD05.registarMembro(new Membro(null, regAdulto.getUtilizador(), cD05.getAgregado(),
                    papelMembro, estadoAtivo, null, null, null, DATA_BASE, null));
            assertThrows(IllegalStateException.class,
                    () -> servicoD05.sairDoAgregado(cD05.getAgregado(), regAdulto.getUtilizador()));

            // Agregado individual (RN-18), Gestor (RN-11), Criança Ativa e Pendente (RN-18), Admin, não-membro e spoof
            assertThrows(IllegalStateException.class,
                    () -> servico.sairDoAgregado(regGestor.getAgregado(), regGestor.getUtilizador()));
            assertThrows(IllegalStateException.class,
                    () -> servico.sairDoAgregado(ag, regGestor.getUtilizador()));
            assertThrows(IllegalStateException.class, () -> servico.sairDoAgregado(ag, criancaAtiva));
            assertThrows(IllegalStateException.class, () -> servico.sairDoAgregado(ag, criancaPendente));
            assertThrows(IllegalStateException.class, () -> servico.sairDoAgregado(ag, admin));
            assertThrows(IllegalStateException.class, () -> servico.sairDoAgregado(ag, regExterno.getUtilizador()));
            assertThrows(IllegalStateException.class,
                    () -> servico.sairDoAgregado(ag, fabricarSpoofComMesmoId(regAdulto.getUtilizador())));

            // ck_membro_datas: relógio anterior à dataEntrada -> IllegalStateException sem alterar membro
            Clock relogioRecuado = Clock.fixed(INSTANTE_BASE.minusSeconds(60), ZoneOffset.UTC);
            AgregadoService servicoRecuado = criarServicoCompleto(relogioRecuado);
            ResultadoCriacaoAgregado cRec = servicoRecuado.criarAgregado(regGestor.getUtilizador(), "Casa Relógio");
            servicoRecuado.registarMembro(new Membro(null, regAdulto.getUtilizador(), cRec.getAgregado(),
                    papelMembro, estadoAtivo, null, null, null, DATA_BASE, null));
            assertThrows(IllegalStateException.class,
                    () -> servicoRecuado.sairDoAgregado(cRec.getAgregado(), regAdulto.getUtilizador()));
            assertEquals(2, servicoRecuado.listarMembrosAtivos(cRec.getAgregado(), regGestor.getUtilizador()).size());

            // Catálogo mutado ANTES -> bloqueia; mutado DEPOIS e mutação da cópia devolvida não corrompem o histórico
            saiuMutavel.setDesignacao("Corrompido");
            assertThrows(IllegalStateException.class, () -> servico.sairDoAgregado(ag, regAdulto.getUtilizador()));
            saiuMutavel.setDesignacao(EstadoParticipacao.DESIGNACAO_SAIU);

            Membro copiaSaida = servico.sairDoAgregado(ag, regAdulto.getUtilizador());
            copiaSaida.setRendimentoMensal(BigDecimal.ZERO);
            copiaSaida.getUtilizador().setNome("Adulterado");
            saiuMutavel.setDesignacao("AlteradoDepois");
            saiuMutavel.setDesignacao(EstadoParticipacao.DESIGNACAO_SAIU);

            DetalheMembro det = servico.consultarDetalheMembro(ag, mAdulto, regGestor.getUtilizador());
            assertEquals(EstadoParticipacao.DESIGNACAO_SAIU, det.getEstadoParticipacao().getDesignacao());
            assertEquals(new BigDecimal("1400.00"), det.getRendimentoMensal());
            assertEquals("Bruno", det.getUtilizador().getNome());
        }

        @Test
        @DisplayName("Reentrada após saída/remoção preserva histórico anterior e encerra apenas a nova participação aberta")
        void reentradaAposSaidaERemocaoPreservaHistorico() {
            Clock relogioT1 = Clock.fixed(INSTANTE_BASE.plusSeconds(3600), ZoneOffset.UTC);
            AgregadoService servico = criarServicoCompleto(relogioT1);

            ResultadoRegisto regGestor = authService.registarConta("Ana", "ana@exemplo.pt", "SenhaForte1!");
            ResultadoRegisto regAdulto = authService.registarConta("Bruno", "bruno@exemplo.pt", "SenhaForte2!");

            ResultadoCriacaoAgregado criacao = servico.criarAgregado(regGestor.getUtilizador(), "Casa Reentrada");
            Agregado ag = servico.atribuirIdAgregado(criacao.getAgregado(), 84L);

            // Primeira entrada -> sai voluntariamente (Saiu)
            Membro entrada1 = servico.registarMembro(new Membro(801L, regAdulto.getUtilizador(), ag, papelMembro,
                    estadoAtivo, null, tipoContaOutrem, new BigDecimal("1100.00"), DATA_BASE, null));
            Membro saida1 = servico.sairDoAgregado(ag, regAdulto.getUtilizador());
            assertEquals(EstadoParticipacao.DESIGNACAO_SAIU, saida1.getEstadoParticipacao().getDesignacao());

            // Segunda entrada (reentrada) -> agora ativa novamente
            Membro entrada2 = servico.registarMembro(new Membro(802L, regAdulto.getUtilizador(), ag, papelMembro,
                    estadoAtivo, null, tipoContaOutrem, new BigDecimal("1300.00"), DATA_BASE.plusMinutes(30), null));
            assertEquals(2, servico.listarMembrosAtivos(ag, regGestor.getUtilizador()).size());
            assertEquals(3, servico.listarMembros(ag, regGestor.getUtilizador(), true).size());

            // Não-gestor não pode consultar o seu registo histórico antigo, apenas o ativo atual
            assertThrows(IllegalStateException.class,
                    () -> servico.consultarDetalheMembro(ag, entrada1, regAdulto.getUtilizador()));
            assertEquals(new BigDecimal("1300.00"),
                    servico.consultarDetalheMembro(ag, entrada2, regAdulto.getUtilizador()).getRendimentoMensal());

            // Gestor não pode remover o registo histórico já encerrado, mas pode remover a nova participação ativa
            assertThrows(IllegalStateException.class,
                    () -> servico.removerMembro(ag, entrada1, regGestor.getUtilizador()));
            Membro remocao2 = servico.removerMembro(ag, entrada2, regGestor.getUtilizador());
            assertEquals(EstadoParticipacao.DESIGNACAO_REMOVIDO, remocao2.getEstadoParticipacao().getDesignacao());

            // Ambos os registos históricos (Saiu + Removido) preservados sem interferência mútua
            assertEquals(1, servico.listarMembrosPorEstado(ag, estadoSaiu, regGestor.getUtilizador()).size());
            assertEquals(1, servico.listarMembrosPorEstado(ag, estadoRemovido, regGestor.getUtilizador()).size());
            assertEquals(3, servico.listarMembros(ag, regGestor.getUtilizador(), true).size());
        }
    }

    // =========================================================================
    // 6. D07 · Etapa 3: UC47 (Eliminar agregado — RN-11, RN-12, RN-18 e ConviteService)
    // =========================================================================

    @Nested
    @DisplayName("D07 · Etapa 3: UC47 (Eliminar agregado e cancelamento atómico de convites)")
    class Etapa3EliminarAgregadoTests {

        private EstadoConvite estadoConviteRecusado;
        private EstadoConvite estadoConviteExpirado;
        private EstadoConvite estadoConviteCancelado;

        @BeforeEach
        void configurarEstadosConvite() {
            estadoConviteRecusado = new EstadoConvite(3L, EstadoConvite.RECUSADO, "Convite recusado", true);
            estadoConviteExpirado = new EstadoConvite(4L, EstadoConvite.EXPIRADO, "Convite expirado", true);
            estadoConviteCancelado = new EstadoConvite(5L, EstadoConvite.CANCELADO, "Convite cancelado", true);
        }

        private AgregadoService criarServicoCompleto(Clock clock) {
            return new AgregadoService(authService, papelGestor, estadoAtivo, estadoSaiu, estadoRemovido, clock);
        }

        private Utilizador fabricarSpoofComMesmoId(Utilizador original) {
            return new Utilizador(
                    original.getId(),
                    original.getTipoUtilizador(),
                    original.getNome(),
                    original.getEmail(),
                    original.getNif(),
                    "pbkdf2_sha256$100000$ZmFrZXNhbHQ=$ZmFrZWhhc2g=",
                    DATA_BASE,
                    null,
                    0,
                    false,
                    null,
                    true
            );
        }

        @Test
        @DisplayName("UC47: eliminação lógica com membros ativos/pendentes/histórico, consistência pós-eliminação, isolamento da cópia e compatibilidade D05")
        void uc47EliminacaoLogicaConsistenciaPosEliminacaoECompatibilidadeD05() throws Exception {
            AgregadoService servico = criarServicoCompleto(relogio);

            ResultadoRegisto regGestor = authService.registarConta("Ana", "ana@exemplo.pt", "SenhaForte1!");
            ResultadoRegisto regAdulto = authService.registarConta("Bruno", "bruno@exemplo.pt", "SenhaForte2!");
            ResultadoRegisto regPendente = authService.registarConta("Carla", "carla@exemplo.pt", "SenhaForte3!");
            ResultadoRegisto regEx = authService.registarConta("David", "david@exemplo.pt", "SenhaForte4!");
            Utilizador crianca = criarCrianca(401L, "Inês", "ines@exemplo.pt");

            ResultadoCriacaoAgregado criacao = servico.criarAgregado(regGestor.getUtilizador(), "Casa Partilhada");
            Agregado ag = servico.atribuirIdAgregado(criacao.getAgregado(), 90L);

            Membro mAdulto = servico.registarMembro(new Membro(901L, regAdulto.getUtilizador(), ag, papelMembro,
                    estadoAtivo, null, tipoContaOutrem, new BigDecimal("1900.00"), DATA_BASE, null));
            servico.registarMembro(new Membro(902L, regPendente.getUtilizador(), ag, papelMembro,
                    estadoPendente, null, null, null, DATA_BASE, null));
            servico.registarMembro(new Membro(903L, crianca, ag, papelCrianca,
                    estadoAtivo, null, null, null, DATA_BASE, null));
            servico.registarMembro(new Membro(904L, regEx.getUtilizador(), ag, papelMembro,
                    estadoRemovido, null, null, null, DATA_BASE, DATA_BASE.plusHours(1)));

            // Guardar contagem interna antes da eliminação para provar RN-12 (zero apagamento físico)
            Field campoAgregados = AgregadoService.class.getDeclaredField("agregados");
            Field campoMembros = AgregadoService.class.getDeclaredField("membros");
            campoAgregados.setAccessible(true);
            campoMembros.setAccessible(true);
            int totalAgregadosAntes = ((List<?>) campoAgregados.get(servico)).size();
            int totalMembrosAntes = ((List<?>) campoMembros.get(servico)).size();

            // Cópias de leitura de Utilizador emitidas pelo serviço são rejeitadas como solicitante em eliminarAgregado
            DetalheAgregado detAntes = servico.consultarAgregado(ag, regGestor.getUtilizador());
            Utilizador copiaGestorDetalheAg = detAntes.getGestorAtivo().getUtilizador();
            Utilizador copiaGestorDetalheMembro = servico.consultarDetalheMembro(
                    ag, detAntes.getGestorAtivo(), regGestor.getUtilizador()).getUtilizador();
            Utilizador copiaGestorObter = servico.obterGestorAtivo(ag, regGestor.getUtilizador()).getUtilizador();
            Utilizador copiaGestorLista = servico.listarMembrosAtivos(ag, regGestor.getUtilizador()).stream()
                    .map(Membro::getUtilizador)
                    .filter(utilizador -> "ana@exemplo.pt".equals(utilizador.getEmail()))
                    .findFirst()
                    .orElseThrow();
            for (Utilizador copiaGestor : List.of(
                    copiaGestorDetalheAg, copiaGestorDetalheMembro, copiaGestorObter, copiaGestorLista)) {
                assertThrows(IllegalStateException.class,
                        () -> servico.eliminarAgregado(detAntes.getAgregado(), copiaGestor));
            }

            // Eliminar usando cópia 2-hop de Agregado vinda de DetalheAgregado e instância canónica viva do gestor
            Agregado eliminado = servico.eliminarAgregado(detAntes.getAgregado(), regGestor.getUtilizador());
            assertFalse(eliminado.isAtivo());
            assertEquals(90L, eliminado.getId());
            assertEquals("Casa Partilhada", eliminado.getNome());

            // RN-12: nenhum registo físico apagado em memória e contas Utilizador (adultos e criança) inalteradas
            assertEquals(totalAgregadosAntes, ((List<?>) campoAgregados.get(servico)).size());
            assertEquals(totalMembrosAntes, ((List<?>) campoMembros.get(servico)).size());
            assertTrue(regGestor.getUtilizador().isAtivo());
            assertTrue(regAdulto.getUtilizador().isAtivo());
            assertTrue(regPendente.getUtilizador().isAtivo());
            assertTrue(crianca.isAtivo());

            // Isolamento da cópia devolvida: tentar reativar ou renomear a cópia NÃO altera o agregado interno
            eliminado.ativar();
            eliminado.setNome("Tentativa Reativação");
            assertTrue(eliminado.isAtivo());

            // Desaparece de listagens e procurarPorId para gestor, adulto e criança
            assertEquals(1, servico.listarAgregadosDoUtilizador(regGestor.getUtilizador()).size());
            assertTrue(servico.isAgregadoIndividual(servico.listarAgregadosDoUtilizador(regGestor.getUtilizador()).get(0)));
            assertEquals(1, servico.listarAgregadosGeridosPor(regGestor.getUtilizador()).size());
            assertEquals(1, servico.listarAgregadosDoUtilizador(regAdulto.getUtilizador()).size());
            assertTrue(servico.listarAgregadosDoUtilizador(crianca).isEmpty());
            assertTrue(servico.procurarPorId(90L, regGestor.getUtilizador()).isEmpty());
            assertTrue(servico.procurarPorId(90L, regAdulto.getUtilizador()).isEmpty());

            // Todas as operações sobre o agregado eliminado (mesmo passando a cópia reativada) -> IllegalStateException
            assertThrows(IllegalStateException.class, () -> servico.consultarAgregado(eliminado, regGestor.getUtilizador()));
            assertThrows(IllegalStateException.class, () -> servico.listarMembrosAtivos(ag, regGestor.getUtilizador()));
            assertThrows(IllegalStateException.class, () -> servico.listarMembros(ag, regGestor.getUtilizador(), true));
            assertThrows(IllegalStateException.class,
                    () -> servico.listarMembrosPorEstado(ag, estadoAtivo, regGestor.getUtilizador()));
            assertThrows(IllegalStateException.class,
                    () -> servico.consultarDetalheMembro(ag, mAdulto, regGestor.getUtilizador()));
            assertThrows(IllegalStateException.class, () -> servico.obterGestorAtivo(ag, regGestor.getUtilizador()));
            ResultadoRegisto regNovo = authService.registarConta("Novo", "novo@exemplo.pt", "SenhaForte5!");
            assertThrows(IllegalStateException.class, () -> servico.registarMembro(new Membro(null,
                    regNovo.getUtilizador(), ag, papelMembro, estadoAtivo, null, null, null, DATA_BASE, null)));
            assertThrows(IllegalStateException.class,
                    () -> servico.removerMembro(ag, mAdulto, regGestor.getUtilizador()));
            assertThrows(IllegalStateException.class, () -> servico.sairDoAgregado(ag, regAdulto.getUtilizador()));
            assertThrows(IllegalStateException.class, () -> servico.eliminarAgregado(ag, regGestor.getUtilizador()));
            assertThrows(IllegalStateException.class,
                    () -> servico.eliminarAgregado(eliminado, regGestor.getUtilizador()));

            // RN-18: agregados individuais de gestor e membros permanecem ativos e permitem criar novos agregados
            assertTrue(servico.consultarAgregadoIndividual(regGestor.getUtilizador()).isPresent());
            assertTrue(servico.consultarAgregadoIndividual(regAdulto.getUtilizador()).isPresent());
            ResultadoCriacaoAgregado novoGestor = servico.criarAgregado(regGestor.getUtilizador(), "Nova Casa Ana");
            ResultadoCriacaoAgregado novoAdulto = servico.criarAgregado(regAdulto.getUtilizador(), "Nova Casa Bruno");
            assertTrue(novoGestor.getAgregado().isAtivo());
            assertTrue(novoAdulto.getAgregado().isAtivo());

            // Compatibilidade com construtor antigo da D05 (sem estadoSaiu/estadoRemovido)
            AgregadoService servicoD05 = new AgregadoService(authService, papelGestor, estadoAtivo, relogio);
            ResultadoCriacaoAgregado cD05 = servicoD05.criarAgregado(regGestor.getUtilizador(), "Casa D05");
            Agregado elimD05 = servicoD05.eliminarAgregado(cD05.getAgregado(), regGestor.getUtilizador());
            assertFalse(elimD05.isAtivo());
        }

        @Test
        @DisplayName("UC47: bloqueia agregado individual (RN-18), não-gestores (RN-11), spoofing, cópias de outro serviço/DTO público e catálogo corrompido")
        void uc47ValidacoesNegativasSegurancaERN11RN18() {
            EstadoParticipacao removidoMutavel = new EstadoParticipacao(
                    4L, EstadoParticipacao.DESIGNACAO_REMOVIDO, "Membro removido");
            AgregadoService servico = new AgregadoService(
                    authService, papelGestor, estadoAtivo, estadoSaiu, removidoMutavel, relogio);
            AgregadoService outroServico = new AgregadoService(
                    authService, papelGestor, estadoAtivo, estadoSaiu, estadoRemovido, relogio);

            ResultadoRegisto regGestor = authService.registarConta("Ana", "ana@exemplo.pt", "SenhaForte1!");
            ResultadoRegisto regMembro = authService.registarConta("Bruno", "bruno@exemplo.pt", "SenhaForte2!");
            ResultadoRegisto regPendente = authService.registarConta("Carla", "carla@exemplo.pt", "SenhaForte3!");
            ResultadoRegisto regEx = authService.registarConta("David", "david@exemplo.pt", "SenhaForte4!");
            ResultadoRegisto regExterno = authService.registarConta("Fábio", "fabio@exemplo.pt", "SenhaForte5!");
            regGestor.getUtilizador().setId(50L);
            Utilizador crianca = criarCrianca(51L, "Inês", "ines@exemplo.pt");
            Utilizador admin = criarAdministrador(99L, "Admin", "admin@exemplo.pt");

            ResultadoCriacaoAgregado criacao = servico.criarAgregado(regGestor.getUtilizador(), "Casa Protegida");
            Agregado ag = servico.atribuirIdAgregado(criacao.getAgregado(), 91L);
            servico.registarMembro(new Membro(911L, regMembro.getUtilizador(), ag, papelMembro,
                    estadoAtivo, null, null, null, DATA_BASE, null));
            servico.registarMembro(new Membro(912L, regPendente.getUtilizador(), ag, papelMembro,
                    estadoPendente, null, null, null, DATA_BASE, null));
            servico.registarMembro(new Membro(913L, crianca, ag, papelCrianca,
                    estadoAtivo, null, null, null, DATA_BASE, null));
            servico.registarMembro(new Membro(914L, regEx.getUtilizador(), ag, papelMembro,
                    estadoSaiu, null, null, null, DATA_BASE, DATA_BASE.plusMinutes(5)));

            // Argumentos nulos -> IllegalArgumentException
            assertThrows(IllegalArgumentException.class, () -> servico.eliminarAgregado(null, regGestor.getUtilizador()));
            assertThrows(IllegalArgumentException.class, () -> servico.eliminarAgregado(ag, null));

            // RN-18: agregado individual nunca pode ser eliminado
            assertThrows(IllegalStateException.class,
                    () -> servico.eliminarAgregado(regGestor.getAgregado(), regGestor.getUtilizador()));
            assertTrue(servico.consultarAgregadoIndividual(regGestor.getUtilizador()).isPresent());

            // RN-11: não-gestores (Membro, Criança, Pendente, Ex-membro, Admin, não-membro) -> IllegalStateException
            assertThrows(IllegalStateException.class, () -> servico.eliminarAgregado(ag, regMembro.getUtilizador()));
            assertThrows(IllegalStateException.class, () -> servico.eliminarAgregado(ag, crianca));
            assertThrows(IllegalStateException.class, () -> servico.eliminarAgregado(ag, regPendente.getUtilizador()));
            assertThrows(IllegalStateException.class, () -> servico.eliminarAgregado(ag, regEx.getUtilizador()));
            assertThrows(IllegalStateException.class, () -> servico.eliminarAgregado(ag, admin));
            assertThrows(IllegalStateException.class, () -> servico.eliminarAgregado(ag, regExterno.getUtilizador()));

            // Spoofing por ID, cópia de leitura do próprio serviço, cópia de outro AgregadoService e DTO público -> IllegalStateException
            assertThrows(IllegalStateException.class,
                    () -> servico.eliminarAgregado(ag, fabricarSpoofComMesmoId(regGestor.getUtilizador())));
            Utilizador copiaProprioServico = servico.obterGestorAtivo(
                    ag, regGestor.getUtilizador()).getUtilizador();
            assertThrows(IllegalStateException.class, () -> servico.eliminarAgregado(ag, copiaProprioServico));
            Utilizador copiaOutroServico = outroServico.obterGestorAtivo(
                    regGestor.getAgregado(), regGestor.getUtilizador()).getUtilizador();
            assertThrows(IllegalStateException.class, () -> servico.eliminarAgregado(ag, copiaOutroServico));
            Utilizador copiaDtoPublico = new DetalheMembro(regGestor.getMembro(), true, true).getUtilizador();
            assertThrows(IllegalStateException.class, () -> servico.eliminarAgregado(ag, copiaDtoPublico));

            // Agregado não registado -> IllegalStateException
            Agregado naoRegistado = new Agregado(999L, "Fantasma", DATA_BASE, true);
            assertThrows(IllegalStateException.class, () -> servico.eliminarAgregado(naoRegistado, regGestor.getUtilizador()));

            // Tipo de utilizador do gestor inativo (via fluxo autorizado do AuthService) -> IllegalStateException
            authService.atualizarCatalogoTipoAdulto(new TipoUtilizador(
                    tipoAdulto.getId(), TipoUtilizador.DESIGNACAO_ADULTO, tipoAdulto.getDescricao(), false));
            assertThrows(IllegalStateException.class, () -> servico.eliminarAgregado(ag, regGestor.getUtilizador()));
            authService.atualizarCatalogoTipoAdulto(tipoAdulto);

            // Catálogo corrompido -> IllegalStateException
            removidoMutavel.setDesignacao("Corrompido");
            assertThrows(IllegalStateException.class, () -> servico.eliminarAgregado(ag, regGestor.getUtilizador()));
            removidoMutavel.setDesignacao(EstadoParticipacao.DESIGNACAO_REMOVIDO);

            // Após todas as rejeições, o agregado continua ativo e íntegro
            assertTrue(servico.procurarPorId(91L, regGestor.getUtilizador()).isPresent());

            // Conta do gestor bloqueada (em conta/agregado dedicados, sem invocar desbloquear() diretamente) -> IllegalStateException
            ResultadoRegisto regGestorBloqueado = authService.registarConta(
                    "Gestor Bloqueado", "gestor.bloqueado@exemplo.pt", "SenhaForte6!");
            ResultadoCriacaoAgregado criacaoBloqueada = servico.criarAgregado(
                    regGestorBloqueado.getUtilizador(), "Casa Bloqueada");
            Agregado agBloqueado = servico.atribuirIdAgregado(criacaoBloqueada.getAgregado(), 95L);
            regGestorBloqueado.getUtilizador().bloquear(DATA_BASE);
            assertThrows(IllegalStateException.class,
                    () -> servico.eliminarAgregado(agBloqueado, regGestorBloqueado.getUtilizador()));
            assertTrue(servico.procurarPorId(91L, regGestor.getUtilizador()).isPresent());
        }

        @Test
        @DisplayName("UC47 com ConviteService: cancela pendentes válidos (incluindo duplicados), expira vencidos, preserva terminais e aceita lista vazia sem ID")
        void uc47ComConviteServiceEstadosMistosEListaVazia() {
            Clock relogioT = Clock.fixed(INSTANTE_BASE.plusSeconds(3600 * 24 * 5), ZoneOffset.UTC); // +5 dias
            LocalDateTime dataAtual = DATA_BASE.plusDays(5);
            AgregadoService servico = criarServicoCompleto(relogioT);
            ConviteService conviteService = new ConviteService(estadoConviteExpirado, relogioT);

            ResultadoRegisto regGestor = authService.registarConta("Ana", "ana@exemplo.pt", "SenhaForte1!");
            ResultadoCriacaoAgregado criacao = servico.criarAgregado(regGestor.getUtilizador(), "Casa Convites");
            Agregado ag = servico.atribuirIdAgregado(criacao.getAgregado(), 92L);

            Convite pendenteAdulto = new Convite(1L, 92L, tipoAdulto, estadoConvitePendente,
                    "a@exemplo.pt", DATA_BASE, null);
            Convite pendenteCrianca = new Convite(2L, 92L, tipoCrianca, estadoConvitePendente,
                    "c@exemplo.pt", DATA_BASE.plusDays(1), null);
            Convite pendenteVencido = new Convite(3L, 92L, tipoAdulto, estadoConvitePendente,
                    "vencido@exemplo.pt", dataAtual.minusDays(25), null);
            Convite jaAceite = new Convite(4L, 92L, tipoAdulto, estadoConviteAceite,
                    "aceite@exemplo.pt", DATA_BASE, DATA_BASE.plusHours(2));
            Convite jaRecusado = new Convite(5L, 92L, tipoAdulto, estadoConviteRecusado,
                    "recusado@exemplo.pt", DATA_BASE, DATA_BASE.plusHours(3));
            Convite jaExpirado = new Convite(6L, 92L, tipoAdulto, estadoConviteExpirado,
                    "expirado@exemplo.pt", DATA_BASE.minusDays(30), null);
            Convite jaCancelado = new Convite(7L, 92L, tipoAdulto, estadoConviteCancelado,
                    "cancelado@exemplo.pt", DATA_BASE, null);

            List<Convite> lista = List.of(
                    pendenteAdulto,
                    pendenteAdulto, // duplicado intencional por referência
                    pendenteCrianca,
                    pendenteVencido,
                    jaAceite,
                    jaRecusado,
                    jaExpirado,
                    jaCancelado
            );

            Agregado eliminado = servico.eliminarAgregado(
                    ag, regGestor.getUtilizador(), lista, conviteService, estadoConviteCancelado);
            assertFalse(eliminado.isAtivo());

            // Pendentes válidos -> Cancelado sem dataResposta
            assertEquals(EstadoConvite.CANCELADO, pendenteAdulto.getEstado().getDesignacao());
            assertNull(pendenteAdulto.getDataResposta());
            assertEquals(EstadoConvite.CANCELADO, pendenteCrianca.getEstado().getDesignacao());
            assertNull(pendenteCrianca.getDataResposta());

            // Pendente expirado -> Expirado (não bloqueou a eliminação)
            assertEquals(EstadoConvite.EXPIRADO, pendenteVencido.getEstado().getDesignacao());
            assertNull(pendenteVencido.getDataResposta());

            // Terminais inalterados
            assertEquals(EstadoConvite.ACEITE, jaAceite.getEstado().getDesignacao());
            assertEquals(DATA_BASE.plusHours(2), jaAceite.getDataResposta());
            assertEquals(EstadoConvite.RECUSADO, jaRecusado.getEstado().getDesignacao());
            assertEquals(DATA_BASE.plusHours(3), jaRecusado.getDataResposta());
            assertEquals(EstadoConvite.EXPIRADO, jaExpirado.getEstado().getDesignacao());
            assertEquals(EstadoConvite.CANCELADO, jaCancelado.getEstado().getDesignacao());

            // Mutar estadoCancelado depois não corrompe estado guardado nos convites cancelados
            estadoConviteCancelado.setAtivo(false);
            assertTrue(pendenteAdulto.getEstado().isAtivo());
            estadoConviteCancelado.setAtivo(true);

            // Lista vazia funciona mesmo em agregado ainda sem ID (id == null)
            ResultadoCriacaoAgregado semId = servico.criarAgregado(regGestor.getUtilizador(), "Casa Sem ID");
            Agregado elimSemId = servico.eliminarAgregado(
                    semId.getAgregado(), regGestor.getUtilizador(), List.of(), conviteService, estadoConviteCancelado);
            assertFalse(elimSemId.isAtivo());
        }

        @Test
        @DisplayName("UC47 com ConviteService: atomicidade total (tudo ou nada) perante falhas de validação")
        void uc47ComConviteServiceAtomicidadeTudoOuNada() {
            AgregadoService servico = criarServicoCompleto(relogio);
            ConviteService conviteService = new ConviteService(estadoConviteExpirado, relogio);

            ResultadoRegisto regGestor = authService.registarConta("Ana", "ana@exemplo.pt", "SenhaForte1!");
            ResultadoRegisto regMembro = authService.registarConta("Bruno", "bruno@exemplo.pt", "SenhaForte2!");
            ResultadoCriacaoAgregado criacao = servico.criarAgregado(regGestor.getUtilizador(), "Casa Atómica");
            Agregado ag = servico.atribuirIdAgregado(criacao.getAgregado(), 93L);
            servico.registarMembro(new Membro(null, regMembro.getUtilizador(), ag, papelMembro,
                    estadoAtivo, null, null, null, DATA_BASE, null));

            Convite pendenteValido = new Convite(10L, 93L, tipoAdulto, estadoConvitePendente,
                    "valido@exemplo.pt", DATA_BASE, null);
            Convite conviteOutroAg = new Convite(11L, 999L, tipoAdulto, estadoConvitePendente,
                    "outro@exemplo.pt", DATA_BASE, null);
            Convite pendenteFuturo = new Convite(12L, 93L, tipoAdulto, estadoConvitePendente,
                    "futuro@exemplo.pt", DATA_BASE.plusHours(1), null);

            // 1) Argumentos nulos ou estadoCancelado inválido/inativo -> IllegalArgumentException sem mutações
            assertThrows(IllegalArgumentException.class, () -> servico.eliminarAgregado(
                    ag, regGestor.getUtilizador(), null, conviteService, estadoConviteCancelado));
            assertThrows(IllegalArgumentException.class, () -> servico.eliminarAgregado(
                    ag, regGestor.getUtilizador(), List.of(pendenteValido), null, estadoConviteCancelado));
            assertThrows(IllegalArgumentException.class, () -> servico.eliminarAgregado(
                    ag, regGestor.getUtilizador(), List.of(pendenteValido), conviteService, null));
            assertThrows(IllegalArgumentException.class, () -> servico.eliminarAgregado(
                    ag, regGestor.getUtilizador(), List.of(pendenteValido), conviteService, estadoConviteRecusado));
            EstadoConvite canceladoInativo = new EstadoConvite(5L, EstadoConvite.CANCELADO, "Inativo", false);
            assertThrows(IllegalArgumentException.class, () -> servico.eliminarAgregado(
                    ag, regGestor.getUtilizador(), List.of(pendenteValido), conviteService, canceladoInativo));

            // 2) Elemento nulo após convite válido -> IllegalArgumentException, nenhum convite nem agregado alterados
            List<Convite> listaComNulo = new java.util.ArrayList<>();
            listaComNulo.add(pendenteValido);
            listaComNulo.add(null);
            assertThrows(IllegalArgumentException.class, () -> servico.eliminarAgregado(
                    ag, regGestor.getUtilizador(), listaComNulo, conviteService, estadoConviteCancelado));
            assertEquals(EstadoConvite.PENDENTE, pendenteValido.getEstado().getDesignacao());
            assertTrue(servico.procurarPorId(93L, regGestor.getUtilizador()).isPresent());

            // 3) Convite de outro agregado após convite válido -> IllegalStateException, zero mutações
            assertThrows(IllegalStateException.class, () -> servico.eliminarAgregado(
                    ag, regGestor.getUtilizador(), List.of(pendenteValido, conviteOutroAg),
                    conviteService, estadoConviteCancelado));
            assertEquals(EstadoConvite.PENDENTE, pendenteValido.getEstado().getDesignacao());
            assertEquals(EstadoConvite.PENDENTE, conviteOutroAg.getEstado().getDesignacao());
            assertTrue(servico.procurarPorId(93L, regGestor.getUtilizador()).isPresent());

            // 4) Convite pendente com dataEnvio futura após convite válido -> IllegalStateException, zero mutações
            assertThrows(IllegalStateException.class, () -> servico.eliminarAgregado(
                    ag, regGestor.getUtilizador(), List.of(pendenteValido, pendenteFuturo),
                    conviteService, estadoConviteCancelado));
            assertEquals(EstadoConvite.PENDENTE, pendenteValido.getEstado().getDesignacao());
            assertEquals(EstadoConvite.PENDENTE, pendenteFuturo.getEstado().getDesignacao());
            assertTrue(servico.procurarPorId(93L, regGestor.getUtilizador()).isPresent());

            // 5) Agregado sem ID (id == null) com lista não vazia -> IllegalStateException, zero mutações
            ResultadoCriacaoAgregado semId = servico.criarAgregado(regGestor.getUtilizador(), "Casa Sem ID");
            assertThrows(IllegalStateException.class, () -> servico.eliminarAgregado(
                    semId.getAgregado(), regGestor.getUtilizador(), List.of(pendenteValido),
                    conviteService, estadoConviteCancelado));
            assertEquals(EstadoConvite.PENDENTE, pendenteValido.getEstado().getDesignacao());
            assertTrue(servico.consultarAgregado(semId.getAgregado(), regGestor.getUtilizador()).getAgregado().isAtivo());

            // 6) Não-gestor ou agregado individual na sobrecarga com ConviteService -> zero mutações
            assertThrows(IllegalStateException.class, () -> servico.eliminarAgregado(
                    ag, regMembro.getUtilizador(), List.of(pendenteValido), conviteService, estadoConviteCancelado));
            assertThrows(IllegalStateException.class, () -> servico.eliminarAgregado(
                    regGestor.getAgregado(), regGestor.getUtilizador(), List.of(), conviteService, estadoConviteCancelado));
            assertEquals(EstadoConvite.PENDENTE, pendenteValido.getEstado().getDesignacao());
            assertTrue(servico.procurarPorId(93L, regGestor.getUtilizador()).isPresent());
        }
    }

    // =========================================================================
    // 7. Correções da revisão independente D07 (B1, B2, B3 e registarMembro)
    // =========================================================================

    @Nested
    @DisplayName("D07 · Correções da revisão independente (B1, B2, B3 e validações registarMembro)")
    class CorrecoesRevisaoD07Tests {

        private EstadoConvite estadoConviteExpirado;
        private EstadoConvite estadoConviteCancelado;

        @BeforeEach
        void configurarEstadosConvite() {
            estadoConviteExpirado = new EstadoConvite(4L, EstadoConvite.EXPIRADO, "Convite expirado", true);
            estadoConviteCancelado = new EstadoConvite(5L, EstadoConvite.CANCELADO, "Convite cancelado", true);
        }

        private AgregadoService criarServicoCompleto(Clock clock) {
            return new AgregadoService(authService, papelGestor, estadoAtivo, estadoSaiu, estadoRemovido, clock);
        }

        @Test
        @DisplayName("B1: Membro e Criança não veem tipoTrabalhador/rendimentoMensal/convite de terceiros em listagens/consultas (1-hop e 2-hop), mas Gestor vê tudo")
        void b1PrivacidadeTerceirosEmConsultasEListagens1HopE2Hop() throws Exception {
            AgregadoService servico = criarServicoCompleto(relogio);

            ResultadoRegisto regGestor = authService.registarConta("Ana Gestora", "ana@exemplo.pt", "SenhaForte1!");
            ResultadoRegisto regM1 = authService.registarConta("Bruno M1", "bruno@exemplo.pt", "SenhaForte2!");
            ResultadoRegisto regM2 = authService.registarConta("Carla M2", "carla@exemplo.pt", "SenhaForte3!");
            Utilizador crianca = criarCrianca(601L, "Inês", "ines@exemplo.pt");

            ResultadoCriacaoAgregado criacao = servico.criarAgregado(regGestor.getUtilizador(), "Casa Privacidade");
            Agregado ag = servico.atribuirIdAgregado(criacao.getAgregado(), 120L);

            // Definir tipoTrabalhador e rendimentoMensal no MembroGerido canónico do gestor deste agregado
            Field campoMembros = AgregadoService.class.getDeclaredField("membros");
            campoMembros.setAccessible(true);
            @SuppressWarnings("unchecked")
            List<MembroGerido> internos = (List<MembroGerido>) campoMembros.get(servico);
            for (MembroGerido mg : internos) {
                if (mg.getAgregado() != null && Long.valueOf(120L).equals(mg.getAgregado().getId())) {
                    mg.setTipoTrabalhador(tipoContaOutrem);
                    mg.setRendimentoMensal(new BigDecimal("3000.00"));
                }
            }

            Convite convM1 = new Convite(1001L, 120L, tipoAdulto, estadoConviteAceite,
                    "bruno@exemplo.pt", DATA_BASE, DATA_BASE.plusMinutes(1));
            Convite convM2 = new Convite(1002L, 120L, tipoAdulto, estadoConviteAceite,
                    "carla@exemplo.pt", DATA_BASE, DATA_BASE.plusMinutes(2));
            Convite convCrianca = new Convite(1003L, 120L, tipoCrianca, estadoConviteAceite,
                    "ines@exemplo.pt", DATA_BASE, DATA_BASE.plusMinutes(3));

            servico.registarMembro(new Membro(1101L, regM1.getUtilizador(), ag, papelMembro, estadoAtivo,
                    convM1, tipoContaOutrem, new BigDecimal("1500.00"), DATA_BASE, null));
            servico.registarMembro(new Membro(1102L, regM2.getUtilizador(), ag, papelMembro, estadoAtivo,
                    convM2, tipoContaOutrem, new BigDecimal("2200.00"), DATA_BASE, null));
            servico.registarMembro(new Membro(1103L, crianca, ag, papelCrianca, estadoAtivo,
                    convCrianca, null, null, DATA_BASE, null));

            // 1) Membro 1 (não-gestor): vê os seus próprios dados, mas terceiros vêm redigidos
            Membro gestorVistoPorM1 = servico.obterGestorAtivo(ag, regM1.getUtilizador());
            assertNull(gestorVistoPorM1.getTipoTrabalhador());
            assertNull(gestorVistoPorM1.getRendimentoMensal());
            assertNull(gestorVistoPorM1.getConvite());
            verificarSemCredenciais(gestorVistoPorM1, regGestor.getUtilizador().getPalavraPasse());

            verificarListaRedigidaPara(servico.listarMembrosAtivos(ag, regM1.getUtilizador()),
                    "bruno@exemplo.pt", new BigDecimal("1500.00"), true);
            verificarListaRedigidaPara(servico.listarMembrosPorEstado(ag, estadoAtivo, regM1.getUtilizador()),
                    "bruno@exemplo.pt", new BigDecimal("1500.00"), true);

            // DetalheAgregado: 1.ª chamada e 2.ª chamada (2-hop) mantêm redação de terceiros
            DetalheAgregado detM1 = servico.consultarAgregado(ag, regM1.getUtilizador());
            assertNull(detM1.getGestorAtivo().getTipoTrabalhador());
            assertNull(detM1.getGestorAtivo().getRendimentoMensal());
            assertNull(detM1.getGestorAtivo().getConvite());
            verificarListaRedigidaPara(detM1.getMembrosAtivos(), "bruno@exemplo.pt", new BigDecimal("1500.00"), true);
            verificarListaRedigidaPara(detM1.getMembrosAtivos(), "bruno@exemplo.pt", new BigDecimal("1500.00"), true);

            // Cópia redigida de terceiro de DetalheAgregado continua bloqueada em consultarDetalheMembro,
            // enquanto a própria cópia 2-hop continua a funcionar
            Membro copiaPropriaM1 = null;
            Membro copiaTerceiroM2 = null;
            for (Membro membro : detM1.getMembrosAtivos()) {
                if ("bruno@exemplo.pt".equals(membro.getUtilizador().getEmail())) {
                    copiaPropriaM1 = membro;
                } else if ("carla@exemplo.pt".equals(membro.getUtilizador().getEmail())) {
                    copiaTerceiroM2 = membro;
                }
            }
            assertNotNull(copiaPropriaM1);
            assertNotNull(copiaTerceiroM2);
            Membro alvoTerceiro = copiaTerceiroM2;
            assertThrows(IllegalStateException.class,
                    () -> servico.consultarDetalheMembro(ag, alvoTerceiro, regM1.getUtilizador()));
            assertEquals(new BigDecimal("1500.00"),
                    servico.consultarDetalheMembro(ag, copiaPropriaM1, regM1.getUtilizador()).getRendimentoMensal());

            // 2) Criança (não-gestor): todos os adultos vêm sem tipoTrabalhador/rendimentoMensal/convite; o próprio convite mantém-se
            Membro gestorVistoPorCrianca = servico.obterGestorAtivo(ag, crianca);
            assertNull(gestorVistoPorCrianca.getTipoTrabalhador());
            assertNull(gestorVistoPorCrianca.getRendimentoMensal());
            verificarListaRedigidaPara(servico.listarMembrosAtivos(ag, crianca), "ines@exemplo.pt", null, true);
            verificarListaRedigidaPara(servico.listarMembrosPorEstado(ag, estadoAtivo, crianca), "ines@exemplo.pt", null, true);
            DetalheAgregado detCrianca = servico.consultarAgregado(ag, crianca);
            assertNull(detCrianca.getGestorAtivo().getRendimentoMensal());
            verificarListaRedigidaPara(detCrianca.getMembrosAtivos(), "ines@exemplo.pt", null, true);

            // 3) Gestor: continua a ver todos os dados completos em todas as consultas
            Membro gestorVistoPorSi = servico.obterGestorAtivo(ag, regGestor.getUtilizador());
            assertEquals(new BigDecimal("3000.00"), gestorVistoPorSi.getRendimentoMensal());
            assertEquals(TipoTrabalhador.DESIGNACAO_CONTA_OUTREM, gestorVistoPorSi.getTipoTrabalhador().getDesignacao());

            for (Membro membroDaLista : servico.listarMembrosAtivos(ag, regGestor.getUtilizador())) {
                String email = membroDaLista.getUtilizador().getEmail();
                if ("ana@exemplo.pt".equals(email)) {
                    assertEquals(new BigDecimal("3000.00"), membroDaLista.getRendimentoMensal());
                } else if ("bruno@exemplo.pt".equals(email)) {
                    assertEquals(new BigDecimal("1500.00"), membroDaLista.getRendimentoMensal());
                    assertNotNull(membroDaLista.getConvite());
                } else if ("carla@exemplo.pt".equals(email)) {
                    assertEquals(new BigDecimal("2200.00"), membroDaLista.getRendimentoMensal());
                    assertNotNull(membroDaLista.getConvite());
                } else if ("ines@exemplo.pt".equals(email)) {
                    assertNotNull(membroDaLista.getConvite());
                }
            }
            DetalheAgregado detGestor = servico.consultarAgregado(ag, regGestor.getUtilizador());
            assertEquals(new BigDecimal("3000.00"), detGestor.getGestorAtivo().getRendimentoMensal());
        }

        private void verificarListaRedigidaPara(List<Membro> lista, String emailProprio,
                                                BigDecimal rendimentoProprioEsperado, boolean esperaConviteProprio) {
            assertEquals(4, lista.size());
            for (Membro membro : lista) {
                assertNull(membro.getUtilizador().getPalavraPasse());
                if (emailProprio.equals(membro.getUtilizador().getEmail())) {
                    assertEquals(rendimentoProprioEsperado, membro.getRendimentoMensal());
                    if (esperaConviteProprio) {
                        assertNotNull(membro.getConvite());
                    }
                } else {
                    assertNull(membro.getTipoTrabalhador(), "tipoTrabalhador de terceiro deve ser omitido.");
                    assertNull(membro.getRendimentoMensal(), "rendimentoMensal de terceiro deve ser omitido.");
                    assertNull(membro.getConvite(), "convite de terceiro deve ser omitido.");
                }
            }
        }

        @Test
        @DisplayName("B2: duas passagens em eliminarAgregado protegem contra estadoExpirado inativo e toleram TOCTOU na fronteira dos 21 dias")
        void b2AtomicidadeDuasPassagensEToctouFronteira21Dias() {
            // Subcaso 1: estadoExpirado do ConviteService mutado para inativo antes da eliminação
            Clock relogioT = Clock.fixed(INSTANTE_BASE.plusSeconds(3600L * 24 * 5), ZoneOffset.UTC);
            LocalDateTime agoraT = DATA_BASE.plusDays(5);
            AgregadoService servico = criarServicoCompleto(relogioT);
            EstadoConvite expiradoMutavel = new EstadoConvite(4L, EstadoConvite.EXPIRADO, "Expirado", true);
            ConviteService conviteService = new ConviteService(expiradoMutavel, relogioT);

            ResultadoRegisto regGestor = authService.registarConta("Ana", "ana@exemplo.pt", "SenhaForte1!");
            ResultadoCriacaoAgregado criacao = servico.criarAgregado(regGestor.getUtilizador(), "Casa B2");
            Agregado ag = servico.atribuirIdAgregado(criacao.getAgregado(), 121L);

            Convite cValido = new Convite(2001L, 121L, tipoAdulto, estadoConvitePendente,
                    "valido@exemplo.pt", DATA_BASE, null);
            Convite cVencido = new Convite(2002L, 121L, tipoAdulto, estadoConvitePendente,
                    "vencido@exemplo.pt", agoraT.minusDays(25), null);

            // Sabotar estadoExpirado após a construção do ConviteService
            expiradoMutavel.setAtivo(false);

            assertThrows(IllegalArgumentException.class, () -> servico.eliminarAgregado(
                    ag, regGestor.getUtilizador(), List.of(cValido, cVencido),
                    conviteService, estadoConviteCancelado));

            // Passagem 1 falhou ANTES de cancelar cValido e ANTES de desativar o agregado
            assertEquals(EstadoConvite.PENDENTE, cValido.getEstado().getDesignacao());
            assertEquals(EstadoConvite.PENDENTE, cVencido.getEstado().getDesignacao());
            assertTrue(servico.procurarPorId(121L, regGestor.getUtilizador()).isPresent());

            // Subcaso 2 (TOCTOU): Clock dinâmico cruza a fronteira exata dos 21 dias entre Passagem 1 e Passagem 2
            Instant inicio = INSTANTE_BASE;
            Instant antesDaFronteira = inicio.plusSeconds(21L * 24 * 3600 - 1); // 20d 23h 59m 59s
            Instant depoisDaFronteira = inicio.plusSeconds(21L * 24 * 3600 + 1); // 21d 00h 00m 01s

            Clock relogioToctou = new Clock() {
                private int chamadas = 0;

                @Override
                public java.time.ZoneId getZone() {
                    return ZoneOffset.UTC;
                }

                @Override
                public Clock withZone(java.time.ZoneId zone) {
                    return this;
                }

                @Override
                public Instant instant() {
                    chamadas++;
                    // Chamadas 1 e 2 = Passagem 1 (consultarEstado c1 e c2) -> ainda antes da fronteira
                    // Chamada 3 = Passagem 2 cancelar(c1) -> ainda antes da fronteira
                    // Chamada 4+ = Passagem 2 cancelar(c2) -> cruza a fronteira dos 21 dias!
                    return (chamadas <= 3) ? antesDaFronteira : depoisDaFronteira;
                }
            };

            AgregadoService servicoToctou = criarServicoCompleto(Clock.fixed(antesDaFronteira, ZoneOffset.UTC));
            ConviteService conviteServiceToctou = new ConviteService(estadoConviteExpirado, relogioToctou);

            ResultadoCriacaoAgregado criacao2 = servicoToctou.criarAgregado(regGestor.getUtilizador(), "Casa TOCTOU");
            Agregado ag2 = servicoToctou.atribuirIdAgregado(criacao2.getAgregado(), 122L);

            Convite c1 = new Convite(2003L, 122L, tipoAdulto, estadoConvitePendente,
                    "c1@exemplo.pt", LocalDateTime.ofInstant(inicio, ZoneOffset.UTC).plusDays(5), null);
            Convite c2Fronteira = new Convite(2004L, 122L, tipoAdulto, estadoConvitePendente,
                    "c2@exemplo.pt", LocalDateTime.ofInstant(inicio, ZoneOffset.UTC), null);

            Agregado eliminado = servicoToctou.eliminarAgregado(
                    ag2, regGestor.getUtilizador(), List.of(c1, c2Fronteira),
                    conviteServiceToctou, estadoConviteCancelado);

            assertFalse(eliminado.isAtivo());
            assertEquals(EstadoConvite.CANCELADO, c1.getEstado().getDesignacao());
            assertNull(c1.getDataResposta());
            assertEquals(EstadoConvite.EXPIRADO, c2Fronteira.getEstado().getDesignacao());
            assertNull(c2Fronteira.getDataResposta());
        }

        @Test
        @DisplayName("B3: consultarDetalheMembro rejeita membroAlvo fabricado por ID com mensagem uniforme (sem oráculo de enumeração)")
        void b3RejeicaoUniformeDeMembroAlvoFabricadoPorId() {
            AgregadoService servico = criarServicoCompleto(relogio);
            AgregadoService outroServico = criarServicoCompleto(relogio);

            ResultadoRegisto regGestor = authService.registarConta("Ana", "ana@exemplo.pt", "SenhaForte1!");
            ResultadoRegisto regMembro = authService.registarConta("Bruno", "bruno@exemplo.pt", "SenhaForte2!");

            ResultadoCriacaoAgregado c1 = servico.criarAgregado(regGestor.getUtilizador(), "Casa A");
            Agregado agA = servico.atribuirIdAgregado(c1.getAgregado(), 130L);
            ResultadoCriacaoAgregado c2 = servico.criarAgregado(regGestor.getUtilizador(), "Casa B");
            Agregado agB = servico.atribuirIdAgregado(c2.getAgregado(), 131L);

            servico.registarMembro(new Membro(3001L, regMembro.getUtilizador(), agA, papelMembro, estadoAtivo,
                    null, tipoContaOutrem, new BigDecimal("1500.00"), DATA_BASE, null));
            servico.registarMembro(new Membro(3002L, regMembro.getUtilizador(), agB, papelMembro, estadoAtivo,
                    null, null, null, DATA_BASE, null));

            Membro fabricadoMesmoAg = new Membro(3001L, regMembro.getUtilizador(), agA, papelMembro, estadoAtivo,
                    null, null, null, DATA_BASE, null);
            Membro fabricadoOutroAg = new Membro(3002L, regMembro.getUtilizador(), agB, papelMembro, estadoAtivo,
                    null, null, null, DATA_BASE, null);
            Membro fabricadoInexistente = new Membro(3999L, regMembro.getUtilizador(), agA, papelMembro, estadoAtivo,
                    null, null, null, DATA_BASE, null);
            Membro copiaOutroServico = outroServico.obterGestorAtivo(
                    regGestor.getAgregado(), regGestor.getUtilizador());
            Membro copiaDtoPublico = new DetalheMembro(
                    new Membro(3001L, regMembro.getUtilizador(), agA, papelMembro, estadoAtivo,
                            null, null, null, DATA_BASE, null),
                    false, false).getMembro();

            IllegalStateException e1 = assertThrows(IllegalStateException.class,
                    () -> servico.consultarDetalheMembro(agA, fabricadoMesmoAg, regGestor.getUtilizador()));
            IllegalStateException e2 = assertThrows(IllegalStateException.class,
                    () -> servico.consultarDetalheMembro(agA, fabricadoOutroAg, regGestor.getUtilizador()));
            IllegalStateException e3 = assertThrows(IllegalStateException.class,
                    () -> servico.consultarDetalheMembro(agA, fabricadoInexistente, regGestor.getUtilizador()));
            IllegalStateException e4 = assertThrows(IllegalStateException.class,
                    () -> servico.consultarDetalheMembro(agA, copiaOutroServico, regGestor.getUtilizador()));
            IllegalStateException e5 = assertThrows(IllegalStateException.class,
                    () -> servico.consultarDetalheMembro(agA, copiaDtoPublico, regGestor.getUtilizador()));
            IllegalStateException e6 = assertThrows(IllegalStateException.class,
                    () -> servico.consultarDetalheMembro(agA, fabricadoMesmoAg, regMembro.getUtilizador()));

            assertEquals(e1.getMessage(), e2.getMessage());
            assertEquals(e1.getMessage(), e3.getMessage());
            assertEquals(e1.getMessage(), e4.getMessage());
            assertEquals(e1.getMessage(), e5.getMessage());
            assertEquals(e1.getMessage(), e6.getMessage());
        }

        @Test
        @DisplayName("Melhoria registarMembro: valida os 4 estados SQL, impede duplicação de participação aberta e bloqueia segundo Gestor Pendente")
        void registarMembroValidaEstadosSqlEParticipacaoAbertaUnica() {
            AgregadoService servico = criarServicoCompleto(relogio);

            ResultadoRegisto regGestor = authService.registarConta("Ana", "ana@exemplo.pt", "SenhaForte1!");
            ResultadoRegisto regM1 = authService.registarConta("Bruno", "bruno@exemplo.pt", "SenhaForte2!");
            ResultadoRegisto regM2 = authService.registarConta("Carla", "carla@exemplo.pt", "SenhaForte3!");
            ResultadoRegisto regM3 = authService.registarConta("David", "david@exemplo.pt", "SenhaForte4!");

            ResultadoCriacaoAgregado criacao = servico.criarAgregado(regGestor.getUtilizador(), "Casa Regras");
            Agregado ag = servico.atribuirIdAgregado(criacao.getAgregado(), 140L);

            // 1) Estado fora dos 4 valores exatos do SQL -> IllegalArgumentException
            EstadoParticipacao estadoInvalido = new EstadoParticipacao(99L, "Recusado", "Estado antigo");
            assertThrows(IllegalArgumentException.class, () -> servico.registarMembro(
                    new Membro(null, regM1.getUtilizador(), ag, papelMembro, estadoInvalido,
                            null, null, null, DATA_BASE, null)));

            // 2) Segundo Gestor em estado Pendente -> IllegalStateException
            assertThrows(IllegalStateException.class, () -> servico.registarMembro(
                    new Membro(null, regM1.getUtilizador(), ag, papelGestor, estadoPendente,
                            null, null, null, DATA_BASE, null)));

            // 3) Duplicação Ativa + Pendente -> IllegalStateException
            servico.registarMembro(new Membro(null, regM1.getUtilizador(), ag, papelMembro, estadoAtivo,
                    null, null, null, DATA_BASE, null));
            assertThrows(IllegalStateException.class, () -> servico.registarMembro(
                    new Membro(null, regM1.getUtilizador(), ag, papelMembro, estadoPendente,
                            null, null, null, DATA_BASE, null)));

            // 4) Duplicação Pendente + Pendente e Pendente + Ativa -> IllegalStateException
            servico.registarMembro(new Membro(null, regM2.getUtilizador(), ag, papelMembro, estadoPendente,
                    null, null, null, DATA_BASE, null));
            assertThrows(IllegalStateException.class, () -> servico.registarMembro(
                    new Membro(null, regM2.getUtilizador(), ag, papelMembro, estadoPendente,
                            null, null, null, DATA_BASE, null)));
            assertThrows(IllegalStateException.class, () -> servico.registarMembro(
                    new Membro(null, regM2.getUtilizador(), ag, papelMembro, estadoAtivo,
                            null, null, null, DATA_BASE, null)));

            // 5) Registo histórico (Saiu) seguido de nova entrada Pendente continua permitido (reentrada)
            servico.registarMembro(new Membro(null, regM3.getUtilizador(), ag, papelMembro, estadoSaiu,
                    null, null, null, DATA_BASE, DATA_BASE.plusMinutes(5)));
            Membro reentrada = servico.registarMembro(new Membro(null, regM3.getUtilizador(), ag, papelMembro,
                    estadoPendente, null, null, null, DATA_BASE.plusMinutes(10), null));
            assertEquals(EstadoParticipacao.DESIGNACAO_PENDENTE, reentrada.getEstadoParticipacao().getDesignacao());
        }
    }
}
