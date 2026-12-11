package com.TrabajoFinal.Aulas.Repository;

import com.TrabajoFinal.Aulas.model.ClaseFija;
import com.TrabajoFinal.Aulas.model.enums.DiaSemana;
import com.TrabajoFinal.Aulas.Dtos.comisionDTO.ClaseEnAgendaDTO;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ClaseFijaRepository extends JpaRepository<ClaseFija, Integer> {

    @Query("""
        SELECT new com.TrabajoFinal.Aulas.Dtos.comisionDTO.ClaseEnAgendaDTO(
            cf.id, c.id, m.id, m.nombre, p.id, p.usuario.nombre, a.id, a.nombre, cf.bloqueHorario)
        FROM ClaseFija cf JOIN cf.comision c JOIN c.materia m JOIN c.profesor p JOIN cf.aula a
        WHERE cf.diaSemana = :dia AND :fecha BETWEEN cf.comision.fechaInicio AND cf.comision.fechaFin
          AND NOT EXISTS (SELECT l.id FROM ClaseFijaLiberada l WHERE l.claseFija = cf AND l.fecha = :fecha)
        """)
    List<ClaseEnAgendaDTO> listarVigentes(@Param("dia") DiaSemana dia, @Param("fecha") LocalDate fecha);

    List<ClaseFija> findByComisionId(Integer comisionId);

    List<ClaseFija> findByAulaId(Integer aulaId);

    // Cada clase fija es 1 tomo: sirve para validar el tope de tomos semanales de la materia.
    long countByComisionId(Integer comisionId);

    boolean existsByAulaId(Integer aulaId);

    @Query("""
        SELECT COUNT(cf) > 0 FROM ClaseFija cf
        WHERE cf.comision.profesor.usuario.email = :emailProfesor
          AND cf.aula.id = :idAula
          AND cf.comision.fechaInicio <= :hoy
          AND cf.comision.fechaFin >= :hoy
    """)
    boolean tieneClaseFijaActiva(
            @Param("emailProfesor") String emailProfesor,
            @Param("idAula")        Integer idAula,
            @Param("hoy")           LocalDate hoy
    );
}
