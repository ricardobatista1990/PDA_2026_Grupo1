package com.gestaofinanceira.service;

import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.documentopdf.DocumentoPdfDaoImpl;
import com.gestaofinanceira.dao.fornecedor.FornecedorDaoImpl;
import com.gestaofinanceira.dao.justificacaoemotivo.JustificacaoDaoImpl;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.movimentos.DespesaDivididaDaoImpl;
import com.gestaofinanceira.dao.movimentos.MovimentoDaoImpl;
import com.gestaofinanceira.dao.movimentos.NotaMovimentoDao;
import com.gestaofinanceira.dao.rubrica.RubricaDaoImpl;
import com.gestaofinanceira.model.documentopdf.DocumentoPdf;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.gestaofinanceira.model.justificacaoemotivo.Justificacao;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.DespesaDividida;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.propostaorcamento.EstadoProposta;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.validarnif.NifService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/** Consulta de movimentos e justificações, com os mesmos filtros sobre listas ou sobre o MySQL. */
public class ConsultaMovimentoService {
    private final AuthService autenticacao;
    private final MembroDaoImpl membroDao = new MembroDaoImpl();
    private final MovimentoDaoImpl movimentoDao = new MovimentoDaoImpl();
    private final JustificacaoDaoImpl justificacaoDao = new JustificacaoDaoImpl();

    public ConsultaMovimentoService() {
        this.autenticacao = null;
    }

    /** Carrega os movimentos apenas para o agregado em que a conta tem participação ativa. */
    public ConsultaMovimentoService(AuthService autenticacao) {
        this.autenticacao = Objects.requireNonNull(autenticacao, "Indica a autenticação.");
    }

    public List<Movimento> consultar(Long agregadoId, LocalDate inicio, LocalDate fim, Rubrica rubrica,
            Fornecedor fornecedor, Utilizador autor, String tipo, Boolean necessario, String pesquisa) {
        return DatabaseConnection.inTransaction(() -> consultarHistorico(procurarParticipacao(agregadoId),
                inicio, fim, rubrica, fornecedor, autor, tipo, necessario, pesquisa));
    }

    private List<Movimento> consultarHistorico(Membro membro, LocalDate inicio, LocalDate fim, Rubrica rubrica,
            Fornecedor fornecedor, Utilizador autor, String tipo, Boolean necessario, String pesquisa) {
        validarPeriodo(inicio, fim);
        Long agregadoId = membro.getAgregado().getId();
        List<Membro> participacoes = membroDao.listarPorAgregado(agregadoId);
        Long rubricaId = rubrica == null ? null : rubrica.getId();
        Long fornecedorId = fornecedor == null ? null : fornecedor.getId();
        Long autorId = autor == null ? null : autor.getId();
        List<Movimento> movimentos = movimentoDao.listarParaHistorico(
                agregadoId, inicio, fim, rubricaId, fornecedorId, autorId, necessario);
        return consultar(membro, participacoes, movimentos, inicio, fim, rubrica, fornecedor,
                autor, tipo, necessario, pesquisa);
    }

    public Optional<Fornecedor> consultarFornecedor(Long agregadoId, String nif) {
        return DatabaseConnection.inTransaction(() -> {
            procurarParticipacao(agregadoId);
            return procurarFornecedorAtivo(nif);
        });
    }

    private Optional<Fornecedor> procurarFornecedorAtivo(String nif) {
        String nifLimpo = NifService.limpar(nif);
        if (nifLimpo == null) {
            throw new IllegalArgumentException("Indica o NIF do fornecedor.");
        }
        return new FornecedorDaoImpl().procurarPorNif(nifLimpo).filter(Fornecedor::isAtivo);
    }

    /** Procura a última classificação de um fornecedor dentro do histórico autorizado. */
    public Optional<Movimento> consultarUltimoMovimentoDoFornecedor(Long agregadoId, String nif) {
        return consultarUltimoMovimentoDoFornecedor(agregadoId, nif, null);
    }

