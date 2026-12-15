package com.gestaofinanceira.service;

import com.gestaofinanceira.dao.utilizador.UtilizadorDaoImpl;
import com.gestaofinanceira.model.ValidacaoId;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Consulta administrativa dos utilizadores, a partir de listas ou do MySQL. */
public class ConsultaUtilizadoresService {
    private final AuthService autenticacao;
    private final UtilizadorDaoImpl utilizadorDao = new UtilizadorDaoImpl();

    public ConsultaUtilizadoresService() {
        this.autenticacao = null;
    }

    /** Consulta o MySQL com a conta de administrador da sessão ativa. */
    public ConsultaUtilizadoresService(AuthService autenticacao) {
        this.autenticacao = Objects.requireNonNull(autenticacao, "Indica a autenticação.");
    }

    public List<DadosUtilizador> listar(Boolean estadoAtivo) {
        Utilizador administrador = procurarAdministrador();
        List<Utilizador> utilizadores = Boolean.TRUE.equals(estadoAtivo)
                ? utilizadorDao.listarAtivos() : utilizadorDao.listarTodos();
        return listar(administrador, utilizadores, estadoAtivo);
    }

    public DadosUtilizador detalhar(Long id) {
        procurarAdministrador();
        ValidacaoId.validarObrigatorio(id, "Indica um identificador válido.");
        Utilizador utilizador = utilizadorDao.procurarPorId(id)
                .orElseThrow(() -> new IllegalArgumentException("Utilizador não encontrado."));
        return new DadosUtilizador(utilizador);
    }

    private Utilizador procurarAdministrador() {
        if (autenticacao == null) {
            throw new IllegalStateException("Usa o serviço de consultas ligado ao MySQL.");
        }
        Sessao sessao = autenticacao.obterSessaoAtiva()
                .orElseThrow(() -> new SecurityException("É necessária uma sessão de administrador ativa."));
        validarAdministrador(sessao.getUtilizador());
        Long id = sessao.getUtilizador().getId();
        if (id == null) {
            throw new SecurityException("A conta de administrador ainda não está guardada.");
        }
        Utilizador guardado = utilizadorDao.procurarPorId(id).orElse(null);
        validarAdministrador(guardado);
        return guardado;
    }

    /** Dados de apresentação, sem palavra-passe nem hash. */
    public static class DadosUtilizador {
        private final Long id;
        private final String nome;
        private final String email;
        private final String nif;
        private final String tipo;
        private final boolean ativo;
        private final boolean bloqueado;

        private DadosUtilizador(Utilizador utilizador) {
            this.id = utilizador.getId();
            this.nome = utilizador.getNome();
            this.email = utilizador.getEmail();
            this.nif = utilizador.getNif();
            this.tipo = utilizador.getTipoUtilizador().getDesignacao();
            this.ativo = utilizador.isAtivo();
            this.bloqueado = utilizador.isBloqueado();
        }
        public Long getId() { return id; }
        public String getNome() { return nome; }
        public String getEmail() { return email; }
        public String getNif() { return nif; }
        public String getTipo() { return tipo; }
        public boolean isAtivo() { return ativo; }
        public boolean isBloqueado() { return bloqueado; }
    }

    /** estadoAtivo nulo inclui contas ativas e inativas. */
    public List<DadosUtilizador> listar(Utilizador administrador, List<Utilizador> utilizadores, Boolean estadoAtivo) {
        validarAdministrador(administrador);
        Objects.requireNonNull(utilizadores, "Indica os utilizadores.");
        List<DadosUtilizador> resultado = new ArrayList<>();
        for (Utilizador utilizador : utilizadores) {
            if (utilizador == null || utilizador.getTipoUtilizador() == null) {
                throw new IllegalArgumentException("A lista contém um utilizador inválido.");
            }
            if (estadoAtivo == null || estadoAtivo == utilizador.isAtivo()) {
                resultado.add(new DadosUtilizador(utilizador));
            }
        }
        return List.copyOf(resultado);
    }

    /** A seleção é procurada na lista disponível, sem aceitar um objeto externo arbitrário. */
    public DadosUtilizador detalhar(Utilizador administrador, List<Utilizador> utilizadores, Long id) {
        validarAdministrador(administrador);
        Objects.requireNonNull(utilizadores, "Indica os utilizadores.");
        if (id == null || id <= 0) throw new IllegalArgumentException("Indica um identificador válido.");
        for (Utilizador utilizador : utilizadores) {
            if (utilizador != null && id.equals(utilizador.getId())) {
                if (utilizador.getTipoUtilizador() == null) throw new IllegalArgumentException("Utilizador sem tipo válido.");
                return new DadosUtilizador(utilizador);
            }
        }
        throw new IllegalArgumentException("Utilizador não encontrado.");
    }

    private static void validarAdministrador(Utilizador administrador) {
        if (administrador == null || !administrador.isAtivo() || administrador.isBloqueado()
                || administrador.getTipoUtilizador() == null || !administrador.getTipoUtilizador().isAtivo()
                || !TipoUtilizador.DESIGNACAO_ADMINISTRADOR.equalsIgnoreCase(administrador.getTipoUtilizador().getDesignacao())) {
            throw new SecurityException("É necessária uma sessão de administrador ativa.");
        }
    }
}
