package com.gestaofinanceira.service;

import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.justificacaoemotivo.JustificacaoDaoImpl;
import com.gestaofinanceira.dao.fornecedor.FornecedorDaoImpl;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.movimentos.MovimentoDaoImpl;
import com.gestaofinanceira.model.membro.EstadoParticipacao;
import com.gestaofinanceira.model.propostaorcamento.EstadoProposta;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.justificacaoemotivo.Justificacao;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.gestaofinanceira.model.utilizador.Utilizador;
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
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new IllegalArgumentException("O início não pode ser posterior ao fim.");
        }
        Long agregadoId = membro.getAgregado().getId();
        List<Membro> participacoes = membroDao.listarPorAgregado(agregadoId);
        var movimentos = movimentoDao.listarParaHistorico(agregadoId, inicio, fim,
                rubrica == null ? null : rubrica.getId(), fornecedor == null ? null : fornecedor.getId(),
                autor == null ? null : autor.getId(), necessario);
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
        String limpo = com.gestaofinanceira.service.validarnif.NifService.limpar(nif);
        if (limpo == null) throw new IllegalArgumentException("Indica o NIF do fornecedor.");
        return new FornecedorDaoImpl().procurarPorNif(limpo).filter(Fornecedor::isAtivo);
    }

    /** Procura a última classificação de um fornecedor dentro do histórico autorizado. */
    public Optional<Movimento> consultarUltimoMovimentoDoFornecedor(Long agregadoId, String nif) {
        return DatabaseConnection.inTransaction(() -> {
            Membro membro = procurarParticipacao(agregadoId);
            var fornecedor = procurarFornecedorAtivo(nif);
            if (fornecedor.isEmpty()) return Optional.empty();
            return consultarHistorico(membro, null, null, null, fornecedor.get(), null, null, null, null)
                    .stream().findFirst();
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
            var movimento = consultarMovimento(agregadoId, movimentoId);
            var justificacoes = List.copyOf(justificacaoDao.listarPorMovimento(movimentoId));
            var id = autenticacao.obterSessaoAtiva().orElseThrow().getUtilizador().getId();
            var partes = new com.gestaofinanceira.dao.movimentos.DespesaDivididaDaoImpl()
                    .listarPorMovimento(movimentoId);
            var parcela = partes.stream().filter(p -> id.equals(p.getUtilizador().getId()))
                    .map(p -> new ParcelaPessoal(p.getPercentagem(), p.getValor(),
                            p.getEstadoDespesaDividida().getDesignacao())).findFirst();
            var documento = new com.gestaofinanceira.dao.documentopdf.DocumentoPdfDaoImpl()
                    .procurarPorMovimento(movimentoId).map(pdf -> pdf.getNomeFicheiro()).orElse("Sem anexo");
            return new InformacaoMovimento(movimento, !partes.isEmpty(), documento, justificacoes, parcela,
                    new com.gestaofinanceira.dao.movimentos.NotaMovimentoDao().ler(movimentoId));
        });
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
        if (inicio != null && fim != null && inicio.isAfter(fim)) {
            throw new IllegalArgumentException("O início não pode ser posterior ao fim.");
        }
        String termo = pesquisa == null ? "" : pesquisa.strip().toLowerCase(Locale.ROOT);
        List<Movimento> resultado = new ArrayList<>();
        for (Movimento movimento : movimentos) {
            if (!visivelPara(membro, movimento, participacoes)) continue;
            if (inicio != null && (movimento.getDataDocumento() == null || movimento.getDataDocumento().isBefore(inicio))) continue;
            if (fim != null && (movimento.getDataDocumento() == null || movimento.getDataDocumento().isAfter(fim))) continue;
            if (rubrica != null && (movimento.getRubrica() == null || !mesmo(rubrica, movimento.getRubrica(), rubrica.getId(), movimento.getRubrica().getId()))) continue;
            if (fornecedor != null && (movimento.getFornecedor() == null || !mesmo(fornecedor, movimento.getFornecedor(), fornecedor.getId(), movimento.getFornecedor().getId()))) continue;
            if (autor != null && (movimento.getUtilizador() == null || !mesmo(autor, movimento.getUtilizador(), autor.getId(), movimento.getUtilizador().getId()))) continue;
            if (tipo != null && !tipo.isBlank() && (movimento.getRubrica() == null
                    || movimento.getRubrica().getTipoRubrica() == null
                    || !tipo.strip().equalsIgnoreCase(movimento.getRubrica().getTipoRubrica().getDesignacao()))) continue;
            if (necessario != null && !necessario.equals(movimento.getNecessario())) continue;
            String descricao = movimento.getDescricao() == null ? "" : movimento.getDescricao().toLowerCase(Locale.ROOT);
            String comercial = movimento.getNomeComercial();
            if (!termo.isEmpty() && !descricao.contains(termo)
                    && (comercial == null || !comercial.toLowerCase(Locale.ROOT).contains(termo))) continue;
            resultado.add(movimento);
        }
        return List.copyOf(resultado);
    }

    /** Apenas devolve detalhe de movimentos que o membro pode consultar. */
    public List<Justificacao> consultarJustificacoes(Membro membro, List<Membro> participacoes, Movimento movimento, List<Justificacao> justificacoes) {
        validarAcesso(membro, movimento, participacoes);
        Objects.requireNonNull(justificacoes, "Indica as justificações.");
        List<Justificacao> resultado = new ArrayList<>();
        for (Justificacao j : justificacoes) {
            if (j != null && j.getMovimento() != null && mesmo(movimento, j.getMovimento(), movimento.getId(), j.getMovimento().getId())) resultado.add(j);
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
        if (movimento == null || !Boolean.TRUE.equals(movimento.isAtivo())
                || !Boolean.TRUE.equals(movimento.isVisivel()) || movimento.getAgregado() == null
                || movimento.getUtilizador() == null || movimento.getDataRegisto() == null
                || !mesmo(membro.getAgregado(), movimento.getAgregado(), membro.getAgregado().getId(), movimento.getAgregado().getId())) {
            return false;
        }
        // Uma participação terminada continua válida para movimentos registados durante a sua vigência.
        for (Membro autor : participacoes) {
            if (autor == null || autor.getUtilizador() == null || autor.getAgregado() == null
                    || autor.getDataEntrada() == null || autor.getEstadoParticipacao() == null) continue;
            if (!mesmo(autor.getUtilizador(), movimento.getUtilizador(), autor.getUtilizador().getId(), movimento.getUtilizador().getId())
                    || !mesmo(autor.getAgregado(), movimento.getAgregado(), autor.getAgregado().getId(), movimento.getAgregado().getId())) continue;
            String estado = autor.getEstadoParticipacao().getDesignacao();
            if (EstadoParticipacao.DESIGNACAO_PENDENTE.equalsIgnoreCase(estado)
                    || EstadoProposta.REJEITADA.getEstadoParticipacao().equalsIgnoreCase(estado)) continue;
            if (movimento.getDataRegisto().isBefore(autor.getDataEntrada())) continue;
            if (autor.getDataSaida() != null && movimento.getDataRegisto().isAfter(autor.getDataSaida())) continue;
            return true;
        }
        return false;
    }
    private static boolean mesmo(Object a, Object b, Number idA, Number idB) {
        return a == b || (idA != null && idB != null && idA.longValue() == idB.longValue());
    }

    public Optional<Rubrica> consultarRubricaCae(Long agregadoId, String cae) {
        return DatabaseConnection.inTransaction(() -> {
            procurarParticipacao(agregadoId);
            return new com.gestaofinanceira.dao.rubrica.RubricaDaoImpl().procurarPorCae(cae);
        });
    }
}
