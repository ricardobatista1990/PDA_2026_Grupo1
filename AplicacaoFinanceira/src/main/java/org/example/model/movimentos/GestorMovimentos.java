package org.example.model.movimentos;

import java.util.ArrayList;

/**
 * GESTOR DOS MOVIMENTOS — guarda e gere os objetos do diagrama PK3/PK4.
 *
 * Para que serve: os diagramas têm criar(), consultar(), editar() e eliminar() em todas as classes.
 * Em vez de pôr isso dentro de cada classe, juntamos tudo aqui, numa só classe por pacote.
 * As classes (Movimento, DespesaRecorrente, Fornecedor, ...) ficam só com os dados e as contas.
 *
 * Por agora os objetos ficam em listas (ArrayList), na memória do programa.
 * Quando entrar o MySQL, troca-se o que está dentro destes métodos por SQL
 * e o resto do programa continua a chamar os mesmos métodos.
 *
 * O código de cada classe é repetido de propósito: é sempre o mesmo padrão
 * (criar, consultar, listar, editar, eliminar), para ser fácil de ler e de copiar.
 *
 * @author Ricardo Batista
 */
public class GestorMovimentos {

    // ---------- listas onde ficam guardados os objetos (enquanto não há base de dados) ----------
    private ArrayList<Movimento> movimentos = new ArrayList<>();
    private ArrayList<DespesaRecorrente> despesasRecorrentes = new ArrayList<>();
    private ArrayList<Fornecedor> fornecedores = new ArrayList<>();
    private ArrayList<Justificacao> justificacoes = new ArrayList<>();
    private ArrayList<DocumentoPdf> documentosPdf = new ArrayList<>();
    private ArrayList<DespesaDividida> despesasDivididas = new ArrayList<>();
    private ArrayList<Periodicidade> periodicidades = new ArrayList<>();
    private ArrayList<MotivoJustificacao> motivosJustificacao = new ArrayList<>();
    private ArrayList<EstadoDespesaDividida> estadosDespesaDividida = new ArrayList<>();

    // ---------- próximo número de id a dar a cada classe (como o AUTO_INCREMENT do MySQL) ----------
    private int proximoIdMovimento = 1;
    private int proximoIdDespesaRecorrente = 1;
    private int proximoIdFornecedor = 1;
    private int proximoIdJustificacao = 1;
    private int proximoIdDocumentoPdf = 1;
    private int proximoIdDespesaDividida = 1;
    private int proximoIdPeriodicidade = 1;
    private int proximoIdMotivoJustificacao = 1;
    private int proximoIdEstadoDespesaDividida = 1;

    // ======================= Movimento =======================

    /** Criar: dá um id novo ao Movimento e guarda-o na lista. */
    public void criarMovimento(Movimento movimento) {
        movimento.setId(proximoIdMovimento);
        proximoIdMovimento = proximoIdMovimento + 1;
        movimento.setAtivo(true);
        movimentos.add(movimento);
    }

    /** Consultar: procura pelo id. Devolve null se não existir. */
    public Movimento consultarMovimento(int id) {
        for (Movimento movimento : movimentos) {
            if (movimento.getId() == id) {
                return movimento;
            }
        }
        return null;
    }

    /** Listar: devolve só os que não estão eliminados (ativo = true). */
    public ArrayList<Movimento> listarMovimentos() {
        ArrayList<Movimento> resultado = new ArrayList<>();
        for (Movimento movimento : movimentos) {
            if (movimento.isAtivo()) {
                resultado.add(movimento);
            }
        }
        return resultado;
    }

    /** Editar: troca o que estava guardado com o mesmo id. Devolve false se não existir. */
    public boolean editarMovimento(Movimento novo) {
        for (int i = 0; i < movimentos.size(); i++) {
            if (movimentos.get(i).getId() == novo.getId()) {
                movimentos.set(i, novo);
                return true;
            }
        }
        return false;
    }

    /** Eliminar: NÃO apaga, só mete ativo = false (eliminação lógica). */
    public boolean eliminarMovimento(int id) {
        Movimento movimento = consultarMovimento(id);
        if (movimento == null) {
            return false;
        }
        movimento.setAtivo(false);
        return true;
    }

    // ======================= DespesaRecorrente =======================

    /** Criar: dá um id novo ao DespesaRecorrente e guarda-a na lista. */
    public void criarDespesaRecorrente(DespesaRecorrente despesa) {
        despesa.setId(proximoIdDespesaRecorrente);
        proximoIdDespesaRecorrente = proximoIdDespesaRecorrente + 1;
        despesasRecorrentes.add(despesa);
    }

