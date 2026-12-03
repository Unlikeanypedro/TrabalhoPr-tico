package com.example.application.repository;

import com.example.application.model.AtendimentoEmergencia;
import com.example.application.model.Consulta;
import com.example.application.model.ConsultaEspecializada;
import com.example.application.model.MedicoConsulta;
import com.example.application.model.PrioridadeAtendimento;
import com.example.application.model.SituacaoConsulta;
import com.example.application.model.TipoConsulta;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class ConsultaRepositoryJdbc implements ConsultaRepository {
    private static final String SELECIONAR = """
        SELECT id, data_hora, paciente_id, profissional_id, especialidade_profissional, motivo,
               tipo, especialidade, prioridade, situacao, observacoes
        FROM sprint3_consulta
        """;

    private final JdbcTemplate jdbc;

    public ConsultaRepositoryJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long proximoId() {
        return jdbc.queryForObject("SELECT nextval('sprint3_consulta_seq')", Long.class);
    }

    @Override
    public List<Consulta> listar() {
        return jdbc.query(SELECIONAR, (linha, numero) -> restaurar(linha));
    }

    @Override
    public List<Consulta> listarNoHorario(LocalDateTime inicio, LocalDateTime fim) {
        if (fim == null) {
            return jdbc.query(SELECIONAR + " WHERE data_hora = ?", (linha, numero) -> restaurar(linha), inicio);
        }
        return jdbc.query(SELECIONAR + " WHERE data_hora >= ? AND data_hora < ?",
            (linha, numero) -> restaurar(linha), inicio, fim);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public <T> T comAgendaBloqueada(Supplier<T> operacao) {
        jdbc.queryForObject("SELECT id FROM sprint3_controle_agenda WHERE id = 1 FOR UPDATE", Integer.class);
        return operacao.get();
    }

    @Override
    public Optional<Consulta> buscarPorId(long id) {
        return jdbc.query(SELECIONAR + " WHERE id = ?", (linha, numero) -> restaurar(linha), id)
            .stream().findFirst();
    }

    @Override
    public void salvar(Consulta consulta) {
        String especialidade = consulta instanceof ConsultaEspecializada especializada
            ? especializada.getEspecialidade() : null;
        String prioridade = consulta instanceof AtendimentoEmergencia emergencia
            ? emergencia.getPrioridade().name() : null;
        Object[] dados = {
            consulta.getDataHora(), consulta.getPacienteId(), consulta.getMedico().id(),
            consulta.getMedico().especialidade(), consulta.getMotivo(), consulta.getTipo().name(),
            especialidade, prioridade, consulta.getSituacao().name(), consulta.getObservacoes(), consulta.getId()
        };
        int alterados = jdbc.update("""
            UPDATE sprint3_consulta
            SET data_hora = ?, paciente_id = ?, profissional_id = ?, especialidade_profissional = ?,
                motivo = ?, tipo = ?, especialidade = ?, prioridade = ?, situacao = ?, observacoes = ?
            WHERE id = ?
            """, dados);
        if (alterados == 0) {
            jdbc.update("""
                INSERT INTO sprint3_consulta
                    (data_hora, paciente_id, profissional_id, especialidade_profissional, motivo,
                     tipo, especialidade, prioridade, situacao, observacoes, id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, dados);
        }
    }

    @Override
    public void excluir(long id) {
        jdbc.update("DELETE FROM sprint3_consulta WHERE id = ?", id);
    }

    private static Consulta restaurar(ResultSet linha) throws SQLException {
        String prioridade = linha.getString("prioridade");
        return Consulta.restaurar(
            linha.getLong("id"), linha.getObject("data_hora", LocalDateTime.class), linha.getLong("paciente_id"),
            new MedicoConsulta(linha.getLong("profissional_id"), linha.getString("especialidade_profissional")),
            linha.getString("motivo"), TipoConsulta.valueOf(linha.getString("tipo")), linha.getString("especialidade"),
            prioridade == null ? null : PrioridadeAtendimento.valueOf(prioridade),
            SituacaoConsulta.valueOf(linha.getString("situacao")), linha.getString("observacoes")
        );
    }
}
