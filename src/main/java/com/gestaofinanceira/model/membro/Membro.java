package com.gestaofinanceira.model.membro;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.convite.Convite;
import com.gestaofinanceira.model.convite.EstadoConvite;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Representa a participação (classe de associação) de um utilizador num agregado.
 */
public class Membro implements EntidadeIdentificavel {

    // Limites compatíveis com DECIMAL(12,2) na base de dados
    public static final BigDecimal MAX_RENDIMENTO_MENSAL = new BigDecimal("9999999999.99");
    public static final int MAX_CASAS_DECIMAIS = 2;

    private Long id;
    private Utilizador utilizador;
    private Agregado agregado;
    private PapelAgregado papelAgregado;
    private EstadoParticipacao estadoParticipacao;
    private Convite convite;
    private TipoTrabalhador tipoTrabalhador;
    private BigDecimal rendimentoMensal;
    private LocalDateTime dataEntrada;
    private LocalDateTime dataSaida;

    /**
     * Construtor por omissão.
     */
    public Membro() {
    }

    /**
     * Construtor para criar uma nova participação num agregado (sem convite nem perfil preenchido).
     *
     * @param utilizador         utilizador associado
     * @param agregado           agregado ao qual pertence
     * @param papelAgregado      papel exercido no agregado
     * @param estadoParticipacao estado inicial da participação ({@code Pendente} ou {@code Ativa})
     * @throws IllegalArgumentException se algum argumento obrigatório for inválido ou se o estado inicial for final
     */
    public Membro(Utilizador utilizador, Agregado agregado, PapelAgregado papelAgregado,
                  EstadoParticipacao estadoParticipacao) {
        this(null, utilizador, agregado, papelAgregado, estadoParticipacao,
                null, null, null, LocalDateTime.now(), null);
        if (!isEstadoSemSaida(estadoParticipacao)) {
            throw new IllegalArgumentException(
                    "O estado inicial de uma nova participação deve ser 'Pendente' ou 'Ativa'.");
        }
    }

    /**
     * Construtor completo (ex.: ao carregar da base de dados).
     *
     * @param id                 identificador do membro (opcional antes da persistência)
     * @param utilizador         utilizador associado
     * @param agregado           agregado ao qual pertence
     * @param papelAgregado      papel exercido no agregado
     * @param estadoParticipacao estado da participação
     * @param convite            convite de origem (opcional e único)
     * @param tipoTrabalhador    tipo de trabalhador (opcional)
     * @param rendimentoMensal   rendimento mensal em euros (opcional, maior ou igual a zero)
     * @param dataEntrada        data e hora de entrada no agregado
     * @param dataSaida          data e hora de saída do agregado (opcional, maior ou igual à entrada)
     * @throws IllegalArgumentException se algum argumento ou invariante for inválido
     */
    public Membro(Long id, Utilizador utilizador, Agregado agregado, PapelAgregado papelAgregado,
                  EstadoParticipacao estadoParticipacao, Convite convite, TipoTrabalhador tipoTrabalhador,
                  BigDecimal rendimentoMensal, LocalDateTime dataEntrada, LocalDateTime dataSaida) {
        ValidacaoId.validar(id);
        setId(id);
        setUtilizador(utilizador);
        setAgregado(agregado);
        setPapelAgregado(papelAgregado);
        setEstadoParticipacao(estadoParticipacao);
        setConvite(convite);
        setTipoTrabalhador(tipoTrabalhador);
        setRendimentoMensal(rendimentoMensal);
        setDataEntrada(dataEntrada);
        setDataSaida(dataSaida);
    }

    /**
     * Devolve o identificador do membro.
     *
     * @return identificador ou {@code null} se ainda não estiver persistido
     */
    public Long getId() {
        return id;
    }

    /**
     * Define o identificador do membro.
     *
     * @param id identificador positivo ou {@code null}
     * @throws IllegalArgumentException se {@code id} for menor ou igual a zero
     */
    public void setId(Long id) {
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        this.id = id;
    }

    /**
     * Devolve o utilizador associado a esta participação.
     *
     * @return utilizador associado
     */
    public Utilizador getUtilizador() {
        return utilizador;
    }

