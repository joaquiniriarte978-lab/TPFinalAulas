package com.TrabajoFinal.Aulas.service;

import com.TrabajoFinal.Aulas.Dtos.reservaDTO.*;
import com.TrabajoFinal.Aulas.Repository.*;
import com.TrabajoFinal.Aulas.exceptions.ResourceNotFoundException;
import com.TrabajoFinal.Aulas.model.*;
import com.TrabajoFinal.Aulas.model.enums.*;

import lombok.RequiredArgsConstructor;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class ReservaService {
    private final ReservaRepository reservas;
    private final ComisionRepository comisiones;
    private final ProfesorRepository profesores;
    private final AulaRepository aulas;
    private final ClaseFijaRepository clases;
    private final ClaseFijaLiberadaRepository liberaciones;
    private final AgendaRules agenda;

    @Transactional
    public Reserva hacerReserva(ReservaRequestDTO dto, String email, boolean admin) {
        if (dto.getId_comision() == null) {
            // Dos tutorías del mismo profesor pueden solicitar aulas distintas a la vez.
            agenda.bloquear();
        } else {
            aulas.bloquearPorId(dto.getId_aula());
            comisiones.bloquearPorId(dto.getId_comision());
        }
        return guardar(new Reserva(), dto, email, admin);
    }

    @Transactional
    public Reserva modificarReserva(
            Integer id, ReservaRequestDTO dto, String email, boolean admin) {
        agenda.bloquear();
        Reserva r = listarXId(id);
        permiso(r.getProfesor(), email, admin);
        if (agenda.comenzo(r) || r.getEstadoReserva() != EstadoReserva.RESERVADA)
            throw new IllegalArgumentException(
                    "Solo se pueden modificar reservas que todavía no comenzaron.");
        return guardar(r, dto, email, admin);
    }

    private Reserva guardar(Reserva r, ReservaRequestDTO dto, String email, boolean admin) {
        boolean tutoria = dto.getId_comision() == null;
        if (tutoria != (dto.getId_materia_tutoria() != null))
            throw new IllegalArgumentException("Elegí una comisión o una materia para tutoría.");
        if (r.getId() != null && r.esTutoria() != tutoria)
            throw new IllegalArgumentException("No se puede cambiar el tipo de reserva.");
        Aula a =
                aulas.findById(dto.getId_aula())
                        .orElseThrow(() -> new ResourceNotFoundException("Aula", dto.getId_aula()));
        agenda.dia(dto.getFecha());
        if (dto.getFecha().isBefore(agenda.hoy())
                || (dto.getFecha().equals(agenda.hoy())
                        && !dto.getHoraInicio().isAfter(agenda.ahora())))
            throw new IllegalArgumentException("La reserva debe comenzar en el futuro.");
        BloqueHorario.buscar(dto.getHoraInicio(), dto.getHoraFin());
        if (tutoria) return guardarTutoria(r, dto, a, email);

        Comision c =
                comisiones
                        .findById(dto.getId_comision())
                        .orElseThrow(
                                () ->
                                        new ResourceNotFoundException(
                                                "Comisión", dto.getId_comision()));
        permiso(c.getProfesor(), email, admin);
        if (c.getProfesor().getUsuario().getRol() != Rol.PROFESOR)
            throw new IllegalArgumentException("La comisión no tiene un profesor habilitado.");
        if (!agenda.vigente(c, dto.getFecha()))
            throw new IllegalArgumentException("La fecha está fuera de la cursada.");
        agenda.validar(c, a, dto.getHoraInicio(), dto.getHoraFin());
        // La reserva solo reemplaza al tomo de la clase fija con el que se superpone.
        // Si no se superpone con ninguno, es una clase extra y no libera ninguna aula.
        ClaseFija cf =
                clases.findByComisionId(c.getId()).stream()
                        .filter(f -> agenda.ocurre(f, dto.getFecha()))
                        .filter(
                                f ->
                                        agenda.solapa(
                                                dto.getHoraInicio(),
                                                dto.getHoraFin(),
                                                f.getHoraInicio(),
                                                f.getHoraFin()))
                        .findFirst()
                        .orElse(null);
        ClaseFijaLiberada anterior = r.getId() == null ? null : liberacionDe(r);
        ClaseFijaLiberada nueva = null;
        boolean mantener = Boolean.TRUE.equals(dto.getMantenerClaseFija());

        if (cf != null && mantener) {

            if (cf.getAula().getId().equals(a.getId())
                    && agenda.solapa(
                            dto.getHoraInicio(),
                            dto.getHoraFin(),
                            cf.getHoraInicio(),
                            cf.getHoraFin()))
                throw new IllegalArgumentException(
                        "Para mantener la clase fija tenés que elegir otra aula.");
        } else if (cf != null) {

            if (cf.getAula().getId().equals(a.getId())
                    && cf.getHoraInicio().equals(dto.getHoraInicio())
                    && cf.getHoraFin().equals(dto.getHoraFin()))
                throw new IllegalArgumentException(
                        "Ese horario ya está cubierto por la clase fija.");
            nueva = liberaciones.findByClaseFijaIdAndFecha(cf.getId(), dto.getFecha()).orElse(null);
            if (nueva != null
                    && (anterior == null || !Objects.equals(nueva.getId(), anterior.getId())))
                throw new IllegalArgumentException(
                        "La comisión ya tiene un cambio de aula para esa fecha. Editá esa"
                            + " reserva.");
            if (nueva == null) {
                if (!Boolean.TRUE.equals(dto.getLiberarClaseFija()))
                    throw new IllegalArgumentException(
                            "CONFIRMACION_LIBERAR_AULA: El "
                                    + dto.getFecha()
                                    + " se liberará "
                                    + cf.getAula().getNombre()
                                    + " para usar "
                                    + a.getNombre()
                                    + ".");
                nueva = new ClaseFijaLiberada();
                nueva.setClaseFija(cf);
                nueva.setFecha(dto.getFecha());
            }
        }
        agenda.ocupacion(
                c,
                a,
                dto.getFecha(),
                dto.getHoraInicio(),
                dto.getHoraFin(),
                r.getId(),
                cf == null ? null : cf.getId());
        r.setComision(c);
        Reserva saved = guardarTurno(r, dto, a);
        if (anterior != null
                && (nueva == null || !Objects.equals(anterior.getId(), nueva.getId()))) {
            restaurar(
                    anterior,
                    mantener ? saved.getId() : null);
            liberaciones.delete(anterior);
            liberaciones.flush();
        }
        if (nueva != null) {
            nueva.setReserva(saved);
            liberaciones.save(nueva);
        }
        return saved;
    }

    private Reserva guardarTutoria(Reserva r, ReservaRequestDTO dto, Aula aula, String email) {
        if (Boolean.TRUE.equals(dto.getLiberarClaseFija())
                || Boolean.TRUE.equals(dto.getMantenerClaseFija()))
            throw new IllegalArgumentException("Una tutoría no puede reemplazar una clase fija.");
        Profesor profesor = r.getId() == null
                ? profesores.findByUsuarioEmail(email)
                        .orElseThrow(() -> new AccessDeniedException("Solo un profesor puede crear tutorías."))
                : r.getProfesor();
        if (profesor.getUsuario().getRol() != Rol.PROFESOR)
            throw new AccessDeniedException("El profesor no está habilitado.");
        Materia materia = profesor.getMaterias().stream()
                .filter(m -> m.getId().equals(dto.getId_materia_tutoria()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "El profesor debe tener asignada la materia de la tutoría."));
        agenda.validarLaboratorio(materia, aula);
        agenda.ocupacionTutoria(profesor, aula, dto.getFecha(), dto.getHoraInicio(),
                dto.getHoraFin(), r.getId());
        r.setProfesorTutoria(profesor);
        r.setMateriaTutoria(materia);
        return guardarTurno(r, dto, aula);
    }

    private Reserva guardarTurno(Reserva r, ReservaRequestDTO dto, Aula aula) {
        r.setAula(aula);
        r.setFecha(dto.getFecha());
        r.setHoraInicio(dto.getHoraInicio());
        r.setHoraFin(dto.getHoraFin());
        r.setEstadoReserva(EstadoReserva.RESERVADA);
        return reservas.saveAndFlush(r);
    }

    private void restaurar(ClaseFijaLiberada l, Integer reservaExcluida) {
        if (l.getFecha().isBefore(agenda.hoy())) return;
        ClaseFija cf = l.getClaseFija();
        if (agenda.ocurre(cf, l.getFecha()))
            agenda.ocupacion(
                    cf.getComision(),
                    cf.getAula(),
                    l.getFecha(),
                    cf.getHoraInicio(),
                    cf.getHoraFin(),
                    reservaExcluida,
                    cf.getId(),
                    true);
    }

    private ClaseFijaLiberada liberacionDe(Reserva r) {
        if (r.esTutoria()) return null;
        var vinculada = liberaciones.findByReservaId(r.getId()).orElse(null);
        if (vinculada != null) return vinculada;
        // Compatibilidad con las liberaciones anteriores al vínculo con Reserva.
        var antigua =
                clases.findByComisionId(r.getComision().getId()).stream()
                        .map(
                                cf ->
                                        liberaciones.findByClaseFijaIdAndFecha(
                                                cf.getId(), r.getFecha()))
                        .flatMap(Optional::stream)
                        .filter(l -> l.getReserva() == null)
                        .findFirst()
                        .orElse(null);
        if (antigua == null) return null;
        long candidatas =
                reservas.findByComisionId(r.getComision().getId()).stream()
                        .filter(otra -> otra.getFecha().equals(r.getFecha()))
                        .count();
        if (candidatas != 1)
            throw new IllegalArgumentException(
                    "Hay varias reservas vinculables a la liberación de esa fecha. Revisá su"
                        + " asociación antes de modificarla.");
        antigua.setReserva(r);
        return liberaciones.saveAndFlush(antigua);
    }

    private void permiso(Profesor profesor, String email, boolean admin) {
        if (!admin && !profesor.getUsuario().getEmail().equals(email))
            throw new AccessDeniedException("La reserva pertenece a otro profesor.");
    }

    public Reserva listarXId(Integer id) {
        return reservas.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reserva", id));
    }

    public boolean visible(Reserva r, String email, boolean admin) {
        return admin
                || !agenda.termino(r)
                || r.getProfesor().getUsuario().getEmail().equals(email);
    }

    @Transactional
    public List<Reserva> listarReservas(String email, boolean admin) {
        agenda.bloquear();
        finalizar();
        return reservas.findAll().stream().filter(r -> visible(r, email, admin)).toList();
    }

    @Transactional
    public void cancelarReserva(Integer id, String email, boolean admin) {
        agenda.bloquear();
        Reserva r = listarXId(id);
        permiso(r.getProfesor(), email, admin);
        if (agenda.termino(r) || r.getEstadoReserva() != EstadoReserva.RESERVADA)
            throw new IllegalArgumentException("La reserva ya finalizó.");
        if (agenda.comenzo(r))
            throw new IllegalArgumentException(
                    "No se puede cancelar una reserva que ya comenzó.");
        var l = liberacionDe(r);
        if (l != null) {
            restaurar(l, id);
            liberaciones.delete(l);
            liberaciones.flush();
        }
        reservas.delete(r);
    }

    @Transactional
    public void eliminarReserva(Integer id, String email, boolean admin) {
        agenda.bloquear();
        Reserva r = listarXId(id);
        permiso(r.getProfesor(), email, admin);
        if (!agenda.termino(r))
            throw new IllegalArgumentException("Solo se pueden eliminar reservas finalizadas.");
        // Conserva la excepción histórica para no volver a mostrar la antigua clase fija.
        var l = liberacionDe(r);
        if (l != null) {
            l.setReserva(null);
            liberaciones.saveAndFlush(l);
        }
        reservas.delete(r);
    }

    @Scheduled(fixedRate = 60000)
    @Transactional
    public void finalizarReservasVencidas() {
        agenda.bloquear();
        finalizar();
    }

    private void finalizar() {
        var vencidas = reservas.findReservasVencidas(agenda.hoy(), agenda.ahora());
        vencidas.forEach(r -> r.setEstadoReserva(EstadoReserva.FINALIZADA));
        reservas.saveAll(vencidas);
    }

    public ReservaResponseDTO dto(Reserva r, String email, boolean admin) {
        var d = new ReservaResponseDTO();
        d.setId(r.getId());
        if (r.esTutoria()) d.setId_materia_tutoria(r.getMateria().getId());
        else d.setId_comision(r.getComision().getId());
        d.setId_aula(r.getAula().getId());
        d.setFecha(r.getFecha());
        d.setHoraInicio(r.getHoraInicio());
        d.setHoraFin(r.getHoraFin());
        d.setAulaNombre(r.getAula().getNombre());
        d.setMateriaNombre(r.getMateria().getNombre());
        d.setProfesorNombre(r.getProfesor().getUsuario().getNombre());
        d.setEstadoReserva(agenda.termino(r) ? EstadoReserva.FINALIZADA : r.getEstadoReserva());
        d.setPropia(r.getProfesor().getUsuario().getEmail().equals(email));
        d.setEditable((admin || d.isPropia()) && !agenda.comenzo(r));
        return d;
    }
}
