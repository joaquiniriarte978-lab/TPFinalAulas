package com.TrabajoFinal.Aulas.model.enums;

import java.time.LocalTime;

public enum Horario {
    MAÑANA(LocalTime.of(8, 30), LocalTime.of(13, 0)),
    TARDE(LocalTime.of(13, 30), LocalTime.of(18, 0)),
    NOCHE(LocalTime.of(18, 30), LocalTime.of(23, 0));

    private final LocalTime horaInicio;
    private final LocalTime horaFin;

    Horario(LocalTime horaInicio, LocalTime horaFin) {
        this.horaInicio = horaInicio;
        this.horaFin = horaFin;
    }

    public LocalTime getHoraInicio() {
        return horaInicio;
    }

    public LocalTime getHoraFin() {
        return horaFin;
    }
}
