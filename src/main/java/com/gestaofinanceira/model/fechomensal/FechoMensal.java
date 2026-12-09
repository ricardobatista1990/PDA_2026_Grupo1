package com.gestaofinanceira.model.fechomensal;

import com.gestaofinanceira.model.EntidadeIdentificavel;
import com.gestaofinanceira.model.ValidacaoId;

import com.gestaofinanceira.model.agregado.Agregado;

import java.time.LocalDateTime;

/**
 * Representa o fecho mensal das contas de um agregado familiar.
 * Serve para controlar se um determinado mês está fechado (bloqueado) ou aberto para novos movimentos.
 */
public class FechoMensal implements EntidadeIdentificavel {

    // === Atributos ===

    // Guarda os dados principais de cada fecho mensal (correspondem às colunas da base de dados).
    private Long id;
    private Agregado agregado;
    private Integer ano;
    private Integer mes;
    private LocalDateTime dataFecho;
    private LocalDateTime dataReabertura;

    // === Construtores ===

    // Construtor vazio: permite criar um objeto em branco para ser preenchido depois (exigido por várias bibliotecas Java).
    public FechoMensal() {
    }

    // Construtor básico: cria um fecho mensal com os dados obrigatórios e assume a data/hora atual como momento do fecho.
    public FechoMensal(Agregado agregado, Integer ano, Integer mes) {
        this(null, agregado, ano, mes, LocalDateTime.now(), null);
    }

    // Construtor intermédio: cria um fecho mensal permitindo definir manualmente quando ocorreu o fecho.
    public FechoMensal(Agregado agregado, Integer ano, Integer mes, LocalDateTime dataFecho) {
        this(null, agregado, ano, mes, dataFecho, null);
    }

    // Construtor completo: recebe todos os dados e usa os métodos "set" para garantir que as regras de validação são aplicadas.
    public FechoMensal(Long id, Agregado agregado, Integer ano, Integer mes, LocalDateTime dataFecho, LocalDateTime dataReabertura) {
        setId(id);
        setAgregado(agregado);
        setAno(ano);
        setMes(mes);
        setDatas(dataFecho, dataReabertura);
    }

    // === Getters e Setters ===

