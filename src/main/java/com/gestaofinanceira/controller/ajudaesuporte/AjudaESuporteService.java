package com.gestaofinanceira.controller.ajudaesuporte;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import com.gestaofinanceira.model.utilizador.TipoUtilizador;
import com.gestaofinanceira.model.utilizador.Utilizador;

/**
 * Servico em memoria partilhado para Ajuda e Suporte (D26 / PK9 · UC68-70).
 *
 * Separa o acesso/regras do controlador JavaFX (sem JDBC/SQL nesta fase) e suporta:
 * - consulta de categorias e FAQs antes e depois do login;
 * - administracao de FAQs (restrita a Administrador ativo);
 * - atendimento simples por chatbot baseado nas FAQs;
 * - registo de pedidos de contacto de suporte (antes ou apos login).
 */
public class AjudaESuporteService {

    public record CategoriaAjuda(Long id, String nome, Long categoriaPaiId, boolean ativo) {
        @Override
        public String toString() {
            return nome;
        }
    }

    public static final class FaqItem {
        private Long id;
        private Long categoriaAjudaId;
        private String categoriaNome;
        private String pergunta;
        private String resposta;
        private boolean ativo;

        public FaqItem(Long id, Long categoriaAjudaId, String categoriaNome,
                       String pergunta, String resposta, boolean ativo) {
            this.id = id;
            this.categoriaAjudaId = categoriaAjudaId;
            this.categoriaNome = categoriaNome;
            this.pergunta = pergunta;
            this.resposta = resposta;
            this.ativo = ativo;
        }

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public Long getCategoriaAjudaId() {
            return categoriaAjudaId;
        }

        public void setCategoriaAjudaId(Long categoriaAjudaId) {
            this.categoriaAjudaId = categoriaAjudaId;
        }

        public String getCategoriaNome() {
            return categoriaNome;
        }

        public void setCategoriaNome(String categoriaNome) {
            this.categoriaNome = categoriaNome;
        }

        public String getPergunta() {
            return pergunta;
        }

        public void setPergunta(String pergunta) {
            this.pergunta = pergunta;
        }

        public String getResposta() {
            return resposta;
        }

        public void setResposta(String resposta) {
            this.resposta = resposta;
        }

        public boolean isAtivo() {
            return ativo;
        }

        public void setAtivo(boolean ativo) {
            this.ativo = ativo;
        }
    }

    public record PedidoSuporte(
            long protocolo,
            String remetente,
            String contactoEmail,
            String assunto,
            String mensagem,
            LocalDateTime dataCriacao,
            boolean antesDoLogin
    ) {}

    private final List<CategoriaAjuda> categorias = new ArrayList<>();
    private final List<FaqItem> faqs = new ArrayList<>();
    private final List<PedidoSuporte> pedidosSuporte = new ArrayList<>();
    private final AtomicLong proximoIdFaq = new AtomicLong(1);
    private final AtomicLong proximoProtocoloSuporte = new AtomicLong(100);

    public void definirCategorias(List<CategoriaAjuda> novasCategorias) {
        categorias.clear();
        if (novasCategorias != null) {
            categorias.addAll(novasCategorias);
        }
    }

    public List<CategoriaAjuda> listarCategorias(boolean incluirInativas) {
        List<CategoriaAjuda> resultado = new ArrayList<>();
        for (CategoriaAjuda c : categorias) {
            if (incluirInativas || c.ativo()) {
                resultado.add(c);
            }
        }
        return List.copyOf(resultado);
    }

    public Optional<CategoriaAjuda> procurarCategoriaPorId(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        for (CategoriaAjuda c : categorias) {
            if (id.equals(c.id())) {
                return Optional.of(c);
            }
        }
        return Optional.empty();
    }

    public List<FaqItem> consultarFaqs(Long categoriaId, String termoPesquisa, boolean incluirInativas) {
        String termo = termoPesquisa != null ? termoPesquisa.trim().toLowerCase() : "";
        List<FaqItem> resultado = new ArrayList<>();

        for (FaqItem faq : faqs) {
            if (!incluirInativas && !faq.isAtivo()) {
                continue;
            }
            if (categoriaId != null && !categoriaId.equals(faq.getCategoriaAjudaId())) {
                continue;
            }
            if (!termo.isEmpty()) {
                String p = faq.getPergunta() != null ? faq.getPergunta().toLowerCase() : "";
                String r = faq.getResposta() != null ? faq.getResposta().toLowerCase() : "";
                if (!p.contains(termo) && !r.contains(termo)) {
                    continue;
                }
            }
            resultado.add(faq);
        }
        return resultado;
    }

    public FaqItem criarFaq(Utilizador utilizadorAtual, Long categoriaId, String pergunta, String resposta) {
        validarPermissaoAdministrador(utilizadorAtual, "criar perguntas frequentes");
        CategoriaAjuda cat = exigirCategoriaValida(categoriaId);
        String pLimpa = validarPergunta(pergunta);
        String rLimpa = validarResposta(resposta);

        FaqItem item = new FaqItem(
                proximoIdFaq.getAndIncrement(),
                cat.id(),
                cat.nome(),
                pLimpa,
                rLimpa,
                true
        );
        faqs.add(item);
        return item;
    }

    public void editarFaq(Utilizador utilizadorAtual, FaqItem faq, Long categoriaId, String pergunta, String resposta) {
        validarPermissaoAdministrador(utilizadorAtual, "editar perguntas frequentes");
        Objects.requireNonNull(faq, "Seleciona uma pergunta na tabela para editar.");
        CategoriaAjuda cat = exigirCategoriaValida(categoriaId);
        String pLimpa = validarPergunta(pergunta);
        String rLimpa = validarResposta(resposta);

        faq.setCategoriaAjudaId(cat.id());
        faq.setCategoriaNome(cat.nome());
        faq.setPergunta(pLimpa);
        faq.setResposta(rLimpa);
    }

