package com.example.application.model;

public enum SituacaoCirurgia {
    AGENDADA("Agendada"),
    EM_ANDAMENTO("Em andamento"),
    CONCLUIDA("Concluída"),
    CANCELADA("Cancelada");

    private final String descricao;

    SituacaoCirurgia(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }

    /** Cirurgias agendadas ou em andamento ocupam paciente, profissional e sala. */
    public boolean ocupaAgenda() {
        return this == AGENDADA || this == EM_ANDAMENTO;
    }

    public boolean permiteTransicaoPara(SituacaoCirurgia destino) {
        if (destino == null) return false;
        return switch (this) {
            case AGENDADA -> destino == EM_ANDAMENTO || destino == CANCELADA;
            case EM_ANDAMENTO -> destino == CONCLUIDA || destino == CANCELADA;
            case CONCLUIDA, CANCELADA -> false;
        };
    }
}
