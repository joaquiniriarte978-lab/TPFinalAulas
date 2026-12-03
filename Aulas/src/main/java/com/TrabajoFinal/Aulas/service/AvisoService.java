package com.TrabajoFinal.Aulas.service;

import com.TrabajoFinal.Aulas.Dtos.avisoDTO.AvisoEdicionDTO;
import com.TrabajoFinal.Aulas.Dtos.avisoDTO.AvisoRequestDTO;
import com.TrabajoFinal.Aulas.Dtos.avisoDTO.AvisoResponseDTO;
import com.TrabajoFinal.Aulas.Repository.AulaRepository;
import com.TrabajoFinal.Aulas.Repository.AvisoRepository;
import com.TrabajoFinal.Aulas.Repository.ClaseFijaRepository;
import com.TrabajoFinal.Aulas.Repository.MesaRepository;
import com.TrabajoFinal.Aulas.Repository.ReservaRepository;
import com.TrabajoFinal.Aulas.Repository.UsuarioRepository;
import com.TrabajoFinal.Aulas.exceptions.ResourceNotFoundException;
import com.TrabajoFinal.Aulas.model.Aula;
import com.TrabajoFinal.Aulas.model.Aviso;
import com.TrabajoFinal.Aulas.model.Mesa;
import com.TrabajoFinal.Aulas.model.Usuario;
import com.TrabajoFinal.Aulas.model.enums.ElementoAfectado;
import com.TrabajoFinal.Aulas.model.enums.Estado;
import com.TrabajoFinal.Aulas.model.enums.Rol;

