package com.gestaofinanceira.service.lerpdf;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.DatabaseConnection;
import com.gestaofinanceira.dao.documentopdf.DocumentoPdfDao;
import com.gestaofinanceira.dao.documentopdf.DocumentoPdfDaoImpl;
import com.gestaofinanceira.dao.fornecedor.FornecedorDao;
import com.gestaofinanceira.dao.fornecedor.FornecedorDaoImpl;
import com.gestaofinanceira.model.agregado.Agregado;
import com.gestaofinanceira.model.documentopdf.DocumentoPdf;
import com.gestaofinanceira.model.fornecedor.Fornecedor;
import com.gestaofinanceira.model.integracao.ValidacaoException;
import com.gestaofinanceira.model.movimentos.Movimento;
import com.gestaofinanceira.model.rubrica.Rubrica;
import com.gestaofinanceira.model.utilizador.Utilizador;
import com.gestaofinanceira.service.AuthService;
import com.gestaofinanceira.service.ConsultaMovimentoService;
import com.gestaofinanceira.service.MovimentoService;
import com.gestaofinanceira.service.lerpdf.CategoriasCae.Resultado;
import com.gestaofinanceira.service.validarnif.NifPt;
import com.gestaofinanceira.service.validarnif.NifService;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.apache.pdfbox.pdmodel.PDDocument;

/**
 * Confirmar e gravar o movimento lido de uma fatura (PK3 · UC18 com UC19 · RF-DOC-06 e RF-DOC-07).
 * <p>
 * Nada é gravado sem o utilizador confirmar: o ecrã mostra a {@link LeituraFatura}, o utilizador
 * corrige o que for preciso, escolhe a rubrica e a classificação, e só então chama {@link #confirmar}.
 * <p>
 * Regras do SQL (M08, M13, M15):
 * <ul>
 *   <li>O documento PDF pertence sempre a um movimento e há no máximo um por movimento;</li>
 *   <li>O fornecedor é opcional no movimento;</li>
 *   <li>O nome comercial fica no movimento; NIF, denominação e CAE ficam no fornecedor.</li>
 * </ul>
 * As operações com listas continuam disponíveis. Na confirmação em MySQL, fornecedor,
 * movimento e documento partilham a mesma transação.
 */
public class RegistoFaturaService {

    private final MovimentoService movimentos;
    private final ConsultaMovimentoService consultas;
    private final DocumentoPdfDao documentoDao;
    private final FornecedorDao fornecedorDao;

    public RegistoFaturaService() {
        this.movimentos = null;
        this.consultas = null;
        this.documentoDao = null;
        this.fornecedorDao = null;
    }

    /** Cria o serviço para confirmar faturas com a sessão ativa e gravá-las no MySQL. */
    public RegistoFaturaService(AuthService autenticacao) {
        this.movimentos = new MovimentoService(autenticacao);
        this.consultas = new ConsultaMovimentoService(autenticacao);
        this.documentoDao = new DocumentoPdfDaoImpl();
        this.fornecedorDao = new FornecedorDaoImpl();
    }

    /** Guarda o movimento e o PDF juntos. Um erro em qualquer passo desfaz as gravações. */
    public DocumentoPdf confirmar(LeituraFatura leitura, Agregado agregado, Rubrica rubrica,
                                  Fornecedor fornecedor, String descricao, boolean necessario,
                                  String nomeFicheiro, String caminho) {
        exigirPersistencia();
        validarLeituraEFornecedor(leitura, fornecedor);
        return DatabaseConnection.inTransaction(() -> {
            Movimento movimento = movimentos.registarMovimentoComFornecedor(agregado, rubrica, leitura.getTotal(),
                    leitura.getData(), descricao, leitura.getNomeComercial(), necessario,
                    () -> guardarFornecedor(fornecedor, false));
            return documentoDao.inserir(new DocumentoPdf(movimento, nomeFicheiro, caminho));
        });
    }

    /** A criação manual e a gravação que usa o fornecedor têm de resultar em conjunto. */
    public <T> T registarComFornecedor(Long agregadoId, String nif, String denominacao, String cae,
                                       java.util.function.Function<Fornecedor, T> registar) {
        return registarComFornecedor(agregadoId, nif, denominacao, cae, null, registar);
    }

