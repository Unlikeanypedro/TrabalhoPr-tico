CREATE SEQUENCE IF NOT EXISTS sprint3_cirurgia_seq;

CREATE TABLE IF NOT EXISTS sprint3_cirurgia (
    id BIGINT PRIMARY KEY,
    paciente_id BIGINT NOT NULL,
    profissional_id BIGINT NOT NULL,
    sala TEXT NOT NULL,
    inicio TIMESTAMP(6) NOT NULL,
    fim TIMESTAMP(6) NOT NULL,
    procedimento TEXT NOT NULL,
    observacoes TEXT NOT NULL,
    situacao VARCHAR(20) NOT NULL,
    CHECK (fim > inicio)
);

CREATE INDEX IF NOT EXISTS sprint3_cirurgia_inicio_idx ON sprint3_cirurgia (inicio);
CREATE INDEX IF NOT EXISTS sprint3_cirurgia_sala_idx ON sprint3_cirurgia (sala);