    /**
     * Define o utilizador associado a esta participação.
     *
     * @param utilizador utilizador obrigatório
     * @throws IllegalArgumentException se {@code utilizador} for {@code null}
     */
    public void setUtilizador(Utilizador utilizador) {
        if (utilizador == null) {
            throw new IllegalArgumentException("O utilizador do membro é obrigatório.");
        }
        this.utilizador = utilizador;
    }

    /**
     * Devolve o agregado ao qual o membro pertence.
     *
     * @return agregado associado
     */
    public Agregado getAgregado() {
        return agregado;
    }

    /**
     * Define o agregado ao qual o membro pertence.
     *
     * @param agregado agregado obrigatório
     * @throws IllegalArgumentException se {@code agregado} for {@code null} ou incompatível com o convite
     */
    public void setAgregado(Agregado agregado) {
        if (agregado == null) {
            throw new IllegalArgumentException("O agregado do membro é obrigatório.");
        }
        if (this.convite != null && (agregado.getId() == null
                || this.convite.getAgregadoId() != agregado.getId().longValue())) {
            throw new IllegalArgumentException("O agregado não coincide com o agregado do convite associado.");
        }
        this.agregado = agregado;
    }

    /**
     * Devolve o papel do membro no agregado.
     *
     * @return papel no agregado
     */
    public PapelAgregado getPapelAgregado() {
        return papelAgregado;
    }

    /**
     * Define o papel do membro no agregado.
     *
     * @param papelAgregado papel obrigatório
     * @throws IllegalArgumentException se {@code papelAgregado} for {@code null}
     */
    public void setPapelAgregado(PapelAgregado papelAgregado) {
        if (papelAgregado == null) {
            throw new IllegalArgumentException("O papel no agregado é obrigatório.");
        }
        this.papelAgregado = papelAgregado;
    }

    /**
     * Devolve o estado da participação do membro.
     *
     * @return estado da participação
     */
    public EstadoParticipacao getEstadoParticipacao() {
        return estadoParticipacao;
    }

    /**
     * Define o estado da participação do membro.
     *
     * @param estadoParticipacao estado obrigatório
     * @throws IllegalArgumentException se for {@code null} ou incoerente com {@code dataSaida}
     */
    public void setEstadoParticipacao(EstadoParticipacao estadoParticipacao) {
        if (estadoParticipacao == null) {
            throw new IllegalArgumentException("O estado da participação é obrigatório.");
        }
        if (this.dataSaida != null && isEstadoSemSaida(estadoParticipacao)) {
            throw new IllegalArgumentException(
                    "Não é possível definir o estado '" + estadoParticipacao.getDesignacao()
                            + "' quando existe data de saída registada.");
        }
        this.estadoParticipacao = estadoParticipacao;
    }

    /**
     * Devolve o convite que deu origem à entrada do membro, se existir.
     *
     * @return convite associado ou {@code null}
     */
    public Convite getConvite() {
        return convite;
    }

    /**
     * Define o convite opcional que deu origem à participação.
     *
     * @param convite convite associado ou {@code null}
     * @throws IllegalArgumentException se o convite pertencer a outro agregado
     */
    public void setConvite(Convite convite) {
        if (convite != null && (this.agregado == null || this.agregado.getId() == null
                || convite.getAgregadoId() != this.agregado.getId().longValue())) {
            throw new IllegalArgumentException("O agregado do membro deve ter o mesmo ID que o agregado do convite.");
        }
        this.convite = convite;
    }

    /**
     * Devolve o tipo de trabalhador do membro, se definido.
     *
     * @return tipo de trabalhador ou {@code null}
     */
    public TipoTrabalhador getTipoTrabalhador() {
        return tipoTrabalhador;
    }

    /**
     * Define o tipo de trabalhador do membro (opcional, ex.: crianças).
     *
     * @param tipoTrabalhador tipo de trabalhador ou {@code null}
     */
    public void setTipoTrabalhador(TipoTrabalhador tipoTrabalhador) {
        this.tipoTrabalhador = tipoTrabalhador;
    }