    /** Consultar: procura pelo id. Devolve null se não existir. */
    public DespesaRecorrente consultarDespesaRecorrente(int id) {
        for (DespesaRecorrente despesa : despesasRecorrentes) {
            if (despesa.getId() == id) {
                return despesa;
            }
        }
        return null;
    }

    /** Listar: devolve todos. */
    public ArrayList<DespesaRecorrente> listarDespesasRecorrentes() {
        return despesasRecorrentes;
    }

    /** Editar: troca o que estava guardado com o mesmo id. Devolve false se não existir. */
    public boolean editarDespesaRecorrente(DespesaRecorrente novo) {
        for (int i = 0; i < despesasRecorrentes.size(); i++) {
            if (despesasRecorrentes.get(i).getId() == novo.getId()) {
                despesasRecorrentes.set(i, novo);
                return true;
            }
        }
        return false;
    }

    /** Eliminar: retira da lista (esta classe não tem o atributo ativo). */
    public boolean eliminarDespesaRecorrente(int id) {
        DespesaRecorrente despesa = consultarDespesaRecorrente(id);
        if (despesa == null) {
            return false;
        }
        despesasRecorrentes.remove(despesa);
        return true;
    }

    // ======================= Fornecedor =======================

    /** Criar: dá um id novo ao Fornecedor e guarda-o na lista. */
    public void criarFornecedor(Fornecedor fornecedor) {
        fornecedor.setId(proximoIdFornecedor);
        proximoIdFornecedor = proximoIdFornecedor + 1;
        fornecedores.add(fornecedor);
    }

    /** Consultar: procura pelo id. Devolve null se não existir. */
    public Fornecedor consultarFornecedor(int id) {
        for (Fornecedor fornecedor : fornecedores) {
            if (fornecedor.getId() == id) {
                return fornecedor;
            }
        }
        return null;
    }

    /** Listar: devolve todos. */
    public ArrayList<Fornecedor> listarFornecedores() {
        return fornecedores;
    }

    /** Editar: troca o que estava guardado com o mesmo id. Devolve false se não existir. */
    public boolean editarFornecedor(Fornecedor novo) {
        for (int i = 0; i < fornecedores.size(); i++) {
            if (fornecedores.get(i).getId() == novo.getId()) {
                fornecedores.set(i, novo);
                return true;
            }
        }
        return false;
    }

    /** Eliminar: retira da lista (esta classe não tem o atributo ativo). */
    public boolean eliminarFornecedor(int id) {
        Fornecedor fornecedor = consultarFornecedor(id);
        if (fornecedor == null) {
            return false;
        }
        fornecedores.remove(fornecedor);
        return true;
    }

    // ======================= Justificacao =======================

    /** Criar: dá um id novo ao Justificacao e guarda-a na lista. */
    public void criarJustificacao(Justificacao justificacao) {
        justificacao.setId(proximoIdJustificacao);
        proximoIdJustificacao = proximoIdJustificacao + 1;
        justificacoes.add(justificacao);
    }

    /** Consultar: procura pelo id. Devolve null se não existir. */
    public Justificacao consultarJustificacao(int id) {
        for (Justificacao justificacao : justificacoes) {
            if (justificacao.getId() == id) {
                return justificacao;
            }
        }
        return null;
    }

    /** Listar: devolve todos. */
    public ArrayList<Justificacao> listarJustificacoes() {
        return justificacoes;
    }

    /** Editar: troca o que estava guardado com o mesmo id. Devolve false se não existir. */
    public boolean editarJustificacao(Justificacao novo) {
        for (int i = 0; i < justificacoes.size(); i++) {
            if (justificacoes.get(i).getId() == novo.getId()) {
                justificacoes.set(i, novo);
                return true;
            }
        }
        return false;
    }

    /** Eliminar: retira da lista (esta classe não tem o atributo ativo). */
    public boolean eliminarJustificacao(int id) {
        Justificacao justificacao = consultarJustificacao(id);
        if (justificacao == null) {
            return false;
        }
        justificacoes.remove(justificacao);
        return true;
    }

    // ======================= DocumentoPdf =======================

    /** Criar: dá um id novo ao DocumentoPdf e guarda-o na lista. */
    public void criarDocumentoPdf(DocumentoPdf documento) {
        documento.setId(proximoIdDocumentoPdf);
        proximoIdDocumentoPdf = proximoIdDocumentoPdf + 1;
        documentosPdf.add(documento);
    }

    /** Consultar: procura pelo id. Devolve null se não existir. */
    public DocumentoPdf consultarDocumentoPdf(int id) {
        for (DocumentoPdf documento : documentosPdf) {
            if (documento.getId() == id) {
                return documento;
            }
        }
        return null;
    }

