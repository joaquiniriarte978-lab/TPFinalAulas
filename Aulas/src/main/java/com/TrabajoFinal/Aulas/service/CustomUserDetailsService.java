package com.TrabajoFinal.Aulas.service;

import com.TrabajoFinal.Aulas.Repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class CustomUserDetailsService implements UserDetailsService {
    private static final String USUARIO_ADMIN = "admin";
    private static final String CLAVE_ADMIN = "Usuario1";
    private static final Map<String, String> ROLES_DEMO = Map.of(
            "profesor", "PROFESOR", "alumno", "ALUMNO");
    private final UsuarioRepository usuarioRepository;
    private final String claveAdmin;
    private final String claveInvitado;
    private final String claveDemo;

    public CustomUserDetailsService(UsuarioRepository usuarioRepository, PasswordEncoder encoder,
                                    @Value("${aulas.demo.password:}") String passwordDemo) {
        this.usuarioRepository = usuarioRepository;
        claveAdmin = encoder.encode(CLAVE_ADMIN);
        claveInvitado = encoder.encode("invitado");
        claveDemo = passwordDemo.isBlank() ? null : encoder.encode(passwordDemo);
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {

        if (USUARIO_ADMIN.equals(username)) {
            return User.withUsername(username).password(claveAdmin).roles("ADMIN").build();
        }
        if ("invitado".equals(username)) {
            return User.withUsername(username).password(claveInvitado).roles("ALUMNO").build();
        }
        if (claveDemo != null && ROLES_DEMO.containsKey(username)) {
            return User.withUsername(username).password(claveDemo).roles(ROLES_DEMO.get(username)).build();
        }

        return usuarioRepository.findByEmail(username)
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado: " + username));
    }

}
