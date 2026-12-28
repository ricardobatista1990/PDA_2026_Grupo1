CREATE TABLE tipo_utilizador (
    id BIGINT PRIMARY KEY, designacao VARCHAR(25) NOT NULL,
    descricao VARCHAR(255) NOT NULL, ativo BOOLEAN NOT NULL
);
CREATE TABLE papel_agregado (
    id BIGINT PRIMARY KEY, designacao VARCHAR(50) NOT NULL, descricao VARCHAR(255) NOT NULL
);
CREATE TABLE estado_participacao (
    id BIGINT PRIMARY KEY, designacao VARCHAR(50) NOT NULL, descricao VARCHAR(255) NOT NULL
);
CREATE TABLE agregado (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, nome VARCHAR(100) NOT NULL,
    data_criacao TIMESTAMP NOT NULL, ativo BOOLEAN NOT NULL
);
CREATE TABLE utilizador (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tipo_utilizador_id BIGINT NOT NULL REFERENCES tipo_utilizador(id),
    agregado_pessoal_id BIGINT UNIQUE REFERENCES agregado(id),
    nome VARCHAR(100) NOT NULL, email VARCHAR(255) NOT NULL UNIQUE,
    nif VARCHAR(9), palavra_passe VARCHAR(255) NOT NULL,
    data_registo TIMESTAMP NOT NULL, ultimo_login TIMESTAMP, tentativas_falhadas INT NOT NULL,
    bloqueado BOOLEAN NOT NULL, data_bloqueio TIMESTAMP, ativo BOOLEAN NOT NULL,
    bloqueio_administrativo BOOLEAN NOT NULL DEFAULT FALSE, bloqueio_temporario_ate TIMESTAMP
);
CREATE TABLE aviso_utilizador (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, utilizador_id BIGINT NOT NULL REFERENCES utilizador(id),
    criado_em TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, mensagem TEXT NOT NULL
);
CREATE INDEX ix_aviso_utilizador ON aviso_utilizador(utilizador_id, id);
CREATE TABLE estado_convite (
    id BIGINT PRIMARY KEY, designacao VARCHAR(50) NOT NULL,
    descricao VARCHAR(255) NOT NULL, ativo BOOLEAN NOT NULL
);
CREATE TABLE convite (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, agregado_id BIGINT NOT NULL REFERENCES agregado(id),
    tipo_utilizador_id BIGINT NOT NULL REFERENCES tipo_utilizador(id),
    estado_convite_id BIGINT NOT NULL REFERENCES estado_convite(id),
    email VARCHAR(255) NOT NULL, data_envio TIMESTAMP NOT NULL, data_resposta TIMESTAMP
);
CREATE TABLE tipo_trabalhador (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, designacao VARCHAR(100) NOT NULL UNIQUE, descricao VARCHAR(255) NOT NULL
);
CREATE TABLE membro (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, utilizador_id BIGINT NOT NULL REFERENCES utilizador(id),
    agregado_id BIGINT NOT NULL REFERENCES agregado(id), papel_agregado_id BIGINT NOT NULL REFERENCES papel_agregado(id),
    estado_participacao_id BIGINT NOT NULL REFERENCES estado_participacao(id),
    convite_id BIGINT UNIQUE REFERENCES convite(id), tipo_trabalhador_id BIGINT REFERENCES tipo_trabalhador(id),
    rendimento_mensal DECIMAL(12,2), data_entrada TIMESTAMP NOT NULL, data_saida TIMESTAMP
);
CREATE TABLE codigo_recuperacao (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, utilizador_id BIGINT NOT NULL REFERENCES utilizador(id),
    codigo VARCHAR(255) NOT NULL, data_expiracao TIMESTAMP NOT NULL,
    usado BOOLEAN NOT NULL, ativo BOOLEAN NOT NULL, tentativas_falhadas INT NOT NULL DEFAULT 0
);
CREATE TABLE tipo_rubrica (
    id BIGINT PRIMARY KEY, designacao VARCHAR(50) NOT NULL, descricao VARCHAR(255) NOT NULL
);
CREATE TABLE rubrica (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, tipo_rubrica_id BIGINT NOT NULL REFERENCES tipo_rubrica(id),
    nome VARCHAR(255) NOT NULL UNIQUE, categoria VARCHAR(50) NOT NULL, ativo BOOLEAN NOT NULL
);
CREATE TABLE categoria_ajuda (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, nome VARCHAR(100) NOT NULL,
    categoria_pai_id BIGINT REFERENCES categoria_ajuda(id), ativo BOOLEAN NOT NULL
);
CREATE TABLE pergunta_frequente (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, categoria_ajuda_id BIGINT NOT NULL REFERENCES categoria_ajuda(id),
    pergunta VARCHAR(500) NOT NULL, resposta TEXT NOT NULL, ativo BOOLEAN NOT NULL
);
CREATE TABLE orcamento_anual (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, agregado_id BIGINT NOT NULL REFERENCES agregado(id),
    ano INT NOT NULL, data_confirmacao TIMESTAMP, data_fecho TIMESTAMP, ativo BOOLEAN NOT NULL,
    UNIQUE (agregado_id, ano)
);
CREATE TABLE objetivo_poupanca (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, orcamento_anual_id BIGINT NOT NULL REFERENCES orcamento_anual(id),
    descricao VARCHAR(255) NOT NULL, valor_alvo DECIMAL(12,2) NOT NULL, prazo DATE NOT NULL, ativo BOOLEAN NOT NULL
);
CREATE TABLE linha_orcamento (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, orcamento_anual_id BIGINT NOT NULL REFERENCES orcamento_anual(id) ON DELETE CASCADE,
    rubrica_id BIGINT NOT NULL REFERENCES rubrica(id), valor_previsto DECIMAL(12,2) NOT NULL,
    percentagem_rendimento DECIMAL(8,2), UNIQUE (orcamento_anual_id, rubrica_id)
);
CREATE TABLE fecho_mensal (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, agregado_id BIGINT NOT NULL REFERENCES agregado(id),
    ano INT NOT NULL, mes INT NOT NULL, data_fecho TIMESTAMP NOT NULL, data_reabertura TIMESTAMP,
    CONSTRAINT uq_fecho_agregado_ano_mes UNIQUE (agregado_id, ano, mes)
);
CREATE TABLE configuracao_alertas (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, membro_id BIGINT NOT NULL UNIQUE REFERENCES membro(id),
    limiar_aviso INT NOT NULL, limiar_excesso INT NOT NULL, ativo BOOLEAN NOT NULL
);
CREATE TABLE periodicidade (
    id BIGINT PRIMARY KEY, designacao VARCHAR(50) NOT NULL, descricao VARCHAR(255) NOT NULL, numero_dias INT NOT NULL
);
CREATE TABLE despesa_recorrente (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, periodicidade_id BIGINT NOT NULL REFERENCES periodicidade(id),
    data_inicio DATE NOT NULL, data_fim DATE NOT NULL, ativa BOOLEAN NOT NULL
);
CREATE TABLE fornecedor (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, nif VARCHAR(20) NOT NULL UNIQUE,
    denominacao VARCHAR(255) NOT NULL, cae VARCHAR(10) NOT NULL,
    validado BOOLEAN NOT NULL DEFAULT FALSE, validado_por_id BIGINT REFERENCES utilizador(id),
    ativo BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE movimento (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, utilizador_id BIGINT NOT NULL REFERENCES utilizador(id),
    agregado_id BIGINT NOT NULL REFERENCES agregado(id), rubrica_id BIGINT NOT NULL REFERENCES rubrica(id),
    fornecedor_id BIGINT REFERENCES fornecedor(id), despesa_recorrente_id BIGINT REFERENCES despesa_recorrente(id),
    fecho_mensal_id BIGINT REFERENCES fecho_mensal(id), valor DECIMAL(12,2) NOT NULL,
    data_documento DATE NOT NULL, data_registo TIMESTAMP NOT NULL, descricao VARCHAR(255) NOT NULL,
    nome_comercial VARCHAR(255), necessario BOOLEAN NOT NULL, visivel BOOLEAN NOT NULL, ativo BOOLEAN NOT NULL,
    nota TEXT
);
CREATE TABLE documento_pdf (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    movimento_id BIGINT NOT NULL UNIQUE REFERENCES movimento(id),
    nome_ficheiro VARCHAR(255) NOT NULL, caminho VARCHAR(500) NOT NULL
);
CREATE TABLE cae_categoria (
    cae CHAR(5) PRIMARY KEY,
    categoria VARCHAR(100) NOT NULL
);
INSERT INTO cae_categoria (cae, categoria) VALUES
    ('01111','Alimentação'), ('47111','Alimentação'), ('56111','Alimentação'),
    ('47191','Compras'), ('47121','Compras'), ('47401','Compras'),
    ('46510','Compras'), ('47730','Saúde');

CREATE TABLE cae_rubrica (
    cae CHAR(5) PRIMARY KEY,
    rubrica_id BIGINT NOT NULL REFERENCES rubrica(id)
);

CREATE TABLE documento_pdf_conteudo (
    documento_pdf_id BIGINT PRIMARY KEY REFERENCES documento_pdf(id) ON DELETE CASCADE,
    conteudo BLOB NOT NULL
);

CREATE TABLE motivo_justificacao (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, designacao VARCHAR(100) NOT NULL UNIQUE, descricao VARCHAR(255) NOT NULL
);
CREATE TABLE justificacao (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, movimento_id BIGINT NOT NULL REFERENCES movimento(id),
    motivo_justificacao_id BIGINT NOT NULL REFERENCES motivo_justificacao(id),
    nota TEXT, data TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE estado_despesa_dividida (
    id BIGINT PRIMARY KEY, designacao VARCHAR(100) NOT NULL UNIQUE, descricao VARCHAR(255) NOT NULL
);
CREATE TABLE despesa_dividida (
    id BIGINT AUTO_INCREMENT PRIMARY KEY, movimento_id BIGINT NOT NULL REFERENCES movimento(id),
    utilizador_id BIGINT NOT NULL REFERENCES utilizador(id),
    estado_despesa_dividida_id BIGINT NOT NULL REFERENCES estado_despesa_dividida(id),
    percentagem DECIMAL(5,2) NOT NULL, valor DECIMAL(12,2) NOT NULL, UNIQUE (movimento_id, utilizador_id)
);
INSERT INTO estado_despesa_dividida VALUES
    (71, 'Pendente', 'Pendente'), (72, 'Aprovada', 'Aprovada'), (73, 'Rejeitada', 'Rejeitada');
INSERT INTO periodicidade VALUES (61, 'Mensal', 'Mensal', 30);
INSERT INTO tipo_rubrica VALUES (51, 'Despesa', 'Despesa'), (52, 'Rendimento', 'Rendimento');
INSERT INTO tipo_utilizador VALUES
    (11, 'Adulto', 'Adulto', TRUE), (12, 'Crianca', 'Criança', TRUE), (13, 'Administrador', 'Administrador', TRUE);
INSERT INTO papel_agregado VALUES (21, 'Gestor', 'Gestor'), (22, 'Membro', 'Membro'), (23, 'Crianca', 'Criança');
INSERT INTO estado_participacao VALUES
    (31, 'Ativa', 'Ativa'), (32, 'Saiu', 'Saiu'), (33, 'Removido', 'Removido'), (34, 'Pendente', 'Pendente'),
    (35, 'Rejeitada', 'Rejeitada');
INSERT INTO estado_convite VALUES
    (41, 'Pendente', 'Pendente', TRUE), (42, 'Aceite', 'Aceite', TRUE), (43, 'Recusado', 'Recusado', TRUE),
    (44, 'Cancelado', 'Cancelado', TRUE), (45, 'Expirado', 'Expirado', TRUE);
