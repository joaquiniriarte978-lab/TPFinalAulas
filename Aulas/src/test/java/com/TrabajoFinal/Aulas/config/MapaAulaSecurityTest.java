package com.TrabajoFinal.Aulas.config;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.TrabajoFinal.Aulas.Controller.MesaController;
import com.TrabajoFinal.Aulas.service.CustomUserDetailsService;
import com.TrabajoFinal.Aulas.service.MesaService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** HU-31: permisos del mapa de mesas. Los problemas de las mesas se reportan como avisos. */
@WebMvcTest(controllers = MesaController.class)
@Import(SecurityConfig.class)
class MapaAulaSecurityTest {
    @Autowired MockMvc mvc;
    @MockitoBean MesaService mesas;
    @MockitoBean CustomUserDetailsService userDetails;

    static final String DISENO = "{\"mesas\":[{\"fila\":0,\"columna\":0,\"tieneComputadora\":true}]}";

    @Test
    void elAlumnoNoVeElMapa() throws Exception {
        mvc.perform(get("/api/aulas/3/mesas").with(user("a").roles("ALUMNO")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(mesas);
    }

    @Test
    void elProfesorVeElMapaPeroNoEditaElDiseno() throws Exception {
        mvc.perform(get("/api/aulas/3/mesas").with(user("p").roles("PROFESOR")))
                .andExpect(status().isOk());
        mvc.perform(put("/api/aulas/3/mesas").with(user("p").roles("PROFESOR"))
                        .contentType("application/json").content(DISENO))
                .andExpect(status().isForbidden());

        verify(mesas, never()).guardarDistribucion(anyInt(), any());
    }

    @Test
    void elAdministradorGuardaElDiseno() throws Exception {
        mvc.perform(put("/api/aulas/3/mesas").with(user("admin").roles("ADMIN"))
                        .contentType("application/json").content(DISENO))
                .andExpect(status().isOk());

        verify(mesas).guardarDistribucion(eq(3), argThat(d -> d.getMesas().get(0).isTieneComputadora()));
    }

    @Test
    void unaMesaFueraDeLaGrillaSeRechaza() throws Exception {
        mvc.perform(put("/api/aulas/3/mesas").with(user("admin").roles("ADMIN"))
                        .contentType("application/json")
                        .content("{\"mesas\":[{\"fila\":20,\"columna\":0}]}"))
                .andExpect(status().isBadRequest());
        verify(mesas, never()).guardarDistribucion(anyInt(), any());
    }
}
