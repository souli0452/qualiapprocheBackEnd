package com.qualiapproche.evaluation.repository;

import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.entities.RapportGlobal;
import com.qualiapproche.evaluation.entities.Signature;
import com.qualiapproche.evaluation.enumeration.StatutAudit;
import com.qualiapproche.evaluation.enumeration.StatutRapportGlobal;
import com.qualiapproche.evaluation.enumeration.StatutSignature;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Le registre des rapports d'audit, poussé en base : la direction borne la sélection. */
public final class RapportGlobalSpecification {

    private RapportGlobalSpecification() {
    }

    /** Les rapports de la direction, à lire page par page. */
    public static Specification<RapportGlobal> de(UUID directionId) {
        return (racine, requete, cb) -> cb.equal(racine.get("directionId"), directionId);
    }

    /**
     * Les rapports dont au moins un audit se lit par cet utilisateur, pour qui la direction
     * entière ne s'ouvre pas (règle miroir de {@code VisibiliteDesAudits.voit} et
     * {@code voitLeRapport}, posée dans la requête pour que le total de la page reste juste).
     *
     * <p>Un audit se lit quand il touche un processus piloté par l'utilisateur, quand il en est
     * l'acteur (responsable, membre de l'équipe ou signataire), ou quand son rapport est diffusé —
     * y compris à l'ancienne, l'audit clos ou le circuit entièrement signé.</p>
     */
    public static Specification<RapportGlobal> avecAuditLisible(String utilisateurId, Set<UUID> processusPilotes) {
        return (racine, requete, cb) -> {
            Subquery<UUID> lisibles = requete.subquery(UUID.class);
            Root<Audit> audit = lisibles.from(Audit.class);
            List<Predicate> raisons = new ArrayList<>();
            if (!processusPilotes.isEmpty()) {
                raisons.add(audit.get("processusId").in(processusPilotes));
            }
            if (utilisateurId != null) {
                raisons.add(cb.equal(audit.join("responsableEquipe", JoinType.LEFT).get("utilisateurId"), utilisateurId));
                Subquery<UUID> equipe = lisibles.subquery(UUID.class);
                Root<Audit> avecEquipe = equipe.from(Audit.class);
                equipe.select(avecEquipe.get("id"))
                        .where(cb.equal(avecEquipe.join("membresEquipe").get("utilisateurId"), utilisateurId));
                raisons.add(audit.get("id").in(equipe));
                Subquery<UUID> aSigner = lisibles.subquery(UUID.class);
                Root<Signature> visa = aSigner.from(Signature.class);
                aSigner.select(visa.get("audit").get("id")).where(cb.equal(visa.get("signataireId"), utilisateurId),
                        cb.notEqual(visa.get("statut"), StatutSignature.REMPLACEE));
                raisons.add(audit.get("id").in(aSigner));
            }
            raisons.add(cb.equal(audit.get("rapportGlobal").get("statut"), StatutRapportGlobal.DIFFUSE));
            raisons.add(cb.equal(audit.get("statut"), StatutAudit.CLOTURE));
            Subquery<UUID> unVisa = lisibles.subquery(UUID.class);
            Root<Signature> actif = unVisa.from(Signature.class);
            unVisa.select(actif.get("audit").get("id"))
                    .where(cb.equal(actif.get("audit").get("id"), audit.get("id")),
                            cb.notEqual(actif.get("statut"), StatutSignature.REMPLACEE));
            Subquery<UUID> visaEnCours = lisibles.subquery(UUID.class);
            Root<Signature> attente = visaEnCours.from(Signature.class);
            visaEnCours.select(attente.get("audit").get("id"))
                    .where(cb.equal(attente.get("audit").get("id"), audit.get("id")),
                            cb.notEqual(attente.get("statut"), StatutSignature.REMPLACEE),
                            cb.notEqual(attente.get("statut"), StatutSignature.SIGNEE));
            raisons.add(cb.and(audit.get("id").in(unVisa), cb.not(audit.get("id").in(visaEnCours))));
            lisibles.select(audit.get("rapportGlobal").get("id")).where(cb.or(raisons.toArray(Predicate[]::new)));
            return racine.get("id").in(lisibles);
        };
    }
}
