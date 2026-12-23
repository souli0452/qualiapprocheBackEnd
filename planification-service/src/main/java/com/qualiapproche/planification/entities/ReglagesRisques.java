package com.qualiapproche.planification.entities;

import com.qualiapproche.common.base.AuditEntity;
import com.qualiapproche.planification.dto.Evaluation;
import com.qualiapproche.planification.enumeration.AxeEchelle;
import com.qualiapproche.planification.enumeration.Fonctionnalite;
import com.qualiapproche.planification.enumeration.MethodeAnalyse;
import com.qualiapproche.planification.enumeration.NiveauCriticite;
import com.qualiapproche.planification.enumeration.RegleCalcul;
import com.qualiapproche.planification.service.ParametrageParDefaut;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.MapKeyEnumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Les réglages du module Risques d'une direction : maturité, échelles et règle de calcul, seuils,
 * appétence, délais et fonctionnalités. Un seul enregistrement par direction (réponse C14),
 * versionné : chaque cotation garde la version qui l'a classée (UC-01).
 *
 * <p>Le score suit la {@link #regleCalcul} : P × G, P × G × (1 − maîtrise) ou P + G. Son niveau
 * se lit sur les seuils : Faible en dessous de {@link #seuilModere}, Modéré jusqu'à
 * {@link #seuilEleve} exclu, Élevé jusqu'à {@link #seuilCritique} exclu, Critique au-delà ; le
 * risque est hors appétence quand son score dépasse {@link #seuilAppetence} (réponse n° 6). Avec
 * la matrice personnalisée, le niveau est celui de la case, et le risque est hors appétence au-delà
 * de {@link #niveauAppetence}.</p>
 */
@Getter
@Setter
@Entity
@SuperBuilder
@NoArgsConstructor
@Table(name = "reglages_risques")
public class ReglagesRisques extends AuditEntity {

    /** Valeurs livrées : une matrice 5 × 5, où Élevé et Critique dépassent l'appétence. */
    public static final int ECHELLE_PAR_DEFAUT = 5;
    public static final int MATURITE_PAR_DEFAUT = 3;
    /** Les tailles d'échelle proposées (US-02). */
    public static final Set<Integer> ECHELLES = Set.of(3, 4, 5, 6, 10);
    public static final int MODERE_PAR_DEFAUT = 5;
    public static final int ELEVE_PAR_DEFAUT = 10;
    public static final int CRITIQUE_PAR_DEFAUT = 15;
    public static final int APPETENCE_PAR_DEFAUT = 9;

    /** Niveau de maturité de la démarche, de 1 à 5 (UC-02). */
    @Column(name = "niveau_maturite", nullable = false)
    private int niveauMaturite;

    /** Nombre de niveaux de la probabilité. */
    @Column(name = "echelle_probabilite", nullable = false)
    private int echelleProbabilite;

    /** Nombre de niveaux de la gravité : peut différer de la probabilité (UC-03, A2). */
    @Column(name = "echelle_gravite", nullable = false)
    private int echelleGravite;

    @Enumerated(EnumType.STRING)
    @Column(name = "regle_calcul", nullable = false, length = 25)
    private RegleCalcul regleCalcul;

    /** Avec la matrice personnalisée : le niveau le plus haut que la direction accepte. */
    @Enumerated(EnumType.STRING)
    @Column(name = "niveau_appetence", nullable = false, length = 10)
    private NiveauCriticite niveauAppetence;

    /** Score à partir duquel le risque est Modéré. */
    @Column(name = "seuil_modere", nullable = false)
    private int seuilModere;

    /** Score à partir duquel le risque est Élevé. */
    @Column(name = "seuil_eleve", nullable = false)
    private int seuilEleve;

    /** Score à partir duquel le risque est Critique. */
    @Column(name = "seuil_critique", nullable = false)
    private int seuilCritique;

    /** Score le plus haut que la direction accepte ; au-delà, le risque est hors appétence. */
    @Column(name = "seuil_appetence", nullable = false)
    private int seuilAppetence;

    /** L'arbitrage de la direction : obligatoire (défaut) ou désactivé pour une petite structure. */
    @Column(name = "arbitrage_direction", nullable = false)
    private boolean arbitrageDirection;

    /** Délai de traitement par niveau (réponse n° 7) ; un risque Faible n'en a pas. */
    @Column(name = "delai_traitement_critique_jours", nullable = false)
    private int delaiTraitementCritiqueJours;

    @Column(name = "delai_traitement_eleve_jours", nullable = false)
    private int delaiTraitementEleveJours;

    @Column(name = "delai_traitement_modere_jours", nullable = false)
    private int delaiTraitementModereJours;

    /** Périodicité de revue d'un risque sous surveillance, par niveau (réponse n° 7). */
    @Column(name = "revue_critique_mois", nullable = false)
    private int revueCritiqueMois;

    @Column(name = "revue_eleve_mois", nullable = false)
    private int revueEleveMois;

    @Column(name = "revue_modere_mois", nullable = false)
    private int revueModereMois;

    @Column(name = "revue_faible_mois", nullable = false)
    private int revueFaibleMois;

    @Builder.Default
    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SELECT)
    @CollectionTable(name = "reglages_risques_echelle", joinColumns = @JoinColumn(name = "reglages_id"))
    private List<NiveauEchelle> niveauxEchelle = new ArrayList<>();

    @Builder.Default
    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SELECT)
    @CollectionTable(name = "reglages_risques_maitrise", joinColumns = @JoinColumn(name = "reglages_id"))
    private List<NiveauMaitrise> niveauxMaitrise = new ArrayList<>();

    /** Les cases de la matrice personnalisée ; vide avec une autre règle. */
    @Builder.Default
    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SELECT)
    @CollectionTable(name = "reglages_risques_matrice", joinColumns = @JoinColumn(name = "reglages_id"))
    private List<CelluleMatrice> cellules = new ArrayList<>();

    @Builder.Default
    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SELECT)
    @CollectionTable(name = "reglages_risques_niveau", joinColumns = @JoinColumn(name = "reglages_id"))
    private List<RegleDeNiveau> reglesDeNiveau = new ArrayList<>();

    /** Les fonctionnalités basculées à l'écart de ce que le niveau de maturité propose. */
    @Builder.Default
    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SELECT)
    @CollectionTable(name = "reglages_risques_fonctionnalite", joinColumns = @JoinColumn(name = "reglages_id"))
    @MapKeyEnumerated(EnumType.STRING)
    @MapKeyColumn(name = "fonctionnalite", length = 30)
    @Column(name = "active", nullable = false)
    private Map<Fonctionnalite, Boolean> fonctionnalites = new EnumMap<>(Fonctionnalite.class);

    /** Les méthodes basculées à l'écart de ce que le niveau de maturité propose. */
    @Builder.Default
    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SELECT)
    @CollectionTable(name = "reglages_risques_methode", joinColumns = @JoinColumn(name = "reglages_id"))
    @MapKeyEnumerated(EnumType.STRING)
    @MapKeyColumn(name = "methode", length = 30)
    @Column(name = "active", nullable = false)
    private Map<MethodeAnalyse, Boolean> methodes = new EnumMap<>(MethodeAnalyse.class);

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    /** Les réglages livrés avec le module. */
    public static ReglagesRisques parDefaut() {
        return ReglagesRisques.builder()
                .niveauMaturite(MATURITE_PAR_DEFAUT)
                .echelleProbabilite(ECHELLE_PAR_DEFAUT)
                .echelleGravite(ECHELLE_PAR_DEFAUT)
                .regleCalcul(RegleCalcul.PRODUIT)
                .niveauAppetence(NiveauCriticite.MODERE)
                .niveauxEchelle(new ArrayList<>(ParametrageParDefaut.libelles(ECHELLE_PAR_DEFAUT, ECHELLE_PAR_DEFAUT)))
                .niveauxMaitrise(new ArrayList<>(ParametrageParDefaut.maitrise()))
                .reglesDeNiveau(new ArrayList<>(ParametrageParDefaut.reglesDeNiveau()))
                .seuilModere(MODERE_PAR_DEFAUT)
                .seuilEleve(ELEVE_PAR_DEFAUT)
                .seuilCritique(CRITIQUE_PAR_DEFAUT)
                .seuilAppetence(APPETENCE_PAR_DEFAUT)
                .arbitrageDirection(true)
                .delaiTraitementCritiqueJours(30)
                .delaiTraitementEleveJours(60)
                .delaiTraitementModereJours(90)
                .revueCritiqueMois(3)
                .revueEleveMois(6)
                .revueModereMois(12)
                .revueFaibleMois(12)
                .build();
    }

    /**
     * Classe une cotation : probabilité, gravité et, pour la règle qui en tient compte, le rang du
     * niveau de maîtrise (nul : aucune maîtrise).
     */
    public Evaluation evaluer(int probabilite, int gravite, Integer maitrise) {
        int score = score(probabilite, gravite, maitrise);
        if (regleCalcul == RegleCalcul.MATRICE_PERSONNALISEE) {
            NiveauCriticite niveau = caseDeLaMatrice(probabilite, gravite);
            return new Evaluation(score, niveau, niveau.ordinal() > niveauAppetence.ordinal());
        }
        return new Evaluation(score, niveau(score), horsAppetence(score));
    }

    /**
     * Classe la cotation d'une fiche. Sans probabilité ni gravité connues, le niveau se lit sur le
     * score, quelle que soit la règle. Nulle si la fiche n'est pas cotée.
     */
    public Evaluation evaluer(com.qualiapproche.planification.dto.CoteDuRisque cote) {
        if (cote == null) {
            return null;
        }
        if (regleCalcul == RegleCalcul.MATRICE_PERSONNALISEE && cote.probabilite() != null && cote.gravite() != null) {
            NiveauCriticite niveau = caseDeLaMatrice(cote.probabilite(), cote.gravite());
            return new Evaluation(cote.score(), niveau, niveau.ordinal() > niveauAppetence.ordinal());
        }
        return new Evaluation(cote.score(), niveau(cote.score()), horsAppetence(cote.score()));
    }

    /** Le score d'une cotation selon la règle de calcul. */
    public int score(int probabilite, int gravite, Integer maitrise) {
        return switch (regleCalcul) {
            case SOMME -> probabilite + gravite;
            case PRODUIT_MAITRISE -> (int) Math.round(probabilite * gravite * (1 - coefficient(maitrise)));
            default -> probabilite * gravite;
        };
    }

    /** Le score le plus haut que la règle peut produire. */
    public int scoreMax() {
        return regleCalcul == RegleCalcul.SOMME ? echelleProbabilite + echelleGravite
                : echelleProbabilite * echelleGravite;
    }

    /** Le coefficient d'un niveau de maîtrise ; 0 sans maîtrise renseignée ou pour un rang inconnu. */
    public double coefficient(Integer maitrise) {
        if (maitrise == null) {
            return 0;
        }
        return niveauxMaitrise.stream().filter(n -> n.getRang() == maitrise)
                .mapToDouble(NiveauMaitrise::getCoefficient).findFirst().orElse(0);
    }

    /** Le niveau d'une case de la matrice ; à défaut de case, celui de son produit sur les seuils. */
    public NiveauCriticite caseDeLaMatrice(int probabilite, int gravite) {
        return cellules.stream().filter(c -> c.getProbabilite() == probabilite && c.getGravite() == gravite)
                .map(CelluleMatrice::getNiveau).findFirst().orElseGet(() -> niveau(probabilite * gravite));
    }

    /** Le libellé d'un niveau d'un axe ; à défaut, son rang. */
    public String libelle(AxeEchelle axe, int rang) {
        return niveauxEchelle.stream().filter(n -> n.getAxe() == axe && n.getRang() == rang)
                .map(NiveauEchelle::getLibelle).findFirst().orElse(String.valueOf(rang));
    }

    /** La taille de l'échelle d'un axe. */
    public int echelle(AxeEchelle axe) {
        return axe == AxeEchelle.PROBABILITE ? echelleProbabilite : echelleGravite;
    }

    /** Ce que la direction attend de ce niveau ; à défaut, ce que le module livre. */
    public RegleDeNiveau regleDe(NiveauCriticite niveau) {
        return reglesDeNiveau.stream().filter(r -> r.getNiveau() == niveau).findFirst()
                .orElseGet(() -> ParametrageParDefaut.regleDe(niveau));
    }

    /** La fonctionnalité est-elle active : verrouillée, basculée, ou proposée par le niveau de maturité ? */
    public boolean active(Fonctionnalite fonctionnalite) {
        if (fonctionnalite.verrouillee()) {
            return true;
        }
        Boolean bascule = fonctionnalites.get(fonctionnalite);
        return bascule != null ? bascule : fonctionnalite.niveauMin() <= niveauMaturite;
    }

    /** La méthode est-elle proposée à la cotation ? */
    public boolean active(MethodeAnalyse methode) {
        if (methode.verrouillee()) {
            return true;
        }
        Boolean bascule = methodes.get(methode);
        return bascule != null ? bascule : methode.niveauMin() <= niveauMaturite;
    }

    /** Le niveau d'un score. */
    public NiveauCriticite niveau(int score) {
        if (score >= seuilCritique) {
            return NiveauCriticite.CRITIQUE;
        }
        if (score >= seuilEleve) {
            return NiveauCriticite.ELEVE;
        }
        if (score >= seuilModere) {
            return NiveauCriticite.MODERE;
        }
        return NiveauCriticite.FAIBLE;
    }

    /** Le délai de traitement de ce niveau, en jours ; nul pour un risque Faible. */
    public Integer delaiTraitementJours(NiveauCriticite niveau) {
        return switch (niveau) {
            case CRITIQUE -> delaiTraitementCritiqueJours;
            case ELEVE -> delaiTraitementEleveJours;
            case MODERE -> delaiTraitementModereJours;
            default -> null;
        };
    }

    /** La périodicité de revue d'un risque sous surveillance de ce niveau. */
    public int revueMois(NiveauCriticite niveau) {
        return switch (niveau) {
            case CRITIQUE -> revueCritiqueMois;
            case ELEVE -> revueEleveMois;
            case MODERE -> revueModereMois;
            default -> revueFaibleMois;
        };
    }

    /** Le score dépasse-t-il ce que la direction accepte ? */
    public boolean horsAppetence(int score) {
        return score > seuilAppetence;
    }
}
