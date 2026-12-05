package com.example.application.model;

public enum SituacaoCirurgia {
    AGENDADA("Agendada"),
    REALIZADA("Realizada"),
    CANCELADA("Cancelada");

    private final String descricao;

    SituacaoCirurgia(String descricao) { this.descricao = descricao; }

    public String getDescricao() { return descricao; }

    /** Uma cirurgia agendada pode ser realizada ou cancelada; depois disso não muda mais. */
    public boolean permiteTransicaoPara(SituacaoCirurgia destino) {
        return this == AGENDADA && (destino == REALIZADA || destino == CANCELADA);
    }
}
