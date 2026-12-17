-- Versão 2 para MySQL 8. Selecionar a base do projeto e executar o ficheiro inteiro.
-- D10. Cada movimento pode ter uma nota. A justificação de excesso fica separada.
SET @adicionar_nota = NOT EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'movimento' AND column_name = 'nota'
);
SET @comando = IF(@adicionar_nota, 'ALTER TABLE movimento ADD COLUMN nota TEXT NULL', 'DO 0');
PREPARE migracao FROM @comando;
EXECUTE migracao;
DEALLOCATE PREPARE migracao;

-- Só na primeira instalação da coluna, importar as notas da versão anterior, se existir.
-- Mantém a tabela antiga e evita repor notas apagadas ao repetir o script.
SET @versao_anterior = EXISTS (
    SELECT 1 FROM information_schema.tables
    WHERE table_schema = DATABASE() AND table_name = 'nota_movimento'
);
SET @comando = IF(@adicionar_nota AND @versao_anterior,
    'UPDATE movimento m JOIN nota_movimento n ON n.movimento_id = m.id SET m.nota = n.texto WHERE m.nota IS NULL',
    'DO 0');
PREPARE migracao FROM @comando;
EXECUTE migracao;
DEALLOCATE PREPARE migracao;

-- D08. O índice permite consultar o histórico por utilizador, dos avisos mais recentes aos antigos.
CREATE TABLE IF NOT EXISTS aviso_utilizador (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    utilizador_id INT UNSIGNED NOT NULL,
    criado_em DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    mensagem TEXT NOT NULL,
    FOREIGN KEY (utilizador_id) REFERENCES utilizador(id),
    INDEX ix_aviso_utilizador (utilizador_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Confirmar a base e dois valores iguais a 1.
SELECT DATABASE() AS base,
    COUNT(CASE WHEN table_name = 'movimento' AND column_name = 'nota'
        AND data_type = 'text' AND is_nullable = 'YES' THEN 1 END) AS nota_ok,
    COUNT(CASE WHEN table_name = 'aviso_utilizador'
        AND column_name IN ('id','utilizador_id','criado_em','mensagem') THEN 1 END) = 4 AS avisos_ok
FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name IN ('movimento','aviso_utilizador');
