package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.dto.FiltreRisques;
import com.qualiapproche.planification.entities.Categorie;
import com.qualiapproche.planification.entities.CelluleMatrice;
import com.qualiapproche.planification.entities.ReglagesRisques;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.NiveauCriticite;
import com.qualiapproche.planification.enumeration.RegleCalcul;
import com.qualiapproche.planification.enumeration.StatutRisque;
import com.qualiapproche.planification.enumeration.TypeCotation;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * La sélection paginée du registre, poussée en base : les mêmes filtres que {@link FiltreRisques#retient},
 * appliqués aux colonnes recopiées de la fiche (les scores sont tenus à jour par chaque cotation).
 *
 * <p>La cotation regardée suit la {@code vue} : courante (l'actuelle dès qu'elle est cotée, la brute
 * tant que non), brute ou cible. Le niveau se lit sur les seuils de la règle de calcul, ou sur les
 * cases de la matrice personnalisée quand elle en porte ; une matrice encore vide retombe sur les
 * seuils, comme {@code caseDeLaMatrice}.</p>
 */
public final class RisqueSpecification {

    private RisqueSpecification() {
    }

    /** Les risques de la direction que ces filtres retiennent, à lire page par page. */
    public static Specification<Risque> de(UUID directionId, FiltreRisques filtre, ReglagesRisques seuils) {
        return (racine, requete, cb) -> {
            List<Predicate> predicats = new ArrayList<>();
            predicats.add(cb.equal(racine.get("directionId"), directionId));
            if (filtre.processusId() != null) {
                predicats.add(cb.equal(racine.get("processusId"), filtre.processusId()));
            }
            if (filtre.statut() != null) {
                predicats.add(cb.equal(racine.get("statut"), filtre.statut()));
            }
            if (!filtre.archives()) {
                predicats.add(cb.isFalse(racine.get("archive")));
            }
            if (filtre.enCours()) {
                predicats.add(cb.not(racine.get("statut").in(StatutRisque.CLOS, StatutRisque.REJETE)));
            }
            if (filtre.perimetreId() != null) {
                predicats.add(cb.equal(racine.get("perimetre").get("id"), filtre.perimetreId()));
            }
            if (filtre.categorieId() != null) {
                predicats.add(racine.get("categorieId").in(sousCategories(filtre.categorieId(), requete, cb)));
            }
            Predicate cotation = cotationFiltree(filtre, seuils, racine, cb);
            if (cotation != null) {
                predicats.add(cotation);
            }
            return cb.and(predicats.toArray(Predicate[]::new));
        };
    }

    /** La catégorie retenue et ses sous-catégories, par sous-requête sur le paramétrage. */
    private static Subquery<UUID> sousCategories(UUID categorieId, CriteriaQuery<?> requete, CriteriaBuilder cb) {
        Subquery<UUID> sousCategories = requete.subquery(UUID.class);
        Root<Categorie> categorie = sousCategories.from(Categorie.class);
        sousCategories.select(categorie.get("id")).where(cb.or(
                cb.equal(categorie.get("id"), categorieId),
                cb.equal(categorie.get("parentId"), categorieId)));
        return sousCategories;
    }

    /** Le filtre sur la cotation regardée ; nul quand aucun des quatre filtres ne la concerne. */
    private static Predicate cotationFiltree(FiltreRisques filtre, ReglagesRisques seuils,
                                             Root<Risque> racine, CriteriaBuilder cb) {
        if (filtre.niveau() == null && filtre.probabilite() == null && filtre.gravite() == null
                && filtre.horsAppetence() == null) {
            return null;
        }
        TypeCotation vue = filtre.vue() == null ? TypeCotation.ACTUELLE : filtre.vue();
        if (vue == TypeCotation.BRUTE) {
            return cotation(filtre, seuils, racine, cb, "probabiliteBrute", "graviteBrute", "scoreBrut");
        }
        if (vue == TypeCotation.CIBLE) {
            return cotation(filtre, seuils, racine, cb, "probabiliteCible", "graviteCible", "scoreCible");
        }
        Predicate brute = cotation(filtre, seuils, racine, cb, "probabiliteBrute", "graviteBrute", "scoreBrut");
        Predicate actuelle = cotation(filtre, seuils, racine, cb,
                "probabiliteActuelle", "graviteActuelle", "scoreActuel");
        return cb.or(cb.and(cb.isNotNull(racine.get("scoreActuel")), actuelle),
                cb.and(cb.isNull(racine.get("scoreActuel")), brute));
    }

    /** Les conditions portées par une cotation, sur ses colonnes recopiées ; non cotée = rien. */
    private static Predicate cotation(FiltreRisques filtre, ReglagesRisques seuils, Root<Risque> racine,
                                      CriteriaBuilder cb, String colonneProbabilite, String colonneGravite,
                                      String colonneScore) {
        List<Predicate> predicats = new ArrayList<>();
        if (filtre.probabilite() != null) {
            predicats.add(cb.equal(racine.get(colonneProbabilite), filtre.probabilite()));
        }
        if (filtre.gravite() != null) {
            predicats.add(cb.equal(racine.get(colonneGravite), filtre.gravite()));
        }
        if (filtre.niveau() != null) {
            predicats.add(niveau(seuils, racine, cb, Set.of(filtre.niveau()),
                    colonneProbabilite, colonneGravite, colonneScore));
        }
        if (filtre.horsAppetence() != null) {
            predicats.add(appetence(seuils, racine, cb, filtre.horsAppetence(),
                    colonneProbabilite, colonneGravite, colonneScore));
        }
        return cb.and(predicats.toArray(Predicate[]::new));
    }

    /** Le niveau d'une cotation : les cases de la matrice si elle en porte, les seuils sinon. */
    private static Predicate niveau(ReglagesRisques seuils, Root<Risque> racine, CriteriaBuilder cb,
                                    Set<NiveauCriticite> niveaux, String colonneProbabilite,
                                    String colonneGravite, String colonneScore) {
        if (seuils.getRegleCalcul() == RegleCalcul.MATRICE_PERSONNALISEE && !seuils.getCellules().isEmpty()) {
            return parCases(seuils.getCellules().stream()
                    .filter(c -> niveaux.contains(c.getNiveau())).toList(), racine, cb,
                    colonneProbabilite, colonneGravite);
        }
        return parSeuils(seuils, racine, cb, niveaux, colonneScore);
    }

    /** L'appétence d'une cotation : au-delà du niveau accepté, ou du score maximal accepté. */
    private static Predicate appetence(ReglagesRisques seuils, Root<Risque> racine, CriteriaBuilder cb,
                                       boolean horsAppetence, String colonneProbabilite, String colonneGravite,
                                       String colonneScore) {
        if (seuils.getRegleCalcul() == RegleCalcul.MATRICE_PERSONNALISEE && !seuils.getCellules().isEmpty()) {
            Set<NiveauCriticite> niveaux = Arrays.stream(NiveauCriticite.values())
                    .filter(n -> horsAppetence == (n.ordinal() > seuils.getNiveauAppetence().ordinal()))
                    .collect(Collectors.toSet());
            return parCases(seuils.getCellules().stream()
                    .filter(c -> niveaux.contains(c.getNiveau())).toList(), racine, cb,
                    colonneProbabilite, colonneGravite);
        }
        Path<Integer> score = racine.get(colonneScore);
        return horsAppetence ? cb.greaterThan(score, seuils.getSeuilAppetence())
                : cb.lessThanOrEqualTo(score, seuils.getSeuilAppetence());
    }

    /** L'une des cases, pour la probabilité et la gravité de la fiche ; aucune case = rien. */
    private static Predicate parCases(List<CelluleMatrice> cases, Root<Risque> racine, CriteriaBuilder cb,
                                      String colonneProbabilite, String colonneGravite) {
        if (cases.isEmpty()) {
            return cb.disjunction();
        }
        return cb.or(cases.stream()
                .map(c -> cb.and(cb.equal(racine.get(colonneProbabilite), c.getProbabilite()),
                        cb.equal(racine.get(colonneGravite), c.getGravite())))
                .toArray(Predicate[]::new));
    }

    /** Le niveau lu sur les seuils du score ; non coté (score nul) = rien, comme en mémoire. */
    private static Predicate parSeuils(ReglagesRisques seuils, Root<Risque> racine, CriteriaBuilder cb,
                                       Set<NiveauCriticite> niveaux, String colonneScore) {
        Path<Integer> score = racine.get(colonneScore);
        List<Predicate> predicats = new ArrayList<>();
        if (niveaux.contains(NiveauCriticite.CRITIQUE)) {
            predicats.add(cb.greaterThanOrEqualTo(score, seuils.getSeuilCritique()));
        }
        if (niveaux.contains(NiveauCriticite.ELEVE)) {
            predicats.add(cb.and(cb.greaterThanOrEqualTo(score, seuils.getSeuilEleve()),
                    cb.lessThan(score, seuils.getSeuilCritique())));
        }
        if (niveaux.contains(NiveauCriticite.MODERE)) {
            predicats.add(cb.and(cb.greaterThanOrEqualTo(score, seuils.getSeuilModere()),
                    cb.lessThan(score, seuils.getSeuilEleve())));
        }
        if (niveaux.contains(NiveauCriticite.FAIBLE)) {
            predicats.add(cb.lessThan(score, seuils.getSeuilModere()));
        }
        return predicats.size() == 1 ? predicats.get(0) : cb.or(predicats.toArray(Predicate[]::new));
    }
}
