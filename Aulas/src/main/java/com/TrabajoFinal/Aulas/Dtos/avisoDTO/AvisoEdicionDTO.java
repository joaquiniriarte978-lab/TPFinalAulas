package com.TrabajoFinal.Aulas.Dtos.avisoDTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import lombok.Data;

/** Al editar un aviso solo se cambia el mensaje: el aula y la mesa quedan como se reportaron. */
@Data
public class AvisoEdicionDTO {

    @NotBlank(message = "El mensaje no puede estar vacío")
    @Size(max = 255, message = "El mensaje admite hasta 255 caracteres")
    private String mensaje;
}
