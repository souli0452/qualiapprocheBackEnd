package com.qualiapproche.planification.pilotage.calcul;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Un calcul à la fois par processus.
 *
 * <p>Le moteur efface puis réécrit les évaluations d'un indicateur et les photographies d'un
 * processus, dans des tables à clé unique. Deux validations simultanées dans le même processus
 * effaçaient chacune ce que l'autre n'avait pas encore écrit, puis écrivaient toutes deux : la
 * seconde heurtait l'unicité, et sa validation était annulée avec elle.</p>
 *
 * <p>Le verrou est un verrou consultatif de PostgreSQL, pris dans la transaction de l'acte et
 * rendu avec elle ({@code pg_advisory_xact_lock}) : la seconde validation attend que la première
 * soit validée, puis recalcule sur ses données. Le reprendre dans la même transaction ne bloque
 * pas. Aucune table n'est verrouillée : les lectures du tableau de bord passent.</p>
 */
@Component
public class VerrouDuProcessus {

    /** Le verrou rend {@code void}, que JPA ne sait pas lire : on compte la ligne qui le porte. */
    private static final String PRENDRE = "SELECT COUNT(*) FROM (SELECT pg_advisory_xact_lock(:cle)) AS verrou";

    @PersistenceContext
    private EntityManager em;

    /** Attend, si un autre calcul tient ce processus, puis le tient jusqu'à la fin de la transaction. */
    public void prendre(UUID structureId) {
        if (structureId == null) {
            return;
        }
        em.createNativeQuery(PRENDRE).setParameter("cle", cle(structureId)).getSingleResult();
    }

    /** La clé du verrou : les 128 bits de l'identifiant repliés en 64. Une collision ne fait qu'attendre. */
    static long cle(UUID structureId) {
        return structureId.getMostSignificantBits() ^ structureId.getLeastSignificantBits();
    }
}
