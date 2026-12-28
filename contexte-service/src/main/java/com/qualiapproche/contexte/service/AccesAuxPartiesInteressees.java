package com.qualiapproche.contexte.service;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.entities.PartieInteressee;
import com.qualiapproche.contexte.enumeration.StatutPI;
import com.qualiapproche.contexte.repository.PartieInteresseeRepository;
import com.qualiapproche.contexte.utils.PermissionsPartiesInteressees;
import com.qualiapproche.contexte.utils.Saisie;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** Qui voit quelle partie intéressée, et qui peut y toucher. */
@Component
public class AccesAuxPartiesInteressees extends AccesAuxFiches<PartieInteressee> {

    private final PartieInteresseeRepository depot;

    public AccesAuxPartiesInteressees(PartieInteresseeRepository depot, PermissionChecker perm) {
        super(perm, PermissionsPartiesInteressees.CONFIDENTIEL, PermissionsPartiesInteressees.GESTION);
        this.depot = depot;
    }

    @Override
    protected boolean confidentielle(PartieInteressee pi) {
        return pi.isConfidentiel();
    }

    @Override
    protected String responsable(PartieInteressee pi) {
        return pi.getResponsableId() == null ? null : pi.getResponsableId().toString();
    }

    /**
     * La fiche demandée, si elle est de la direction de l'appelant et qu'il peut la voir. Sinon 404, et
     * non 403 : un refus dirait qu'elle existe.
     */
    @Transactional(readOnly = true)
    public PartieInteressee exiger(UUID id) {
        UUID direction = DirectionCourante.exiger();
        return depot.findById(id).filter(pi -> direction.equals(pi.getDirectionId())).filter(this::visible)
                .orElseThrow(() -> Saisie.introuvable("Partie intéressée introuvable"));
    }

    /** Ce qui se rattache à une fiche — exigence, revue, conflit — la nomme : il se montre à qui la voit. */
    boolean voit(UUID ficheId) {
        return depot.findById(ficheId).filter(this::visible).isPresent();
    }

    /** L'objet du journal pour ce qui se rattache à une fiche : son historique dit tout ce qui lui est arrivé. */
    Journal.Objet objetDe(UUID ficheId) {
        return PartieInteresseeService.objet(depot.findById(ficheId)
                .orElseThrow(() -> Saisie.introuvable("Partie intéressée introuvable")));
    }

    /** {@link #voit(UUID)}, posé dans la requête d'une liste. */
    <E extends AuditEntity> Specification<E> desFichesVisibles() {
        Specification<PartieInteressee> visibles = visibles();
        if (visibles == null) {
            return null;
        }
        return (element, requete, cb) -> {
            Subquery<UUID> montrables = requete.subquery(UUID.class);
            Root<PartieInteressee> pi = montrables.from(PartieInteressee.class);
            montrables.select(pi.get("id")).where(visibles.toPredicate(pi, null, cb));
            return element.get("partieInteresseeId").in(montrables);
        };
    }

    /** Le brouillon est à son créateur, la fiche en analyse ou à réexaminer à son responsable ; ensuite, à la gestion. */
    public boolean modifiable(PartieInteressee pi) {
        return pi.peutEtreModifiee() && switch (pi.getStatut()) {
            case BROUILLON -> gere() || estLui(pi.getCreatedById());
            case EN_ANALYSE, A_REEXAMINER -> conduit(pi);
            default -> gere();
        };
    }

    void exigerModifiable(PartieInteressee pi) {
        if (!pi.peutEtreModifiee()) {
            throw new BusinessException("La partie intéressée ne peut plus être modifiée dans son statut actuel",
                    HttpStatus.UNPROCESSABLE_ENTITY);
        }
        if (!modifiable(pi)) {
            throw new BusinessException(switch (pi.getStatut()) {
                case BROUILLON -> "Seul son créateur peut modifier ou soumettre ce brouillon.";
                case EN_ANALYSE, A_REEXAMINER -> "Seul le responsable de cette partie intéressée peut la modifier.";
                default -> "Une fois analysée, cette partie intéressée ne se modifie que par la gestion du registre.";
            }, HttpStatus.FORBIDDEN);
        }
    }

    void exigerEvaluable(PartieInteressee pi) {
        if (pi.getStatut() != StatutPI.EN_ANALYSE || pi.isArchive()) {
            throw new BusinessException("L'évaluation n'est possible que sur une fiche en cours d'analyse",
                    HttpStatus.UNPROCESSABLE_ENTITY);
        }
        if (!conduit(pi)) {
            throw new BusinessException("Seul le responsable de cette partie intéressée en évalue la pertinence.",
                    HttpStatus.FORBIDDEN);
        }
    }
}
