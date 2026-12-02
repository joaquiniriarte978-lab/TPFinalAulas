package com.TrabajoFinal.Aulas.Controller;

import com.TrabajoFinal.Aulas.Dtos.avisoDTO.*;
import com.TrabajoFinal.Aulas.model.Aula;
import com.TrabajoFinal.Aulas.model.Aviso;
import com.TrabajoFinal.Aulas.model.enums.Estado;
import com.TrabajoFinal.Aulas.service.AvisoService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/avisos")
public class AvisoController {
    private final AvisoService service;

    private boolean admin(Authentication a) {
        return a.getAuthorities().stream().anyMatch(r -> r.getAuthority().equals("ROLE_ADMIN"));
    }

    private boolean propio(Aviso v, Authentication a) {
        return v.getUsuario().getEmail().equals(a.getName());
    }

    // idAula (opcional) lo usa el mapa de mesas para traer solo los avisos de esa aula.
    @GetMapping
    public List<AvisoResponseDTO> listar(
            @RequestParam(required = false) Estado estado,
            @RequestParam(defaultValue = "false") boolean propios,
            @RequestParam(required = false) Integer idAula,
            Authentication a) {
        return service.listarAvisos().stream()
                .filter(v -> admin(a) || propio(v, a) || v.getEstado() == Estado.PENDIENTE)
                .filter(v -> !propios || propio(v, a))
                .filter(v -> estado == null || v.getEstado() == estado)
                .filter(v -> idAula == null || v.getAula().getId().equals(idAula))
                .map(v -> service.dto(v, a.getName()))
                .toList();
    }

    @GetMapping("/aulas-habilitadas")
    public List<Aula> aulas(Authentication a) {
        return service.aulasHabilitadas(a.getName(), admin(a));
    }

    @PostMapping
    public AvisoResponseDTO crear(@Valid @RequestBody AvisoRequestDTO dto, Authentication a) {
        return service.dto(service.guardarAviso(dto, a.getName()), a.getName());
    }

    @GetMapping("/{id}")
    public AvisoResponseDTO detalle(@PathVariable Integer id, Authentication a) {
        var v = service.avisoXid(id);
        if (!admin(a)
                && !v.getUsuario().getEmail().equals(a.getName())
                && v.getEstado() != Estado.PENDIENTE)
            throw new AccessDeniedException("Aviso de otro usuario.");
        return service.dto(v, a.getName());
    }

    @PutMapping("/{id}")
    public AvisoResponseDTO editar(
            @PathVariable Integer id, @Valid @RequestBody AvisoEdicionDTO dto, Authentication a) {
        return service.dto(service.modificarAvisoProfesor(id, dto, a.getName()), a.getName());
    }

    @DeleteMapping("/{id}")
    public void eliminar(@PathVariable Integer id) {
        service.borrarAviso(id);
    }

    @PutMapping("/{id}/estado")
    public AvisoResponseDTO estado(
            @PathVariable Integer id, @Valid @RequestBody AvisoEstadoDTO dto, Authentication a) {
        return service.dto(service.cambiarEstado(id, dto.getEstado()), a.getName());
    }
}
