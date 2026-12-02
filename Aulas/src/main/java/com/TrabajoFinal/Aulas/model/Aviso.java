package com.TrabajoFinal.Aulas.model;

import com.TrabajoFinal.Aulas.model.enums.ElementoAfectado;
import com.TrabajoFinal.Aulas.model.enums.Estado;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Entity
@Data
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "aviso")
public class Aviso {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
@ManyToOne
@JoinColumn(name = "id_aula")
    private Aula aula;
    @ManyToOne
    @JoinColumn(name = "id_usuario")
    private Usuario usuario;
    private String mensaje;
    @Enumerated(EnumType.STRING)
    private Estado estado;
    private LocalDate fecha;

    @Column(name = "fecha_actualizacion")
    private LocalDate fechaActualizacion;

    // HU-31: mesa afectada. Si es null, el aviso es un problema general del aula.
    @ManyToOne
    @JoinColumn(name = "id_mesa")
    private Mesa mesa;

    // Solo se completa cuando el aviso es sobre una mesa (MESA o COMPUTADORA).
    @Enumerated(EnumType.STRING)
    @Column(name = "elemento_afectado")
    private ElementoAfectado elementoAfectado;





    
}
