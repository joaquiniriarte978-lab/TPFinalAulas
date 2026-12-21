package com.TrabajoFinal.Aulas.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.TrabajoFinal.Aulas.Controller.ClasesController;
import com.TrabajoFinal.Aulas.Dtos.avisoDTO.AvisoEdicionDTO;
import com.TrabajoFinal.Aulas.Dtos.avisoDTO.AvisoRequestDTO;
import com.TrabajoFinal.Aulas.Dtos.comisionDTO.*;
import com.TrabajoFinal.Aulas.Dtos.reservaDTO.ReservaRequestDTO;
import com.TrabajoFinal.Aulas.Dtos.usuarioDTO.UsuarioRequestDTO;
import com.TrabajoFinal.Aulas.Repository.*;
import com.TrabajoFinal.Aulas.model.*;
import com.TrabajoFinal.Aulas.model.enums.*;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.*;
import java.util.*;
import java.util.concurrent.*;

@SpringBootTest(
        properties =
                "spring.datasource.url=${agenda.test.url:jdbc:h2:mem:agenda-test;MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000}")
@AutoConfigureMockMvc
@Import(ReservaServiceTest.Tiempo.class)
class ReservaServiceTest {
    @TestConfiguration
    static class Tiempo {
        @Bean
        @Primary
        Clock relojDePrueba() {
            return Clock.fixed(
                    Instant.parse("2026-10-19T08:00:00Z"),
                    ZoneId.of("America/Argentina/Buenos_Aires"));
        }
    }

    @Autowired ReservaService service;
    @Autowired ClaseFijaService claseService;
    @Autowired ComisionService comisionService;
    @Autowired ProfesorService profesorService;
    @Autowired UsuarioService usuarioService;
    @Autowired AvisoService avisoService;
    @Autowired ClasesController consulta;
    @Autowired ReservaRepository reservas;
    @Autowired ClaseFijaRepository clases;
    @Autowired ClaseFijaLiberadaRepository liberaciones;
    @Autowired ComisionRepository comisiones;
    @Autowired ProfesorRepository profesores;
    @Autowired UsuarioRepository usuarios;
    @Autowired MateriaRepository materias;
    @Autowired AulaRepository aulas;
    @Autowired AvisoRepository avisos;
    @Autowired AgendaRules agenda;
    @Autowired PlatformTransactionManager transactions;
    @Autowired MockMvc mvc;
    final LocalDate lunes = LocalDate.of(2026, 10, 19);
    Aula original, destino;
    Comision propia, ajena;
    Profesor profesor;
    Materia materia;

    @BeforeEach
    void datos() {
        new TransactionTemplate(transactions)
                .executeWithoutResult(
                        status -> {
                            avisos.deleteAll();
                            avisos.flush();
                            liberaciones.deleteAll();
                            liberaciones.flush();
                            reservas.deleteAll();
                            reservas.flush();
                            clases.deleteAll();
                            clases.flush();
                            comisiones.deleteAll();
                            comisiones.flush();
                            profesores.deleteAll();
                            profesores.flush();
                            usuarios.deleteAll();
                            usuarios.flush();
                            materias.deleteAll();
                            materias.flush();
                            aulas.deleteAll();
                            aulas.flush();
                            materia = materias.save(new Materia(null, "Programación", false, 2));
                            usuarios.save(
                                    new Usuario(
                                            null, "Alumno", "alumno@test.com", "hash", Rol.ALUMNO));
                            var u =
                                    usuarios.save(
                                            new Usuario(
                                                    null,
                                                    "Ana",
                                                    "ana@test.com",
                                                    "hash",
                                                    Rol.PROFESOR));
                            profesor =
                                    profesores.save(
                                            new Profesor(
                                                    null,
                                                    u,
                                                    new ArrayList<>(List.of(materia)),
                                                    null));
                            var otro =
                                    usuarios.save(
                                            new Usuario(
                                                    null,
                                                    "Luis",
                                                    "luis@test.com",
                                                    "hash",
                                                    Rol.PROFESOR));
                            var p2 =
                                    profesores.save(
                                            new Profesor(
                                                    null,
                                                    otro,
                                                    new ArrayList<>(List.of(materia)),
                                                    null));
                            original =
                                    aulas.save(
                                            new Aula(
                                                    null,
                                                    "Aula Norte",
                                                    40,
                                                    Tipo.AULA,
                                                    "Proyector"));
                            destino =
                                    aulas.save(
                                            new Aula(null, "Aula Sur", 40, Tipo.LABORATORIO, "PC"));
                            propia =
                                    comisiones.save(
                                            new Comision(
                                                    null,
                                                    profesor,
                                                    materia,
                                                    20,
                                                    Horario.MAÑANA,
                                                    lunes.minusDays(1),
                                                    lunes.plusMonths(3)));
                            ajena =
                                    comisiones.save(
                                            new Comision(
                                                    null,
                                                    p2,
                                                    materia,
                                                    20,
                                                    Horario.MAÑANA,
                                                    lunes.minusDays(1),
                                                    lunes.plusMonths(3)));
                        });
    }

