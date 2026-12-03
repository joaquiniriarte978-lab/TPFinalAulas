package com.TrabajoFinal.Aulas.service;

import com.TrabajoFinal.Aulas.Repository.ClaseFavoritaRepository;
import com.TrabajoFinal.Aulas.Repository.ComisionRepository;
import com.TrabajoFinal.Aulas.Repository.UsuarioRepository;
import com.TrabajoFinal.Aulas.exceptions.ResourceNotFoundException;
import com.TrabajoFinal.Aulas.model.ClaseFavorita;
import com.TrabajoFinal.Aulas.model.Comision;
import com.TrabajoFinal.Aulas.model.Usuario;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ClaseFavoritaService {
    private final ClaseFavoritaRepository claseFavoritaRepository;
    private final UsuarioRepository usuarioRepository;
    private final ComisionRepository comisionRepository;
    private final AgendaRules agenda;

    @Transactional(readOnly = true)
    public Set<Integer> listarComisionesFavoritas(String emailUsuario) {
        return usuarioRepository
                .findByEmail(emailUsuario)
                .map(
                        usuario ->
                                claseFavoritaRepository.findByUsuarioId(usuario.getId()).stream()
                                        .map(f -> f.getComision().getId())
                                        .collect(Collectors.toSet()))
                .orElseGet(Set::of);
    }

    @Transactional(readOnly = true)
    public List<Integer> listarIdsFavoritas(String emailUsuario) {
        return listarComisionesFavoritas(emailUsuario).stream().sorted().toList();
    }

    @Transactional
    public void agregarFavorita(String emailUsuario, Integer idComision) {
        Usuario usuario = obtenerUsuarioPersistido(emailUsuario);
        Comision comision =
                comisionRepository
                        .findById(idComision)
                        .orElseThrow(() -> new ResourceNotFoundException("Comisión", idComision));

        if (comision.getFechaFin() != null && comision.getFechaFin().isBefore(agenda.hoy())) {
            throw new IllegalArgumentException(
                    "No podés marcar como favorita una comisión que ya finalizó.");
        }

        if (claseFavoritaRepository.existsByUsuarioIdAndComisionId(usuario.getId(), idComision)) {
            return;
        }

        ClaseFavorita favorita = new ClaseFavorita();
        favorita.setUsuario(usuario);
        favorita.setComision(comision);
        claseFavoritaRepository.save(favorita);
    }

    @Transactional
    public void quitarFavorita(String emailUsuario, Integer idComision) {
        Usuario usuario = obtenerUsuarioPersistido(emailUsuario);
        if (!comisionRepository.existsById(idComision)) {
            throw new ResourceNotFoundException("Comisión", idComision);
        }

        claseFavoritaRepository.deleteByUsuarioIdAndComisionId(usuario.getId(), idComision);
    }

    private Usuario obtenerUsuarioPersistido(String emailUsuario) {
        return usuarioRepository
                .findByEmail(emailUsuario)
                .orElseThrow(
                        () ->
                                new IllegalArgumentException(
                                        "Los usuarios de prueba no pueden guardar clases"
                                                + " favoritas."));
    }
}