    /**
     * Devolve o rendimento mensal do membro, se definido.
     *
     * @return rendimento mensal ou {@code null}
     */
    public BigDecimal getRendimentoMensal() {
        return rendimentoMensal;
    }

    /**
     * Define o rendimento mensal do membro (opcional).
     *
     * @param rendimentoMensal valor maior ou igual a zero (até 10 dígitos inteiros e 2 casas decimais) ou {@code null}
     * @throws IllegalArgumentException se o valor for negativo, exceder o limite ou tiver mais de 2 casas decimais
     */
    public void setRendimentoMensal(BigDecimal rendimentoMensal) {
        if (rendimentoMensal != null) {
            if (rendimentoMensal.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("O rendimento mensal não pode ser negativo.");
            }
            if (rendimentoMensal.compareTo(MAX_RENDIMENTO_MENSAL) > 0) {
                throw new IllegalArgumentException(
                        "O rendimento mensal não pode exceder " + MAX_RENDIMENTO_MENSAL + ".");
            }
            if (rendimentoMensal.stripTrailingZeros().scale() > MAX_CASAS_DECIMAIS) {
                throw new IllegalArgumentException(
                        "O rendimento mensal não pode ter mais de " + MAX_CASAS_DECIMAIS + " casas decimais.");
            }
        }
        this.rendimentoMensal = rendimentoMensal;
    }

    /**
     * Devolve a data e hora de entrada do membro no agregado.
     *
     * @return data e hora de entrada
     */
    public LocalDateTime getDataEntrada() {
        return dataEntrada;
    }

    /**
     * Define a data e hora de entrada do membro no agregado.
     *
     * @param dataEntrada data e hora de entrada obrigatória
     * @throws IllegalArgumentException se for {@code null} ou posterior a {@code dataSaida}
     */
    public void setDataEntrada(LocalDateTime dataEntrada) {
        if (dataEntrada == null) {
            throw new IllegalArgumentException("A data de entrada do membro é obrigatória.");
        }
        if (this.dataSaida != null && this.dataSaida.isBefore(dataEntrada)) {
            throw new IllegalArgumentException("A data de entrada não pode ser posterior à data de saída.");
        }
        this.dataEntrada = dataEntrada;
    }

    /**
     * Devolve a data e hora de saída do membro do agregado, se existir.
     *
     * @return data e hora de saída ou {@code null}
     */
    public LocalDateTime getDataSaida() {
        return dataSaida;
    }

    /**
     * Define a data e hora de saída do membro do agregado (opcional).
     *
     * @param dataSaida data e hora de saída (maior ou igual à entrada) ou {@code null}
     * @throws IllegalArgumentException se for anterior a {@code dataEntrada} ou incompatível com o estado atual
     */
    public void setDataSaida(LocalDateTime dataSaida) {
        if (dataSaida != null) {
            if (this.dataEntrada != null && dataSaida.isBefore(this.dataEntrada)) {
                throw new IllegalArgumentException("A data de saída não pode ser anterior à data de entrada.");
            }
            if (isEstadoSemSaida(this.estadoParticipacao)) {
                throw new IllegalArgumentException(
                        "Não é possível definir data de saída para uma participação com estado '"
                                + this.estadoParticipacao.getDesignacao() + "'.");
            }
        }
        this.dataSaida = dataSaida;
    }

    /**
     * Indica se o membro tem participação ativa e sem data de saída registada.
     *
     * @return {@code true} se o estado for {@code Ativa} e {@code dataSaida} for {@code null}
     */
    public boolean isAtivo() {
        return this.estadoParticipacao != null
                && EstadoParticipacao.DESIGNACAO_ATIVA.equalsIgnoreCase(this.estadoParticipacao.getDesignacao())
                && this.dataSaida == null;
    }

    public boolean isAdultoNoAgregado() {
        if (utilizador == null || utilizador.getTipoUtilizador() == null || papelAgregado == null) return false;
        String papel = papelAgregado.getDesignacao();
        return TipoUtilizador.DESIGNACAO_ADULTO.equalsIgnoreCase(utilizador.getTipoUtilizador().getDesignacao())
                && (PapelAgregado.MEMBRO.equalsIgnoreCase(papel) || PapelAgregado.GESTOR.equalsIgnoreCase(papel));
    }

