package com.gestaofinanceira.controller.consultaralertas;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import com.gestaofinanceira.model.utilizador.Utilizador;

/**
 * Servico de consulta e detalhe de alertas (D19 / PK4).
 *
 * Isola a camada de apresentacao (JavaFX) de SQL/JDBC e regras de consulta/calculo
 * (dependentes de D14/D17), garantindo que apenas participacoes do utilizador
 * autenticado sao consultadas. Pode ser populado/ligado aos servicos de
 * orcamento e movimentos quando disponiveis.
 */
public class ConsultaAlertasService {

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

    public record AlertaLinha(
            Long membroId,
            Long agregadoId,
            int ano,
            String rubricaNome,
            double valorPrevisto,
            double valorGasto,
            double percentagem,
            String estado,
            String detalhe
    ) {}

    private final List<MembroOpcao> participacoes = new ArrayList<>();
    private final List<AlertaLinha> alertasDisponiveis = new ArrayList<>();
    private int limiarAvisoPredefinido = ConfiguracaoAlertas.LIMIAR_AVISO_PREDEFINIDO;
    private int limiarExcessoPredefinido = ConfiguracaoAlertas.LIMIAR_EXCESSO_PREDEFINIDO;

    public void definirLimiaresPredefinidos(int limiarAviso, int limiarExcesso) {
        if (limiarAviso <= 0 || limiarAviso >= limiarExcesso) {
            throw new IllegalArgumentException("Os limiares devem cumprir 0 < aviso < excesso.");
        }
        this.limiarAvisoPredefinido = limiarAviso;
        this.limiarExcessoPredefinido = limiarExcesso;
    }

    public int getLimiarAvisoPredefinido() {
        return limiarAvisoPredefinido;
    }

    public int getLimiarExcessoPredefinido() {
        return limiarExcessoPredefinido;
    }

    public void registarParticipacao(MembroOpcao participacao) {
        Objects.requireNonNull(participacao, "A participacao e obrigatoria.");
        participacoes.removeIf(p -> p.membroId().equals(participacao.membroId()));
        participacoes.add(participacao);
    }

    public void registarAlerta(AlertaLinha alerta) {
        Objects.requireNonNull(alerta, "O alerta e obrigatorio.");
        alertasDisponiveis.add(alerta);
    }

    /**
     * Lista apenas as participacoes pertencentes ao utilizador autenticado.
     */
    public List<MembroOpcao> listarParticipacoesDoUtilizador(Utilizador utilizadorAtual) {
        validarSessaoUtilizador(utilizadorAtual);
        Long userId = utilizadorAtual.getId();

        List<MembroOpcao> doUtilizador = new ArrayList<>();
        for (MembroOpcao op : participacoes) {
            if (userId.equals(op.utilizadorId())) {
                doUtilizador.add(op);
            }
        }
        return List.copyOf(doUtilizador);
    }

    /**
     * Consulta os alertas disponiveis para um membro/agregado e ano, verificando
     * que a participacao pertence ao utilizador autenticado.
     */
    public List<AlertaLinha> consultarAlertas(
            Utilizador utilizadorAtual,
            MembroOpcao participacao,
            int ano,
            String filtroEstado
    ) {
        validarSessaoUtilizador(utilizadorAtual);
        Objects.requireNonNull(participacao, "Seleciona uma participacao/agregado.");
        validarPertencaAgregado(utilizadorAtual, participacao);

        if (ano < 2000 || ano > 2100) {
            throw new IllegalArgumentException("O ano deve estar entre 2000 e 2100.");
        }

        String filtro = (filtroEstado == null || filtroEstado.isBlank()) ? "Todos" : filtroEstado.trim();
        List<AlertaLinha> resultado = new ArrayList<>();

        for (AlertaLinha linha : alertasDisponiveis) {
            boolean mesmoContexto = participacao.membroId().equals(linha.membroId())
                    && participacao.agregadoId().equals(linha.agregadoId())
                    && linha.ano() == ano;
            if (!mesmoContexto) {
                continue;
            }
            if ("Todos".equalsIgnoreCase(filtro) || filtro.equalsIgnoreCase(linha.estado())) {
                resultado.add(linha);
            }
        }
        return resultado;
    }

    public void validarSessaoUtilizador(Utilizador utilizadorAtual) {
        if (utilizadorAtual == null) {
            throw new SecurityException("Sessao invalida: e necessario um utilizador autenticado para consultar alertas.");
        }
        if (utilizadorAtual.getId() == null) {
            throw new SecurityException("Sessao invalida: o utilizador autenticado nao tem identificador.");
        }
        if (!utilizadorAtual.isAtivo()) {
            throw new SecurityException("Utilizador inativo sem permissao para consultar alertas.");
        }
        if (utilizadorAtual.isBloqueado()) {
            throw new SecurityException("Utilizador bloqueado sem permissao para consultar alertas.");
        }
    }

    public void validarPertencaAgregado(Utilizador utilizadorAtual, MembroOpcao participacao) {
        validarSessaoUtilizador(utilizadorAtual);
        Objects.requireNonNull(participacao, "A participacao e obrigatoria.");
        if (!utilizadorAtual.getId().equals(participacao.utilizadorId())) {
            throw new SecurityException("Acesso negado: o agregado/participacao selecionado nao pertence ao utilizador autenticado.");
        }
    }
}