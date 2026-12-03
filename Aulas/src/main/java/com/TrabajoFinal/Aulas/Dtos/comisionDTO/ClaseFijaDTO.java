package com.TrabajoFinal.Aulas.Dtos.comisionDTO;

import com.TrabajoFinal.Aulas.model.enums.BloqueHorario;
import com.TrabajoFinal.Aulas.model.enums.DiaSemana;

import lombok.Data;

import java.time.LocalTime;

@Data
public class ClaseFijaDTO {
    private Integer id;


    @jakarta.validation.constraints.NotNull(message = "La comisión es obligatoria")
    private Integer id_comision;

    @jakarta.validation.constraints.NotNull(message = "El aula es obligatoria")
    private Integer id_aula;

    private String aulaNombre;

    @jakarta.validation.constraints.NotNull(message = "El día es obligatorio")
    private DiaSemana diaSemana;

    // Si no viene, se toma el bloque que coincide con horaInicio y horaFin.
    private BloqueHorario bloqueHorario;

    private String bloqueEtiqueta;

    private LocalTime horaInicio;

    private LocalTime horaFin;



    
}
