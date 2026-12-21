package com.TrabajoFinal.Aulas.Repository;

import com.TrabajoFinal.Aulas.model.Reserva;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public interface ReservaRepository extends JpaRepository<Reserva, Integer> {
    @EntityGraph(attributePaths = {"aula", "comision.materia", "comision.profesor.usuario",
            "materiaTutoria", "profesorTutoria.usuario"})
    List<Reserva> findByFecha(LocalDate fecha);

    @Query("""
        SELECT COUNT(r) > 0 FROM Reserva r LEFT JOIN r.comision c
        WHERE r.fecha = :fecha AND r.estadoReserva = 'RESERVADA'
          AND r.horaInicio < :fin AND r.horaFin > :inicio
          AND (:excluida IS NULL OR r.id <> :excluida)
          AND (r.aula.id = :aula
               OR (:incluirComision = true AND c.id = :comision)
               OR r.profesorTutoria.id = :profesor
               OR (:comision IS NULL AND c.profesor.id = :profesor))
        """)
    boolean haySuperposicion(Integer aula, Integer comision, Integer profesor, LocalDate fecha,
                             LocalTime inicio, LocalTime fin, Integer excluida, boolean incluirComision);

    List<Reserva> findByComisionId(Integer comisionId);

    List<Reserva> findByAulaId(Integer aulaId);

    boolean existsByComisionId(Integer comisionId);

    @Query(
            """
                SELECT COUNT(r) > 0 FROM Reserva r
                WHERE r.aula.id = :idAula
                  AND r.fecha = :fecha
                  AND r.estadoReserva = 'RESERVADA'
                  AND r.horaInicio < :horaFin
                  AND r.horaFin > :horaInicio
            """)
    boolean existeConflicto(
            @Param("idAula") Integer idAula,
            @Param("fecha") LocalDate fecha,
            @Param("horaInicio") LocalTime horaInicio,
            @Param("horaFin") LocalTime horaFin);

    @Query(
"""
    SELECT r FROM Reserva r
    WHERE r.estadoReserva = 'RESERVADA'
      AND (r.fecha < :hoy OR (r.fecha = :hoy AND r.horaFin <= :ahora))
""")
    List<Reserva> findReservasVencidas(
            @Param("hoy") LocalDate hoy, @Param("ahora") LocalTime ahora);

    @Query("""
        SELECT r FROM Reserva r LEFT JOIN r.comision c
        WHERE (c.materia.id = :idMateria OR r.materiaTutoria.id = :idMateria)
          AND r.estadoReserva = 'RESERVADA'
        """)
    List<Reserva> findReservasByMateria(@Param("idMateria") Integer idMateria);

    boolean existsByMateriaTutoriaId(Integer materiaId);

    boolean existsByProfesorTutoriaId(Integer profesorId);

    List<Reserva> findByProfesorTutoriaIdAndFechaGreaterThanEqual(Integer profesorId, LocalDate fecha);

    boolean existsByAulaId(Integer aulaId);

    void deleteByComisionProfesorId(Integer profesorId);

    @Query(
            """
                SELECT COUNT(r) > 0 FROM Reserva r
                LEFT JOIN r.comision c
                LEFT JOIN c.profesor p
                LEFT JOIN p.usuario u
                LEFT JOIN r.profesorTutoria tutor
                LEFT JOIN tutor.usuario ut
                WHERE (u.email = :emailProfesor OR ut.email = :emailProfesor)
                  AND r.aula.id = :idAula
                  AND (r.fecha < :hoy OR (r.fecha = :hoy AND r.horaFin <= :ahora))
            """)
    boolean existeReservaTerminadaEnAula(
            @Param("emailProfesor") String emailProfesor,
            @Param("idAula") Integer idAula,
            @Param("hoy") LocalDate hoy,
            @Param("ahora") LocalTime ahora);
}