    /** Em edição, ignora o próprio movimento ao procurar o mais recente da loja. */
    public Optional<Movimento> consultarUltimoMovimentoDoFornecedor(Long agregadoId, String nif,
                                                                   Long movimentoExcluidoId) {
        return DatabaseConnection.inTransaction(() -> {
            Membro membro = procurarParticipacao(agregadoId);
            Optional<Fornecedor> fornecedor = procurarFornecedorAtivo(nif);
            if (fornecedor.isEmpty()) {
                return Optional.empty();
            }
            List<Movimento> historico = consultarHistorico(
                    membro, null, null, null, fornecedor.get(), null, null, null, null);
            return historico.stream()
                    .filter(movimento -> movimentoExcluidoId == null || !movimentoExcluidoId.equals(movimento.getId()))
                    .findFirst();
        });
    }

    /** Carrega um movimento guardado com as mesmas regras de acesso do histórico. */
    public Movimento consultarMovimento(Long agregadoId, Long movimentoId) {
        return DatabaseConnection.inTransaction(() -> {
            Membro membro = procurarParticipacao(agregadoId);
            Objects.requireNonNull(movimentoId, "Indica o movimento.");
            Movimento movimento = movimentoDao.procurarPorId(movimentoId)
                    .orElseThrow(() -> new SecurityException("Movimento indisponível neste agregado."));
            validarAcesso(membro, movimento, membroDao.listarPorAgregado(agregadoId));
            return movimento;
        });
    }

    public List<Justificacao> consultarJustificacoes(Long agregadoId, Long movimentoId) {
        return DatabaseConnection.inTransaction(() -> {
            consultarMovimento(agregadoId, movimentoId);
            return List.copyOf(justificacaoDao.listarPorMovimento(movimentoId));
        });
    }

    public record ParcelaPessoal(BigDecimal percentagem, BigDecimal valor, String estado) {}

    public record InformacaoMovimento(Movimento movimento, boolean dividida, String documento, List<Justificacao> justificacoes,
                                      Optional<ParcelaPessoal> parcela, String nota) {}

    /** A mesma autorização do histórico precede a leitura dos dados associados. */
    public InformacaoMovimento consultarInformacao(Long agregadoId, Long movimentoId) {
        return DatabaseConnection.inTransaction(() -> {
            Movimento movimento = consultarMovimento(agregadoId, movimentoId);
            List<Justificacao> justificacoes = List.copyOf(justificacaoDao.listarPorMovimento(movimentoId));
            Long utilizadorId = autenticacao.obterSessaoAtiva().orElseThrow().getUtilizador().getId();
            List<DespesaDividida> partes = new DespesaDivididaDaoImpl().listarPorMovimento(movimentoId);
            Optional<ParcelaPessoal> parcela = procurarParcelaPessoal(partes, utilizadorId);
            DocumentoPdf documento = new DocumentoPdfDaoImpl().procurarPorMovimento(movimentoId).orElse(null);
            String nomeFicheiro = "Sem anexo";
            if (documento != null && documento.getNomeFicheiro() != null) {
                nomeFicheiro = documento.getNomeFicheiro();
            }
            String nota = new NotaMovimentoDao().ler(movimentoId);
            return new InformacaoMovimento(movimento, !partes.isEmpty(), nomeFicheiro, justificacoes, parcela, nota);
        });
    }

    private Optional<ParcelaPessoal> procurarParcelaPessoal(List<DespesaDividida> partes, Long utilizadorId) {
        for (DespesaDividida parte : partes) {
            if (utilizadorId.equals(parte.getUtilizador().getId())) {
                return Optional.of(new ParcelaPessoal(parte.getPercentagem(), parte.getValor(),
                        parte.getEstadoDespesaDividida().getDesignacao()));
            }
        }
        return Optional.empty();
    }

