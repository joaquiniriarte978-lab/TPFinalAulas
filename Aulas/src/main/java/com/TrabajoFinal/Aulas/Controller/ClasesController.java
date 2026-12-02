package com.TrabajoFinal.Aulas.Controller;

import com.TrabajoFinal.Aulas.Repository.*;
import com.TrabajoFinal.Aulas.model.ClaseFija;
import com.TrabajoFinal.Aulas.service.AgendaRules;
import com.TrabajoFinal.Aulas.service.ClaseFavoritaService;

import lombok.RequiredArgsConstructor;

import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/clases")
public class ClasesController {
    private final ClaseFijaRepository clases;
    private final ReservaRepository reservas;
    private final AgendaRules agenda;
    private final ClaseFavoritaService favoritas;

    public record Clase(
            Integer comisionId,
            Integer materiaId,
            String materiaNombre,
            String profesorNombre,
            Integer aulaId,
            String aulaNombre,
            LocalDate fecha,
            LocalTime horaInicio,
            LocalTime horaFin,
            String origen,
            boolean favorita) {}

    @Transactional(readOnly = true)
    public List<Clase> listar(LocalDate fecha, Integer materiaId, Integer aulaId) {
        return listar(fecha, materiaId, aulaId, false, null);
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<Clase> listar(
            @RequestParam LocalDate fecha,
            @RequestParam(required = false) Integer materiaId,
            @RequestParam(required = false) Integer aulaId,
            @RequestParam(defaultValue = "false") boolean soloFavoritas,
            Authentication authentication) {
        Set<Integer> favoritasIds = favoritasDe(authentication);
        return clasesDelDia(
                clases.findAll(), fecha, materiaId, aulaId, soloFavoritas, favoritasIds);
    }

    @GetMapping("/semana")
    @Transactional(readOnly = true)
    public List<Clase> semana(
            @RequestParam LocalDate desde,
            @RequestParam(required = false) Integer materiaId,
            @RequestParam(required = false) Integer aulaId,
            @RequestParam(defaultValue = "false") boolean soloFavoritas,
            Authentication authentication) {
        LocalDate lunes = desde.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        List<ClaseFija> fijas = clases.findAll();
        Set<Integer> favoritasIds = favoritasDe(authentication);
        List<Clase> result = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            result.addAll(
                    clasesDelDia(
                            fijas,
                            lunes.plusDays(i),
                            materiaId,
                            aulaId,
                            soloFavoritas,
                            favoritasIds));
        }
        return result;
    }

    @GetMapping("/favoritas")
    public List<Integer> listarFavoritas(Authentication authentication) {
        return favoritas.listarIdsFavoritas(authentication.getName());
    }

    @PostMapping("/favoritas/{id_comision}")
    public void agregarFavorita(
            @PathVariable Integer id_comision, Authentication authentication) {
        favoritas.agregarFavorita(authentication.getName(), id_comision);
    }

    @DeleteMapping("/favoritas/{id_comision}")
    public void quitarFavorita(
            @PathVariable Integer id_comision, Authentication authentication) {
        favoritas.quitarFavorita(authentication.getName(), id_comision);
    }

    private Set<Integer> favoritasDe(Authentication authentication) {
        if (authentication == null) {
            return Set.of();
        }
        return favoritas.listarComisionesFavoritas(authentication.getName());
    }

    private List<Clase> clasesDelDia(
            List<ClaseFija> fijas,
            LocalDate fecha,
            Integer materiaId,
            Integer aulaId,
            boolean soloFavoritas,
            Set<Integer> favoritasIds) {
        List<Clase> result = new ArrayList<>();
        for (var cf : fijas)
            if (agenda.ocurre(cf, fecha) && !agenda.liberada(cf, fecha)) {
                var c = cf.getComision();
                result.add(
                        new Clase(
                                c.getId(),
                                c.getMateria().getId(),
                                c.getMateria().getNombre(),
                                c.getProfesor().getUsuario().getNombre(),
                                cf.getAula().getId(),
                                cf.getAula().getNombre(),
                                fecha,
                                cf.getHoraInicio(),
                                cf.getHoraFin(),
                                "CLASE_FIJA",
                                favoritasIds.contains(c.getId())));
            }
        for (var r : reservas.findByFecha(fecha)) {
            var c = r.getComision();
            result.add(
                    new Clase(
                            c.getId(),
                            c.getMateria().getId(),
                            c.getMateria().getNombre(),
                            c.getProfesor().getUsuario().getNombre(),
                            r.getAula().getId(),
                            r.getAula().getNombre(),
                            fecha,
                            r.getHoraInicio(),
                            r.getHoraFin(),
                            "RESERVA",
                            favoritasIds.contains(c.getId())));
        }
        return result.stream()
                .filter(
                        c ->
                                (materiaId == null || materiaId.equals(c.materiaId()))
                                        && (aulaId == null || aulaId.equals(c.aulaId()))
                                        && (!soloFavoritas || c.favorita()))
                .sorted(Comparator.comparing(Clase::horaInicio).thenComparing(Clase::materiaNombre))
                .toList();
    }
}
