package com.gestaofinanceira.controller.ajudaesuporte;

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

import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;

/**
 * Servico partilhado para Ajuda e Suporte (D26 / PK9 · UC68-70).
 *
 * Aplica abstracao, encapsulamento, polimorfismo por interface
 * ({@link CanalEntregaSuporte}) e enumerado com estado ({@link EstadoEntregaSuporte}).
 */
public class AjudaESuporteService {

    public static final int MAX_PERGUNTA = 500;
    public static final int MAX_RESPOSTA_BYTES = 65535;
    public static final int MAX_ASSUNTO = 255;
    public static final int MAX_EMAIL = 255;

    private static final String REGEX_EMAIL = "^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$";

    /**
     * Categoria de ajuda imutavel exposta pela camada de servico.
     */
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

    /**
     * Projecao imutavel (read-only) de uma FAQ devolvida pela consulta.
     * Todas as alteracoes tem de passar pelas operacoes autorizadas do servico.
     */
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

    /**
     * Entidade interna totalmente encapsulada: controla o seu proprio estado
     * e regras de pesquisa/pontuacao atraves dos seus metodos.
     */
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
            this.categoriaAjudaId = novaCategoria.id();
            this.categoriaNome = novaCategoria.nome();
            this.pergunta = validarPergunta(novaPergunta);
            this.resposta = validarTextoObrigatorioBytes(novaResposta, "A resposta e obrigatoria.", "A resposta");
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

    /**
     * Estado de entrega do pedido de suporte, com atributos e comportamento proprios.
     */
    public enum EstadoEntregaSuporte {
        ENVIADO(true, "Pedido enviado ao suporte com sucesso."),
        NAO_ENVIADO_INTEGRACAO_INDISPONIVEL(false,
                "Registo apenas em memoria nesta sessao; integracao de envio ao suporte nao configurada."),
        FALHA_ENVIO(false, "Nao foi possivel enviar o pedido ao suporte.");

        private final boolean entregue;
        private final String descricaoPadrao;

        private EstadoEntregaSuporte(boolean entregue, String descricaoPadrao) {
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

    /**
     * Contrato polimorfico para entrega de pedidos de suporte (ex.: SMTP ou repositorio).
     */
    @FunctionalInterface
    public interface CanalEntregaSuporte {
        void enviar(PedidoSuporte pedido);
    }

    /**
     * Registo imutavel de um pedido de contacto de suporte.
     */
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

        public PedidoSuporte(
                long protocolo,
                String remetente,
                String contactoEmail,
                String assunto,
                String mensagem,
                LocalDateTime dataCriacao,
                boolean antesDoLogin
        ) {
            this(
                    protocolo,
                    remetente,
                    contactoEmail,
                    assunto,
                    mensagem,
                    dataCriacao,
                    antesDoLogin,
                    EstadoEntregaSuporte.NAO_ENVIADO_INTEGRACAO_INDISPONIVEL,
                    EstadoEntregaSuporte.NAO_ENVIADO_INTEGRACAO_INDISPONIVEL.getDescricaoPadrao()
            );
        }

        public boolean enviado() {
            return estadoEntrega.isEntregue();
        }
    }

    private final Map<Long, CategoriaAjuda> categorias = new LinkedHashMap<>();
    private final Map<Long, FaqRegistro> faqs = new LinkedHashMap<>();
    private final List<PedidoSuporte> pedidosSuporte = new ArrayList<>();
    private final AtomicLong proximoIdFaq = new AtomicLong(1);
    private final AtomicLong proximoProtocoloSuporte = new AtomicLong(100);
    private volatile CanalEntregaSuporte canalEntregaSuporte;

    public AjudaESuporteService() {
        this(null);
    }

    public AjudaESuporteService(CanalEntregaSuporte canalEntregaSuporte) {
        this.canalEntregaSuporte = canalEntregaSuporte;
    }

    public void setCanalEntregaSuporte(CanalEntregaSuporte canalEntregaSuporte) {
        this.canalEntregaSuporte = canalEntregaSuporte;
    }

    public boolean isIntegracaoSuporteDisponivel() {
        return canalEntregaSuporte != null;
    }