    public <T> T registarComFornecedor(Long agregadoId, String nif, String denominacao, String cae,
                                       NifPt.Empresa empresa, java.util.function.Function<Fornecedor, T> registar) {
        exigirPersistencia();
        return DatabaseConnection.inTransaction(() -> {
            Optional<Fornecedor> existente = consultas.consultarFornecedor(agregadoId, nif);
            if (existente.isPresent()) {
                Fornecedor fornecedor = existente.get();
                // A atividade atual classifica a fatura sem alterar os dados partilhados do fornecedor.
                if (empresa != null && empresa.confirmar(nif, denominacao, cae) != null) {
                    return registar.apply(fornecedor);
                }
                if (denominacao == null || cae == null
                        || !fornecedor.getDenominacao().equalsIgnoreCase(denominacao.strip())
                        || !fornecedor.getCae().equalsIgnoreCase(cae.strip())) {
                    throw new IllegalArgumentException("Os dados diferem do fornecedor guardado. Consulta o NIF antes de continuar.");
                }
                return registar.apply(fornecedor);
            }
            Fornecedor confirmado = empresa == null ? null : empresa.confirmar(nif, denominacao, cae);
            if (confirmado != null) {
                return registar.apply(guardarFornecedor(confirmado, true));
            }
            Fornecedor novo = new NifService(null).criarManual(nif, denominacao, cae, new java.util.ArrayList<>());
            return registar.apply(guardarFornecedor(novo, false));
        });
    }

    private Fornecedor guardarFornecedor(Fornecedor fornecedor, boolean validadoPelaApi) {
        if (fornecedor == null) {
            return null;
        }
        String nif = NifService.limpar(fornecedor.getNif());
        Fornecedor guardado = fornecedorDao.procurarPorNif(nif).orElse(null);
        if (guardado == null) {
            return fornecedorDao.inserir(new Fornecedor(null, nif, fornecedor.getDenominacao(),
                    fornecedor.getCae(), validadoPelaApi, null, true));
        }
        if (!guardado.isAtivo()) {
            guardado.setAtivo(true);
            if (!fornecedorDao.atualizar(guardado)) {
                throw new DaoException("O fornecedor deixou de existir.");
            }
        }
        return guardado;
    }

    /**
     * Sugestão para o formulário: a rubrica e a classificação usadas no último movimento
     * deste fornecedor (RF-DOC-06). O utilizador pode mudar.
     *
     * @return o último movimento ativo deste fornecedor (o mais recente pela data do documento),
     *         ou {@code null} se for a primeira vez
     */
    public Movimento ultimoMovimentoDoFornecedor(Fornecedor fornecedor, List<Movimento> movimentos) {
        if (fornecedor == null || movimentos == null) {
            return null;
        }
        Movimento ultimo = null;
        for (Movimento movimento : movimentos) {
            if (movimento == null || !Boolean.TRUE.equals(movimento.getAtivo())
                    || movimento.getDataDocumento() == null
                    || !mesmoFornecedor(movimento.getFornecedor(), fornecedor)) {
                continue;
            }
            if (ultimo == null || !movimento.getDataDocumento().isBefore(ultimo.getDataDocumento())) {
                ultimo = movimento;
            }
        }
        return ultimo;
    }

    /**
     * O utilizador confirmou: cria o movimento (com o fornecedor, se houver) e o documento PDF.
     *
     * @param leitura     dados revistos pelo utilizador (data e total obrigatórios)
     * @param fornecedor  fornecedor obtido pelo {@link NifService} (pode ser {@code null})
     * @param descricao   descrição do movimento
     * @param necessario  classificação necessário/supérfluo
     * @param nomeFicheiro nome do PDF (ex.: "fatura_continente.pdf")
     * @param caminho     onde o PDF ficou guardado
     * @param movimentos  movimentos carregados (o novo é acrescentado)
     * @param documentos  documentos carregados (o novo é acrescentado)
     * @return o documento criado (com {@code getMovimento()} chega-se ao movimento)
     * @throws IllegalArgumentException se faltar a data/total ou algum dado obrigatório for inválido
     */
    public DocumentoPdf confirmar(LeituraFatura leitura, Utilizador utilizador, Agregado agregado, Rubrica rubrica,
                                  Fornecedor fornecedor, String descricao, boolean necessario,
                                  String nomeFicheiro, String caminho,
                                  List<Movimento> movimentos, List<DocumentoPdf> documentos) {
        if (leitura == null || movimentos == null || documentos == null) {
            throw new IllegalArgumentException("A leitura e as listas de movimentos e documentos são obrigatórias.");
        }
        validarLeituraEFornecedor(leitura, fornecedor);

        // 1) Criar os objetos (validam-se a si próprios; nada guardado ainda)
        Movimento movimento = new Movimento(utilizador, agregado, rubrica, leitura.getTotal(), leitura.getData(),
                descricao, necessario);
        movimento.setFornecedor(fornecedor);
        movimento.setNomeComercial(leitura.getNomeComercial());
        DocumentoPdf documento = new DocumentoPdf(movimento, nomeFicheiro, caminho);

        // Guardar os dois juntos: se o documento não entrar, o movimento sai.
        movimentos.add(movimento);
        try {
            documentos.add(documento);
        } catch (RuntimeException e) {
            retirar(movimentos, movimento);
            throw e;
        }
        return documento;
    }

