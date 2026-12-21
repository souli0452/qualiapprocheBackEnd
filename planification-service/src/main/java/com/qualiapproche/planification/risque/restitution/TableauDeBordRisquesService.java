package com.qualiapproche.planification.risque.restitution;

import com.qualiapproche.common.enumeration.StatutRemontee;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.planification.opportunite.Opportunite;
import com.qualiapproche.planification.opportunite.OpportuniteRepository;
import com.qualiapproche.planification.opportunite.StatutOpportunite;
import com.qualiapproche.planification.remontee.PropositionRemonteeRepository;
import com.qualiapproche.planification.risque.FiltreRisques;
import com.qualiapproche.planification.risque.NiveauCriticite;
import com.qualiapproche.planification.risque.OptionTraitement;
import com.qualiapproche.planification.risque.Risque;
import com.qualiapproche.planification.risque.RisqueService;
import com.qualiapproche.planification.risque.StatutRisque;
import com.qualiapproche.planification.risque.TypeCotation;
import com.qualiapproche.planification.risque.categorie.CategorieService;
import com.qualiapproche.planification.risque.reglages.Evaluation;
import com.qualiapproche.planification.risque.reglages.ReglagesRisques;
import com.qualiapproche.planification.risque.reglages.ReglagesRisquesService;
import com.qualiapproche.planification.surveillance.AlerteSurveillance;
import com.qualiapproche.planification.surveillance.AlerteSurveillanceRepository;
import com.qualiapproche.planification.surveillance.StatutAlerte;
import com.qualiapproche.planification.surveillance.TypeElementRO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Le tableau de bord du module (UC-22) : compté sur les mêmes fiches que le registre, avec les
 * mêmes filtres. Les opportunités et les alertes suivent le filtre de processus ; les remontées,
 * qui n'ont pas encore de processus, se comptent pour toute la direction.
 */
@Service
@RequiredArgsConstructor
public class TableauDeBordRisquesService {

    static final String NON_COTE = "NON_COTE";
    static final String SANS_CATEGORIE = "Sans catégorie";
    private static final int REVUE_PROCHE_JOURS = 30;
    private static final int PRIORITAIRES = 10;
    private static final String FAIT_ARBITRAGE = "RISQUE_VERS_ARBITRAGE";

    private final RisqueService risques;
    private final ReglagesRisquesService reglages;
    private final OpportuniteRepository opportunites;
    private final PropositionRemonteeRepository remontees;
    private final AlerteSurveillanceRepository alertes;
    private final CategorieService categories;

