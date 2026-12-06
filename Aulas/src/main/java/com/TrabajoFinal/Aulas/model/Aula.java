package com.TrabajoFinal.Aulas.model;

import com.TrabajoFinal.Aulas.model.enums.Tipo;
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
@Table(name="aula")
public class Aula {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @NotBlank(message = "El nombre no puede estar vacío")
    @Size(max = 20, message = "El nombre debe tener un máximo de 20 caracteres")
    @Column(nullable = false, unique = true)
    private String nombre;

    @Min(value = 1, message = "La capacidad mínima debe ser 1")
    @Max(value = 100, message = "La capacidad máxima permitida es 100")
    @Column(nullable = false)
    private int capacidad;

    @Enumerated(EnumType.STRING)
    @NotNull(message = "El tipo de aula es obligatorio")
    private Tipo tipo;

    @Size(max = 255, message = "El equipamiento debe tener un máximo de 255 caracteres")
    private String equipamiento;

    @Size(max = 40, message = "El código de plano debe tener un máximo de 40 caracteres")
    @Column(name = "codigo_plano", unique = true, length = 40)
    private String codigoPlano;

    public Aula(Integer id, String nombre, int capacidad, Tipo tipo, String equipamiento) {
        this(id, nombre, capacidad, tipo, equipamiento, null);
    }
}
