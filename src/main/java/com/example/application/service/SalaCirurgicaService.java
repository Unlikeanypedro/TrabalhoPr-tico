package com.example.application.service;

import com.example.application.exception.ConflitoException;
import com.example.application.exception.NaoEncontradoException;
import com.example.application.model.SalaCirurgica;
import com.example.application.repository.CirurgiaRepository;
import com.example.application.repository.SalaCirurgicaRepository;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class SalaCirurgicaService {
    private final SalaCirurgicaRepository repository;
    private final CirurgiaRepository cirurgias;
    private final AgendaService agenda;

    public SalaCirurgicaService(SalaCirurgicaRepository repository, CirurgiaRepository cirurgias, AgendaService agenda) {
        this.repository = repository;
        this.cirurgias = cirurgias;
        this.agenda = agenda;
    }

    public SalaCirurgica criar(String nome) {
        return agenda.alterar(() -> {
            SalaCirurgica sala = new SalaCirurgica(repository.proximoId(), nome);
            validarNomeUnico(sala);
            repository.salvar(sala);
            return sala;
        });
    }

    public List<SalaCirurgica> listar() {
        return repository.listar().stream()
            .sorted(Comparator.comparing(SalaCirurgica::getNome, String.CASE_INSENSITIVE_ORDER)
                .thenComparingLong(SalaCirurgica::getId))
            .toList();
    }

    public SalaCirurgica buscar(long id) {
        if (id <= 0) throw new IllegalArgumentException("ID da sala deve ser positivo.");
        return repository.buscarPorId(id).orElseThrow(() -> new NaoEncontradoException("Sala cirúrgica não encontrada."));
    }

    public SalaCirurgica atualizar(long id, String nome) {
        return agenda.alterar(() -> {
            SalaCirurgica sala = buscar(id);
            sala.renomear(nome);
            validarNomeUnico(sala);
            repository.salvar(sala);
            return sala;
        });
    }

    public void excluir(long id) {
        agenda.alterar(() -> {
            buscar(id);
            if (cirurgias.existePorSala(id))
                throw new ConflitoException("Não é possível excluir uma sala com cirurgias vinculadas.");
            repository.excluir(id);
            return null;
        });
    }

    private void validarNomeUnico(SalaCirurgica sala) {
        if (repository.listar().stream().anyMatch(outra -> outra.getId() != sala.getId()
                && outra.getNome().equalsIgnoreCase(sala.getNome())))
            throw new ConflitoException("Já existe uma sala cirúrgica com esse nome.");
    }
}
