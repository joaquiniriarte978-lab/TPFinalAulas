package com.TrabajoFinal.Aulas.Repository;

import com.TrabajoFinal.Aulas.model.Aviso;
import com.TrabajoFinal.Aulas.model.enums.ElementoAfectado;
import com.TrabajoFinal.Aulas.model.enums.Estado;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AvisoRepository extends JpaRepository<Aviso,Integer> {

    boolean existsByAulaId(Integer aulaId);
    boolean existsByAulaIdAndEstadoNot(Integer aulaId, Estado estado);
    boolean existsByUsuarioId(Integer usuarioId);

    List<Aviso> findByAulaId(Integer aulaId);

    List<Aviso> findByEstado(Estado estado);

    List<Aviso> findAllByOrderByFechaDescIdDesc();

    // HU-31: un aviso está "abierto" mientras su estado no sea RESUELTO.
    // Por eso estas consultas reciben Estado.RESUELTO como el estado a excluir.

    List<Aviso> findByMesaId(Integer mesaId);

    int countByMesaIdAndEstadoNot(Integer mesaId, Estado estado);

    boolean existsByMesaIdAndEstadoNot(Integer mesaId, Estado estado);

    boolean existsByMesaIdAndElementoAfectadoAndEstadoNot(
            Integer mesaId, ElementoAfectado elemento, Estado estado);

    boolean existsByMesaAulaIdAndElementoAfectadoAndEstadoNot(
            Integer aulaId, ElementoAfectado elemento, Estado estado);

    boolean existsByUsuarioIdAndAulaIdAndMesaIsNullAndEstadoNot(
            Integer usuarioId, Integer aulaId, Estado estado);
}
