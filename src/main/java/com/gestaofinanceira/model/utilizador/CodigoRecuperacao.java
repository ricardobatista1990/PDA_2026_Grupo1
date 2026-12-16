package com.gestaofinanceira.model.utilizador;

import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.EntidadeIdentificavel;

import java.time.LocalDateTime;

/**
 * Representa um código de recuperação de palavra-passe associado a um utilizador,
 * alinhado com a tabela {@code codigo_recuperacao} da base de dados.
 * <p>
 * O atributo {@code codigo} deve armazenar sempre o hash do código enviado por e-mail,
 * nunca o código em texto simples. Depois de emitido ou carregado, os dados originais
 * do pedido ({@code utilizador}, {@code codigo} e {@code dataExpiracao}) são preservados.
 */
public class CodigoRecuperacao implements EntidadeIdentificavel {

    public static final int MAX_CODIGO = 255;

    private Long id;
    private Utilizador utilizador;
    private String codigo; // O servico de recuperacao calcula o hash antes; o modelo apenas recebe e guarda esse valor (nunca texto simples)
    private LocalDateTime dataExpiracao;
    private boolean usado;
    private int tentativasFalhadas;
    private boolean ativo;

    /**
     * Construtor por omissão. Inicializa o código como não usado e ativo.
     */
    public CodigoRecuperacao() {
        this.usado = false;
        this.ativo = true;
    }

    /**
     * Construtor para criar um novo código de recuperação (ainda sem id na base de dados).
     *
     * @param utilizador    utilizador associado ao código (obrigatório)
     * @param codigo        hash do código de recuperação (obrigatório)
     * @param dataExpiracao data e hora de expiração do código (obrigatória)
     * @throws IllegalArgumentException se algum argumento obrigatório for inválido
     */
    public CodigoRecuperacao(Utilizador utilizador, String codigo, LocalDateTime dataExpiracao) {
        this(null, utilizador, codigo, dataExpiracao, false, true);
    }

    /**
     * Construtor completo (ex.: ao carregar da base de dados).
     *
     * @param id            identificador único na base de dados (pode ser {@code null} se ainda não persistido)
     * @param utilizador    utilizador associado ao código (obrigatório)
     * @param codigo        hash do código de recuperação (obrigatório)
     * @param dataExpiracao data e hora de expiração do código (obrigatória)
     * @param usado         indica se o código já foi utilizado
     * @param ativo         estado lógico do registo
     * @throws IllegalArgumentException se algum argumento violar os invariantes da entidade
     */
    public CodigoRecuperacao(Long id, Utilizador utilizador, String codigo,
                             LocalDateTime dataExpiracao, boolean usado, boolean ativo) {
        this(id, utilizador, codigo, dataExpiracao, usado, ativo, 0);
    }

    /** Reconstituição de um pedido persistido. O incremento é atómico no DAO. */
    public CodigoRecuperacao(Long id, Utilizador utilizador, String codigo, LocalDateTime dataExpiracao,
                             boolean usado, boolean ativo, int tentativasFalhadas) {
        if (tentativasFalhadas < 0) throw new IllegalArgumentException("Número de tentativas inválido.");
        this.tentativasFalhadas = tentativasFalhadas;
        ValidacaoId.validar(id);
        setId(id);
        setUtilizador(utilizador);
        setCodigo(codigo);
        setDataExpiracao(dataExpiracao);
        this.usado = usado;
        this.ativo = ativo;
    }

    public int getTentativasFalhadas() {
        return tentativasFalhadas;
    }

    /**
     * Devolve o identificador do código de recuperação.
     *
     * @return id na base de dados ou {@code null} se ainda não persistido
     */
    public Long getId() {
        return id;
    }

    /**
     * Define o identificador do código de recuperação.
     * <p>
     * Um código novo pode iniciar sem identificador ({@code null}). Depois de receber
     * um identificador positivo, esse valor é preservado e não pode ser alterado nem removido.
     *
     * @param id identificador positivo ou {@code null} enquanto ainda não persistido
     * @throws IllegalArgumentException se {@code id} não for nulo e for menor ou igual a zero
     * @throws IllegalStateException    se o identificador já tiver sido atribuído anteriormente
     */
    public void setId(Long id) {
        ValidacaoId.validar(id);
        if (this.id != null && !this.id.equals(id)) {
            throw new IllegalStateException("O identificador já foi atribuído e não pode ser alterado.");
        }
        this.id = id;
    }

    /**
     * Devolve o utilizador associado ao código de recuperação.
     *
     * @return utilizador associado
     */
    public Utilizador getUtilizador() {
        return utilizador;
    }

