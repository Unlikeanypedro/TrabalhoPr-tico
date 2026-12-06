package com.example.application.model;

public class SalaCirurgica {
    private final long id;
    private String nome;

    public SalaCirurgica(long id, String nome) {
        if (id <= 0) throw new IllegalArgumentException("ID da sala deve ser positivo.");
        this.id = id;
        this.nome = validarNome(nome);
    }

    public void renomear(String nome) {
        this.nome = validarNome(nome);
    }

    public SalaCirurgica copia() {
        return new SalaCirurgica(id, nome);
    }

    private static String validarNome(String nome) {
        String valor = Profissional.texto(nome, "Nome da sala");
        if (valor.length() > 100) throw new IllegalArgumentException("Nome da sala deve ter no máximo 100 caracteres.");
        return valor;
    }

    public long getId() { return id; }
    public String getNome() { return nome; }
}
