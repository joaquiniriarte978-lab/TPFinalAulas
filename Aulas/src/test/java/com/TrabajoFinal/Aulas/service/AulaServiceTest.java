package com.TrabajoFinal.Aulas.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.TrabajoFinal.Aulas.Repository.AulaRepository;
import com.TrabajoFinal.Aulas.Repository.AvisoRepository;
import com.TrabajoFinal.Aulas.Repository.ClaseFijaRepository;
import com.TrabajoFinal.Aulas.Repository.ClaseFijaLiberadaRepository;
import com.TrabajoFinal.Aulas.Repository.MesaRepository;
import com.TrabajoFinal.Aulas.Repository.ReservaRepository;
import com.TrabajoFinal.Aulas.model.Aula;
import com.TrabajoFinal.Aulas.model.ClaseFija;
import com.TrabajoFinal.Aulas.model.Comision;
import com.TrabajoFinal.Aulas.model.Materia;
import com.TrabajoFinal.Aulas.model.Mesa;
import com.TrabajoFinal.Aulas.model.Reserva;
import com.TrabajoFinal.Aulas.model.enums.BloqueHorario;
import com.TrabajoFinal.Aulas.model.enums.DiaSemana;
import com.TrabajoFinal.Aulas.model.enums.ElementoAfectado;
import com.TrabajoFinal.Aulas.model.enums.Estado;
import com.TrabajoFinal.Aulas.model.enums.EstadoReserva;
import com.TrabajoFinal.Aulas.model.enums.Tipo;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/** HU-31: qué pasa con las computadoras de las mesas cuando un laboratorio cambia de tipo. */
@ExtendWith(MockitoExtension.class)
class AulaServiceTest {
    @Mock AulaRepository aulas;
    @Mock ReservaRepository reservas;
    @Mock AvisoRepository avisos;
    @Mock ClaseFijaRepository clasesFijas;
    @Mock ClaseFijaLiberadaRepository liberaciones;
    @Mock MesaRepository mesas;
    @Mock AgendaRules agenda;
    @InjectMocks AulaService service;

    Aula laboratorio = new Aula(4, "Lab 4", 20, Tipo.LABORATORIO, null);
    Aula cambios = new Aula(null, "Lab 4", 20, Tipo.AULA, null);

    @BeforeEach
    void setup() {
        lenient().when(aulas.findById(4)).thenReturn(Optional.of(laboratorio));
        lenient().when(aulas.save(any())).thenAnswer(call -> call.getArgument(0));
        lenient().when(agenda.hoy()).thenReturn(LocalDate.of(2026, 10, 19));
    }

    @Test
    void siDejaDeSerLaboratorioSusMesasDejanDeTenerComputadora() {
        Mesa conPc = new Mesa(1, laboratorio, 0, 0, 1, true);
        when(mesas.findByAulaIdOrderByFilaAscColumnaAsc(4)).thenReturn(List.of(conPc));

        Aula result = service.modificarAula(4, cambios);

        assertEquals(Tipo.AULA, result.getTipo());
        assertFalse(conPc.isTieneComputadora());
        verify(mesas).save(conPc);
    }

