package com.TrabajoFinal.Aulas.Dtos.avisoDTO;

import com.TrabajoFinal.Aulas.model.enums.ElementoAfectado;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import lombok.Data;

@Data
public class AvisoRequestDTO {

    @NotNull(message = "El aula es obligatoria")
    private Integer id_aula;

    // Opcional: si es null, el aviso es un problema general del aula.
    private Integer id_mesa;

    // Opcional: MESA (por defecto) o COMPUTADORA. Solo se usa si hay mesa.
    private ElementoAfectado elementoAfectado;

    @NotBlank(message = "El mensaje no puede estar vacío")
    @jakarta.validation.constraints.Size(
            max = 255,
            message = "El mensaje admite hasta 255 caracteres")
    private String mensaje;
}
