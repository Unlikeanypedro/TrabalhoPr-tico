package com.example.application.repository;

import com.example.application.model.SalaCirurgica;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class SalaCirurgicaRepositoryJdbc implements SalaCirurgicaRepository {
    private static final String SELECIONAR = "SELECT id, nome FROM sprint3_sala_cirurgica";

    private final JdbcTemplate jdbc;

    public SalaCirurgicaRepositoryJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long proximoId() {
        return jdbc.queryForObject("SELECT nextval('sprint3_sala_cirurgica_seq')", Long.class);
    }

    @Override
    public List<SalaCirurgica> listar() {
        return jdbc.query(SELECIONAR, (linha, numero) -> new SalaCirurgica(linha.getLong("id"), linha.getString("nome")));
    }

    @Override
    public Optional<SalaCirurgica> buscarPorId(long id) {
        return jdbc.query(SELECIONAR + " WHERE id = ?",
            (linha, numero) -> new SalaCirurgica(linha.getLong("id"), linha.getString("nome")), id)
            .stream().findFirst();
    }

    @Override
    public void salvar(SalaCirurgica sala) {
        int alterados = jdbc.update("UPDATE sprint3_sala_cirurgica SET nome = ? WHERE id = ?", sala.getNome(), sala.getId());
        if (alterados == 0) {
            jdbc.update("INSERT INTO sprint3_sala_cirurgica (id, nome) VALUES (?, ?)", sala.getId(), sala.getNome());
        }
    }

    @Override
    public void excluir(long id) {
        jdbc.update("DELETE FROM sprint3_sala_cirurgica WHERE id = ?", id);
    }
}
