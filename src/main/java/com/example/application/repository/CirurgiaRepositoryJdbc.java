package com.example.application.repository;

import com.example.application.model.Cirurgia;
import com.example.application.model.SituacaoCirurgia;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class CirurgiaRepositoryJdbc implements CirurgiaRepository {
    private static final String SELECIONAR = """
        SELECT id, paciente_id, profissional_id, sala, inicio, fim, procedimento, observacoes, situacao
        FROM sprint3_cirurgia
        """;
    private final JdbcTemplate jdbc;

    public CirurgiaRepositoryJdbc(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public long proximoId() {
        return jdbc.queryForObject("SELECT nextval('sprint3_cirurgia_seq')", Long.class);
    }

    @Override
    public List<Cirurgia> listar() {
        return jdbc.query(SELECIONAR + " ORDER BY inicio, id", (linha, numero) -> restaurar(linha));
    }

    @Override
    public Optional<Cirurgia> buscarPorId(long id) {
        return jdbc.query(SELECIONAR + " WHERE id = ?", (linha, numero) -> restaurar(linha), id)
            .stream().findFirst();
    }

    @Override
    public void salvar(Cirurgia cirurgia) {
        Object[] dados = {
            cirurgia.getPacienteId(), cirurgia.getProfissionalId(), cirurgia.getSala(),
            cirurgia.getInicio(), cirurgia.getFim(), cirurgia.getProcedimento(),
            cirurgia.getObservacoes(), cirurgia.getSituacao().name(), cirurgia.getId()
        };
        int alterados = jdbc.update("""
            UPDATE sprint3_cirurgia
            SET paciente_id = ?, profissional_id = ?, sala = ?, inicio = ?, fim = ?,
                procedimento = ?, observacoes = ?, situacao = ?
            WHERE id = ?
            """, dados);
        if (alterados == 0) {
            jdbc.update("""
                INSERT INTO sprint3_cirurgia
                    (paciente_id, profissional_id, sala, inicio, fim, procedimento, observacoes, situacao, id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, dados);
        }
    }

    private static Cirurgia restaurar(ResultSet linha) throws SQLException {
        return Cirurgia.restaurar(
            linha.getLong("id"), linha.getLong("paciente_id"), linha.getLong("profissional_id"),
            linha.getString("sala"), linha.getObject("inicio", LocalDateTime.class),
            linha.getObject("fim", LocalDateTime.class), linha.getString("procedimento"),
            linha.getString("observacoes"), SituacaoCirurgia.valueOf(linha.getString("situacao"))
        );
    }
}