    /**
     * Junta um PDF a um movimento que já existe (ex.: registado à mão antes).
     *
     * O movimento é reconhecido pelo próprio objeto <b>ou pelo id</b>: duas cópias carregadas do
     * mesmo movimento gravado contam como o mesmo. Dois movimentos novos (sem id) diferentes
     * são movimentos diferentes.
     *
     * @throws IllegalStateException se esse movimento já tiver um documento (no máximo um por movimento)
     */
    public DocumentoPdf anexarDocumento(Movimento movimento, String nomeFicheiro, String caminho,
                                        List<DocumentoPdf> documentos) {
        if (movimento == null || documentos == null) {
            throw new IllegalArgumentException("O movimento e a lista de documentos são obrigatórios.");
        }
        for (DocumentoPdf existente : documentos) {
            if (existente != null && mesmoMovimento(existente.getMovimento(), movimento)) {
                throw new IllegalStateException("Este movimento já tem um documento PDF.");
            }
        }
        DocumentoPdf documento = new DocumentoPdf(movimento, nomeFicheiro, caminho);
        documentos.add(documento);
        return documento;
    }

    /** A criação ou edição e a referência ao documento são confirmadas em conjunto. */
    public Movimento guardarComDocumento(java.util.function.Supplier<Movimento> guardar,
                                          String nomeFicheiro, String caminho) {
        exigirPersistencia();
        return DatabaseConnection.inTransaction(() -> {
            Movimento movimento = guardar.get();
            anexarDocumento(movimento, nomeFicheiro, caminho);
            return movimento;
        });
    }

    /** Anexa um único PDF a um movimento gravado, respeitando as permissões e o fecho do movimento. */
    public DocumentoPdf anexarDocumento(Movimento movimento, String nomeFicheiro, String caminho) {
        exigirPersistencia();
        return DatabaseConnection.inTransaction(() -> {
            Movimento guardado = movimentos.procurarMovimentoEditavel(movimento);
            if (documentoDao.procurarPorMovimento(guardado.getId()).isPresent()) {
                throw new IllegalStateException("Este movimento já tem um documento PDF.");
            }
            return documentoDao.inserir(new DocumentoPdf(guardado, nomeFicheiro, caminho));
        });
    }

    /** Consulta metadados do PDF quando o movimento é acessível no histórico. */
    public Optional<ReferenciaPdf> consultarReferenciaPdf(Long agregadoId, Long movimentoId) {
        exigirPersistencia();
        return DatabaseConnection.inTransaction(() -> {
            consultas.consultarMovimento(agregadoId, movimentoId);
            return documentoDao.procurarPorMovimento(movimentoId)
                    .map(documento -> new ReferenciaPdf(documento.getId(), documento.getNomeFicheiro(), documento.getCaminho()));
        });
    }

    public Optional<ClassificacaoFatura> classificarFatura(Long grupo, String nif, String codigo,
            List<String> alternativas, List<Rubrica> rubricas, String indicio) {
        return classificarFatura(grupo, nif, codigo, alternativas, rubricas, indicio, null);
    }

