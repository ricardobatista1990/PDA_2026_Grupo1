package com.gestaofinanceira.controller.gerirrubricas;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import com.gestaofinanceira.dao.DaoException;
import com.gestaofinanceira.dao.rubrica.RubricaDao;
import com.gestaofinanceira.model.rubrica.Rubrica;

/**
 * Implementação em memória do {@link RubricaDao} (contrato do PR #49) para o D04, que está
 * definido sem SQL. Não abre ligação a nenhuma base de dados.
 *
 * <p>Comporta-se como o {@code RubricaDaoImpl} e a tabela {@code rubrica}, para o serviço poder
 * trocar de uma para a outra sem mudanças:
 * <ul>
 *   <li>o id é atribuído aqui, no {@code inserir}, como o AUTO_INCREMENT;</li>
 *   <li>o nome é único sem contar maiúsculas nem acentos (UNIQUE com {@code utf8mb4_0900_ai_ci});
 *       um nome repetido dá {@link DaoException}, como a base de dados daria;</li>
 *   <li>o tipo tem de ter id (chave estrangeira para {@code tipo_rubrica});</li>
 *   <li>as listas vêm ordenadas pelo nome ({@code ORDER BY r.nome});</li>
 *   <li>{@code eliminar} é lógico ({@code ativo = FALSE}).</li>
 * </ul>
 *
 * <p>Guarda cópias e devolve cópias: alterar uma rubrica recebida ou devolvida não muda o que está
 * guardado. É seguro usar a mesma instância em várias threads.
 */
public class RubricaDaoEmMemoria implements RubricaDao {

    private final List<Rubrica> linhas = new ArrayList<>();
    private long proximoId = 1;

    @Override
    public synchronized Rubrica inserir(Rubrica rubrica) {
        Objects.requireNonNull(rubrica, "A rubrica a inserir e obrigatoria.");
        if (rubrica.getId() != null) {
            throw new DaoException("A rubrica a inserir nao pode ter identificador: e atribuido na insercao.");
        }
        exigirTipoComId(rubrica);
        exigirNomeLivre(rubrica.getNome(), null);

        Long id = proximoId++;
        linhas.add(new Rubrica(id, rubrica.getNome(), rubrica.getTipoRubrica(), rubrica.isAtivo()));
        rubrica.setId(id); // como o RubricaDaoImpl, que preenche o id gerado na rubrica recebida
        return rubrica;
    }

    @Override
    public synchronized boolean atualizar(Rubrica rubrica) {
        Objects.requireNonNull(rubrica, "A rubrica a atualizar e obrigatoria.");
        if (rubrica.getId() == null) {
            return false;
        }
        exigirTipoComId(rubrica);
        int indice = indiceDe(rubrica.getId());
        if (indice < 0) {
            return false;
        }
        exigirNomeLivre(rubrica.getNome(), rubrica.getId());
        linhas.set(indice, copia(rubrica));
        return true;
    }

    @Override
    public synchronized Optional<Rubrica> procurarPorId(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        int indice = indiceDe(id);
        return indice < 0 ? Optional.empty() : Optional.of(copia(linhas.get(indice)));
    }

    @Override
    public synchronized Optional<Rubrica> procurarPorNome(String nome) {
        if (nome == null) {
            return Optional.empty();
        }
        String chave = chaveNome(nome);
        for (Rubrica r : linhas) {
            if (chaveNome(r.getNome()).equals(chave)) {
                return Optional.of(copia(r));
            }
        }
        return Optional.empty();
    }

    @Override
    public synchronized List<Rubrica> listarTodos() {
        return ordenadas(linhas);
    }

    @Override
    public synchronized List<Rubrica> listarAtivas() {
        return ordenadas(linhas.stream().filter(Rubrica::isAtivo).toList());
    }

    @Override
    public synchronized List<Rubrica> listarPorTipo(Long tipoRubricaId) {
        return ordenadas(linhas.stream()
                .filter(r -> r.isAtivo() && r.getTipoRubrica().getId().equals(tipoRubricaId))
                .toList());
    }

    /** Eliminação lógica, como o {@code RubricaDaoImpl}: põe {@code ativo = false}. */
    @Override
    public synchronized boolean eliminar(Long id) {
        int indice = id == null ? -1 : indiceDe(id);
        if (indice < 0) {
            return false;
        }
        Rubrica atual = linhas.get(indice);
        linhas.set(indice, new Rubrica(atual.getId(), atual.getNome(), atual.getTipoRubrica(), false));
        return true;
    }

    // ------------------------------------------------------------------ apoio

    private int indiceDe(Long id) {
        for (int i = 0; i < linhas.size(); i++) {
            if (linhas.get(i).getId().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private static void exigirTipoComId(Rubrica rubrica) {
        if (rubrica.getTipoRubrica() == null || rubrica.getTipoRubrica().getId() == null) {
            throw new DaoException("O tipo da rubrica tem de existir no catalogo (com identificador).");
        }
    }

    private void exigirNomeLivre(String nome, Long idAIgnorar) {
        String chave = chaveNome(nome);
        for (Rubrica r : linhas) {
            if (!r.getId().equals(idAIgnorar) && chaveNome(r.getNome()).equals(chave)) {
                throw new DaoException("Ja existe uma rubrica com o nome \"" + r.getNome() + "\".");
            }
        }
    }

    /** Mesma comparação que a colação utf8mb4_0900_ai_ci: sem maiúsculas nem acentos. */
    static String chaveNome(String nome) {
        String semAcentos = Normalizer.normalize(nome.strip(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return semAcentos.toLowerCase(Locale.ROOT);
    }

    private static List<Rubrica> ordenadas(List<Rubrica> origem) {
        List<Rubrica> resultado = new ArrayList<>();
        for (Rubrica r : origem) {
            resultado.add(copia(r));
        }
        resultado.sort(Comparator.comparing((Rubrica r) -> chaveNome(r.getNome())));
        return List.copyOf(resultado);
    }

    private static Rubrica copia(Rubrica r) {
        return new Rubrica(r.getId(), r.getNome(), r.getTipoRubrica(), r.isAtivo());
    }
}