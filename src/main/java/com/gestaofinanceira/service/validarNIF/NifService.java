package com.gestaofinanceira.service.validarNIF;

import com.gestaofinanceira.model.fornecedor.Fornecedor;

import java.util.List;
import java.util.Locale;

/**
 * Validar o fornecedor pelo NIF (PK3 · UC19 · RF-DOC-04 e RF-DOC-05).
 * <p>
 * Regras:
 * <ol>
 *   <li>NIF português (9 dígitos): confirma o dígito de controlo (ex.: rejeita 000000000);</li>
 *   <li>Procura primeiro nos fornecedores já guardados (para não gastar pedidos à API);</li>
 *   <li>Se não existir, consulta a API nif.pt e cria o fornecedor <b>validado pela API</b>
 *       (denominação legal + CAE). Guarda-o na lista para a próxima vez;</li>
 *   <li>NIF estrangeiro, ou API indisponível: o utilizador indica a denominação e o CAE
 *       e o fornecedor fica <b>por validar</b> ({@code validado = false}).</li>
 * </ol>
 * O nome comercial (ex.: "Café Central") não vai para o fornecedor: fica no movimento.
 */
public class NifService {

    private final ConsultaNif api;

    /**
     * @param api ligação à API nif.pt (pode ser {@code null} se ainda não houver acesso: tudo fica manual)
     */
    public NifService(ConsultaNif api) {
        this.api = api;
    }

    /**
     * @return {@code true} se for um NIF português com o dígito de controlo certo
     *         e que não comece por 0 (ex.: 000000000 passa no dígito de controlo, mas não existe)
     */
    public static boolean isNifPortuguesValido(String nif) {
        String limpo = limpar(nif);
        return Fornecedor.nifPortuguesValido(limpo) && limpo.charAt(0) != '0';
    }

    /**
     * @return {@code true} se parecer português (9 algarismos), mesmo que o dígito de controlo esteja errado
     */
    public static boolean pareceNifPortugues(String nif) {
        String limpo = limpar(nif);
        return limpo != null && limpo.matches("\\d{9}");
    }

    /**
     * Procura o fornecedor pelo NIF; se for português e ainda não existir, pergunta à API.
     *
     * @param nif          NIF lido ou escrito pelo utilizador
     * @param fornecedores fornecedores já guardados (o novo é acrescentado aqui)
     * @return o fornecedor, ou {@code null} se for preciso preencher à mão
     *         (estrangeiro, API indisponível ou empresa desconhecida)
     * @throws IllegalArgumentException se o NIF parecer português mas o dígito de controlo estiver errado
     */
    public Fornecedor obterFornecedor(String nif, List<Fornecedor> fornecedores) {
        if (fornecedores == null) {
            throw new IllegalArgumentException("A lista de fornecedores é obrigatória.");
        }
        String limpo = limpar(nif);
        if (limpo == null) {
            throw new IllegalArgumentException("O NIF é obrigatório.");
        }
        if (pareceNifPortugues(limpo) && !isNifPortuguesValido(limpo)) {
            throw new IllegalArgumentException("O NIF " + limpo + " não é válido (dígito de controlo incorreto).");
        }

        Fornecedor existente = procurar(limpo, fornecedores);
        if (existente != null) {
            return reutilizar(existente);
        }
        if (!pareceNifPortugues(limpo) || api == null) {
            return null; // estrangeiro ou sem API: o utilizador preenche à mão
        }

        ConsultaNif.DadosEmpresa dados;
        try {
            dados = api.consultar(limpo);
        } catch (Exception e) {
            return null; // API em baixo ou limite atingido: continua manual
        }
        if (dados == null || vazio(dados.getDenominacao()) || vazio(dados.getCae())) {
            return null;
        }
        Fornecedor novo = new Fornecedor(limpo, dados.getDenominacao().trim(), dados.getCae().trim());
        novo.validarPelaApi();
        fornecedores.add(novo);
        return novo;
    }

    /**
     * Cria um fornecedor com os dados escritos pelo utilizador, <b>por validar</b>
     * (estrangeiro ou quando a API não respondeu). Se o NIF já existir, devolve o existente.
     *
     * @throws IllegalArgumentException se faltar algum dado ou um NIF português tiver o dígito errado
     */
    public Fornecedor criarManual(String nif, String denominacao, String cae, List<Fornecedor> fornecedores) {
        if (fornecedores == null) {
            throw new IllegalArgumentException("A lista de fornecedores é obrigatória.");
        }
        String limpo = limpar(nif);
        if (limpo == null || vazio(denominacao) || vazio(cae)) {
            throw new IllegalArgumentException("O NIF, a denominação e o CAE são obrigatórios.");
        }
        if (pareceNifPortugues(limpo) && !isNifPortuguesValido(limpo)) {
            throw new IllegalArgumentException("O NIF " + limpo + " não é válido (dígito de controlo incorreto).");
        }
        Fornecedor existente = procurar(limpo, fornecedores);
        if (existente != null) {
            return reutilizar(existente);   // não cria um 2.º com o mesmo NIF (UNIQUE no SQL)
        }
        Fornecedor novo = new Fornecedor(limpo, denominacao.trim(), cae.trim()); // fica validado = false
        fornecedores.add(novo);
        return novo;
    }

    /**
     * Procura o fornecedor com este NIF (sem espaços e sem o prefixo "PT"), <b>ativo ou não</b>:
     * o SQL tem {@code UNIQUE(nif)} também para os inativos, por isso um inativo conta.
     */
    public static Fornecedor procurar(String nif, List<Fornecedor> fornecedores) {
        String limpo = limpar(nif);
        if (limpo == null || fornecedores == null) {
            return null;
        }
        for (Fornecedor fornecedor : fornecedores) {
            if (fornecedor != null && limpo.equals(limpar(fornecedor.getNif()))) {
                return fornecedor;
            }
        }
        return null;
    }

    /**
     * Regra para um NIF que já existe: <b>reutiliza</b> o registo e, se estiver inativo,
     * <b>reativa-o</b>. Nunca se cria um segundo fornecedor com o mesmo NIF, porque o SQL tem
     * {@code UNIQUE(nif)}, que conta também os inativos. Os dados guardados (denominação, CAE,
     * validação) mantêm-se: corrigi-los é tarefa do Administrador.
     */
    private static Fornecedor reutilizar(Fornecedor existente) {
        if (!existente.isAtivo()) {
            existente.setAtivo(true);
        }
        return existente;
    }

    /** Tira espaços e o prefixo "PT" (ex.: "PT 501 964 843" → "501964843"). */
    public static String limpar(String nif) {
        if (nif == null) {
            return null;
        }
        String limpo = nif.replace(" ", "").trim().toUpperCase(Locale.ROOT);
        if (limpo.startsWith("PT") && limpo.length() == 11) {
            limpo = limpo.substring(2);
        }
        return limpo.isEmpty() ? null : limpo;
    }

    private static boolean vazio(String texto) {
        return texto == null || texto.trim().isEmpty();
    }
}
