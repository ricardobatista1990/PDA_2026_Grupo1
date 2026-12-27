package com.gestaofinanceira.controller.gerirrubricas;

import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.rubrica.RubricaDao;
import com.gestaofinanceira.dao.rubrica.RubricaDaoImpl;
import com.gestaofinanceira.dao.rubrica.TipoRubricaDaoImpl;
import com.gestaofinanceira.dao.utilizador.UtilizadorDaoImpl;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.Sessao;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Serviço para gerir as rubricas do catálogo (PK8, cartão D04 · Gerir rubricas).
 *
 * <ul>
 *   <li><b>Identidade:</b> criar, editar e ativar/desativar exigem a {@link Sessao} do login acordado
 *       (PK1, PR #44). A sessão só é aceite se for a sessão ativa do {@link AuthService} nesse momento;
 *       a identidade e o tipo de utilizador vêm dela, nunca de um {@code Utilizador} passado pelo ecrã.
 *       O {@code AuthService} protege o tipo da conta da sessão, que não pode ser alterado por fora.</li>
 *   <li><b>Persistência:</b> as rubricas são guardadas e lidas através do {@link RubricaDao}.
 *       Uma rubrica nova é criada com o id a {@code null}; é o {@code RubricaDao.inserir} que lhe
 *       atribui o id gerado pelo MySQL (AUTO_INCREMENT). O serviço nunca inventa identificadores.</li>
 *   <li><b>Isolamento:</b> tudo o que o serviço devolve são cópias novas. Alterar uma rubrica
 *       devolvida (por exemplo com {@code setNome}) não muda nada no catálogo: as alterações só
 *       entram pelos métodos {@link #criar}, {@link #editar}, {@link #editarNomeEEstado} e {@link #alternarAtivo}, que exigem
 *       um Administrador e validam os dados.</li>
 *   <li><b>Registo guardado:</b> {@code editar} e {@code alternarAtivo} usam a rubrica recebida
 *       apenas para saber o id. O registo é lido do {@code RubricaDao}, a alteração é feita numa
 *       rubrica nova construída a partir dele (o construtor valida tudo) e só depois é gravada.
 *       O objeto recebido nunca é alterado.</li>
 *   <li><b>Tipos:</b> só são aceites os tipos do catálogo recebido na construção, identificados pelo
 *       id real e com a mesma designação.</li>
 *   <li><b>Nomes únicos:</b> a coluna {@code rubrica.nome} é UNIQUE com a colação
 *       {@code utf8mb4_0900_ai_ci}, que ignora maiúsculas e acentos. A verificação de nomes repetidos
 *       faz a mesma comparação, para o erro aparecer aqui e não como falha da base de dados.</li>
 * </ul>
 */
public class CatalogoRubricasService {

    private static final String SESSAO_INVALIDA =
            "Sessao invalida ou terminada: inicia sessao como Administrador para ";

    /** Devolve a sessão ativa do login; na aplicação é sempre {@code AuthService::obterSessaoAtiva}. */
    private final Supplier<Optional<Sessao>> sessaoAtiva;
    private final RubricaDao rubricaDao;
    private final UtilizadorDaoImpl utilizadorDao;
    private final List<TipoRubrica> tiposCatalogo;

    /** Cria o serviço com as rubricas e os tipos guardados no MySQL. */
    public CatalogoRubricasService(AuthService autenticacao) {
        this(Objects.requireNonNull(autenticacao, "Indica a autenticação.")::obterSessaoAtiva,
                new RubricaDaoImpl(), new TipoRubricaDaoImpl().listarTodos(), new UtilizadorDaoImpl());
    }

    /**
     * @param autenticacao  o {@code AuthService} do login (PK1), a mesma instância usada no ecrã de login
     * @param rubricaDao    acesso às rubricas
     * @param tiposCatalogo tipos de rubrica do catálogo, com id (no SQL: 1 = Rendimento, 2 = Despesa)
     */
    public CatalogoRubricasService(AuthService autenticacao, RubricaDao rubricaDao, List<TipoRubrica> tiposCatalogo) {
        this(Objects.requireNonNull(autenticacao, "O servico de autenticacao e obrigatorio.")::obterSessaoAtiva,
                rubricaDao, tiposCatalogo);
    }

    /**
     * Só para testes do pacote: permite indicar a fonte da sessão ativa. Fica visível apenas dentro do
     * pacote, por isso o ecrã e os outros serviços só conseguem usar o construtor com o {@code AuthService}.
     */
    CatalogoRubricasService(Supplier<Optional<Sessao>> sessaoAtiva, RubricaDao rubricaDao,
                            List<TipoRubrica> tiposCatalogo) {
        this(sessaoAtiva, rubricaDao, tiposCatalogo, null);
    }

    private CatalogoRubricasService(Supplier<Optional<Sessao>> sessaoAtiva, RubricaDao rubricaDao,
                                    List<TipoRubrica> tiposCatalogo, UtilizadorDaoImpl utilizadorDao) {
        this.utilizadorDao = utilizadorDao;
        this.sessaoAtiva = Objects.requireNonNull(sessaoAtiva, "A fonte da sessao ativa e obrigatoria.");
        this.rubricaDao = Objects.requireNonNull(rubricaDao, "Indica o acesso as rubricas (RubricaDao).");
        Objects.requireNonNull(tiposCatalogo, "Indica o catálogo de tipos de categoria.");
        if (tiposCatalogo.isEmpty()) {
            throw new IllegalArgumentException("O catálogo de tipos de categoria não pode estar vazio.");
        }
        Set<Long> ids = new HashSet<>();
        for (TipoRubrica tipo : tiposCatalogo) {
            Objects.requireNonNull(tipo, "O catálogo de tipos de categoria tem um tipo nulo.");
            if (tipo.getId() == null) {
                throw new IllegalArgumentException(
                        "Os tipos de categoria do catálogo têm de estar gravados.");
            }
            if (!ids.add(tipo.getId())) {
                throw new IllegalArgumentException("Há tipos de categoria repetidos no catálogo. Identificador " + tipo.getId() + ".");
            }
        }
        // TipoRubrica e imutavel depois de ter id (designacao e descricao sao final; o id nao muda).
        this.tiposCatalogo = List.copyOf(tiposCatalogo);
    }

    public List<TipoRubrica> getTiposCatalogo() {
        return tiposCatalogo;
    }

    // ------------------------------------------------------------------ leitura (cópias)

    /** Rubricas do catálogo, como cópias novas. Alterar o que é devolvido não muda o catálogo. */
    public List<Rubrica> listar(boolean incluirInativas) {
        List<Rubrica> resultado = new ArrayList<>();
        for (Rubrica rubrica : rubricaDao.listarTodos()) {
            if (incluirInativas || rubrica.isAtivo()) {
                resultado.add(copiar(rubrica));
            }
        }
        return List.copyOf(resultado);
    }

    public int contarRubricas(boolean incluirInativas) {
        return listar(incluirInativas).size();
    }

    public Optional<Rubrica> procurarPorId(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return rubricaDao.procurarPorId(id).map(CatalogoRubricasService::copiar);
    }

    // ------------------------------------------------------------------ escrita (só Administrador)

    /**
     * Cria uma rubrica nova (ativa). O id fica {@code null} até o {@code RubricaDao.inserir}
     * a gravar; devolve uma cópia já com o id atribuído pela base de dados.
     */
    public synchronized Rubrica criar(Sessao sessao, String nome, TipoRubrica tipo) {
        return gerirRubrica(sessao, "criar categorias", () -> {
            TipoRubrica tipoDoCatalogo = exigirTipoDoCatalogo(tipo);

            Rubrica nova = new Rubrica(nome, tipoDoCatalogo); // id null, ativa; o construtor valida o nome
            exigirNomeLivre(nova.getNome(), null);

            Rubrica gravada = rubricaDao.inserir(nova);
            if (gravada == null || gravada.getId() == null) {
                throw new IllegalStateException("A base de dados não devolveu o identificador da categoria criada.");
            }
            return copiar(gravada);
        });
    }

    /**
     * Altera o nome e o tipo da rubrica guardada com o id da rubrica recebida.
     * Devolve uma cópia da rubrica já atualizada.
     */
    public synchronized Rubrica editar(Sessao sessao, Rubrica rubrica, String novoNome, TipoRubrica novoTipo) {
        return gerirRubrica(sessao, "editar categorias", () -> {
            Rubrica guardada = exigirGuardada(rubrica, "Seleciona uma categoria na tabela para editar.");
            TipoRubrica tipoDoCatalogo = exigirTipoDoCatalogo(novoTipo);

            return gravar(guardada, novoNome, tipoDoCatalogo, guardada.isAtivo());
        });
    }

    /** Guarda apenas os campos do formulário, sem alterar o tipo ou a categoria. */
    public synchronized Rubrica editarNomeEEstado(Sessao sessao, Rubrica apresentada, String nome, boolean ativa) {
        return gerirRubrica(sessao, "editar categorias", () -> {
            Rubrica guardada = exigirGuardada(apresentada, "Seleciona uma categoria para editar.");
            if (!guardada.getNome().equals(apresentada.getNome()) || guardada.isAtivo() != apresentada.isAtivo()
                    || !guardada.getTipoRubrica().equals(apresentada.getTipoRubrica())) {
                throw new IllegalStateException("A categoria mudou. Atualiza a lista e volta a selecioná-la.");
            }
            return gravar(guardada, nome, guardada.getTipoRubrica(), ativa);
        });
    }

    /**
     * Ativa ou desativa (eliminação lógica) a rubrica guardada com o id da rubrica recebida.
     * Devolve uma cópia da rubrica já com o novo estado.
     */
    public synchronized Rubrica alternarAtivo(Sessao sessao, Rubrica rubrica) {
        return gerirRubrica(sessao, "alterar o estado de categorias", () -> {
            Rubrica guardada = exigirGuardada(rubrica, "Seleciona uma categoria na tabela.");

            return gravar(guardada, guardada.getNome(), guardada.getTipoRubrica(), !guardada.isAtivo());
        });
    }

    /**
     * Valida que a sessão é a sessão ativa do login e que a conta dela está ativa, não bloqueada
     * e é Administrador ativo. A identidade e o tipo vêm sempre da sessão ativa.
     */
    public void validarPermissaoAdministrador(Sessao sessao, String acao) {
        validarPermissaoAdministrador(sessao, acao, true);
    }

    private void validarPermissaoAdministrador(Sessao sessao, String acao, boolean consultarContaGuardada) {
        Objects.requireNonNull(acao, "A acao e obrigatoria.");
        Sessao ativa = sessaoAtiva.get().orElse(null);
        if (sessao == null || ativa == null || ativa != sessao || !ativa.isAtiva()) {
            throw new SecurityException(SESSAO_INVALIDA + acao + ".");
        }
        Utilizador utilizadorAtual = ativa.getUtilizador();
        if (utilizadorAtual == null) {
            throw new SecurityException(SESSAO_INVALIDA + acao + ".");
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
        if (consultarContaGuardada && utilizadorDao != null) {
            Long id = utilizadorAtual.getId();
            Utilizador guardado = id == null ? null : utilizadorDao.procurarPorId(id).orElse(null);
            if (guardado == null || !guardado.podeManterSessao()
                    || !TipoUtilizador.DESIGNACAO_ADMINISTRADOR.equalsIgnoreCase(
                            guardado.getTipoUtilizador().getDesignacao())) {
                throw new SecurityException("A conta guardada não permite " + acao + ".");
            }
        }
    }

    private Rubrica gerirRubrica(Sessao sessao, String acao, Supplier<Rubrica> gravacao) {
        if (utilizadorDao == null) {
            validarPermissaoAdministrador(sessao, acao);
            return gravacao.get();
        }
        // Confirma a sessão antes de abrir a transação e volta a ler a conta sob o bloqueio.
        validarPermissaoAdministrador(sessao, acao, false);
        return DatabaseConnection.inTransaction(() -> {
            Long id = sessao.getUtilizador().getId();
            if (id == null || !utilizadorDao.bloquearParaAlterar(id)) {
                throw new SecurityException("A conta guardada não permite " + acao + ".");
            }
            validarPermissaoAdministrador(sessao, acao);
            return gravacao.get();
        });
    }

    // ------------------------------------------------------------------ apoio

    /** Lê do DAO a rubrica guardada com o id da rubrica recebida. A recebida nunca é alterada. */
    private Rubrica exigirGuardada(Rubrica rubrica, String mensagemSemSelecao) {
        Objects.requireNonNull(rubrica, mensagemSemSelecao);
        if (rubrica.getId() == null) {
            throw new IllegalArgumentException("Esta categoria não pertence a este catálogo.");
        }
        Optional<Rubrica> guardada = utilizadorDao != null && rubricaDao instanceof RubricaDaoImpl jdbc
                ? jdbc.procurarPorIdParaAlterar(rubrica.getId())
                : rubricaDao.procurarPorId(rubrica.getId());
        return guardada.orElseThrow(() -> new IllegalArgumentException("Esta categoria não pertence a este catálogo."));
    }

    /** Devolve o tipo do catálogo com o mesmo id e a mesma designação; recusa tipos de fora. */
    private TipoRubrica exigirTipoDoCatalogo(TipoRubrica tipo) {
        Objects.requireNonNull(tipo, "Seleciona um tipo de categoria.");
        if (tipo.getId() != null) {
            for (TipoRubrica doCatalogo : tiposCatalogo) {
                if (doCatalogo.getId().equals(tipo.getId())
                        && doCatalogo.getDesignacao().equalsIgnoreCase(tipo.getDesignacao())) {
                    return doCatalogo;
                }
            }
        }
        throw new IllegalArgumentException("O tipo de categoria selecionado não pertence ao catálogo.");
    }

    private Rubrica gravar(Rubrica guardada, String nome, TipoRubrica tipo, boolean ativa) {
        Rubrica rubrica = new Rubrica(guardada.getId(), nome, tipo, ativa);
        if (!guardada.getNome().equals(rubrica.getNome())) {
            exigirNomeLivre(rubrica.getNome(), guardada.getId());
        }
        boolean mesmoTipo = guardada.getTipoRubrica().equals(tipo);
        boolean atualizada = mesmoTipo && rubricaDao instanceof RubricaDaoImpl jdbc
                ? jdbc.atualizarNomeEEstado(rubrica) : rubricaDao.atualizar(rubrica);
        if (!atualizada) {
            throw new IllegalStateException("A categoria já não existe na base de dados. Atualiza a lista.");
        }
        return copiar(rubrica);
    }

    /** Compara como a coluna UNIQUE do MySQL (utf8mb4_0900_ai_ci): sem maiúsculas nem acentos. */
    private void exigirNomeLivre(String nome, Long idAIgnorar) {
        String chave = chaveNome(nome);
        for (Rubrica rubrica : rubricaDao.listarTodos()) {
            boolean mesmaRubrica = idAIgnorar != null && idAIgnorar.equals(rubrica.getId());
            if (!mesmaRubrica && chaveNome(rubrica.getNome()).equals(chave)) {
                throw new IllegalArgumentException("Já existe uma categoria com esse nome.");
            }
        }
    }

    private static String chaveNome(String nome) {
        String semAcentos = Normalizer.normalize(nome.strip(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return semAcentos.toLowerCase(Locale.ROOT);
    }

    private static Rubrica copiar(Rubrica rubrica) {
        return new Rubrica(rubrica.getId(), rubrica.getNome(), rubrica.getTipoRubrica(), rubrica.isAtivo(), rubrica.getCategoriaCatalogo());
    }
}