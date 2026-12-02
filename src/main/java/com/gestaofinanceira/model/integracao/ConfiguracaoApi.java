package com.gestaofinanceira.model.integracao;

import java.util.Objects;
import com.gestaofinanceira.model.integracao.ValidacaoException;

/**
 * Configuração de uma API externa (ex.: nif.pt). Tabela: configuracao_api.
 */
public class ConfiguracaoApi extends ConfiguracaoBase {

    // Tamanhos das colunas VARCHAR
    public static final int MAX_NOME = 100;
    public static final int MAX_URL = 500;
    public static final int MAX_CHAVE = 255;
    public static final int MAX_SEGREDO = 255;

    private String nome;          // UNIQUE
    private String url;
    private String chave;
    private String segredo;       // opcional (NULL na BD)
    private int limitePedidos;    // CHECK > 0

    /** Formulário "Nova API" vazio. */
    public ConfiguracaoApi() {
        super();
    }

    /** Nova configuração com dados já preenchidos (ainda sem id). */
    public ConfiguracaoApi(String nome, String url, String chave, String segredo, int limitePedidos) {
        super();
        setNome(nome);
        setUrl(url);
        setChave(chave);
        setSegredo(segredo);
        this.limitePedidos = limitePedidos;
    }

    /** Configuração lida da BD (SELECT). */
    public ConfiguracaoApi(Integer id, String nome, String url, String chave, String segredo,
                           int limitePedidos, boolean ativo) {
        super(id, ativo);
        setNome(nome);
        setUrl(url);
        setChave(chave);
        setSegredo(segredo);
        this.limitePedidos = limitePedidos;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = limpar(nome);
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = limpar(url);
    }

    public String getChave() {
        return chave;
    }

    public void setChave(String chave) {
        this.chave = limpar(chave);
    }

    public String getSegredo() {
        return segredo;
    }

    /** Texto vazio é guardado como null (a coluna aceita NULL). */
    public void setSegredo(String segredo) {
        String limpo = limpar(segredo);
        this.segredo = (limpo == null || limpo.isEmpty()) ? null : limpo;
    }

    public int getLimitePedidos() {
        return limitePedidos;
    }

    public void setLimitePedidos(int limitePedidos) {
        this.limitePedidos = limitePedidos;
    }

    /** true se existe segredo (útil para mostrar "••••" no formulário). */
    public boolean temSegredo() {
        return segredo != null;
    }

    @Override
    public void validar() throws ValidacaoException {
        validarTexto("nome", nome, MAX_NOME, true);
        validarTexto("url", url, MAX_URL, true);
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            throw new ValidacaoException("url", "O URL tem de começar por http:// ou https://.");
        }
        validarTexto("chave", chave, MAX_CHAVE, true);
        validarTexto("segredo", segredo, MAX_SEGREDO, false);
        if (limitePedidos <= 0) {
            throw new ValidacaoException("limitePedidos", "O limite de pedidos tem de ser maior que 0.");
        }
    }

    /** Cópia independente (todos os atributos são imutáveis ou primitivos, logo basta shallow copy). */
    @Override
    public ConfiguracaoApi clone() {
        try {
            return (ConfiguracaoApi) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e); // não acontece: a classe é Cloneable
        }
    }

    /**
     * Com id nos dois objetos, compara pelo id. Sem id nos dois (ainda não guardados),
     * compara pelo nome (UNIQUE na BD; collation ignora maiúsculas), mas só se estiver
     * preenchido: dois objetos vazios não são iguais. Um com id e outro sem id: diferentes.
     */
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof ConfiguracaoApi)) {
            return false;
        }
        ConfiguracaoApi outra = (ConfiguracaoApi) obj;
        if (getId() != null && outra.getId() != null) {
            return getId().equals(outra.getId());
        }
        if (getId() == null && outra.getId() == null) {
            return nome != null && !nome.isEmpty() && nome.equalsIgnoreCase(outra.nome);
        }
        return false;
    }

    @Override
    public int hashCode() {
        if (getId() != null) {
            return Objects.hash(getId());
        }
        return Objects.hash(nome == null ? null : nome.toLowerCase());
    }

    /** Não inclui chave nem segredo, para não aparecerem em logs. */
    @Override
    public String toString() {
        return "ConfiguracaoApi{id=" + getId() + ", nome=" + nome + ", url=" + url
                + ", limitePedidos=" + limitePedidos + ", ativo=" + isAtivo() + "}";
    }
}
