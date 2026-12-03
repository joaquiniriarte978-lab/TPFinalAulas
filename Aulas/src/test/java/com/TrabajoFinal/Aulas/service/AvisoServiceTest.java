package com.TrabajoFinal.Aulas.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.TrabajoFinal.Aulas.Dtos.avisoDTO.AvisoEdicionDTO;
import com.TrabajoFinal.Aulas.Dtos.avisoDTO.AvisoRequestDTO;
import com.TrabajoFinal.Aulas.Repository.AulaRepository;
import com.TrabajoFinal.Aulas.Repository.AvisoRepository;
import com.TrabajoFinal.Aulas.Repository.ClaseFijaRepository;
import com.TrabajoFinal.Aulas.Repository.MesaRepository;
import com.TrabajoFinal.Aulas.Repository.ReservaRepository;
import com.TrabajoFinal.Aulas.Repository.UsuarioRepository;
import com.TrabajoFinal.Aulas.model.Aula;
import com.TrabajoFinal.Aulas.model.Aviso;
import com.TrabajoFinal.Aulas.model.Mesa;
import com.TrabajoFinal.Aulas.model.Usuario;
import com.TrabajoFinal.Aulas.model.enums.ElementoAfectado;
import com.TrabajoFinal.Aulas.model.enums.Estado;
import com.TrabajoFinal.Aulas.model.enums.Rol;
import com.TrabajoFinal.Aulas.model.enums.Tipo;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class AvisoServiceTest {
    @Mock AgendaRules agenda;
    @Mock AvisoRepository avisos;
    @Mock AulaRepository aulas;
    @Mock UsuarioRepository usuarios;
    @Mock ReservaRepository reservas;
    @Mock ClaseFijaRepository clasesFijas;
    @Mock MesaRepository mesas;
    @InjectMocks AvisoService service;

    Aviso aviso;

    @BeforeEach
    void setup() {
        Usuario autor = new Usuario(5, "Ana", "ana@test.com", "hash", Rol.PROFESOR);
        Aula aula = new Aula(3, "Aula 3", 30, null, null);
        aviso = new Aviso();
        aviso.setId(9);
        aviso.setAula(aula);
        aviso.setUsuario(autor);
        aviso.setMensaje("Proyector roto");
        aviso.setEstado(Estado.PENDIENTE);
        aviso.setFecha(LocalDate.of(2026, 5, 1));
        lenient().when(avisos.findById(9)).thenReturn(Optional.of(aviso));
        lenient().when(avisos.save(any())).thenAnswer(call -> call.getArgument(0));
        lenient().when(agenda.hoy()).thenReturn(LocalDate.of(2026, 5, 10));
    }

    @Test
    void cambiarEstadoActualizaEstadoYFecha() {
        Aviso result = service.cambiarEstado(9, Estado.EN_REVISION);

        assertEquals(Estado.EN_REVISION, result.getEstado());
        assertEquals(LocalDate.of(2026, 5, 10), result.getFechaActualizacion());
    }

    @Test
    void cambiarEstadoAlMismoEstadoSeRechaza() {
        assertThrows(IllegalArgumentException.class, () -> service.cambiarEstado(9, Estado.PENDIENTE));
        verify(avisos, never()).save(any());
    }

    @Test
    void cambiarEstadoDeEnRevisionAResueltoFunciona() {
        aviso.setEstado(Estado.EN_REVISION);

        Aviso result = service.cambiarEstado(9, Estado.RESUELTO);

        assertEquals(Estado.RESUELTO, result.getEstado());
        assertEquals(LocalDate.of(2026, 5, 10), result.getFechaActualizacion());
    }

    @Test
    void noSePuedeSaltearEstadoNiVolverAtras() {
        assertThrows(IllegalArgumentException.class, () -> service.cambiarEstado(9, Estado.RESUELTO));

        aviso.setEstado(Estado.EN_REVISION);
        assertThrows(IllegalArgumentException.class, () -> service.cambiarEstado(9, Estado.PENDIENTE));

        aviso.setEstado(Estado.RESUELTO);
        assertThrows(IllegalArgumentException.class, () -> service.cambiarEstado(9, Estado.EN_REVISION));
        assertThrows(IllegalArgumentException.class, () -> service.cambiarEstado(9, Estado.PENDIENTE));

        verify(avisos, never()).save(any());
    }

    @Test
    void noSePuedeBorrarUnAvisoNoResuelto() {
        assertThrows(IllegalArgumentException.class, () -> service.borrarAviso(9));
        verify(avisos, never()).delete(any());
    }

    @Test
    void sePuedeBorrarUnAvisoResuelto() {
        aviso.setEstado(Estado.RESUELTO);
        service.borrarAviso(9);
        verify(avisos).delete(aviso);
    }

    @Test
    void elAutorNoPuedeEditarUnAvisoQueYaNoEstaPendiente() {
        aviso.setEstado(Estado.EN_REVISION);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.modificarAvisoProfesor(9, edicion("Editado"), "ana@test.com"));
        verify(avisos, never()).save(any());
    }

    @Test
    void otroUsuarioNoPuedeEditarElAviso() {
        assertThrows(
                AccessDeniedException.class,
                () -> service.modificarAvisoProfesor(9, edicion("Editado"), "otro@test.com"));
    }

    @Test
    void alEditarSoloCambiaElMensajeYLaMesaSeConserva() {
        Mesa mesa = new Mesa(7, aviso.getAula(), 0, 0, 1, false);
        aviso.setMesa(mesa);
        aviso.setElementoAfectado(ElementoAfectado.MESA);

        Aviso result = service.modificarAvisoProfesor(9, edicion("Nuevo texto"), "ana@test.com");

        assertEquals("Nuevo texto", result.getMensaje());
        assertEquals(mesa, result.getMesa());
        assertEquals(3, result.getAula().getId());
    }

    // --- HU-31: avisos sobre mesas y computadoras ---

    @Test
    void elProfesorSinClaseEnElAulaNoPuedeReportar() {
        prepararProfesorYAula(laboratorio);
        // Sin reservas terminadas ni clase fija en el aula (los mocks devuelven false).

        assertThrows(RuntimeException.class, () -> service.guardarAviso(nuevo(4, 7, null), EMAIL));
        verify(avisos, never()).save(any());
    }

    @Test
    void unAvisoSinMesaEsUnProblemaGeneralDelAula() {
        prepararProfesorConClaseEn(laboratorio);

        Aviso result = service.guardarAviso(nuevo(4, null, null), EMAIL);

        assertNull(result.getMesa());
        assertNull(result.getElementoAfectado());
        assertEquals(Estado.PENDIENTE, result.getEstado());
    }

    @Test
    void sinIndicarElementoElAvisoEsSobreLaMesa() {
        prepararProfesorConClaseEn(laboratorio);
        Mesa mesa = new Mesa(7, laboratorio, 0, 0, 1, true);
        when(mesas.findById(7)).thenReturn(Optional.of(mesa));

        Aviso result = service.guardarAviso(nuevo(4, 7, null), EMAIL);

        assertEquals(mesa, result.getMesa());
        assertEquals(ElementoAfectado.MESA, result.getElementoAfectado());
    }

    @Test
    void sePuedeReportarLaComputadoraDeUnaMesaDeLaboratorio() {
        prepararProfesorConClaseEn(laboratorio);
        when(mesas.findById(7)).thenReturn(Optional.of(new Mesa(7, laboratorio, 0, 0, 1, true)));

        Aviso result = service.guardarAviso(nuevo(4, 7, ElementoAfectado.COMPUTADORA), EMAIL);

        assertEquals(ElementoAfectado.COMPUTADORA, result.getElementoAfectado());
    }

    @Test
    void noSePuedeReportarLaComputadoraDeUnaMesaQueNoTiene() {
        prepararProfesorConClaseEn(laboratorio);
        when(mesas.findById(7)).thenReturn(Optional.of(new Mesa(7, laboratorio, 0, 0, 1, false)));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.guardarAviso(nuevo(4, 7, ElementoAfectado.COMPUTADORA), EMAIL));
        verify(avisos, never()).save(any());
    }

    @Test
    void laMesaTieneQueSerDelAulaElegida() {
        prepararProfesorConClaseEn(laboratorio);
        Aula otraAula = new Aula(8, "Aula 8", 30, Tipo.AULA, null);
        when(mesas.findById(7)).thenReturn(Optional.of(new Mesa(7, otraAula, 0, 0, 1, false)));

        assertThrows(
                IllegalArgumentException.class,
                () -> service.guardarAviso(nuevo(4, 7, null), EMAIL));
        verify(avisos, never()).save(any());
    }

    @Test
    void noSePuedeDuplicarAvisoSinResolverSobreMismaMesaYElemento() {
        prepararProfesorConClaseEn(laboratorio);
        when(mesas.findById(7)).thenReturn(Optional.of(new Mesa(7, laboratorio, 0, 0, 1, true)));
        when(avisos.existsByMesaIdAndElementoAfectadoAndEstadoNot(
                        7, ElementoAfectado.COMPUTADORA, Estado.RESUELTO))
                .thenReturn(true);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.guardarAviso(nuevo(4, 7, ElementoAfectado.COMPUTADORA), EMAIL));
        verify(avisos, never()).save(any());
    }

    @Test
    void noSePuedeDuplicarAvisoGeneralSinResolverEnMismaAula() {
        prepararProfesorConClaseEn(laboratorio);
        when(avisos.existsByUsuarioIdAndAulaIdAndMesaIsNullAndEstadoNot(5, 4, Estado.RESUELTO))
                .thenReturn(true);

        assertThrows(
                IllegalArgumentException.class,
                () -> service.guardarAviso(nuevo(4, null, null), EMAIL));
        verify(avisos, never()).save(any());
    }

    static final String EMAIL = "ana@test.com";
    Aula laboratorio = new Aula(4, "Lab 4", 20, Tipo.LABORATORIO, null);

    void prepararProfesorYAula(Aula aula) {
        when(aulas.findById(aula.getId())).thenReturn(Optional.of(aula));
        when(usuarios.findByEmail(EMAIL)).thenReturn(Optional.of(aviso.getUsuario()));
    }

    /** El profesor tiene una clase fija vigente en el aula, así que puede reportar. */
    void prepararProfesorConClaseEn(Aula aula) {
        prepararProfesorYAula(aula);
        when(clasesFijas.tieneClaseFijaActiva(eq(EMAIL), eq(aula.getId()), any())).thenReturn(true);
    }

    AvisoRequestDTO nuevo(Integer idAula, Integer idMesa, ElementoAfectado elemento) {
        AvisoRequestDTO dto = new AvisoRequestDTO();
        dto.setId_aula(idAula);
        dto.setId_mesa(idMesa);
        dto.setElementoAfectado(elemento);
        dto.setMensaje("No funciona");
        return dto;
    }

    AvisoEdicionDTO edicion(String mensaje) {
        AvisoEdicionDTO dto = new AvisoEdicionDTO();
        dto.setMensaje(mensaje);
        return dto;
    }
}
