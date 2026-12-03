package com.TrabajoFinal.Aulas.service;

import com.TrabajoFinal.Aulas.Dtos.comisionDTO.ClaseFijaDTO;
import com.TrabajoFinal.Aulas.Repository.*;
import com.TrabajoFinal.Aulas.exceptions.ResourceNotFoundException;
import com.TrabajoFinal.Aulas.model.*;
import com.TrabajoFinal.Aulas.model.enums.BloqueHorario;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class ClaseFijaService {
    private final ClaseFijaRepository clases;
    private final ComisionRepository comisiones;
    private final AulaRepository aulas;
    private final ClaseFijaLiberadaRepository liberaciones;
    private final AgendaRules agenda;

    public List<ClaseFija> buscarPorComision(Integer id) {
        return clases.findByComisionId(id);
    }

    // Sin id crea un tomo nuevo; con id edita ese tomo.
    @Transactional
    public ClaseFija crearOActualizar(ClaseFijaDTO dto) {
        agenda.bloquear();
        var c =
                comisiones
                        .findById(dto.getId_comision())
                        .orElseThrow(
                                () ->
                                        new ResourceNotFoundException(
                                                "Comisión", dto.getId_comision()));
        var a =
                aulas.findById(dto.getId_aula())
                        .orElseThrow(() -> new ResourceNotFoundException("Aula", dto.getId_aula()));
        if (c.getFechaFin().isBefore(agenda.hoy()))
            throw new IllegalArgumentException(
                    "No se puede asignar ni modificar la clase fija de una comisión que ya"
                            + " finalizó.");
        var cf =
                dto.getId() == null
                        ? new ClaseFija()
                        : clases.findById(dto.getId())
                                .orElseThrow(
                                        () -> new ResourceNotFoundException("Clase", dto.getId()));
        if (cf.getId() == null) validarTopeTomos(c);
        else if (!cf.getComision().getId().equals(c.getId()))
            throw new IllegalArgumentException("La clase no pertenece a esa comisión.");
        // Las liberaciones se atan a una fecha: solo quedan inválidas si cambia el día.
        if (cf.getId() != null && cf.getDiaSemana() != dto.getDiaSemana()) protegerLiberaciones(cf);
        cf.setComision(c);
        cf.setAula(a);
        cf.setDiaSemana(dto.getDiaSemana());
        cf.setBloqueHorario(bloqueDe(dto));
        agenda.validarSemanal(cf);
        return clases.save(cf);
    }

    // Cada clase es 1 tomo: no se pueden asignar más que los tomos semanales de la materia.
    public void validarTopeTomos(Comision c) {
        int tomos = c.getMateria().getTomosSemanales();
        if (clases.countByComisionId(c.getId()) >= tomos)
            throw new IllegalArgumentException(
                    "La comisión ya tiene asignados los "
                            + tomos
                            + " tomos semanales de la materia ("
                            + tomos * 2
                            + " hs).");
    }

    private BloqueHorario bloqueDe(ClaseFijaDTO dto) {
        if (dto.getBloqueHorario() != null) return dto.getBloqueHorario();
        if (dto.getHoraInicio() == null || dto.getHoraFin() == null)
            throw new IllegalArgumentException("El bloque horario es obligatorio.");
        return BloqueHorario.buscar(dto.getHoraInicio(), dto.getHoraFin());
    }

    private void protegerLiberaciones(ClaseFija cf) {
        if (liberaciones.findByClaseFijaId(cf.getId()).stream()
                .anyMatch(l -> !l.getFecha().isBefore(agenda.hoy())))
            throw new IllegalArgumentException(
                    "Hay cambios de aula pendientes. Cancelá esas reservas antes de cambiar la"
                        + " clase fija.");
    }

    @Transactional
    public void eliminar(Integer id) {
        agenda.bloquear();
        var cf = clases.findById(id).orElseThrow(() -> new ResourceNotFoundException("Clase", id));
        borrarClase(cf);
    }

    @Transactional
    public void eliminarPorComision(Integer id) {
        agenda.bloquear();
        clases.findByComisionId(id).forEach(this::borrarClase);
    }

    private void borrarClase(ClaseFija cf) {
        protegerLiberaciones(cf);
        liberaciones.deleteAll(liberaciones.findByClaseFijaId(cf.getId()));
        liberaciones.flush();
        clases.delete(cf);
    }
}
