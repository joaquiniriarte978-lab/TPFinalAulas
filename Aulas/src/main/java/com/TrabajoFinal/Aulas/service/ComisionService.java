package com.TrabajoFinal.Aulas.service;

import com.TrabajoFinal.Aulas.Dtos.comisionDTO.ComisionRequestDTO;
import com.TrabajoFinal.Aulas.Repository.*;
import com.TrabajoFinal.Aulas.exceptions.ResourceNotFoundException;
import com.TrabajoFinal.Aulas.model.*;
import com.TrabajoFinal.Aulas.model.enums.Rol;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ComisionService {
    private final ComisionRepository comisiones;
    private final MateriaRepository materias;
    private final ProfesorRepository profesores;
    private final ClaseFijaRepository clases;
    private final ReservaRepository reservas;
    private final ClaseFijaLiberadaRepository liberaciones;
    private final ClaseFavoritaRepository favoritas;
    private final AgendaRules agenda;

    public List<Comision> listar() {
        return comisiones.findAll();
    }

    public Comision listarPorId(Integer id) {
        return comisiones
                .findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Comisión", id));
    }

    public List<Comision> listarPorProfesorEmail(String email) {
        return comisiones.findByProfesorUsuarioEmail(email);
    }

    public List<Comision> listarPorMateria(Integer id) {
        return comisiones.findByMateriaId(id);
    }

    @Transactional
    public Comision guardar(ComisionRequestDTO dto) {
        agenda.bloquear();
        return guardarDatos(new Comision(), dto);
    }

    @Transactional
    public Comision actualizar(Integer id, ComisionRequestDTO dto) {
        agenda.bloquear();
        Comision c = listarPorId(id);
        if (c.getFechaFin().isBefore(agenda.hoy()))
            throw new IllegalArgumentException("No se puede editar una comisión que ya finalizó.");
        return guardarDatos(c, dto);
    }

    private Comision guardarDatos(Comision c, ComisionRequestDTO dto) {
        var profesor =
                profesores
                        .findById(dto.getId_profesor())
                        .orElseThrow(
                                () ->
                                        new ResourceNotFoundException(
                                                "Profesor", dto.getId_profesor()));
        var materia =
                materias.findById(dto.getId_materia())
                        .orElseThrow(
                                () ->
                                        new ResourceNotFoundException(
                                                "Materia", dto.getId_materia()));
        if (profesor.getUsuario().getRol() != Rol.PROFESOR
                || profesor.getMaterias().stream()
                        .noneMatch(m -> m.getId().equals(materia.getId())))
            throw new IllegalArgumentException("El profesor debe tener asignada esa materia.");
        if ((c.getId() == null || !dto.getFechaInicio().equals(c.getFechaInicio()))
                && dto.getFechaInicio().isBefore(agenda.hoy()))
            throw new IllegalArgumentException(
                    "La fecha de inicio de la comisión no puede ser anterior a hoy.");
        if (c.getId() != null
                && !dto.getFechaFin().equals(c.getFechaFin())
                && dto.getFechaFin().isBefore(agenda.hoy()))
            throw new IllegalArgumentException(
                    "La fecha de fin de la comisión no puede ser anterior a hoy.");
        if (dto.getFechaFin().isBefore(dto.getFechaInicio().plusMonths(2))
                || dto.getFechaFin().isAfter(dto.getFechaInicio().plusMonths(6)))
            throw new IllegalArgumentException("La cursada debe durar entre 2 y 6 meses.");
        boolean cambiaProfesorOMateria =
                c.getId() != null
                        && (!c.getProfesor().getId().equals(profesor.getId())
                                || !c.getMateria().getId().equals(materia.getId()));
        if (cambiaProfesorOMateria && clases.countByComisionId(c.getId()) > 0)
            throw new IllegalArgumentException(
                    "No se puede cambiar profesor o materia mientras tenga clases fijas.");
        var futuras =
                c.getId() == null
                        ? List.<Reserva>of()
                        : reservas.findByComisionId(c.getId()).stream()
                                .filter(r -> !agenda.termino(r))
                                .toList();
        if (!futuras.isEmpty() && cambiaProfesorOMateria)
            throw new IllegalArgumentException(
                    "No se puede cambiar profesor o materia mientras haya reservas futuras.");
        c.setProfesor(profesor);
        c.setMateria(materia);
        c.setCantAlumnos(dto.getCantAlumnos());
        c.setHorario(dto.getHorario());
        c.setFechaInicio(dto.getFechaInicio());
        c.setFechaFin(dto.getFechaFin());
        for (Reserva r : futuras) {
            if (!agenda.vigente(c, r.getFecha()))
                throw new IllegalArgumentException(
                        "Las fechas dejarían una reserva fuera de la cursada.");
            agenda.validar(c, r.getAula(), r.getHoraInicio(), r.getHoraFin());
        }
        if (c.getId() != null) {
            var clasesDeComision = clases.findByComisionId(c.getId());
            if (clasesDeComision.size() > materia.getTomosSemanales())
                throw new IllegalArgumentException(
                        "La comisión tiene más clases asignadas que los tomos semanales de la"
                                + " materia.");
            clasesDeComision.forEach(agenda::validarSemanal);
        }
        return comisiones.save(c);
    }

    @Transactional
    public void borrar(Integer id, boolean forzar) {
        agenda.bloquear();
        var c = listarPorId(id);
        var reservasDeComision = reservas.findByComisionId(id);
        var clasesDeComision = clases.findByComisionId(id);

        if ((!clasesDeComision.isEmpty() || !reservasDeComision.isEmpty()) && !forzar)
            throw new IllegalArgumentException(
                    "CONFIRMACION_BORRAR_COMISION: La comisión #"
                            + id
                            + " tiene "
                            + clasesDeComision.size()
                            + " clase(s) fija(s) y "
                            + reservasDeComision.size()
                            + " reserva(s). Si la eliminás, también se van a borrar."
                            + " ¿Estás seguro?");

        for (ClaseFija clase : clasesDeComision) {
            liberaciones.deleteAll(liberaciones.findByClaseFijaId(clase.getId()));
            liberaciones.flush();
            clases.delete(clase);
        }
        reservas.deleteAll(reservasDeComision);
        favoritas.deleteByComisionId(id);
        comisiones.delete(c);
    }


    
}
