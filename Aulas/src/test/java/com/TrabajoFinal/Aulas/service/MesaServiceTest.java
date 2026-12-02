package com.TrabajoFinal.Aulas.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.TrabajoFinal.Aulas.Dtos.mesaDTO.DistribucionRequestDTO;
import com.TrabajoFinal.Aulas.Dtos.mesaDTO.MesaRequestDTO;
import com.TrabajoFinal.Aulas.Dtos.mesaDTO.MesaResponseDTO;
import com.TrabajoFinal.Aulas.Repository.AvisoRepository;
import com.TrabajoFinal.Aulas.Repository.MesaRepository;
import com.TrabajoFinal.Aulas.model.Aula;
import com.TrabajoFinal.Aulas.model.Aviso;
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

import java.util.ArrayList;
import java.util.List;

@ExtendWith(MockitoExtension.class)
class MesaServiceTest {
    @Mock MesaRepository mesas;
    @Mock AvisoRepository avisos;
    @Mock AulaService aulas;
    @InjectMocks MesaService service;

    Aula aulaComun = new Aula(3, "Aula 3", 30, Tipo.AULA, null);
    Aula laboratorio = new Aula(4, "Lab 4", 20, Tipo.LABORATORIO, null);

    @BeforeEach
    void setup() {
        lenient().when(aulas.aulaXid(3)).thenReturn(aulaComun);
        lenient().when(aulas.aulaXid(4)).thenReturn(laboratorio);
        lenient().when(mesas.saveAll(anyList())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void lasMesasNuevasSeNumeranEnOrdenDeLectura() {
        when(mesas.findByAulaIdOrderByFilaAscColumnaAsc(3)).thenReturn(new ArrayList<>());

        List<MesaResponseDTO> resultado =
                service.guardarDistribucion(3, diseno(pos(1, 0), pos(0, 1), pos(0, 0)));

        assertEquals(3, resultado.size());
        assertMesa(resultado.get(0), 0, 0, 1);
        assertMesa(resultado.get(1), 0, 1, 2);
        assertMesa(resultado.get(2), 1, 0, 3);
    }

    @Test
    void lasMesasQueSiguenSeConservanYLasQueNoSeQuitan() {
        Mesa queda = mesa(aulaComun, 10, 0, 0, false);
        Mesa sale = mesa(aulaComun, 11, 0, 1, false);
        when(mesas.findByAulaIdOrderByFilaAscColumnaAsc(3)).thenReturn(List.of(queda, sale));

        List<MesaResponseDTO> resultado = service.guardarDistribucion(3, diseno(pos(0, 0)));

        assertEquals(1, resultado.size());
        assertEquals(10, resultado.get(0).getId());
        verify(mesas).delete(sale);
        verify(mesas, never()).delete(queda);
    }

    @Test
    void noSePuedeQuitarUnaMesaConAvisosSinResolver() {
        Mesa conAviso = mesa(aulaComun, 11, 0, 1, false);
        when(mesas.findByAulaIdOrderByFilaAscColumnaAsc(3)).thenReturn(List.of(conAviso));
        when(avisos.existsByMesaIdAndEstadoNot(11, Estado.RESUELTO)).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> service.guardarDistribucion(3, diseno()));
        verify(mesas, never()).delete(any());
    }

    @Test
    void alQuitarUnaMesaSusAvisosResueltosQuedanComoAvisosGeneralesDelAula() {
        Mesa sale = mesa(aulaComun, 11, 0, 1, false);
        Aviso resuelto = new Aviso();
        resuelto.setMesa(sale);
        resuelto.setElementoAfectado(ElementoAfectado.MESA);
        when(mesas.findByAulaIdOrderByFilaAscColumnaAsc(3)).thenReturn(List.of(sale));
        when(avisos.findByMesaId(11)).thenReturn(List.of(resuelto));

        service.guardarDistribucion(3, diseno());

        assertNull(resuelto.getMesa());
        assertNull(resuelto.getElementoAfectado());
        verify(avisos).save(resuelto);
        verify(mesas).delete(sale);
    }

    @Test
    void noSePermitenDosMesasEnLaMismaPosicion() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.guardarDistribucion(3, diseno(pos(2, 2), pos(2, 2))));
        verify(mesas, never()).saveAll(anyList());
    }

    @Test
    void unAulaComunNoPuedeTenerComputadoras() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.guardarDistribucion(3, diseno(conPc(0, 0))));
        verify(mesas, never()).saveAll(anyList());
    }

    @Test
    void unLaboratorioGuardaQueMesasTienenComputadora() {
        when(mesas.findByAulaIdOrderByFilaAscColumnaAsc(4)).thenReturn(new ArrayList<>());

        List<MesaResponseDTO> resultado =
                service.guardarDistribucion(4, diseno(conPc(0, 0), pos(0, 1)));

        assertTrue(resultado.get(0).isTieneComputadora());
        assertFalse(resultado.get(1).isTieneComputadora());
    }

    @Test
    void noSePuedeQuitarUnaComputadoraConAvisosSinResolverSobreElla() {
        Mesa conPc = mesa(laboratorio, 20, 0, 0, true);
        when(mesas.findByAulaIdOrderByFilaAscColumnaAsc(4)).thenReturn(List.of(conPc));
        when(avisos.existsByMesaIdAndElementoAfectadoAndEstadoNot(
                        20, ElementoAfectado.COMPUTADORA, Estado.RESUELTO))
                .thenReturn(true);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.guardarDistribucion(4, diseno(pos(0, 0))));
        assertTrue(conPc.isTieneComputadora());
    }

    DistribucionRequestDTO diseno(MesaRequestDTO... mesas) {
        DistribucionRequestDTO dto = new DistribucionRequestDTO();
        dto.setMesas(List.of(mesas));
        return dto;
    }

    MesaRequestDTO pos(int fila, int columna) {
        return new MesaRequestDTO(fila, columna, false);
    }

    MesaRequestDTO conPc(int fila, int columna) {
        return new MesaRequestDTO(fila, columna, true);
    }

    Mesa mesa(Aula aula, int id, int fila, int columna, boolean tieneComputadora) {
        return new Mesa(id, aula, fila, columna, 0, tieneComputadora);
    }

    void assertMesa(MesaResponseDTO mesa, int fila, int columna, int numero) {
        assertEquals(fila, mesa.getFila());
        assertEquals(columna, mesa.getColumna());
        assertEquals(numero, mesa.getNumero());
    }
}
