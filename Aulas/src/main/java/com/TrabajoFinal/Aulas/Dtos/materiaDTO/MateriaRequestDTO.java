package com.TrabajoFinal.Aulas.Dtos.materiaDTO;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class MateriaRequestDTO {

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 20, message = "El nombre debe tener un máximo de 20 caracteres")
    private String nombre;

    private boolean requiere_laboratorio;

    @NotNull(message = "Los tomos semanales son obligatorios")
    @Min(value = 1, message = "La materia debe tener al menos 1 tomo semanal")
    @Max(value = 6, message = "La materia no puede tener más de 6 tomos semanales")
    private Integer tomosSemanales;
}