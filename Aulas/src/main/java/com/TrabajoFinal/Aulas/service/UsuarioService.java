package com.TrabajoFinal.Aulas.service;

import com.TrabajoFinal.Aulas.Dtos.usuarioDTO.UsuarioRequestDTO;
import com.TrabajoFinal.Aulas.Repository.AvisoRepository;
import com.TrabajoFinal.Aulas.Repository.ClaseFavoritaRepository;
import com.TrabajoFinal.Aulas.Repository.ComisionRepository;
import com.TrabajoFinal.Aulas.Repository.MateriaRepository;
import com.TrabajoFinal.Aulas.Repository.ProfesorRepository;
import com.TrabajoFinal.Aulas.Repository.UsuarioRepository;
import com.TrabajoFinal.Aulas.Repository.ReservaRepository;
import com.TrabajoFinal.Aulas.exceptions.ResourceNotFoundException;
import com.TrabajoFinal.Aulas.model.Materia;
import com.TrabajoFinal.Aulas.model.Profesor;
import com.TrabajoFinal.Aulas.model.Usuario;
import com.TrabajoFinal.Aulas.model.enums.Rol;

import lombok.RequiredArgsConstructor;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UsuarioService {
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final ProfesorRepository profesorRepository;
    private final MateriaRepository materiaRepository;
    private final ComisionRepository comisionRepository;
    private final AvisoRepository avisoRepository;
    private final ClaseFavoritaRepository claseFavoritaRepository;
    private final AgendaRules agenda;
    private final ReservaRepository reservaRepository;

    @Transactional
    public Usuario subirUsuario(UsuarioRequestDTO dto) {
         Rol rol = Rol.valueOf(dto.getRol());
        if (rol == Rol.ADMIN) {
            throw new IllegalArgumentException("No se pueden crear cuentas de administrador.");
        }
        String email = dto.getEmail().trim().toLowerCase();
        if (usuarioRepository.existsByEmailIgnoreCase(email)) {
            throw new RuntimeException("El email ya está registrado");
        }
        if (dto.getPassword() == null || dto.getPassword().isBlank()) {
            throw new RuntimeException("La contraseña es obligatoria");
        }

        Usuario usuario = new Usuario();
        usuario.setNombre(dto.getNombre());
        usuario.setEmail(email);
        usuario.setPassword(passwordEncoder.encode(dto.getPassword()));
        usuario.setRol(rol);

        Usuario usuarioGuardado = usuarioRepository.save(usuario);

        if (usuarioGuardado.getRol().equals(Rol.PROFESOR)) {

            Profesor profesor = new Profesor();
            profesor.setUsuario(usuarioGuardado);
            profesor.setMaterias(new ArrayList<>());

            if (dto.getMateriasIds() != null && !dto.getMateriasIds().isEmpty()) {
                List<Materia> materias =
                        materiaRepository.findAllById(
                                dto.getMateriasIds().stream().distinct().toList());
                validarMaterias(dto.getMateriasIds(), materias);
                profesor.setMaterias(materias);
            }

            profesorRepository.save(profesor);
        }

        return usuarioGuardado;
    }

    public List<Usuario> listarTodos() {
        return usuarioRepository.findAll();
    }

    public Usuario buscarPorId(Integer id) {
        return usuarioRepository
                .findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario", id));
    }

    @Transactional
    public Usuario modificar(Integer id, UsuarioRequestDTO dto) {
        agenda.bloquear();
        Usuario viejo = buscarPorId(id);

        String email = dto.getEmail().trim().toLowerCase();
        if (!email.equalsIgnoreCase(viejo.getEmail())
                && usuarioRepository.existsByEmailIgnoreCase(email)) {
            throw new RuntimeException("El email ya está registrado");
        }

        Rol rolNuevo = Rol.valueOf(dto.getRol());
         if (rolNuevo == Rol.ADMIN && viejo.getRol() != Rol.ADMIN) {
            throw new IllegalArgumentException("No se puede asignar el rol de administrador.");
        }

        if (viejo.getRol() == Rol.PROFESOR && rolNuevo != Rol.PROFESOR) {
            profesorRepository
                    .findByUsuarioId(id)
                    .ifPresent(
                            profesor -> {
                                agenda.validarMateriasTutorias(profesor.getId(), List.of());
                                if (comisionRepository
                                        .existsByProfesorIdAndFechaFinGreaterThanEqual(
                                                profesor.getId(), agenda.hoy()))
                                    throw new IllegalArgumentException(
                                            "No se puede cambiar el rol de un profesor con"
                                                + " comisiones vigentes.");
                            });
        }

        viejo.setNombre(dto.getNombre());
        viejo.setEmail(email);
        viejo.setRol(rolNuevo);

        if (dto.getPassword() != null && !dto.getPassword().isBlank()) {
            viejo.setPassword(passwordEncoder.encode(dto.getPassword()));
        }

        Usuario usuarioGuardado = usuarioRepository.save(viejo);

        // El rol define permisos. La entidad Profesor conserva la historia académica,
        // incluso si temporalmente pasa a ser administrador o alumno.
        if (rolNuevo == Rol.PROFESOR) {
            Profesor profesor =
                    profesorRepository
                            .findByUsuarioId(usuarioGuardado.getId())
                            .orElseGet(
                                    () -> {
                                        Profesor nuevoProfesor = new Profesor();
                                        nuevoProfesor.setUsuario(usuarioGuardado);
                                        nuevoProfesor.setMaterias(new ArrayList<>());
                                        return nuevoProfesor;
                                    });

            if (dto.getMateriasIds() != null) {
                List<Materia> materias =
                        materiaRepository.findAllById(
                                dto.getMateriasIds().stream().distinct().toList());
                validarMaterias(dto.getMateriasIds(), materias);
                for (var comision :
                        comisionRepository.findByProfesorIdAndFechaFinGreaterThanEqual(
                                profesor.getId(), agenda.hoy())) {
                    if (materias.stream()
                            .noneMatch(m -> m.getId().equals(comision.getMateria().getId())))
                        throw new IllegalArgumentException(
                                "No se puede quitar una materia con comisiones vigentes.");
                }
                agenda.validarMateriasTutorias(profesor.getId(), dto.getMateriasIds());
                profesor.setMaterias(materias);
            }

            profesorRepository.save(profesor);
        }

        return usuarioGuardado;
    }

    @Transactional
    public void eliminarUsuario(Integer id) {
        agenda.bloquear();
        Usuario usuario = buscarPorId(id);
        if (avisoRepository.existsByUsuarioId(id)) {
            throw new IllegalArgumentException(
                    "No se puede eliminar el usuario porque tiene avisos vinculados.");
        }
        profesorRepository
                .findByUsuarioId(id)
                .ifPresent(
                        profesor -> {
                            if (comisionRepository.existsByProfesorId(profesor.getId())) {
                                throw new IllegalArgumentException(
                                        "No se puede eliminar el profesor porque tiene comisiones"
                                            + " vinculadas. Eliminá primero sus comisiones.");
                            }
                            if (reservaRepository.existsByProfesorTutoriaId(profesor.getId()))
                                throw new IllegalArgumentException(
                                        "No se puede eliminar el profesor porque tiene tutorías vinculadas.");
                            // Desvincula las materias (borra las filas de la tabla intermedia)
                            profesor.setMaterias(new ArrayList<>());
                            profesorRepository.save(profesor);
                            profesorRepository.delete(profesor);
                            profesorRepository.flush();
                        });
        claseFavoritaRepository.deleteByUsuarioId(id);
        usuarioRepository.delete(usuario);
    }

    private void validarMaterias(List<Integer> ids, List<Materia> materias) {
        if (ids.stream().anyMatch(java.util.Objects::isNull)
                || ids.stream().distinct().count() != materias.size())
            throw new IllegalArgumentException("Alguna de las materias no existe.");
    }
}
