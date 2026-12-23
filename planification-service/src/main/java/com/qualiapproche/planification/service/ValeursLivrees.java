package com.qualiapproche.planification.service;

import com.qualiapproche.planification.entities.NiveauAlerte;
import com.qualiapproche.planification.entities.NiveauQualification;
import com.qualiapproche.planification.entities.ReglagesPilotage;
import com.qualiapproche.planification.entities.TypeAlerte;
import com.qualiapproche.planification.entities.TypeObjectif;
import com.qualiapproche.planification.entities.UniteMesure;
import com.qualiapproche.planification.enumeration.UniteSeuil;
import com.qualiapproche.planification.repository.NiveauAlerteRepository;
import com.qualiapproche.planification.repository.NiveauQualificationRepository;
import com.qualiapproche.planification.repository.ReglagesPilotageRepository;
import com.qualiapproche.planification.repository.TypeAlerteRepository;
import com.qualiapproche.planification.repository.TypeObjectifRepository;
import com.qualiapproche.planification.repository.UniteMesureRepository;
import com.qualiapproche.planification.utils.CodesPilotage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Les valeurs de départ du paramétrage du pilotage, livrées à chaque direction à sa première
 * lecture (chapitre 11 du diagramme de classes).
 *
 * <p>Pourquoi à la lecture et non au démarrage : le paramétrage est propre à chaque direction, et
 * la direction n'est connue qu'avec l'utilisateur — c'est son jeton qui la donne aux entités
 * ({@code AuditEntity}). Une liste déjà garnie n'est jamais complétée ni rétablie : elle appartient
 * à la direction dès qu'elle existe.</p>
 *
 * <p>Livrées dans leur propre transaction : deux premières lectures simultanées se heurtent à la
 * contrainte d'unicité, la seconde renonce, et les valeurs de la première suffisent.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ValeursLivrees {

    private static final String VERT = "#16a34a";
    private static final String ORANGE = "#f59e0b";
    private static final String ROUGE = "#dc2626";
    private static final String GRIS = "#94a3b8";

    private final TypeObjectifRepository typesObjectif;
    private final UniteMesureRepository unites;
    private final NiveauQualificationRepository qualifications;
    private final NiveauAlerteRepository niveauxAlerte;
    private final TypeAlerteRepository typesAlerte;
    private final ReglagesPilotageRepository reglages;
    private final PlatformTransactionManager transactions;

    /** Livre à la direction ce qui lui manque encore ; ne touche à rien de ce qu'elle a. */
    public void garantir(UUID directionId) {
        if (reglages.existsByDirectionId(directionId) && typesAlerte.existsByDirectionId(directionId)) {
            return;
        }
        TransactionTemplate aPart = new TransactionTemplate(transactions);
        aPart.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        try {
            aPart.executeWithoutResult(etat -> livrer(directionId));
            log.info("Paramétrage du pilotage livré à la direction {}.", directionId);
        } catch (DataIntegrityViolationException concurrence) {
            log.debug("Paramétrage du pilotage livré en parallèle à la direction {}.", directionId);
        }
    }

    private void livrer(UUID directionId) {
        if (!typesObjectif.existsByDirectionId(directionId)) {
            typesObjectif.saveAll(List.of(
                    typeObjectif("STRATEGIQUE", "Stratégique", 1),
                    typeObjectif("OPERATIONNEL", "Opérationnel", 2)));
        }
        if (!unites.existsByDirectionId(directionId)) {
            unites.saveAll(List.of(
                    unite("POURCENT", "Pourcentage", 1, "%", new BigDecimal("0"), new BigDecimal("100")),
                    unite("HEURE", "Heures", 2, "h", new BigDecimal("0"), null)));
        }
        if (!qualifications.existsByDirectionId(directionId)) {
            qualifications.saveAll(List.of(
                    qualification(CodesPilotage.ATTEINT, "Atteint", 1, VERT, 100, true, 1),
                    qualification(CodesPilotage.VIGILANCE, "Vigilance", 2, ORANGE, 50, true, 2),
                    qualification(CodesPilotage.NON_ATTEINT, "Non atteint", 3, ROUGE, 0, true, 3),
                    qualification(CodesPilotage.NON_RENSEIGNE, "Non renseigné", 4, GRIS, 0, false, 0)));
        }
        Map<String, UUID> niveaux = new HashMap<>();
        if (!niveauxAlerte.existsByDirectionId(directionId)) {
            niveauxAlerte.saveAll(List.of(
                    niveauAlerte(CodesPilotage.CRITIQUE, "Critique", 1, ROUGE, true),
                    niveauAlerte(CodesPilotage.ELEVE, "Élevé", 2, "#ea580c", true),
                    niveauAlerte(CodesPilotage.MOYEN, "Moyen", 3, ORANGE, false),
                    niveauAlerte(CodesPilotage.INFO, "Info", 4, "#2563eb", false)))
                    .forEach(n -> niveaux.put(n.getCode(), n.getId()));
        } else {
            niveauxAlerte.findAllByDirectionId(directionId, Sort.unsorted())
                    .forEach(n -> niveaux.put(n.getCode(), n.getId()));
        }
        if (!typesAlerte.existsByDirectionId(directionId)) {
            typesAlerte.saveAll(List.of(
                    regle("AL-01", "Indicateur au-delà du seuil critique : NC recommandée", 1,
                            niveaux.get(CodesPilotage.CRITIQUE), 2, UniteSeuil.PERIODES, "Déclarer une NC"),
                    regle("AL-02", "Dégradations consécutives, avec projection du passage sous le seuil", 2,
                            niveaux.get(CodesPilotage.ELEVE), 3, UniteSeuil.PERIODES, "Analyser l'indicateur"),
                    regle("AL-03", "Mesure non saisie ou non validée après l'échéance", 3,
                            niveaux.get(CodesPilotage.MOYEN), 0, UniteSeuil.JOURS, "Saisir le résultat"),
                    regle("AL-04", "Non-conformités du processus bloquées à une étape", 4,
                            niveaux.get(CodesPilotage.ELEVE), 15, UniteSeuil.JOURS, "Ouvrir la NC"),
                    regle("AL-05", "Actions de plans d'action échues non clôturées", 5,
                            niveaux.get(CodesPilotage.ELEVE), 0, UniteSeuil.JOURS, "Ouvrir le plan d'action"),
                    regle("AL-06", "Audits du processus en retard", 6,
                            niveaux.get(CodesPilotage.CRITIQUE), 0, UniteSeuil.JOURS, "Ouvrir l'audit"),
                    regle("AL-07", "Audit du processus à venir", 7,
                            niveaux.get(CodesPilotage.MOYEN), 15, UniteSeuil.JOURS, "Préparer l'audit"),
                    regle("AL-08", "Demandes documentaires en attente", 8,
                            niveaux.get(CodesPilotage.MOYEN), 30, UniteSeuil.JOURS, "Ouvrir la demande"),
                    regle("AL-09", "Résultats en attente de validation", 9,
                            niveaux.get(CodesPilotage.INFO), 0, UniteSeuil.JOURS, "Valider les résultats")));
        }
        if (!reglages.existsByDirectionId(directionId)) {
            reglages.save(ReglagesPilotage.parDefaut());
        }
    }

    private static TypeObjectif typeObjectif(String code, String libelle, int ordre) {
        return TypeObjectif.builder().code(code).libelle(libelle).ordre(ordre).build();
    }

    private static UniteMesure unite(String code, String libelle, int ordre, String symbole,
                                     BigDecimal min, BigDecimal max) {
        return UniteMesure.builder().code(code).libelle(libelle).ordre(ordre)
                .symbole(symbole).nbDecimales(1).valeurMin(min).valeurMax(max).build();
    }

    private static NiveauQualification qualification(String code, String libelle, int ordre, String couleur,
                                                     int points, boolean inclus, int rang) {
        return NiveauQualification.builder().code(code).libelle(libelle).ordre(ordre).systeme(true)
                .couleur(couleur).points(points).inclusDansIndice(inclus).rangGravite(rang).build();
    }

    private static NiveauAlerte niveauAlerte(String code, String libelle, int rang, String couleur, boolean courriel) {
        return NiveauAlerte.builder().code(code).libelle(libelle).ordre(rang).systeme(true)
                .couleur(couleur).rang(rang).notifierCloche(true).notifierEmail(courriel).build();
    }

    private static TypeAlerte regle(String code, String libelle, int ordre, UUID niveauId, int seuil,
                                    UniteSeuil unite, String action) {
        return TypeAlerte.builder().code(code).libelle(libelle).ordre(ordre).systeme(true)
                .niveauAlerteId(niveauId).seuil(seuil).uniteSeuil(unite).actionRecommandee(action).build();
    }
}