    /** Em edição, a rubrica atual não conta como histórico do fornecedor nem da atividade. */
    public Optional<ClassificacaoFatura> classificarFatura(Long grupo, String nif, String codigo,
            List<String> alternativas, List<Rubrica> rubricas, String indicio, Long movimentoExcluidoId) {
        exigirPersistencia();
        return DatabaseConnection.inTransaction(() -> {
            Rubrica anterior = sugerirClassificacao(grupo, nif, movimentoExcluidoId)
                    .map(SugestaoFatura::rubrica).orElse(null);
            Optional<ClassificacaoFatura> historico = ClassificacaoFatura.porHistorico(rubricas, anterior);
            if (historico.isPresent()) return historico;

            Optional<Resultado> resultado = CategoriasCae.classificar(codigo, alternativas);
            String categoria = resultado.map(classificacao -> classificacao.sugestao().categoria()).orElse(null);
            Rubrica porCae = sugerirPorCae(grupo, codigo, movimentoExcluidoId).orElse(null);
            return ClassificacaoFatura.escolher(rubricas, categoria, null, porCae, indicio);
        });
    }

    /** Retoma a classificação do fornecedor apenas a partir de movimentos acessíveis. */
    public Optional<SugestaoFatura> sugerirClassificacao(Long agregadoId, String nif) {
        return sugerirClassificacao(agregadoId, nif, null);
    }

    private Optional<SugestaoFatura> sugerirClassificacao(Long agregadoId, String nif, Long movimentoExcluidoId) {
        exigirPersistencia();
        String limpo = NifService.limpar(nif);
        if (limpo == null || limpo.isBlank()) {
            return Optional.empty();
        }
        return DatabaseConnection.inTransaction(() -> consultas
                .consultarUltimoMovimentoDoFornecedor(agregadoId, limpo, movimentoExcluidoId)
                .map(movimento -> new SugestaoFatura(movimento.getRubrica(), movimento.isNecessario())));
    }

    /** Usa o catálogo CAE e, na falta de correspondência, o histórico visível se for unânime. */
    public Optional<Rubrica> sugerirPorCae(Long agregadoId, String cae) {
        return sugerirPorCae(agregadoId, cae, null);
    }

    private Optional<Rubrica> sugerirPorCae(Long agregadoId, String cae, Long movimentoExcluidoId) {
        exigirPersistencia();
        if (cae == null || cae.isBlank()) return Optional.empty();
        Optional<Rubrica> mapeada = consultas.consultarRubricaCae(agregadoId, cae);
        if (mapeada.isPresent()) return mapeada;
        List<Movimento> gastos = consultas.consultar(agregadoId, null, null, null, null, null,
                com.gestaofinanceira.model.rubrica.TipoRubrica.GASTO, null, null);
        Rubrica encontrada = null;
        for (Movimento gasto : gastos) {
            if (movimentoExcluidoId != null && movimentoExcluidoId.equals(gasto.getId())) continue;
            Fornecedor fornecedor = gasto.getFornecedor();
            if (fornecedor == null || !fornecedor.isAtivo() || !cae.equals(fornecedor.getCae())) continue;
            Rubrica rubrica = gasto.getRubrica();
            if (!rubrica.isAtivo()) continue;
            if (encontrada != null && !encontrada.getId().equals(rubrica.getId())) return Optional.empty();
            encontrada = rubrica;
        }
        return Optional.ofNullable(encontrada);
    }

    public record ReferenciaPdf(Long id, String nomeFicheiro, String caminho) {
        public boolean partilhado() {
            return ARQUIVO.equals(caminho);
        }

    }

    public record SugestaoFatura(Rubrica rubrica, boolean necessaria) {
    }

    private void exigirPersistencia() {
        if (documentoDao == null) {
            throw new IllegalStateException("Usa o serviço de faturas ligado ao MySQL.");
        }
    }

    private static void validarLeituraEFornecedor(LeituraFatura leitura, Fornecedor fornecedor) {
        if (leitura == null) {
            throw new IllegalArgumentException("A leitura é obrigatória.");
        }
        if (!leitura.isCompleta()) {
            throw new IllegalArgumentException("Falta preencher: " + String.join(", ", leitura.camposEmFalta()) + ".");
        }
        if (fornecedor != null) {
            try {
                fornecedor.validar();
            } catch (ValidacaoException erroValidacao) {
                throw new IllegalArgumentException(erroValidacao.getMessage(), erroValidacao);
            }
            String nifFornecedor = NifService.limpar(fornecedor.getNif());
            if (NifService.pareceNifPortugues(nifFornecedor) && !NifService.isNifPortuguesValido(nifFornecedor)) {
                throw new IllegalArgumentException(
                        "O NIF " + nifFornecedor + " não é válido (dígito de controlo incorreto).");
            }
            if (leitura.getNif() != null
                    && !Objects.equals(NifService.limpar(leitura.getNif()), nifFornecedor)) {
                throw new IllegalArgumentException("O fornecedor escolhido não tem o NIF da fatura.");
            }
        }
    }

