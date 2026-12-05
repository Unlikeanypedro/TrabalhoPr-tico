package com.example.application.service;

import com.example.application.model.Cirurgia;
import com.example.application.model.SituacaoCirurgia;
import com.example.application.repository.CirurgiaRepository;
import java.time.LocalDateTime;
import org.springframework.stereotype.Component;

/** Liga a agenda cirúrgica à agenda de consultas, sem criar dependência circular com o serviço. */
@Component
public class AgendaCirurgicaRepositorio implements AgendaCirurgica {
    private final CirurgiaRepository cirurgias;

    public AgendaCirurgicaRepositorio(CirurgiaRepository cirurgias) {
        this.cirurgias = cirurgias;
    }

    @Override
    public boolean possuiConflito(long pacienteId, long profissionalId, LocalDateTime horario) {
        if (horario == null) return false;
        for (Cirurgia cirurgia : cirurgias.listar()) {
            if (cirurgia.getSituacao() == SituacaoCirurgia.CANCELADA) continue;
            boolean pertence = cirurgia.getPacienteId() == pacienteId
                || cirurgia.getProfissionalId() == profissionalId;
            boolean contem = !horario.isBefore(cirurgia.getInicio()) && horario.isBefore(cirurgia.getFim());
            if (pertence && contem) return true;
        }
        return false;
    }
}