    @Transactional(readOnly = true)
    public TableauDeBordRisquesDto tableauDeBord(FiltreRisques filtre) {
        UUID directionId = DirectionCourante.exiger();
        FiltreRisques f = (filtre == null ? FiltreRisques.aucun() : filtre).enCoursSeulement();
        ReglagesRisques seuils = reglages.deLaDirection(directionId);
        List<Risque> enCours = risques.selection(f);
        LocalDate aujourdHui = LocalDate.now();
        String filtres = f.enClair(categories.chemin(f.categorieId()));
        Map<UUID, String> racines = categories.racines(directionId);
        Map<String, Integer> parCategorie = new LinkedHashMap<>();

        Map<String, Integer> parNiveau = new LinkedHashMap<>();
        for (NiveauCriticite n : NiveauCriticite.values()) {
            parNiveau.put(n.name(), 0);
        }
        parNiveau.put(NON_COTE, 0);
        Map<String, Integer> parStatut = new LinkedHashMap<>();
        for (StatutRisque s : StatutRisque.values()) {
            if (!s.termine()) {
                parStatut.put(s.name(), 0);
            }
        }
        int horsAppetence = 0;
        int aArbitrer = 0;
        int enRetard = 0;
        int revuesEchues = 0;
        int revuesProches = 0;
        int elevesSansAction = 0;
        int actionsTotal = 0;
        int actionsSoldees = 0;
        int ciblesAtteintes = 0;
        int avecCible = 0;
        for (Risque r : enCours) {
            Evaluation courante = seuils.evaluer(r.coteCourante());
            parNiveau.merge(courante == null ? NON_COTE : courante.niveau().name(), 1, Integer::sum);
            parStatut.merge(r.getStatut().name(), 1, Integer::sum);
            parCategorie.merge(r.getCategorieId() == null ? SANS_CATEGORIE
                    : racines.getOrDefault(r.getCategorieId(), r.getCategorie()), 1, Integer::sum);
            if (courante != null && courante.horsAppetence()) {
                horsAppetence++;
            }
            if (r.getStatut() == StatutRisque.A_VALIDER && r.getFaits() != null && r.getFaits().contains(FAIT_ARBITRAGE)) {
                aArbitrer++;
            }
            if (RisqueService.traitementEnRetard(r)) {
                enRetard++;
            }
            if (r.getStatut() == StatutRisque.SOUS_SURVEILLANCE && r.getDateProchaineRevue() != null) {
                if (!r.getDateProchaineRevue().isAfter(aujourdHui)) {
                    revuesEchues++;
                } else if (!r.getDateProchaineRevue().isAfter(aujourdHui.plusDays(REVUE_PROCHE_JOURS))) {
                    revuesProches++;
                }
            }
            if (courante != null && courante.niveau().ordinal() >= NiveauCriticite.ELEVE.ordinal()
                    && r.getOptionTraitement() != OptionTraitement.ACCEPTER && r.getPlansTotal() == 0
                    && r.getStatut() != StatutRisque.SOUS_SURVEILLANCE) {
                elevesSansAction++;
            }
            actionsTotal += r.getPlansTotal();
            actionsSoldees += Math.min(r.getPlansSoldes(), r.getPlansTotal());
            Evaluation actuelle = seuils.evaluer(r.cote(TypeCotation.ACTUELLE));
            Evaluation cible = seuils.evaluer(r.cote(TypeCotation.CIBLE));
            if (cible != null) {
                avecCible++;
                if (actuelle != null && actuelle.auPlus(cible)) {
                    ciblesAtteintes++;
                }
            }
        }

        List<Risque> prioritaires = enCours.stream()
                .filter(r -> seuils.evaluer(r.coteCourante()) != null)
                .sorted(Comparator.comparing((Risque r) -> seuils.evaluer(r.coteCourante()).niveau()).reversed()
                        .thenComparing(Comparator.comparingInt((Risque r) -> seuils.evaluer(r.coteCourante()).score()).reversed()))
                .limit(PRIORITAIRES).toList();

        Set<UUID> idsRetenus = enCours.stream().map(Risque::getId).collect(Collectors.toSet());
        int alertesOuvertes = (int) alertes.findAllByDirectionIdAndStatutOrderByCreatedAtDesc(directionId, StatutAlerte.OUVERTE)
                .stream().filter(a -> f.processusId() == null && f.categorieId() == null || concerne(a, idsRetenus)).count();

        return new TableauDeBordRisquesDto(filtres, enCours.size(), parNiveau, parStatut, parCategorie, horsAppetence, aArbitrer,
                enRetard, revuesEchues, revuesProches, elevesSansAction, actionsTotal, actionsSoldees,
                actionsTotal == 0 ? null : (int) Math.round(actionsSoldees * 100.0 / actionsTotal),
                ciblesAtteintes, avecCible, opportunitesParStatut(directionId, f.processusId()),
                remontees.findAllByDirectionIdAndStatutOrderByRecueLeDesc(directionId, StatutRemontee.A_QUALIFIER).size(),
                alertesOuvertes,
                prioritaires.stream().map(r -> RisqueService.resume(r, seuils)).toList(),
                CartographieService.composer(enCours, f, seuils, filtres));
    }

    private Map<String, Integer> opportunitesParStatut(UUID directionId, UUID processusId) {
        List<Opportunite> liste = processusId == null
                ? opportunites.findAllByDirectionIdOrderByReferenceDesc(directionId)
                : opportunites.findAllByDirectionIdAndProcessusIdOrderByReferenceDesc(directionId, processusId);
        Map<String, Integer> parStatut = new LinkedHashMap<>();
        for (StatutOpportunite s : StatutOpportunite.values()) {
            parStatut.put(s.name(), 0);
        }
        liste.forEach(o -> parStatut.merge(o.getStatut().name(), 1, Integer::sum));
        return parStatut;
    }

    /** Une alerte sur un risque retenu par les filtres. */
    private static boolean concerne(AlerteSurveillance alerte, Set<UUID> risquesRetenus) {
        return alerte.getElementType() == TypeElementRO.RISQUE && risquesRetenus.contains(alerte.getElementId());
    }
}
