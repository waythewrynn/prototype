package com.enageo.sgpf.service;

import com.enageo.sgpf.domain.entity.Puits;
import com.enageo.sgpf.repository.PuitsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class PuitsService {

    private final PuitsRepository puitsRepo;

    public PuitsService(PuitsRepository puitsRepo) {
        this.puitsRepo = puitsRepo;
    }

    public List<Puits> findAll() {
        return puitsRepo.findAllByOrderByNomAsc();
    }

    public Puits findById(Long id) {
        return puitsRepo.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Puits introuvable: " + id));
    }

    @Transactional
    public Puits save(Puits puits) {
        return puitsRepo.save(puits);
    }

    public record NearestWell(Puits puits, double distanceKm) {}

    /**
     * DEC-05 Option A: Select up to {@code limit} closest completed wells within default 50 km radius.
     */
    public List<NearestWell> findNearestCompletedWells(Puits target, int limit) {
        return findNearestCompletedWells(target, limit, 50.0);
    }

    /**
     * Select up to {@code limit} closest completed wells within {@code maxRadiusKm} km (sorted ascending by distance).
     */
    public List<NearestWell> findNearestCompletedWells(Puits target, int limit, Double maxRadiusKm) {
        return puitsRepo.findByHistoriqueTermineTrueOrderByNomAsc().stream()
                .filter(p -> !p.getId().equals(target.getId()))
                .map(p -> new NearestWell(p, haversineKm(target.getLatitude(), target.getLongitude(), p.getLatitude(), p.getLongitude())))
                .filter(nw -> maxRadiusKm == null || nw.distanceKm() <= maxRadiusKm)
                .sorted(Comparator.comparingDouble(NearestWell::distanceKm))
                .limit(limit)
                .toList();
    }

    public static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        final double R = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return Math.round(R * c * 100.0) / 100.0;
    }
}