    /**
     * Devolve o identificador do utilizador associado, caso exista.
     *
     * @return id do {@code Utilizador} ou {@code null}
     */
    public Long getUtilizadorId() {
        return utilizador != null ? utilizador.getId() : null;
    }

    /**
     * Associa o utilizador original ao código de recuperação.
     * <p>
     * A associação pode ser feita ao construir ou preencher o objeto. Depois de definida,
     * é preservada e não pode ser alterada para outra conta.
     *
     * @param utilizador utilizador associado (obrigatório)
     * @throws IllegalArgumentException se {@code utilizador} for nulo
     * @throws IllegalStateException    se o utilizador já tiver sido associado anteriormente
     */
    public void setUtilizador(Utilizador utilizador) {
        if (utilizador == null) {
            throw new IllegalArgumentException("O utilizador associado ao código de recuperação é obrigatório.");
        }
        if (this.utilizador != null) {
            throw new IllegalStateException(
                    "O utilizador associado ao código de recuperação já foi definido e não pode ser alterado.");
        }
        this.utilizador = utilizador;
    }

    /**
     * Devolve o hash do código de recuperação.
     *
     * @return hash do código
     */
    public String getCodigo() {
        return codigo;
    }

    /**
     * Define o hash do código de recuperação associado à emissão original.
     * <p>
     * O serviço de recuperação é responsável por calcular o hash antes de invocar o modelo;
     * esta classe apenas recebe, valida os limites básicos e guarda esse valor (nunca texto simples).
     * Depois de definido, o hash é preservado; para emitir outro código deve ser criado um novo pedido.
     *
     * @param codigo hash já calculado pelo serviço de recuperação (obrigatório, até {@value #MAX_CODIGO} caracteres)
     * @throws IllegalArgumentException se for nulo, vazio ou exceder o limite
     * @throws IllegalStateException    se o hash já tiver sido definido anteriormente
     */
    public void setCodigo(String codigo) {
        if (codigo == null || codigo.trim().isEmpty()) {
            throw new IllegalArgumentException("O código de recuperação (hash) é obrigatório.");
        }
        if (codigo.length() > MAX_CODIGO) {
            throw new IllegalArgumentException(
                    "O código de recuperação (hash) não pode exceder " + MAX_CODIGO + " caracteres.");
        }
        if (this.codigo != null) {
            throw new IllegalStateException(
                    "O hash do código de recuperação já foi definido e não pode ser alterado.");
        }
        this.codigo = codigo;
    }

    /**
     * Devolve a data e hora de expiração do código.
     *
     * @return data e hora de expiração
     */
    public LocalDateTime getDataExpiracao() {
        return dataExpiracao;
    }

    /**
     * Define a data e hora de expiração associada à emissão original do código.
     * <p>
     * Depois de definida, a data de expiração é preservada; para dar um novo prazo
     * deve ser criado um novo pedido de recuperação.
     *
     * @param dataExpiracao data e hora obrigatória
     * @throws IllegalArgumentException se {@code dataExpiracao} for nula
     * @throws IllegalStateException    se a data de expiração já tiver sido definida anteriormente
     */
    public void setDataExpiracao(LocalDateTime dataExpiracao) {
        if (dataExpiracao == null) {
            throw new IllegalArgumentException("A data de expiração é obrigatória.");
        }
        if (this.dataExpiracao != null) {
            throw new IllegalStateException(
                    "A data de expiração do código de recuperação já foi definida e não pode ser alterada.");
        }
        this.dataExpiracao = dataExpiracao;
    }

    /**
     * Indica se o código já foi utilizado.
     *
     * @return {@code true} se já foi utilizado, {@code false} caso contrário
     */
    public boolean isUsado() {
        return usado;
    }

    /**
     * Define o estado de utilização do código (útil ao reconstruir registos da base de dados).
     * Depois de o código passar a utilizado, não pode voltar ao estado por usar.
     *
     * @param usado estado de utilização
     * @throws IllegalStateException se o código já estiver marcado como utilizado e se tentar repô-lo como não utilizado
     */
    /**
     * Marca o código como utilizado num determinado instante, garantindo que está
     * completo, ativo, ainda não utilizado e dentro do prazo de validade.
     *
     * @param instante instante de referência para verificar a expiração
     * @throws IllegalArgumentException se {@code instante} for nulo
     * @throws IllegalStateException    se o código tiver campos obrigatórios em falta,
     *                                  já tiver sido usado, estiver inativo ou estiver expirado
     */
    public void marcarComoUsado(LocalDateTime instante) {
        if (instante == null) {
            throw new IllegalArgumentException("O instante de referência é obrigatório.");
        }
        if (this.utilizador == null || this.codigo == null || this.dataExpiracao == null) {
            throw new IllegalStateException("O código de recuperação tem campos obrigatórios por preencher.");
        }
        if (this.usado) {
            throw new IllegalStateException("O código de recuperação já foi utilizado.");
        }
        if (!this.ativo) {
            throw new IllegalStateException("Não é possível utilizar um código de recuperação inativo.");
        }
        if (isExpirado(instante)) {
            throw new IllegalStateException("Não é possível utilizar um código de recuperação expirado.");
        }
        this.usado = true;
    }

