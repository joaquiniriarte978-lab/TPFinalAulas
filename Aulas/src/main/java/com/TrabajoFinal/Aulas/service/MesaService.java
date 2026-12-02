package com.TrabajoFinal.Aulas.service;

import com.TrabajoFinal.Aulas.Dtos.mesaDTO.DistribucionRequestDTO;
import com.TrabajoFinal.Aulas.Dtos.mesaDTO.MesaRequestDTO;
import com.TrabajoFinal.Aulas.Dtos.mesaDTO.MesaResponseDTO;
import com.TrabajoFinal.Aulas.Repository.AvisoRepository;
import com.TrabajoFinal.Aulas.Repository.MesaRepository;
import com.TrabajoFinal.Aulas.model.Aula;
import com.TrabajoFinal.Aulas.model.Aviso;
import com.TrabajoFinal.Aulas.model.Mesa;
import com.TrabajoFinal.Aulas.model.enums.ElementoAfectado;
import com.TrabajoFinal.Aulas.model.enums.Estado;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MesaService {
    private final MesaRepository mesaRepository;
    private final AvisoRepository avisoRepository;
    private final AulaService aulaService;

    public List<MesaResponseDTO> listarMesas(Integer idAula) {
        aulaService.aulaXid(idAula); // Si el aula no existe, responde 404.
        return mesaRepository.findByAulaIdOrderByFilaAscColumnaAsc(idAula).stream()
                .map(this::dto)
                .toList();
    }

    /**
     * Guarda el diseño de mesas que armó el administrador en el editor.
     *
     * <ul>
     *   <li>Las mesas que siguen en la misma posición se conservan (con su historial de avisos) y
     *       se actualiza si tienen computadora.
     *   <li>Las mesas que ya no están en el diseño se quitan, salvo que tengan avisos sin resolver.
     *   <li>Las posiciones nuevas se agregan como mesas nuevas.
     * </ul>
     *
     * Al final, todas las mesas se vuelven a numerar en orden de lectura.
     */
    @Transactional
    public List<MesaResponseDTO> guardarDistribucion(Integer idAula, DistribucionRequestDTO dto) {
        Aula aula = aulaService.aulaXid(idAula);
        List<MesaRequestDTO> diseno = dto.getMesas();
        validarPosicionesSinRepetir(diseno);
        validarComputadoras(aula, diseno);

        List<Mesa> mesasDelAula = new ArrayList<>();

        // 1. Recorrer las mesas actuales: conservar las que siguen y quitar las demás.
        for (Mesa mesa : mesaRepository.findByAulaIdOrderByFilaAscColumnaAsc(idAula)) {
            MesaRequestDTO enElDiseno = buscarEnElDiseno(diseno, mesa.getFila(), mesa.getColumna());
            if (enElDiseno == null) {
                quitarMesa(mesa);
            } else {
                cambiarComputadora(mesa, enElDiseno.isTieneComputadora());
                mesasDelAula.add(mesa);
            }
        }

        // 2. Crear una mesa en cada posición que todavía no tenía una.
        for (MesaRequestDTO nueva : diseno) {
            if (!hayMesaEn(mesasDelAula, nueva)) {
                Mesa mesa = new Mesa();
                mesa.setAula(aula);
                mesa.setFila(nueva.getFila());
                mesa.setColumna(nueva.getColumna());
                mesa.setTieneComputadora(nueva.isTieneComputadora());
                mesasDelAula.add(mesa);
            }
        }

        // 3. Numerar en orden de lectura: desde el frente hacia el fondo y de izquierda a derecha.
        mesasDelAula.sort(Comparator.comparingInt(Mesa::getFila).thenComparingInt(Mesa::getColumna));
        for (int i = 0; i < mesasDelAula.size(); i++) {
            mesasDelAula.get(i).setNumero(i + 1);
        }

        return mesaRepository.saveAll(mesasDelAula).stream().map(this::dto).toList();
    }

    private void quitarMesa(Mesa mesa) {
        if (avisoRepository.existsByMesaIdAndEstadoNot(mesa.getId(), Estado.RESUELTO)) {
            throw new IllegalArgumentException(
                    "No se puede quitar la mesa "
                            + mesa.getNumero()
                            + " porque tiene avisos sin resolver.");
        }
        // Los avisos ya resueltos se conservan en el historial como avisos generales del aula.
        for (Aviso aviso : avisoRepository.findByMesaId(mesa.getId())) {
            aviso.setMesa(null);
            aviso.setElementoAfectado(null);
            avisoRepository.save(aviso);
        }
        mesaRepository.delete(mesa);
    }

    private void cambiarComputadora(Mesa mesa, boolean tieneComputadora) {
        boolean seQuitaLaComputadora = mesa.isTieneComputadora() && !tieneComputadora;
        if (seQuitaLaComputadora
                && avisoRepository.existsByMesaIdAndElementoAfectadoAndEstadoNot(
                        mesa.getId(), ElementoAfectado.COMPUTADORA, Estado.RESUELTO)) {
            throw new IllegalArgumentException(
                    "No se puede quitar la computadora de la mesa "
                            + mesa.getNumero()
                            + " porque tiene avisos sin resolver sobre ella.");
        }
        mesa.setTieneComputadora(tieneComputadora);
    }

    private void validarComputadoras(Aula aula, List<MesaRequestDTO> diseno) {
        boolean hayComputadoras = diseno.stream().anyMatch(MesaRequestDTO::isTieneComputadora);
        if (hayComputadoras && !aula.getTipo().admiteComputadoras()) {
            throw new IllegalArgumentException(
                    "Solo las aulas de tipo laboratorio pueden tener computadoras.");
        }
    }

    private void validarPosicionesSinRepetir(List<MesaRequestDTO> diseno) {
        long posicionesDistintas =
                diseno.stream().map(m -> m.getFila() + "," + m.getColumna()).distinct().count();
        if (posicionesDistintas != diseno.size()) {
            throw new IllegalArgumentException("Hay más de una mesa en la misma posición.");
        }
    }

    /** Devuelve la mesa del diseño que está en esa posición, o null si no hay ninguna. */
    private MesaRequestDTO buscarEnElDiseno(List<MesaRequestDTO> diseno, int fila, int columna) {
        return diseno.stream()
                .filter(m -> m.getFila() == fila && m.getColumna() == columna)
                .findFirst()
                .orElse(null);
    }

    private boolean hayMesaEn(List<Mesa> mesas, MesaRequestDTO posicion) {
        return mesas.stream()
                .anyMatch(
                        m ->
                                m.getFila() == posicion.getFila()
                                        && m.getColumna() == posicion.getColumna());
    }

    private MesaResponseDTO dto(Mesa mesa) {
        MesaResponseDTO dto = new MesaResponseDTO();
        dto.setId(mesa.getId());
        dto.setFila(mesa.getFila());
        dto.setColumna(mesa.getColumna());
        dto.setNumero(mesa.getNumero());
        dto.setTieneComputadora(mesa.isTieneComputadora());
        dto.setAvisosAbiertos(
                avisoRepository.countByMesaIdAndEstadoNot(mesa.getId(), Estado.RESUELTO));
        return dto;
    }
}
