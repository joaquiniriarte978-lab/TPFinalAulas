package com.TrabajoFinal.Aulas.Repository;

import com.TrabajoFinal.Aulas.model.ClaseFija;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ClaseFijaRepository extends JpaRepository<ClaseFija, Integer> {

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
