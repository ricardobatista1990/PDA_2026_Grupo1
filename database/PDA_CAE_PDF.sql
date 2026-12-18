-- MySQL 8. No Workbench, seleciona a base do projeto e executa o ficheiro inteiro.
-- Não apaga registos, não copia ficheiros locais e não altera as associações já configuradas.
-- As chaves usam o mesmo tipo dos IDs da instalação selecionada.
SET NAMES utf8mb4;
SET @rubrica_tipo = (SELECT COLUMN_TYPE FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'rubrica' AND column_name = 'id');
SET @pdf_tipo = (SELECT COLUMN_TYPE FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'documento_pdf' AND column_name = 'id');

SET @ddl = CONCAT('CREATE TABLE IF NOT EXISTS cae_rubrica (
    cae CHAR(5) NOT NULL PRIMARY KEY,
    rubrica_id ', @rubrica_tipo, ' NOT NULL,
    FOREIGN KEY (rubrica_id) REFERENCES rubrica(id)
) ENGINE=InnoDB');
PREPARE migracao FROM @ddl;
EXECUTE migracao;
DEALLOCATE PREPARE migracao;

SET @ddl = CONCAT('CREATE TABLE IF NOT EXISTS documento_pdf_conteudo (
    documento_pdf_id ', @pdf_tipo, ' NOT NULL PRIMARY KEY,
    conteudo MEDIUMBLOB NOT NULL,
    FOREIGN KEY (documento_pdf_id) REFERENCES documento_pdf(id) ON DELETE CASCADE
) ENGINE=InnoDB');
PREPARE migracao FROM @ddl;
EXECUTE migracao;
DEALLOCATE PREPARE migracao;

-- CAE Rev. 4, Decreto-Lei 9/2025. As rubricas são sugestões para o catálogo da Margem.
-- https://diariodarepublica.pt/dr/detalhe/decreto-lei/9-2025-907097147
INSERT INTO cae_rubrica (cae, rubrica_id)
SELECT mapa.cae, r.id
FROM (
    SELECT '47111' AS cae, 'Supermercado' AS nome
    UNION ALL SELECT '47112', 'Supermercado'
    UNION ALL SELECT '47114', 'Supermercado'
    UNION ALL SELECT '56111', 'Restaurantes'
    UNION ALL SELECT '56112', 'Restaurantes'
    UNION ALL SELECT '56113', 'Restaurantes'
    UNION ALL SELECT '56114', 'Restaurantes'
    UNION ALL SELECT '56115', 'Restaurantes'
    UNION ALL SELECT '56116', 'Restaurantes'
    UNION ALL SELECT '56117', 'Restaurantes'
    UNION ALL SELECT '47730', 'Saúde e farmácia'
    UNION ALL SELECT '47300', 'Combustível'
    UNION ALL SELECT '95310', 'Manutenção automóvel'
    UNION ALL SELECT '35151', 'Eletricidade'
    UNION ALL SELECT '35230', 'Gás'
    UNION ALL SELECT '36002', 'Água'
    UNION ALL SELECT '49311', 'Transportes públicos'
    UNION ALL SELECT '49312', 'Transportes públicos'
    UNION ALL SELECT '47711', 'Roupa e calçado'
    UNION ALL SELECT '47712', 'Roupa e calçado'
    UNION ALL SELECT '47721', 'Roupa e calçado'
) mapa
JOIN rubrica r ON r.nome = mapa.nome AND r.ativo = TRUE
JOIN tipo_rubrica t ON t.id = r.tipo_rubrica_id AND t.designacao IN ('Gasto', 'Despesa')
LEFT JOIN cae_rubrica atual ON atual.cae = mapa.cae
WHERE atual.cae IS NULL;

SELECT DATABASE() AS base, (SELECT COUNT(*) FROM cae_rubrica) AS correspondencias,
       (SELECT COUNT(*) FROM documento_pdf_conteudo) AS pdf_guardados;
SELECT m.cae, r.nome AS rubrica FROM cae_rubrica m JOIN rubrica r ON r.id = m.rubrica_id ORDER BY m.cae;
