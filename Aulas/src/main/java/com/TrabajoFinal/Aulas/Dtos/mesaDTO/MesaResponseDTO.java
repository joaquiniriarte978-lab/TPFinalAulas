package com.TrabajoFinal.Aulas.Dtos.mesaDTO;

import lombok.Data;

@Data
public class MesaResponseDTO {
    private Integer id;
    private int fila;
    private int columna;
    private int numero;
    private boolean tieneComputadora;
    // Cantidad de avisos sin resolver sobre la mesa. Si es mayor a 0, el mapa la destaca.
    private int avisosAbiertos;
}
