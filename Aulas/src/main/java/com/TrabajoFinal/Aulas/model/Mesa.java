package com.TrabajoFinal.Aulas.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Una mesa dentro del mapa de un aula.
 * El mapa es una grilla: cada mesa ocupa una celda (fila, columna).
 * La fila 0 es la más cercana al frente del aula (pizarrón).
 */
@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Table(
        name = "mesa",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_mesa_posicion",
                        columnNames = {"id_aula", "fila", "columna"}))
public class Mesa {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_aula", nullable = false)
    private Aula aula;

    @Column(nullable = false)
    private int fila;

    @Column(nullable = false)
    private int columna;

    // Número visible de la mesa (1, 2, 3...), en orden de lectura:
    // de izquierda a derecha y desde el frente hacia el fondo.
    @Column(nullable = false)
    private int numero;

    // Solo puede ser true en aulas de tipo LABORATORIO.
    @Column(name = "tiene_computadora", nullable = false)
    private boolean tieneComputadora;
}
