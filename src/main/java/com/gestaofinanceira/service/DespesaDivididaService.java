package com.gestaofinanceira.service;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.agregado.AgregadoDaoImpl;
import com.gestaofinanceira.dao.orcamento.OrcamentoAnualDaoImpl;
import com.gestaofinanceira.dao.fechomensal.FechoMensalDao;
import com.gestaofinanceira.dao.fechomensal.FechoMensalDaoImpl;
import com.gestaofinanceira.dao.membro.MembroDao;
import com.gestaofinanceira.dao.membro.MembroDaoImpl;
import com.gestaofinanceira.dao.movimentos.DespesaDivididaDaoImpl;
import com.gestaofinanceira.dao.movimentos.EstadoDespesaDivididaDao;
import com.gestaofinanceira.dao.movimentos.EstadoDespesaDivididaDaoImpl;
import com.gestaofinanceira.dao.movimentos.MovimentoDao;
import com.gestaofinanceira.dao.movimentos.MovimentoDaoImpl;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.agregado.PapelAgregado;
import com.gestaofinanceira.model.fechomensal.FechoMensal;
import com.gestaofinanceira.model.membro.Membro;
import com.gestaofinanceira.model.movimentos.DespesaDividida;
import com.gestaofinanceira.model.movimentos.EstadoDespesaDividida;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.rubrica.TipoRubrica;
import com.gestaofinanceira.model.utilizador.Utilizador;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

// Serviço responsável por dividir uma despesa entre membros e por registar a resposta de cada um
public class DespesaDivididaService {

    // -- Atributos --

    // Designações dos estados do catálogo usados por este serviço
    private static final String ESTADO_PENDENTE = "Pendente";
    private static final String ESTADO_APROVADA = "Aprovada";
    private static final String ESTADO_RECUSADA = "Recusada";
    private static final String ESTADO_REJEITADA_SQL = "Rejeitada";

    // Valor usado para converter percentagens e validar que somam 100
    private static final BigDecimal CEM = new BigDecimal("100");

    // Serviço de autenticação, de onde vem o utilizador da sessão ativa
    private final AuthService authService;

    // Participações conhecidas (enquanto não há repository, são indicadas ao criar o serviço)
    private final List<Membro> membros;

    // Fechos mensais conhecidos (enquanto não há repository, são indicados ao criar o serviço)
    private final List<FechoMensal> fechos;

    // Estados do catálogo estado_despesa_dividida
    private final List<EstadoDespesaDividida> estados;

    // Partes já criadas; as novas partes são acrescentadas aqui (enquanto não há repository)
    private final List<DespesaDividida> partes;

    private final MovimentoDao movimentoDao;
    private final AgregadoDaoImpl agregadoDao = new AgregadoDaoImpl();
    private final OrcamentoAnualDaoImpl orcamentoDao = new OrcamentoAnualDaoImpl();
    private final DespesaDivididaDaoImpl parteDao;
    private final MembroDao membroDao;
    private final FechoMensalDao fechoDao;
    private final EstadoDespesaDivididaDao estadoDao;

    // -- Construtores --

    /** Usa os registos guardados para validar e realizar a divisão. */
    public DespesaDivididaService(AuthService authService) {
        this.authService = Objects.requireNonNull(authService, "Indica o serviço de autenticação.");
        this.movimentoDao = new MovimentoDaoImpl();
        this.parteDao = new DespesaDivididaDaoImpl();
        this.membroDao = new MembroDaoImpl();
        this.fechoDao = new FechoMensalDaoImpl();
        this.estadoDao = new EstadoDespesaDivididaDaoImpl();
        this.membros = null;
        this.fechos = null;
        this.estados = null;
        this.partes = null;
    }

    // Cria o serviço com a autenticação e as fontes de dados
    public DespesaDivididaService(AuthService authService, List<Membro> membros, List<FechoMensal> fechos,
            List<EstadoDespesaDividida> estados, List<DespesaDividida> partes) {
        if (authService == null) {
            throw new IllegalArgumentException("Indica o serviço de autenticação.");
        }
        if (membros == null) {
            throw new IllegalArgumentException("Indica os membros.");
        }
        if (fechos == null) {
            throw new IllegalArgumentException("Indica os fechos mensais.");
        }
        if (estados == null) {
            throw new IllegalArgumentException("Indica os estados da despesa dividida.");
        }
        if (partes == null) {
            throw new IllegalArgumentException("Indica as partes das despesas divididas.");
        }
        this.authService = authService;
        this.membros = membros;
        this.fechos = fechos;
        this.estados = estados;
        this.partes = partes;
        this.movimentoDao = null;
        this.parteDao = null;
        this.membroDao = null;
        this.fechoDao = null;
        this.estadoDao = null;
    }

