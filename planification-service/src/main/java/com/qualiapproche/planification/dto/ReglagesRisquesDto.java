package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.entities.ReglagesRisques;
import com.qualiapproche.planification.enumeration.Acceptabilite;
import com.qualiapproche.planification.enumeration.AxeEchelle;
import com.qualiapproche.planification.enumeration.Fonctionnalite;
import com.qualiapproche.planification.enumeration.MethodeAnalyse;
import com.qualiapproche.planification.enumeration.NiveauCriticite;
import com.qualiapproche.planification.enumeration.RegleCalcul;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Le paramétrage du module (UC-01 à UC-04), lu et saisi tel quel.
 *
 * <p>En saisie, une liste laissée vide garde ce qui est en place, à deux exceptions : les libellés
 * d'une échelle dont la taille change sont livrés par défaut, et la matrice personnalisée part des
 * seuils. En lecture, la matrice donne le niveau de chaque case selon la règle choisie.</p>
 */
@Schema(description = "Paramétrage du module Risques de la direction : maturité, échelles, règle de calcul, seuils, délais.")
public record ReglagesRisquesDto(
        @Schema(description = "Niveau de maturité, de 1 à 5.", example = "3")
        int niveauMaturite,
        @Schema(description = "Niveaux de la probabilité : 3, 4, 5, 6 ou 10.", example = "5")
        int echelleProbabilite,
        @Schema(description = "Niveaux de la gravité : 3, 4, 5, 6 ou 10.", example = "5")
        int echelleGravite,
        @Schema(description = "PRODUIT, PRODUIT_MAITRISE, SOMME ou MATRICE_PERSONNALISEE.")
        RegleCalcul regleCalcul,
        @Schema(description = "Score à partir duquel le risque est Modéré.", example = "5")
        int seuilModere,
        @Schema(description = "Score à partir duquel le risque est Élevé.", example = "10")
        int seuilEleve,
        @Schema(description = "Score à partir duquel le risque est Critique.", example = "15")
        int seuilCritique,
        @Schema(description = "Score le plus haut accepté ; au-delà, hors appétence.", example = "9")
        int seuilAppetence,
        @Schema(description = "Avec la matrice personnalisée : le niveau le plus haut accepté.")
        NiveauCriticite niveauAppetence,
        @Schema(description = "Arbitrage de la direction pour un risque hors appétence.")
        boolean arbitrageDirection,
        int delaiTraitementCritiqueJours,
        int delaiTraitementEleveJours,
        int delaiTraitementModereJours,
        int revueCritiqueMois,
        int revueEleveMois,
        int revueModereMois,
        int revueFaibleMois,
        @Schema(description = "Libellés et définitions de chaque niveau des deux axes.")
        List<NiveauEchelleDto> niveauxEchelle,
        @Schema(description = "Niveaux de maîtrise et leur coefficient, de 0 à 1.")
        List<NiveauMaitriseDto> niveauxMaitrise,
        @Schema(description = "Le niveau de chaque case ; saisi seulement avec la matrice personnalisée.")
        List<CelluleDto> matrice,
        @Schema(description = "Acceptabilité, décision attendue et décideur de chaque niveau.")
        List<RegleDeNiveauDto> reglesDeNiveau,
        @Schema(description = "Les fonctionnalités et leur interrupteur.")
        List<InterrupteurDto> fonctionnalites,
        @Schema(description = "Les méthodes d'analyse et leur interrupteur.")
        List<InterrupteurDto> methodes,
        @Schema(description = "Version du paramétrage, gardée par chaque cotation.", accessMode = Schema.AccessMode.READ_ONLY)
        Long version) {

    public record NiveauEchelleDto(AxeEchelle axe, int rang, String libelle, String description) {
    }

    public record NiveauMaitriseDto(int rang, String libelle, double coefficient) {
    }

    public record CelluleDto(int probabilite, int gravite, NiveauCriticite niveau) {
    }

    public record RegleDeNiveauDto(NiveauCriticite niveau, Acceptabilite acceptabilite, String decisionAttendue,
                                   String decideur) {
    }

    /** Une fonctionnalité ou une méthode : son niveau de maturité, son verrou et son état. */
    public record InterrupteurDto(String code, String libelle, int niveauMin, boolean verrouillee, boolean active) {
    }

    public static ReglagesRisquesDto de(ReglagesRisques r) {
        List<CelluleDto> matrice = new ArrayList<>();
        for (int p = 1; p <= r.getEchelleProbabilite(); p++) {
            for (int g = 1; g <= r.getEchelleGravite(); g++) {
                matrice.add(new CelluleDto(p, g, r.evaluer(p, g, null).niveau()));
            }
        }
        return new ReglagesRisquesDto(r.getNiveauMaturite(), r.getEchelleProbabilite(), r.getEchelleGravite(),
                r.getRegleCalcul(), r.getSeuilModere(), r.getSeuilEleve(), r.getSeuilCritique(), r.getSeuilAppetence(),
                r.getNiveauAppetence(), r.isArbitrageDirection(), r.getDelaiTraitementCritiqueJours(),
                r.getDelaiTraitementEleveJours(), r.getDelaiTraitementModereJours(), r.getRevueCritiqueMois(),
                r.getRevueEleveMois(), r.getRevueModereMois(), r.getRevueFaibleMois(),
                r.getNiveauxEchelle().stream()
                        .sorted((a, b) -> a.getAxe() != b.getAxe() ? a.getAxe().compareTo(b.getAxe())
                                : Integer.compare(a.getRang(), b.getRang()))
                        .map(n -> new NiveauEchelleDto(n.getAxe(), n.getRang(), n.getLibelle(), n.getDescription()))
                        .toList(),
                r.getNiveauxMaitrise().stream().sorted((a, b) -> Integer.compare(a.getRang(), b.getRang()))
                        .map(n -> new NiveauMaitriseDto(n.getRang(), n.getLibelle(), n.getCoefficient())).toList(),
                matrice,
                Arrays.stream(NiveauCriticite.values()).map(r::regleDe)
                        .map(n -> new RegleDeNiveauDto(n.getNiveau(), n.getAcceptabilite(), n.getDecisionAttendue(),
                                n.getDecideur()))
                        .toList(),
                Arrays.stream(Fonctionnalite.values())
                        .map(f -> new InterrupteurDto(f.name(), f.libelle(), f.niveauMin(), f.verrouillee(), r.active(f)))
                        .toList(),
                Arrays.stream(MethodeAnalyse.values())
                        .map(m -> new InterrupteurDto(m.name(), m.libelle(), m.niveauMin(), m.verrouillee(), r.active(m)))
                        .toList(),
                r.getVersion());
    }
}
