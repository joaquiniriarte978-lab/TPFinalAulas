package com.TrabajoFinal.Aulas.service;

import com.TrabajoFinal.Aulas.model.Usuario;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import lombok.Getter;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Objects;

public class JwtService {
    private static final String EMISOR = "aulasys";
    private static final Duration DURACION = Duration.ofMinutes(30);
    private static final Duration DURACION_ADMIN = Duration.ofHours(8);

    private final UserDetailsService usuarios;
    private final JwtEncoder encoder;
    @Getter private final JwtDecoder decoder;

    public JwtService(UserDetailsService usuarios, String secreto) {
        this.usuarios = usuarios;
        byte[] bytes;
        if (secreto.isEmpty()) {
            bytes = new byte[32];
            new SecureRandom().nextBytes(bytes);
        } else {
            bytes = Base64.getDecoder().decode(secreto);
            if (bytes.length < 32) {
                throw new IllegalArgumentException("AULAS_JWT_SECRET requiere al menos 32 bytes en Base64.");
            }
        }
        SecretKeySpec clave = new SecretKeySpec(bytes, "HmacSHA256");
        encoder = new NimbusJwtEncoder(new ImmutableSecret<>(clave));
        NimbusJwtDecoder verificador = NimbusJwtDecoder.withSecretKey(clave).macAlgorithm(MacAlgorithm.HS256).build();
        verificador.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtIssuerValidator(EMISOR), new JwtTimestampValidator(Duration.ZERO)));
        decoder = verificador;
    }

    public String emitir(UserDetails usuario) {
        Instant ahora = Instant.now();
        boolean esAdmin = usuario.getAuthorities().stream()
                .anyMatch(permiso -> "ROLE_ADMIN".equals(permiso.getAuthority()));
        Duration duracion = esAdmin ? DURACION_ADMIN : DURACION;
        JwtClaimsSet.Builder datos = JwtClaimsSet.builder()
                .issuer(EMISOR).subject(usuario.getUsername()).issuedAt(ahora).expiresAt(ahora.plus(duracion));
        if (usuario instanceof Usuario cuenta) {
            datos.claim("cuenta", versionCuenta(cuenta));
        }
        JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(cabecera, datos.build())).getTokenValue();
    }

    public UsernamePasswordAuthenticationToken autenticar(Jwt jwt) {
        if (jwt.getSubject() == null || jwt.getExpiresAt() == null) {
            throw new InvalidBearerTokenException("Token incompleto.");
        }
        UserDetails usuario;
        try {
            usuario = usuarios.loadUserByUsername(jwt.getSubject());
        } catch (UsernameNotFoundException ex) {
            throw new InvalidBearerTokenException("La cuenta ya no está disponible.");
        }
        String version = usuario instanceof Usuario cuenta ? versionCuenta(cuenta) : null;
        if (!Objects.equals(version, jwt.getClaimAsString("cuenta"))) {
            throw new InvalidBearerTokenException("Las credenciales cambiaron.");
        }
        return UsernamePasswordAuthenticationToken.authenticated(usuario, null, usuario.getAuthorities());
    }

    private String versionCuenta(Usuario usuario) {
        String datos = usuario.getId() + ":" + usuario.getPassword();
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(datos.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