    // -- Métodos --

    // Divide um movimento pelos membros indicados (utilizador -> percentagem); cada parte fica Pendente
    public List<DespesaDividida> dividirDespesa(Movimento movimento, Map<Utilizador, BigDecimal> percentagens) {
        return dividirDespesa(movimento, percentagens, false);
    }

    /** Divide automaticamente entre as pessoas selecionadas, pela ordem recebida. */
    public List<DespesaDividida> dividirPorIgual(Movimento movimento, List<Utilizador> utilizadores) {
        if (utilizadores == null || utilizadores.isEmpty() || utilizadores.size() > 10_000) {
            throw new IllegalArgumentException("Indica um grupo válido de pessoas para dividir a despesa.");
        }
        Map<Utilizador, BigDecimal> percentagens = new LinkedHashMap<>();
        int quantidade = utilizadores.size();
        int pontosPorPessoa = 10_000 / quantidade;
        int pontosEmFalta = 10_000 % quantidade;
        for (Utilizador utilizador : utilizadores) {
            if (utilizador == null || percentagens.containsKey(utilizador)) {
                throw new IllegalArgumentException("Escolhe pessoas diferentes para dividir a despesa.");
            }
            int pontos = pontosPorPessoa;
            if (pontosEmFalta > 0) {
                pontos++;
                pontosEmFalta--;
            }
            percentagens.put(utilizador, BigDecimal.valueOf(pontos, 2));
        }
        return dividirDespesa(movimento, percentagens, true);
    }

    private List<DespesaDividida> dividirDespesa(Movimento movimento, Map<Utilizador, BigDecimal> percentagens,
                                                 boolean porIgual) {
        Utilizador autenticado = obterUtilizadorAutenticado();
        if (parteDao != null) {
            return DatabaseConnection.inTransaction(() ->
                    dividirDespesa(procurarMovimentoGuardado(movimento), percentagens, autenticado, porIgual));
        }
        return dividirDespesa(movimento, percentagens, autenticado, porIgual);
    }

    private List<DespesaDividida> dividirDespesa(Movimento movimento, Map<Utilizador, BigDecimal> percentagens,
                                                 Utilizador autenticado, boolean porIgual) {
        // O movimento tem de existir e estar ativo
        if (movimento == null || !movimento.isAtivo()) {
            throw new IllegalArgumentException("O movimento tem de existir e estar ativo.");
        }

        // Só o autor do movimento o pode dividir, com participação ativa no agregado
        Membro autor = procurarMembroAtivo(movimento.getAgregado(), autenticado);
        if (autor == null || (membroDao != null && !autor.getUtilizador().podeManterSessao())) {
            throw new IllegalArgumentException("O utilizador autenticado não tem participação ativa neste agregado.");
        }
        if (!autenticado.equals(movimento.getUtilizador())) {
            throw new IllegalArgumentException("Só o autor do movimento o pode dividir.");
        }

        // Só os adultos podem dividir despesas (RN-16)
        if (PapelAgregado.CRIANCA.equalsIgnoreCase(autor.getPapelAgregado().getDesignacao())) {
            throw new IllegalArgumentException("Só os adultos podem dividir despesas.");
        }

        // Só se dividem despesas
        if (!TipoRubrica.GASTO.equalsIgnoreCase(movimento.getRubrica().getTipoRubrica().getDesignacao())) {
            throw new IllegalArgumentException("Só é possível dividir movimentos do tipo Despesa.");
        }

        validarMesAberto(movimento);

        // Um movimento só pode ser dividido uma vez
        boolean jaDividido = parteDao == null ? !procurarPartes(movimento).isEmpty()
                : parteDao.existePorMovimento(movimento.getId());
        if (jaDividido) {
            throw new IllegalArgumentException("Este movimento já está dividido.");
        }

        validarPercentagens(percentagens);
        for (Utilizador participante : percentagens.keySet()) {
            if (participante == null || procurarMembroAtivo(movimento.getAgregado(), participante) == null) {
                throw new IllegalArgumentException("Todos os utilizadores da divisão têm de ter participação ativa no agregado.");
            }
        }

        // Cria todas as partes primeiro; só no fim são guardadas (se uma falhar, nenhuma fica)
        EstadoDespesaDividida pendente = procurarEstado(ESTADO_PENDENTE);
        List<BigDecimal> valores;
        if (porIgual) {
            valores = calcularValoresIguais(movimento.getValor(), percentagens.size());
        } else {
            valores = calcularValores(movimento.getValor(), new ArrayList<>(percentagens.values()));
        }
        List<DespesaDividida> novas = new ArrayList<>();
        int posicao = 0;
        for (Map.Entry<Utilizador, BigDecimal> entrada : percentagens.entrySet()) {
            novas.add(new DespesaDividida(movimento, entrada.getKey(), pendente, entrada.getValue(), valores.get(posicao)));
            posicao++;
        }

        if (parteDao == null) {
            partes.addAll(novas);
        } else {
            for (DespesaDividida parte : novas) {
                parteDao.inserir(parte);
            }
        }
        return novas;
    }

