package com.TrabajoFinal.Aulas.Dtos.comisionDTO;

import com.TrabajoFinal.Aulas.model.enums.BloqueHorario;

public record ClaseEnAgendaDTO(
        Integer id, Integer comisionId, Integer materiaId, String materiaNombre,
        Integer profesorId, String profesorNombre, Integer aulaId, String aulaNombre,
        BloqueHorario bloque) {}
