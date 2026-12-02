package com.TrabajoFinal.Aulas.Dtos.mesaDTO;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Una mesa del diseño: su posición en la grilla (filas y columnas empiezan en 0) y si tiene
 * computadora.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MesaRequestDTO {

    @NotNull(message = "La fila es obligatoria")
    @Min(value = 0, message = "La fila no puede ser negativa")
    @Max(value = 14, message = "El aula admite hasta 15 filas")
    private Integer fila;

    @NotNull(message = "La columna es obligatoria")
    @Min(value = 0, message = "La columna no puede ser negativa")
    @Max(value = 14, message = "El aula admite hasta 15 columnas")
    private Integer columna;

    // Solo se permite en laboratorios. Si no se envía, vale false.
    private boolean tieneComputadora;
}