    /** Lista as parcelas visíveis ainda por responder do próprio membro no agregado escolhido. */
    public List<ParcelaPendente> listarParcelasPendentes(Long agregadoId) {
        if (parteDao == null) {
            throw new IllegalStateException("Usa o serviço de divisão ligado ao MySQL.");
        }
        Objects.requireNonNull(agregadoId, "Indica o agregado.");
        Utilizador conta = obterUtilizadorAutenticado();
        if (conta.getId() == null) {
            throw new SecurityException("É necessária uma conta guardada.");
        }
        return DatabaseConnection.inTransaction(() -> {
            Membro membro = membroDao.procurarAtivoPorUtilizadorEAgregado(conta.getId(), agregadoId)
                    .orElseThrow(() -> new SecurityException("É necessária uma participação ativa no agregado."));
            List<DespesaDividida> pendentes = parteDao.listarPendentes(conta.getId(), agregadoId, ESTADO_PENDENTE);
            var consulta = new ConsultaMovimentoService(authService);
            Set<Long> visiveis = consulta.consultar(membro, membroDao.listarPorAgregado(agregadoId),
                            pendentes.stream().map(DespesaDividida::getMovimento).toList(),
                            null, null, null, null, null, null, null, null)
                    .stream().map(Movimento::getId).collect(Collectors.toSet());
            return pendentes.stream().filter(parcela -> visiveis.contains(parcela.getMovimento().getId()))
                    .map(parcela -> new ParcelaPendente(parcela.getMovimento().getId(),
                            parcela.getMovimento().getDescricao(), parcela.getMovimento().getDataDocumento(),
                            parcela.getPercentagem(), parcela.getValor(),
                            !conta.equals(parcela.getMovimento().getUtilizador()))).toList();
        });
    }

    public record ParcelaPendente(Long movimentoId, String descricao, LocalDate dataDocumento,
                                  BigDecimal percentagem, BigDecimal valor, boolean podeRecusar) {
    }

    /** A recusa de outra pessoa pode ter alterado a parcela mostrada ao autor. */
    public DespesaDividida responderParcela(Long agregadoId, ParcelaPendente apresentada, boolean aceitar) {
        if (parteDao == null) {
            throw new IllegalStateException("Usa o serviço de divisão ligado ao MySQL.");
        }
        var conta = obterUtilizadorAutenticado();
        return DatabaseConnection.inTransaction(() -> {
            var movimento = procurarMovimentoGuardado(agregadoId, apresentada.movimentoId());
            return responder(movimento, aceitar, conta, apresentada);
        });
    }

    // Regista a resposta do utilizador autenticado à sua parte do movimento (aceitar ou recusar)
    public DespesaDividida responder(Movimento movimento, boolean aceitar) {
        Utilizador autenticado = obterUtilizadorAutenticado();
        if (parteDao != null) {
            return DatabaseConnection.inTransaction(() ->
                    responder(procurarMovimentoGuardado(movimento), aceitar, autenticado, null));
        }
        return responder(movimento, aceitar, autenticado, null);
    }

