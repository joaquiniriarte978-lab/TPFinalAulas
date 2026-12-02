package com.TrabajoFinal.Aulas.Controller;

import com.TrabajoFinal.Aulas.Dtos.mesaDTO.DistribucionRequestDTO;
import com.TrabajoFinal.Aulas.Dtos.mesaDTO.MesaResponseDTO;
import com.TrabajoFinal.Aulas.service.MesaService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/aulas/{id_aula}/mesas")
public class MesaController {
    private final MesaService mesaService;

    @GetMapping
    public List<MesaResponseDTO> listar(@PathVariable Integer id_aula) {
        return mesaService.listarMesas(id_aula);
    }

    @PutMapping
    public List<MesaResponseDTO> guardarDistribucion(
            @PathVariable Integer id_aula, @Valid @RequestBody DistribucionRequestDTO dto) {
        return mesaService.guardarDistribucion(id_aula, dto);
    }
}