    public void alternarAtivoFaq(Utilizador utilizadorAtual, FaqItem faq) {
        validarPermissaoAdministrador(utilizadorAtual, "alterar o estado de perguntas frequentes");
        Objects.requireNonNull(faq, "Seleciona uma pergunta na tabela.");
        faq.setAtivo(!faq.isAtivo());
    }

    /**
     * Atendimento simples por chatbot (disponivel antes e depois do login),
     * procurando correspondencia nas FAQs ativas.
     */
    public String responderChatbot(String mensagemUtilizador) {
        if (mensagemUtilizador == null || mensagemUtilizador.isBlank()) {
            return "Escreve uma duvida ou palavra-chave para eu procurar nas perguntas frequentes.";
        }
        String texto = mensagemUtilizador.trim().toLowerCase();
        String[] palavras = texto.split("\\s+");

        FaqItem melhorFaq = null;
        int melhorPontuacao = 0;

        for (FaqItem faq : faqs) {
            if (!faq.isAtivo()) {
                continue;
            }
            String combinada = ((faq.getPergunta() != null ? faq.getPergunta() : "") + " "
                    + (faq.getResposta() != null ? faq.getResposta() : "")).toLowerCase();
            int pontos = 0;
            for (String palavra : palavras) {
                if (palavra.length() >= 3 && combinada.contains(palavra)) {
                    pontos++;
                }
            }
            if (pontos > melhorPontuacao) {
                melhorPontuacao = pontos;
                melhorFaq = faq;
            }
        }

        if (melhorFaq != null && melhorPontuacao > 0) {
            return "Encontrei isto em [" + melhorFaq.getCategoriaNome() + "]:\n"
                    + "P: " + melhorFaq.getPergunta() + "\n"
                    + "R: " + melhorFaq.getResposta();
        }
        return "Nao encontrei uma resposta direta nas FAQs para '" + mensagemUtilizador.trim()
                + "'. Podes tentar outras palavras ou usar o formulario de Contacto de Suporte.";
    }

    /**
     * Regista um pedido de contacto de suporte (funciona antes e depois do login).
     */
    public PedidoSuporte enviarContactoSuporte(
            Utilizador utilizadorAtual,
            String contactoEmail,
            String assunto,
            String mensagem
    ) {
        if (assunto == null || assunto.isBlank()) {
            throw new IllegalArgumentException("O assunto do contacto de suporte e obrigatorio.");
        }
        if (mensagem == null || mensagem.isBlank()) {
            throw new IllegalArgumentException("A mensagem de suporte e obrigatoria.");
        }

        boolean antesDoLogin = utilizadorAtual == null;
        String remetente;
        String emailFinal;

        if (utilizadorAtual != null) {
            remetente = utilizadorAtual.getNome() != null ? utilizadorAtual.getNome() : "Utilizador";
            emailFinal = (contactoEmail != null && !contactoEmail.isBlank())
                    ? contactoEmail.trim()
                    : (utilizadorAtual.getEmail() != null ? utilizadorAtual.getEmail() : "");
        } else {
            if (contactoEmail == null || contactoEmail.isBlank()) {
                throw new IllegalArgumentException("Indica um e-mail de contacto quando envias suporte antes do login.");
            }
            remetente = "Visitante (antes do login)";
            emailFinal = contactoEmail.trim();
        }

        PedidoSuporte pedido = new PedidoSuporte(
                proximoProtocoloSuporte.getAndIncrement(),
                remetente,
                emailFinal,
                assunto.trim(),
                mensagem.trim(),
                LocalDateTime.now(),
                antesDoLogin
        );
        pedidosSuporte.add(pedido);
        return pedido;
    }

    public List<PedidoSuporte> listarPedidosSuporte() {
        return List.copyOf(pedidosSuporte);
    }

    private CategoriaAjuda exigirCategoriaValida(Long categoriaId) {
        if (categoriaId == null) {
            throw new IllegalArgumentException("Seleciona uma categoria de ajuda valida.");
        }
        return procurarCategoriaPorId(categoriaId)
                .filter(CategoriaAjuda::ativo)
                .orElseThrow(() -> new IllegalArgumentException("A categoria de ajuda selecionada e invalida ou esta inativa."));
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

        TipoUtilizador tipo = utilizadorAtual.getTipoUtilizador();
        boolean ehAdmin = tipo != null
                && tipo.isAtivo()
                && TipoUtilizador.DESIGNACAO_ADMINISTRADOR.equalsIgnoreCase(tipo.getDesignacao());

        if (!ehAdmin) {
            throw new SecurityException("Acesso negado: apenas Administradores podem " + acao + ".");
        }
    }

    private String validarPergunta(String pergunta) {
        if (pergunta == null || pergunta.isBlank()) {
            throw new IllegalArgumentException("A pergunta e obrigatoria.");
        }
        String limpa = pergunta.trim();
        if (limpa.length() > 500) {
            throw new IllegalArgumentException("A pergunta nao pode ter mais de 500 caracteres.");
        }
        return limpa;
    }

    private String validarResposta(String resposta) {
        if (resposta == null || resposta.isBlank()) {
            throw new IllegalArgumentException("A resposta e obrigatoria.");
        }
        return resposta.trim();
    }
}