    private Membro procurarParticipacao(Long agregadoId) {
        if (autenticacao == null) {
            throw new IllegalStateException("Usa o serviço de consultas ligado ao MySQL.");
        }
        Objects.requireNonNull(agregadoId, "Indica o agregado.");
        Sessao sessao = autenticacao.obterSessaoAtiva()
                .orElseThrow(() -> new SecurityException("Inicia sessão para consultar movimentos."));
        if (sessao.getUtilizador().getId() == null) {
            throw new SecurityException("É necessária uma conta guardada.");
        }
        Membro membro = membroDao.procurarAtivoPorUtilizadorEAgregado(sessao.getUtilizador().getId(), agregadoId)
                .orElseThrow(() -> new SecurityException("É necessária uma participação ativa no agregado."));
        validarMembro(membro);
        return membro;
    }

    public List<Movimento> consultar(Membro membro, List<Membro> participacoes, List<Movimento> movimentos,
            LocalDate inicio, LocalDate fim, Rubrica rubrica, Fornecedor fornecedor,
            Utilizador autor, String tipo, Boolean necessario, String pesquisa) {
        validarMembro(membro);
        Objects.requireNonNull(movimentos, "Indica os movimentos.");
        Objects.requireNonNull(participacoes, "Indica as participações do agregado.");
        validarPeriodo(inicio, fim);
        String termo = pesquisa == null ? "" : pesquisa.strip().toLowerCase(Locale.ROOT);
        List<Movimento> resultado = new ArrayList<>();
        for (Movimento movimento : movimentos) {
            if (!visivelPara(membro, movimento, participacoes)) {
                continue;
            }
            if (!dentroDoPeriodo(movimento.getDataDocumento(), inicio, fim)) {
                continue;
            }
            if (!correspondeAosFiltros(movimento, rubrica, fornecedor, autor, tipo, necessario)) {
                continue;
            }
            if (correspondeAPesquisa(movimento, termo)) {
                resultado.add(movimento);
            }
        }
        return List.copyOf(resultado);
    }

