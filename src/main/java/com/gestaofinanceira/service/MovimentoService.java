package com.gestaofinanceira.service;

import com.gestaofinanceira.controller.alertas.Alerta;
import com.gestaofinanceira.controller.alertas.AlertaService;
import com.gestaofinanceira.controller.movimentos.DespesaRecorrenteService;
import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.agregado.AgregadoDaoImpl;
import com.gestaofinanceira.dao.alertas.ConfiguracaoAlertasDaoImpl;
import com.gestaofinanceira.dao.fechomensal.FechoMensalDao;
import com.gestaofinanceira.dao.fechomensal.FechoMensalDaoImpl;
import com.gestaofinanceira.dao.membro.MembroDao;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.movimentos.DespesaDivididaDao;
import com.gestaofinanceira.dao.movimentos.DespesaDivididaDaoImpl;
import com.gestaofinanceira.dao.movimentos.DespesaRecorrenteDaoImpl;
import com.gestaofinanceira.dao.movimentos.MovimentoDao;
import com.gestaofinanceira.dao.movimentos.MovimentoDaoImpl;
import com.gestaofinanceira.dao.movimentos.PeriodicidadeDaoImpl;
import com.gestaofinanceira.dao.orcamento.LinhaOrcamentoDaoImpl;
import com.gestaofinanceira.dao.orcamento.OrcamentoAnualDaoImpl;
import com.gestaofinanceira.dao.rubrica.RubricaDao;
import com.gestaofinanceira.dao.rubrica.RubricaDaoImpl;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.alertas.ConfiguracaoAlertas;
import com.gestaofinanceira.model.fechomensal.FechoMensal;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.DespesaDividida;
import com.gestaofinanceira.model.movimentos.DespesaRecorrente;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.movimentos.Periodicidade;
import com.gestaofinanceira.model.orcamento.LinhaOrcamento;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

// Serviço responsável pelo registo, alteração e eliminação de movimentos financeiros
public class MovimentoService {
    private final com.gestaofinanceira.dao.fornecedor.FornecedorDao fornecedorDao =
            new com.gestaofinanceira.dao.fornecedor.FornecedorDaoImpl();

    // -- Atributos --

    // Serviço de autenticação, de onde vem o utilizador da sessão ativa
    private final AuthService authService;

    // Participações conhecidas (enquanto não há repository, são indicadas ao criar o serviço)
    private final List<Membro> membros;

    // Fechos mensais conhecidos (enquanto não há repository, são indicados ao criar o serviço)
    private final List<FechoMensal> fechos;

    private final MovimentoDao movimentoDao;
    private final AgregadoDaoImpl agregadoDao = new AgregadoDaoImpl();
    private final OrcamentoAnualDaoImpl orcamentoDao = new OrcamentoAnualDaoImpl();
    private final MembroDao membroDao;
    private final FechoMensalDao fechoDao;
    private final RubricaDao rubricaDao;
    private final DespesaDivididaDao despesaDivididaDao;
    private final List<DespesaDividida> partes;
    private final DespesaRecorrenteDaoImpl recorrenteDao = new DespesaRecorrenteDaoImpl();
    private final PeriodicidadeDaoImpl periodicidadeDao = new PeriodicidadeDaoImpl();

    // -- Construtores --

    /** Usa os registos guardados para validar e gravar movimentos. */
    public MovimentoService(AuthService authService) {
        this(authService, new MovimentoDaoImpl(), new MembroDaoImpl(), new FechoMensalDaoImpl(),
                new RubricaDaoImpl(), new DespesaDivididaDaoImpl());
    }

    public MovimentoService(AuthService authService, MovimentoDao movimentoDao, MembroDao membroDao,
                            FechoMensalDao fechoDao, RubricaDao rubricaDao, DespesaDivididaDao despesaDivididaDao) {
        this.authService = Objects.requireNonNull(authService, "Indica o serviço de autenticação.");
        this.movimentoDao = Objects.requireNonNull(movimentoDao, "Indica o DAO dos movimentos.");
        this.membroDao = Objects.requireNonNull(membroDao, "Indica o DAO dos membros.");
        this.fechoDao = Objects.requireNonNull(fechoDao, "Indica o DAO dos fechos.");
        this.rubricaDao = Objects.requireNonNull(rubricaDao, "Indica o DAO das rubricas.");
        this.membros = null;
        this.fechos = null;
        this.despesaDivididaDao = Objects.requireNonNull(despesaDivididaDao, "Indica o DAO das despesas divididas.");
        this.partes = null;
    }

