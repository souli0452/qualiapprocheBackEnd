package com.qualiapproche.support.repository;

import com.qualiapproche.support.model.DocumentQms;
import com.qualiapproche.support.model.DocumentStructureAccess;
import com.qualiapproche.support.model.DocumentUserAccess;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

/**
 * La sélection paginée des documents partagés avec un utilisateur, poussée en base : le partage
 * nominatif (qui porte un rôle) ou le partage consenti à sa structure.
 */
public final class PartageDocumentSpecification {

    private PartageDocumentSpecification() {
    }

    /**
     * Les documents partagés avec l'utilisateur, nominativement ou à sa structure entière ;
     * sans structure connue, nominativement seulement. Un document visé par les deux voies ne
     * compte qu'une fois — la ligne du document est unique, et c'est au regroupement des
     * conditions d'accès de donner la priorité au partage nominatif.
     */
    public static Specification<DocumentQms> partagesAvec(String userId, String structureId) {
        return (racine, requete, cb) -> {
            Subquery<DocumentUserAccess> nominatif = requete.subquery(DocumentUserAccess.class);
            Root<DocumentUserAccess> acces = nominatif.from(DocumentUserAccess.class);
            nominatif.select(acces).where(
                    cb.equal(acces.get("document"), racine),
                    cb.equal(acces.get("userId"), userId));
            if (structureId == null) {
                return cb.exists(nominatif);
            }
            Subquery<DocumentStructureAccess> collectif = requete.subquery(DocumentStructureAccess.class);
            Root<DocumentStructureAccess> partage = collectif.from(DocumentStructureAccess.class);
            collectif.select(partage).where(
                    cb.equal(partage.get("document"), racine),
                    cb.equal(partage.get("structureId"), structureId));
            return cb.or(cb.exists(nominatif), cb.exists(collectif));
        };
    }
}