    // Devolve e altera o identificador único (ID) do registo.
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = ValidacaoId.atribuir(this.id, id);
    }

    // Devolve o agregado familiar associado a este fecho.
    public Agregado getAgregado() {
        return agregado;
    }

    // Define o agregado familiar, impedindo que fique vazio (null) porque todo o fecho precisa de pertencer a alguém.
    public void setAgregado(Agregado agregado) {
        if (agregado == null) {
            throw new IllegalArgumentException("O agregado associado ao fecho mensal é obrigatório.");
        }
        if (this.agregado != null && !this.agregado.equals(agregado)) {
            throw new IllegalStateException("O agregado do fecho mensal já foi definido.");
        }
        this.agregado = agregado;
    }

    // Atalho seguro para obter o ID do agregado sem risco de dar erro caso o agregado ainda não exista.
    public Long getAgregadoId() {
        return agregado != null ? agregado.getId() : null;
    }

    // Devolve o ano do fecho.
    public Integer getAno() {
        return ano;
    }

    // Define o ano, garantindo que está dentro de um intervalo válido (entre 2000 e 2100).
    public void setAno(Integer ano) {
        if (ano == null || ano < 2000 || ano > 2100) {
            throw new IllegalArgumentException("O ano do fecho mensal deve estar entre 2000 e 2100.");
        }
        if (this.ano != null && !this.ano.equals(ano)) {
            throw new IllegalStateException("O ano do fecho mensal já foi definido.");
        }
        this.ano = ano;
    }

    // Devolve o mês do fecho.
    public Integer getMes() {
        return mes;
    }

    // Define o mês, garantindo que é um número de mês real (de 1 a 12).
    public void setMes(Integer mes) {
        if (mes == null || mes < 1 || mes > 12) {
            throw new IllegalArgumentException("O mês do fecho mensal deve estar entre 1 e 12.");
        }
        if (this.mes != null && !this.mes.equals(mes)) {
            throw new IllegalStateException("O mes do fecho mensal já foi definido.");
        }
        this.mes = mes;
    }

    // Devolve a data e hora em que o mês foi fechado.
    public LocalDateTime getDataFecho() {
        return dataFecho;
    }

    // Define a data de fecho, garantindo que não é nula e que não fica posterior a uma data de reabertura já existente.
    public void setDataFecho(LocalDateTime dataFecho) {
        if (dataFecho == null) {
            throw new IllegalArgumentException("A data de fecho é obrigatória.");
        }
        if (this.dataReabertura != null && this.dataReabertura.isBefore(dataFecho)) {
            throw new IllegalArgumentException("A data de reabertura não pode ser anterior à nova data de fecho.");
        }
        this.dataFecho = dataFecho;
    }

    // Devolve a data e hora em que o mês foi reaberto (pode ser null se nunca tiver sido reaberto).
    public LocalDateTime getDataReabertura() {
        return dataReabertura;
    }

    // Define a data de reabertura, garantindo que acontece depois (ou no mesmo instante) da data de fecho.
    public void setDataReabertura(LocalDateTime dataReabertura) {
        if (dataReabertura != null && this.dataFecho == null) {
            throw new IllegalStateException("É necessário fechar antes de reabrir.");
        }
        if (dataReabertura != null && dataReabertura.isBefore(this.dataFecho)) {
            throw new IllegalArgumentException("A data de reabertura deve ser igual ou posterior à data de fecho.");
        }
        this.dataReabertura = dataReabertura;
    }

    // Atualiza e valida as duas datas (fecho e reabertura) ao mesmo tempo para manter a coerência entre ambas.
    public void setDatas(LocalDateTime dataFecho, LocalDateTime dataReabertura) {
        if (dataFecho == null) {
            throw new IllegalArgumentException("A data de fecho é obrigatória.");
        }
        if (dataReabertura != null && dataReabertura.isBefore(dataFecho)) {
            throw new IllegalArgumentException("A data de reabertura deve ser igual ou posterior à data de fecho.");
        }
        this.dataFecho = dataFecho;
        this.dataReabertura = dataReabertura;
    }

    // === Métodos ===

    // Verifica se o mês está atualmente bloqueado (tem data de fecho, mas ainda não foi reaberto).
    public boolean isBloqueado() {
        return this.dataFecho != null && this.dataReabertura == null;
    }

    // Verifica se o mês já foi reaberto alguma vez (basta ter uma data de reabertura preenchida).
    public boolean isReaberto() {
        return this.dataReabertura != null;
    }

    // === Métodos Auxiliares do Java (equals, hashCode, toString) ===

    // Compara se dois objetos FechoMensal representam o mesmo registo (apenas pelo ID).
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof FechoMensal outro && id != null && id.equals(outro.id);
    }

    // Devolve um hash constante baseado na classe, consistente com o equals (que depende apenas do ID).
    @Override
    public int hashCode() {
        return FechoMensal.class.hashCode();
    }

    // Transforma os dados do objeto num texto legível para facilitar a leitura durante testes e depuração (debug).
    @Override
    public String toString() {
        Long agregadoId = (this.agregado != null) ? this.agregado.getId() : null;
        String agregadoNome = (this.agregado != null) ? this.agregado.getNome() : null;

        return "FechoMensal{" +
                "id=" + id +
                ", agregadoId=" + agregadoId +
                (agregadoNome != null ? ", agregadoNome='" + agregadoNome + '\'' : "") +
                ", ano=" + ano +
                ", mes=" + mes +
                ", dataFecho=" + dataFecho +
                ", dataReabertura=" + dataReabertura +
                ", bloqueado=" + isBloqueado() +
                '}';
    }
}