package com.gestaofinanceira.controller.ajudaesuporte;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.ajudaesuporte.CategoriaAjudaDao;
import com.gestaofinanceira.dao.ajudaesuporte.CategoriaAjudaDaoImpl;
import com.gestaofinanceira.dao.ajudaesuporte.PerguntaFrequenteDaoImpl;
import com.gestaofinanceira.dao.utilizador.UtilizadorDaoImpl;
import com.gestaofinanceira.model.ajudaesuporte.PerguntaFrequente;
import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.Sessao;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * Servico partilhado para Ajuda e Suporte (D26 / PK9 · UC68-70).
 *
 * <p><b>Identidade:</b> nenhum método aceita dados de utilizador fornecidos pelo chamador.
 * Quem chama passa apenas a {@link Sessao} do login acordado (PK1, PR #44). Em cada operação, a
 * sessão só é aceite se for a sessão ativa do {@link AuthService} nesse momento; o nome, o e-mail,
 * o estado e o tipo da conta são lidos dela nessa altura. Terminar a sessão, desativar ou bloquear
 * a conta revoga o acesso de imediato (o {@code AuthService} termina a sessão nesses casos).
 *
 * <p><b>Configuração:</b> no modo local, as categorias podem ser carregadas por uma lista.
 * No modo MySQL, as categorias e as perguntas são lidas da base de dados. Nas duas situações,
 * criar, alterar ou desativar perguntas frequentes exige um Administrador com sessão válida.
 */
public class AjudaESuporteService {

    public static final int MAX_PERGUNTA = 500;
    public static final int MAX_RESPOSTA_BYTES = 65535;
    public static final int MAX_ASSUNTO = 255;
    public static final int MAX_EMAIL = 255;

    private static final String REGEX_EMAIL = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";

    /** Categoria de ajuda imutável exposta pela camada de serviço. */
    public record CategoriaAjuda(Long id, String nome, Long categoriaPaiId, boolean ativo) {
        public CategoriaAjuda {
            if (id != null && id <= 0) {
                throw new IllegalArgumentException("O identificador da categoria tem de ser positivo.");
            }
            if (nome == null || nome.isBlank()) {
                throw new IllegalArgumentException("O nome da categoria de ajuda e obrigatorio.");
            }
            nome = nome.trim();
            if (categoriaPaiId != null && categoriaPaiId.equals(id)) {
                throw new IllegalArgumentException("Uma categoria nao pode ser pai de si propria.");
            }
        }

        @Override
        public String toString() {
            return nome;
        }
    }

    /** Projeção imutável de uma FAQ devolvida pela consulta. Alterações só via operações autorizadas. */
    public static final class FaqItem {
        private final Long id;
        private final Long categoriaAjudaId;
        private final String categoriaNome;
        private final String pergunta;
        private final String resposta;
        private final boolean ativo;

        public FaqItem(Long id, Long categoriaAjudaId, String categoriaNome,
                       String pergunta, String resposta, boolean ativo) {
            if (id != null && id <= 0) {
                throw new IllegalArgumentException("O identificador da FAQ tem de ser positivo.");
            }
            if (categoriaAjudaId == null || categoriaAjudaId <= 0) {
                throw new IllegalArgumentException("A categoria da FAQ e obrigatoria.");
            }
            if (pergunta == null || pergunta.isBlank()) {
                throw new IllegalArgumentException("A pergunta e obrigatoria.");
            }
            if (resposta == null || resposta.isBlank()) {
                throw new IllegalArgumentException("A resposta e obrigatoria.");
            }
            this.id = id;
            this.categoriaAjudaId = categoriaAjudaId;
            this.categoriaNome = categoriaNome != null ? categoriaNome.trim() : "";
            this.pergunta = pergunta.trim();
            this.resposta = resposta.trim();
            this.ativo = ativo;
        }

        public Long getId() {
            return id;
        }

        public Long getCategoriaAjudaId() {
            return categoriaAjudaId;
        }

        public String getCategoriaNome() {
            return categoriaNome;
        }

        public String getPergunta() {
            return pergunta;
        }

        public String getResposta() {
            return resposta;
        }

        public boolean isAtivo() {
            return ativo;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (!(obj instanceof FaqItem outro)) {
                return false;
            }
            return ativo == outro.ativo
                    && Objects.equals(id, outro.id)
                    && Objects.equals(categoriaAjudaId, outro.categoriaAjudaId)
                    && Objects.equals(categoriaNome, outro.categoriaNome)
                    && Objects.equals(pergunta, outro.pergunta)
                    && Objects.equals(resposta, outro.resposta);
        }

        @Override
        public int hashCode() {
            return Objects.hash(id, categoriaAjudaId, categoriaNome, pergunta, resposta, ativo);
        }

        @Override
        public String toString() {
            return "FaqItem{id=" + id
                    + ", categoriaAjudaId=" + categoriaAjudaId
                    + ", categoriaNome='" + categoriaNome + '\''
                    + ", pergunta='" + pergunta + '\''
                    + ", ativo=" + ativo + '}';
        }
    }

    /** Estado interno de uma FAQ, encapsulado; nunca sai deste serviço. */
    private static final class FaqRegistro {
        private final Long id;
        private Long categoriaAjudaId;
        private String categoriaNome;
        private String pergunta;
        private String resposta;
        private boolean ativo;

        private FaqRegistro(Long id, CategoriaAjuda categoria, String pergunta, String resposta, boolean ativo) {
            if (id == null || id <= 0) {
                throw new IllegalArgumentException("O identificador da FAQ tem de ser positivo.");
            }
            Objects.requireNonNull(categoria, "A categoria e obrigatoria.");
            this.id = id;
            this.categoriaAjudaId = categoria.id();
            this.categoriaNome = categoria.nome();
            this.pergunta = validarPergunta(pergunta);
            this.resposta = validarTextoObrigatorioBytes(resposta, "A resposta e obrigatoria.", "A resposta");
            this.ativo = ativo;
        }

        private Long getId() {
            return id;
        }

        private Long getCategoriaAjudaId() {
            return categoriaAjudaId;
        }

        private boolean isAtivo() {
            return ativo;
        }

        private void editar(CategoriaAjuda novaCategoria, String novaPergunta, String novaResposta) {
            Objects.requireNonNull(novaCategoria, "A categoria e obrigatoria.");
            String perguntaValidada = validarPergunta(novaPergunta);
            String respostaValidada = validarTextoObrigatorioBytes(novaResposta, "A resposta e obrigatoria.", "A resposta");
            this.categoriaAjudaId = novaCategoria.id();
            this.categoriaNome = novaCategoria.nome();
            this.pergunta = perguntaValidada;
            this.resposta = respostaValidada;
        }

        private void alternarAtivo() {
            this.ativo = !this.ativo;
        }

        private boolean correspondeTermo(String termoNormalizado) {
            if (termoNormalizado.isEmpty()) {
                return true;
            }
            return normalizarTexto(pergunta).contains(termoNormalizado)
                    || normalizarTexto(resposta).contains(termoNormalizado);
        }

        private int pontuarParaChatbot(String[] palavrasNormalizadas) {
            String perguntaNorm = normalizarTexto(pergunta);
            String combinada = perguntaNorm + " " + normalizarTexto(resposta);
            int pontos = 0;
            for (String palavra : palavrasNormalizadas) {
                if (palavra.length() >= 3 && combinada.contains(palavra)) {
                    pontos += perguntaNorm.contains(palavra) ? 2 : 1;
                }
            }
            return pontos;
        }

        private FaqItem paraSnapshot(String nomeCategoriaAtual) {
            String nomeFinal = (nomeCategoriaAtual != null && !nomeCategoriaAtual.isBlank())
                    ? nomeCategoriaAtual
                    : categoriaNome;
            return new FaqItem(id, categoriaAjudaId, nomeFinal, pergunta, resposta, ativo);
        }
    }

    /** Estado de entrega do pedido de suporte. */
    public enum EstadoEntregaSuporte {
        ENVIADO(true, "Pedido enviado ao suporte com sucesso."),
        NAO_ENVIADO_INTEGRACAO_INDISPONIVEL(false,
                "Registo apenas em memoria nesta sessao; integracao de envio ao suporte nao configurada."),
        FALHA_ENVIO(false, "Nao foi possivel enviar o pedido ao suporte.");

        private final boolean entregue;
        private final String descricaoPadrao;

        EstadoEntregaSuporte(boolean entregue, String descricaoPadrao) {
            this.entregue = entregue;
            this.descricaoPadrao = descricaoPadrao;
        }

        public boolean isEntregue() {
            return entregue;
        }

        public String getDescricaoPadrao() {
            return descricaoPadrao;
        }
    }

    /** Contrato polimórfico para entrega de pedidos de suporte (ex.: SMTP ou repositório). */
    @FunctionalInterface
    public interface CanalEntregaSuporte {
        void enviar(PedidoSuporte pedido);
    }

    /** Registo imutável de um pedido de contacto de suporte. */
    public record PedidoSuporte(
            long protocolo,
            String remetente,
            String contactoEmail,
            String assunto,
            String mensagem,
            LocalDateTime dataCriacao,
            boolean antesDoLogin,
            EstadoEntregaSuporte estadoEntrega,
            String detalheEstado
    ) {
        public PedidoSuporte {
            if (protocolo <= 0) {
                throw new IllegalArgumentException("O protocolo tem de ser positivo.");
            }
            if (remetente == null || remetente.isBlank()) {
                throw new IllegalArgumentException("O remetente e obrigatorio.");
            }
            if (contactoEmail == null || contactoEmail.isBlank()) {
                throw new IllegalArgumentException("O e-mail de contacto e obrigatorio.");
            }
            if (assunto == null || assunto.isBlank()) {
                throw new IllegalArgumentException("O assunto e obrigatorio.");
            }
            if (mensagem == null || mensagem.isBlank()) {
                throw new IllegalArgumentException("A mensagem e obrigatoria.");
            }
            Objects.requireNonNull(dataCriacao, "A data de criacao e obrigatoria.");
            Objects.requireNonNull(estadoEntrega, "O estado de entrega e obrigatorio.");
            remetente = remetente.trim();
            contactoEmail = contactoEmail.trim();
            assunto = assunto.trim();
            mensagem = mensagem.trim();
            detalheEstado = (detalheEstado == null || detalheEstado.isBlank())
                    ? estadoEntrega.getDescricaoPadrao()
                    : detalheEstado.trim();
        }

        public boolean enviado() {
            return estadoEntrega.isEntregue();
        }
    }

    /**
     * Vista imutável da conta da sessão ativa, criada em cada operação. Os métodos internos só usam
     * esta vista, nunca o {@code Utilizador} da sessão.
     */
    private record ContaDaSessao(String nome, String email, boolean ativa, boolean bloqueada, boolean administrador) {
        boolean podeAdministrar() {
            return ativa && !bloqueada && administrador;
        }
    }

    /** Devolve a sessão ativa do login; na aplicação é sempre {@code AuthService::obterSessaoAtiva}. */
    private final Supplier<Optional<Sessao>> sessaoAtiva;
    private final CanalEntregaSuporte canalEntregaSuporte;
    private final CategoriaAjudaDao categoriaDao;
    private final PerguntaFrequenteDaoImpl perguntaDao;
    private final UtilizadorDaoImpl utilizadorDao = new UtilizadorDaoImpl();
    private final Map<Long, CategoriaAjuda> categorias = new LinkedHashMap<>();
    private final Map<Long, FaqRegistro> faqs = new LinkedHashMap<>();
    private final List<PedidoSuporte> pedidosSuporte = new ArrayList<>();
    private final AtomicLong proximoIdFaq = new AtomicLong(1);
    private final AtomicLong proximoProtocoloSuporte = new AtomicLong(100);

    /** Usa as categorias e perguntas da base de dados. O visitante continua sem precisar de sessão. */
    public AjudaESuporteService(AuthService autenticacao, CanalEntregaSuporte canalEntregaSuporte) {
        this(Objects.requireNonNull(autenticacao, "Indica a autenticação.")::obterSessaoAtiva,
                canalEntregaSuporte);
    }

    /** Consulta pública de FAQs, com as mesmas regras de visibilidade da consulta autenticada. */
    public static AjudaESuporteService consultaPublica() {
        return consultaPublica(null);
    }

    public static AjudaESuporteService consultaPublica(CanalEntregaSuporte canal) {
        return new AjudaESuporteService(Optional::empty, canal);
    }

    private AjudaESuporteService(Supplier<Optional<Sessao>> sessaoAtiva, CanalEntregaSuporte canalEntregaSuporte) {
        this.sessaoAtiva = sessaoAtiva;
        this.canalEntregaSuporte = canalEntregaSuporte;
        this.categoriaDao = new CategoriaAjudaDaoImpl();
        this.perguntaDao = new PerguntaFrequenteDaoImpl();
    }

    /**
     * @param autenticacao        o {@code AuthService} do login (PK1), a mesma instância do ecrã de login
     * @param canalEntregaSuporte canal de envio para o suporte, ou {@code null} se não configurado
     * @param categoriasIniciais  catálogo carregado no arranque (pode ser {@code null} para vazio)
     */
    public AjudaESuporteService(
            AuthService autenticacao,
            CanalEntregaSuporte canalEntregaSuporte,
            List<CategoriaAjuda> categoriasIniciais
    ) {
        this(Objects.requireNonNull(autenticacao, "O servico de autenticacao e obrigatorio.")::obterSessaoAtiva,
                canalEntregaSuporte, categoriasIniciais);
    }

    /**
     * Só para testes do pacote: permite indicar a fonte da sessão ativa. Fica visível apenas dentro do
     * pacote, por isso o ecrã e os outros serviços só conseguem usar o construtor com o {@code AuthService}.
     */
    AjudaESuporteService(
            Supplier<Optional<Sessao>> sessaoAtiva,
            CanalEntregaSuporte canalEntregaSuporte,
            List<CategoriaAjuda> categoriasIniciais
    ) {
        this.sessaoAtiva = Objects.requireNonNull(sessaoAtiva, "A fonte da sessao ativa e obrigatoria.");
        this.canalEntregaSuporte = canalEntregaSuporte;
        this.categoriaDao = null;
        this.perguntaDao = null;
        validarECarregarCategorias(categoriasIniciais);
    }

    public boolean isIntegracaoSuporteDisponivel() {
        return canalEntregaSuporte != null;
    }

    /**
     * Substitui o catálogo de categorias. Operação de administração: exige sessão de Administrador.
     *
     * @throws IllegalArgumentException se existir categoria nula, sem id positivo ou duplicada
     */
    public synchronized void definirCategorias(Sessao sessao, List<CategoriaAjuda> novasCategorias) {
        exigirAdministrador(sessao, "alterar o catalogo de categorias");
        if (categoriaDao != null) {
            throw new IllegalStateException("O catálogo guardado não pode ser substituído por uma lista local.");
        }
        validarECarregarCategorias(novasCategorias);
    }

    private void validarECarregarCategorias(List<CategoriaAjuda> novas) {
        Map<Long, CategoriaAjuda> validadas = new LinkedHashMap<>();
        if (novas != null) {
            for (CategoriaAjuda categoria : novas) {
                if (categoria == null) {
                    throw new IllegalArgumentException("A categoria de ajuda nao pode ser nula.");
                }
                if (categoria.id() == null || categoria.id() <= 0) {
                    throw new IllegalArgumentException("Cada categoria de ajuda tem de ter um identificador positivo.");
                }
                if (validadas.containsKey(categoria.id())) {
                    throw new IllegalArgumentException("Existem categorias de ajuda duplicadas com o id " + categoria.id() + ".");
                }
                validadas.put(categoria.id(), categoria);
            }
        }
        categorias.clear();
        categorias.putAll(validadas);
    }

    /** Ver categorias inativas exige Administrador com sessão válida. */
    public synchronized List<CategoriaAjuda> listarCategorias(Sessao sessao, boolean incluirInativas) {
        if (incluirInativas) {
            exigirAdministrador(sessao, "consultar categorias inativas");
        }
        atualizarCategoriasGuardadas();
        return categoriasVisiveis(incluirInativas);
    }

    private List<CategoriaAjuda> categoriasVisiveis(boolean incluirInativas) {
        List<CategoriaAjuda> resultado = new ArrayList<>();
        for (CategoriaAjuda categoria : categorias.values()) {
            if (incluirInativas || isCategoriaAtiva(categoria.id())) {
                resultado.add(categoria);
            }
        }
        return List.copyOf(resultado);
    }

    /**
     * FAQ por id. Quem não é Administrador ativo só recebe FAQs ativas de categorias ativas;
     * as restantes devolvem vazio, sem revelar que existem.
     */
    public synchronized Optional<FaqItem> procurarFaqPorId(Sessao sessao, Long id) {
        atualizarCategoriasGuardadas();
        Optional<FaqRegistro> registro = procurarRegistroPorId(id);
        if (registro.isEmpty()) {
            return Optional.empty();
        }
        FaqRegistro faq = registro.get();
        boolean visivelPublicamente = faq.isAtivo() && isCategoriaAtiva(faq.getCategoriaAjudaId());
        if (!visivelPublicamente && !isAdministradorAtivo(sessao)) {
            return Optional.empty();
        }
        return Optional.of(paraFaqItem(faq));
    }

    /** Pesquisa de FAQs. Incluir inativas exige Administrador com sessão válida. */
    public synchronized List<FaqItem> consultarFaqs(
            Sessao sessao,
            Long categoriaId,
            String termoPesquisa,
            boolean incluirInativas
    ) {
        return consultarAjuda(sessao, categoriaId, termoPesquisa, incluirInativas).perguntas();
    }

    public record ConsultaAjuda(List<CategoriaAjuda> categorias, List<FaqItem> perguntas) {}

    /** A pesquisa e o seletor usam as categorias ativas da mesma leitura. */
    public synchronized ConsultaAjuda consultarAjuda(Sessao sessao, Long categoriaId,
                                                     String termoPesquisa, boolean incluirInativas) {
        if (incluirInativas) {
            exigirAdministrador(sessao, "consultar perguntas frequentes inativas");
        }
        String termo = termoPesquisa != null ? normalizarTexto(termoPesquisa) : "";
        List<FaqItem> resultado = new ArrayList<>();
        for (FaqRegistro faq : listarRegistos()) {
            if (!incluirInativas && (!faq.isAtivo() || !isCategoriaAtiva(faq.getCategoriaAjudaId()))) {
                continue;
            }
            if (categoriaId != null && !categoriaId.equals(faq.getCategoriaAjudaId())) {
                continue;
            }
            if (!faq.correspondeTermo(termo)) {
                continue;
            }
            resultado.add(paraFaqItem(faq));
        }
        return new ConsultaAjuda(categoriasVisiveis(false), List.copyOf(resultado));
    }

    public synchronized FaqItem criarFaq(Sessao sessao, Long categoriaId, String pergunta, String resposta) {
        return guardarFaq(sessao, "criar perguntas frequentes", () -> criarFaqInterno(categoriaId, pergunta, resposta));
    }

    private FaqItem criarFaqInterno(Long categoriaId, String pergunta, String resposta) {
        atualizarCategoriasGuardadas();
        CategoriaAjuda cat = exigirCategoriaValida(categoriaId);
        if (perguntaDao != null) {
            PerguntaFrequente nova = new PerguntaFrequente(carregarCategoria(cat.id()), pergunta, resposta);
            return paraFaqItem(paraRegisto(perguntaDao.inserir(nova)));
        }
        FaqRegistro registro = new FaqRegistro(proximoIdFaq.getAndIncrement(), cat, pergunta, resposta, true);
        faqs.put(registro.getId(), registro);
        return paraFaqItem(registro);
    }

    public synchronized void editarFaq(
            Sessao sessao,
            FaqItem faq,
            Long categoriaId,
            String pergunta,
            String resposta
    ) {
        editarFaq(sessao, faq != null ? faq.getId() : null, categoriaId, pergunta, resposta);
    }

    public synchronized FaqItem editarFaq(
            Sessao sessao,
            Long faqId,
            Long categoriaId,
            String pergunta,
            String resposta
    ) {
        return guardarFaq(sessao, "editar perguntas frequentes",
                () -> editarFaqInterno(faqId, categoriaId, pergunta, resposta));
    }

    public synchronized void alternarAtivoFaq(Sessao sessao, FaqItem faq) {
        alternarAtivoFaq(sessao, faq != null ? faq.getId() : null);
    }

    public synchronized FaqItem alternarAtivoFaq(Sessao sessao, Long faqId) {
        return guardarFaq(sessao, "alterar o estado de perguntas frequentes", () -> alternarAtivoInterno(faqId));
    }

    /**
     * Chatbot público: responde só com FAQs ativas de categorias ativas.
     * Não usa identidade, por isso não expõe nada além disso.
     */
    public synchronized String responderChatbot(String mensagemUtilizador) {
        if (mensagemUtilizador == null || mensagemUtilizador.isBlank()) {
            return "Escreve uma dúvida ou palavra-chave para eu procurar nas perguntas frequentes.";
        }
        String[] palavras = normalizarTexto(mensagemUtilizador).split("[^\\p{L}\\p{N}]+");

        FaqRegistro melhorFaq = null;
        int melhorPontuacao = 0;
        for (FaqRegistro faq : listarRegistos()) {
            if (!faq.isAtivo() || !isCategoriaAtiva(faq.getCategoriaAjudaId())) {
                continue;
            }
            int pontos = faq.pontuarParaChatbot(palavras);
            if (pontos > melhorPontuacao) {
                melhorPontuacao = pontos;
                melhorFaq = faq;
            }
        }

        if (melhorFaq != null && melhorPontuacao > 0) {
            FaqItem item = paraFaqItem(melhorFaq);
            return "Encontrei isto em [" + item.getCategoriaNome() + "]:\n"
                    + "P: " + item.getPergunta() + "\n"
                    + "R: " + item.getResposta();
        }
        return "Não encontrei uma resposta nas perguntas frequentes. Tenta outras palavras-chave.";
    }

    /**
     * Contacto de suporte. Com sessão válida, o remetente e o e-mail vêm da conta registada.
     * Sem sessão (antes do login), é obrigatório indicar o e-mail. Uma sessão inválida ou
     * terminada é recusada, em vez de ser tratada como visitante.
     */
    public synchronized PedidoSuporte enviarContactoSuporte(
            Sessao sessao,
            String contactoEmail,
            String assunto,
            String mensagem
    ) {
        Optional<ContaDaSessao> conta = resolverSessaoOpcional(sessao);
        String assuntoLimpo = validarAssunto(assunto);
        String mensagemLimpa = validarTextoObrigatorioBytes(mensagem, "A mensagem de suporte e obrigatoria.", "A mensagem");

        boolean antesDoLogin = conta.isEmpty();
        String remetente = conta.map(contaDaSessao -> contaDaSessao.nome() != null && !contaDaSessao.nome().isBlank() ? contaDaSessao.nome().trim() : "Utilizador")
                .orElse("Visitante (antes do login)");
        String emailBase = (contactoEmail != null && !contactoEmail.isBlank())
                ? contactoEmail
                : conta.map(ContaDaSessao::email).orElse(null);
        String emailFinal = validarEmailContacto(emailBase);

        PedidoSuporte pedido = processarEntregaSuporte(
                proximoProtocoloSuporte.getAndIncrement(),
                remetente,
                emailFinal,
                assuntoLimpo,
                mensagemLimpa,
                LocalDateTime.now(),
                antesDoLogin
        );
        pedidosSuporte.add(pedido);
        return pedido;
    }

    /** Pedidos de suporte contêm dados pessoais: só Administrador com sessão válida. */
    public synchronized List<PedidoSuporte> listarPedidosSuporte(Sessao sessao) {
        exigirAdministrador(sessao, "consultar os pedidos de suporte");
        return List.copyOf(pedidosSuporte);
    }

    /** true se a sessão é a sessão ativa do login e a conta está ativa, não bloqueada e é Administrador. */
    public synchronized boolean isAdministradorAtivo(Sessao sessao) {
        ContaDaSessao conta = resolver(sessao).orElse(null);
        return conta != null && conta.podeAdministrar() && podeAdministrarNaBase(sessao);
    }

    // ------------------------------------------------------------------ identidade e autorização

    /**
     * Vista da conta, se a sessão for a sessão ativa do {@code AuthService} neste momento.
     * Uma sessão terminada, de outro login ou que já não é a atual dá {@code Optional.empty()}.
     */
    private Optional<ContaDaSessao> resolver(Sessao sessao) {
        if (sessao == null) {
            return Optional.empty();
        }
        Sessao ativa = sessaoAtiva.get().orElse(null);
        if (ativa == null || ativa != sessao || !ativa.isAtiva() || ativa.getUtilizador() == null) {
            return Optional.empty();
        }
        Utilizador utilizador = ativa.getUtilizador();
        TipoUtilizador tipo = utilizador.getTipoUtilizador();
        boolean administrador = tipo != null && tipo.isAtivo()
                && TipoUtilizador.DESIGNACAO_ADMINISTRADOR.equalsIgnoreCase(tipo.getDesignacao());
        return Optional.of(new ContaDaSessao(utilizador.getNome(), utilizador.getEmail(), utilizador.isAtivo(), utilizador.isBloqueado(), administrador));
    }

    /** Resolve a sessão para a vista da conta; recusa sessão nula, inválida ou terminada. */
    private ContaDaSessao exigirSessaoValida(Sessao sessao, String acao) {
        return resolver(sessao).orElseThrow(() -> new SecurityException(
                "Sessao invalida ou terminada: e necessario iniciar sessao para " + acao + "."));
    }

    /** Exige sessão válida de Administrador, com o estado atual da conta no registo. */
    private void exigirAdministrador(Sessao sessao, String acao) {
        exigirAdministradorNaSessao(sessao, acao);
        if (!podeAdministrarNaBase(sessao)) {
            throw new SecurityException("Acesso negado: apenas Administradores podem " + acao + ".");
        }
    }

    private void exigirAdministradorNaSessao(Sessao sessao, String acao) {
        ContaDaSessao conta = exigirSessaoValida(sessao, acao);
        if (!conta.ativa()) {
            throw new SecurityException("Utilizador inativo sem permissao para " + acao + ".");
        }
        if (conta.bloqueada()) {
            throw new SecurityException("Utilizador bloqueado sem permissao para " + acao + ".");
        }
        if (!conta.administrador()) {
            throw new SecurityException("Acesso negado: apenas Administradores podem " + acao + ".");
        }
    }

    private boolean podeAdministrarNaBase(Sessao sessao) {
        if (perguntaDao == null) {
            return true;
        }
        Long id = sessao.getUtilizador().getId();
        if (id == null) {
            return false;
        }
        Utilizador utilizador = utilizadorDao.procurarPorId(id).orElse(null);
        if (utilizador == null || !utilizador.isAtivo() || utilizador.isBloqueado()) {
            return false;
        }
        TipoUtilizador tipo = utilizador.getTipoUtilizador();
        return tipo != null && tipo.isAtivo()
                && TipoUtilizador.DESIGNACAO_ADMINISTRADOR.equalsIgnoreCase(tipo.getDesignacao());
    }

    /** Sessão nula = visitante (Optional vazio). Sessão presente mas inválida = erro. */
    private Optional<ContaDaSessao> resolverSessaoOpcional(Sessao sessao) {
        if (sessao == null) {
            return Optional.empty();
        }
        return Optional.of(exigirSessaoValida(sessao, "enviar contacto de suporte"));
    }

    // ------------------------------------------------------------------ internos

    private FaqItem guardarFaq(Sessao sessao, String acao, Supplier<FaqItem> gravar) {
        exigirAdministradorNaSessao(sessao, acao);
        if (perguntaDao == null) {
            return gravar.get();
        }
        return DatabaseConnection.inTransaction(() -> {
            Long id = sessao.getUtilizador().getId();
            if (id == null || !utilizadorDao.bloquearParaAlterar(id)) {
                throw new SecurityException("A conta guardada não permite " + acao + ".");
            }
            exigirAdministrador(sessao, acao);
            return gravar.get();
        });
    }

    private FaqRegistro procurarFaqParaAlterar(Long faqId) {
        Optional<FaqRegistro> registo = perguntaDao == null ? procurarRegistroPorId(faqId)
                : perguntaDao.procurarParaAlterar(faqId).map(this::paraRegisto);
        return registo.orElseThrow(() -> new IllegalArgumentException("A pergunta frequente selecionada nao existe."));
    }

    private FaqItem editarFaqInterno(Long faqId, Long categoriaId, String pergunta, String resposta) {
        if (faqId == null) {
            throw new IllegalArgumentException("Seleciona uma pergunta na tabela para editar.");
        }
        atualizarCategoriasGuardadas();
        FaqRegistro registro = procurarFaqParaAlterar(faqId);
        registro.editar(exigirCategoriaValida(categoriaId), pergunta, resposta);
        guardarRegisto(registro);
        return paraFaqItem(registro);
    }

    private FaqItem alternarAtivoInterno(Long faqId) {
        if (faqId == null) {
            throw new IllegalArgumentException("Seleciona uma pergunta na tabela.");
        }
        atualizarCategoriasGuardadas();
        FaqRegistro registro = procurarFaqParaAlterar(faqId);
        registro.alternarAtivo();
        guardarRegisto(registro);
        return paraFaqItem(registro);
    }

    private Optional<FaqRegistro> procurarRegistroPorId(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        if (perguntaDao == null) {
            return Optional.ofNullable(faqs.get(id));
        }
        return perguntaDao.procurarPorId(id).map(this::paraRegisto);
    }

    private List<FaqRegistro> listarRegistos() {
        if (perguntaDao == null) {
            return new ArrayList<>(faqs.values());
        }
        return DatabaseConnection.inTransaction(() -> {
            var guardadas = atualizarCategoriasGuardadas();
            List<FaqRegistro> registos = new ArrayList<>();
            for (PerguntaFrequente pergunta : perguntaDao.listarComCategorias(guardadas)) {
                registos.add(paraRegisto(pergunta));
            }
            return registos;
        });
    }

    private List<com.gestaofinanceira.model.ajudaesuporte.CategoriaAjuda> atualizarCategoriasGuardadas() {
        if (categoriaDao == null) return List.of();
        var guardadas = categoriaDao.listarTodos();
        List<CategoriaAjuda> opcoes = new ArrayList<>();
        for (var categoria : guardadas) opcoes.add(paraCategoria(categoria));
        validarECarregarCategorias(opcoes);
        return guardadas;
    }

    private static CategoriaAjuda paraCategoria(com.gestaofinanceira.model.ajudaesuporte.CategoriaAjuda categoria) {
        Long paiId = categoria.getCategoriaPai() == null ? null : categoria.getCategoriaPai().getId();
        return new CategoriaAjuda(categoria.getId(), categoria.getNome(), paiId, categoria.isAtivo());
    }

    private FaqRegistro paraRegisto(PerguntaFrequente pergunta) {
        return new FaqRegistro(pergunta.getId(), paraCategoria(pergunta.getCategoria()),
                pergunta.getPergunta(), pergunta.getResposta(), pergunta.isAtivo());
    }

    private com.gestaofinanceira.model.ajudaesuporte.CategoriaAjuda carregarCategoria(Long id) {
        return categoriaDao.procurarPorId(id)
                .orElseThrow(() -> new DaoException("A categoria de ajuda deixou de existir."));
    }

    private void guardarRegisto(FaqRegistro registo) {
        if (perguntaDao != null) {
            PerguntaFrequente alterada = new PerguntaFrequente(registo.id, carregarCategoria(registo.categoriaAjudaId),
                    registo.pergunta, registo.resposta, registo.ativo);
            if (!perguntaDao.atualizar(alterada)) {
                throw new DaoException("A pergunta frequente deixou de existir.");
            }
        }
    }

    private Optional<CategoriaAjuda> procurarCategoriaPorId(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(categorias.get(id));
    }

    private FaqItem paraFaqItem(FaqRegistro registro) {
        String nomeCategoriaAtual = procurarCategoriaPorId(registro.getCategoriaAjudaId())
                .map(CategoriaAjuda::nome)
                .orElse(null);
        return registro.paraSnapshot(nomeCategoriaAtual);
    }

    private boolean isCategoriaAtiva(Long categoriaId) {
        if (categoriaId == null) {
            return false;
        }
        CategoriaAjuda atual = categorias.get(categoriaId);
        if (atual == null) {
            return false;
        }
        Set<Long> visitadas = new HashSet<>();
        while (atual != null) {
            if (!atual.ativo() || !visitadas.add(atual.id())) {
                return false;
            }
            Long paiId = atual.categoriaPaiId();
            if (paiId == null) {
                break;
            }
            atual = categorias.get(paiId);
            if (atual == null) {
                return false;
            }
        }
        return true;
    }

    private CategoriaAjuda exigirCategoriaValida(Long categoriaId) {
        if (categoriaId == null) {
            throw new IllegalArgumentException("Seleciona uma categoria de ajuda valida.");
        }
        CategoriaAjuda cat = categorias.get(categoriaId);
        if (cat == null || !isCategoriaAtiva(cat.id())) {
            throw new IllegalArgumentException("A categoria de ajuda selecionada e invalida ou esta inativa.");
        }
        return cat;
    }

    private PedidoSuporte processarEntregaSuporte(
            long protocolo,
            String remetente,
            String emailFinal,
            String assuntoLimpo,
            String mensagemLimpa,
            LocalDateTime agora,
            boolean antesDoLogin
    ) {
        CanalEntregaSuporte canal = this.canalEntregaSuporte;
        if (canal == null) {
            return new PedidoSuporte(protocolo, remetente, emailFinal, assuntoLimpo, mensagemLimpa, agora,
                    antesDoLogin,
                    EstadoEntregaSuporte.NAO_ENVIADO_INTEGRACAO_INDISPONIVEL,
                    "O pedido #" + protocolo + " NAO foi enviado ao suporte porque a integracao de envio/persistencia "
                            + "ainda nao esta configurada. Os dados ficam guardados apenas em memoria durante esta sessao.");
        }
        PedidoSuporte pedidoParaEnvio = new PedidoSuporte(protocolo, remetente, emailFinal, assuntoLimpo, mensagemLimpa,
                agora, antesDoLogin, EstadoEntregaSuporte.ENVIADO,
                "Pedido de suporte #" + protocolo + " enviado ao suporte com sucesso.");
        try {
            canal.enviar(pedidoParaEnvio);
            return pedidoParaEnvio;
        } catch (RuntimeException e) {
            String motivo = (e.getMessage() != null && !e.getMessage().isBlank())
                    ? e.getMessage().trim()
                    : "erro inesperado na integracao de suporte";
            return new PedidoSuporte(protocolo, remetente, emailFinal, assuntoLimpo, mensagemLimpa, agora,
                    antesDoLogin, EstadoEntregaSuporte.FALHA_ENVIO,
                    "Nao foi possivel enviar o pedido #" + protocolo + " ao suporte: " + motivo);
        }
    }

    // ------------------------------------------------------------------ validações de campos

    private static String validarPergunta(String pergunta) {
        if (pergunta == null || pergunta.isBlank()) {
            throw new IllegalArgumentException("A pergunta e obrigatoria.");
        }
        String limpa = pergunta.trim();
        if (limpa.length() > MAX_PERGUNTA) {
            throw new IllegalArgumentException("A pergunta nao pode ter mais de " + MAX_PERGUNTA + " caracteres.");
        }
        return limpa;
    }

    private static String validarTextoObrigatorioBytes(String texto, String erroObrigatorio, String nomeCampo) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException(erroObrigatorio);
        }
        String limpo = texto.trim();
        if (limpo.getBytes(StandardCharsets.UTF_8).length > MAX_RESPOSTA_BYTES) {
            throw new IllegalArgumentException(nomeCampo + " nao pode ter mais de " + MAX_RESPOSTA_BYTES + " bytes em UTF-8.");
        }
        return limpo;
    }

    private static String validarAssunto(String assunto) {
        if (assunto == null || assunto.isBlank()) {
            throw new IllegalArgumentException("O assunto do contacto de suporte e obrigatorio.");
        }
        String limpo = assunto.trim();
        if (limpo.length() > MAX_ASSUNTO) {
            throw new IllegalArgumentException("O assunto nao pode ter mais de " + MAX_ASSUNTO + " caracteres.");
        }
        return limpo;
    }

    private static String validarEmailContacto(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Indica um e-mail de contacto valido.");
        }
        String limpo = email.trim().toLowerCase(Locale.ROOT);
        if (limpo.length() > MAX_EMAIL || !limpo.matches(REGEX_EMAIL)) {
            throw new IllegalArgumentException("Indica um e-mail de contacto valido.");
        }
        return limpo;
    }

    private static String normalizarTexto(String texto) {
        if (texto == null) {
            return "";
        }
        String semAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return semAcentos.trim().toLowerCase(Locale.ROOT);
    }
}