    // Cria o serviço com a autenticação e as fontes de membros e de fechos mensais
    public MovimentoService(AuthService authService, List<Membro> membros, List<FechoMensal> fechos) {
        this(authService, membros, fechos, List.of());
    }

    /** As partes devem vir da mesma lista usada pelo serviço de divisão. */
    public MovimentoService(AuthService authService, List<Membro> membros, List<FechoMensal> fechos,
                            List<DespesaDividida> partes) {
        if (authService == null) {
            throw new IllegalArgumentException("Indica o serviço de autenticação.");
        }
        if (membros == null) {
            throw new IllegalArgumentException("Indica os membros.");
        }
        if (fechos == null) {
            throw new IllegalArgumentException("Indica os fechos mensais.");
        }
        this.authService = authService;
        this.membros = membros;
        this.fechos = fechos;
        this.movimentoDao = null;
        this.membroDao = null;
        this.fechoDao = null;
        this.rubricaDao = null;
        this.despesaDivididaDao = null;
        this.partes = Objects.requireNonNull(partes, "Indica as partes dos gastos divididos.");
    }

    // -- Métodos --

    // Valida as regras de negócio e cria um novo movimento do utilizador da sessão ativa
    public Movimento registarMovimento(
            Agregado agregado,
            Rubrica rubrica,
            BigDecimal valor,
            LocalDate dataDocumento,
            String descricao,
            String nomeComercial,
            boolean necessario) {

        return registarMovimento(agregado, rubrica, valor, dataDocumento, descricao, nomeComercial, necessario, null);
    }

    /** Regista o movimento de uma fatura, com o fornecedor opcional já guardado. */
    public Movimento registarMovimento(Agregado agregado, Rubrica rubrica, BigDecimal valor, LocalDate dataDocumento,
                                       String descricao, String nomeComercial, boolean necessario, Fornecedor fornecedor) {
        if (movimentoDao != null) {
            return registarMovimentoComFornecedor(agregado, rubrica, valor, dataDocumento, descricao,
                    nomeComercial, necessario, () -> fornecedor);
        }
        Membro membro = procurarMembroAutenticado(agregado);
        Movimento movimento = criarMovimento(agregado, membro, rubrica, valor, dataDocumento,
                descricao, nomeComercial, necessario);
        movimento.setFornecedor(fornecedor);
        return movimento;
    }