    /**
     * Marca o código como utilizado no instante atual.
     *
     * @throws IllegalStateException se o código tiver campos obrigatórios em falta,
     *                               já tiver sido usado, estiver inativo ou estiver expirado
     */
    public void marcarComoUsado() {
        marcarComoUsado(LocalDateTime.now());
    }

    /**
     * Indica se o código está logicamente ativo.
     *
     * @return {@code true} se ativo, {@code false} se desativado
     */
    public boolean isAtivo() {
        return ativo;
    }

    /**
     * Define o estado lógico do código (útil ao reconstruir registos da base de dados).
     * Cancelar um código de recuperação é definitivo: depois de passar a inativo,
     * não pode voltar a ser ativado.
     *
     * @param ativo estado lógico
     * @throws IllegalStateException se o código já estiver cancelado/inativo e se tentar reativá-lo
     */
    public void setAtivo(boolean ativo) {
        if (!this.ativo && ativo) {
            throw new IllegalStateException(
                    "Um código de recuperação cancelado não pode voltar a ser ativado.");
        }
        this.ativo = ativo;
    }

    /**
     * Cancela/desativa definitivamente o código de recuperação.
     * Um pedido cancelado mantém-se inválido mesmo dentro do prazo e por usar.
     */
    public void desativar() {
        this.ativo = false;
    }

    /**
     * Verifica se o código já atingiu a data de expiração num determinado instante.
     *
     * @param instante instante de referência
     * @return {@code true} se {@code instante} for igual ou posterior à data de expiração
     * @throws IllegalArgumentException se {@code instante} for nulo
     * @throws IllegalStateException    se a data de expiração não estiver definida
     */
    public boolean isExpirado(LocalDateTime instante) {
        if (instante == null) {
            throw new IllegalArgumentException("O instante de referência é obrigatório.");
        }
        if (this.dataExpiracao == null) {
            throw new IllegalStateException("A data de expiração não está definida.");
        }
        return !instante.isBefore(this.dataExpiracao);
    }

    /**
     * Verifica se o código já expirou no instante atual.
     *
     * @return {@code true} se o código já expirou
     * @throws IllegalStateException se a data de expiração não estiver definida
     */
    public boolean isExpirado() {
        return isExpirado(LocalDateTime.now());
    }

    /**
     * Verifica se o código está em condições de ser usado num determinado instante
     * (campos obrigatórios preenchidos, ativo, não usado e não expirado).
     *
     * @param instante instante de referência
     * @return {@code true} se o código for válido nesse instante
     * @throws IllegalArgumentException se {@code instante} for nulo
     */
    public boolean isValido(LocalDateTime instante) {
        if (instante == null) {
            throw new IllegalArgumentException("O instante de referência é obrigatório.");
        }
        if (this.utilizador == null || this.codigo == null || this.dataExpiracao == null) {
            return false;
        }
        return this.ativo && !this.usado && !isExpirado(instante);
    }

    /**
     * Verifica se o código está em condições de ser usado no instante atual.
     *
     * @return {@code true} se o código for válido neste momento
     */
    public boolean isValido() {
        return isValido(LocalDateTime.now());
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof CodigoRecuperacao)) {
            return false;
        }
        CodigoRecuperacao outro = (CodigoRecuperacao) obj;
        return this.id != null && this.id.equals(outro.id);
    }

    @Override
    public int hashCode() {
        // Hash constante para evitar que mude quando o id e atribuido apos o INSERT
        return CodigoRecuperacao.class.hashCode();
    }

    @Override
    public String toString() {
        // Nao inclui o hash do codigo por seguranca
        return "CodigoRecuperacao{"
                + "id=" + id
                + ", utilizadorId=" + getUtilizadorId()
                + ", dataExpiracao=" + dataExpiracao
                + ", usado=" + usado
                + ", ativo=" + ativo
                + '}';
    }
}