    /** Listar: devolve todos. */
    public ArrayList<DocumentoPdf> listarDocumentosPdf() {
        return documentosPdf;
    }

    /** Editar: troca o que estava guardado com o mesmo id. Devolve false se não existir. */
    public boolean editarDocumentoPdf(DocumentoPdf novo) {
        for (int i = 0; i < documentosPdf.size(); i++) {
            if (documentosPdf.get(i).getId() == novo.getId()) {
                documentosPdf.set(i, novo);
                return true;
            }
        }
        return false;
    }

    /** Eliminar: retira da lista (esta classe não tem o atributo ativo). */
    public boolean eliminarDocumentoPdf(int id) {
        DocumentoPdf documento = consultarDocumentoPdf(id);
        if (documento == null) {
            return false;
        }
        documentosPdf.remove(documento);
        return true;
    }

    // ======================= DespesaDividida =======================

    /** Criar: dá um id novo ao DespesaDividida e guarda-a na lista. */
    public void criarDespesaDividida(DespesaDividida parte) {
        parte.setId(proximoIdDespesaDividida);
        proximoIdDespesaDividida = proximoIdDespesaDividida + 1;
        despesasDivididas.add(parte);
    }

    /** Consultar: procura pelo id. Devolve null se não existir. */
    public DespesaDividida consultarDespesaDividida(int id) {
        for (DespesaDividida parte : despesasDivididas) {
            if (parte.getId() == id) {
                return parte;
            }
        }
        return null;
    }

    /** Listar: devolve todos. */
    public ArrayList<DespesaDividida> listarDespesasDivididas() {
        return despesasDivididas;
    }

    /** Editar: troca o que estava guardado com o mesmo id. Devolve false se não existir. */
    public boolean editarDespesaDividida(DespesaDividida novo) {
        for (int i = 0; i < despesasDivididas.size(); i++) {
            if (despesasDivididas.get(i).getId() == novo.getId()) {
                despesasDivididas.set(i, novo);
                return true;
            }
        }
        return false;
    }

    /** Eliminar: retira da lista (esta classe não tem o atributo ativo). */
    public boolean eliminarDespesaDividida(int id) {
        DespesaDividida parte = consultarDespesaDividida(id);
        if (parte == null) {
            return false;
        }
        despesasDivididas.remove(parte);
        return true;
    }

    // ======================= Periodicidade =======================

    /** Criar: dá um id novo ao Periodicidade e guarda-a na lista. */
    public void criarPeriodicidade(Periodicidade periodicidade) {
        periodicidade.setId(proximoIdPeriodicidade);
        proximoIdPeriodicidade = proximoIdPeriodicidade + 1;
        periodicidades.add(periodicidade);
    }

    /** Consultar: procura pelo id. Devolve null se não existir. */
    public Periodicidade consultarPeriodicidade(int id) {
        for (Periodicidade periodicidade : periodicidades) {
            if (periodicidade.getId() == id) {
                return periodicidade;
            }
        }
        return null;
    }

    /** Listar: devolve todos. */
    public ArrayList<Periodicidade> listarPeriodicidades() {
        return periodicidades;
    }

    /** Editar: troca o que estava guardado com o mesmo id. Devolve false se não existir. */
    public boolean editarPeriodicidade(Periodicidade novo) {
        for (int i = 0; i < periodicidades.size(); i++) {
            if (periodicidades.get(i).getId() == novo.getId()) {
                periodicidades.set(i, novo);
                return true;
            }
        }
        return false;
    }

    /** Eliminar: retira da lista (esta classe não tem o atributo ativo). */
    public boolean eliminarPeriodicidade(int id) {
        Periodicidade periodicidade = consultarPeriodicidade(id);
        if (periodicidade == null) {
            return false;
        }
        periodicidades.remove(periodicidade);
        return true;
    }

    // ======================= MotivoJustificacao =======================

    /** Criar: dá um id novo ao MotivoJustificacao e guarda-o na lista. */
    public void criarMotivoJustificacao(MotivoJustificacao motivo) {
        motivo.setId(proximoIdMotivoJustificacao);
        proximoIdMotivoJustificacao = proximoIdMotivoJustificacao + 1;
        motivosJustificacao.add(motivo);
    }

    /** Consultar: procura pelo id. Devolve null se não existir. */
    public MotivoJustificacao consultarMotivoJustificacao(int id) {
        for (MotivoJustificacao motivo : motivosJustificacao) {
            if (motivo.getId() == id) {
                return motivo;
            }
        }
        return null;
    }

