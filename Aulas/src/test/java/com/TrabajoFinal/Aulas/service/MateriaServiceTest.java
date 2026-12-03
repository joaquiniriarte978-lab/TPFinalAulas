package com.TrabajoFinal.Aulas.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.TrabajoFinal.Aulas.Repository.ComisionRepository;
import com.TrabajoFinal.Aulas.Repository.MateriaRepository;
import com.TrabajoFinal.Aulas.Repository.ProfesorRepository;
import com.TrabajoFinal.Aulas.model.Materia;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class MateriaServiceTest {
    @Mock MateriaRepository materias;
    @Mock ProfesorRepository profesores;
    @Mock ComisionRepository comisiones;
    @InjectMocks MateriaService service;

    @Test
    void guardarMateriaNuevaRecortaEspaciosYGuarda() {
        Materia nueva = new Materia(null, "  Matemática  ", false, 2);
        when(materias.existsByNombreIgnoreCase("Matemática")).thenReturn(false);
        when(materias.save(any())).thenAnswer(call -> call.getArgument(0));

        Materia result = service.guardar(nueva);

        assertEquals("Matemática", result.getNombre());
        verify(materias).save(nueva);
    }

    @Test
    void noSePuedeCrearMateriaConNombreDuplicado() {
        Materia duplicada = new Materia(null, "matemática", false, 2);
        when(materias.existsByNombreIgnoreCase("matemática")).thenReturn(true);

        IllegalArgumentException ex =
                assertThrows(IllegalArgumentException.class, () -> service.guardar(duplicada));

        assertEquals("Ya existe una materia con ese nombre.", ex.getMessage());
        verify(materias, never()).save(any());
    }

    @Test
    void actualizarMateriaConservandoSuNombreEstaPermitido() {
        Materia existente = new Materia(3, "Matemática", false, 2);
        Materia cambios = new Materia(null, "Matemática", true, 2);
        when(materias.findById(3)).thenReturn(Optional.of(existente));
        when(materias.existsByNombreIgnoreCaseAndIdNot("Matemática", 3)).thenReturn(false);
        when(materias.save(any())).thenAnswer(call -> call.getArgument(0));

        Materia result = service.actualizar(3, cambios);

        assertTrue(result.isRequiereLaboratorio());
        verify(materias).save(existente);
    }

    @Test
    void noSePuedeRenombrarMateriaConNombreDeOtra() {
        Materia existente = new Materia(3, "Física", false, 2);
        Materia cambios = new Materia(null, "Matemática", false, 2);
        when(materias.findById(3)).thenReturn(Optional.of(existente));
        when(materias.existsByNombreIgnoreCaseAndIdNot("Matemática", 3)).thenReturn(true);

        IllegalArgumentException ex =
                assertThrows(
                        IllegalArgumentException.class, () -> service.actualizar(3, cambios));

        assertEquals("Ya existe una materia con ese nombre.", ex.getMessage());
        verify(materias, never()).save(any());
    }
}
