package com.TrabajoFinal.Aulas.config;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.TrabajoFinal.Aulas.Controller.ClasesController;
import com.TrabajoFinal.Aulas.Repository.ClaseFijaRepository;
import com.TrabajoFinal.Aulas.Repository.ReservaRepository;
import com.TrabajoFinal.Aulas.Dtos.comisionDTO.ClaseEnAgendaDTO;
import com.TrabajoFinal.Aulas.model.enums.BloqueHorario;
import com.TrabajoFinal.Aulas.model.enums.DiaSemana;
import com.TrabajoFinal.Aulas.service.AgendaRules;
import com.TrabajoFinal.Aulas.service.ClaseFavoritaService;
import com.TrabajoFinal.Aulas.service.CustomUserDetailsService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@WebMvcTest(controllers = ClasesController.class)
@Import(SecurityConfig.class)
class ClaseFavoritaSecurityTest {
    @Autowired MockMvc mvc;
    @MockitoBean ClaseFijaRepository clases;
    @MockitoBean ReservaRepository reservas;
    @MockitoBean AgendaRules agenda;
    @MockitoBean ClaseFavoritaService favoritas;
    @MockitoBean CustomUserDetailsService userDetails;

    @Test
    void sinCredencialesNoPuedeAccederAFavoritas() throws Exception {
        mvc.perform(get("/api/clases/favoritas")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/clases/favoritas/4")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/clases/favoritas/4")).andExpect(status().isUnauthorized());
    }

    @Test
    void elProfesorNoPuedeGestionarFavoritas() throws Exception {
        mvc.perform(get("/api/clases/favoritas").with(user("prof@test.com").roles("PROFESOR")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/clases/favoritas/4").with(user("prof@test.com").roles("PROFESOR")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/clases/favoritas/4").with(user("prof@test.com").roles("PROFESOR")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(favoritas);
    }

    @Test
    void elAlumnoPuedeListarAgregarYQuitarFavoritas() throws Exception {
        when(favoritas.listarIdsFavoritas("alu@test.com")).thenReturn(List.of(4, 9));

        mvc.perform(get("/api/clases/favoritas").with(user("alu@test.com").roles("ALUMNO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value(4))
                .andExpect(jsonPath("$[1]").value(9));

        mvc.perform(post("/api/clases/favoritas/4").with(user("alu@test.com").roles("ALUMNO")))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/clases/favoritas/4").with(user("alu@test.com").roles("ALUMNO")))
                .andExpect(status().isOk());

        verify(favoritas).agregarFavorita("alu@test.com", 4);
        verify(favoritas).quitarFavorita("alu@test.com", 4);
    }

    @Test
    void elFiltroSoloFavoritasDevuelveSoloLasClasesMarcadas() throws Exception {
        LocalDate lunes = LocalDate.of(2026, 10, 19);
        var fav = claseFija(10, "Programación", "Aula 1");
        var otra = claseFija(20, "Matemática", "Aula 2");

        when(agenda.dia(lunes)).thenReturn(DiaSemana.LUNES);
        when(clases.listarVigentes(DiaSemana.LUNES, lunes)).thenReturn(List.of(fav, otra));
        when(reservas.findByFecha(lunes)).thenReturn(List.of());
        when(favoritas.listarComisionesFavoritas("alu@test.com")).thenReturn(Set.of(10));

        mvc.perform(
                        get("/api/clases")
                                .param("fecha", lunes.toString())
                                .param("soloFavoritas", "true")
                                .with(user("alu@test.com").roles("ALUMNO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].comisionId").value(10))
                .andExpect(jsonPath("$[0].favorita").value(true));
    }

    private ClaseEnAgendaDTO claseFija(int comisionId, String materiaNombre, String aulaNombre) {
        return new ClaseEnAgendaDTO(comisionId, comisionId, comisionId, materiaNombre,
                1, "Docente", comisionId, aulaNombre, BloqueHorario.BLOQUE_1);
    }
}
