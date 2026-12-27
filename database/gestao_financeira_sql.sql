-- =====================================================================
-- Aplicacao de Gestao Financeira Pessoal - Base de dados (PK1-PK9)
-- Gerado a partir do DER em notacao UML (versao corrigida, alinhada com o relatorio v11)
-- SGBD alvo: MySQL 8.0.16+ (CHECK so e aplicado a partir desta versao)
-- Versao atualizada apos a Reuniao 9 (ver documento 'Reuniao 9 - Alteracoes a base de dados').
-- Instalacao inicial em base vazia. Nao executar sobre uma base com dados.
-- Para atualizar apenas as notas e os avisos de uma base anterior, usar PDA_D08_D10.sql.
-- Convencoes: tabelas e colunas em snake_case sem acentos; PK = id INT UNSIGNED AUTO_INCREMENT;
--             FK deduzidas das associacoes (o DER omite as chaves estrangeiras);
--             eliminacao logica atraves de 'ativo' (RN-12), por isso nao ha ON DELETE CASCADE
--             exceto nas duas composicoes do DER (orcamento_anual->linha_orcamento, movimento->despesa_dividida).
-- =====================================================================
CREATE DATABASE IF NOT EXISTS gestao_financeira CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE gestao_financeira;
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- Tipos de utilizador (Administrador, Adulto, Crianca)
CREATE TABLE tipo_utilizador (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    designacao VARCHAR(100) NOT NULL,
    descricao VARCHAR(255) NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_tipo_utilizador_designacao UNIQUE (designacao)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Tipo de trabalhador do membro
CREATE TABLE tipo_trabalhador (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    designacao VARCHAR(100) NOT NULL,
    descricao VARCHAR(255) NOT NULL,
    CONSTRAINT uq_tipo_trabalhador_designacao UNIQUE (designacao)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Periodicidade das despesas recorrentes
CREATE TABLE periodicidade (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    designacao VARCHAR(100) NOT NULL,
    descricao VARCHAR(255) NOT NULL,
    numero_dias INT UNSIGNED NOT NULL,              -- intervalo em dias entre ocorrencias (evita valores 'hardcoded' no codigo)
    CONSTRAINT uq_periodicidade_designacao UNIQUE (designacao),
    CONSTRAINT ck_periodicidade_dias CHECK (numero_dias > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Estado de uma parte de despesa dividida
CREATE TABLE estado_despesa_dividida (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    designacao VARCHAR(100) NOT NULL,
    descricao VARCHAR(255) NOT NULL,
    CONSTRAINT uq_estado_despesa_dividida_designacao UNIQUE (designacao)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Motivos pre-definidos de justificacao
CREATE TABLE motivo_justificacao (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    designacao VARCHAR(100) NOT NULL,
    descricao VARCHAR(255) NOT NULL,
    CONSTRAINT uq_motivo_justificacao_designacao UNIQUE (designacao)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Estado de um convite
CREATE TABLE estado_convite (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    designacao VARCHAR(100) NOT NULL,
    descricao VARCHAR(255) NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_estado_convite_designacao UNIQUE (designacao)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Papel do membro no agregado
CREATE TABLE papel_agregado (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    designacao VARCHAR(100) NOT NULL,
    descricao VARCHAR(255) NOT NULL,
    CONSTRAINT uq_papel_agregado_designacao UNIQUE (designacao)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Estado da participacao do membro no agregado
CREATE TABLE estado_participacao (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    designacao VARCHAR(100) NOT NULL,
    descricao VARCHAR(255) NOT NULL,
    CONSTRAINT uq_estado_participacao_designacao UNIQUE (designacao)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Tipo de rubrica (rendimento/despesa)
CREATE TABLE tipo_rubrica (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    designacao VARCHAR(100) NOT NULL,
    descricao VARCHAR(255) NOT NULL,
    CONSTRAINT uq_tipo_rubrica_designacao UNIQUE (designacao)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Tipo de notificacao
CREATE TABLE tipo_notificacao (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    designacao VARCHAR(100) NOT NULL,
    descricao VARCHAR(255) NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_tipo_notificacao_designacao UNIQUE (designacao)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Conta de utilizador
CREATE TABLE utilizador (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    tipo_utilizador_id INT UNSIGNED NOT NULL,
    nome VARCHAR(100) NOT NULL,
    email VARCHAR(255) NOT NULL,
    nif VARCHAR(9) NULL,                            -- dado fiscal (9 digitos); opcional, p.ex. nao se exige a criancas
    palavra_passe VARCHAR(255) NOT NULL,            -- guardar sempre o HASH (ex.: bcrypt/Argon2), nunca texto simples
    data_registo DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ultimo_login DATETIME NULL,                     -- substitui a tabela sessao (rastreabilidade do ultimo acesso)
    tentativas_falhadas INT NOT NULL DEFAULT 0,
    bloqueado BOOLEAN NOT NULL DEFAULT FALSE,
    data_bloqueio DATETIME NULL,
    bloqueio_administrativo BOOLEAN NOT NULL DEFAULT FALSE,
    bloqueio_temporario_ate DATETIME NULL,
    agregado_pessoal_id INT UNSIGNED NULL,
    CONSTRAINT uq_utilizador_agregado_pessoal UNIQUE (agregado_pessoal_id),
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_utilizador_email UNIQUE (email),
    CONSTRAINT ck_utilizador_tentativas CHECK (tentativas_falhadas >= 0),
    CONSTRAINT ck_utilizador_nif CHECK (nif IS NULL OR nif REGEXP '^[0-9]{9}$'),
    CONSTRAINT fk_utilizador_tipo FOREIGN KEY (tipo_utilizador_id) REFERENCES tipo_utilizador (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Historico de avisos de cada utilizador (D08)
CREATE TABLE aviso_utilizador (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    utilizador_id INT UNSIGNED NOT NULL,
    criado_em DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    mensagem TEXT NOT NULL,
    FOREIGN KEY (utilizador_id) REFERENCES utilizador(id),
    INDEX ix_aviso_utilizador (utilizador_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Codigo de recuperacao de palavra-passe
CREATE TABLE codigo_recuperacao (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    utilizador_id INT UNSIGNED NOT NULL,
    codigo VARCHAR(255) NOT NULL,                   -- guardar o hash do codigo enviado por e-mail
    data_expiracao DATETIME NOT NULL,
    usado BOOLEAN NOT NULL DEFAULT FALSE,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    tentativas_falhadas INT NOT NULL DEFAULT 0,
    CONSTRAINT ck_codigo_recuperacao_tentativas CHECK (tentativas_falhadas >= 0),
    CONSTRAINT fk_codrec_utilizador FOREIGN KEY (utilizador_id) REFERENCES utilizador (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Rubrica de sistema
CREATE TABLE rubrica (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    tipo_rubrica_id INT UNSIGNED NOT NULL,
    nome VARCHAR(100) NOT NULL,
    categoria VARCHAR(100) NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_rubrica_nome UNIQUE (nome),
    CONSTRAINT fk_rubrica_tipo FOREIGN KEY (tipo_rubrica_id) REFERENCES tipo_rubrica (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Agregado de pessoas
CREATE TABLE agregado (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    nome VARCHAR(100) NOT NULL,
    data_criacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ativo BOOLEAN NOT NULL DEFAULT TRUE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Convite para o agregado
CREATE TABLE convite (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    agregado_id INT UNSIGNED NOT NULL,
    tipo_utilizador_id INT UNSIGNED NOT NULL,       -- adulto ou crianca
    estado_convite_id INT UNSIGNED NOT NULL,
    email VARCHAR(255) NOT NULL,
    data_envio DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    data_resposta DATETIME NULL,
    CONSTRAINT fk_convite_agregado FOREIGN KEY (agregado_id) REFERENCES agregado (id),
    CONSTRAINT fk_convite_tipo FOREIGN KEY (tipo_utilizador_id) REFERENCES tipo_utilizador (id),
    CONSTRAINT fk_convite_estado FOREIGN KEY (estado_convite_id) REFERENCES estado_convite (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Classe de associacao Utilizador <-> Agregado (participacao)
CREATE TABLE membro (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    utilizador_id INT UNSIGNED NOT NULL,
    agregado_id INT UNSIGNED NOT NULL,
    papel_agregado_id INT UNSIGNED NOT NULL,
    estado_participacao_id INT UNSIGNED NOT NULL,
    convite_id INT UNSIGNED NULL,                   -- 0..1 (quem cria o agregado ou e crianca entra sem convite)
    tipo_trabalhador_id INT UNSIGNED NULL,          -- vem do antigo perfil_membro; opcional (ex.: criancas)
    rendimento_mensal DECIMAL(12,2) NULL,           -- vem do antigo perfil_membro; opcional (ex.: criancas)
    data_entrada DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    data_saida DATETIME NULL,
    CONSTRAINT uq_membro_convite UNIQUE (convite_id),            -- um convite da origem a no maximo um membro
    CONSTRAINT ck_membro_datas CHECK (data_saida IS NULL OR data_saida >= data_entrada),
    CONSTRAINT ck_membro_rendimento CHECK (rendimento_mensal IS NULL OR rendimento_mensal >= 0),
    CONSTRAINT fk_membro_utilizador FOREIGN KEY (utilizador_id) REFERENCES utilizador (id),
    CONSTRAINT fk_membro_agregado FOREIGN KEY (agregado_id) REFERENCES agregado (id),
    CONSTRAINT fk_membro_papel FOREIGN KEY (papel_agregado_id) REFERENCES papel_agregado (id),
    CONSTRAINT fk_membro_estado FOREIGN KEY (estado_participacao_id) REFERENCES estado_participacao (id),
    CONSTRAINT fk_membro_convite FOREIGN KEY (convite_id) REFERENCES convite (id),
    CONSTRAINT fk_membro_tipo_trab FOREIGN KEY (tipo_trabalhador_id) REFERENCES tipo_trabalhador (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Limiares do semaforo (80% / 100% por defeito) - por membro, ou seja, por agregado em que a pessoa participa
CREATE TABLE configuracao_alertas (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    membro_id INT UNSIGNED NOT NULL,
    limiar_aviso INT NOT NULL DEFAULT 80,
    limiar_excesso INT NOT NULL DEFAULT 100,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_confalertas_membro UNIQUE (membro_id), -- multiplicidade 0..1
    CONSTRAINT ck_confalertas_limiares CHECK (limiar_aviso > 0 AND limiar_aviso < limiar_excesso),
    CONSTRAINT fk_confalertas_membro FOREIGN KEY (membro_id) REFERENCES membro (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Orcamento anual do agregado
CREATE TABLE orcamento_anual (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    agregado_id INT UNSIGNED NOT NULL,
    ano INT NOT NULL,
    data_confirmacao DATETIME NULL,
    data_fecho DATETIME NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_orcamento_agregado_ano UNIQUE (agregado_id, ano),   -- um orcamento por ano
    CONSTRAINT ck_orcamento_ano CHECK (ano BETWEEN 2000 AND 2100),
    CONSTRAINT fk_orcamento_agregado FOREIGN KEY (agregado_id) REFERENCES agregado (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Linha do orcamento (valor ANUAL previsto por rubrica) - composicao; a divisao mensal (valor/12) e apenas visual, feita pela aplicacao
CREATE TABLE linha_orcamento (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    orcamento_anual_id INT UNSIGNED NOT NULL,
    rubrica_id INT UNSIGNED NOT NULL,
    valor_previsto DECIMAL(12,2) NOT NULL,          -- valor anual da rubrica
    percentagem_rendimento DECIMAL(5,2) NULL,
    CONSTRAINT uq_linha_orc_rubrica UNIQUE (orcamento_anual_id, rubrica_id),
    CONSTRAINT ck_linha_valor CHECK (valor_previsto >= 0),
    CONSTRAINT ck_linha_pct CHECK (percentagem_rendimento IS NULL OR percentagem_rendimento BETWEEN 0 AND 100),
    CONSTRAINT fk_linha_orcamento FOREIGN KEY (orcamento_anual_id) REFERENCES orcamento_anual (id) ON DELETE CASCADE,  -- composicao
    CONSTRAINT fk_linha_rubrica FOREIGN KEY (rubrica_id) REFERENCES rubrica (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Fecho mensal de um agregado. O fecho incide sobre os MOVIMENTOS do mes (RN-10), por isso liga-se ao agregado
-- (e, atraves de movimento.fecho_mensal_id, aos movimentos que bloqueia) e nao ao orcamento anual.
-- Movimento bloqueado = movimento.fecho_mensal_id preenchido e fecho_mensal.data_reabertura IS NULL.
CREATE TABLE fecho_mensal (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    agregado_id INT UNSIGNED NOT NULL,
    ano INT NOT NULL,
    mes INT NOT NULL,
    data_fecho DATETIME NOT NULL,
    data_reabertura DATETIME NULL,
    CONSTRAINT uq_fecho_agregado_ano_mes UNIQUE (agregado_id, ano, mes),
    CONSTRAINT ck_fecho_ano CHECK (ano BETWEEN 2000 AND 2100),
    CONSTRAINT ck_fecho_mes CHECK (mes BETWEEN 1 AND 12),
    CONSTRAINT ck_fecho_datas CHECK (data_reabertura IS NULL OR data_reabertura >= data_fecho),
    CONSTRAINT fk_fecho_agregado FOREIGN KEY (agregado_id) REFERENCES agregado (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Objetivo de poupanca (SMART)
CREATE TABLE objetivo_poupanca (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    orcamento_anual_id INT UNSIGNED NOT NULL,
    descricao VARCHAR(255) NOT NULL,
    valor_alvo DECIMAL(12,2) NOT NULL,
    prazo DATE NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_objetivo_valor CHECK (valor_alvo > 0),
    CONSTRAINT fk_objetivo_orcamento FOREIGN KEY (orcamento_anual_id) REFERENCES orcamento_anual (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Fornecedor / cache de NIF consultados
CREATE TABLE fornecedor (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    nif VARCHAR(20) NOT NULL,
    denominacao VARCHAR(255) NOT NULL,
    cae VARCHAR(10) NOT NULL,
    validado BOOLEAN NOT NULL DEFAULT FALSE,
    validado_por_id INT UNSIGNED NULL,              -- Administrador que validou manualmente; NULL = nao validado ou validado pela API
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_fornecedor_nif UNIQUE (nif),
    CONSTRAINT fk_fornecedor_validador FOREIGN KEY (validado_por_id) REFERENCES utilizador (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Serie de despesas recorrentes
CREATE TABLE despesa_recorrente (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    periodicidade_id INT UNSIGNED NOT NULL,
    data_inicio DATE NOT NULL,
    data_fim DATE NOT NULL,
    ativa BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_recorrente_datas CHECK (data_fim >= data_inicio),
    CONSTRAINT fk_recorrente_periodicidade FOREIGN KEY (periodicidade_id) REFERENCES periodicidade (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Movimento (ganho ou despesa real)
CREATE TABLE movimento (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    utilizador_id INT UNSIGNED NOT NULL,
    agregado_id INT UNSIGNED NOT NULL,
    rubrica_id INT UNSIGNED NOT NULL,
    fornecedor_id INT UNSIGNED NULL,
    despesa_recorrente_id INT UNSIGNED NULL,
    fecho_mensal_id INT UNSIGNED NULL,              -- preenchido quando o mes do movimento e fechado
    valor DECIMAL(12,2) NOT NULL,
    data_documento DATE NOT NULL,
    data_registo DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    descricao VARCHAR(255) NOT NULL,
    nome_comercial VARCHAR(255) NULL,               -- nome do estabelecimento, dado pelo utilizador (varia por compra; o NIF do fornecedor e partilhado)
    necessario BOOLEAN NOT NULL,
    visivel BOOLEAN NOT NULL DEFAULT TRUE,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    nota TEXT NULL,                               -- D10, independente da justificacao de excesso
    CONSTRAINT ck_movimento_valor CHECK (valor > 0),             -- RN-09
    CONSTRAINT fk_movimento_utilizador FOREIGN KEY (utilizador_id) REFERENCES utilizador (id),
    CONSTRAINT fk_movimento_agregado FOREIGN KEY (agregado_id) REFERENCES agregado (id),
    CONSTRAINT fk_movimento_rubrica FOREIGN KEY (rubrica_id) REFERENCES rubrica (id),
    CONSTRAINT fk_movimento_fornecedor FOREIGN KEY (fornecedor_id) REFERENCES fornecedor (id),
    CONSTRAINT fk_movimento_recorrente FOREIGN KEY (despesa_recorrente_id) REFERENCES despesa_recorrente (id),
    CONSTRAINT fk_movimento_fecho FOREIGN KEY (fecho_mensal_id) REFERENCES fecho_mensal (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Parte de uma despesa dividida - composicao de Movimento
CREATE TABLE despesa_dividida (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    movimento_id INT UNSIGNED NOT NULL,
    utilizador_id INT UNSIGNED NOT NULL,
    estado_despesa_dividida_id INT UNSIGNED NOT NULL,
    percentagem DECIMAL(5,2) NOT NULL,
    valor DECIMAL(12,2) NOT NULL,
    CONSTRAINT uq_divida_movimento_utilizador UNIQUE (movimento_id, utilizador_id),
    CONSTRAINT ck_divida_pct CHECK (percentagem > 0 AND percentagem <= 100),
    CONSTRAINT ck_divida_valor CHECK (valor > 0),
    CONSTRAINT fk_divida_movimento FOREIGN KEY (movimento_id) REFERENCES movimento (id) ON DELETE CASCADE,  -- composicao
    CONSTRAINT fk_divida_utilizador FOREIGN KEY (utilizador_id) REFERENCES utilizador (id),
    CONSTRAINT fk_divida_estado FOREIGN KEY (estado_despesa_dividida_id) REFERENCES estado_despesa_dividida (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Justificacao de um movimento
CREATE TABLE justificacao (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    movimento_id INT UNSIGNED NOT NULL,
    motivo_justificacao_id INT UNSIGNED NOT NULL,
    nota TEXT NULL,
    data DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_justif_movimento FOREIGN KEY (movimento_id) REFERENCES movimento (id),
    CONSTRAINT fk_justif_motivo FOREIGN KEY (motivo_justificacao_id) REFERENCES motivo_justificacao (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Fatura/recibo em PDF
CREATE TABLE documento_pdf (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    movimento_id INT UNSIGNED NOT NULL,
    nome_ficheiro VARCHAR(255) NOT NULL,
    caminho VARCHAR(500) NOT NULL,
    CONSTRAINT uq_docpdf_movimento UNIQUE (movimento_id),        -- multiplicidade 0..1
    CONSTRAINT fk_docpdf_movimento FOREIGN KEY (movimento_id) REFERENCES movimento (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Template de notificacao
CREATE TABLE template_notificacao (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    tipo_notificacao_id INT UNSIGNED NOT NULL,
    assunto VARCHAR(255) NOT NULL,
    conteudo TEXT NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_template_tipo FOREIGN KEY (tipo_notificacao_id) REFERENCES tipo_notificacao (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Configuracao do servico de e-mail
CREATE TABLE configuracao_servico_email (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    servidor VARCHAR(255) NOT NULL,
    porta INT NOT NULL,
    metodo_autenticacao VARCHAR(50) NOT NULL,
    metodo_encriptacao VARCHAR(50) NOT NULL,
    utilizador VARCHAR(255) NOT NULL,
    palavra_passe VARCHAR(255) NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_email_porta CHECK (porta BETWEEN 1 AND 65535)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Configuracao de APIs externas (ex.: nif.pt)
CREATE TABLE configuracao_api (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    nome VARCHAR(100) NOT NULL,
    url VARCHAR(500) NOT NULL,
    chave VARCHAR(255) NOT NULL,
    segredo VARCHAR(255) NULL,
    limite_pedidos INT NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_api_nome UNIQUE (nome),
    CONSTRAINT ck_api_limite CHECK (limite_pedidos > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Categoria de ajuda (chatbot)
CREATE TABLE categoria_ajuda (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    nome VARCHAR(100) NOT NULL,
    categoria_pai_id INT UNSIGNED NULL,             -- relacao reflexiva: NULL = categoria de topo; senao e subcategoria desta
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_categoria_pai FOREIGN KEY (categoria_pai_id) REFERENCES categoria_ajuda (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Pergunta frequente
CREATE TABLE pergunta_frequente (
    id INT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
    categoria_ajuda_id INT UNSIGNED NOT NULL,
    pergunta VARCHAR(500) NOT NULL,
    resposta TEXT NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_faq_categoria FOREIGN KEY (categoria_ajuda_id) REFERENCES categoria_ajuda (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE utilizador
    ADD CONSTRAINT fk_utilizador_agregado_pessoal FOREIGN KEY (agregado_pessoal_id) REFERENCES agregado (id);

SET FOREIGN_KEY_CHECKS = 1;

-- =====================================================================
-- INDICES DE APOIO A CONSULTAS FREQUENTES (alem dos criados pelas FK/UNIQUE)
-- =====================================================================
CREATE INDEX ix_movimento_agregado_data ON movimento (agregado_id, data_documento);
CREATE INDEX ix_movimento_rubrica ON movimento (rubrica_id);
CREATE INDEX ix_movimento_fornecedor ON movimento (fornecedor_id);
CREATE INDEX ix_movimento_recorrente ON movimento (despesa_recorrente_id);
CREATE INDEX ix_membro_utilizador ON membro (utilizador_id, agregado_id);

-- =====================================================================
-- DADOS INICIAIS DAS TABELAS DE TIPO (valores retirados do relatorio v11)
-- =====================================================================
INSERT INTO tipo_utilizador (designacao, descricao) VALUES
 ('Administrador','Mantem a aplicacao: rubricas, integracoes, utilizadores e copias de seguranca'),
 ('Adulto','Utilizador adulto (pode ser Gestor ou Membro de um agregado)'),
 ('Crianca','Menor com perfil simplificado, criado e gerido por um Gestor');

INSERT INTO tipo_trabalhador (designacao, descricao) VALUES
 ('Trabalhador por conta de outrem','Salario estavel, com grande peso de despesas fixas'),
 ('Trabalhador independente','Ganhos variaveis (ex.: recibos verdes)');

INSERT INTO periodicidade (designacao, descricao, numero_dias) VALUES
 ('Semanal','Repete-se todas as semanas',7),
 ('Quinzenal','Repete-se de 15 em 15 dias',15),
 ('Mensal','Repete-se todos os meses',30),
 ('Anual','Repete-se todos os anos',365);

INSERT INTO estado_despesa_dividida (designacao, descricao) VALUES
 ('Pendente','O membro ainda nao respondeu'),
 ('Aprovada','O membro aceitou a sua parte'),
 ('Rejeitada','O membro recusou a sua parte');

INSERT INTO motivo_justificacao (designacao, descricao) VALUES
 ('Imprevisto','Despesa inesperada'),
 ('Despesa sazonal','Despesa que ocorre numa altura especifica do ano'),
 ('Orcamento mal estimado','O valor orcamentado ficou aquem do necessario'),
 ('Gasto por impulso','Compra nao planeada'),
 ('Outro','Outro motivo (descrito na nota)');

INSERT INTO estado_convite (designacao, descricao) VALUES
 ('Pendente','Convite enviado, sem resposta'),
 ('Aceite','Convite aceite'),
 ('Recusado','Convite recusado'),
 ('Expirado','Convite sem resposta dentro do prazo'),
 ('Cancelado','Convite cancelado pelo Gestor antes de ser respondido');

INSERT INTO papel_agregado (designacao, descricao) VALUES
 ('Gestor','Cria o agregado, convida/remove membros e define orcamento e objetivos'),
 ('Membro','Adulto que regista, justifica e consulta'),
 ('Crianca','Regista apenas despesas, com dashboard simplificado');

INSERT INTO estado_participacao (designacao, descricao) VALUES
 ('Pendente','Ainda nao aceitou o orcamento anual'),
 ('Ativa','Participa no agregado'),
 ('Saiu','Saiu do agregado'),
 ('Removido','Foi removido pelo Gestor'),
 ('Rejeitada','Recusou a proposta de orcamento do agregado');

INSERT INTO tipo_rubrica (designacao, descricao) VALUES
 ('Rendimento','Rubrica de ganhos'),
 ('Despesa','Rubrica de despesas');


INSERT INTO rubrica (id, tipo_rubrica_id, nome, categoria, ativo) VALUES
 (1,2,'Renda da casa','Habitação',1),
 (2,2,'Água','Habitação',1),
 (3,2,'Eletricidade','Habitação',1),
 (4,2,'Gás','Habitação',1),
 (5,2,'Internet e telefone','Habitação',1),
 (6,2,'Supermercado','Alimentação',1),
 (7,2,'Restaurantes','Alimentação',1),
 (8,2,'Transportes públicos','Transportes',1),
 (9,2,'Combustível','Transportes',1),
 (10,2,'Manutenção automóvel','Transportes',1),
 (11,2,'Saúde e farmácia','Saúde',1),
 (12,2,'Educação','Educação',1),
 (13,2,'Roupa e calçado','Compras',1),
 (14,2,'Lazer','Lazer',1),
 (15,2,'Subscrições','Lazer',1),
 (16,2,'Serviços financeiros','Serviços financeiros',1),
 (17,2,'Outras despesas','Outros',1),
 (18,1,'Salário','Rendimento',1),
 (19,1,'Subsídio de alimentação','Rendimento',1),
 (20,1,'Trabalho independente','Rendimento',1),
 (21,1,'Rendimentos extra','Rendimento',1);

INSERT INTO categoria_ajuda (id, nome, categoria_pai_id, ativo) VALUES
 (1,'Conta e perfil',NULL,1),
 (2,'Agregados e convites',NULL,1),
 (3,'Orçamentos',NULL,1),
 (4,'Movimentos e gastos',NULL,1),
 (5,'Segurança e recuperação de conta',NULL,1);

INSERT INTO pergunta_frequente (id, categoria_ajuda_id, pergunta, resposta, ativo) VALUES
 (1,1,'Como posso criar uma conta?','Na página inicial, escolha a opção de registo e preencha os dados solicitados. Depois, inicie sessão com as credenciais criadas.',1),
 (2,2,'Como posso convidar outra pessoa para o agregado?','Na gestão do agregado, escolha a opção de convidar membro e indique o endereço de email da pessoa.',1),
 (3,2,'Como posso criar um agregado?','Depois de iniciar sessão, utilize a opção de criação de agregado e siga os passos apresentados pela aplicação.',1),
 (4,3,'Como posso definir o orçamento anual?','Aceda à área de orçamento, escolha o ano e distribua os valores pelas categorias disponíveis.',1),
 (5,4,'Como posso registar um gasto?','Na área de movimentos, escolha a opção para registar um movimento, selecione o tipo Gasto e a categoria, e preencha o valor, a data e a descrição.',1),
 (6,5,'O que devo fazer se não conseguir aceder à minha conta?','Utilize a opção de recuperação de palavra-passe e siga as instruções apresentadas pela aplicação.',1);

INSERT INTO tipo_notificacao (id, designacao, descricao, ativo) VALUES
 (1,'Convite','Notificação relacionada com convites para agregados',1),
 (2,'RecuperacaoPassword','Notificação de recuperação de palavra-passe',1),
 (3,'Orcamento','Notificação relacionada com o orçamento',1),
 (4,'Movimento','Notificação relacionada com movimentos financeiros',1);

INSERT INTO template_notificacao (id, tipo_notificacao_id, assunto, conteudo, ativo) VALUES
 (1,1,'Convite para integrar um agregado','Foi convidado para integrar um agregado. Abra a aplicação para consultar e responder ao convite.',1),
 (2,4,'Notificação de movimento','{evento} Abre a aplicação para consultar os detalhes.',1),
 (3,3,'Notificação de orçamento','Existe uma atualização relacionada com o orçamento do seu agregado. Consulte a aplicação para obter mais informações.',1),
 (4,2,'Recuperação da palavra-passe','Olá {nome}. O código de recuperação é {codigo}. É válido durante {minutos} minutos.',1),
 (8,3,'Orçamento confirmado','O orçamento de {ano} de {agregado} foi confirmado.',1),
 (9,3,'Orçamento alterado','O orçamento de {ano} de {agregado} foi alterado.',1),
 (10,3,'Orçamento desativado','O orçamento de {ano} de {agregado} foi desativado.',1);
