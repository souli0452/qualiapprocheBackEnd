package com.qualiapproche.evaluation.repository;

import com.qualiapproche.evaluation.entities.ProgrammeAudit;
import org.springframework.data.jpa.domain.Specification;

import java.util.UUID;

/** Le registre des programmes d'audit, poussé en base : la direction borne la sélection. */
public final class ProgrammeAuditSpecification {

    private ProgrammeAuditSpecification() {
    }

    /** Les programmes de la direction, à lire page par page. */
    public static Specification<ProgrammeAudit> de(UUID directionId) {
        return (racine, requete, cb) -> cb.equal(racine.get("directionId"), directionId);
    }
}