    /**
     * Define o catalogo de categorias de ajuda ativas/inativas.
     *
     * @param novasCategorias lista de categorias a carregar (pode ser null para limpar)
     * @throws IllegalArgumentException se existir categoria nula, sem id positivo ou duplicada
     */
    public synchronized void definirCategorias(List<CategoriaAjuda> novasCategorias) {
        Map<Long, CategoriaAjuda> validadas = new LinkedHashMap<>();
        if (novasCategorias != null) {
            for (CategoriaAjuda c : novasCategorias) {
                if (c == null) {
                    throw new IllegalArgumentException("A categoria de ajuda nao pode ser nula.");
                }
                if (c.id() == null || c.id() <= 0) {
                    throw new IllegalArgumentException("Cada categoria de ajuda tem de ter um identificador positivo.");
                }
                if (validadas.containsKey(c.id())) {
                    throw new IllegalArgumentException("Existem categorias de ajuda duplicadas com o id " + c.id() + ".");
                }
                validadas.put(c.id(), c);
            }
        }
        categorias.clear();
        categorias.putAll(validadas);
    }

    /**
     * Lista categorias. Ver categorias inativas exige Administrador ativo.
     */
    public synchronized List<CategoriaAjuda> listarCategorias(Utilizador utilizadorAtual, boolean incluirInativas) {
        if (incluirInativas) {
            validarPermissaoAdministrador(utilizadorAtual, "consultar categorias inativas");
        }
        return listarCategoriasInterno(incluirInativas);
    }

    private List<CategoriaAjuda> listarCategoriasInterno(boolean incluirInativas) {
        List<CategoriaAjuda> resultado = new ArrayList<>();
        for (CategoriaAjuda c : categorias.values()) {
            if (incluirInativas || isCategoriaAtiva(c.id())) {
                resultado.add(c);
            }
        }
        return List.copyOf(resultado);
    }

    public synchronized Optional<CategoriaAjuda> procurarCategoriaPorId(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(categorias.get(id));
    }

    /**
     * Procura uma FAQ por id. Visitantes e utilizadores comuns só recebem FAQs ativas
     * de categorias ativas; qualquer outra devolve vazio, sem revelar que existe.
     * Administradores ativos recebem também as inativas.
     */
    public synchronized Optional<FaqItem> procurarFaqPorId(Utilizador utilizadorAtual, Long id) {
        Optional<FaqRegistro> registro = procurarRegistroPorId(id);
        if (registro.isEmpty()) {
            return Optional.empty();
        }
        FaqRegistro faq = registro.get();
        boolean visivelPublicamente = faq.isAtivo() && isCategoriaAtiva(faq.getCategoriaAjudaId());
        if (!visivelPublicamente && !isAdministradorAtivo(utilizadorAtual)) {
            return Optional.empty();
        }
        return Optional.of(paraFaqItem(faq));
    }