    private DespesaDividida responder(Movimento movimento, boolean aceitar, Utilizador autenticado,
                                       ParcelaPendente apresentada) {
        // O movimento tem de existir e estar ativo
        if (movimento == null || !movimento.isAtivo()) {
            throw new IllegalArgumentException("O movimento tem de existir e estar ativo.");
        }

        // Cada membro só responde à sua própria parte, com participação ativa
        Membro membro = procurarMembroAtivo(movimento.getAgregado(), autenticado);
        if (membro == null || (membroDao != null && !membro.getUtilizador().podeManterSessao())) {
            throw new IllegalArgumentException("O utilizador autenticado não tem participação ativa neste agregado.");
        }
        if (membroDao != null) {
            ConsultaMovimentoService.validarAcesso(membro, movimento,
                    membroDao.listarPorAgregado(movimento.getAgregado().getId()));
        }
        DespesaDividida parte = procurarParte(movimento, autenticado);
        if (parte == null) {
            throw new IllegalArgumentException("O utilizador autenticado não tem nenhuma parte neste movimento.");
        }

        if (apresentada != null && (parte.getValor().compareTo(apresentada.valor()) != 0
                || parte.getPercentagem().compareTo(apresentada.percentagem()) != 0)) {
            throw new IllegalStateException("A parcela mudou. Atualiza a lista e confirma o novo valor.");
        }

        // Só se responde uma vez, enquanto a parte está Pendente
        if (!ESTADO_PENDENTE.equalsIgnoreCase(parte.getEstadoDespesaDividida().getDesignacao())) {
            throw new IllegalArgumentException("Esta parte já foi respondida.");
        }

        validarMesAberto(movimento);

        // O novo estado é procurado antes de alterar a parte
        EstadoDespesaDividida novoEstado = procurarEstado(aceitar ? ESTADO_APROVADA : ESTADO_RECUSADA);
        if (!aceitar) {
            passarParaAutor(movimento, parte);
        }
        parte.setEstadoDespesaDividida(novoEstado);
        if (parteDao != null) {
            atualizarParte(parte);
        }
        return parte;
    }

    // Na recusa, o valor da parte continua imputado ao autor do movimento (RN-17)
    private void passarParaAutor(Movimento movimento, DespesaDividida recusada) {
        Utilizador autor = movimento.getUtilizador();
        if (autor.equals(recusada.getUtilizador())) {
            throw new IllegalArgumentException("O autor do movimento não pode recusar a sua própria parte.");
        }

        // Soma a parte recusada à parte do autor (se o autor ainda não tiver parte, ela é criada Aprovada)
        DespesaDividida parteDoAutor = procurarParte(movimento, autor);
        BigDecimal percentagem = recusada.getPercentagem();
        BigDecimal valor = recusada.getValor();
        EstadoDespesaDividida estado = procurarEstado(ESTADO_APROVADA);
        if (parteDoAutor != null) {
            percentagem = percentagem.add(parteDoAutor.getPercentagem());
            valor = valor.add(parteDoAutor.getValor());
            estado = parteDoAutor.getEstadoDespesaDividida();
        }

        // Valida os novos valores numa cópia antes de alterar
        DespesaDividida acumulada = new DespesaDividida(movimento, autor, estado, percentagem, valor);

        if (parteDoAutor == null) {
            if (parteDao == null) {
                partes.add(acumulada);
            } else {
                parteDao.inserir(acumulada);
            }
        } else {
            parteDoAutor.setPercentagem(percentagem);
            parteDoAutor.setValor(valor);
            if (parteDao != null) {
                atualizarParte(parteDoAutor);
            }
        }
    }

    private void atualizarParte(DespesaDividida parte) {
        if (!parteDao.atualizar(parte)) {
            throw new DaoException("A parcela da despesa deixou de existir.");
        }
    }

    private Movimento procurarMovimentoGuardado(Movimento movimento) {
        if (movimento == null || movimento.getId() == null || movimento.getAgregado() == null) {
            throw new IllegalArgumentException("Seleciona um movimento guardado.");
        }
        return procurarMovimentoGuardado(movimento.getAgregado().getId(), movimento.getId());
    }

