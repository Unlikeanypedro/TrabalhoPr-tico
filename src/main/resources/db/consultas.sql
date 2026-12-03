CREATE SEQUENCE IF NOT EXISTS sprint3_consulta_seq;

CREATE TABLE IF NOT EXISTS sprint3_controle_agenda (
    id INTEGER PRIMARY KEY
);

INSERT INTO sprint3_controle_agenda (id) VALUES (1) ON CONFLICT DO NOTHING;

CREATE TABLE IF NOT EXISTS sprint3_consulta (
    id BIGINT PRIMARY KEY,
    data_hora TIMESTAMP(6) NOT NULL,
    paciente_id BIGINT NOT NULL,
    profissional_id BIGINT NOT NULL,
    especialidade_profissional TEXT,
    motivo TEXT NOT NULL,
    tipo VARCHAR(20) NOT NULL,
    especialidade TEXT,
    prioridade VARCHAR(20),
    situacao VARCHAR(20) NOT NULL,
    observacoes TEXT NOT NULL,
    CHECK (
        (tipo = 'ROTINA' AND especialidade IS NULL AND prioridade IS NULL)
        OR (tipo = 'ESPECIALIZADA' AND especialidade IS NOT NULL AND prioridade IS NULL)
        OR (tipo = 'EMERGENCIA' AND especialidade IS NULL AND prioridade IS NOT NULL)
    )
);

CREATE INDEX IF NOT EXISTS sprint3_consulta_horario_idx ON sprint3_consulta (data_hora);
