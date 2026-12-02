package com.TrabajoFinal.Aulas.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.TrabajoFinal.Aulas.Repository.AulaRepository;
import com.TrabajoFinal.Aulas.Repository.AvisoRepository;
import com.TrabajoFinal.Aulas.Repository.ClaseFijaRepository;
import com.TrabajoFinal.Aulas.Repository.MesaRepository;
import com.TrabajoFinal.Aulas.Repository.ReservaRepository;
import com.TrabajoFinal.Aulas.model.Aula;
import com.TrabajoFinal.Aulas.model.Mesa;
import com.TrabajoFinal.Aulas.model.enums.ElementoAfectado;
import com.TrabajoFinal.Aulas.model.enums.Estado;
import com.TrabajoFinal.Aulas.model.enums.Tipo;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

/** HU-31: qué pasa con las computadoras de las mesas cuando un laboratorio cambia de tipo. */
@ExtendWith(MockitoExtension.class)
class AulaServiceTest {
    @Mock AulaRepository aulas;
    @Mock ReservaRepository reservas;
    @Mock AvisoRepository avisos;
    @Mock ClaseFijaRepository clasesFijas;
    @Mock MesaRepository mesas;
    @InjectMocks AulaService service;

    Aula laboratorio = new Aula(4, "Lab 4", 20, Tipo.LABORATORIO, null);
    Aula cambios = new Aula(null, "Lab 4", 20, Tipo.AULA, null);

    @BeforeEach
    void setup() {
        lenient().when(aulas.findById(4)).thenReturn(Optional.of(laboratorio));
        lenient().when(aulas.save(any())).thenAnswer(call -> call.getArgument(0));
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
}
