package com.TrabajoFinal.Aulas.Repository;

import com.TrabajoFinal.Aulas.model.ClaseFavorita;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClaseFavoritaRepository extends JpaRepository<ClaseFavorita, Integer> {
    List<ClaseFavorita> findByUsuarioId(Integer usuarioId);

    boolean existsByUsuarioIdAndComisionId(Integer usuarioId, Integer comisionId);

    void deleteByUsuarioIdAndComisionId(Integer usuarioId, Integer comisionId);

    void deleteByUsuarioId(Integer usuarioId);

    void deleteByComisionId(Integer comisionId);
}
