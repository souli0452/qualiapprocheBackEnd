package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.evaluation.dto.SignatureDto;
import com.qualiapproche.evaluation.entities.ActivitePlan;
import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.entities.Auditeur;
import com.qualiapproche.evaluation.enumeration.RoleVisa;
import com.qualiapproche.evaluation.repository.PlanAuditRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Les rôles qu'une même personne ne devrait pas tenir sur un même audit.
 *
 * <p>Un même compte a été responsable d'équipe, auditeur, audité et signataire sans aucune alerte
 * (rapport d'observations, point 15). S'auditer soi-même est refusé ; les autres cumuls sont
 * seulement signalés, car une petite structure ne peut pas toujours les éviter.</p>
 */
@Service
@RequiredArgsConstructor
public class CumulsDeRoles {

    private final PlanAuditRepository plans;
    private final AnnoncesDeLAudit annonces;

    /**
     * Refuse un plan où quelqu'un audite et est audité.
     *
     * <p>Les comptes font foi quand le plan les porte. À défaut, les noms se comparent, sans tenir
     * compte des accents, de la casse ni des espaces : deux homonymes ne se distinguent alors pas.</p>
     */
    static void refuserDansLePlan(Audit audit, List<ActivitePlan> activites) {
        Set<String> auditeurs = new HashSet<>(equipe(audit));
        activites.forEach(a -> auditeurs.addAll(ids(a.getAuditeurIds())));
        for (ActivitePlan auditee : activites) {
            if (ids(auditee.getPersonnesAuditeesIds()).stream().anyMatch(auditeurs::contains)) {
                throw refus(auditee.getPersonnesAuditees());
            }
            boolean auditesConnus = identifies(auditee.getPersonnesAuditeesIds(), auditee.getPersonnesAuditees());
            Set<String> nomsDAuditeurs = activites.stream()
                    .filter(a -> !auditesConnus || !identifies(a.getAuditeurIds(), a.getAuditeur()))
                    .flatMap(a -> noms(a.getAuditeur())).map(CumulsDeRoles::cle).collect(Collectors.toSet());
            noms(auditee.getPersonnesAuditees()).filter(n -> nomsDAuditeurs.contains(cle(n))).findFirst()
                    .ifPresent(n -> {
                        throw refus(n);
                    });
        }
    }

    private static BusinessException refus(String qui) {
        return new BusinessException("« " + qui + " » : une même personne figure dans ce plan comme auditeur et comme"
                + " personne auditée. Nul ne s'audite soi-même.", HttpStatus.CONFLICT);
    }

    /** Pose sur chaque signataire l'avertissement que son cumul appelle, s'il y en a un. */
    public void signaler(Audit audit, List<SignatureDto> visas) {
        Set<String> equipe = equipe(audit);
        Set<String> audites = new HashSet<>(annonces.idsDesPilotes(audit));
        plans.findByAuditId(audit.getId()).ifPresent(p ->
                p.getActivites().forEach(a -> audites.addAll(ids(a.getPersonnesAuditeesIds()))));
        for (SignatureDto visa : visas) {
            if (audites.contains(visa.getSignataireId())) {
                visa.setAvertissement("Ce signataire est aussi audité, ou pilote du processus audité :"
                        + " il se prononce sur un rapport qui le concerne.");
            } else if (visa.getRole() != RoleVisa.REDIGE && equipe.contains(visa.getSignataireId())) {
                visa.setAvertissement("Ce signataire fait partie de l'équipe d'audit :"
                        + " il vérifie ou approuve son propre travail.");
            }
        }
    }

    private static Set<String> equipe(Audit audit) {
        return Stream.concat(Stream.ofNullable(audit.getResponsableEquipe()), audit.getMembresEquipe().stream())
                .map(Auditeur::getUtilisateurId).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    /** Chaque personne nommée a-t-elle son compte ? */
    private static boolean identifies(List<String> ids, String saisie) {
        return !ids(ids).isEmpty() && ids(ids).size() >= noms(saisie).count();
    }

    private static List<String> ids(List<String> ids) {
        return ids == null ? List.of() : ids;
    }

    private static Stream<String> noms(String saisie) {
        return saisie == null ? Stream.empty()
                : Arrays.stream(saisie.split("[,;\\n]")).map(String::strip).filter(n -> !n.isEmpty());
    }

    private static String cle(String nom) {
        return Normalizer.normalize(nom, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
