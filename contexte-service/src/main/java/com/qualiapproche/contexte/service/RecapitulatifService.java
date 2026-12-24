package com.qualiapproche.contexte.service;

import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.contexte.entities.ActionEnjeu;
import com.qualiapproche.contexte.entities.ConfigurationEnjeux;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.PlanTraitement;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.repository.ActionEnjeuRepository;
import com.qualiapproche.contexte.repository.ConfigurationRepository;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.repository.PlanTraitementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Le récapitulatif du matin, pour les directions qui l'ont activé : à chacun ce qui l'attend, et au
 * responsable qualité ce qui est à valider. Il s'ajoute aux courriels de chaque événement.
 *
 * <p>Il ne cite que des références : un enjeu confidentiel n'y dit rien de son contenu (RG-ENJ-095).</p>
 */
@Service
@RequiredArgsConstructor
public class RecapitulatifService {

    static final String MODELE = "enjeuRecapitulatif";
    static final String TYPE = "RECAPITULATIF_ENJEUX";

    private static final int JOURS_A_VENIR = 7;
    private static final int REFERENCES_MAX = 10;

    private final ConfigurationRepository configurations;
    private final EnjeuRepository enjeux;
    private final ActionEnjeuRepository actions;
    private final PlanTraitementRepository plans;
    private final CourrielsDuContexte courriels;

    /** Les directions qui attendent leur récapitulatif du jour. */
    @Transactional(readOnly = true)
    public List<UUID> attendus(LocalDate jour) {
        return configurations.findAllByRecapitulatifQuotidienTrue().stream()
                .filter(c -> !jour.equals(c.getDernierRecapitulatif())).map(ConfigurationEnjeux::getDirectionId).toList();
    }

    /** Écrit à chacun, une fois par jour ; qui n'a rien à faire ne reçoit rien. */
    @Transactional
    public void envoyer(UUID directionId, LocalDate jour) {
        ConfigurationEnjeux reglages = configurations.findByDirectionId(directionId).orElse(null);
        if (reglages == null || !reglages.isRecapitulatifQuotidien() || jour.equals(reglages.getDernierRecapitulatif())) {
            return;
        }
        Map<String, Map<String, List<String>>> parPersonne = new LinkedHashMap<>();
        Map<String, List<String>> aLaQualite = new LinkedHashMap<>();
        Map<UUID, Enjeu> vivants = new LinkedHashMap<>();
        enjeux.findAllByDirectionIdAndArchiveFalseAndStatutNotOrderByReference(directionId, StatutEnjeu.REJETE)
                .forEach(e -> vivants.put(e.getId(), e));
        Set<UUID> evaluationsSoumises = plans.findAllByDirectionIdAndEvaluationSoumiseTrue(directionId).stream()
                .map(PlanTraitement::getEnjeuId).collect(Collectors.toSet());
        for (Enjeu e : vivants.values()) {
            switch (e.getStatut()) {
                case EN_EVALUATION -> noter(parPersonne, e.getResponsableId(), "aEvaluer", e.getReference());
                case A_VALIDER -> noter(aLaQualite, "aValider", e.getReference());
                case A_REEXAMINER -> {
                    if (e.isRevueSoumise()) {
                        noter(aLaQualite, "aValider", e.getReference());
                    } else {
                        noter(parPersonne, e.getResponsableId(), "aReexaminer", e.getReference());
                    }
                }
                case A_EVALUER_EFFICACITE -> {
                    if (evaluationsSoumises.contains(e.getId())) {
                        noter(aLaQualite, "aValider", e.getReference());
                    } else {
                        noter(parPersonne, e.getResponsableId(), "plansAEvaluer", e.getReference());
                    }
                }
                case PERTINENT, NON_PERTINENT -> {
                    if (e.getDateProchaineRevue() != null && !e.getDateProchaineRevue().isAfter(jour.plusDays(JOURS_A_VENIR))) {
                        noter(parPersonne, e.getResponsableId(), "revuesProches", e.getReference());
                    }
                }
                default -> { }
            }
        }
        for (ActionEnjeu a : actions.findAllByDirectionIdAndStatutIn(directionId, List.of(StatutAction.A_REALISER, StatutAction.A_REAFFECTER))) {
            String responsable = a.getResponsableId() == null ? null : a.getResponsableId().toString();
            Enjeu enjeu = vivants.get(a.getEnjeuId());
            if (a.getStatut() == StatutAction.A_REAFFECTER) {
                noter(parPersonne, enjeu == null ? null : enjeu.getResponsableId(), "actionsAReattribuer", a.getNumero());
            } else if (a.enRetard(jour)) {
                noter(parPersonne, responsable, "actionsEnRetard", a.getNumero());
            } else if (a.getDateEcheance() != null && !a.getDateEcheance().isAfter(jour.plusDays(JOURS_A_VENIR))) {
                noter(parPersonne, responsable, "actionsProches", a.getNumero());
            }
        }
        parPersonne.forEach((personne, rubriques) -> {
            Map<String, String> valeurs = valeurs(rubriques);
            valeurs.put("responsableId", personne);
            courriels.demander(MODELE, TYPE, directionId, "@RESPONSABLE", directionId, valeurs);
        });
        if (!aLaQualite.isEmpty()) {
            courriels.demander(MODELE, TYPE, directionId, "RESPONSABLE_QUALITE", directionId, valeurs(aLaQualite));
        }
        reglages.setDernierRecapitulatif(jour);
        configurations.save(reglages);
    }

    private static void noter(Map<String, Map<String, List<String>>> parPersonne, String personne, String rubrique, String reference) {
        if (personne != null) {
            noter(parPersonne.computeIfAbsent(personne, p -> new LinkedHashMap<>()), rubrique, reference);
        }
    }

    private static void noter(Map<String, List<String>> rubriques, String rubrique, String reference) {
        rubriques.computeIfAbsent(rubrique, r -> new ArrayList<>()).add(reference);
    }

    private static Map<String, String> valeurs(Map<String, List<String>> rubriques) {
        Map<String, String> valeurs = new LinkedHashMap<>();
        rubriques.forEach((rubrique, references) -> {
            int reste = references.size() - REFERENCES_MAX;
            valeurs.put(rubrique, references.stream().limit(REFERENCES_MAX).collect(Collectors.joining(", "))
                    + (reste > 0 ? " et " + reste + (reste > 1 ? " autres" : " autre") : ""));
        });
        return valeurs;
    }
}