    private Movimento procurarMovimentoGuardado(Long agregadoId, Long movimentoId) {
        if (agregadoId == null || agregadoDao.procurarParaAlterar(agregadoId).isEmpty()) {
            throw new IllegalArgumentException("O agregado não existe.");
        }
        Movimento guardado = movimentoDao.procurarParaAlterar(movimentoId)
                .orElseThrow(() -> new IllegalArgumentException("O movimento não existe."));
        if (!agregadoId.equals(guardado.getAgregado().getId())) {
            throw new IllegalArgumentException("O movimento não pertence a este agregado.");
        }
        return guardado;
    }

    /** Reparte os cêntimos diretamente, porque arredondar a percentagem não deve alterar o valor da parcela. */
    private List<BigDecimal> calcularValoresIguais(BigDecimal total, int quantidade) {
        long centimos = total.movePointRight(2).longValueExact();
        long base = centimos / quantidade;
        long resto = centimos % quantidade;
        if (base == 0) {
            throw new IllegalArgumentException("O valor do movimento é demasiado pequeno para esta divisão.");
        }
        List<BigDecimal> valores = new ArrayList<>();
        for (int i = 0; i < quantidade; i++) {
            long valor = base;
            if (i < resto) {
                valor++;
            }
            valores.add(BigDecimal.valueOf(valor, 2));
        }
        return valores;
    }

    // Calcula o valor de cada parte (pela ordem das percentagens); os valores somam sempre o total
    private List<BigDecimal> calcularValores(BigDecimal total, List<BigDecimal> percentagens) {
        BigDecimal centimo = new BigDecimal("0.01");
        BigDecimal totalComDuasCasas = total.setScale(2);
        List<BigDecimal> valores = new ArrayList<>();
        List<BigDecimal> restos = new ArrayList<>();
        BigDecimal soma = BigDecimal.ZERO;

        // Cada parte começa com o valor arredondado para baixo; guarda-se o resto de cada uma
        for (BigDecimal percentagem : percentagens) {
            BigDecimal exato = totalComDuasCasas.multiply(percentagem).divide(CEM);
            BigDecimal base = exato.setScale(2, RoundingMode.DOWN);
            valores.add(base);
            restos.add(exato.subtract(base));
            soma = soma.add(base);
        }

        // Os cêntimos que faltam vão, um a um, para a parte com maior resto (em empate, a primeira)
        int centimosEmFalta = totalComDuasCasas.subtract(soma).movePointRight(2).intValue();
        for (int i = 0; i < centimosEmFalta; i++) {
            int indice = indiceDoMaior(restos);
            valores.set(indice, valores.get(indice).add(centimo));
            restos.set(indice, BigDecimal.valueOf(-1));
        }

        // Nenhuma parte pode ficar a zero: se acontecer, tira-se um cêntimo à maior parte
        for (int i = 0; i < valores.size(); i++) {
            if (valores.get(i).signum() == 0) {
                int maior = indiceDoMaior(valores);
                if (valores.get(maior).compareTo(centimo) <= 0) {
                    throw new IllegalArgumentException("O valor do movimento é demasiado pequeno para esta divisão.");
                }
                valores.set(maior, valores.get(maior).subtract(centimo));
                valores.set(i, centimo);
            }
        }
        return valores;
    }

    // Devolve a posição do maior valor da lista (a primeira, em caso de empate)
    private int indiceDoMaior(List<BigDecimal> lista) {
        int indice = 0;
        for (int i = 1; i < lista.size(); i++) {
            if (lista.get(i).compareTo(lista.get(indice)) > 0) {
                indice = i;
            }
        }
        return indice;
    }

    // Devolve o utilizador da sessão ativa (erro se não houver sessão)
    private Utilizador obterUtilizadorAutenticado() {
        Sessao sessao = authService.obterSessaoAtiva()
                .orElseThrow(() -> new IllegalArgumentException("É preciso iniciar sessão para dividir despesas."));
        return sessao.getUtilizador();
    }

