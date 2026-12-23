package com.qualiapproche.contexte.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.utils.PermissionsEnjeux;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Qui voit quel enjeu, et qui peut y toucher (RG-ENJ-095, 120, 131). */
@Component
@RequiredArgsConstructor
public class AccesAuxEnjeux {

    private final EnjeuRepository depot;
    private final PermissionChecker perm;

    /**
     * L'enjeu demandé, s'il est de la direction de l'appelant et qu'il peut le voir. Sinon 404, et non
     * 403 : un refus dirait que l'enjeu existe.
     */
    @Transactional(readOnly = true)
    public Enjeu exiger(UUID id) {
        return depot.findByIdAndDirectionId(id, DirectionCourante.exiger()).filter(this::visible)
                .orElseThrow(() -> Saisie.introuvable("Aucun enjeu ne porte cet identifiant : " + id));
    }

    /**
     * Un enjeu confidentiel se montre aux titulaires de la permission, ainsi qu'à son créateur et à son
     * responsable : sans quoi celui qui doit l'évaluer ne pourrait pas l'ouvrir.
     */
    public boolean visible(Enjeu e) {
        return !e.isConfidentiel() || voitLesConfidentiels() || estLui(e.getCreatedById()) || estLui(e.getResponsableId());
    }

    /** La même règle, posée dans la requête du registre : une page ne se filtre pas après coup. */
    Specification<Enjeu> visibles() {
        if (voitLesConfidentiels()) {
            return null;
        }
        String moi = SecurityUtils.getCurrentUserId();
        return (enjeu, requete, cb) -> moi == null ? cb.isFalse(enjeu.get("confidentiel"))
                : cb.or(cb.isFalse(enjeu.get("confidentiel")), cb.equal(enjeu.get("createdById"), moi),
                        cb.equal(enjeu.get("responsableId"), moi));
    }

    public boolean voitLesConfidentiels() {
        return perm.detient(PermissionsEnjeux.CONFIDENTIEL);
    }

    public boolean gere() {
        return perm.detient(PermissionsEnjeux.GESTION);
    }

    /** Le brouillon est à son créateur, la fiche en évaluation à son responsable ; ensuite, elle est figée. */
    public boolean modifiable(Enjeu e) {
        if (e.isArchive()) {
            return false;
        }
        return switch (e.getStatut()) {
            case BROUILLON -> gere() || estLui(e.getCreatedById());
            case EN_EVALUATION -> gere() || estLui(e.getResponsableId());
            default -> false;
        };
    }

    public boolean evaluable(Enjeu e) {
        return e.getStatut() == StatutEnjeu.EN_EVALUATION && modifiable(e)
                && perm.detient(PermissionsEnjeux.EVALUATION, PermissionsEnjeux.GESTION);
    }

    /** Celui qui conduit le traitement : le responsable de l'enjeu, ou la gestion des enjeux. */
    public boolean conduit(Enjeu e) {
        return gere() || estLui(e.getResponsableId());
    }

    /** Le plan se compose avec la fiche, puis se complète pendant le traitement. */
    public boolean planifiable(Enjeu e) {
        return modifiable(e) || !e.isArchive() && e.getStatut() == StatutEnjeu.EN_TRAITEMENT && conduit(e);
    }

    void exigerDePouvoirPlanifier(Enjeu e) {
        if (e.getStatut() != StatutEnjeu.EN_TRAITEMENT) {
            exigerModifiable(e);
        } else if (!planifiable(e)) {
            throw new BusinessException("Seul le responsable de l'enjeu complète son plan d'actions.", HttpStatus.FORBIDDEN);
        }
    }

    void exigerModifiable(Enjeu e) {
        if (e.isArchive() || e.getStatut() != StatutEnjeu.BROUILLON && e.getStatut() != StatutEnjeu.EN_EVALUATION) {
            throw Saisie.conflit("L'enjeu " + e.getReference() + " ne se modifie plus : il est « "
                    + (e.isArchive() ? "Archivé" : e.getStatut().libelle()) + " ».");
        }
        if (!modifiable(e)) {
            throw new BusinessException(e.getStatut() == StatutEnjeu.BROUILLON
                    ? "Seul son créateur peut modifier ce brouillon." : "Seul le responsable de l'enjeu peut le modifier.",
                    HttpStatus.FORBIDDEN);
        }
    }

    public static boolean estLui(String utilisateurId) {
        return utilisateurId != null && utilisateurId.equals(SecurityUtils.getCurrentUserId());
    }
}