    /** Mesmo objeto, ou ambos já gravados com o mesmo id. */
    private static boolean mesmoMovimento(Movimento movimentoA, Movimento movimentoB) {
        if (movimentoA == null || movimentoB == null) {
            return false;
        }
        return movimentoA == movimentoB || (movimentoA.getId() != null && movimentoA.getId().equals(movimentoB.getId()));
    }

    /** Retira este objeto da lista (pelo próprio objeto, não pelo equals). */
    private static <T> void retirar(List<T> lista, T item) {
        for (int i = lista.size() - 1; i >= 0; i--) {
            if (lista.get(i) == item) {
                lista.remove(i);
                return;
            }
        }
    }

    private static boolean mesmoFornecedor(Fornecedor fornecedorA, Fornecedor fornecedorB) {
        if (fornecedorA == null || fornecedorB == null) {
            return false;
        }
        if (fornecedorA == fornecedorB) {
            return true;
        }
        String nifA = NifService.limpar(fornecedorA.getNif());
        return nifA != null && nifA.equals(NifService.limpar(fornecedorB.getNif()));
    }

    public static final int LIMITE_PDF = 10 * 1024 * 1024;
    private static final String ARQUIVO = "bd:pdf";

    public Movimento guardarComPdf(java.util.function.Supplier<Movimento> guardar, String nome, byte[] pdf) {
        return guardarComPdf(guardar, nome, pdf, null);
    }

    /** Substitui apenas o anexo visto no formulário e só quando a gravação completa for bem-sucedida. */
    public Movimento guardarComPdf(java.util.function.Supplier<Movimento> guardar, String nome, byte[] pdf,
                                    Long idAnterior) {
        exigirPersistencia();
        if (pdf == null || pdf.length > LIMITE_PDF) {
            throw new IllegalArgumentException("Escolhe um PDF até 10 MB ou guarda sem anexo.");
        }
        try (PDDocument documento = org.apache.pdfbox.Loader.loadPDF(pdf)) {
            if (documento.getNumberOfPages() == 0) throw new IllegalArgumentException("O PDF não tem páginas.");
        } catch (java.io.IOException erro) {
            throw new IllegalArgumentException("Escolhe um PDF válido e sem palavra-passe.", erro);
        }
        return DatabaseConnection.inTransaction(() -> {
            Movimento movimento = guardar.get();
            Movimento editavel = movimentos.procurarMovimentoEditavel(movimento);
            Optional<DocumentoPdf> atual = documentoDao.procurarPorMovimento(editavel.getId());
            if (!Objects.equals(idAnterior, atual.map(DocumentoPdf::getId).orElse(null))) {
                throw new IllegalStateException("O anexo mudou. Reabre o movimento antes de guardar.");
            }
            DocumentoPdf novo = new DocumentoPdf(editavel, nome, ARQUIVO);
            // O conteúdo pertence ao anexo (ON DELETE CASCADE). O novo ID deteta edições concorrentes.
            if (idAnterior != null && !documentoDao.eliminar(idAnterior)) {
                throw new IllegalStateException("O anexo mudou. Reabre o movimento antes de guardar.");
            }
            DocumentoPdf anexo = documentoDao.inserir(novo);
            documentoDao.guardarConteudo(anexo.getId(), pdf);
            return movimento;
        });
    }

    public byte[] consultarConteudoPdf(Long agregadoId, Long movimentoId) {
        return DatabaseConnection.inTransaction(() -> consultarReferenciaPdf(agregadoId, movimentoId)
                .filter(ReferenciaPdf::partilhado)
                .flatMap(pdf -> documentoDao.consultarConteudo(pdf.id()))
                .orElseThrow(() -> new IllegalStateException("Não há uma cópia deste PDF na base de dados.")));
    }
}
