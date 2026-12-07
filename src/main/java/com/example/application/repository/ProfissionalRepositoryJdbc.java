package com.example.application.repository;

import com.example.application.model.CategoriaProfissional;
import com.example.application.model.Cirurgiao;
import com.example.application.model.ClinicoGeral;
import com.example.application.model.Encaminhamento;
import com.example.application.model.MedicoEspecialista;
import com.example.application.model.ProcedimentoProfissional;
import com.example.application.model.Profissional;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ProfissionalRepositoryJdbc implements ProfissionalRepository {

    private static final String SELECIONAR = """
        SELECT id, categoria, nome, registro_profissional, telefone, email, especialidade, area_cirurgica
        FROM sprint3_profissional
        """;

    private final JdbcTemplate jdbc;

    public ProfissionalRepositoryJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long proximoId() {
        long sequencia = jdbc.queryForObject("SELECT nextval('sprint3_profissional_seq')", Long.class);
        long maiorId = jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) FROM sprint3_profissional", Long.class);
        return Math.max(sequencia, maiorId + 1);
    }

    @Override
    public void salvar(Profissional profissional) {
        Object[] dados = {
            profissional.getCategoria().name(), profissional.getNome(), profissional.getRegistroProfissional(),
            profissional.getTelefone(), profissional.getEmail(), profissional.getEspecialidade(),
            profissional.getAreaCirurgica(), profissional.getId()
        };
        int alterados = jdbc.update("""
            UPDATE sprint3_profissional
            SET categoria = ?, nome = ?, registro_profissional = ?, telefone = ?, email = ?,
                especialidade = ?, area_cirurgica = ?
            WHERE id = ?
            """, dados);
        if (alterados == 0) {
            jdbc.update("""
                INSERT INTO sprint3_profissional
                    (categoria, nome, registro_profissional, telefone, email, especialidade, area_cirurgica, id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, dados);
        }
    }

    @Override
    public Optional<Profissional> buscarPorId(long id) {
        return jdbc.query(SELECIONAR + " WHERE id = ?", (linha, numero) -> restaurar(linha), id)
            .stream().findFirst();
    }

    @Override
    public List<Profissional> listar() {
        return jdbc.query(SELECIONAR + " ORDER BY id", (linha, numero) -> restaurar(linha));
    }

    @Override
    public void excluir(long id) {
        jdbc.update("DELETE FROM sprint3_profissional WHERE id = ?", id);
    }

    @Override
    public void salvarEncaminhamento(long profissionalId, Encaminhamento encaminhamento) {
        jdbc.update("""
            INSERT INTO sprint3_encaminhamento (profissional_id, paciente_id, especialidade, motivo)
            VALUES (?, ?, ?, ?)
            """, profissionalId, encaminhamento.pacienteId(), encaminhamento.especialidade(),
            encaminhamento.motivo());
    }

    @Override
    public List<Encaminhamento> listarEncaminhamentos(long profissionalId) {
        return jdbc.query("""
            SELECT paciente_id, especialidade, motivo FROM sprint3_encaminhamento
            WHERE profissional_id = ? ORDER BY id
            """, (linha, numero) -> new Encaminhamento(linha.getLong("paciente_id"),
                linha.getString("especialidade"), linha.getString("motivo")), profissionalId);
    }

    @Override
    public void salvarProcedimento(long profissionalId, ProcedimentoProfissional procedimento) {
        jdbc.update("""
            INSERT INTO sprint3_procedimento_profissional (profissional_id, paciente_id, data_hora, descricao)
            VALUES (?, ?, ?, ?)
            """, profissionalId, procedimento.pacienteId(), procedimento.dataHora(), procedimento.descricao());
    }

    @Override
    public List<ProcedimentoProfissional> listarProcedimentos(long profissionalId) {
        return jdbc.query("""
            SELECT paciente_id, data_hora, descricao FROM sprint3_procedimento_profissional
            WHERE profissional_id = ? ORDER BY id
            """, (linha, numero) -> new ProcedimentoProfissional(linha.getLong("paciente_id"),
                linha.getObject("data_hora", LocalDateTime.class), linha.getString("descricao")), profissionalId);
    }

    private static Profissional restaurar(ResultSet linha) throws SQLException {
        long id = linha.getLong("id");
        String nome = linha.getString("nome");
        String registro = linha.getString("registro_profissional");
        String telefone = linha.getString("telefone");
        String email = linha.getString("email");
        return switch (CategoriaProfissional.valueOf(linha.getString("categoria"))) {
            case CLINICO_GERAL -> new ClinicoGeral(id, nome, registro, telefone, email);
            case ESPECIALISTA -> new MedicoEspecialista(id, nome, registro, telefone, email,
                linha.getString("especialidade"));
            case CIRURGIAO -> new Cirurgiao(id, nome, registro, telefone, email,
                linha.getString("especialidade"), linha.getString("area_cirurgica"));
        };
    }
}
