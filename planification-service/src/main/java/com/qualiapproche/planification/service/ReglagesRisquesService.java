package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.planification.dto.ReglagesRisquesDto.CelluleDto;
import com.qualiapproche.planification.dto.ReglagesRisquesDto.InterrupteurDto;
import com.qualiapproche.planification.dto.ReglagesRisquesDto.NiveauEchelleDto;
import com.qualiapproche.planification.dto.ReglagesRisquesDto.NiveauMaitriseDto;
import com.qualiapproche.planification.dto.ReglagesRisquesDto.RegleDeNiveauDto;
import com.qualiapproche.planification.dto.ReglagesRisquesDto;
import com.qualiapproche.planification.dto.ReglagesRisquesModifies;
import com.qualiapproche.planification.entities.CelluleMatrice;
import com.qualiapproche.planification.entities.NiveauEchelle;
import com.qualiapproche.planification.entities.NiveauMaitrise;
import com.qualiapproche.planification.entities.ReglagesRisques;
import com.qualiapproche.planification.entities.RegleDeNiveau;
import com.qualiapproche.planification.enumeration.AxeEchelle;
import com.qualiapproche.planification.enumeration.Fonctionnalite;
import com.qualiapproche.planification.enumeration.MethodeAnalyse;
import com.qualiapproche.planification.enumeration.NiveauCriticite;
import com.qualiapproche.planification.enumeration.RegleCalcul;
import com.qualiapproche.planification.repository.ReglagesRisquesRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Le paramétrage du module Risques de la direction (UC-01 à UC-04).
 *
 * <p>Il existe toujours : livré à la première lecture, il se modifie ensuite et ne se supprime
 * pas. Le niveau d'un risque se calcule à la lecture d'après ce paramétrage : un seuil modifié
 * s'applique aussitôt à tout le registre. Un changement d'échelle, de règle ou de niveaux de
 * maîtrise fait en plus projeter les cotations des fiches sur le nouveau paramétrage ; les
 * cotations passées restent dans l'historique avec leur échelle d'origine.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReglagesRisquesService {

    static final int MATURITE_MIN = 1;
    static final int MATURITE_MAX = 5;
    static final int MAITRISE_MIN = 2;
    static final int MAITRISE_MAX = 10;
    private static final int LIBELLE_MAX = 100;
    private static final int DESCRIPTION_MAX = 500;
    private static final int DECISION_MAX = 255;
    static final String ENTITE = "ReglagesRisques";

    private final ReglagesRisquesRepository depot;
    private final PlatformTransactionManager transactions;
    private final ApplicationEventPublisher evenements;
    private final Journal journal;

    @Transactional(readOnly = true)
    public ReglagesRisquesDto lire() {
        return ReglagesRisquesDto.de(deLaDirection(DirectionCourante.exiger()));
    }

    @Transactional
    public ReglagesRisquesDto modifier(ReglagesRisquesDto saisie) {
        verifier(saisie);
        ReglagesRisques reglages = deLaDirection(DirectionCourante.exiger());
        Map<String, Object> avant = releve(reglages);
        int ancienneProbabilite = reglages.getEchelleProbabilite();
        int ancienneGravite = reglages.getEchelleGravite();
        int ancienneMaitrise = reglages.getNiveauxMaitrise().size();

        reglages.setNiveauMaturite(saisie.niveauMaturite());
        reglages.setEchelleProbabilite(saisie.echelleProbabilite());
        reglages.setEchelleGravite(saisie.echelleGravite());
        reglages.setRegleCalcul(saisie.regleCalcul());
        reglages.setSeuilModere(saisie.seuilModere());
        reglages.setSeuilEleve(saisie.seuilEleve());
        reglages.setSeuilCritique(saisie.seuilCritique());
        reglages.setSeuilAppetence(saisie.seuilAppetence());
        reglages.setNiveauAppetence(saisie.niveauAppetence() == null ? NiveauCriticite.MODERE : saisie.niveauAppetence());
        reglages.setArbitrageDirection(saisie.arbitrageDirection());
        reglages.setDelaiTraitementCritiqueJours(saisie.delaiTraitementCritiqueJours());
        reglages.setDelaiTraitementEleveJours(saisie.delaiTraitementEleveJours());
        reglages.setDelaiTraitementModereJours(saisie.delaiTraitementModereJours());
        reglages.setRevueCritiqueMois(saisie.revueCritiqueMois());
        reglages.setRevueEleveMois(saisie.revueEleveMois());
        reglages.setRevueModereMois(saisie.revueModereMois());
        reglages.setRevueFaibleMois(saisie.revueFaibleMois());
        remplacer(reglages.getNiveauxEchelle(), libelles(saisie, reglages, ancienneProbabilite, ancienneGravite));
        if (saisie.niveauxMaitrise() != null && !saisie.niveauxMaitrise().isEmpty()) {
            remplacer(reglages.getNiveauxMaitrise(), saisie.niveauxMaitrise().stream()
                    .map(n -> new NiveauMaitrise(n.rang(), n.libelle().strip(), borne01(n.coefficient()))).toList());
        }
        remplacer(reglages.getCellules(), matrice(saisie, reglages));
        if (saisie.reglesDeNiveau() != null && !saisie.reglesDeNiveau().isEmpty()) {
            remplacer(reglages.getReglesDeNiveau(), saisie.reglesDeNiveau().stream()
                    .map(r -> new RegleDeNiveau(r.niveau(), r.acceptabilite(), r.decisionAttendue().strip(),
                            r.decideur().strip())).toList());
        }
        if (saisie.fonctionnalites() != null) {
            reglages.getFonctionnalites().clear();
            reglages.getFonctionnalites().putAll(bascules(saisie.fonctionnalites(), Fonctionnalite.class,
                    Fonctionnalite::niveauMin, saisie.niveauMaturite()));
        }
        if (saisie.methodes() != null) {
            reglages.getMethodes().clear();
            reglages.getMethodes().putAll(bascules(saisie.methodes(), MethodeAnalyse.class,
                    MethodeAnalyse::niveauMin, saisie.niveauMaturite()));
        }
        ReglagesRisques enregistres = depot.save(reglages);
        journal.modifications(objet(enregistres), avant, releve(enregistres));
        // Les niveaux suivent d'eux-mêmes ; les scores se recalculent quand l'échelle, la règle ou la
        // maîtrise changent, et les faits déclarés au moteur (appétence, cible) dans tous les cas.
        evenements.publishEvent(new ReglagesRisquesModifies(enregistres.getDirectionId(), ancienneProbabilite,
                ancienneGravite, ancienneMaitrise));
        return ReglagesRisquesDto.de(enregistres);
    }

    /** Les réglages d'une direction, livrés s'ils n'existent pas encore. */
    public ReglagesRisques deLaDirection(UUID directionId) {
        return depot.findByDirectionId(directionId).orElseGet(() -> {
            livrer(directionId);
            return depot.findByDirectionId(directionId)
                    .orElseThrow(() -> new BusinessException("Les réglages du module Risques n'ont pas pu être livrés.",
                            HttpStatus.SERVICE_UNAVAILABLE));
        });
    }

    /** La fonctionnalité est-elle active pour la direction de l'appelant ? Refus sinon. */
    public void exiger(Fonctionnalite fonctionnalite) {
        if (!deLaDirection(DirectionCourante.exiger()).active(fonctionnalite)) {
            throw new BusinessException("La fonctionnalité « " + fonctionnalite.libelle()
                    + " » n'est pas activée pour votre organisation.", HttpStatus.CONFLICT);
        }
    }

    /** Dans sa propre transaction : la lecture appelante peut être en lecture seule. */
    private void livrer(UUID directionId) {
        TransactionTemplate aPart = new TransactionTemplate(transactions);
        aPart.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        try {
            aPart.executeWithoutResult(etat -> {
                ReglagesRisques livres = ReglagesRisques.parDefaut();
                livres.setDirectionId(directionId);
                depot.save(livres);
            });
            log.info("Réglages du module Risques livrés à la direction {}.", directionId);
        } catch (DataIntegrityViolationException concurrence) {
            log.debug("Réglages du module Risques livrés en parallèle à la direction {}.", directionId);
        }
    }

    /** Les libellés saisis ; ceux livrés pour un axe dont la taille change sans libellés saisis. */
    private static List<NiveauEchelle> libelles(ReglagesRisquesDto saisie, ReglagesRisques actuels,
                                                int ancienneProbabilite, int ancienneGravite) {
        List<NiveauEchelle> niveaux = new ArrayList<>();
        for (AxeEchelle axe : AxeEchelle.values()) {
            int taille = axe == AxeEchelle.PROBABILITE ? saisie.echelleProbabilite() : saisie.echelleGravite();
            int ancienne = axe == AxeEchelle.PROBABILITE ? ancienneProbabilite : ancienneGravite;
            List<NiveauEchelleDto> saisis = saisie.niveauxEchelle() == null ? List.of()
                    : saisie.niveauxEchelle().stream().filter(n -> n.axe() == axe).toList();
            if (!saisis.isEmpty()) {
                saisis.forEach(n -> niveaux.add(new NiveauEchelle(axe, n.rang(), n.libelle().strip(),
                        n.description() == null || n.description().isBlank() ? null : n.description().strip())));
            } else if (taille == ancienne && actuels.getNiveauxEchelle().stream().anyMatch(n -> n.getAxe() == axe)) {
                actuels.getNiveauxEchelle().stream().filter(n -> n.getAxe() == axe)
                        .forEach(n -> niveaux.add(new NiveauEchelle(axe, n.getRang(), n.getLibelle(), n.getDescription())));
            } else {
                niveaux.addAll(ParametrageParDefaut.axe(axe, taille));
            }
        }
        return niveaux;
    }

    /** Les cases saisies avec la matrice personnalisée ; à défaut, la matrice tirée des seuils. Vide sinon. */
    private static List<CelluleMatrice> matrice(ReglagesRisquesDto saisie, ReglagesRisques reglages) {
        if (saisie.regleCalcul() != RegleCalcul.MATRICE_PERSONNALISEE) {
            return List.of();
        }
        if (saisie.matrice() == null || saisie.matrice().isEmpty()) {
            reglages.getCellules().clear();
            return ParametrageParDefaut.matriceDesSeuils(reglages);
        }
        return saisie.matrice().stream().map(c -> new CelluleMatrice(c.probabilite(), c.gravite(), c.niveau())).toList();
    }

    /** Ne garde que les interrupteurs qui s'écartent de ce que le niveau de maturité propose. */
    private static <E extends Enum<E>> Map<E, Boolean> bascules(List<InterrupteurDto> saisis, Class<E> type,
                                                                 java.util.function.ToIntFunction<E> niveauMin,
                                                                 int maturite) {
        Map<E, Boolean> ecarts = new EnumMap<>(type);
        for (InterrupteurDto saisi : saisis) {
            E valeur = Enum.valueOf(type, saisi.code());
            if (saisi.active() != niveauMin.applyAsInt(valeur) <= maturite) {
                ecarts.put(valeur, saisi.active());
            }
        }
        return ecarts;
    }

    private static <T> void remplacer(List<T> cible, List<T> valeurs) {
        List<T> copie = new ArrayList<>(valeurs);
        cible.clear();
        cible.addAll(copie);
    }

    /** Un coefficient hors de [0 ; 1] est ramené dans l'intervalle (UC-03, E2). */
    public static double borne01(double coefficient) {
        return Math.min(1, Math.max(0, coefficient));
    }

    /** Le paramétrage saisi : maturité, échelles, seuils croissants, libellés, matrice, interrupteurs. */
    public static void verifier(ReglagesRisquesDto s) {
        if (s == null) {
            throw refus("Les réglages sont obligatoires.");
        }
        if (s.niveauMaturite() < MATURITE_MIN || s.niveauMaturite() > MATURITE_MAX) {
            throw refus("Le niveau de maturité va de " + MATURITE_MIN + " à " + MATURITE_MAX + ".");
        }
        if (!ReglagesRisques.ECHELLES.contains(s.echelleProbabilite()) || !ReglagesRisques.ECHELLES.contains(s.echelleGravite())) {
            throw refus("Une échelle de cotation compte 3, 4, 5, 6 ou 10 niveaux.");
        }
        if (s.regleCalcul() == null) {
            throw refus("Choisissez la règle de calcul.");
        }
        int scoreMax = s.regleCalcul() == RegleCalcul.SOMME ? s.echelleProbabilite() + s.echelleGravite()
                : s.echelleProbabilite() * s.echelleGravite();
        if (!(1 < s.seuilModere() && s.seuilModere() < s.seuilEleve() && s.seuilEleve() < s.seuilCritique()
                && s.seuilCritique() <= scoreMax)) {
            throw refus("Les seuils doivent rester croissants (Modéré < Élevé < Critique) entre 2 et " + scoreMax + ".");
        }
        if (s.seuilAppetence() < 1 || s.seuilAppetence() > scoreMax) {
            throw refus("Le seuil d'appétence va de 1 à " + scoreMax + ".");
        }
        if (s.delaiTraitementCritiqueJours() < 1 || s.delaiTraitementEleveJours() < 1
                || s.delaiTraitementModereJours() < 1) {
            throw refus("Les délais de traitement comptent au moins un jour.");
        }
        if (s.revueCritiqueMois() < 1 || s.revueEleveMois() < 1 || s.revueModereMois() < 1
                || s.revueFaibleMois() < 1) {
            throw refus("Les périodicités de revue comptent au moins un mois.");
        }
        verifierLesLibelles(s);
        verifierLaMaitrise(s.niveauxMaitrise());
        verifierLaMatrice(s);
        verifierLesReglesDeNiveau(s.reglesDeNiveau());
        verifierLesInterrupteurs(s.fonctionnalites(), Fonctionnalite.class, "fonctionnalité");
        verifierLesInterrupteurs(s.methodes(), MethodeAnalyse.class, "méthode");
        if (s.methodes() != null && s.methodes().stream()
                .anyMatch(m -> MethodeAnalyse.PROBABILITE_GRAVITE.name().equals(m.code()) && !m.active())) {
            throw refus("La méthode probabilité × gravité ne se désactive pas.");
        }
    }

    /** Pour chaque axe saisi : un libellé par niveau, non vide (UC-03, E1). */
    private static void verifierLesLibelles(ReglagesRisquesDto s) {
        if (s.niveauxEchelle() == null) {
            return;
        }
        for (AxeEchelle axe : AxeEchelle.values()) {
            List<NiveauEchelleDto> saisis = s.niveauxEchelle().stream().filter(n -> n.axe() == axe).toList();
            if (saisis.isEmpty()) {
                continue;
            }
            int taille = axe == AxeEchelle.PROBABILITE ? s.echelleProbabilite() : s.echelleGravite();
            Set<Integer> rangs = new HashSet<>();
            for (NiveauEchelleDto n : saisis) {
                if (n.rang() < 1 || n.rang() > taille || !rangs.add(n.rang())) {
                    throw refus("Chaque niveau de " + axe.libelle().toLowerCase() + " a un rang unique de 1 à " + taille + ".");
                }
                if (n.libelle() == null || n.libelle().isBlank()) {
                    throw refus("Le niveau " + n.rang() + " de " + axe.libelle().toLowerCase() + " doit avoir un libellé.");
                }
                if (n.libelle().strip().length() > LIBELLE_MAX
                        || n.description() != null && n.description().strip().length() > DESCRIPTION_MAX) {
                    throw refus("Un libellé tient en " + LIBELLE_MAX + " caractères, une définition en " + DESCRIPTION_MAX + ".");
                }
            }
            if (rangs.size() != taille) {
                throw refus("L'échelle de " + axe.libelle().toLowerCase() + " compte " + taille
                        + " niveaux : donnez un libellé à chacun.");
            }
        }
    }

    private static void verifierLaMaitrise(List<NiveauMaitriseDto> niveaux) {
        if (niveaux == null || niveaux.isEmpty()) {
            return;
        }
        if (niveaux.size() < MAITRISE_MIN || niveaux.size() > MAITRISE_MAX) {
            throw refus("La maîtrise compte de " + MAITRISE_MIN + " à " + MAITRISE_MAX + " niveaux.");
        }
        Set<Integer> rangs = new HashSet<>();
        for (NiveauMaitriseDto n : niveaux) {
            if (n.rang() < 1 || n.rang() > niveaux.size() || !rangs.add(n.rang())) {
                throw refus("Chaque niveau de maîtrise a un rang unique de 1 à " + niveaux.size() + ".");
            }
            if (n.libelle() == null || n.libelle().isBlank() || n.libelle().strip().length() > LIBELLE_MAX) {
                throw refus("Le niveau de maîtrise " + n.rang() + " doit avoir un libellé de " + LIBELLE_MAX
                        + " caractères au plus.");
            }
        }
    }

    /** Une matrice saisie couvre chaque case une fois, et chaque case a un niveau. */
    private static void verifierLaMatrice(ReglagesRisquesDto s) {
        if (s.regleCalcul() != RegleCalcul.MATRICE_PERSONNALISEE || s.matrice() == null || s.matrice().isEmpty()) {
            return;
        }
        Set<String> cases = new HashSet<>();
        for (CelluleDto c : s.matrice()) {
            if (c.probabilite() < 1 || c.probabilite() > s.echelleProbabilite() || c.gravite() < 1
                    || c.gravite() > s.echelleGravite() || c.niveau() == null || !cases.add(c.probabilite() + "x" + c.gravite())) {
                throw refus("Chaque case de la matrice apparaît une fois, dans l'échelle, avec un niveau.");
            }
        }
        if (cases.size() != s.echelleProbabilite() * s.echelleGravite()) {
            throw refus("La matrice personnalisée doit donner un niveau à ses " + s.echelleProbabilite() * s.echelleGravite()
                    + " cases.");
        }
    }

    private static void verifierLesReglesDeNiveau(List<RegleDeNiveauDto> regles) {
        if (regles == null || regles.isEmpty()) {
            return;
        }
        Set<NiveauCriticite> niveaux = new HashSet<>();
        for (RegleDeNiveauDto r : regles) {
            if (r.niveau() == null || !niveaux.add(r.niveau()) || r.acceptabilite() == null
                    || r.decisionAttendue() == null || r.decisionAttendue().isBlank()
                    || r.decideur() == null || r.decideur().isBlank()) {
                throw refus("Chaque niveau de criticité a une acceptabilité, une décision attendue et un décideur.");
            }
            if (r.decisionAttendue().strip().length() > DECISION_MAX || r.decideur().strip().length() > LIBELLE_MAX) {
                throw refus("La décision attendue tient en " + DECISION_MAX + " caractères, le décideur en "
                        + LIBELLE_MAX + ".");
            }
        }
        if (niveaux.size() != NiveauCriticite.values().length) {
            throw refus("Renseignez la décision attendue des quatre niveaux de criticité.");
        }
    }

    /** Des codes connus ; un interrupteur verrouillé ne se coupe pas (UC-02, E1). */
    private static <E extends Enum<E>> void verifierLesInterrupteurs(List<InterrupteurDto> saisis, Class<E> type,
                                                                     String nature) {
        if (saisis == null) {
            return;
        }
        for (InterrupteurDto saisi : saisis) {
            E valeur;
            try {
                valeur = Enum.valueOf(type, saisi.code());
            } catch (IllegalArgumentException | NullPointerException e) {
                throw refus("Cette " + nature + " n'existe pas : " + saisi.code() + ".");
            }
            boolean verrouillee = valeur instanceof Fonctionnalite f ? f.verrouillee() : ((MethodeAnalyse) valeur).verrouillee();
            if (verrouillee && !saisi.active()) {
                String libelle = valeur instanceof Fonctionnalite f ? f.libelle() : ((MethodeAnalyse) valeur).libelle();
                throw refus("« " + libelle + " » ne se désactive pas.");
            }
        }
    }

    private static Journal.Objet objet(ReglagesRisques r) {
        return new Journal.Objet(ENTITE, r.getId(), "Paramétrage des risques", r.getDirectionId(), r.getDirectionId());
    }

    /** Ce que le journal compare d'une version du paramétrage à l'autre. */
    private static Map<String, Object> releve(ReglagesRisques r) {
        Map<String, Object> releve = new LinkedHashMap<>();
        releve.put("niveauMaturite", r.getNiveauMaturite());
        releve.put("echelleProbabilite", r.getEchelleProbabilite());
        releve.put("echelleGravite", r.getEchelleGravite());
        releve.put("regleCalcul", r.getRegleCalcul());
        releve.put("seuils", r.getSeuilModere() + "/" + r.getSeuilEleve() + "/" + r.getSeuilCritique());
        releve.put("seuilAppetence", r.getSeuilAppetence());
        releve.put("niveauAppetence", r.getNiveauAppetence());
        releve.put("arbitrageDirection", r.isArbitrageDirection());
        releve.put("delais", r.getDelaiTraitementCritiqueJours() + "/" + r.getDelaiTraitementEleveJours() + "/"
                + r.getDelaiTraitementModereJours());
        releve.put("revues", r.getRevueCritiqueMois() + "/" + r.getRevueEleveMois() + "/" + r.getRevueModereMois()
                + "/" + r.getRevueFaibleMois());
        releve.put("libelles", r.getNiveauxEchelle().stream()
                .map(n -> n.getAxe().name() + n.getRang() + ":" + n.getLibelle()).sorted().toList());
        releve.put("maitrise", r.getNiveauxMaitrise().stream()
                .map(n -> n.getRang() + ":" + n.getLibelle() + "=" + n.getCoefficient()).sorted().toList());
        releve.put("matrice", r.getCellules().stream()
                .map(c -> c.getProbabilite() + "x" + c.getGravite() + "=" + c.getNiveau()).sorted().toList());
        releve.put("fonctionnalites", new java.util.TreeMap<>(r.getFonctionnalites()).toString());
        releve.put("methodes", new java.util.TreeMap<>(r.getMethodes()).toString());
        return releve;
    }

    private static BusinessException refus(String message) {
        return new BusinessException(message, HttpStatus.BAD_REQUEST);
    }
}