    ReservaRequestDTO pedido(
            Comision c, Aula a, LocalDate fecha, String inicio, String fin, boolean liberar) {
        var d = new ReservaRequestDTO();
        d.setId_comision(c.getId());
        d.setId_aula(a.getId());
        d.setFecha(fecha);
        d.setHoraInicio(LocalTime.parse(inicio));
        d.setHoraFin(LocalTime.parse(fin));
        d.setLiberarClaseFija(liberar);
        return d;
    }

    Reserva crear(Comision c, Aula a, LocalDate fecha, boolean liberar) {
        return service.hacerReserva(
                pedido(c, a, fecha, "08:30", "10:30", liberar),
                c.getProfesor().getUsuario().getEmail(),
                false);
    }

    ReservaRequestDTO tutoria(Aula aula) {
        var d = new ReservaRequestDTO();
        d.setId_materia_tutoria(materia.getId());
        d.setId_aula(aula.getId());
        d.setFecha(lunes);
        d.setHoraInicio(LocalTime.of(8, 30));
        d.setHoraFin(LocalTime.of(10, 30));
        return d;
    }

    @Test
    void profesorSinComisionesReservaConsultaEditaYCancelaTutoria() throws Exception {
        comisiones.delete(propia);
        mvc.perform(post("/api/reservas")
                        .with(user("ana@test.com").roles("PROFESOR"))
                        .contentType("application/json")
                        .content("""
                                {"id_materia_tutoria": %d, "id_aula": %d, "fecha": "%s",
                                 "horaInicio": "18:30", "horaFin": "20:30"}
                                """.formatted(materia.getId(), original.getId(), lunes)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id_comision").isEmpty())
                .andExpect(jsonPath("$.id_materia_tutoria").value(materia.getId()))
                .andExpect(jsonPath("$.profesorNombre").value("Ana"))
                .andExpect(jsonPath("$.propia").value(true))
                .andExpect(jsonPath("$.editable").value(true));
        var clase = consulta.listar(lunes, materia.getId(), original.getId()).getFirst();
        assertEquals("TUTORIA", clase.origen());
        assertNull(clase.comisionId());
        assertFalse(clase.favorita());
        var id = reservas.findReservasByMateria(materia.getId()).getFirst().getId();
        assertThrows(AccessDeniedException.class,
                () -> service.modificarReserva(id, tutoria(destino), "luis@test.com", false));
        assertThrows(AccessDeniedException.class,
                () -> service.cancelarReserva(id, "luis@test.com", false));
        assertThrows(IllegalArgumentException.class,
                () -> profesorService.asignar(profesor.getId(), List.of()));
        service.modificarReserva(id, tutoria(destino), "ana@test.com", false);
        assertEquals(destino.getId(), service.listarXId(id).getAula().getId());
        service.cancelarReserva(id, "ana@test.com", false);
        assertEquals(0, reservas.count());
    }

    @Test
    void tutoriaRequiereSoloUnaMateriaAsignada() {
        var d = tutoria(original);
        d.setId_materia_tutoria(null);
        assertThrows(IllegalArgumentException.class,
                () -> service.hacerReserva(d, "ana@test.com", false));
        d.setId_materia_tutoria(materias.save(new Materia(null, "Física", false, 1)).getId());
        assertThrows(IllegalArgumentException.class,
                () -> service.hacerReserva(d, "ana@test.com", false));
        d.setId_materia_tutoria(materia.getId());
        d.setId_comision(propia.getId());
        assertThrows(IllegalArgumentException.class,
                () -> service.hacerReserva(d, "ana@test.com", false));
        assertEquals(0, reservas.count());
    }

    @Test
    void tutoriaNoLiberaClasesNiSeSuperponeConReservas() {
        fija();
        assertThrows(IllegalArgumentException.class,
                () -> service.hacerReserva(tutoria(destino), "ana@test.com", false));
        assertThrows(IllegalArgumentException.class,
                () -> service.hacerReserva(tutoria(original), "luis@test.com", false));
        assertEquals(0, liberaciones.count());
        crear(ajena, destino, lunes, false);
        var d = tutoria(aulas.save(new Aula(null, "Aula Este", 30, Tipo.AULA, null)));
        assertThrows(IllegalArgumentException.class,
                () -> service.hacerReserva(d, "luis@test.com", false));
    }

    @Test
    void tutoriaBloqueaAulaYProfesorParaOtrasReservasYClases() {
        service.hacerReserva(tutoria(destino), "ana@test.com", false);
        assertThrows(IllegalArgumentException.class,
                () -> service.hacerReserva(tutoria(original), "ana@test.com", false));
        assertThrows(IllegalArgumentException.class,
                () -> service.hacerReserva(tutoria(destino), "luis@test.com", false));
        assertThrows(IllegalArgumentException.class, () -> crear(ajena, destino, lunes, false));
        assertThrows(IllegalArgumentException.class, () -> crear(propia, original, lunes, false));
        assertThrows(IllegalArgumentException.class, this::fija);
        crear(ajena, original, lunes, false);
        assertEquals(2, reservas.count());
    }

    ClaseFija fija() {
        var d = new ClaseFijaDTO();
        d.setId_comision(propia.getId());
        d.setId_aula(original.getId());
        d.setDiaSemana(DiaSemana.LUNES);
        d.setHoraInicio(LocalTime.of(8, 30));
        d.setHoraFin(LocalTime.of(10, 30));
        return claseService.crearOActualizar(d);
    }

    @Test
    void cadaClaseEsUnTomoYNoSuperaLosTomosSemanales() {
        var cf = fija();
        assertEquals(BloqueHorario.BLOQUE_1, cf.getBloqueHorario());
        var d = new ClaseFijaDTO();
        d.setId_comision(propia.getId());
        d.setId_aula(original.getId());
        d.setDiaSemana(DiaSemana.MARTES);
        d.setBloqueHorario(BloqueHorario.BLOQUE_2);
        claseService.crearOActualizar(d);
        assertEquals(2, clases.countByComisionId(propia.getId()));
        d.setDiaSemana(DiaSemana.MIERCOLES);
        assertThrows(IllegalArgumentException.class, () -> claseService.crearOActualizar(d));
        d.setId(cf.getId());
        claseService.crearOActualizar(d);
        assertEquals(2, clases.countByComisionId(propia.getId()));
    }

    @Test
    void laClaseDebeUsarUnBloqueFijoDelTurno() {
        var d = new ClaseFijaDTO();
        d.setId_comision(propia.getId());
        d.setId_aula(original.getId());
        d.setDiaSemana(DiaSemana.LUNES);
        d.setHoraInicio(LocalTime.of(8, 0));
        d.setHoraFin(LocalTime.of(10, 0));
        assertThrows(IllegalArgumentException.class, () -> claseService.crearOActualizar(d));
        d.setBloqueHorario(BloqueHorario.BLOQUE_5);
        assertThrows(IllegalArgumentException.class, () -> claseService.crearOActualizar(d));
    }

    ComisionRequestDTO edicion() {
        var d = new ComisionRequestDTO();
        d.setId_profesor(profesor.getId());
        d.setId_materia(materia.getId());
        d.setCantAlumnos(20);
        d.setHorario(Horario.MAÑANA);
        d.setFechaInicio(propia.getFechaInicio());
        d.setFechaFin(propia.getFechaFin());
        return d;
    }

    @Test
    void confirmacionNoGuardaCambiosHastaAceptar() {
        fija();
        var e =
                assertThrows(
                        IllegalArgumentException.class, () -> crear(propia, destino, lunes, false));
        assertTrue(e.getMessage().startsWith("CONFIRMACION_LIBERAR_AULA:"));
        assertEquals(0, reservas.count());
        assertEquals(0, liberaciones.count());
        var r = crear(propia, destino, lunes, true);
        assertEquals(
                r.getId(),
                liberaciones.findByReservaId(r.getId()).orElseThrow().getReserva().getId());
        assertEquals(1, reservas.count());
        assertEquals(1, liberaciones.count());
    }

    @Test
    void reservaQueNoSeSuperponeConLaClaseFijaNoLaLibera() {
        fija();
        var r =
                service.hacerReserva(
                        pedido(propia, destino, lunes, "11:00", "13:00", false),
                        "ana@test.com",
                        false);
        assertTrue(liberaciones.findByReservaId(r.getId()).isEmpty());
        assertEquals(0, liberaciones.count());
        var aulasDelDia =
                consulta.listar(lunes, null, null).stream()
                        .map(ClasesController.Clase::aulaId)
                        .toList();
        assertEquals(List.of(original.getId(), destino.getId()), aulasDelDia);
    }

    @Test
    void destinoOcupadoRevierteReservaYLiberacion() {
        fija();
        crear(ajena, destino, lunes, false);
        assertThrows(IllegalArgumentException.class, () -> crear(propia, destino, lunes, true));
        assertEquals(1, reservas.count());
        assertEquals(0, liberaciones.count());
    }

    @Test
    void liberacionSoloAfectaFechaElegidaYAlumnoVeAulaEfectiva() throws Exception {
        fija();
        crear(propia, destino, lunes, true);
        assertEquals(destino.getId(), consulta.listar(lunes, null, null).getFirst().aulaId());
        assertEquals(
                original.getId(),
                consulta.listar(lunes.plusWeeks(1), null, null).getFirst().aulaId());
        crear(ajena, original, lunes, false);
        assertThrows(
                IllegalArgumentException.class,
                () -> crear(ajena, original, lunes.plusWeeks(1), false));
        mvc.perform(
                        get("/api/clases")
                                .param("fecha", lunes.toString())
                                .param("materiaId", materia.getId().toString())
                                .with(user("alumno").roles("ALUMNO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(
                        content()
                                .string(
                                        org.hamcrest.Matchers.not(
                                                org.hamcrest.Matchers.containsString("hash"))));
        mvc.perform(
                        post("/api/reservas")
                                .with(user("alumno").roles("ALUMNO"))
                                .contentType("application/json")
                                .content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/reservas").with(user("alumno").roles("ALUMNO")))
                .andExpect(status().isForbidden());
        mvc.perform(
                        post("/api/clase-fija")
                                .with(user("prof").roles("PROFESOR"))
                                .contentType("application/json")
                                .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void editarExcluyeLaPropiaReservaYConservaLiberacion() {
        fija();
        var r = crear(propia, destino, lunes, true);
        service.modificarReserva(
                r.getId(),
                pedido(propia, destino, lunes, "08:30", "10:30", false),
                "ana@test.com",
                false);
        assertEquals(1, reservas.count());
        assertEquals(1, liberaciones.count());
        service.modificarReserva(
                r.getId(),
                pedido(propia, destino, lunes.plusDays(1), "08:30", "10:30", false),
                "ana@test.com",
                false);
        assertEquals(0, liberaciones.count());
        assertEquals(original.getId(), consulta.listar(lunes, null, null).getFirst().aulaId());
    }

    @Test
    void cancelarRestauraClaseFijaYQuitaReserva() {
        fija();
        var r = crear(propia, destino, lunes, true);
        service.cancelarReserva(r.getId(), "ana@test.com", false);
        assertEquals(0, reservas.count());
        assertEquals(0, liberaciones.count());
        assertEquals(original.getId(), consulta.listar(lunes, null, null).getFirst().aulaId());
    }

    @Test
    void cancelarUnaReservaAnteriorAlVinculoTambienRestauraLaClase() {
        fija();
        var r = crear(propia, destino, lunes, true);
        var l = liberaciones.findByReservaId(r.getId()).orElseThrow();
        l.setReserva(null);
        liberaciones.save(l);
        service.cancelarReserva(r.getId(), "ana@test.com", false);
        assertEquals(0, liberaciones.count());
        assertEquals(0, reservas.count());
        assertEquals(original.getId(), consulta.listar(lunes, null, null).getFirst().aulaId());
    }

    @Test
    void depurarHistorialConservaLaExcepcionDeLaClaseOriginal() {
        var cf = fija();
        var r = new Reserva();
        r.setComision(propia);
        r.setAula(destino);
        r.setFecha(lunes.minusWeeks(1));
        r.setHoraInicio(LocalTime.of(8, 30));
        r.setHoraFin(LocalTime.of(10, 30));
        r.setEstadoReserva(EstadoReserva.FINALIZADA);
        r = reservas.save(r);
        var l = new ClaseFijaLiberada();
        l.setClaseFija(cf);
        l.setFecha(r.getFecha());
        l.setReserva(r);
        liberaciones.save(l);
        service.eliminarReserva(r.getId(), "ana@test.com", false);
        assertEquals(0, reservas.count());
        assertEquals(1, liberaciones.count());
        assertNull(liberaciones.findAll().getFirst().getReserva());
    }

    @Test
    void restauracionOcupadaRevierteEdicionYCancelacion() {
        fija();
        var r = crear(propia, destino, lunes, true);
        crear(ajena, original, lunes, false);
        assertThrows(
                IllegalArgumentException.class,
                () -> service.cancelarReserva(r.getId(), "ana@test.com", false));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        service.modificarReserva(
                                r.getId(),
                                pedido(propia, destino, lunes.plusDays(1), "08:30", "10:30", false),
                                "ana@test.com",
                                false));
        assertEquals(lunes, reservas.findById(r.getId()).orElseThrow().getFecha());
        assertEquals(2, reservas.count());
        assertEquals(1, liberaciones.count());
    }

    @Test
    void dosSolicitudesSimultaneasNoDuplicanOcupacion() throws Exception {
        verificarColision(propia, destino, ajena, destino);
    }

    @Test
    void unaComisionNoReservaDosAulasALaMismaHora() throws Exception {
        verificarColision(propia, original, propia, destino);
    }

    private void verificarColision(Comision primera, Aula aulaPrimera, Comision segunda, Aula aulaSegunda)
            throws Exception {
        var ready = new CountDownLatch(2);
        var go = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var futures = new ArrayList<Future<Boolean>>();
            for (var pedido : List.of(Map.entry(primera, aulaPrimera), Map.entry(segunda, aulaSegunda)))
                futures.add(
                        pool.submit(
                                () -> {
                                    ready.countDown();
                                    assertTrue(go.await(5, TimeUnit.SECONDS));
                                    try {
                                        crear(pedido.getKey(), pedido.getValue(), lunes, false);
                                        return true;
                                    } catch (IllegalArgumentException conflicto) {
                                        return false;
                                    }
                                }));
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            go.countDown();
            int ok = 0;
            for (var f : futures) if (f.get(15, TimeUnit.SECONDS)) ok++;
            assertEquals(1, ok);
            assertEquals(1, reservas.count());
        }
    }

    @Test
    void respetaTurnosCapacidadLaboratorioFechasYPropiedad() {
        assertThrows(
                IllegalArgumentException.class,
                () -> crear(propia, destino, lunes.minusDays(1), false));
        assertThrows(
                IllegalArgumentException.class,
                () -> crear(propia, destino, lunes.plusDays(6), false));
        assertThrows(
                IllegalArgumentException.class,
                () -> crear(propia, destino, lunes.plusMonths(4), false));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        service.hacerReserva(
                                pedido(propia, destino, lunes, "12:00", "13:01", false),
                                "ana@test.com",
                                false));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        service.hacerReserva(
                                pedido(propia, destino, lunes, "10:00", "09:00", false),
                                "ana@test.com",
                                false));
        assertThrows(
                AccessDeniedException.class,
                () ->
                        service.hacerReserva(
                                pedido(propia, destino, lunes, "08:30", "10:30", false),
                                "luis@test.com",
                                false));
        original.setCapacidad(10);
        aulas.save(original);
        assertThrows(IllegalArgumentException.class, () -> crear(propia, original, lunes, false));
        original.setCapacidad(40);
        aulas.save(original);
        materia.setRequiereLaboratorio(true);
        materias.save(materia);
        assertThrows(IllegalArgumentException.class, () -> crear(propia, original, lunes, false));
        var r = crear(propia, destino, lunes, false);
        assertThrows(
                AccessDeniedException.class,
                () -> service.cancelarReserva(r.getId(), "luis@test.com", false));
        assertThrows(
                AccessDeniedException.class,
                () ->
                        service.modificarReserva(
                                r.getId(),
                                pedido(propia, destino, lunes, "09:00", "11:00", false),
                                "luis@test.com",
                                false));
    }

    @Test
    void limitesDeLosTresTurnosYReservasContiguas() {
        for (var turno : Horario.values()) {
            propia.setHorario(turno);
            comisiones.save(propia);
            String inicio =
                    switch (turno) {
                        case MAÑANA -> "08:30";
                        case TARDE -> "13:30";
                        case NOCHE -> "18:30";
                    };
            String fin =
                    switch (turno) {
                        case MAÑANA -> "10:30";
                        case TARDE -> "15:30";
                        case NOCHE -> "20:30";
                    };
            var d = pedido(propia, destino, lunes, inicio, fin, false);
            var r = service.hacerReserva(d, "ana@test.com", false);
            service.cancelarReserva(r.getId(), "ana@test.com", false);
        }
        propia.setHorario(Horario.MAÑANA);
        comisiones.save(propia);
        crear(propia, destino, lunes, false);
        service.hacerReserva(
                pedido(ajena, destino, lunes, "11:00", "13:00", false), "luis@test.com", false);
        assertEquals(2, reservas.count());
    }

    @Test
    void laReservaDebeUsarUnBloqueFijo() {
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        service.hacerReserva(
                                pedido(propia, destino, lunes, "08:30", "13:00", false),
                                "ana@test.com",
                                false));
        assertEquals(0, reservas.count());
    }

    @Test
    void noSePuedeCancelarNiEditarUnaReservaEnCurso() {
        var r =
                reservas.save(
                        new Reserva(
                                null,
                                propia,
                                destino,
                                lunes,
                                LocalTime.of(4, 0),
                                LocalTime.of(6, 0),
                                EstadoReserva.RESERVADA));
        assertThrows(
                IllegalArgumentException.class,
                () -> service.cancelarReserva(r.getId(), "ana@test.com", false));
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        service.modificarReserva(
                                r.getId(),
                                pedido(propia, destino, lunes.plusDays(1), "08:30", "10:30", false),
                                "ana@test.com",
                                false));
        assertEquals(1, reservas.count());
    }

    @Test
    void noSePuedeEditarUnaComisionFinalizada() {
        var vieja =
                comisiones.save(
                        new Comision(
                                null,
                                profesor,
                                materia,
                                20,
                                Horario.MAÑANA,
                                lunes.minusMonths(4),
                                lunes.minusMonths(1)));
        var e =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> comisionService.actualizar(vieja.getId(), edicion()));
        assertTrue(e.getMessage().contains("finalizó"));
    }

