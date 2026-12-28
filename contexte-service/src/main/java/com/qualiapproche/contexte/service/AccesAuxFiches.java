package com.qualiapproche.contexte.service;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.utils.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;

/**
 * Qui voit une fiche d'un registre et qui la conduit : la règle commune aux enjeux et aux parties
 * intéressées. Chaque registre n'y ajoute que ses statuts et ses permissions.
 */
@RequiredArgsConstructor
public abstract class AccesAuxFiches<F extends AuditEntity> {

    protected final PermissionChecker perm;
    private final String droitConfidentiel;
    private final String droitGestion;

    protected abstract boolean confidentielle(F fiche);

    protected abstract String responsable(F fiche);

    /**
     * Une fiche confidentielle se montre aux titulaires de la permission, ainsi qu'à son créateur et à
     * son responsable : sans quoi celui qui doit l'évaluer ne pourrait pas l'ouvrir.
     */
    public boolean visible(F fiche) {
        return !confidentielle(fiche) || voitLesConfidentiels() || estLui(fiche.getCreatedById()) || estLui(responsable(fiche));
    }

    /** La même règle, posée dans la requête du registre : une page ne se filtre pas après coup. */
    Specification<F> visibles() {
        if (voitLesConfidentiels()) {
            return null;
        }
        String moi = SecurityUtils.getCurrentUserId();
        return (fiche, requete, cb) -> moi == null ? cb.isFalse(fiche.get("confidentiel"))
                : cb.or(cb.isFalse(fiche.get("confidentiel")), cb.equal(fiche.get("createdById"), moi),
                        cb.equal(fiche.get("responsableId").as(String.class), moi));
    }

    public boolean voitLesConfidentiels() {
        return perm.detient(droitConfidentiel);
    }

    public boolean gere() {
        return perm.detient(droitGestion);
    }

    /** Celui qui conduit le traitement : le responsable de la fiche, ou la gestion du registre. */
    public boolean conduit(F fiche) {
        return gere() || estLui(responsable(fiche));
    }

    public static boolean estLui(String utilisateurId) {
        return utilisateurId != null && utilisateurId.equals(SecurityUtils.getCurrentUserId());
    }
}