    /** Listar: devolve todos. */
    public ArrayList<MotivoJustificacao> listarMotivosJustificacao() {
        return motivosJustificacao;
    }

    /** Editar: troca o que estava guardado com o mesmo id. Devolve false se não existir. */
    public boolean editarMotivoJustificacao(MotivoJustificacao novo) {
        for (int i = 0; i < motivosJustificacao.size(); i++) {
            if (motivosJustificacao.get(i).getId() == novo.getId()) {
                motivosJustificacao.set(i, novo);
                return true;
            }
        }
        return false;
    }

    /** Eliminar: retira da lista (esta classe não tem o atributo ativo). */
    public boolean eliminarMotivoJustificacao(int id) {
        MotivoJustificacao motivo = consultarMotivoJustificacao(id);
        if (motivo == null) {
            return false;
        }
        motivosJustificacao.remove(motivo);
        return true;
    }

    // ======================= EstadoDespesaDividida =======================

    /** Criar: dá um id novo ao EstadoDespesaDividida e guarda-o na lista. */
    public void criarEstadoDespesaDividida(EstadoDespesaDividida estado) {
        estado.setId(proximoIdEstadoDespesaDividida);
        proximoIdEstadoDespesaDividida = proximoIdEstadoDespesaDividida + 1;
        estadosDespesaDividida.add(estado);
    }

    /** Consultar: procura pelo id. Devolve null se não existir. */
    public EstadoDespesaDividida consultarEstadoDespesaDividida(int id) {
        for (EstadoDespesaDividida estado : estadosDespesaDividida) {
            if (estado.getId() == id) {
                return estado;
            }
        }
        return null;
    }

    /** Listar: devolve todos. */
    public ArrayList<EstadoDespesaDividida> listarEstadosDespesaDividida() {
        return estadosDespesaDividida;
    }

    /** Editar: troca o que estava guardado com o mesmo id. Devolve false se não existir. */
    public boolean editarEstadoDespesaDividida(EstadoDespesaDividida novo) {
        for (int i = 0; i < estadosDespesaDividida.size(); i++) {
            if (estadosDespesaDividida.get(i).getId() == novo.getId()) {
                estadosDespesaDividida.set(i, novo);
                return true;
            }
        }
        return false;
    }

    /** Eliminar: retira da lista (esta classe não tem o atributo ativo). */
    public boolean eliminarEstadoDespesaDividida(int id) {
        EstadoDespesaDividida estado = consultarEstadoDespesaDividida(id);
        if (estado == null) {
            return false;
        }
        estadosDespesaDividida.remove(estado);
        return true;
    }

    // ======================= métodos extra =======================

    /**
     * Grava uma despesa recorrente e todos os movimentos da série (UC21).
     * Devolve quantos movimentos foram criados (0 se as datas estiverem erradas).
     */
    public int registarDespesaRecorrente(DespesaRecorrente despesa, Movimento modelo, String periodicidade) {
        if (!despesa.datasValidas()) {
            return 0;
        }
        criarDespesaRecorrente(despesa); // primeiro grava, para a despesa já ter id
        ArrayList<Movimento> serie = despesa.gerarMovimentos(modelo, periodicidade);
        for (Movimento m : serie) {
            criarMovimento(m);
        }
        return serie.size();
    }

    /** Procura um fornecedor pelo NIF. Devolve null se ainda não estiver guardado. */
    public Fornecedor fornecedorPorNif(String nif) {
        for (Fornecedor f : fornecedores) {
            if (f.getNif().equals(nif)) {
                return f;
            }
        }
        return null;
    }

    /** Devolve as justificações de um movimento. */
    public ArrayList<Justificacao> justificacoesDoMovimento(int movimentoId) {
        ArrayList<Justificacao> resultado = new ArrayList<>();
        for (Justificacao j : justificacoes) {
            if (j.getMovimentoId() == movimentoId) {
                resultado.add(j);
            }
        }
        return resultado;
    }

    /** Devolve os movimentos (não eliminados e visíveis) de um agregado entre duas datas. */
    public ArrayList<Movimento> movimentosDoAgregado(int agregadoId, java.time.LocalDate de, java.time.LocalDate ate) {
        ArrayList<Movimento> resultado = new ArrayList<>();
        for (Movimento m : movimentos) {
            boolean dentroDasDatas = !m.getDataDocumento().isBefore(de) && !m.getDataDocumento().isAfter(ate);
            if (m.isAtivo() && m.isVisivel() && m.getAgregadoId() == agregadoId && dentroDasDatas) {
                resultado.add(m);
            }
        }
        return resultado;
    }
}
