package com.TrabajoFinal.Aulas.Dtos.avisoDTO;

import com.TrabajoFinal.Aulas.model.enums.ElementoAfectado;
import com.TrabajoFinal.Aulas.model.enums.Estado;

import lombok.Data;

import java.time.LocalDate;

@Data
public class AvisoResponseDTO {
    private Integer id;
    private String aulaNombre;
    private String autorNombre;
    private boolean propio;
    private Integer idAula;
    private Integer idUsuario;
    private String mensaje;
    private LocalDate fecha;
    private LocalDate fechaActualizacion;
    private Estado estado;
    // HU-31: null cuando el aviso es un problema general del aula.
    private Integer idMesa;
    private Integer numeroMesa;
    private ElementoAfectado elementoAfectado;
}
