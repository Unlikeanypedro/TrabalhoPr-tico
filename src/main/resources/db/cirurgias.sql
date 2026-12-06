CREATE SEQUENCE IF NOT EXISTS sprint3_sala_cirurgica_seq;
CREATE SEQUENCE IF NOT EXISTS sprint3_cirurgia_seq;

CREATE TABLE IF NOT EXISTS sprint3_sala_cirurgica (
    id BIGINT PRIMARY KEY,
    nome VARCHAR(100) NOT NULL
);

CREATE TABLE IF NOT EXISTS sprint3_cirurgia (
    id BIGINT PRIMARY KEY,
    paciente_id BIGINT NOT NULL,
    profissional_id BIGINT NOT NULL,
    sala_id BIGINT NOT NULL REFERENCES sprint3_sala_cirurgica (id),
    inicio TIMESTAMP(6) NOT NULL,
    fim TIMESTAMP(6) NOT NULL,
    area_cirurgica TEXT NOT NULL,
    descricao TEXT NOT NULL,
    situacao VARCHAR(20) NOT NULL,
    CHECK (fim > inicio)
);

CREATE INDEX IF NOT EXISTS sprint3_cirurgia_horario_idx ON sprint3_cirurgia (inicio, fim);
CREATE INDEX IF NOT EXISTS sprint3_cirurgia_sala_idx ON sprint3_cirurgia (sala_id);
