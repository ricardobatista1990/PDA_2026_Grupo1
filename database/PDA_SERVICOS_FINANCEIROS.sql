-- MySQL 8. Seleciona a base do projeto no Workbench e executa o ficheiro inteiro.
-- A rubrica mantém o ID 16, o tipo e o estado. As referências em movimento,
-- linha_orcamento e cae_rubrica continuam a apontar para o mesmo ID.
SET NAMES utf8mb4;

-- A tabela de categorias CAE é opcional. Se existir, a mesma instrução
-- atualiza apenas as cinco correspondências originais do catálogo.
SET @tem_cae_categoria = EXISTS (
    SELECT 1 FROM information_schema.tables
    WHERE table_schema = DATABASE() AND table_name = 'cae_categoria'
);

-- A comparação binária preserva também alterações de maiúsculas e acentos.
-- A pesquisa de conflitos usa a mesma comparação da chave única de rubrica.nome.
SET @original = CAST('Poupança' AS BINARY);
SET @novo_nome = 'Serviços financeiros';
SET @comando = CONCAT(
    'UPDATE rubrica r
     JOIN tipo_rubrica t ON t.id = r.tipo_rubrica_id
     LEFT JOIN rubrica outra ON outra.nome = ''Serviços financeiros'' AND outra.id <> r.id ',
    IF(@tem_cae_categoria,
       'LEFT JOIN cae_categoria c
            ON c.cae IN (''64310'', ''64320'', ''65300'', ''66120'', ''66300'')
           AND CAST(c.categoria AS BINARY) = @original ', ''),
    'SET r.nome = @novo_nome, r.categoria = @novo_nome',
    IF(@tem_cae_categoria, ', c.categoria = @novo_nome', ''),
    ' WHERE r.id = 16 AND r.tipo_rubrica_id = 2
        AND t.designacao IN (''Despesa'', ''Gasto'')
        AND CAST(r.nome AS BINARY) = @original
        AND CAST(r.categoria AS BINARY) = @original
        AND outra.id IS NULL'
);
PREPARE migracao FROM @comando;
EXECUTE migracao;
SET @alteradas = ROW_COUNT();
DEALLOCATE PREPARE migracao;

-- Ao repetir, o total de linhas alteradas deve ser zero.
SELECT DATABASE() AS base, @alteradas AS linhas_alteradas, r.id, r.nome, r.categoria, r.ativo
FROM rubrica r WHERE r.id = 16;
