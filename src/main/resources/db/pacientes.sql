CREATE SEQUENCE IF NOT EXISTS sprint3_paciente_seq;

CREATE TABLE IF NOT EXISTS sprint3_paciente (
    id BIGINT PRIMARY KEY,
    nome TEXT,
    cpf TEXT,
    data_nascimento DATE,
    telefone TEXT,
    email TEXT,
    logradouro TEXT,
    numero TEXT,
    bairro TEXT,
    cidade TEXT,
    uf TEXT,
    cep TEXT
);

CREATE INDEX IF NOT EXISTS sprint3_paciente_nome_idx ON sprint3_paciente (nome);
