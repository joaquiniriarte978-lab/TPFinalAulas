package com.TrabajoFinal.Aulas.Controller;

import com.TrabajoFinal.Aulas.service.JwtService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthenticationManager authenticationManager;
    private final JwtService tokens;

    public record Login(@NotBlank String username, @NotBlank String password) {}
    public record Sesion(String token) {}

    @PostMapping("/login")
    public Sesion login(@Valid @RequestBody Login datos) {
        Authentication autenticado = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(datos.username().trim(), datos.password()));
        return new Sesion(tokens.emitir((UserDetails) autenticado.getPrincipal()));
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<String> credencialesIncorrectas() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Usuario o contraseña incorrectos.");
    }
}
