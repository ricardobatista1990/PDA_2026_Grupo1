-- No Workbench, selecionar a base do projeto e executar o ficheiro inteiro.
-- Adiciona apenas a rubrica em falta. Não modifica movimentos nem rubricas existentes.
SET NAMES utf8mb4;
INSERT INTO rubrica (tipo_rubrica_id, nome, categoria, ativo)
SELECT t.id, 'Outras compras', 'Compras', TRUE
FROM tipo_rubrica t
WHERE t.designacao IN ('Despesa', 'Gasto')
  AND NOT EXISTS (SELECT 1 FROM rubrica r WHERE r.nome IN ('Outras compras', 'Compras'))
ORDER BY t.id
LIMIT 1;

SELECT r.nome, r.categoria, t.designacao AS tipo, r.ativo
FROM rubrica r JOIN tipo_rubrica t ON t.id = r.tipo_rubrica_id
WHERE r.nome IN ('Outras compras', 'Compras');
