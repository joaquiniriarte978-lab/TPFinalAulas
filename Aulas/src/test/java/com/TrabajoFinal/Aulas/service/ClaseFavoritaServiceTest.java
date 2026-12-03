package com.TrabajoFinal.Aulas.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.TrabajoFinal.Aulas.Repository.ClaseFavoritaRepository;
import com.TrabajoFinal.Aulas.Repository.ComisionRepository;
import com.TrabajoFinal.Aulas.Repository.UsuarioRepository;
import com.TrabajoFinal.Aulas.exceptions.ResourceNotFoundException;
import com.TrabajoFinal.Aulas.model.ClaseFavorita;
import com.TrabajoFinal.Aulas.model.Comision;
import com.TrabajoFinal.Aulas.model.Usuario;
import com.TrabajoFinal.Aulas.model.enums.Rol;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@ExtendWith(MockitoExtension.class)
class ClaseFavoritaServiceTest {
    @Mock ClaseFavoritaRepository favoritas;
    @Mock UsuarioRepository usuarios;
    @Mock ComisionRepository comisiones;
    @Mock AgendaRules agenda;
    @InjectMocks ClaseFavoritaService service;

    Usuario alumno;
    Comision comision;

    @BeforeEach
    void setup() {
        alumno = new Usuario(5, "Lucía", "lucia@test.com", "hash", Rol.ALUMNO);
        comision = new Comision();
        comision.setId(12);
        comision.setFechaFin(LocalDate.of(2026, 12, 15));
        lenient().when(agenda.hoy()).thenReturn(LocalDate.of(2026, 10, 19));
    }

    @Test
    void agregarFavoritaGuardaLaRelacion() {
        when(usuarios.findByEmail("lucia@test.com")).thenReturn(Optional.of(alumno));
        when(comisiones.findById(12)).thenReturn(Optional.of(comision));
        when(favoritas.existsByUsuarioIdAndComisionId(5, 12)).thenReturn(false);

        service.agregarFavorita("lucia@test.com", 12);

        verify(favoritas)
                .save(
                        argThat(
                                f ->
                                        f.getUsuario().getId().equals(5)
                                                && f.getComision().getId().equals(12)));
    }

    @Test
    void noSePuedeMarcarComoFavoritaUnaComisionQueYaFinalizo() {
        comision.setFechaFin(LocalDate.of(2026, 10, 1));
        when(usuarios.findByEmail("lucia@test.com")).thenReturn(Optional.of(alumno));
        when(comisiones.findById(12)).thenReturn(Optional.of(comision));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.agregarFavorita("lucia@test.com", 12));
        verify(favoritas, never()).save(any());
    }

    @Test
    void agregarFavoritaYaExistenteNoDuplica() {
        when(usuarios.findByEmail("lucia@test.com")).thenReturn(Optional.of(alumno));
        when(comisiones.findById(12)).thenReturn(Optional.of(comision));
        when(favoritas.existsByUsuarioIdAndComisionId(5, 12)).thenReturn(true);

        service.agregarFavorita("lucia@test.com", 12);

        verify(favoritas, never()).save(any());
    }

    @Test
    void agregarFavoritaDeComisionInexistenteFallaConNotFound() {
        when(usuarios.findByEmail("lucia@test.com")).thenReturn(Optional.of(alumno));
        when(comisiones.findById(99)).thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> service.agregarFavorita("lucia@test.com", 99));
        verify(favoritas, never()).save(any());
    }

    @Test
    void usuarioDePruebaNoPuedeGuardarFavoritas() {
        when(usuarios.findByEmail("alumno")).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> service.agregarFavorita("alumno", 12));
        verifyNoInteractions(comisiones, favoritas);
    }

    @Test
    void quitarFavoritaEliminaElVinculo() {
        when(usuarios.findByEmail("lucia@test.com")).thenReturn(Optional.of(alumno));
        when(comisiones.existsById(12)).thenReturn(true);

        service.quitarFavorita("lucia@test.com", 12);

        verify(favoritas).deleteByUsuarioIdAndComisionId(5, 12);
    }

    @Test
    void quitarFavoritaDeComisionInexistenteFallaConNotFound() {
        when(usuarios.findByEmail("lucia@test.com")).thenReturn(Optional.of(alumno));
        when(comisiones.existsById(99)).thenReturn(false);

        assertThrows(
                ResourceNotFoundException.class,
                () -> service.quitarFavorita("lucia@test.com", 99));
        verify(favoritas, never()).deleteByUsuarioIdAndComisionId(anyInt(), anyInt());
    }

    @Test
    void listarComisionesFavoritasDevuelveVacioParaUsuarioDePrueba() {
        when(usuarios.findByEmail("alumno")).thenReturn(Optional.empty());

        assertEquals(Set.of(), service.listarComisionesFavoritas("alumno"));
        verifyNoInteractions(favoritas);
    }

    @Test
    void listarIdsFavoritasDevuelveIdsOrdenados() {
        Comision c1 = new Comision();
        c1.setId(8);
        Comision c2 = new Comision();
        c2.setId(3);
        when(usuarios.findByEmail("lucia@test.com")).thenReturn(Optional.of(alumno));
        when(favoritas.findByUsuarioId(5))
                .thenReturn(
                        List.of(
                                new ClaseFavorita(1, alumno, c1),
                                new ClaseFavorita(2, alumno, c2)));

        assertEquals(List.of(3, 8), service.listarIdsFavoritas("lucia@test.com"));
    }
}
