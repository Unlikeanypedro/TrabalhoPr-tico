package com.example.application.repository;

import com.example.application.model.Paciente;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PacienteRepositoryJdbc implements PacienteRepository {

    private static final String SELECIONAR = """
        SELECT id, nome, cpf, data_nascimento, telefone, email, logradouro, numero,
               bairro, cidade, uf, cep
        FROM sprint3_paciente
        """;

    private final JdbcTemplate jdbc;

    public PacienteRepositoryJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long proximoId() {
        return jdbc.queryForObject("SELECT nextval('sprint3_paciente_seq')", Long.class);
    }

    @Override
    public List<Paciente> listar() {
        return jdbc.query(SELECIONAR + " ORDER BY id", (linha, numero) -> restaurar(linha));
    }

    @Override
    public Optional<Paciente> buscarPorId(long id) {
        return jdbc.query(SELECIONAR + " WHERE id = ?", (linha, numero) -> restaurar(linha), id)
            .stream().findFirst();
    }

    @Override
    public Paciente salvar(Paciente paciente) {
        Object[] dados = {
            paciente.getNome(), paciente.getCpf(), paciente.getDataNascimento(), paciente.getTelefone(),
            paciente.getEmail(), paciente.getLogradouro(), paciente.getNumero(), paciente.getBairro(),
            paciente.getCidade(), paciente.getUf(), paciente.getCep(), paciente.getId()
        };
        int alterados = jdbc.update("""
            UPDATE sprint3_paciente
            SET nome = ?, cpf = ?, data_nascimento = ?, telefone = ?, email = ?, logradouro = ?,
                numero = ?, bairro = ?, cidade = ?, uf = ?, cep = ?
            WHERE id = ?
            """, dados);
        if (alterados == 0) {
            jdbc.update("""
                INSERT INTO sprint3_paciente
                    (nome, cpf, data_nascimento, telefone, email, logradouro, numero, bairro,
                     cidade, uf, cep, id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, dados);
        }
        return paciente;
    }

    @Override
    public void excluir(long id) {
        jdbc.update("DELETE FROM sprint3_paciente WHERE id = ?", id);
    }

    private static Paciente restaurar(ResultSet linha) throws SQLException {
        Paciente paciente = new Paciente();
        paciente.setId(linha.getLong("id"));
        paciente.setNome(linha.getString("nome"));
        paciente.setCpf(linha.getString("cpf"));
        paciente.setDataNascimento(linha.getObject("data_nascimento", LocalDate.class));
        paciente.setTelefone(linha.getString("telefone"));
        paciente.setEmail(linha.getString("email"));
        paciente.setLogradouro(linha.getString("logradouro"));
        paciente.setNumero(linha.getString("numero"));
        paciente.setBairro(linha.getString("bairro"));
        paciente.setCidade(linha.getString("cidade"));
        paciente.setUf(linha.getString("uf"));
        paciente.setCep(linha.getString("cep"));
        return paciente;
    }
}