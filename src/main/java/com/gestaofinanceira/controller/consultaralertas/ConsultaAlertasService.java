package com.gestaofinanceira.controller.consultaralertas;

import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.Sessao;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Consulta e detalhe de alertas (D19 / PK4).
 *
 * <p><b>Identidade:</b> a sessão oficial é a do {@link AuthService} (PK1, PR #44). Uma {@link Sessao}
 * só é aceite se for a sessão ativa que o {@code AuthService} devolve nesse momento. Uma sessão
 * terminada, expirada ou de outro login é recusada.
 *
 * <p><b>Autorização:</b> a participação não é confiada ao chamador. Cada pedido (consulta, detalhe e
 * limiares) é validado contra a lista de participações carregada da fonte de confiança (repositório de
 * membros). Um {@link MembroOpcao} forjado com ids de outra pessoa ou de outro agregado é recusado.
 * Além do id, o e-mail do utilizador da sessão tem de coincidir com o da participação: o e-mail da conta
 * só muda através do {@code AuthService.editarPerfil}, por isso um id alterado à mão no objeto da sessão
 * não chega para passar por outra pessoa.
 *
 * <p><b>Dados:</b> chegam por construtor (carregamento de arranque) e ficam em listas imutáveis.
 * Não há método público para alterar participações, alertas ou limiares depois da construção.
 */
public class ConsultaAlertasService {

    /** Limiares predefinidos, alinhados com ConfiguracaoAlertas do modelo. */
    public static final int LIMIAR_AVISO_PREDEFINIDO = 80;
    public static final int LIMIAR_EXCESSO_PREDEFINIDO = 100;

    private static final List<String> ESTADOS_VALIDOS = List.of("Todos", "Aviso", "Excesso", "Normal");
    private static final int ANO_MINIMO = 2000;
    private static final int ANO_MAXIMO = 2100;
    private static final String SESSAO_INVALIDA =
            "Sessao invalida ou terminada: e necessario iniciar sessao para consultar alertas.";
    private static final String ACESSO_NEGADO =
            "Acesso negado: a participacao selecionada nao esta disponivel para o utilizador autenticado.";

    /** Vista de uma participação para o ecrã. Não confere autorização por si só. */
    public record MembroOpcao(Long membroId, Long agregadoId, Long utilizadorId, String rotulo) {
        public MembroOpcao {
            Objects.requireNonNull(membroId, "O identificador do membro e obrigatorio.");
            Objects.requireNonNull(agregadoId, "O identificador do agregado e obrigatorio.");
            Objects.requireNonNull(utilizadorId, "O identificador do utilizador e obrigatorio.");
            Objects.requireNonNull(rotulo, "O rotulo da participacao e obrigatorio.");
        }

        @Override
        public String toString() {
            return rotulo;
        }
    }

    /**
     * Participação tal como está na fonte de confiança (tabela membro, junta com utilizador).
     * {@code ativa} = estado de participação "Ativa", sem data de saída, e agregado ativo.
     * Os limiares vêm de configuracao_alertas do membro (0..1 por membro no SQL);
     * sem configuração ativa usam-se os predefinidos 80/100.
     */
    public record ParticipacaoConfiavel(Long membroId, Long agregadoId, Long utilizadorId, String utilizadorEmail,
                                        String rotulo, boolean ativa, int limiarAviso, int limiarExcesso) {
        public ParticipacaoConfiavel {
            Objects.requireNonNull(membroId, "O identificador do membro e obrigatorio.");
            Objects.requireNonNull(agregadoId, "O identificador do agregado e obrigatorio.");
            Objects.requireNonNull(utilizadorId, "O identificador do utilizador e obrigatorio.");
            Objects.requireNonNull(utilizadorEmail, "O e-mail do utilizador e obrigatorio.");
            Objects.requireNonNull(rotulo, "O rotulo da participacao e obrigatorio.");
            if (utilizadorEmail.isBlank()) {
                throw new IllegalArgumentException("O e-mail do utilizador e obrigatorio.");
            }
            if (limiarAviso <= 0 || limiarAviso >= limiarExcesso) {
                throw new IllegalArgumentException("Os limiares devem cumprir 0 < aviso < excesso.");
            }
        }

        /** Participação sem configuração de alertas própria: limiares predefinidos. */
        public ParticipacaoConfiavel(Long membroId, Long agregadoId, Long utilizadorId, String utilizadorEmail,
                                     String rotulo, boolean ativa) {
            this(membroId, agregadoId, utilizadorId, utilizadorEmail, rotulo, ativa,
                    LIMIAR_AVISO_PREDEFINIDO, LIMIAR_EXCESSO_PREDEFINIDO);
        }
    }

    /** Limiares do semáforo da participação consultada. */
    public record Limiares(int aviso, int excesso) { }

    /** Linha de alerta. Valores monetários em BigDecimal, nunca em double. */
    public record AlertaLinha(
            Long membroId,
            Long agregadoId,
            int ano,
            String rubricaNome,
            BigDecimal valorPrevisto,
            BigDecimal valorGasto,
            BigDecimal percentagem,
            String estado,
            String detalhe
    ) {
        public AlertaLinha {
            Objects.requireNonNull(membroId, "O membro do alerta e obrigatorio.");
            Objects.requireNonNull(agregadoId, "O agregado do alerta e obrigatorio.");
            Objects.requireNonNull(rubricaNome, "A categoria do alerta é obrigatória.");
            Objects.requireNonNull(valorPrevisto, "O valor orçamentado é obrigatório.");
            Objects.requireNonNull(valorGasto, "O valor gasto e obrigatorio.");
            Objects.requireNonNull(percentagem, "A percentagem e obrigatoria.");
            Objects.requireNonNull(estado, "O estado do alerta e obrigatorio.");
        }
    }

    private final AuthService autenticacao;
    private final List<ParticipacaoConfiavel> participacoes;
    private final List<AlertaLinha> alertas;

    public ConsultaAlertasService(
            AuthService autenticacao,
            List<ParticipacaoConfiavel> participacoes,
            List<AlertaLinha> alertas
    ) {
        this.autenticacao = Objects.requireNonNull(autenticacao, "O servico de autenticacao e obrigatorio.");

        this.participacoes = List.copyOf(Objects.requireNonNull(participacoes, "As participacoes sao obrigatorias."));
        Set<Long> ids = new HashSet<>();
        for (ParticipacaoConfiavel participacao : this.participacoes) {
            if (!ids.add(participacao.membroId())) {
                throw new IllegalArgumentException("Participacao duplicada para o membro " + participacao.membroId() + ".");
            }
        }
        this.alertas = List.copyOf(Objects.requireNonNull(alertas, "Os alertas sao obrigatorios."));
        for (AlertaLinha alerta : this.alertas) {
            ParticipacaoConfiavel dona = procurarPorMembro(alerta.membroId());
            if (dona == null || !dona.agregadoId().equals(alerta.agregadoId())) {
                throw new IllegalArgumentException("O alerta da categoria \"" + alerta.rubricaNome()
                        + "\" nao corresponde a nenhuma participacao carregada.");
            }
        }
    }

    /** Participações ATIVAS do utilizador da sessão, obtidas da fonte de confiança. */
    public List<MembroOpcao> listarParticipacoesDoUtilizador(Sessao sessao) {
        Utilizador utilizador = exigirUtilizadorDaSessao(sessao);
        List<MembroOpcao> resultado = new ArrayList<>();
        for (ParticipacaoConfiavel participacao : participacoes) {
            if (participacao.ativa() && pertenceA(participacao, utilizador)) {
                resultado.add(new MembroOpcao(participacao.membroId(), participacao.agregadoId(), participacao.utilizadorId(), participacao.rotulo()));
            }
        }
        return List.copyOf(resultado);
    }

    /** Valida que o pedido corresponde a uma participação ativa do utilizador da sessão. */
    public void validarPertencaAgregado(Sessao sessao, MembroOpcao pedido) {
        resolverParticipacao(sessao, pedido);
    }

    /** Limiares da participação pedida, com a mesma validação de acesso da consulta. */
    public Limiares obterLimiares(Sessao sessao, MembroOpcao pedido) {
        ParticipacaoConfiavel participacao = resolverParticipacao(sessao, pedido);
        return new Limiares(participacao.limiarAviso(), participacao.limiarExcesso());
    }

    public List<AlertaLinha> consultarAlertas(Sessao sessao, MembroOpcao pedido, int ano, String filtroEstado) {
        ParticipacaoConfiavel participacao = resolverParticipacao(sessao, pedido);
        validarAno(ano);
        String filtro = normalizarFiltro(filtroEstado);
        List<AlertaLinha> resultado = new ArrayList<>();
        for (AlertaLinha alerta : alertas) {
            if (mesmoContexto(participacao, alerta, ano) && ("Todos".equals(filtro) || filtro.equalsIgnoreCase(alerta.estado()))) {
                resultado.add(alerta);
            }
        }
        return List.copyOf(resultado);
    }

    /** Detalhe de um alerta concreto, com a mesma validação de participação da consulta. */
    public Optional<AlertaLinha> obterDetalhe(Sessao sessao, MembroOpcao pedido, int ano, String rubricaNome) {
        ParticipacaoConfiavel participacao = resolverParticipacao(sessao, pedido);
        validarAno(ano);
        Objects.requireNonNull(rubricaNome, "A categoria é obrigatória.");
        for (AlertaLinha alerta : alertas) {
            if (mesmoContexto(participacao, alerta, ano) && rubricaNome.equals(alerta.rubricaNome())) {
                return Optional.of(alerta);
            }
        }
        return Optional.empty();
    }

    // ------------------------------------------------------------------ autorização

    /**
     * Aceita a sessão só se for a sessão ativa do {@link AuthService}. O {@code obterSessaoAtiva()}
     * já termina a sessão se a conta ficou inativa ou bloqueada; as verificações seguintes são uma
     * segunda barreira e exigem uma conta já gravada (com id).
     */
    private Utilizador exigirUtilizadorDaSessao(Sessao sessao) {
        if (sessao == null) {
            throw new SecurityException(SESSAO_INVALIDA);
        }
        Sessao ativa = autenticacao.obterSessaoAtiva().orElse(null);
        if (ativa == null || ativa != sessao || !ativa.isAtiva()) {
            throw new SecurityException(SESSAO_INVALIDA);
        }
        Utilizador utilizador = ativa.getUtilizador();
        if (utilizador == null || !utilizador.isAtivo() || utilizador.isBloqueado()
                || utilizador.getId() == null || utilizador.getEmail() == null) {
            throw new SecurityException(SESSAO_INVALIDA);
        }
        return utilizador;
    }

    /**
     * Resolve o pedido contra a fonte de confiança. Os ids que vêm no pedido só são usados para
     * comparar: se não batem com o registo, o pedido é recusado (não se substitui por valores internos).
     */
    private ParticipacaoConfiavel resolverParticipacao(Sessao sessao, MembroOpcao pedido) {
        Utilizador utilizador = exigirUtilizadorDaSessao(sessao);
        Objects.requireNonNull(pedido, "Seleciona uma participacao.");

        ParticipacaoConfiavel registo = procurarPorMembro(pedido.membroId());
        boolean valida = registo != null
                && registo.ativa()
                && pertenceA(registo, utilizador)
                && registo.agregadoId().equals(pedido.agregadoId())
                && registo.utilizadorId().equals(pedido.utilizadorId());
        if (!valida) {
            // Mensagem unica de proposito: nao revela se o membro existe nem a quem pertence.
            throw new SecurityException(ACESSO_NEGADO);
        }
        return registo;
    }

    /** O id e o e-mail da conta têm de coincidir com os da participação. */
    private static boolean pertenceA(ParticipacaoConfiavel participacao, Utilizador utilizador) {
        return participacao.utilizadorId().equals(utilizador.getId())
                && normalizarEmail(participacao.utilizadorEmail()).equals(normalizarEmail(utilizador.getEmail()));
    }

    private static String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private ParticipacaoConfiavel procurarPorMembro(Long membroId) {
        for (ParticipacaoConfiavel participacao : participacoes) {
            if (participacao.membroId().equals(membroId)) {
                return participacao;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ validação

    private static boolean mesmoContexto(ParticipacaoConfiavel participacao, AlertaLinha alerta, int ano) {
        return participacao.membroId().equals(alerta.membroId()) && participacao.agregadoId().equals(alerta.agregadoId()) && alerta.ano() == ano;
    }

    private static void validarAno(int ano) {
        if (ano < ANO_MINIMO || ano > ANO_MAXIMO) {
            throw new IllegalArgumentException("O ano deve estar entre " + ANO_MINIMO + " e " + ANO_MAXIMO + ".");
        }
    }

    /** Aceita apenas os estados conhecidos; devolve a designação canónica. */
    private static String normalizarFiltro(String filtro) {
        if (filtro == null || filtro.isBlank()) {
            return "Todos";
        }
        String limpo = filtro.trim();
        for (String estado : ESTADOS_VALIDOS) {
            if (estado.equalsIgnoreCase(limpo)) {
                return estado;
            }
        }
        throw new IllegalArgumentException("Filtro de estado desconhecido: " + limpo + ".");
    }
}