    private static void validarPeriodo(LocalDate inicio, LocalDate fim) {
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new IllegalArgumentException("O início não pode ser posterior ao fim.");
        }
    }

    private static boolean dentroDoPeriodo(LocalDate data, LocalDate inicio, LocalDate fim) {
        if (data == null) {
            return inicio == null && fim == null;
        }
        if (inicio != null && data.isBefore(inicio)) {
            return false;
        }
        return fim == null || !data.isAfter(fim);
    }

    // Quando um filtro não foi indicado, ignoramos esse campo.
    private static boolean correspondeAosFiltros(Movimento movimento, Rubrica rubrica, Fornecedor fornecedor,
                                                 Utilizador autor, String tipo, Boolean necessario) {
        if (rubrica != null) {
            Rubrica registada = movimento.getRubrica();
            if (registada == null || !mesmoRegisto(rubrica, registada, rubrica.getId(), registada.getId())) {
                return false;
            }
        }
        if (fornecedor != null) {
            Fornecedor registado = movimento.getFornecedor();
            if (registado == null || !mesmoRegisto(fornecedor, registado, fornecedor.getId(), registado.getId())) {
                return false;
            }
        }
        if (autor != null) {
            Utilizador registado = movimento.getUtilizador();
            if (registado == null || !mesmoRegisto(autor, registado, autor.getId(), registado.getId())) {
                return false;
            }
        }
        if (tipo != null && !tipo.isBlank()) {
            Rubrica registada = movimento.getRubrica();
            if (registada == null || registada.getTipoRubrica() == null) {
                return false;
            }
            if (!tipo.strip().equalsIgnoreCase(registada.getTipoRubrica().getDesignacao())) {
                return false;
            }
        }
        return necessario == null || necessario.equals(movimento.getNecessario());
    }

    private static boolean correspondeAPesquisa(Movimento movimento, String termo) {
        if (termo.isEmpty()) {
            return true;
        }
        String descricao = movimento.getDescricao();
        if (descricao != null && descricao.toLowerCase(Locale.ROOT).contains(termo)) {
            return true;
        }
        String nomeComercial = movimento.getNomeComercial();
        return nomeComercial != null && nomeComercial.toLowerCase(Locale.ROOT).contains(termo);
    }

    /** Apenas devolve detalhe de movimentos que o membro pode consultar. */
    public List<Justificacao> consultarJustificacoes(Membro membro, List<Membro> participacoes, Movimento movimento, List<Justificacao> justificacoes) {
        validarAcesso(membro, movimento, participacoes);
        Objects.requireNonNull(justificacoes, "Indica as justificações.");
        List<Justificacao> resultado = new ArrayList<>();
        for (Justificacao justificacao : justificacoes) {
            if (justificacao == null || justificacao.getMovimento() == null) {
                continue;
            }
            Movimento associado = justificacao.getMovimento();
            if (mesmoRegisto(movimento, associado, movimento.getId(), associado.getId())) {
                resultado.add(justificacao);
            }
        }
        return List.copyOf(resultado);
    }

    /** Aplica a regra de visibilidade do histórico à operação sobre um movimento. */
    public static void validarAcesso(Membro membro, Movimento movimento, List<Membro> participacoes) {
        validarMembro(membro);
        Objects.requireNonNull(participacoes, "Indica as participações do agregado.");
        if (!visivelPara(membro, movimento, participacoes)) {
            throw new SecurityException("Movimento indisponível neste agregado.");
        }
    }

    private static void validarMembro(Membro membro) {
        if (membro == null || !membro.isAtivo() || membro.getUtilizador() == null
                || !membro.getUtilizador().podeManterSessao()
                || membro.getAgregado() == null || !membro.getAgregado().isAtivo()) {
            throw new SecurityException("É necessária uma participação ativa no agregado.");
        }
    }

    private static boolean visivelPara(Membro membro, Movimento movimento, List<Membro> participacoes) {
        if (movimento == null || !Boolean.TRUE.equals(movimento.isAtivo()) || !Boolean.TRUE.equals(movimento.isVisivel())) {
            return false;
        }
        if (movimento.getAgregado() == null || movimento.getUtilizador() == null || movimento.getDataRegisto() == null) {
            return false;
        }
        if (!mesmoAgregado(membro, movimento)) {
            return false;
        }

        // Uma participação terminada continua válida para movimentos registados durante a sua vigência.
        for (Membro participacao : participacoes) {
            if (autorParticipavaNoRegisto(participacao, movimento)) {
                return true;
            }
        }
        return false;
    }

    private static boolean autorParticipavaNoRegisto(Membro participacao, Movimento movimento) {
        if (participacao == null || participacao.getUtilizador() == null || participacao.getAgregado() == null
                || participacao.getDataEntrada() == null || participacao.getEstadoParticipacao() == null) {
            return false;
        }
        Utilizador utilizador = participacao.getUtilizador();
        Utilizador autor = movimento.getUtilizador();
        if (!mesmoRegisto(utilizador, autor, utilizador.getId(), autor.getId()) || !mesmoAgregado(participacao, movimento)) {
            return false;
        }
        String estado = participacao.getEstadoParticipacao().getDesignacao();
        if (EstadoParticipacao.DESIGNACAO_PENDENTE.equalsIgnoreCase(estado)
                || EstadoProposta.REJEITADA.getEstadoParticipacao().equalsIgnoreCase(estado)) {
            return false;
        }
        if (movimento.getDataRegisto().isBefore(participacao.getDataEntrada())) {
            return false;
        }
        return participacao.getDataSaida() == null || !movimento.getDataRegisto().isAfter(participacao.getDataSaida());
    }

    private static boolean mesmoAgregado(Membro membro, Movimento movimento) {
        return mesmoRegisto(membro.getAgregado(), movimento.getAgregado(),
                membro.getAgregado().getId(), movimento.getAgregado().getId());
    }

    // Em memória podemos ter o mesmo objeto sem identificador. No MySQL comparamos os identificadores.
    private static boolean mesmoRegisto(Object primeiro, Object segundo, Number primeiroId, Number segundoId) {
        if (primeiro == segundo) {
            return true;
        }
        return primeiroId != null && segundoId != null && primeiroId.longValue() == segundoId.longValue();
    }

    public Optional<Rubrica> consultarRubricaCae(Long agregadoId, String cae) {
        return DatabaseConnection.inTransaction(() -> {
            procurarParticipacao(agregadoId);
            return new RubricaDaoImpl().procurarPorCae(cae);
        });
    }
}
