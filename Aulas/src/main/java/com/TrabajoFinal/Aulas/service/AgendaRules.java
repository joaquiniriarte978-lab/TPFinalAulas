package com.TrabajoFinal.Aulas.service;

import com.TrabajoFinal.Aulas.Repository.*;
import com.TrabajoFinal.Aulas.model.*;
import com.TrabajoFinal.Aulas.model.enums.*;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import java.time.*;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AgendaRules {
    private final AulaRepository aulas;
    private final ClaseFijaRepository clases;
    private final ReservaRepository reservas;
    private final ClaseFijaLiberadaRepository liberaciones;
    private final Clock clock;

    public void bloquear() {
        aulas.bloquearAgenda();
    }

    public LocalDate hoy() {
        return LocalDate.now(clock);
    }

    public LocalTime ahora() {
        return LocalTime.now(clock);
    }

    public boolean termino(Reserva r) {
        return !r.getFecha().atTime(r.getHoraFin()).isAfter(LocalDateTime.now(clock));
    }

    public boolean comenzo(Reserva r) {
        return !r.getFecha().atTime(r.getHoraInicio()).isAfter(LocalDateTime.now(clock));
    }

    public boolean vigente(Comision c, LocalDate fecha) {
        return !fecha.isBefore(c.getFechaInicio()) && !fecha.isAfter(c.getFechaFin());
    }

    public DiaSemana dia(LocalDate fecha) {
        if (fecha.getDayOfWeek() == DayOfWeek.SUNDAY)
            throw new IllegalArgumentException("No hay clases los domingos.");
        return DiaSemana.values()[fecha.getDayOfWeek().getValue() - 1];
    }

    public boolean ocurre(ClaseFija cf, LocalDate fecha) {
        return fecha.getDayOfWeek() != DayOfWeek.SUNDAY
                && vigente(cf.getComision(), fecha)
                && cf.getDiaSemana() == dia(fecha);
    }

    public boolean liberada(ClaseFija cf, LocalDate fecha) {
        return liberaciones.findByClaseFijaIdAndFecha(cf.getId(), fecha).isPresent();
    }

    public void validar(Comision c, Aula a, LocalTime inicio, LocalTime fin) {
        if (inicio == null || fin == null || !fin.isAfter(inicio))
            throw new IllegalArgumentException("La hora de fin debe ser posterior al inicio.");
        LocalTime apertura = c.getHorario().getHoraInicio();
        LocalTime cierre = c.getHorario().getHoraFin();
        if (inicio.isBefore(apertura) || fin.isAfter(cierre))
            throw new IllegalArgumentException(
                    "El horario debe estar dentro del turno "
                            + c.getHorario()
                            + " ("
                            + apertura
                            + "–"
                            + cierre
                            + ").");
        if (a.getCapacidad() < c.getCantAlumnos())
            throw new IllegalArgumentException("El aula no tiene capacidad para la comisión.");
        validarLaboratorio(c.getMateria(), a);
    }

    public void validarLaboratorio(Materia materia, Aula a) {
        if (materia.isRequiereLaboratorio()
                && !(a.getTipo() == Tipo.LABORATORIO
                        || a.getTipo() == Tipo.LABORATORIO_TEXTIL
                        || a.getTipo() == Tipo.LABORATORIO_IDIOMAS))
            throw new IllegalArgumentException("La materia requiere un laboratorio.");
    }

    public boolean solapa(LocalTime a, LocalTime b, LocalTime c, LocalTime d) {
        return a.isBefore(d) && b.isAfter(c);
    }

    public void ocupacion(
            Comision c,
            Aula a,
            LocalDate fecha,
            LocalTime inicio,
            LocalTime fin,
            Integer reservaExcluida,
            Integer claseExcluida) {
        ocupacion(c, a, fecha, inicio, fin, reservaExcluida, claseExcluida, false);
    }

    public void ocupacion(
            Comision c,
            Aula a,
            LocalDate fecha,
            LocalTime inicio,
            LocalTime fin,
            Integer reservaExcluida,
            Integer claseExcluida,
            boolean validandoClaseFija) {
        ocupacion(c.getId(), c.getProfesor().getId(), a, fecha, inicio, fin,
                reservaExcluida, claseExcluida, validandoClaseFija);
    }

    public void ocupacionTutoria(Profesor profesor, Aula aula, LocalDate fecha,
                                LocalTime inicio, LocalTime fin, Integer reservaExcluida) {
        ocupacion(null, profesor.getId(), aula, fecha, inicio, fin, reservaExcluida, null, false);
    }

    private void ocupacion(Integer comisionId, Integer profesorId, Aula aula, LocalDate fecha,
                           LocalTime inicio, LocalTime fin, Integer reservaExcluida,
                           Integer claseExcluida, boolean validandoClaseFija) {
        boolean tutoria = comisionId == null;
        if (reservas.haySuperposicion(aula.getId(), comisionId, profesorId, fecha, inicio, fin,
                reservaExcluida, !validandoClaseFija))
            throw new IllegalArgumentException(
                    tutoria ? "El aula o el profesor ya tiene una reserva en ese horario."
                            : "El aula, la comisión o el profesor tiene una reserva en ese horario.");
        if (fecha.getDayOfWeek() == DayOfWeek.SUNDAY) return;
        for (var cf : clases.listarVigentes(dia(fecha), fecha)) {
            if (Objects.equals(cf.id(), claseExcluida)
                    || !solapa(inicio, fin, cf.bloque().getHoraInicio(), cf.bloque().getHoraFin()))
                continue;
            if (cf.aulaId().equals(aula.getId()) || cf.comisionId().equals(comisionId))
                throw new IllegalArgumentException(
                        tutoria ? "El aula tiene una clase fija en ese horario."
                                : "El aula o la comisión tiene una clase fija en ese horario.");
            if ((tutoria || validandoClaseFija) && cf.profesorId().equals(profesorId))
                throw new IllegalArgumentException(
                        "El profesor ya tiene una clase fija en ese horario.");
        }
    }

    public void validarMateriasTutorias(Integer profesorId, List<Integer> materiasIds) {
        if (profesorId == null) return;
        for (Reserva r : reservas.findByProfesorTutoriaIdAndFechaGreaterThanEqual(profesorId, hoy())) {
            if (!termino(r) && !materiasIds.contains(r.getMateria().getId()))
                throw new IllegalArgumentException(
                        "No se puede quitar una materia o cambiar el rol con tutorías pendientes.");
        }
    }

    public void validarSemanal(ClaseFija cf) {
        validar(cf.getComision(), cf.getAula(), cf.getHoraInicio(), cf.getHoraFin());
        LocalDate desde =
                cf.getComision().getFechaInicio().isBefore(hoy())
                        ? hoy()
                        : cf.getComision().getFechaInicio();
        for (LocalDate fecha = desde;
                !fecha.isAfter(cf.getComision().getFechaFin());
                fecha = fecha.plusDays(1)) {
            if (ocurre(cf, fecha) && (cf.getId() == null || !liberada(cf, fecha)))
                ocupacion(
                        cf.getComision(),
                        cf.getAula(),
                        fecha,
                        cf.getHoraInicio(),
                        cf.getHoraFin(),
                        null,
                        cf.getId(),
                        true);
        }
    }
}