    /**
     * Consulta interna, sem verificação de permissão: só é chamada depois de o
     * overload com {@link Utilizador} já ter validado se {@code incluirInativas}
     * é permitido. NÃO tornar público — foi exatamente este método, exposto sem
     * controlo, que permitia a qualquer chamador ver FAQs inativas sem ser
     * Administrador (ponto 1 da revisão: "operações apenas através de operações
     * autorizadas").
     */
    private synchronized List<FaqItem> consultarFaqs(Long categoriaId, String termoPesquisa, boolean incluirInativas) {
        String termo = termoPesquisa != null ? normalizarTexto(termoPesquisa) : "";
        List<FaqItem> resultado = new ArrayList<>();

        for (FaqRegistro faq : faqs.values()) {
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
        return List.copyOf(resultado);
    }

    public synchronized List<FaqItem> consultarFaqs(
            Utilizador utilizadorAtual,
            Long categoriaId,
            String termoPesquisa,
            boolean incluirInativas
    ) {
        if (incluirInativas) {
            validarPermissaoAdministrador(utilizadorAtual, "consultar perguntas frequentes inativas");
        }
        return consultarFaqs(categoriaId, termoPesquisa, incluirInativas);
    }

    public synchronized FaqItem criarFaq(Utilizador utilizadorAtual, Long categoriaId, String pergunta, String resposta) {
        validarPermissaoAdministrador(utilizadorAtual, "criar perguntas frequentes");
        CategoriaAjuda cat = exigirCategoriaValida(categoriaId);
        FaqRegistro registro = new FaqRegistro(
                proximoIdFaq.getAndIncrement(),
                cat,
                pergunta,
                resposta,
                true
        );
        faqs.put(registro.getId(), registro);
        return paraFaqItem(registro);
    }

    public synchronized void editarFaq(
            Utilizador utilizadorAtual,
            FaqItem faq,
            Long categoriaId,
            String pergunta,
            String resposta
    ) {
        validarPermissaoAdministrador(utilizadorAtual, "editar perguntas frequentes");
        Long faqId = faq != null ? faq.getId() : null;
        editarFaqInterno(faqId, categoriaId, pergunta, resposta);
    }

    public synchronized FaqItem editarFaq(
            Utilizador utilizadorAtual,
            Long faqId,
            Long categoriaId,
            String pergunta,
            String resposta
    ) {
        validarPermissaoAdministrador(utilizadorAtual, "editar perguntas frequentes");
        return editarFaqInterno(faqId, categoriaId, pergunta, resposta);
    }

    public synchronized void alternarAtivoFaq(Utilizador utilizadorAtual, FaqItem faq) {
        validarPermissaoAdministrador(utilizadorAtual, "alterar o estado de perguntas frequentes");
        Long faqId = faq != null ? faq.getId() : null;
        alternarAtivoInterno(faqId);
    }

    public synchronized FaqItem alternarAtivoFaq(Utilizador utilizadorAtual, Long faqId) {
        validarPermissaoAdministrador(utilizadorAtual, "alterar o estado de perguntas frequentes");
        return alternarAtivoInterno(faqId);
    }

    /**
     * Atendimento simples por chatbot (antes e depois do login),
     * considerando apenas FAQs ativas de categorias ativas.
     */
    public synchronized String responderChatbot(String mensagemUtilizador) {
        if (mensagemUtilizador == null || mensagemUtilizador.isBlank()) {
            return "Escreve uma duvida ou palavra-chave para eu procurar nas perguntas frequentes.";
        }
        String[] palavras = normalizarTexto(mensagemUtilizador).split("[^\\p{L}\\p{N}]+");

        FaqRegistro melhorFaq = null;
        int melhorPontuacao = 0;

        for (FaqRegistro faq : faqs.values()) {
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
        return "Nao encontrei uma resposta direta nas FAQs para '" + mensagemUtilizador.trim()
                + "'. Podes tentar outras palavras ou usar o formulario de Contacto de Suporte.";
    }

    /**
     * Processa um pedido de contacto de suporte (antes ou depois do login).
     * Se houver canal configurado, envia pela integracao; caso contrario, regista
     * apenas em memoria nesta sessao com estado explicito de NAO enviado.
     */
    public synchronized PedidoSuporte enviarContactoSuporte(
            Utilizador utilizadorAtual,
            String contactoEmail,
            String assunto,
            String mensagem
    ) {
        String assuntoLimpo = validarAssunto(assunto);
        String mensagemLimpa = validarTextoObrigatorioBytes(
                mensagem,
                "A mensagem de suporte e obrigatoria.",
                "A mensagem"
        );

        boolean antesDoLogin = utilizadorAtual == null;
        String remetente = resolverRemetente(utilizadorAtual);
        String emailFinal = resolverEmailContacto(utilizadorAtual, contactoEmail);
        long protocolo = proximoProtocoloSuporte.getAndIncrement();

        PedidoSuporte pedido = processarEntregaSuporte(
                protocolo,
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

    /**
     * Lista os pedidos de contacto de suporte (contêm dados pessoais).
     * Só Administradores ativos podem consultar.
     */
    public synchronized List<PedidoSuporte> listarPedidosSuporte(Utilizador utilizadorAtual) {
        validarPermissaoAdministrador(utilizadorAtual, "consultar os pedidos de suporte");
        return List.copyOf(pedidosSuporte);
    }

    public boolean isAdministradorAtivo(Utilizador utilizador) {
        return utilizador != null
                && utilizador.isAtivo()
                && !utilizador.isBloqueado()
                && ehTipoAdministradorAtivo(utilizador);
    }

    private FaqItem editarFaqInterno(Long faqId, Long categoriaId, String pergunta, String resposta) {
        if (faqId == null) {
            throw new IllegalArgumentException("Seleciona uma pergunta na tabela para editar.");
        }
        FaqRegistro registro = procurarRegistroPorId(faqId)
                .orElseThrow(() -> new IllegalArgumentException("A pergunta frequente selecionada nao existe."));
        CategoriaAjuda cat = exigirCategoriaValida(categoriaId);
        registro.editar(cat, pergunta, resposta);
        return paraFaqItem(registro);
    }

    private FaqItem alternarAtivoInterno(Long faqId) {
        if (faqId == null) {
            throw new IllegalArgumentException("Seleciona uma pergunta na tabela.");
        }
        FaqRegistro registro = procurarRegistroPorId(faqId)
                .orElseThrow(() -> new IllegalArgumentException("A pergunta frequente selecionada nao existe."));
        registro.alternarAtivo();
        return paraFaqItem(registro);
    }

    private Optional<FaqRegistro> procurarRegistroPorId(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(faqs.get(id));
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

    private boolean ehTipoAdministradorAtivo(Utilizador utilizador) {
        TipoUtilizador tipo = utilizador.getTipoUtilizador();
        return tipo != null
                && tipo.isAtivo()
                && TipoUtilizador.DESIGNACAO_ADMINISTRADOR.equalsIgnoreCase(tipo.getDesignacao());
    }

    private void validarPermissaoAdministrador(Utilizador utilizadorAtual, String acao) {
        Objects.requireNonNull(acao, "A acao e obrigatoria.");
        if (utilizadorAtual == null) {
            throw new SecurityException("Acesso negado: e necessario iniciar sessao como Administrador para " + acao + ".");
        }
        if (!utilizadorAtual.isAtivo()) {
            throw new SecurityException("Utilizador inativo sem permissao para " + acao + ".");
        }
        if (utilizadorAtual.isBloqueado()) {
            throw new SecurityException("Utilizador bloqueado sem permissao para " + acao + ".");
        }
        if (!ehTipoAdministradorAtivo(utilizadorAtual)) {
            throw new SecurityException("Acesso negado: apenas Administradores podem " + acao + ".");
        }
    }

    private String resolverRemetente(Utilizador utilizadorAtual) {
        if (utilizadorAtual == null) {
            return "Visitante (antes do login)";
        }
        return (utilizadorAtual.getNome() != null && !utilizadorAtual.getNome().isBlank())
                ? utilizadorAtual.getNome().trim()
                : "Utilizador";
    }

    private String resolverEmailContacto(Utilizador utilizadorAtual, String contactoEmail) {
        if (utilizadorAtual == null) {
            if (contactoEmail == null || contactoEmail.isBlank()) {
                throw new IllegalArgumentException("Indica um e-mail de contacto quando envias suporte antes do login.");
            }
            return validarEmailContacto(contactoEmail);
        }
        String emailBase = (contactoEmail != null && !contactoEmail.isBlank())
                ? contactoEmail
                : utilizadorAtual.getEmail();
        return validarEmailContacto(emailBase);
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
            return new PedidoSuporte(
                    protocolo,
                    remetente,
                    emailFinal,
                    assuntoLimpo,
                    mensagemLimpa,
                    agora,
                    antesDoLogin,
                    EstadoEntregaSuporte.NAO_ENVIADO_INTEGRACAO_INDISPONIVEL,
                    "O pedido #" + protocolo + " NAO foi enviado ao suporte porque a integracao de envio/persistencia "
                            + "ainda nao esta configurada. Os dados ficam guardados apenas em memoria durante esta sessao."
            );
        }

        PedidoSuporte pedidoParaEnvio = new PedidoSuporte(
                protocolo,
                remetente,
                emailFinal,
                assuntoLimpo,
                mensagemLimpa,
                agora,
                antesDoLogin,
                EstadoEntregaSuporte.ENVIADO,
                "Pedido de suporte #" + protocolo + " enviado ao suporte com sucesso."
        );
        try {
            canal.enviar(pedidoParaEnvio);
            return pedidoParaEnvio;
        } catch (RuntimeException e) {
            String motivo = (e.getMessage() != null && !e.getMessage().isBlank())
                    ? e.getMessage().trim()
                    : "erro inesperado na integracao de suporte";
            return new PedidoSuporte(
                    protocolo,
                    remetente,
                    emailFinal,
                    assuntoLimpo,
                    mensagemLimpa,
                    agora,
                    antesDoLogin,
                    EstadoEntregaSuporte.FALHA_ENVIO,
                    "Nao foi possivel enviar o pedido #" + protocolo + " ao suporte: " + motivo
            );
        }
    }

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
            throw new IllegalArgumentException(
                    nomeCampo + " nao pode ter mais de " + MAX_RESPOSTA_BYTES + " bytes em UTF-8.");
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
        String semAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        return semAcentos.trim().toLowerCase(Locale.ROOT);
    }
}