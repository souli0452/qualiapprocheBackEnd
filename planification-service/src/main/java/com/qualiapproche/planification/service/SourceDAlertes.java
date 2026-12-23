package com.qualiapproche.planification.service;

import com.qualiapproche.planification.dto.Candidat;
import com.qualiapproche.planification.entities.TypeAlerte;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Ce qui relève les conditions d'alerte d'un processus. Les règles internes au pilotage (AL-01,
 * AL-02, AL-03, AL-09) en sont une ; celles qui lisent les modules voisins (NC, plans d'action,
 * audits, demandes documentaires) en seront d'autres.
 */
public interface SourceDAlertes {

    /** Le processus, sa direction, les règles actives par code, et le jour de la détection. */
    record Contexte(UUID structureId, UUID directionId, Map<String, TypeAlerte> regles, LocalDate aujourdhui) {

        public boolean active(String code) {
            return regles.containsKey(code);
        }

        public int seuil(String code) {
            return regles.get(code).getSeuil();
        }
    }

    /** Les codes des règles que cette source relève : si elle est en panne, leurs alertes restent en l'état. */
    Set<String> regles();

    List<Candidat> candidats(Contexte contexte);
}
