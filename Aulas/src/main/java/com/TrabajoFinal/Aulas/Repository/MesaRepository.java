package com.TrabajoFinal.Aulas.Repository;

import com.TrabajoFinal.Aulas.model.Mesa;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MesaRepository extends JpaRepository<Mesa, Integer> {

    // Devuelve las mesas en orden de lectura (frente a fondo, izquierda a derecha).
    List<Mesa> findByAulaIdOrderByFilaAscColumnaAsc(Integer aulaId);

    void deleteByAulaId(Integer aulaId);
}