    @Test
    void noPuedeDejarDeSerLaboratorioConAvisosAbiertosSobreComputadoras() {
        when(avisos.existsByMesaAulaIdAndElementoAfectadoAndEstadoNot(
                        4, ElementoAfectado.COMPUTADORA, Estado.RESUELTO))
                .thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> service.modificarAula(4, cambios));
        assertEquals(Tipo.LABORATORIO, laboratorio.getTipo());
        verify(aulas, never()).save(any());
    }

    @Test
    void siSigueSiendoLaboratorioNoSeTocanLasComputadoras() {
        Aula mismoTipo = new Aula(null, "Lab nuevo", 25, Tipo.LABORATORIO, null);

        service.modificarAula(4, mismoTipo);

        verifyNoInteractions(mesas);
    }

    @Test
    void noSePuedeCrearAulaConNombreDuplicado() {
        Aula duplicada = new Aula(null, "  lab 4  ", 25, Tipo.AULA, null);
        when(aulas.existsByNombreIgnoreCase("lab 4")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> service.guardarAula(duplicada));
        verify(aulas, never()).save(any());
    }

    @Test
    void noSePuedeRenombrarAulaConNombreDeOtra() {
        Aula renombrada = new Aula(null, "Aula 1", 20, Tipo.LABORATORIO, null);
        when(aulas.existsByNombreIgnoreCaseAndIdNot("Aula 1", 4)).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> service.modificarAula(4, renombrada));
        verify(aulas, never()).save(any());
    }

    @Test
    void noSePuedeBajarCapacidadPorDebajoDeComisionConClaseFijaVigente() {
        Comision comision = new Comision();
        comision.setCantAlumnos(18);
        comision.setFechaFin(LocalDate.of(2026, 12, 1));
        ClaseFija cf = new ClaseFija(1, comision, laboratorio, DiaSemana.LUNES, BloqueHorario.BLOQUE_1);
        when(clasesFijas.findByAulaId(4)).thenReturn(List.of(cf));

        Aula menor = new Aula(null, "Lab 4", 15, Tipo.LABORATORIO, null);

        assertThrows(IllegalArgumentException.class, () -> service.modificarAula(4, menor));
        verify(aulas, never()).save(any());
    }

    @Test
    void noSePuedeBajarCapacidadPorDebajoDeReservaFutura() {
        Comision comision = new Comision();
        comision.setCantAlumnos(18);
        Reserva r =
                new Reserva(
                        1,
                        comision,
                        laboratorio,
                        LocalDate.of(2026, 10, 20),
                        LocalTime.of(8, 30),
                        LocalTime.of(10, 30),
                        EstadoReserva.RESERVADA);
        when(reservas.findByAulaId(4)).thenReturn(List.of(r));
        when(agenda.termino(r)).thenReturn(false);

        Aula menor = new Aula(null, "Lab 4", 15, Tipo.LABORATORIO, null);

        assertThrows(IllegalArgumentException.class, () -> service.modificarAula(4, menor));
        verify(aulas, never()).save(any());
    }

    @Test
    void noPuedeDejarDeSerLaboratorioConClaseFijaDeMateriaQueRequiereLab() {
        Materia prog = new Materia(1, "Programación", true, 2);
        Comision comision = new Comision();
        comision.setMateria(prog);
        comision.setFechaFin(LocalDate.of(2026, 12, 1));
        ClaseFija cf = new ClaseFija(1, comision, laboratorio, DiaSemana.LUNES, BloqueHorario.BLOQUE_1);
        when(clasesFijas.findByAulaId(4)).thenReturn(List.of(cf));

        assertThrows(IllegalArgumentException.class, () -> service.modificarAula(4, cambios));
        verify(aulas, never()).save(any());
    }

    @Test
    void noPuedeDejarDeSerLaboratorioConReservaFuturaDeMateriaQueRequiereLab() {
        Materia prog = new Materia(1, "Programación", true, 2);
        Comision comision = new Comision();
        comision.setMateria(prog);
        Reserva r =
                new Reserva(
                        1,
                        comision,
                        laboratorio,
                        LocalDate.of(2026, 10, 20),
                        LocalTime.of(8, 30),
                        LocalTime.of(10, 30),
                        EstadoReserva.RESERVADA);
        when(reservas.findByAulaId(4)).thenReturn(List.of(r));
        when(agenda.termino(r)).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () -> service.modificarAula(4, cambios));
        verify(aulas, never()).save(any());
    }

    @Test
    void noSePuedeBorrarAulaConReservaActiva() {
        Reserva activa =
                new Reserva(
                        1,
                        new Comision(),
                        laboratorio,
                        LocalDate.of(2026, 10, 20),
                        LocalTime.of(8, 30),
                        LocalTime.of(10, 30),
                        EstadoReserva.RESERVADA);
        when(reservas.findByAulaId(4)).thenReturn(List.of(activa));
        when(agenda.termino(activa)).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () -> service.borrarAula(4));
        verify(aulas, never()).delete(any());
    }

    @Test
    void noSePuedeBorrarAulaConAvisosSinResolver() {
        when(avisos.existsByAulaIdAndEstadoNot(4, Estado.RESUELTO)).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> service.borrarAula(4));
        verify(aulas, never()).delete(any());
    }

    @Test
    void borrarAulaConHistorialEliminaAvisosYReservasFinalizadas() {
        Reserva vieja =
                new Reserva(
                        1,
                        new Comision(),
                        laboratorio,
                        LocalDate.of(2026, 10, 1),
                        LocalTime.of(8, 30),
                        LocalTime.of(10, 30),
                        EstadoReserva.FINALIZADA);
        when(reservas.findByAulaId(4)).thenReturn(List.of(vieja));

        service.borrarAula(4);

        verify(reservas).deleteAll(List.of(vieja));
        verify(aulas).delete(laboratorio);
    }

    @Test
    void permiteCrearAulaSinUbicacionEnElPlano() {
        Aula nueva = new Aula(null, "Aula Anexo", 30, Tipo.AULA, "Pizarrón", "   ");

        Aula guardada = service.guardarAula(nueva);

        assertNull(guardada.getCodigoPlano());
        verify(aulas).save(nueva);
    }

    @Test
    void noPermiteAsignarElMismoEspacioDelPlanoAOtraAula() {
        Aula conPlano = new Aula(null, "Aula Nueva", 30, Tipo.AULA, null, "pb-aula-01");
        when(aulas.existsByCodigoPlanoIgnoreCase("PB-AULA-01")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> service.guardarAula(conPlano));
        verify(aulas, never()).save(any());
    }

    @Test
    void cargarAulasPlanoVinculaExistentesPorNombreYCreaLasFaltantes() {
        Aula aula01Existente = new Aula(10, "Aula 01", 36, Tipo.AULA, "Proyector", null);
        when(aulas.findByNombreIgnoreCase(anyString()))
                .thenAnswer(
                        call ->
                                "Aula 01".equals(call.getArgument(0))
                                        ? Optional.of(aula01Existente)
                                        : Optional.empty());

        service.cargarAulasPlano();

        assertEquals("PB-AULA-01", aula01Existente.getCodigoPlano());
        verify(aulas, atLeastOnce()).save(aula01Existente);
    }
}
