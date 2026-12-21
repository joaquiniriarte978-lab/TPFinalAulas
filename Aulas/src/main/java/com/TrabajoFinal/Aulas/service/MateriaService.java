package com.TrabajoFinal.Aulas.service;

import com.TrabajoFinal.Aulas.Repository.ClaseFijaRepository;
import com.TrabajoFinal.Aulas.Repository.MateriaRepository;
import com.TrabajoFinal.Aulas.Repository.ProfesorRepository;
import com.TrabajoFinal.Aulas.Repository.ComisionRepository;
import com.TrabajoFinal.Aulas.Repository.ReservaRepository;
import com.TrabajoFinal.Aulas.exceptions.ResourceNotFoundException;
import com.TrabajoFinal.Aulas.model.ClaseFija;
import com.TrabajoFinal.Aulas.model.Comision;
import com.TrabajoFinal.Aulas.model.Materia;
import com.TrabajoFinal.Aulas.model.Reserva;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MateriaService{

    private final MateriaRepository materiaRepository;
    private final ProfesorRepository profesorRepository;
    private final ComisionRepository comisionRepository;
    private final ClaseFijaRepository claseFijaRepository;
    private final ReservaRepository reservaRepository;
    private final AgendaRules agenda;

    public List<Materia> listar() {
        return materiaRepository.findAll();
    }

    public Materia listarPorId(Integer id) {
        return materiaRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Materia", id));
    }

    public Materia guardar(Materia materia) {
        String nombre = materia.getNombre().trim();
        if (materiaRepository.existsByNombreIgnoreCase(nombre)) {
            throw new IllegalArgumentException("Ya existe una materia con ese nombre.");
        }
        materia.setNombre(nombre);
        return materiaRepository.save(materia);
    }

    @Transactional
    public void borrar(Integer id){
        Materia materia = listarPorId(id);
        if (profesorRepository.existsByMateriasId(id) || comisionRepository.existsByMateriaId(id)) {
            throw new IllegalArgumentException("No se puede eliminar la materia porque tiene profesores o comisiones vinculados.");
        }
        if (reservaRepository.existsByMateriaTutoriaId(id))
            throw new IllegalArgumentException("No se puede eliminar una materia con tutorías vinculadas.");
        materiaRepository.delete(materia);
    }

    @Transactional
    public Materia actualizar(Integer id, Materia materia) {
        agenda.bloquear();
        Materia m = listarPorId(id);
        String nombre = materia.getNombre().trim();
        if (materiaRepository.existsByNombreIgnoreCaseAndIdNot(nombre, id)) {
            throw new IllegalArgumentException("Ya existe una materia con ese nombre.");
        }
        List<Comision> comisionesMateria = comisionRepository.findByMateriaId(id);
        if (materia.isRequiereLaboratorio()) {
            validarRequisitoLaboratorio(id, comisionesMateria);
        }
        // No se puede bajar la carga por debajo de las clases ya asignadas a sus comisiones.
        for (Comision c : comisionesMateria) {
            if (claseFijaRepository.countByComisionId(c.getId()) > materia.getTomosSemanales())
                throw new IllegalArgumentException(
                        "Hay comisiones con más clases asignadas que los tomos semanales indicados.");
        }
        m.setNombre(nombre);
        m.setRequiereLaboratorio(materia.isRequiereLaboratorio());
        m.setTomosSemanales(materia.getTomosSemanales());
        return materiaRepository.save(m);
    }

    private void validarRequisitoLaboratorio(Integer id, List<Comision> comisionesMateria) {
        for (Comision c : comisionesMateria) {
            if (!c.getFechaFin().isBefore(agenda.hoy())) {
                for (ClaseFija cf : claseFijaRepository.findByComisionId(c.getId())) {
                    if (!cf.getAula().getTipo().esLaboratorio()) {
                        throw new IllegalArgumentException(
                                "No se puede marcar que requiere laboratorio: tiene clases fijas"
                                        + " vigentes en aulas que no son laboratorio.");
                    }
                }
            }
        }
        for (Reserva r : reservaRepository.findReservasByMateria(id)) {
            if (!agenda.termino(r) && !r.getAula().getTipo().esLaboratorio()) {
                throw new IllegalArgumentException(
                        "No se puede marcar que requiere laboratorio: tiene reservas futuras"
                                + " en aulas que no son laboratorio.");
            }
        }
    }

    public List<Materia> listarMateriasLaboratorios (){
        return materiaRepository.findMateriaByrequiereLaboratorio(true);
    }


}
