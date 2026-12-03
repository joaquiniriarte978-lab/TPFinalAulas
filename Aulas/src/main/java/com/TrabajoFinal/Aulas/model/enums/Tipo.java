package com.TrabajoFinal.Aulas.model.enums;

public enum Tipo {
    AULA,
    LABORATORIO,
    SUM,
    LABORATORIO_TEXTIL,
    LABORATORIO_IDIOMAS;

    /** Solo los laboratorios pueden tener computadoras en sus mesas. */
    public boolean admiteComputadoras() {
        return this == LABORATORIO;
    }

    public boolean esLaboratorio() {
        return this == LABORATORIO || this == LABORATORIO_TEXTIL || this == LABORATORIO_IDIOMAS;
    }
}