    /** Grava o movimento e calcula o aviso de execução no contexto da mesma transação (UC20). */
    public MovimentoComAlerta registarMovimentoComAlerta(Agregado agregado, Rubrica rubrica, BigDecimal valor,
            LocalDate dataDocumento, String descricao, String nomeComercial, boolean necessario, Fornecedor fornecedor) {
        exigirPersistencia();
        return DatabaseConnection.inTransaction(() -> {
            Movimento movimento = registarMovimento(agregado, rubrica, valor, dataDocumento,
                    descricao, nomeComercial, necessario, fornecedor);
            Long agregadoId = movimento.getAgregado().getId();
            Membro membro = procurarMembroAutenticado(movimento.getAgregado());
            List<ConfiguracaoAlertas> configuracoes = new ConfiguracaoAlertasDaoImpl().procurarPorMembro(membro.getId()).stream().toList();
            LinhaOrcamentoDaoImpl linhasDao = new LinhaOrcamentoDaoImpl();
            List<LinhaOrcamento> linhas = orcamentoDao.procurarPorAgregadoEAno(agregadoId, dataDocumento.getYear())
                    .map(orcamento -> linhasDao.listarPorOrcamento(orcamento.getId())).orElseGet(List::of);
            YearMonth mes = YearMonth.from(dataDocumento);
            List<Movimento> historico = new ConsultaMovimentoService(authService).consultar(agregadoId,
                    mes.atDay(1), mes.atEndOfMonth(), movimento.getRubrica(), null, null, null, null, null);
            AlertaService alertas = new AlertaService();
            MovimentoComAlerta resultado = new MovimentoComAlerta(movimento, alertas.avaliarMovimento(movimento, historico,
                    linhas, alertas.configuracaoDoMembro(membro, configuracoes)));
            if (resultado.alerta().isPresent()) {
                new com.gestaofinanceira.dao.AvisoDao().guardar(membro.getUtilizador().getId(),
                        movimento.getAgregado().getNome() + " · " + movimento.getRubrica().getNome()
                                + " · " + dataDocumento.format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))
                                + " · " + resultado.mensagem());
            }
            return resultado;
        });
    }

    public record MovimentoComAlerta(Movimento movimento, Optional<Alerta> alerta) {
        public String mensagem() {
            if (alerta.isEmpty()) return null;
            return switch (alerta.get().tipo()) {
                case AVISO -> "Foi atingido o limiar de aviso para esta categoria.";
                case EXCESSO -> "Foi atingido o limiar de excesso para esta categoria.";
                case SEM_ORCAMENTO -> "Esta categoria não tem orçamento para o mês.";
            };
        }
    }

    /** A preparação do fornecedor corre depois de validar o movimento e dentro da mesma transação. */
    public Movimento registarMovimentoComFornecedor(Agregado agregado, Rubrica rubrica, BigDecimal valor,
            LocalDate dataDocumento, String descricao, String nomeComercial, boolean necessario,
            java.util.function.Supplier<Fornecedor> prepararFornecedor) {
        exigirPersistencia();
        exigirSessaoParaMovimento();
        return DatabaseConnection.inTransaction(() -> {
            bloquearAgregado(agregado);
            Membro membro = procurarMembroAutenticado(agregado);
            Movimento movimento = criarMovimento(membro.getAgregado(), membro, procurarRubricaGuardada(rubrica),
                    valor, dataDocumento, descricao, nomeComercial, necessario);
            associarFornecedor(movimento, prepararFornecedor.get());
            return movimentoDao.inserir(movimento);
        });
    }

    private void associarFornecedor(Movimento movimento, Fornecedor fornecedor) {
        if (fornecedor == null) {
            movimento.setFornecedor(null);
            return;
        }
        if (fornecedor.getId() == null) {
            throw new IllegalArgumentException("Seleciona um fornecedor guardado.");
        }
        movimento.setFornecedor(fornecedorDao.procurarPorId(fornecedor.getId())
                .filter(Fornecedor::isAtivo)
                .orElseThrow(() -> new IllegalArgumentException("O fornecedor não existe ou está inativo.")));
    }

    /** Regista o movimento e as parcelas escolhidas no mesmo pedido. */
    public MovimentoDividido registarDespesaDividida(Agregado agregado, Rubrica rubrica, BigDecimal valor,
            LocalDate data, String descricao, String nomeComercial, boolean necessario, Fornecedor fornecedor,
            Map<Utilizador, BigDecimal> percentagens) {
        DespesaDivididaService divisoes = new DespesaDivididaService(authService);
        return registarEDividir(agregado, rubrica, valor, data, descricao, nomeComercial, necessario, fornecedor,
                movimento -> divisoes.dividirDespesa(movimento, percentagens));
    }

    /** Regista o movimento e divide o valor em partes iguais pelas pessoas escolhidas. */
    public MovimentoDividido registarDespesaDivididaPorIgual(Agregado agregado, Rubrica rubrica, BigDecimal valor,
            LocalDate data, String descricao, String nomeComercial, boolean necessario, Fornecedor fornecedor,
            List<Utilizador> participantes) {
        DespesaDivididaService divisoes = new DespesaDivididaService(authService);
        return registarEDividir(agregado, rubrica, valor, data, descricao, nomeComercial, necessario, fornecedor,
                movimento -> divisoes.dividirPorIgual(movimento, participantes));
    }

    private MovimentoDividido registarEDividir(Agregado agregado, Rubrica rubrica, BigDecimal valor,
            LocalDate data, String descricao, String nomeComercial, boolean necessario, Fornecedor fornecedor,
            Function<Movimento, List<DespesaDividida>> dividir) {
        exigirPersistencia();
        return DatabaseConnection.inTransaction(() -> {
            Movimento movimento = registarMovimento(agregado, rubrica, valor, data, descricao, nomeComercial, necessario, fornecedor);
            return new MovimentoDividido(movimento, dividir.apply(movimento));
        });
    }

    public record MovimentoDividido(Movimento movimento, List<DespesaDividida> parcelas) {
        public MovimentoDividido {
            parcelas = List.copyOf(parcelas);
        }
    }

    /** Guarda uma nova série e todas as ocorrências calculadas pelo serviço de recorrência. */
    public List<Movimento> registarSerie(Agregado agregado, Rubrica rubrica, BigDecimal valor, String descricao,
                                        String nomeComercial, boolean necessario, Long periodicidadeId,
                                        LocalDate inicio, LocalDate fim, LocalDate hoje,
                                        DespesaRecorrenteService recorrencias) {
        return registarSerie(agregado, rubrica, valor, descricao, nomeComercial, necessario, periodicidadeId,
                inicio, fim, hoje, recorrencias, null);
    }

    public List<Movimento> registarSerie(Agregado agregado, Rubrica rubrica, BigDecimal valor, String descricao,
                                        String nomeComercial, boolean necessario, Long periodicidadeId,
                                        LocalDate inicio, LocalDate fim, LocalDate hoje,
                                        DespesaRecorrenteService recorrencias, Fornecedor fornecedor) {
        exigirPersistencia();
        Objects.requireNonNull(recorrencias, "Indica como calcular as ocorrências da série.");
        return DatabaseConnection.inTransaction(() -> {
            bloquearAgregado(agregado);
            Membro membro = procurarMembroAutenticado(agregado);
            Agregado atual = membro.getAgregado();
            Rubrica atualRubrica = procurarRubricaGuardada(rubrica);
            Movimento modelo = criarMovimento(atual, membro, atualRubrica, valor, inicio, descricao,
                    nomeComercial, necessario);
            associarFornecedor(modelo, fornecedor);
            Periodicidade periodicidade = periodicidadeDao.procurarPorId(
                    Objects.requireNonNull(periodicidadeId, "Indica a periodicidade."))
                    .orElseThrow(() -> new IllegalArgumentException("A periodicidade não existe."));
            DespesaRecorrente serie = new DespesaRecorrente(periodicidade, inicio, fim);
            List<Movimento> novos = recorrencias.gerarMovimentos(modelo, serie, hoje, List.of());
            for (Movimento movimento : novos) {
                validarDados(atual, membro, atualRubrica, valor, movimento.getDataDocumento(), descricao);
            }
            recorrenteDao.inserir(serie);
            for (Movimento movimento : novos) {
                movimentoDao.inserir(movimento);
            }
            return novos;
        });
    }

    /** Altera esta ocorrência e as seguintes na mesma transação, respeitando fechos e divisões. */
    public List<Movimento> alterarEsteESeguintes(Movimento movimento, BigDecimal valor, String descricao) {
        exigirPersistencia();
        if (valor == null && descricao == null) {
            throw new IllegalArgumentException("Indica o valor ou a descrição.");
        }
        return DatabaseConnection.inTransaction(() -> {
            Movimento atual = procurarMovimentoGuardado(movimento);
            validarAlteravel(atual);
            DespesaRecorrente serie = exigirSerie(atual);
            List<Movimento> alterados = new ArrayList<>();
            for (Movimento ocorrencia : movimentoDao.listarPorAgregado(atual.getAgregado().getId())) {
                if (serie.equals(ocorrencia.getDespesaRecorrente())
                        && !ocorrencia.getDataDocumento().isBefore(atual.getDataDocumento())) {
                    Membro autor = procurarMembroAtivo(ocorrencia.getAgregado(), ocorrencia.getUtilizador());
                    Rubrica rubrica = ocorrencia.getRubrica();
                    BigDecimal novoValor = valor == null ? ocorrencia.getValor() : valor;
                    String novaDescricao = descricao == null ? ocorrencia.getDescricao() : descricao;
                    validarAlteravel(ocorrencia);
                    validarDados(ocorrencia.getAgregado(), autor, rubrica, novoValor,
                            ocorrencia.getDataDocumento(), novaDescricao);
                    validarValorDaDivisao(ocorrencia, novoValor);
                    ocorrencia.setValor(novoValor);
                    ocorrencia.setDescricao(novaDescricao);
                    alterados.add(ocorrencia);
                }
            }
            for (Movimento ocorrencia : alterados) {
                if (!movimentoDao.atualizar(ocorrencia)) {
                    throw new DaoException("Uma ocorrência da série deixou de existir.");
                }
            }
            return alterados;
        });
    }

    public List<Movimento> terminarSerie(Movimento movimento, LocalDate desde, DespesaRecorrenteService recorrencias) {
        exigirPersistencia();
        Objects.requireNonNull(recorrencias, "Indica o serviço de recorrência.");
        Objects.requireNonNull(desde, "Indica a data a partir da qual a série termina.");
        return DatabaseConnection.inTransaction(() -> {
            Movimento atual = procurarMovimentoGuardado(movimento);
            validarAlteravel(atual);
            DespesaRecorrente serie = exigirSerie(atual);
            List<Movimento> ocorrencias = movimentoDao.listarPorAgregado(atual.getAgregado().getId());
            for (Movimento ocorrencia : ocorrencias) {
                if (serie.equals(ocorrencia.getDespesaRecorrente())
                        && !ocorrencia.getDataDocumento().isBefore(desde)) {
                    validarAlteravel(ocorrencia);
                }
            }
            List<Movimento> eliminados = recorrencias.terminarSerie(serie, ocorrencias, desde);
            for (Movimento eliminado : eliminados) {
                if (!movimentoDao.eliminar(eliminado.getId())) {
                    throw new DaoException("Uma ocorrência da série deixou de existir.");
                }
            }
            if (!recorrenteDao.atualizar(serie)) {
                throw new DaoException("A série deixou de existir.");
            }
            return eliminados;
        });
    }

    private DespesaRecorrente exigirSerie(Movimento movimento) {
        if (movimento.getDespesaRecorrente() == null) {
            throw new IllegalArgumentException("O movimento não pertence a uma série.");
        }
        return movimento.getDespesaRecorrente();
    }

    private void exigirPersistencia() {
        if (movimentoDao == null) {
            throw new IllegalStateException("Usa o serviço de movimentos ligado ao MySQL.");
        }
    }

    private void bloquearAgregado(Agregado agregado) {
        if (agregado == null || agregado.getId() == null
                || agregadoDao.procurarParaAlterar(agregado.getId()).isEmpty()) {
            throw new IllegalArgumentException("Seleciona um agregado guardado.");
        }
    }

    private Movimento criarMovimento(Agregado agregado, Membro membro, Rubrica rubrica, BigDecimal valor,
                                    LocalDate dataDocumento, String descricao, String nomeComercial,
                                    boolean necessario) {
        validarDados(agregado, membro, rubrica, valor, dataDocumento, descricao);

        // Cria o movimento com a data de registo atual, ativo e visível
        return new Movimento(null, membro.getUtilizador(), agregado, rubrica,
                null, null, null, valor, dataDocumento, LocalDateTime.now(),
                descricao, nomeComercial, necessario, true, true);
    }

    // Valida as regras de negócio e altera os dados de um movimento existente
    public Movimento alterarMovimento(
            Movimento movimento,
            Rubrica rubrica,
            BigDecimal valor,
            LocalDate dataDocumento,
            String descricao,
            String nomeComercial,
            boolean necessario) {

        return alterarMovimento(movimento, rubrica, valor, dataDocumento, descricao, nomeComercial, necessario, null);
    }

    /** A edição normal mantém o fornecedor quando não é indicado um novo. */
    public Movimento alterarMovimento(Movimento movimento, Rubrica rubrica, BigDecimal valor,
            LocalDate dataDocumento, String descricao, String nomeComercial, boolean necessario,
            Fornecedor novoFornecedor) {
        return alterarMovimento(movimento, rubrica, valor, dataDocumento, descricao, nomeComercial,
                necessario, novoFornecedor, novoFornecedor != null);
    }

    /** Aplica o fornecedor confirmado para a nova fatura. Um valor nulo remove apenas a associação. */
    public Movimento alterarMovimentoComFatura(Movimento movimento, Rubrica rubrica, BigDecimal valor,
            LocalDate dataDocumento, String descricao, String nomeComercial, boolean necessario,
            Fornecedor novoFornecedor) {
        return alterarMovimento(movimento, rubrica, valor, dataDocumento, descricao, nomeComercial,
                necessario, novoFornecedor, true);
    }

    private Movimento alterarMovimento(Movimento movimento, Rubrica rubrica, BigDecimal valor,
            LocalDate dataDocumento, String descricao, String nomeComercial, boolean necessario,
            Fornecedor novoFornecedor, boolean substituirFornecedor) {
        if (substituirFornecedor) exigirPersistencia();
        if (movimentoDao != null) {
            return DatabaseConnection.inTransaction(() -> {
                Movimento atual = procurarMovimentoGuardado(movimento);
                Movimento candidato = prepararAlteracao(atual, procurarRubricaGuardada(rubrica), valor,
                        dataDocumento, descricao, nomeComercial, necessario);
                verificarVersaoLida(movimento, atual);
                if (substituirFornecedor) associarFornecedor(candidato, novoFornecedor);
                if (!movimentoDao.atualizar(candidato)) {
                    throw new DaoException("O movimento deixou de existir.");
                }
                return candidato;
            });
        }

        Movimento candidato = prepararAlteracao(movimento, rubrica, valor, dataDocumento,
                descricao, nomeComercial, necessario);
        movimento.setRubrica(candidato.getRubrica());
        movimento.setValor(candidato.getValor());
        movimento.setFechoMensal(candidato.getFechoMensal());
        movimento.setDataDocumento(candidato.getDataDocumento());
        movimento.setDescricao(candidato.getDescricao());
        movimento.setNomeComercial(candidato.getNomeComercial());
        movimento.setNecessario(candidato.isNecessario());
        return movimento;
    }

    private Movimento prepararAlteracao(Movimento movimento, Rubrica rubrica, BigDecimal valor,
                                       LocalDate dataDocumento, String descricao, String nomeComercial,
                                       boolean necessario) {
        validarAlteravel(movimento);
        Membro autor = procurarMembroAtivo(movimento.getAgregado(), movimento.getUtilizador());
        validarDados(movimento.getAgregado(), autor, rubrica, valor, dataDocumento, descricao);
        validarValorDaDivisao(movimento, valor);

        // Num movimento recorrente, a data tem de ficar dentro do período da série
        DespesaRecorrente serie = movimento.getDespesaRecorrente();
        if (serie != null && (dataDocumento.isBefore(serie.getDataInicio()) || dataDocumento.isAfter(serie.getDataFim()))) {
            throw new IllegalArgumentException("A data do documento tem de estar dentro do período do gasto recorrente.");
        }

        // Um fecho reaberto só pode continuar ligado se a data ficar no mesmo mês.
        FechoMensal fecho = movimento.getFechoMensal();
        if (!YearMonth.from(dataDocumento).equals(YearMonth.from(movimento.getDataDocumento()))) {
            fecho = null;
        }
        // Valida todos os campos novos numa cópia: se o modelo os rejeitar, o original não é alterado
        return new Movimento(movimento.getId(), movimento.getUtilizador(), movimento.getAgregado(), rubrica,
                movimento.getFornecedor(), serie, fecho, valor, dataDocumento,
                movimento.getDataRegisto(), descricao, nomeComercial, necessario,
                movimento.isVisivel(), movimento.isAtivo());
    }

    // Elimina logicamente um movimento: fica inativo, mas não é apagado
    public void eliminarMovimento(Movimento movimento) {
        if (movimentoDao != null) {
            DatabaseConnection.inTransaction(() -> {
                Movimento guardado = procurarMovimentoGuardado(movimento);
                validarAlteravel(guardado);
                verificarVersaoLida(movimento, guardado);
                if (!movimentoDao.eliminar(guardado.getId())) {
                    throw new DaoException("O movimento deixou de existir.");
                }
                return null;
            });
        } else {
            validarAlteravel(movimento);
        }
        movimento.setAtivo(false);
    }

    /** Lê e valida o movimento para uma edição ligada, como anexar um documento na mesma transação. */
    public Movimento procurarMovimentoEditavel(Movimento movimento) {
        exigirPersistencia();
        Movimento guardado = procurarMovimentoGuardado(movimento);
        validarAlteravel(guardado);
        return guardado;
    }

    // A linha já está bloqueada. Compara os campos editáveis com os que o formulário abriu.
    private void verificarVersaoLida(Movimento lido, Movimento atual) {
        if (!Objects.equals(lido.getRubrica().getId(), atual.getRubrica().getId())
                || !Objects.equals(lido.getFornecedor() == null ? null : lido.getFornecedor().getId(),
                                   atual.getFornecedor() == null ? null : atual.getFornecedor().getId())
                || lido.getValor().compareTo(atual.getValor()) != 0
                || !lido.getDataDocumento().equals(atual.getDataDocumento())
                || !lido.getDescricao().equals(atual.getDescricao())
                || !Objects.equals(lido.getNomeComercial(), atual.getNomeComercial())
                || !Objects.equals(lido.isNecessario(), atual.isNecessario())) {
            throw new IllegalStateException("O movimento foi alterado noutra sessão. Volta ao histórico e abre-o de novo.");
        }
    }

    private Movimento procurarMovimentoGuardado(Movimento movimento) {
        if (movimento == null || movimento.getId() == null || movimento.getAgregado() == null) {
            throw new IllegalArgumentException("Seleciona um movimento guardado.");
        }
        Long agregadoId = movimento.getAgregado().getId();
        bloquearAgregado(movimento.getAgregado());
        Movimento guardado = movimentoDao.procurarParaAlterar(movimento.getId())
                .orElseThrow(() -> new IllegalArgumentException("O movimento não existe."));
        if (!agregadoId.equals(guardado.getAgregado().getId())) {
            throw new IllegalArgumentException("O movimento não pertence a este agregado.");
        }
        return guardado;
    }

    private void validarValorDaDivisao(Movimento movimento, BigDecimal valor) {
        if (movimento.getValor().compareTo(valor) != 0 && estaDividido(movimento)) {
            throw new IllegalArgumentException("Não é possível alterar o valor de um gasto já dividido.");
        }
    }

    private boolean estaDividido(Movimento movimento) {
        if (despesaDivididaDao != null) {
            return despesaDivididaDao.existePorMovimento(movimento.getId());
        }
        for (DespesaDividida parte : partes) {
            if (movimento.equals(parte.getMovimento())) {
                return true;
            }
        }
        return false;
    }

    private Rubrica procurarRubricaGuardada(Rubrica rubrica) {
        if (rubrica == null || rubrica.getId() == null) {
            throw new IllegalArgumentException("Seleciona uma categoria guardada.");
        }
        return rubricaDao.procurarPorId(rubrica.getId())
                .orElseThrow(() -> new IllegalArgumentException("A categoria não existe."));
    }

    // Procura a participação ativa do utilizador da sessão no agregado indicado
    private void exigirSessaoParaMovimento() {
        if (authService.obterSessaoAtiva().isEmpty()) {
            throw new SecurityException("Inicia sessão para registar movimentos.");
        }
    }

    private Membro procurarMembroAutenticado(Agregado agregado) {
        Sessao sessao = authService.obterSessaoAtiva()
                .orElseThrow(() -> new IllegalArgumentException("É preciso iniciar sessão para gerir movimentos."));
        if (agregado == null) {
            throw new IllegalArgumentException("O agregado é obrigatório.");
        }

        Membro membro = procurarMembroAtivo(agregado, sessao.getUtilizador());
        if (membro == null) {
            throw new IllegalArgumentException("O utilizador autenticado não tem participação ativa neste agregado.");
        }
        return membro;
    }

    // Procura a participação ativa de um utilizador no agregado (null se não existir)
    private Membro procurarMembroAtivo(Agregado agregado, Utilizador utilizador) {
        if (membroDao != null) {
            if (agregado.getId() == null || utilizador.getId() == null) {
                return null;
            }
            Membro membro = membroDao.procurarAtivoPorUtilizadorEAgregado(utilizador.getId(), agregado.getId())
                    .orElse(null);
            if (membro != null && membro.getAgregado().isAtivo() && membro.getUtilizador().podeManterSessao()) {
                return membro;
            }
            return null;
        }
        for (Membro membro : membros) {
            if (utilizador.equals(membro.getUtilizador()) && agregado.equals(membro.getAgregado()) && membro.isAtivo()) {
                return membro;
            }
        }
        return null;
    }

    // Valida os dados comuns ao registo e à alteração (autor é a participação de quem criou o movimento, se ainda ativa)
    private void validarDados(
            Agregado agregado,
            Membro autor,
            Rubrica rubrica,
            BigDecimal valor,
            LocalDate dataDocumento,
            String descricao) {

        // O valor tem de ser positivo
        if (valor == null || valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("O valor do movimento tem de ser maior que zero.");
        }

        // A descrição é obrigatória
        if (descricao == null || descricao.isBlank()) {
            throw new IllegalArgumentException("A descrição do movimento é obrigatória.");
        }

        // A data do documento é obrigatória
        if (dataDocumento == null) {
            throw new IllegalArgumentException("A data do documento é obrigatória.");
        }

        // A rubrica tem de existir e estar ativa
        if (rubrica == null || !rubrica.isAtivo()) {
            throw new IllegalArgumentException("A categoria tem de existir e estar ativa.");
        }

        // Uma criança só pode registar despesas
        boolean eCrianca = autor != null && PapelAgregado.CRIANCA.equalsIgnoreCase(autor.getPapelAgregado().getDesignacao());
        boolean eDespesa = TipoRubrica.GASTO.equalsIgnoreCase(rubrica.getTipoRubrica().getDesignacao());
        if (eCrianca && !eDespesa) {
            throw new IllegalArgumentException("Uma criança só pode registar gastos.");
        }

        // Não se pode registar nem alterar para um mês fechado do agregado
        FechoMensal fecho = procurarFecho(agregado, dataDocumento);
        if (fecho != null && fecho.isBloqueado()) {
            throw new IllegalArgumentException("Não é possível registar ou alterar movimentos num mês fechado.");
        }
    }

    // Procura o fecho do agregado no ano e mês da data (null se esse mês nunca foi fechado)
    private FechoMensal procurarFecho(Agregado agregado, LocalDate data) {
        if (fechoDao != null) {
            if (orcamentoDao.procurarPorAgregadoEAno(agregado.getId(), data.getYear())
                    .filter(orcamento -> orcamento.isAtivo() && orcamento.isFechado()).isPresent()) {
                throw new IllegalArgumentException("Não é possível alterar movimentos num ano fechado.");
            }
            return fechoDao.procurarPorAgregadoAnoMes(agregado.getId(), data.getYear(), data.getMonthValue())
                    .orElse(null);
        }
        for (FechoMensal fecho : fechos) {
            if (agregado.equals(fecho.getAgregado()) && fecho.getAno() == data.getYear() && fecho.getMes() == data.getMonthValue()) {
                return fecho;
            }
        }
        return null;
    }

    /** A View usa a mesma regra para apresentar as ações disponíveis. */
    public static boolean autorOuGestor(Membro membro, Movimento movimento) {
        return membro.getUtilizador().equals(movimento.getUtilizador())
                || PapelAgregado.GESTOR.equalsIgnoreCase(membro.getPapelAgregado().getDesignacao());
    }

    // Valida que o movimento existe e que o utilizador da sessão o pode alterar ou eliminar
    private void validarAlteravel(Movimento movimento) {
        if (movimento == null || !movimento.isAtivo()) {
            throw new IllegalArgumentException("O movimento tem de existir e estar ativo.");
        }

        // Só o autor do movimento ou o Gestor do agregado o pode alterar ou eliminar
        Membro membro = procurarMembroAutenticado(movimento.getAgregado());
        if (!autorOuGestor(membro, movimento)) {
            throw new IllegalArgumentException("Só o autor do movimento ou o Gestor do agregado o pode alterar ou eliminar.");
        }

        // O mês de origem não pode estar fechado (pela referência do movimento ou pelo fecho do agregado)
        if (movimento.getFechoMensal() != null && movimento.getFechoMensal().isBloqueado()) {
            throw new IllegalArgumentException("O movimento pertence a um mês fechado e não pode ser alterado.");
        }
        FechoMensal fechoOrigem = procurarFecho(movimento.getAgregado(), movimento.getDataDocumento());
        if (fechoOrigem != null && fechoOrigem.isBloqueado()) {
            throw new IllegalArgumentException("O movimento pertence a um mês fechado e não pode ser alterado.");
        }
    }
}
