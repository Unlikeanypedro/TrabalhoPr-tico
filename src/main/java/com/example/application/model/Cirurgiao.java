package com.example.application.model;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.Locale;

public final class Cirurgiao extends Profissional {
    private final String especialidade;
    private final String areaCirurgica;
    public Cirurgiao(long id, String nome, String registro, String telefone, String email,
            String especialidade, String areaCirurgica) {
        super(id, nome, registro, telefone, email);
        this.especialidade = texto(especialidade, "Especialidade");
        this.areaCirurgica = texto(areaCirurgica, "Área de atuação cirúrgica");
    }
    @Override public CategoriaProfissional getCategoria() { return CategoriaProfissional.CIRURGIAO; }
    @Override public String getEspecialidade() { return especialidade; }
    @Override public String getAreaCirurgica() { return areaCirurgica; }

    /**
     * Habilitação para uma cirurgia: a área informada deve ser a área cirúrgica
     * ou a especialidade cadastrada, sem distinguir maiúsculas, acentos ou espaços nas pontas.
     */
    public boolean habilitadoPara(String areaCirurgia) {
        if (areaCirurgia == null || areaCirurgia.isBlank()) return false;
        String procurada = normalizar(areaCirurgia);
        return procurada.equals(normalizar(areaCirurgica)) || procurada.equals(normalizar(especialidade));
    }

    private static String normalizar(String texto) {
        return Normalizer.normalize(texto.strip(), Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    public ProcedimentoProfissional registrarProcedimento(long pacienteId, LocalDateTime dataHora, String descricao) {
        return new ProcedimentoProfissional(pacienteId, dataHora, descricao);
    }
}