    @Test
    void alEditarUnaComisionNoSeMuevenLasFechasAlPasado() {
        var inicio = edicion();
        inicio.setFechaInicio(lunes.minusDays(5));
        assertThrows(
                IllegalArgumentException.class,
                () -> comisionService.actualizar(propia.getId(), inicio));
        var fin = edicion();
        fin.setFechaFin(lunes.minusDays(1));
        assertThrows(
                IllegalArgumentException.class,
                () -> comisionService.actualizar(propia.getId(), fin));
    }

    @Test
    void noSeCambiaProfesorDeUnaComisionConClasesFijas() {
        fija();
        var otro =
                profesores.findAll().stream()
                        .filter(p -> !p.getId().equals(profesor.getId()))
                        .findFirst()
                        .orElseThrow();
        var d = edicion();
        d.setId_profesor(otro.getId());
        var e =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> comisionService.actualizar(propia.getId(), d));
        assertTrue(e.getMessage().contains("clases fijas"));
    }

    @Test
    void bloqueaRolMateriaYComisionQueInvalidenLaAgenda() {
        fija();
        var r = crear(propia, destino, lunes, true);
        var u = new UsuarioRequestDTO();
        u.setNombre("Ana");
        u.setEmail("ana@test.com");
        u.setRol("ALUMNO");
        assertThrows(
                IllegalArgumentException.class,
                () -> usuarioService.modificar(profesor.getUsuario().getId(), u));
        assertEquals(
                Rol.PROFESOR,
                usuarios.findById(profesor.getUsuario().getId()).orElseThrow().getRol());
        assertThrows(
                IllegalArgumentException.class,
                () -> profesorService.asignar(profesor.getId(), List.of()));
        var d = edicion();
        d.setCantAlumnos(50);
        assertThrows(
                IllegalArgumentException.class,
                () -> comisionService.actualizar(propia.getId(), d));
        assertEquals(20, comisiones.findById(propia.getId()).orElseThrow().getCantAlumnos());
        assertThrows(
                IllegalArgumentException.class,
                () -> claseService.eliminarPorComision(propia.getId()));
        assertNotNull(reservas.findById(r.getId()).orElseThrow());
    }

    @Test
    void profesoresUsanIdPropioYDedupliquenMaterias() {
        // La identidad de profesor y de usuario se resuelven por campos diferentes.
        var d =
                profesorService.asignar(
                        profesor.getId(), List.of(materia.getId(), materia.getId()));
        assertEquals(profesor.getId(), d.id());
        assertEquals(profesor.getUsuario().getId(), d.usuarioId());
        assertEquals(List.of(materia.getId()), d.materiasIds());
        assertThrows(
                IllegalArgumentException.class,
                () -> profesorService.asignar(profesor.getId(), List.of(-1)));
    }

    @Test
    void finalizaHistorialYAutorDeAvisoSeConserva() {
        var r = new Reserva();
        r.setComision(propia);
        r.setAula(destino);
        r.setFecha(lunes.minusDays(2));
        r.setHoraInicio(LocalTime.of(8, 30));
        r.setHoraFin(LocalTime.of(10, 30));
        r.setEstadoReserva(EstadoReserva.RESERVADA);
        r = reservas.save(r);
        service.finalizarReservasVencidas();
        assertEquals(
                EstadoReserva.FINALIZADA,
                reservas.findById(r.getId()).orElseThrow().getEstadoReserva());
        assertEquals(0, service.listarReservas("luis@test.com", false).size());
        assertEquals(1, service.listarReservas("ana@test.com", false).size());
        var d = new AvisoRequestDTO();
        d.setId_aula(destino.getId());
        d.setMensaje("El proyector no enciende.");
        var aviso = avisoService.guardarAviso(d, "ana@test.com");
        var edicion = new AvisoEdicionDTO();
        edicion.setMensaje("El proyector sigue sin encender.");
        assertThrows(
                AccessDeniedException.class,
                () -> avisoService.modificarAvisoProfesor(aviso.getId(), edicion, "luis@test.com"));
        var editado = avisoService.modificarAvisoProfesor(aviso.getId(), edicion, "ana@test.com");
        assertEquals(aviso.getFecha(), editado.getFecha());
        assertEquals(Estado.PENDIENTE, editado.getEstado());
        assertEquals(profesor.getUsuario().getId(), editado.getUsuario().getId());
        service.eliminarReserva(r.getId(), "ana@test.com", false);
        assertEquals(0, reservas.count());
    }
}