import lombok.RequiredArgsConstructor;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AvisoService {
    private final AgendaRules agenda;
    private final AvisoRepository avisoRepository;
    private final AulaRepository aulaRepository;
    private final UsuarioRepository usuarioRepository;
    private final ReservaRepository reservaRepository;
    private final ClaseFijaRepository claseFijaRepository;
    private final MesaRepository mesaRepository;

    public List<Aviso> listarAvisos() {
        return avisoRepository.findAllByOrderByFechaDescIdDesc();
    }

    public List<Aviso> listarAvisosPendientes() {
        return avisoRepository.findByEstado(Estado.PENDIENTE);
    }

    public Aviso avisoXid(Integer id) {
        return avisoRepository
                .findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Aviso", id));
    }

    @Transactional
    public Aviso guardarAviso(AvisoRequestDTO avisoDto, String emailUsuario) {
        Aviso aviso = new Aviso();

        Aula aula =
                aulaRepository
                        .findById(avisoDto.getId_aula())
                        .orElseThrow(
                                () -> new ResourceNotFoundException("Aula", avisoDto.getId_aula()));

        Usuario usuario =
                usuarioRepository
                        .findByEmail(emailUsuario)
                        .orElseThrow(() -> new ResourceNotFoundException("Usuario", 0));

        if (usuario.getRol() == Rol.PROFESOR) {
            validarAccesoAula(emailUsuario, avisoDto.getId_aula());
        }

        aviso.setAula(aula);
        asignarMesa(aviso, aula, avisoDto);
        validarAvisoDuplicado(usuario, aula, aviso);
        aviso.setUsuario(usuario);
        aviso.setMensaje(avisoDto.getMensaje());
        aviso.setFecha(agenda.hoy());
        aviso.setEstado(Estado.PENDIENTE);
        aviso.setFechaActualizacion(agenda.hoy());

        return avisoRepository.save(aviso);
    }

    @Transactional
    public void borrarAviso(Integer id) {
        Aviso borrado = avisoXid(id);

        if (borrado.getEstado() != Estado.RESUELTO) {
            throw new IllegalArgumentException("Solo se pueden eliminar avisos resueltos.");
        }

        avisoRepository.delete(borrado);
    }

    @Transactional
    public Aviso cambiarEstado(Integer id, Estado estado) {
        Aviso aviso = avisoXid(id);
        if (aviso.getEstado() == estado) {
            throw new IllegalArgumentException("El aviso ya se encuentra en ese estado.");
        }
        if (!aviso.getEstado().puedePasarA(estado)) {
            throw new IllegalArgumentException(
                    "No se puede pasar el aviso de " + aviso.getEstado() + " a " + estado + ".");
        }
        aviso.setEstado(estado);
        aviso.setFechaActualizacion(agenda.hoy());
        return avisoRepository.save(aviso);
    }

    /** El autor solo puede cambiar el mensaje: el aula y la mesa quedan como se reportaron. */
    @Transactional
    public Aviso modificarAvisoProfesor(Integer id, AvisoEdicionDTO dto, String emailUsuario) {
        Aviso aviso = avisoXid(id);

        if (!aviso.getUsuario().getEmail().equals(emailUsuario)) {
            throw new AccessDeniedException("Solo podés modificar tus propios avisos.");
        }

        if (aviso.getEstado() != Estado.PENDIENTE) {
            throw new IllegalArgumentException("Solo podés editar avisos pendientes.");
        }

        aviso.setMensaje(dto.getMensaje());

        return avisoRepository.save(aviso);
    }

    /**
     * HU-31: si el aviso es sobre una mesa, valida que sea del aula elegida y qué elemento está
     * afectado. Si no se elige mesa, el aviso es un problema general del aula.
     */
    private void asignarMesa(Aviso aviso, Aula aula, AvisoRequestDTO dto) {
        if (dto.getId_mesa() == null) {
            aviso.setMesa(null);
            aviso.setElementoAfectado(null);
            return;
        }

        Mesa mesa =
                mesaRepository
                        .findById(dto.getId_mesa())
                        .orElseThrow(() -> new ResourceNotFoundException("Mesa", dto.getId_mesa()));

        if (!mesa.getAula().getId().equals(aula.getId())) {
            throw new IllegalArgumentException("La mesa no pertenece al aula seleccionada.");
        }

        ElementoAfectado elemento =
                dto.getElementoAfectado() == null ? ElementoAfectado.MESA : dto.getElementoAfectado();

        if (elemento == ElementoAfectado.COMPUTADORA && !mesa.isTieneComputadora()) {
            throw new IllegalArgumentException(
                    "La mesa " + mesa.getNumero() + " no tiene computadora.");
        }

        aviso.setMesa(mesa);
        aviso.setElementoAfectado(elemento);
    }

    private void validarAvisoDuplicado(Usuario usuario, Aula aula, Aviso aviso) {
        if (aviso.getMesa() != null) {
            if (avisoRepository.existsByMesaIdAndElementoAfectadoAndEstadoNot(
                    aviso.getMesa().getId(), aviso.getElementoAfectado(), Estado.RESUELTO)) {
                throw new IllegalArgumentException(
                        "Ya existe un aviso sin resolver sobre esa mesa y elemento.");
            }
        } else if (avisoRepository.existsByUsuarioIdAndAulaIdAndMesaIsNullAndEstadoNot(
                usuario.getId(), aula.getId(), Estado.RESUELTO)) {
            throw new IllegalArgumentException(
                    "Ya tenés un aviso general sin resolver para esta aula.");
        }
    }

    private void validarAccesoAula(String emailProfesor, Integer idAula) {
        LocalDate hoy = agenda.hoy();
        LocalTime ahora = agenda.ahora();

        boolean tuvoReserva =
                reservaRepository.existeReservaTerminadaEnAula(emailProfesor, idAula, hoy, ahora);
        if (tuvoReserva) return;

        boolean tieneClaseFija =
                claseFijaRepository.tieneClaseFijaActiva(emailProfesor, idAula, hoy);
        if (tieneClaseFija) return;

        throw new RuntimeException(
                "Solo podés hacer un aviso de un aula en la que tengas clase fija asignada o en la"
                        + " que hayas tenido una reserva.");
    }

    public List<Aula> aulasHabilitadas(String email, boolean admin) {
        return aulaRepository.findAll().stream()
                .filter(
                        a ->
                                admin
                                        || reservaRepository.existeReservaTerminadaEnAula(
                                                email, a.getId(), agenda.hoy(), agenda.ahora())
                                        || claseFijaRepository.tieneClaseFijaActiva(
                                                email, a.getId(), agenda.hoy()))
                .toList();
    }

    public AvisoResponseDTO dto(Aviso a, String email) {
        var d = new AvisoResponseDTO();
        d.setId(a.getId());
        d.setIdAula(a.getAula().getId());
        d.setIdUsuario(a.getUsuario().getId());
        d.setAulaNombre(a.getAula().getNombre());
        d.setAutorNombre(a.getUsuario().getNombre());
        d.setPropio(a.getUsuario().getEmail().equals(email));
        d.setMensaje(a.getMensaje());
        d.setFecha(a.getFecha());
        d.setEstado(a.getEstado());
        d.setFechaActualizacion(a.getFechaActualizacion());
        if (a.getMesa() != null) {
            d.setIdMesa(a.getMesa().getId());
            d.setNumeroMesa(a.getMesa().getNumero());
            d.setElementoAfectado(a.getElementoAfectado());
        }
        return d;
    }
}
