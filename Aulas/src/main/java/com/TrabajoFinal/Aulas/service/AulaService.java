package com.TrabajoFinal.Aulas.service;

import com.TrabajoFinal.Aulas.Repository.AulaRepository;
import com.TrabajoFinal.Aulas.Repository.AvisoRepository;
import com.TrabajoFinal.Aulas.Repository.ReservaRepository;
import com.TrabajoFinal.Aulas.Repository.ClaseFijaRepository;
import com.TrabajoFinal.Aulas.Repository.ClaseFijaLiberadaRepository;
import com.TrabajoFinal.Aulas.Repository.MesaRepository;
import com.TrabajoFinal.Aulas.exceptions.ResourceNotFoundException;
import com.TrabajoFinal.Aulas.model.Aula;
import com.TrabajoFinal.Aulas.model.ClaseFija;
import com.TrabajoFinal.Aulas.model.Mesa;
import com.TrabajoFinal.Aulas.model.Reserva;
import com.TrabajoFinal.Aulas.model.enums.ElementoAfectado;
import com.TrabajoFinal.Aulas.model.enums.Estado;
import com.TrabajoFinal.Aulas.model.enums.EstadoReserva;
import com.TrabajoFinal.Aulas.model.enums.Tipo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AulaService {
    private record EspacioPlanoBase(
            String codigoPlano, String nombre, int capacidad, Tipo tipo, String equipamiento) {}

    private static final List<EspacioPlanoBase> ESPACIOS_PLANO =
            List.of(
                    new EspacioPlanoBase("PB-TALLER-GARAGE", "Taller Garage", 35, Tipo.LABORATORIO, "93.7 m² · Taller mecánico y prácticas"),
                    new EspacioPlanoBase("PB-TALLER-1", "Taller 1 Soldadura", 35, Tipo.LABORATORIO, "94.5 m² · Equipos de soldadura y bancos"),
                    new EspacioPlanoBase("PB-ACUICULTURA", "Lab. Acuicultura", 45, Tipo.LABORATORIO, "157.5 m² · Estanques y equipamiento"),
                    new EspacioPlanoBase("PB-LAB-GENERAL", "Lab. Procesos", 30, Tipo.LABORATORIO, "53.8 m² · Mesadas de ensayo"),
                    new EspacioPlanoBase("PB-LAB-QUIMICA", "Lab. Química", 25, Tipo.LABORATORIO, "34.3 m² · Campana y mesadas químicas"),
                    new EspacioPlanoBase("PB-LAB-MICRO", "Lab. Microbiología", 25, Tipo.LABORATORIO, "31.8 m² · Sector de siembra y cultivo"),
                    new EspacioPlanoBase("PB-LAB-SENSORIAL", "Análisis Sensorial", 24, Tipo.LABORATORIO, "30.5 m² · Cabinas de cata y ensayo"),
                    new EspacioPlanoBase("PB-AULA-01", "Aula 01", 36, Tipo.AULA, "36.4 m² · Pizarrón y proyector"),
                    new EspacioPlanoBase("PB-AULA-02", "Aula 02", 35, Tipo.AULA, "35.3 m² · Pizarrón y proyector"),
                    new EspacioPlanoBase("PB-AULA-03", "Aula 03", 32, Tipo.AULA, "32.0 m² · Pizarrón y proyector"),
                    new EspacioPlanoBase("PB-AULA-04", "Aula 04", 28, Tipo.AULA, "28.5 m² · Pizarrón"),
                    new EspacioPlanoBase("PB-AULA-05", "Aula 05", 34, Tipo.AULA, "34.2 m² · Pizarrón y proyector"),
                    new EspacioPlanoBase("PB-AULA-06", "Aula 06", 34, Tipo.AULA, "33.5 m² · Pizarrón y proyector"),
                    new EspacioPlanoBase("PB-AULA-07", "Aula 07", 30, Tipo.AULA, "30.0 m² · Pizarrón y proyector"),
                    new EspacioPlanoBase("PB-IDIOMAS-SALA-1", "Sala Idiomas 1", 30, Tipo.LABORATORIO_IDIOMAS, "32.9 m² · Audio y pantalla"),
                    new EspacioPlanoBase("PB-IDIOMAS-1", "Lab. Idiomas 1", 30, Tipo.LABORATORIO_IDIOMAS, "30.3 m² · Cabinas de audio y proyector"),
                    new EspacioPlanoBase("PB-IDIOMAS-2", "Lab. Idiomas 2", 24, Tipo.LABORATORIO_IDIOMAS, "23.0 m² · Audio y proyector"),
                    new EspacioPlanoBase("PB-COMP-2", "Lab. Computación 2", 45, Tipo.LABORATORIO, "85.8 m² · PCs en red y proyector"),
                    new EspacioPlanoBase("PB-COMP-3", "Lab. Computación 3", 28, Tipo.LABORATORIO, "29.7 m² · PCs en red y proyector"),
                    new EspacioPlanoBase("PB-COMP-4", "Lab. Computación 4", 35, Tipo.LABORATORIO, "44.7 m² · PCs en red y proyector"),
                    new EspacioPlanoBase("PB-COMP-5", "Lab. Computación 5", 38, Tipo.LABORATORIO, "50.0 m² · PCs en red y proyector"),
                    new EspacioPlanoBase("PB-COMP-6-7", "Lab. Comp. 6 y 7", 50, Tipo.LABORATORIO, "88.7 m² · Sala doble de PCs y proyector"),
                    new EspacioPlanoBase("PB-COMP-8", "Lab. Computación 8", 32, Tipo.LABORATORIO, "36.5 m² · PCs en red y proyector"),
                    new EspacioPlanoBase("PB-LAB-MECANICO", "Lab. Mecánico", 30, Tipo.LABORATORIO, "Ensayos mecánicos y banco de pruebas"),
                    new EspacioPlanoBase("PA-AULA-3", "Aula 3 Oeste", 35, Tipo.AULA, "Ala oeste · Pizarrón y ventilación natural"),
                    new EspacioPlanoBase("PA-AULA-2", "Aula 2 Oeste", 35, Tipo.AULA, "Ala oeste · Pizarrón y ventilación natural"),
                    new EspacioPlanoBase("PA-AULA-1", "Aula 1 Oeste", 35, Tipo.AULA, "Ala oeste · Pizarrón y ventilación natural"),
                    new EspacioPlanoBase("PA-TALLER-2", "Taller 2", 40, Tipo.LABORATORIO, "94.5 m² · Talleres comunitarios"),
                    new EspacioPlanoBase("PA-AULA-SUR-1", "Aula Sur 1", 45, Tipo.AULA, "65.0 m² · Bloque sur · Pizarrón"),
                    new EspacioPlanoBase("PA-AULA-SUR-2", "Aula Sur 2", 45, Tipo.AULA, "65.0 m² · Bloque sur · Pizarrón"),
                    new EspacioPlanoBase("PA-AULA-102", "Aula 102", 42, Tipo.AULA, "48.7 m² · Pizarrón y proyector"),
                    new EspacioPlanoBase("PA-AULA-103", "Aula 103", 55, Tipo.AULA, "63.8 m² · Pizarrón y proyector"),
                    new EspacioPlanoBase("PA-AULA-104", "Aula 104", 26, Tipo.AULA, "26.7 m² · Pizarrón"),
                    new EspacioPlanoBase("PA-AULA-105", "Aula 105", 26, Tipo.AULA, "26.0 m² · Pizarrón"),
                    new EspacioPlanoBase("PA-AULA-106", "Aula 106", 30, Tipo.AULA, "31.1 m² · Pizarrón y proyector"),
                    new EspacioPlanoBase("PA-AULA-107", "Aula 107", 27, Tipo.AULA, "27.1 m² · Pizarrón"),
                    new EspacioPlanoBase("PA-AULA-108", "Aula 108", 48, Tipo.AULA, "52.3 m² · Pizarrón y proyector"),
                    new EspacioPlanoBase("PA-AULA-110", "Aula 110", 36, Tipo.AULA, "36.4 m² · Pizarrón y proyector"),
                    new EspacioPlanoBase("PA-AULA-111", "Aula 111", 35, Tipo.AULA, "35.3 m² · Pizarrón y proyector"),
                    new EspacioPlanoBase("PA-AULA-112", "Aula 112", 32, Tipo.AULA, "32.0 m² · Pizarrón y proyector"),
                    new EspacioPlanoBase("PA-AULA-113", "Aula 113", 28, Tipo.AULA, "28.5 m² · Pizarrón"),
                    new EspacioPlanoBase("PA-AULA-114", "Aula 114", 34, Tipo.AULA, "34.2 m² · Pizarrón y proyector"),
                    new EspacioPlanoBase("PA-AULA-115", "Aula 115", 34, Tipo.AULA, "33.5 m² · Pizarrón y proyector"),
                    new EspacioPlanoBase("PA-AULA-116", "Aula 116", 28, Tipo.AULA, "28.8 m² · Pizarrón"),
                    new EspacioPlanoBase("PA-AULA-117", "Aula 117", 55, Tipo.AULA, "61.2 m² · Pizarrón y proyector"),
                    new EspacioPlanoBase("PA-AULA-118", "Aula 118", 38, Tipo.AULA, "40.4 m² · Pizarrón y proyector"),
                    new EspacioPlanoBase("PA-AULA-119", "Aula 119", 40, Tipo.AULA, "41.7 m² · Pizarrón y proyector"),
                    new EspacioPlanoBase("PA-LAB-BASICAS", "Lab. Cs. Básicas", 38, Tipo.LABORATORIO, "41.8 m² · Física y química general"),
                    new EspacioPlanoBase("PA-LAB-MICRO", "Lab. Microb. PA", 32, Tipo.LABORATORIO, "37.1 m² · Siembra y microscopía"),
                    new EspacioPlanoBase("PA-AULA-MAGNA", "Aula Magna", 100, Tipo.SUM, "168.6 m² · Auditorio, sonido y proyector"));

    private final AulaRepository aulaRepository;
    private final ReservaRepository reservaRepository;
    private final AvisoRepository avisoRepository;
    private final ClaseFijaRepository claseFijaRepository;
    private final ClaseFijaLiberadaRepository liberacionRepository;
    private final MesaRepository mesaRepository;
    private final AgendaRules agenda;

    public List<Aula> listarAulas(){
        return aulaRepository.findAll();
    }

    public Aula aulaXid(Integer id) {
        return aulaRepository.findById(id)
                .orElseThrow(()-> new ResourceNotFoundException("Aula", id));
    }

    public Aula guardarAula(Aula aula){
        String nombre = aula.getNombre().trim();
        String codigoPlano = normalizarCodigoPlano(aula.getCodigoPlano());
        if (aulaRepository.existsByNombreIgnoreCase(nombre)) {
            throw new IllegalArgumentException("Ya existe un aula con ese nombre.");
        }
        if (codigoPlano != null && aulaRepository.existsByCodigoPlanoIgnoreCase(codigoPlano)) {
            throw new IllegalArgumentException("Ese espacio del plano ya está asignado a otra aula.");
        }
        aula.setNombre(nombre);
        aula.setCodigoPlano(codigoPlano);
        return aulaRepository.save(aula);
    }

    @Transactional
    public List<Aula> cargarAulasPlano() {
        for (EspacioPlanoBase espacio : ESPACIOS_PLANO) {
            if (aulaRepository.existsByCodigoPlanoIgnoreCase(espacio.codigoPlano())) {
                continue;
            }
            var existente = aulaRepository.findByNombreIgnoreCase(espacio.nombre());
            if (existente.isPresent()) {
                Aula aula = existente.get();
                if (aula.getCodigoPlano() == null) {
                    aula.setCodigoPlano(espacio.codigoPlano());
                    aulaRepository.save(aula);
                }
            } else {
                aulaRepository.save(
                        new Aula(
                                null,
                                espacio.nombre(),
                                espacio.capacidad(),
                                espacio.tipo(),
                                espacio.equipamiento(),
                                espacio.codigoPlano()));
            }
        }
        return aulaRepository.findAll();
    }

    @Transactional
    public void borrarAula(Integer id)  {
        Aula borrada = aulaXid(id);
        if (claseFijaRepository.existsByAulaId(id)) {
            throw new IllegalArgumentException("No se puede eliminar el aula porque tiene clases fijas asignadas.");
        }
        List<Reserva> reservasDelAula = reservaRepository.findByAulaId(id);
        if (reservasDelAula.stream()
                .anyMatch(r -> r.getEstadoReserva() == EstadoReserva.RESERVADA && !agenda.termino(r))) {
            throw new IllegalArgumentException("No se puede eliminar el aula porque tiene reservas activas.");
        }
        if (avisoRepository.existsByAulaIdAndEstadoNot(id, Estado.RESUELTO)) {
            throw new IllegalArgumentException("No se puede eliminar el aula porque tiene avisos sin resolver.");
        }
        // Se conserva la excepción histórica de las clases fijas liberadas por esas reservas.
        for (Reserva reserva : reservasDelAula) {
            liberacionRepository.findByReservaId(reserva.getId())
                    .ifPresent(
                            l -> {
                                l.setReserva(null);
                                liberacionRepository.save(l);
                            });
        }
        avisoRepository.deleteAll(avisoRepository.findByAulaId(id));
        reservaRepository.deleteAll(reservasDelAula);
        // El diseño de mesas se borra junto con el aula (ya no hay avisos que apunten a ellas).
        mesaRepository.deleteByAulaId(id);
        aulaRepository.delete(borrada);
    }

    @Transactional
    public Aula modificarAula(Integer id, Aula nueva) {
        Aula modificada = aulaXid(id);
        String nombre = nueva.getNombre().trim();
        String codigoPlano = normalizarCodigoPlano(nueva.getCodigoPlano());
        if (aulaRepository.existsByNombreIgnoreCaseAndIdNot(nombre, id)) {
            throw new IllegalArgumentException("Ya existe un aula con ese nombre.");
        }
        if (codigoPlano != null
                && aulaRepository.existsByCodigoPlanoIgnoreCaseAndIdNot(codigoPlano, id)) {
            throw new IllegalArgumentException("Ese espacio del plano ya está asignado a otra aula.");
        }
        if (nueva.getCapacidad() < modificada.getCapacidad()) {
            validarCapacidad(id, nueva.getCapacidad());
        }
        if (!nueva.getTipo().esLaboratorio()) {
            validarCambioDeLaboratorio(id);
        }
        if (!nueva.getTipo().admiteComputadoras()) {
            quitarComputadoras(id);
        }
        modificada.setCapacidad(nueva.getCapacidad());
        modificada.setTipo(nueva.getTipo());
        modificada.setEquipamiento(nueva.getEquipamiento());
        modificada.setNombre(nombre);
        modificada.setCodigoPlano(codigoPlano);
        return aulaRepository.save(modificada);
    }

    private String normalizarCodigoPlano(String codigoPlano) {
        if (codigoPlano == null || codigoPlano.isBlank()) {
            return null;
        }
        return codigoPlano.trim().toUpperCase();
    }

    private void validarCapacidad(Integer idAula, int nuevaCapacidad) {
        for (ClaseFija cf : claseFijaRepository.findByAulaId(idAula)) {
            if (!cf.getComision().getFechaFin().isBefore(agenda.hoy())
                    && cf.getComision().getCantAlumnos() > nuevaCapacidad) {
                throw new IllegalArgumentException(
                        "No se puede bajar la capacidad del aula: tiene clases fijas vigentes de"
                                + " comisiones con más alumnos.");
            }
        }
        for (Reserva r : reservaRepository.findByAulaId(idAula)) {
            if (r.getEstadoReserva() == EstadoReserva.RESERVADA
                    && !agenda.termino(r)
                    && !r.esTutoria()
                    && r.getComision().getCantAlumnos() > nuevaCapacidad) {
                throw new IllegalArgumentException(
                        "No se puede bajar la capacidad del aula: tiene reservas futuras de"
                                + " comisiones con más alumnos.");
            }
        }
    }

    private void validarCambioDeLaboratorio(Integer idAula) {
        for (ClaseFija cf : claseFijaRepository.findByAulaId(idAula)) {
            if (!cf.getComision().getFechaFin().isBefore(agenda.hoy())
                    && cf.getComision().getMateria().isRequiereLaboratorio()) {
                throw new IllegalArgumentException(
                        "No se puede cambiar el tipo del aula: tiene clases fijas vigentes de"
                                + " materias que requieren laboratorio.");
            }
        }
        for (Reserva r : reservaRepository.findByAulaId(idAula)) {
            if (r.getEstadoReserva() == EstadoReserva.RESERVADA
                    && !agenda.termino(r)
                    && r.getMateria().isRequiereLaboratorio()) {
                throw new IllegalArgumentException(
                        "No se puede cambiar el tipo del aula: tiene reservas futuras de materias"
                                + " que requieren laboratorio.");
            }
        }
    }

    /**
     * HU-31: si el aula deja de ser laboratorio, sus mesas dejan de tener computadora. No se
     * permite mientras haya avisos sin resolver sobre esas computadoras.
     */
    private void quitarComputadoras(Integer idAula) {
        if (avisoRepository.existsByMesaAulaIdAndElementoAfectadoAndEstadoNot(
                idAula, ElementoAfectado.COMPUTADORA, Estado.RESUELTO)) {
            throw new IllegalArgumentException(
                    "No se puede cambiar el tipo del aula: tiene avisos sin resolver sobre"
                            + " computadoras.");
        }
        for (Mesa mesa : mesaRepository.findByAulaIdOrderByFilaAscColumnaAsc(idAula)) {
            if (mesa.isTieneComputadora()) {
                mesa.setTieneComputadora(false);
                mesaRepository.save(mesa);
            }
        }
    }
}
