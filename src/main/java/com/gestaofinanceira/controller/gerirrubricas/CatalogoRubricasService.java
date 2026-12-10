package com.gestaofinanceira.controller.gerirrubricas;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;

/**
 * Servico em memoria para gerir rubricas do catalogo (PK8, cartao D04 · Gerir rubricas).
 *
 * Concentra as regras de autorizacao administrativa, consulta, criacao, edicao
 * e ativacao/desativacao (eliminacao logica via 'ativo'). Uma unica instancia
 * partilhada deve ser criada ao iniciar a aplicacao e injetada via setServico(...).
 */
public class CatalogoRubricasService {

    private final List<TipoRubrica> tiposCatalogo;
    private final List<Rubrica> rubricas = new ArrayList<>();

    /**
     * Simula o AUTO_INCREMENT do MySQL: so avanca quando uma rubrica nova
     * passa nas validacoes e e guardada no catalogo em memoria.
     */
    private final AtomicLong proximoId = new AtomicLong(1);

    public CatalogoRubricasService(List<TipoRubrica> tiposCatalogo) {
        Objects.requireNonNull(tiposCatalogo, "Indica o catalogo de tipos de rubrica.");
        if (tiposCatalogo.isEmpty()) {
            throw new IllegalArgumentException("O catalogo de tipos de rubrica nao pode estar vazio.");
        }
        this.tiposCatalogo = List.copyOf(tiposCatalogo);
    }

    public List<TipoRubrica> getTiposCatalogo() {
        return tiposCatalogo;
    }

    public List<Rubrica> listar(boolean incluirInativas) {
        if (incluirInativas) {
            return List.copyOf(rubricas);
        }
        List<Rubrica> ativas = new ArrayList<>();
        for (Rubrica r : rubricas) {
            if (r.isAtivo()) {
                ativas.add(r);
            }
        }
        return List.copyOf(ativas);
    }

    public int contarRubricas(boolean incluirInativas) {
        return listar(incluirInativas).size();
    }

    public Optional<Rubrica> procurarPorId(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        for (Rubrica r : rubricas) {
            if (id.equals(r.getId())) {
                return Optional.of(r);
            }
        }
        return Optional.empty();
    }

    /**
     * Cria uma rubrica nova apos validar permissao de Administrador,
     * tipo de rubrica, formato/tamanho do nome e unicidade (ativas e inativas).
     */
    public Rubrica criar(Utilizador utilizadorAtual, String nome, TipoRubrica tipo) {
        validarPermissaoAdministrador(utilizadorAtual, "criar rubricas");
        Objects.requireNonNull(tipo, "Seleciona um tipo de rubrica.");

        Rubrica nova = new Rubrica(nome, tipo);
        exigirNomeLivre(nova.getNome(), null);

        nova.setId(proximoId.getAndIncrement());
        nova.setAtivo(true);
        rubricas.add(nova);
        return nova;
    }

    /**
     * Atualiza o nome e o tipo de uma rubrica existente apos validar permissao
     * e unicidade do nome.
     */
    public void editar(Utilizador utilizadorAtual, Rubrica rubrica, String novoNome, TipoRubrica novoTipo) {
        validarPermissaoAdministrador(utilizadorAtual, "editar rubricas");
        Objects.requireNonNull(rubrica, "Seleciona uma rubrica na tabela para editar.");
        Objects.requireNonNull(novoTipo, "Seleciona um tipo de rubrica.");
        exigirPertenceAoCatalogo(rubrica);

        Rubrica validacao = new Rubrica(novoNome, novoTipo);
        exigirNomeLivre(validacao.getNome(), rubrica.getId());

        rubrica.setNome(validacao.getNome());
        rubrica.setTipoRubrica(novoTipo);
    }

    /**
     * Alterna o estado ativo/inativo (eliminacao/reativacao logica).
     */
    public void alternarAtivo(Utilizador utilizadorAtual, Rubrica rubrica) {
        validarPermissaoAdministrador(utilizadorAtual, "alterar o estado de rubricas");
        Objects.requireNonNull(rubrica, "Seleciona uma rubrica na tabela.");
        exigirPertenceAoCatalogo(rubrica);

        rubrica.setAtivo(!rubrica.isAtivo());
    }

    /**
     * Valida se o utilizador esta autenticado, ativo, nao bloqueado e e Administrador ativo.
     */
    public void validarPermissaoAdministrador(Utilizador utilizadorAtual, String acao) {
        Objects.requireNonNull(acao, "A acao e obrigatoria.");
        if (utilizadorAtual == null) {
            throw new SecurityException("Sessao invalida: e necessario um utilizador autenticado para " + acao + ".");
        }
        if (!utilizadorAtual.isAtivo()) {
            throw new SecurityException("Utilizador inativo sem permissao para " + acao + ".");
        }
        if (utilizadorAtual.isBloqueado()) {
            throw new SecurityException("Utilizador bloqueado sem permissao para " + acao + ".");
        }

        TipoUtilizador tipo = utilizadorAtual.getTipoUtilizador();
        boolean ehAdmin = tipo != null
                && tipo.isAtivo()
                && TipoUtilizador.DESIGNACAO_ADMINISTRADOR.equalsIgnoreCase(tipo.getDesignacao());

        if (!ehAdmin) {
            throw new SecurityException("Acesso negado: apenas Administradores podem " + acao + ".");
        }
    }

    private void exigirPertenceAoCatalogo(Rubrica rubrica) {
        if (rubrica.getId() == null || procurarPorId(rubrica.getId()).isEmpty()) {
            throw new IllegalArgumentException("Esta rubrica nao pertence a este catalogo.");
        }
    }

    private void exigirNomeLivre(String nome, Long idAIgnorar) {
        for (Rubrica r : rubricas) {
            boolean mesmaRubrica = idAIgnorar != null && idAIgnorar.equals(r.getId());
            if (!mesmaRubrica && r.getNome().equalsIgnoreCase(nome)) {
                throw new IllegalArgumentException("Ja existe uma rubrica com esse nome.");
            }
        }
    }
}