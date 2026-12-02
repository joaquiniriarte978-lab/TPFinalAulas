package com.TrabajoFinal.Aulas.Dtos.mesaDTO;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import lombok.Data;

import java.util.List;

/** Diseño completo de mesas de un aula, tal como lo deja el administrador en el editor. */
@Data
public class DistribucionRequestDTO {

    @NotNull(message = "La lista de mesas es obligatoria")
    private List<@NotNull(message = "Hay una mesa sin posición") @Valid MesaRequestDTO> mesas;
}
