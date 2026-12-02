package com.TrabajoFinal.Aulas.model.enums;

import java.time.LocalTime;

// Cada bloque es 1 tomo de 2 horas. Después de cada tomo quedan 30 minutos libres.
public enum BloqueHorario {
    BLOQUE_1(Horario.MAÑANA, LocalTime.of(8, 30), LocalTime.of(10, 30)),
    BLOQUE_2(Horario.MAÑANA, LocalTime.of(11, 0), LocalTime.of(13, 0)),
    BLOQUE_3(Horario.TARDE, LocalTime.of(13, 30), LocalTime.of(15, 30)),
    BLOQUE_4(Horario.TARDE, LocalTime.of(16, 0), LocalTime.of(18, 0)),
    BLOQUE_5(Horario.NOCHE, LocalTime.of(18, 30), LocalTime.of(20, 30)),
    BLOQUE_6(Horario.NOCHE, LocalTime.of(21, 0), LocalTime.of(23, 0));

    private final Horario turno;
    private final LocalTime horaInicio;
    private final LocalTime horaFin;
    private final String etiqueta;

    BloqueHorario(Horario turno, LocalTime horaInicio, LocalTime horaFin) {
        this.turno = turno;
        this.horaInicio = horaInicio;
        this.horaFin = horaFin;
        this.etiqueta = horaInicio + " - " + horaFin;
    }

    public Horario getTurno() {
        return turno;
    }

    public LocalTime getHoraInicio() {
        return horaInicio;
    }

    public LocalTime getHoraFin() {
        return horaFin;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public static BloqueHorario buscar(LocalTime horaInicio, LocalTime horaFin) {
        for (BloqueHorario b : values()) {
            if (b.horaInicio.equals(horaInicio) && b.horaFin.equals(horaFin)) return b;
        }
        throw new IllegalArgumentException(
                "El horario debe coincidir con un bloque fijo de 2 horas (ej: 08:30 - 10:30).");
    }
}
