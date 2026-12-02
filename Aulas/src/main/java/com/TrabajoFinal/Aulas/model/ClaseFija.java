package com.TrabajoFinal.Aulas.model;

import com.TrabajoFinal.Aulas.model.enums.BloqueHorario;
import com.TrabajoFinal.Aulas.model.enums.DiaSemana;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;

// Cada registro es 1 tomo (2 horas) de la comisión en un día y bloque fijo.
@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Table(
        name = "clase_fija",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uk_clase_comision_dia_bloque",
                        columnNames = {"id_comision", "dia_semana", "bloque_horario"}))
public class ClaseFija {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne
    @JoinColumn(name = "id_comision", nullable = false)
    private Comision comision;

    @ManyToOne
    @JoinColumn(name = "id_aula")
    private Aula aula;

    @Enumerated(EnumType.STRING)
    @Column(name = "dia_semana")
    private DiaSemana diaSemana;

    @Enumerated(EnumType.STRING)
    @Column(name = "bloque_horario", nullable = false)
    private BloqueHorario bloqueHorario;

    public LocalTime getHoraInicio() {
        return bloqueHorario == null ? null : bloqueHorario.getHoraInicio();
    }

    public LocalTime getHoraFin() {
        return bloqueHorario == null ? null : bloqueHorario.getHoraFin();
    }
}
