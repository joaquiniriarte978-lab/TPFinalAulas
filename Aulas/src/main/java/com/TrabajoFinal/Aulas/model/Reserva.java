package com.TrabajoFinal.Aulas.model;

import com.TrabajoFinal.Aulas.model.enums.EstadoReserva;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;
@Entity
@Data
@NoArgsConstructor
@Table(name = "reserva")
public class Reserva {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @ManyToOne
    @JoinColumn(name = "comision")
    private Comision comision;
    @ManyToOne
    @JoinColumn(name = "id_profesor_tutoria")
    private Profesor profesorTutoria;
    @ManyToOne
    @JoinColumn(name = "id_materia_tutoria")
    private Materia materiaTutoria;
    @ManyToOne
    @JoinColumn(name = "id_aula")
    private Aula aula;

    private LocalDate fecha;
    @Column(name = "hora_inicio")
    private LocalTime horaInicio;
    @Column(name = "hora_fin")
    private LocalTime horaFin;
    @Enumerated(EnumType.STRING)
    @Column(name = "estado_reserva")
    private EstadoReserva estadoReserva;

    public Reserva(Integer id, Comision comision, Aula aula, LocalDate fecha,
                   LocalTime horaInicio, LocalTime horaFin, EstadoReserva estadoReserva) {
        this.id = id;
        this.comision = comision;
        this.aula = aula;
        this.fecha = fecha;
        this.horaInicio = horaInicio;
        this.horaFin = horaFin;
        this.estadoReserva = estadoReserva;
    }

    public boolean esTutoria() {
        return comision == null;
    }

    public Profesor getProfesor() {
        return esTutoria() ? profesorTutoria : comision.getProfesor();
    }

    public Materia getMateria() {
        return esTutoria() ? materiaTutoria : comision.getMateria();
    }

}
