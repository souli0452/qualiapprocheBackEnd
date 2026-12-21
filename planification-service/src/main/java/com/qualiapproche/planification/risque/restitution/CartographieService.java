package com.qualiapproche.planification.risque.restitution;

import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.planification.risque.CoteDuRisque;
import com.qualiapproche.planification.risque.FiltreRisques;
import com.qualiapproche.planification.risque.NiveauCriticite;
import com.qualiapproche.planification.risque.Risque;
import com.qualiapproche.planification.risque.RisqueService;
import com.qualiapproche.planification.risque.TypeCotation;
import com.qualiapproche.planification.risque.ValeurDto;
import com.qualiapproche.planification.risque.categorie.CategorieService;
import com.qualiapproche.planification.risque.reglages.AxeEchelle;
import com.qualiapproche.planification.risque.reglages.Evaluation;
import com.qualiapproche.planification.risque.reglages.ReglagesRisques;
import com.qualiapproche.planification.risque.reglages.ReglagesRisquesService;
import com.qualiapproche.planification.risque.restitution.CartographieDto.CaseDto;
import com.qualiapproche.planification.risque.restitution.CartographieDto.ProcessusDto;
import com.qualiapproche.planification.risque.restitution.CartographieDto.RisqueDeLaCaseDto;
import com.qualiapproche.planification.risque.restitution.CartographieDto.ValeurAxeDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * La cartographie : les risques retenus par les filtres du registre, placés selon la cotation
 * choisie. Les risques clos et rejetés n'y figurent pas : une cartographie montre l'exposition.
 */
@Service
@RequiredArgsConstructor
public class CartographieService {

    private final RisqueService risques;
    private final ReglagesRisquesService reglages;
    private final CategorieService categories;

    @Transactional(readOnly = true)
    public CartographieDto cartographie(FiltreRisques filtre) {
        FiltreRisques f = (filtre == null ? FiltreRisques.aucun() : filtre).enCoursSeulement();
        ReglagesRisques seuils = reglages.deLaDirection(DirectionCourante.exiger());
        return composer(risques.selection(f), f, seuils, f.enClair(categories.chemin(f.categorieId())));
    }

    /** La cartographie de ces risques, déjà filtrés ; les filtres en clair pour l'en-tête. */
    static CartographieDto composer(List<Risque> retenus, FiltreRisques f, ReglagesRisques seuils, String filtres) {
        Map<String, List<Risque>> parCase = new LinkedHashMap<>();
        Map<UUID, ProcessusCompte> parProcessus = new LinkedHashMap<>();
        int places = 0;
        int nonCotes = 0;
        for (Risque r : retenus) {
            CoteDuRisque cote = f.cote(r);
            Evaluation evaluation = seuils.evaluer(cote);
            if (evaluation == null || cote.probabilite() == null || cote.gravite() == null) {
                nonCotes++;
                continue;
            }
            places++;
            parCase.computeIfAbsent(cote.probabilite() + "x" + cote.gravite(), k -> new ArrayList<>()).add(r);
            parProcessus.computeIfAbsent(r.getProcessusId(), k -> new ProcessusCompte(r.getProcessusLibelle()))
                    .compter(evaluation.niveau());
        }
        List<CaseDto> cases = new ArrayList<>();
        for (int g = seuils.getEchelleGravite(); g >= 1; g--) {
            for (int p = 1; p <= seuils.getEchelleProbabilite(); p++) {
                List<Risque> dans = parCase.getOrDefault(p + "x" + g, List.of());
                cases.add(new CaseDto(p, g, ValeurDto.de(seuils.evaluer(p, g, null).niveau()), dans.size(),
                        dans.stream().map(r -> new RisqueDeLaCaseDto(r.getId(), r.getReference(), r.getIntitule())).toList()));
            }
        }
        List<ProcessusDto> processus = parProcessus.entrySet().stream()
                .map(e -> new ProcessusDto(e.getKey(), e.getValue().libelle, e.getValue().niveaux(), e.getValue().total))
                .sorted(Comparator.comparing(ProcessusDto::total).reversed()
                        .thenComparing(p -> p.processusLibelle() == null ? "" : p.processusLibelle()))
                .toList();
        TypeCotation vue = f.vue() == null ? TypeCotation.ACTUELLE : f.vue();
        return new CartographieDto(
                vue == TypeCotation.ACTUELLE ? new ValeurDto("ACTUELLE", "Courante (actuelle, sinon brute)") : ValeurDto.de(vue),
                filtres, seuils.getEchelleProbabilite(), seuils.getEchelleGravite(),
                axe(seuils, AxeEchelle.PROBABILITE), axe(seuils, AxeEchelle.GRAVITE), cases, processus, places, nonCotes);
    }

    private static List<ValeurAxeDto> axe(ReglagesRisques seuils, AxeEchelle axe) {
        List<ValeurAxeDto> valeurs = new ArrayList<>();
        for (int rang = 1; rang <= seuils.echelle(axe); rang++) {
            valeurs.add(new ValeurAxeDto(rang, seuils.libelle(axe, rang)));
        }
        return valeurs;
    }

    private static final class ProcessusCompte {
        private final String libelle;
        private final Map<NiveauCriticite, Integer> parNiveau = new LinkedHashMap<>();
        private int total;

        private ProcessusCompte(String libelle) {
            this.libelle = libelle;
        }

        private void compter(NiveauCriticite niveau) {
            parNiveau.merge(niveau, 1, Integer::sum);
            total++;
        }

        private Map<String, Integer> niveaux() {
            Map<String, Integer> niveaux = new LinkedHashMap<>();
            for (NiveauCriticite n : NiveauCriticite.values()) {
                niveaux.put(n.name(), parNiveau.getOrDefault(n, 0));
            }
            return niveaux;
        }
    }
}
