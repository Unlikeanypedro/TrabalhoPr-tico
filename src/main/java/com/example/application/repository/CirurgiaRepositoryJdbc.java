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

/**
 * Usa o mesmo banco das consultas. A transação e o bloqueio da agenda vêm de
 * AgendaService.alterar / reservarCirurgia, então este repositório não abre transações próprias.
 */
@Repository
public class CirurgiaRepositoryJdbc implements CirurgiaRepository {
    private static final String SELECIONAR = """
        SELECT id, paciente_id, profissional_id, sala_id, inicio, fim, area_cirurgica, descricao, situacao
        FROM sprint3_cirurgia
        """;
    private static final String OCUPA_AGENDA = " situacao IN ('AGENDADA', 'EM_ANDAMENTO') ";

    private final JdbcTemplate jdbc;

    public CirurgiaRepositoryJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long proximoId() {
        return jdbc.queryForObject("SELECT nextval('sprint3_cirurgia_seq')", Long.class);
    }

    @Override
    public List<Cirurgia> listar() {
        return jdbc.query(SELECIONAR, (linha, numero) -> restaurar(linha));
    }

    @Override
    public Optional<Cirurgia> buscarPorId(long id) {
        return jdbc.query(SELECIONAR + " WHERE id = ?", (linha, numero) -> restaurar(linha), id)
            .stream().findFirst();
    }

    @Override
    public void salvar(Cirurgia cirurgia) {
        Object[] dados = {
            cirurgia.getPacienteId(), cirurgia.getProfissionalId(), cirurgia.getSalaId(),
            cirurgia.getInicio(), cirurgia.getFim(), cirurgia.getAreaCirurgica(), cirurgia.getDescricao(),
            cirurgia.getSituacao().name(), cirurgia.getId()
        };
        int alterados = jdbc.update("""
            UPDATE sprint3_cirurgia
            SET paciente_id = ?, profissional_id = ?, sala_id = ?, inicio = ?, fim = ?,
                area_cirurgica = ?, descricao = ?, situacao = ?
            WHERE id = ?
            """, dados);
        if (alterados == 0) {
            jdbc.update("""
                INSERT INTO sprint3_cirurgia
                    (paciente_id, profissional_id, sala_id, inicio, fim, area_cirurgica, descricao, situacao, id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, dados);
        }
    }

    @Override
    public List<Cirurgia> listarOcupandoIntervalo(LocalDateTime inicio, LocalDateTime fim) {
        return jdbc.query(SELECIONAR + " WHERE" + OCUPA_AGENDA + "AND inicio < ? AND ? < fim",
            (linha, numero) -> restaurar(linha), fim, inicio);
    }

    @Override
    public boolean existeReservaNoHorario(long pacienteId, long profissionalId, LocalDateTime horario) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
            SELECT EXISTS (SELECT 1 FROM sprint3_cirurgia
                WHERE""" + OCUPA_AGENDA + """
                AND (paciente_id = ? OR profissional_id = ?) AND inicio <= ? AND ? < fim)
            """, Boolean.class, pacienteId, profissionalId, horario, horario));
    }

    @Override
    public boolean existePorSala(long salaId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM sprint3_cirurgia WHERE sala_id = ?)", Boolean.class, salaId));
    }

    @Override
    public boolean existePorProfissional(long profissionalId) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM sprint3_cirurgia WHERE profissional_id = ?)", Boolean.class, profissionalId));
    }

    private static Cirurgia restaurar(ResultSet linha) throws SQLException {
        return Cirurgia.restaurar(
            linha.getLong("id"), linha.getLong("paciente_id"), linha.getLong("profissional_id"),
            linha.getLong("sala_id"), linha.getObject("inicio", LocalDateTime.class),
            linha.getObject("fim", LocalDateTime.class), linha.getString("area_cirurgica"),
            linha.getString("descricao"), SituacaoCirurgia.valueOf(linha.getString("situacao")));
    }
}
