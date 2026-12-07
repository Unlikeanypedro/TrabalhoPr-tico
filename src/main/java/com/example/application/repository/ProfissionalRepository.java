package com.example.application.repository;

import com.example.application.model.Encaminhamento;
import com.example.application.model.ProcedimentoProfissional;
import com.example.application.model.Profissional;
import java.util.List;
import java.util.Optional;

public interface ProfissionalRepository {
    long proximoId();
    void salvar(Profissional profissional);
    Optional<Profissional> buscarPorId(long id);
    List<Profissional> listar();
    void excluir(long id);
    void salvarEncaminhamento(long profissionalId, Encaminhamento encaminhamento);
    List<Encaminhamento> listarEncaminhamentos(long profissionalId);
    void salvarProcedimento(long profissionalId, ProcedimentoProfissional procedimento);
    List<ProcedimentoProfissional> listarProcedimentos(long profissionalId);
}