    // Valida as percentagens: membros ativos do agregado, cada uma entre 0 e 100, e soma igual a 100
    /** Validação numérica comum ao formulário e à gravação. */
    public static void validarPercentagens(Map<Utilizador, BigDecimal> percentagens) {
        if (percentagens == null || percentagens.isEmpty()) {
            throw new IllegalArgumentException("Indica os membros e as percentagens da divisão.");
        }

        BigDecimal soma = BigDecimal.ZERO;
        for (BigDecimal percentagem : percentagens.values()) {
            if (percentagem == null || percentagem.compareTo(BigDecimal.ZERO) <= 0 || percentagem.compareTo(CEM) > 0) {
                throw new IllegalArgumentException("Cada percentagem tem de ser maior que 0 e no máximo 100.");
            }
            if (percentagem.stripTrailingZeros().scale() > 2) {
                throw new IllegalArgumentException("Cada percentagem pode ter no máximo 2 casas decimais.");
            }
            soma = soma.add(percentagem);
        }

        if (soma.compareTo(CEM) != 0) {
            throw new IllegalArgumentException("As percentagens têm de somar 100.");
        }
    }

    // Valida que o mês do movimento não está fechado (pela referência do movimento ou pelo fecho do agregado)
    private void validarMesAberto(Movimento movimento) {
        FechoMensal fechoDoMovimento = movimento.getFechoMensal();
        FechoMensal fechoDoMes = procurarFecho(movimento.getAgregado(), movimento.getDataDocumento());
        boolean bloqueado = (fechoDoMovimento != null && fechoDoMovimento.isBloqueado())
                || (fechoDoMes != null && fechoDoMes.isBloqueado());
        if (bloqueado) {
            throw new IllegalArgumentException("O movimento pertence a um mês fechado.");
        }
    }

    // Procura a participação ativa do utilizador no agregado (null se não existir)
    private Membro procurarMembroAtivo(Agregado agregado, Utilizador utilizador) {
        if (membroDao != null) {
            if (agregado.getId() == null || utilizador.getId() == null) {
                return null;
            }
            Membro membro = membroDao.procurarAtivoPorUtilizadorEAgregado(utilizador.getId(), agregado.getId())
                    .orElse(null);
            if (membro != null && membro.getAgregado().isAtivo() && membro.getUtilizador().isAtivo()) {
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

    // Procura o fecho do agregado no ano e mês da data (null se esse mês nunca foi fechado)
    private FechoMensal procurarFecho(Agregado agregado, LocalDate data) {
        if (fechoDao != null) {
            if (orcamentoDao.procurarPorAgregadoEAno(agregado.getId(), data.getYear())
                    .filter(orcamento -> orcamento.isAtivo() && orcamento.isFechado()).isPresent()) {
                throw new IllegalArgumentException("Não é possível alterar despesas num ano fechado.");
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

    // Procura o estado do catálogo pela designação (erro se não existir)
    private EstadoDespesaDividida procurarEstado(String designacao) {
        if (estadoDao != null) {
            String nomeSql = ESTADO_RECUSADA.equals(designacao) ? ESTADO_REJEITADA_SQL : designacao;
            return estadoDao.procurarPorDesignacao(nomeSql)
                    .orElseThrow(() -> new DaoException("O estado '" + nomeSql + "' não existe no catálogo."));
        }
        for (EstadoDespesaDividida estado : estados) {
            if (designacao.equalsIgnoreCase(estado.getDesignacao())) {
                return estado;
            }
        }
        throw new IllegalArgumentException("O estado '" + designacao + "' não existe no catálogo.");
    }

    // Procura todas as partes de um movimento
    private List<DespesaDividida> procurarPartes(Movimento movimento) {
        if (parteDao != null) {
            return parteDao.listarPorMovimento(movimento.getId());
        }
        List<DespesaDividida> encontradas = new ArrayList<>();
        for (DespesaDividida parte : partes) {
            if (movimento.equals(parte.getMovimento())) {
                encontradas.add(parte);
            }
        }
        return encontradas;
    }

    // Procura a parte de um utilizador num movimento (null se não existir)
    private DespesaDividida procurarParte(Movimento movimento, Utilizador utilizador) {
        for (DespesaDividida parte : procurarPartes(movimento)) {
            if (utilizador.equals(parte.getUtilizador())) {
                return parte;
            }
        }
        return null;
    }
}