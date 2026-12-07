package com.gestaofinanceira.model.alertas;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import com.gestaofinanceira.model.membro.Membro;

import java.util.Objects;

/**
 * Limiares do semáforo de alertas de um membro (PK8, cartão M19).
 * Tabela SQL: configuracao_alertas (id, membro_id, limiar_aviso, limiar_excesso, ativo).
 *
 * <p>Liga-se ao Membro (participação de uma pessoa num agregado) e não ao Utilizador nem
 * ao Agregado: a mesma pessoa pode ter limiares diferentes em agregados diferentes.
 *
 * <p>Regras da classe:
 * <ul>
 *   <li>membro obrigatório e fixo;</li>
 *   <li>limiares em percentagem inteira, por defeito 80 (aviso) e 100 (excesso);</li>
 *   <li>0 &lt; limiarAviso &lt; limiarExcesso, por isso os dois mudam sempre juntos.</li>
 * </ul>
 *
 * <p>Fica no service: "no máximo uma configuração por membro" (UNIQUE no SQL) e o cálculo do
 * semáforo (comparar o gasto com o orçamento e decidir verde/amarelo/vermelho).
 *
 * @author Ricardo Batista
 */
public final class ConfiguracaoAlertas implements EntidadeIdentificavel {

    public static final int LIMIAR_AVISO_PREDEFINIDO = 80;
    public static final int LIMIAR_EXCESSO_PREDEFINIDO = 100;

    private Long id;                // null = ainda não gravada
    private final Membro membro;
    private int limiarAviso;
    private int limiarExcesso;
    private boolean ativo;

    /** Nova configuração com os valores por defeito (80 % / 100 %). */
    public ConfiguracaoAlertas(Membro membro) {
        this(null, membro, LIMIAR_AVISO_PREDEFINIDO, LIMIAR_EXCESSO_PREDEFINIDO, true);
    }

    /** Nova configuração com limiares escolhidos pelo membro. */
    public ConfiguracaoAlertas(Membro membro, int limiarAviso, int limiarExcesso) {
        this(null, membro, limiarAviso, limiarExcesso, true);
    }

    /** Construtor completo (por exemplo, ao ler da base de dados). */
    public ConfiguracaoAlertas(Long id, Membro membro, int limiarAviso, int limiarExcesso, boolean ativo) {
        ValidacaoId.validar(id);
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("O identificador da configuração deve ser positivo.");
        }
        this.id = id;
        this.membro = Objects.requireNonNull(membro, "O membro é obrigatório.");
        validarLimiares(limiarAviso, limiarExcesso);
        this.limiarAviso = limiarAviso;
        this.limiarExcesso = limiarExcesso;
        this.ativo = ativo;
    }

    private static void validarLimiares(int aviso, int excesso) {
        if (aviso <= 0) {
            throw new IllegalArgumentException("O limiar de aviso tem de ser maior que 0.");
        }
        if (aviso >= excesso) {
            throw new IllegalArgumentException("O limiar de aviso tem de ser menor que o limiar de excesso.");
        }
    }

    /**
     * Muda os dois limiares de uma vez. Não há setters separados porque, por exemplo,
     * passar de 80/100 para 120/150 falharia a meio se se mudasse primeiro o aviso.
     */
    public void definirLimiares(int limiarAviso, int limiarExcesso) {
        validarLimiares(limiarAviso, limiarExcesso);
        this.limiarAviso = limiarAviso;
        this.limiarExcesso = limiarExcesso;
    }

    /** Volta aos valores por defeito (80 % / 100 %). */
    public void reporPredefinicoes() {
        definirLimiares(LIMIAR_AVISO_PREDEFINIDO, LIMIAR_EXCESSO_PREDEFINIDO);
    }

    public boolean isPredefinida() {
        return limiarAviso == LIMIAR_AVISO_PREDEFINIDO && limiarExcesso == LIMIAR_EXCESSO_PREDEFINIDO;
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

    public Membro getMembro() {
        return membro;
    }

    public int getLimiarAviso() {
        return limiarAviso;
    }

    public int getLimiarExcesso() {
        return limiarExcesso;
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
        return objeto instanceof ConfiguracaoAlertas outra && id != null && id.equals(outra.id);
    }

    @Override
    public int hashCode() {
        return ConfiguracaoAlertas.class.hashCode();
    }

    @Override
    public String toString() {
        return "ConfiguracaoAlertas{id=" + id + ", membroId=" + membro.getId()
                + ", limiarAviso=" + limiarAviso + ", limiarExcesso=" + limiarExcesso + ", ativo=" + ativo + "}";
    }
}
