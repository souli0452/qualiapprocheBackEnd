package com.qualiapproche.workflow.repository;

import com.qualiapproche.workflow.model.Workflow;
import org.springframework.data.jpa.domain.Specification;

/** La sélection paginée des circuits, poussée en base : la famille de ressources seule. */
public final class WorkflowSpecification {

    private WorkflowSpecification() {
    }

    /** Les circuits d'une famille de ressources, à lire page par page. */
    public static Specification<Workflow> deType(String resourceType) {
        return (racine, requete, cb) -> cb.equal(racine.get("resourceType"), resourceType);
    }
}