    /** RF-AGR-03. A criança pendente aguarda o convite. Só o adulto convidado aguarda o orçamento. */
    public boolean aguardaPropostaOrcamento() {
        return isAdultoNoAgregado() && PapelAgregado.MEMBRO.equalsIgnoreCase(papelAgregado.getDesignacao())
                && dataSaida == null && estadoParticipacao != null
                && EstadoParticipacao.DESIGNACAO_PENDENTE.equalsIgnoreCase(estadoParticipacao.getDesignacao())
                && convite != null && convite.getTipoUtilizadorId().equals(utilizador.getTipoUtilizadorId())
                && EstadoConvite.ACEITE.equals(convite.getEstado().getDesignacao());
    }

    /**
     * Regista o encerramento da participação do membro (saída voluntária ou remoção).
     *
     * @param estadoFinal estado final ({@code Saiu} ou {@code Removido})
     * @param dataSaida   data e hora de saída (igual ou posterior à data de entrada)
     * @throws IllegalArgumentException se o estado final ou a data de saída forem inválidos
     * @throws IllegalStateException    se faltarem dados obrigatórios do membro ou se a participação já estiver encerrada
     */
    public void registarSaida(EstadoParticipacao estadoFinal, LocalDateTime dataSaida) {
        if (!isEstadoFinal(estadoFinal)) {
            throw new IllegalArgumentException("O estado final da saída deve ser 'Saiu' ou 'Removido'.");
        }
        if (dataSaida == null) {
            throw new IllegalArgumentException("A data de saída é obrigatória.");
        }
        if (this.utilizador == null || this.agregado == null || this.papelAgregado == null
                || this.estadoParticipacao == null || this.dataEntrada == null) {
            throw new IllegalStateException(
                    "Os dados obrigatórios do membro (utilizador, agregado, papel, estado e data de entrada) têm de estar definidos.");
        }
        if (this.dataSaida != null || isEstadoFinal(this.estadoParticipacao)) {
            throw new IllegalStateException("A participação do membro já foi encerrada.");
        }
        if (dataSaida.isBefore(this.dataEntrada)) {
            throw new IllegalArgumentException("A data de saída não pode ser anterior à data de entrada.");
        }
        this.estadoParticipacao = estadoFinal;
        this.dataSaida = dataSaida;
    }

    private static boolean isEstadoSemSaida(EstadoParticipacao estado) {
        if (estado == null || estado.getDesignacao() == null) {
            return false;
        }
        return EstadoParticipacao.DESIGNACAO_PENDENTE.equalsIgnoreCase(estado.getDesignacao())
                || EstadoParticipacao.DESIGNACAO_ATIVA.equalsIgnoreCase(estado.getDesignacao());
    }

    private static boolean isEstadoFinal(EstadoParticipacao estado) {
        if (estado == null || estado.getDesignacao() == null) {
            return false;
        }
        return EstadoParticipacao.DESIGNACAO_SAIU.equalsIgnoreCase(estado.getDesignacao())
                || EstadoParticipacao.DESIGNACAO_REMOVIDO.equalsIgnoreCase(estado.getDesignacao());
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Membro)) {
            return false;
        }
        Membro outro = (Membro) obj;
        return this.id != null && this.id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        return Membro.class.hashCode();
    }

    @Override
    public String toString() {
        return "Membro{"
                + "id=" + id
                + ", utilizadorId=" + (utilizador != null ? utilizador.getId() : null)
                + ", agregadoId=" + (agregado != null ? agregado.getId() : null)
                + ", papelAgregado='" + (papelAgregado != null ? papelAgregado.getDesignacao() : null) + '\''
                + ", estadoParticipacao='" + (estadoParticipacao != null ? estadoParticipacao.getDesignacao() : null) + '\''
                + ", conviteId=" + (convite != null ? convite.getId() : null)
                + ", tipoTrabalhador='" + (tipoTrabalhador != null ? tipoTrabalhador.getDesignacao() : null) + '\''
                + ", rendimentoMensal=" + rendimentoMensal
                + ", dataEntrada=" + dataEntrada
                + ", dataSaida=" + dataSaida
                + '}';
    }
}
