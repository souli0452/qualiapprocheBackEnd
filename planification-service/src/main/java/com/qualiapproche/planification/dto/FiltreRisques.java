package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.entities.ReglagesRisques;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.NiveauCriticite;
import com.qualiapproche.planification.enumeration.StatutRisque;
import com.qualiapproche.planification.enumeration.TypeCotation;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Set;
import java.util.UUID;

/**
 * Les filtres communs au registre, à la cartographie, au tableau de bord et aux rapports : les
 * mêmes filtres donnent les mêmes risques partout (UC-22, critère « les compteurs correspondent
 * au registre »).
 *
 * @param vue la cotation sur laquelle portent niveau, case et appétence : la courante par défaut
 */
@Schema(description = "Filtres du registre des risques.")
public record FiltreRisques(
        UUID processusId,
        StatutRisque statut,
        boolean archives,
        @Schema(description = "Catégorie paramétrée : ses sous-catégories sont retenues avec elle.")
        UUID categorieId,
        NiveauCriticite niveau,
        TypeCotation vue,
        Integer probabilite,
        Integer gravite,
        Boolean horsAppetence,
        @Schema(description = "Vrai : seulement les risques ni clos ni rejetés.")
        boolean enCours,
        @Schema(description = "Seulement les risques rattachés à ce périmètre d'analyse.")
        UUID perimetreId) {

    /** Sans filtre : tout le registre hors archives. */
    public static FiltreRisques aucun() {
        return new FiltreRisques(null, null, false, null, null, null, null, null, null, false, null);
    }

    public static FiltreRisques duProcessus(UUID processusId, StatutRisque statut, boolean archives) {
        return new FiltreRisques(processusId, statut, archives, null, null, null, null, null, null, false, null);
    }

    /** Les mêmes filtres, limités aux risques en cours. */
    public FiltreRisques enCoursSeulement() {
        return new FiltreRisques(processusId, statut, archives, categorieId, niveau, vue, probabilite, gravite,
                horsAppetence, true, perimetreId);
    }

    /** La cotation que ces filtres regardent : la courante (actuelle, sinon brute), la brute ou la cible. */
    public CoteDuRisque cote(Risque r) {
        if (vue == null || vue == TypeCotation.ACTUELLE) {
            return r.coteCourante();
        }
        return r.cote(vue);
    }

    /** Le risque passe-t-il ces filtres ? La catégorie seule, sans ses sous-catégories. */
    public boolean retient(Risque r, ReglagesRisques reglages) {
        return retient(r, reglages, categorieId == null ? null : Set.of(categorieId));
    }

    /**
     * Le risque passe-t-il ces filtres ?
     *
     * @param categories la catégorie filtrée et ses sous-catégories ; nul sans filtre de catégorie
     */
    public boolean retient(Risque r, ReglagesRisques reglages, Set<UUID> categories) {
        if (processusId != null && !processusId.equals(r.getProcessusId())
                || statut != null && statut != r.getStatut()
                || !archives && r.isArchive()
                || enCours && r.getStatut().termine()
                || perimetreId != null && (r.getPerimetre() == null || !perimetreId.equals(r.getPerimetre().getId()))
                || categories != null && (r.getCategorieId() == null || !categories.contains(r.getCategorieId()))) {
            return false;
        }
        if (niveau == null && probabilite == null && gravite == null && horsAppetence == null) {
            return true;
        }
        CoteDuRisque cote = cote(r);
        Evaluation evaluation = reglages.evaluer(cote);
        if (evaluation == null) {
            return false;
        }
        return (niveau == null || niveau == evaluation.niveau())
                && (probabilite == null || probabilite.equals(cote.probabilite()))
                && (gravite == null || gravite.equals(cote.gravite()))
                && (horsAppetence == null || horsAppetence == evaluation.horsAppetence());
    }

    /**
     * Les filtres en clair, pour l'en-tête d'un rapport.
     *
     * @param categorie le chemin de la catégorie filtrée, que le filtre ne connaît que par son identifiant
     */
    public String enClair(String categorie) {
        StringBuilder texte = new StringBuilder();
        ajouter(texte, "Statut", statut == null ? null : statut.libelle());
        ajouter(texte, "Catégorie", categorie == null && categorieId != null ? categorieId.toString() : categorie);
        ajouter(texte, "Cotation", vue == null ? "courante" : vue.libelle().toLowerCase());
        ajouter(texte, "Niveau", niveau == null ? null : niveau.libelle());
        ajouter(texte, "Probabilité", probabilite == null ? null : probabilite.toString());
        ajouter(texte, "Gravité", gravite == null ? null : gravite.toString());
        ajouter(texte, "Appétence", horsAppetence == null ? null : horsAppetence ? "hors appétence" : "dans l'appétence");
        ajouter(texte, "Périmètre", perimetreId == null ? null : perimetreId.toString());
        ajouter(texte, "État", enCours ? "risques en cours" : archives ? "archives comprises" : null);
        return texte.toString();
    }

    private static void ajouter(StringBuilder texte, String nom, String valeur) {
        if (valeur != null && !valeur.isBlank()) {
            texte.append(texte.isEmpty() ? "" : " · ").append(nom).append(" : ").append(valeur);
        }
    }
}
