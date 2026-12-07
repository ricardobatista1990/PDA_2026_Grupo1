package com.gestaofinanceira.model.orcamento;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import com.gestaofinanceira.model.agregado.Agregado;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Orçamento anual de um agregado (PK2, cartão M18).
 * Tabela SQL: orcamento_anual (id, agregado_id, ano, data_confirmacao, data_fecho, ativo).
 *
 * <p>Regras da classe:
 * <ul>
 *   <li>só se cria um orçamento NOVO para um agregado ativo (o construtor completo, usado
 *       ao ler da base de dados, aceita agregados já desativados);</li>
 *   <li>agregado obrigatório e ano entre 2000 e 2100 (ambos fixos depois de criado);</li>
 *   <li>dataConfirmacao e dataFecho opcionais; só se fecha um orçamento já confirmado
 *       e a data de fecho nunca é anterior à de confirmação;</li>
 *   <li>o estado (rascunho/confirmado/fechado) é derivado das datas, não é guardado.</li>
 * </ul>
 *
 * <p>Fica no service: "um orçamento por agregado/ano" (UNIQUE no SQL), gerar e duplicar
 * orçamentos e o fecho MENSAL (M20 · FechoMensal), que não se confunde com este fecho anual.
 *
 * @author Ricardo Batista
 */
public final class OrcamentoAnual implements EntidadeIdentificavel {

    public static final int ANO_MINIMO = 2000;
    public static final int ANO_MAXIMO = 2100;

    /** Estado derivado das datas; não existe coluna na base de dados. */
    public enum Estado { RASCUNHO, CONFIRMADO, FECHADO }

    private Long id;                     // null = ainda não gravado
    private final Agregado agregado;
    private final int ano;
    private LocalDateTime dataConfirmacao;  // null = por confirmar
    private LocalDateTime dataFecho;        // null = ano aberto
    private boolean ativo;

    /** Novo orçamento: por confirmar, aberto e ativo. O agregado tem de estar ativo. */
    public OrcamentoAnual(Agregado agregado, int ano) {
        this(null, agregado, ano, null, null, true);
        if (!agregado.isAtivo()) {
            throw new IllegalArgumentException("Não se cria um orçamento para um agregado desativado.");
        }
    }

    /** Construtor completo (por exemplo, ao ler da base de dados). */
    public OrcamentoAnual(Long id, Agregado agregado, int ano,
                          LocalDateTime dataConfirmacao, LocalDateTime dataFecho, boolean ativo) {
        ValidacaoId.validar(id);
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("O identificador do orçamento deve ser positivo.");
        }
        this.id = id;
        this.agregado = Objects.requireNonNull(agregado, "O agregado é obrigatório.");
        this.ano = validarAno(ano);
        validarDatas(dataConfirmacao, dataFecho);
        this.dataConfirmacao = dataConfirmacao;
        this.dataFecho = dataFecho;
        this.ativo = ativo;
    }

    private static int validarAno(int ano) {
        if (ano < ANO_MINIMO || ano > ANO_MAXIMO) {
            throw new IllegalArgumentException(
                    "O ano deve estar entre " + ANO_MINIMO + " e " + ANO_MAXIMO + ".");
        }
        return ano;
    }

    private static void validarDatas(LocalDateTime confirmacao, LocalDateTime fecho) {
        if (fecho == null) {
            return;
        }
        if (confirmacao == null) {
            throw new IllegalArgumentException("Não se pode fechar um orçamento que não foi confirmado.");
        }
        if (fecho.isBefore(confirmacao)) {
            throw new IllegalArgumentException("A data de fecho não pode ser anterior à confirmação.");
        }
    }

    // ---------------------------------------------------------------- operações de estado

    /** Confirma o orçamento (UC de aprovação do orçamento). */
    public void confirmar(LocalDateTime quando) {
        Objects.requireNonNull(quando, "A data de confirmação é obrigatória.");
        exigirAtivo();
        if (isConfirmado()) {
            throw new IllegalStateException("O orçamento já foi confirmado.");
        }
        this.dataConfirmacao = quando;
    }

    public void confirmar() {
        confirmar(LocalDateTime.now());
    }

    /** Fecha o ano: depois disto o orçamento e as suas linhas deixam de poder ser alterados. */
    public void fecharAno(LocalDateTime quando) {
        Objects.requireNonNull(quando, "A data de fecho é obrigatória.");
        exigirAtivo();
        if (isFechado()) {
            throw new IllegalStateException("O ano já foi fechado.");
        }
        validarDatas(dataConfirmacao, quando);
        this.dataFecho = quando;
    }

    public void fecharAno() {
        fecharAno(LocalDateTime.now());
    }

    private void exigirAtivo() {
        if (!ativo) {
            throw new IllegalStateException("O orçamento está desativado.");
        }
    }

    public Estado getEstado() {
        if (isFechado()) {
            return Estado.FECHADO;
        }
        return isConfirmado() ? Estado.CONFIRMADO : Estado.RASCUNHO;
    }

    public boolean isConfirmado() {
        return dataConfirmacao != null;
    }

    public boolean isFechado() {
        return dataFecho != null;
    }

    /** As linhas só podem ser criadas ou alteradas enquanto o orçamento está ativo e aberto. */
    public boolean isEditavel() {
        return ativo && !isFechado();
    }

    // ---------------------------------------------------------------- getters / setters

    public Long getId() {
        return id;
    }

    /** Atribuído uma única vez, quando o MySQL gera o AUTO_INCREMENT. */
    public void setId(Long id) {
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        this.id = id;
    }

    public Agregado getAgregado() {
        return agregado;
    }

    public int getAno() {
        return ano;
    }

    public LocalDateTime getDataConfirmacao() {
        return dataConfirmacao;
    }

    public LocalDateTime getDataFecho() {
        return dataFecho;
    }

    public boolean isAtivo() {
        return ativo;
    }

    /** Eliminação lógica (RN-12). */
    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public void ativar() {
        setAtivo(true);
    }

    public void desativar() {
        setAtivo(false);
    }

    // ---------------------------------------------------------------- equals / hashCode / toString

    @Override
    public boolean equals(Object objeto) {
        if (this == objeto) {
            return true;
        }
        return objeto instanceof OrcamentoAnual outro && id != null && id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        // Constante para não mudar quando o MySQL atribui o id (mesmo padrão do Agregado).
        return OrcamentoAnual.class.hashCode();
    }

    @Override
    public String toString() {
        return "OrcamentoAnual{id=" + id + ", agregadoId=" + agregado.getId() + ", ano=" + ano
                + ", estado=" + getEstado() + ", ativo=" + ativo + "}";
    }
}
