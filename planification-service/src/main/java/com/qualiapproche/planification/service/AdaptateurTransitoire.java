package com.qualiapproche.planification.service;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AdaptateurTransitoire implements IFournisseurEnjeux, IFournisseurPI {

    public static final String SOURCE = "TRANSITOIRE";

    private final Map<UUID, Map<String, EnjeuExterne>> enjeux = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, PartieExterne>> parties = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, ExigenceExterne>> exigences = new ConcurrentHashMap<>();

    @Override
    public String source() {
        return SOURCE;
    }

    public void importerEnjeux(UUID directionId, List<EnjeuExterne> importes) {
        enjeux.put(directionId, indexeEnjeux(importes));
    }

    public void importerParties(UUID directionId, List<PartieExterne> importees, List<ExigenceExterne> exigencesImportees) {
        parties.put(directionId, indexeParties(importees));
        exigences.put(directionId, indexeExigences(exigencesImportees));
    }

    @Override
    public List<EnjeuExterne> listerEnjeux(UUID directionId) {
        return List.copyOf(enjeux.getOrDefault(directionId, Map.of()).values());
    }

    @Override
    public List<PartieExterne> listerParties(UUID directionId) {
        return List.copyOf(parties.getOrDefault(directionId, Map.of()).values());
    }

    @Override
    public List<ExigenceExterne> listerExigences(UUID directionId) {
        return List.copyOf(exigences.getOrDefault(directionId, Map.of()).values());
    }

    private static Map<String, EnjeuExterne> indexeEnjeux(List<EnjeuExterne> importes) {
        Map<String, EnjeuExterne> index = new LinkedHashMap<>();
        for (EnjeuExterne enjeu : importes == null ? List.<EnjeuExterne>of() : importes) {
            index.put(enjeu.idExterne(), enjeu);
        }
        return index;
    }

    private static Map<String, PartieExterne> indexeParties(List<PartieExterne> importees) {
        Map<String, PartieExterne> index = new LinkedHashMap<>();
        for (PartieExterne partie : importees == null ? List.<PartieExterne>of() : importees) {
            index.put(partie.idExterne(), partie);
        }
        return index;
    }

    private static Map<String, ExigenceExterne> indexeExigences(List<ExigenceExterne> importees) {
        Map<String, ExigenceExterne> index = new LinkedHashMap<>();
        for (ExigenceExterne exigence : importees == null ? List.<ExigenceExterne>of() : importees) {
            index.put(exigence.idExterne(), exigence);
        }
        return index;
    }
}
