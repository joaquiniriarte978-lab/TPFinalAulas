package com.TrabajoFinal.Aulas.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Table(
        name = "clase_favorita",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_favorita_usuario_comision",
                        columnNames = {"id_usuario", "id_comision"}))
public class ClaseFavorita {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_comision", nullable = false)
    private Comision comision;
}
