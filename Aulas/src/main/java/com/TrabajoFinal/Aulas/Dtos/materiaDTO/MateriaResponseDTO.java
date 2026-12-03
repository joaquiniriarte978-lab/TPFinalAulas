package com.TrabajoFinal.Aulas.Dtos.materiaDTO;


import lombok.Data;

@Data
public class MateriaResponseDTO {
    private String nombre;
    private boolean requiereLaboratorio;
    private Integer tomosSemanales;
}