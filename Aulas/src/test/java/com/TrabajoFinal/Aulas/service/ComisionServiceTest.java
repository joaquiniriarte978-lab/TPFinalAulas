package com.TrabajoFinal.Aulas.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.TrabajoFinal.Aulas.Dtos.comisionDTO.ClaseFijaDTO;
import com.TrabajoFinal.Aulas.Dtos.comisionDTO.ComisionRequestDTO;
import com.TrabajoFinal.Aulas.Repository.*;
import com.TrabajoFinal.Aulas.model.*;
import com.TrabajoFinal.Aulas.model.enums.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class ComisionServiceTest {
    @Mock ComisionRepository comisiones;
    @Mock MateriaRepository materias;
    @Mock ProfesorRepository profesores;
    @Mock ClaseFijaRepository clases;
    @Mock ReservaRepository reservas;
    @Mock ClaseFijaLiberadaRepository liberaciones;
    @Mock ClaseFavoritaRepository favoritas;
    @Mock AulaRepository aulas;
    @Mock AgendaRules agenda;

    @InjectMocks ComisionService comisionService;
    @InjectMocks ClaseFijaService claseFijaService;

    Profesor profesor;
    Materia materia;
    LocalDate hoy = LocalDate.of(2026, 10, 19);

    @BeforeEach
    void setup() {
        Usuario u = new Usuario(1, "Ana", "ana@test.com", "hash", Rol.PROFESOR);
        materia = new Materia(2, "Programación", false, 2);
        profesor = new Profesor();
        profesor.setId(10);
        profesor.setUsuario(u);
        profesor.setMaterias(List.of(materia));

        lenient().when(agenda.hoy()).thenReturn(hoy);
        lenient().when(profesores.findById(10)).thenReturn(Optional.of(profesor));
        lenient().when(materias.findById(2)).thenReturn(Optional.of(materia));
    }

    @Test
    void noSePuedeCrearComisionConFechaDeInicioEnElPasado() {
        ComisionRequestDTO dto = request(hoy.minusDays(1), hoy.plusMonths(3));

        assertThrows(IllegalArgumentException.class, () -> comisionService.guardar(dto));
        verify(comisiones, never()).save(any());
    }

    @Test
    void noSePuedeCrearComisionDuplicadaEnPeriodoSuperpuesto() {
        Comision existente =
                new Comision(
                        5,
                        profesor,
                        materia,
                        20,
                        Horario.MAÑANA,
                        hoy.plusDays(5),
                        hoy.plusMonths(4));
        when(comisiones.findByMateriaIdAndProfesorIdAndHorario(2, 10, Horario.MAÑANA))
                .thenReturn(List.of(existente));

        ComisionRequestDTO dto = request(hoy.plusDays(10), hoy.plusMonths(4));

        assertThrows(IllegalArgumentException.class, () -> comisionService.guardar(dto));
        verify(comisiones, never()).save(any());
    }

    @Test
    void noSePuedeAsignarClaseFijaAComisionQueYaFinalizo() {
        Comision terminada =
                new Comision(
                        5,
                        profesor,
                        materia,
                        20,
                        Horario.MAÑANA,
                        hoy.minusMonths(4),
                        hoy.minusDays(1));
        Aula aula = new Aula(1, "Aula 1", 30, Tipo.AULA, null);
        when(comisiones.findById(5)).thenReturn(Optional.of(terminada));
        when(aulas.findById(1)).thenReturn(Optional.of(aula));

        ClaseFijaDTO dto = new ClaseFijaDTO();
        dto.setId_comision(5);
        dto.setId_aula(1);
        dto.setDiaSemana(DiaSemana.LUNES);
        dto.setBloqueHorario(BloqueHorario.BLOQUE_1);

        assertThrows(IllegalArgumentException.class, () -> claseFijaService.crearOActualizar(dto));
        verify(clases, never()).save(any());
    }

    private ComisionRequestDTO request(LocalDate inicio, LocalDate fin) {
        ComisionRequestDTO dto = new ComisionRequestDTO();
        dto.setId_profesor(10);
        dto.setId_materia(2);
        dto.setCantAlumnos(20);
        dto.setHorario(Horario.MAÑANA);
        dto.setFechaInicio(inicio);
        dto.setFechaFin(fin);
        return dto;
    }
}
