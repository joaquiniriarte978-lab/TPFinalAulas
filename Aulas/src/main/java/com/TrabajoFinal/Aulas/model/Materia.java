package com.TrabajoFinal.Aulas.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Table(name="materia")
public class Materia {
    @Id
    @GeneratedValue(strategy= GenerationType.IDENTITY)
    private Integer id;

    @NotBlank(message = "El nombre no puede estar vacío")
    @Size(max = 20, message = "El nombre debe tener un máximo de 20 caracteres")
    @Column(nullable = false, unique = true)
    private String nombre;

    @Column(name = "requiere_laboratorio")
    private boolean requiereLaboratorio=false;

    // Cada tomo equivale a 2 horas de cursada semanal.
    @NotNull(message = "Los tomos semanales son obligatorios")
    @Min(value = 1, message = "La materia debe tener al menos 1 tomo semanal")
    @Max(value = 6, message = "La materia no puede tener más de 6 tomos semanales")
    @Column(name = "tomos_semanales", nullable = false)
    private Integer tomosSemanales;
}
