package com.TrabajoFinal.Aulas.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.TrabajoFinal.Aulas.Repository.ClaseFijaRepository;
import com.TrabajoFinal.Aulas.Repository.ComisionRepository;
import com.TrabajoFinal.Aulas.Repository.MateriaRepository;
import com.TrabajoFinal.Aulas.Repository.ProfesorRepository;
import com.TrabajoFinal.Aulas.Repository.ReservaRepository;
import com.TrabajoFinal.Aulas.model.Aula;
import com.TrabajoFinal.Aulas.model.ClaseFija;
import com.TrabajoFinal.Aulas.model.Comision;
import com.TrabajoFinal.Aulas.model.Materia;
import com.TrabajoFinal.Aulas.model.Reserva;
import com.TrabajoFinal.Aulas.model.enums.BloqueHorario;
import com.TrabajoFinal.Aulas.model.enums.DiaSemana;
import com.TrabajoFinal.Aulas.model.enums.EstadoReserva;
import com.TrabajoFinal.Aulas.model.enums.Tipo;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class MateriaServiceTest {
    @Mock MateriaRepository materias;
    @Mock ProfesorRepository profesores;
    @Mock ComisionRepository comisiones;
    @Mock ClaseFijaRepository clasesFijas;
    @Mock ReservaRepository reservas;
    @Mock AgendaRules agenda;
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

    @Test
    void noSePuedeRequerirLaboratorioConClaseFijaVigenteEnAulaComun() {
        Materia existente = new Materia(3, "Física", false, 2);
        Materia cambios = new Materia(null, "Física", true, 2);
        Comision comision = new Comision();
        comision.setId(10);
        comision.setFechaFin(LocalDate.of(2026, 12, 1));
        Aula aulaComun = new Aula(1, "Aula 1", 30, Tipo.AULA, null);
        ClaseFija cf = new ClaseFija(5, comision, aulaComun, DiaSemana.LUNES, BloqueHorario.BLOQUE_1);

        when(materias.findById(3)).thenReturn(Optional.of(existente));
        when(materias.existsByNombreIgnoreCaseAndIdNot("Física", 3)).thenReturn(false);
        when(comisiones.findByMateriaId(3)).thenReturn(List.of(comision));
        when(agenda.hoy()).thenReturn(LocalDate.of(2026, 10, 19));
        when(clasesFijas.findByComisionId(10)).thenReturn(List.of(cf));

        assertThrows(IllegalArgumentException.class, () -> service.actualizar(3, cambios));
        verify(materias, never()).save(any());
    }

    @Test
    void noSePuedeRequerirLaboratorioConReservaFuturaEnAulaComun() {
        Materia existente = new Materia(3, "Física", false, 2);
        Materia cambios = new Materia(null, "Física", true, 2);
        Comision comision = new Comision();
        comision.setId(10);
        comision.setFechaFin(LocalDate.of(2026, 12, 1));
        Aula aulaComun = new Aula(1, "Aula 1", 30, Tipo.AULA, null);
        Reserva r =
                new Reserva(
                        7,
                        comision,
                        aulaComun,
                        LocalDate.of(2026, 10, 20),
                        LocalTime.of(8, 30),
                        LocalTime.of(10, 30),
                        EstadoReserva.RESERVADA);

        when(materias.findById(3)).thenReturn(Optional.of(existente));
        when(materias.existsByNombreIgnoreCaseAndIdNot("Física", 3)).thenReturn(false);
        when(comisiones.findByMateriaId(3)).thenReturn(List.of(comision));
        when(agenda.hoy()).thenReturn(LocalDate.of(2026, 10, 19));
        when(clasesFijas.findByComisionId(10)).thenReturn(List.of());
        when(reservas.findReservasByMateria(3)).thenReturn(List.of(r));
        when(agenda.termino(r)).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () -> service.actualizar(3, cambios));
        verify(materias, never()).save(any());
    }
}
