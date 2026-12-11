package com.TrabajoFinal.Aulas.config;

import com.TrabajoFinal.Aulas.Repository.UsuarioRepository;
import com.TrabajoFinal.Aulas.model.Usuario;
import com.TrabajoFinal.Aulas.model.enums.Rol;
import com.TrabajoFinal.Aulas.service.JwtService;
import com.jayway.jsonpath.JsonPath;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "aulas.demo.password=")
@AutoConfigureMockMvc
@Transactional
class JwtLoginTest {
    private static final SecretKey CLAVE = claveAleatoria();
    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtService tokens;

    @DynamicPropertySource
    static void configurarClave(DynamicPropertyRegistry propiedades) {
        propiedades.add("aulas.jwt.secret", () -> Base64.getEncoder().encodeToString(CLAVE.getEncoded()));
    }

    private static SecretKey claveAleatoria() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    private String login(String username, String password) throws Exception {
        String respuesta = mvc.perform(post("/api/auth/login").contentType("application/json")
                        .content("""
                                {"username":"%s","password":"%s"}
                                """.formatted(username, password)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(respuesta, "$.token");
    }

    @Test
    void elTokenMantieneElPerfilYUsaElRolActual() throws Exception {
        Usuario usuario = usuarios.save(new Usuario(null, "Ana", "ana@test.com", encoder.encode("Prueba123"), Rol.ADMIN));
        String token = login(usuario.getEmail(), "Prueba123");
        mvc.perform(get("/api/usuarios/me").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(usuario.getId()));
        mvc.perform(get("/api/usuarios").header("Authorization", token)).andExpect(status().isOk());
        usuario.setRol(Rol.ALUMNO);
        usuarios.saveAndFlush(usuario);
        mvc.perform(get("/api/usuarios").header("Authorization", token)).andExpect(status().isForbidden());
        usuario.setPassword(encoder.encode("OtraClave123"));
        usuarios.saveAndFlush(usuario);
        mvc.perform(get("/api/usuarios/me").header("Authorization", token)).andExpect(status().isUnauthorized());
    }

    @Test
    void elAdminHardcodeadoPuedeIngresarConSuClave() throws Exception {
        String token = login("admin", "Usuario1");
        mvc.perform(get("/api/usuarios").header("Authorization", token)).andExpect(status().isOk());
    }

    @Test
    void elTokenDeUnaCuentaEliminadaPierdeAccesoAlPerfil() throws Exception {
        Usuario usuario = usuarios.save(new Usuario(null, "Ana", "ana@test.com", encoder.encode("Prueba123"), Rol.ALUMNO));
        String token = login(usuario.getEmail(), "Prueba123");
        mvc.perform(get("/api/usuarios/me").header("Authorization", token)).andExpect(status().isOk());
        usuarios.delete(usuario);
        usuarios.flush();
        mvc.perform(get("/api/usuarios/me").header("Authorization", token)).andExpect(status().isUnauthorized());
    }

    @Test
    void elInvitadoPuedeIngresarPeroNoAdministrarUsuarios() throws Exception {
        String token = login("invitado", "invitado");
        comprobarDuracion(token, 30);
        mvc.perform(get("/api/usuarios/me").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.rol").value("ALUMNO"));
        mvc.perform(get("/api/usuarios").header("Authorization", token)).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @CsvSource({"ADMIN, 480", "PROFESOR, 30", "ALUMNO, 30"})
    void elLoginEmiteElTokenConLaDuracionDelRol(Rol rol, long minutos) throws Exception {
        Usuario usuario = usuarios.save(new Usuario(null, "Ana", "ana@test.com", encoder.encode("Prueba123"), rol));
        comprobarDuracion(login(usuario.getEmail(), "Prueba123"), minutos);
    }

    private void comprobarDuracion(String autorizacion, long minutos) {
        Jwt token = tokens.getDecoder().decode(autorizacion.substring("Bearer ".length()));
        assertEquals(Duration.ofMinutes(minutos), Duration.between(token.getIssuedAt(), token.getExpiresAt()));
    }

    @Test
    void rechazaLaClaveIncorrectaYElAccesoConBasic() throws Exception {
        mvc.perform(post("/api/auth/login").contentType("application/json")
                        .content("""
                                {"username":"invitado","password":"incorrecta"}
                                """)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/usuarios/me").with(httpBasic("invitado", "invitado")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rechazaTokensVencidosOFirmadosConOtraClave() throws Exception {
        Instant ahora = Instant.now();
        comprobarRechazo(CLAVE, ahora.minusSeconds(60));
        comprobarRechazo(claveAleatoria(), ahora.plusSeconds(60));
    }

    private void comprobarRechazo(SecretKey clave, Instant vencimiento) throws Exception {
        JwtEncoder firma = new NimbusJwtEncoder(new ImmutableSecret<>(clave));
        JwtClaimsSet datos = JwtClaimsSet.builder().issuer("aulasys").subject("invitado")
                .issuedAt(vencimiento.minusSeconds(120)).expiresAt(vencimiento).build();
        String token = firma.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), datos))
                .getTokenValue();
        mvc.perform(get("/api/usuarios/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }
}
