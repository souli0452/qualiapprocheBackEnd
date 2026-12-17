package com.qualiapproche.planification.risque;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.planification.pilotage.habilitation.Habilitations;
import com.qualiapproche.planification.pilotage.journal.ActionJournal;
import com.qualiapproche.planification.pilotage.journal.Journal;
import com.qualiapproche.planification.pilotage.processus.ProcessusService;
import com.qualiapproche.planification.risque.reglages.ReglagesRisques;
import com.qualiapproche.planification.risque.reglages.ReglagesRisquesService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Le registre des risques : la fiche et ses cotations.
 *
 * <p>Ce service ne fait pas avancer un risque dans son cycle de vie : le circuit du moteur s'en
 * charge (réponse C3). Un risque créé ici ouvre son circuit à l'identification ; chaque décision
 * revient par {@link #surDecisionDuCircuit}, qui recopie le statut de l'étape atteinte. Après
 * chaque modification, les faits de la fiche sont déclarés au moteur : ce sont eux qui ouvrent
 * les actions du circuit (soumettre, proposer à la validation, traiter, accepter…).</p>
 *
 * <p>Le registre se lit dans toute la direction avec {@code risque-read}. La fiche se modifie par
 * son responsable, par son déclarant tant qu'elle est au brouillon, et par le gestionnaire des
 * risques ({@code risque-manage}) ; plus du tout une fois close ou rejetée.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RisqueService {

    static final String ENTITE = "Risque";
    /** Le circuit n'est pas terminé : le statut suit l'étape atteinte. */
    static final String EN_COURS = "EN_COURS";
    private static final int INTITULE_MIN = 5;
    private static final int TEXTE_COURT_MAX = 255;
    private static final int CATEGORIE_MAX = 100;
    private static final int ELEMENT_MAX = 500;
    static final String MOTIF_REVUE_ECHUE = "Revue périodique échue";

    private final RisqueRepository depot;
    private final CotationRisqueRepository cotations;
    private final ReglagesRisquesService reglages;
    private final ProcessusService processus;
    private final Habilitations habilitations;
    private final NumerotationDesRisques numerotation;
    private final Journal journal;
    private final PermissionChecker perm;
    private final CircuitDesRisques circuit;

    /** Le registre de la direction, d'un processus et d'un statut si on les précise ; les archivés sur demande. */
    @Transactional(readOnly = true)
    public List<RisqueResumeDto> registre(UUID processusId, StatutRisque statut, boolean archives) {
        UUID directionId = DirectionCourante.exiger();
        List<Risque> risques = processusId == null
                ? depot.findAllByDirectionIdOrderByReferenceDesc(directionId)
                : depot.findAllByDirectionIdAndProcessusIdOrderByReferenceDesc(directionId, processusId);
        ReglagesRisques seuils = reglages.deLaDirection(directionId);
        return risques.stream()
                .filter(r -> statut == null || statut == r.getStatut())
                .filter(r -> archives || !r.isArchive())
                .map(r -> resume(r, seuils))
                .toList();
    }

    @Transactional(readOnly = true)
    public RisqueDto lire(UUID id) {
        Risque risque = deLaDirection(id);
        return versDto(risque, reglages.deLaDirection(risque.getDirectionId()));
    }

    @Transactional
    public RisqueDto creer(RisqueSaisie saisie) {
        UUID directionId = DirectionCourante.exiger();
        Risque risque = new Risque();
        risque.setStatut(StatutRisque.BROUILLON);
        risque.setDirectionId(directionId);
        recopier(saisie, risque);
        if (risque.getPiloteId() == null) {
            proposerLePilote(risque);
        }
        risque.setReference(numerotation.risque(directionId, LocalDate.now().getYear()));
        Risque cree = depot.save(risque);
        journal.creation(objet(cree));
        circuit.ouvrir(cree);
        ReglagesRisques seuils = reglages.deLaDirection(directionId);
        declarerLesFaits(cree, seuils);
        return versDto(cree, seuils);
    }

    @Transactional
    public RisqueDto modifier(UUID id, RisqueSaisie saisie) {
        Risque risque = deLaDirection(id);
        exigerDePouvoirModifier(risque);
        if (saisie != null && saisie.processusId() != null && !saisie.processusId().equals(risque.getProcessusId())
                && risque.getStatut() != StatutRisque.BROUILLON) {
            throw refus("Le processus d'un risque ne change plus après le brouillon.");
        }
        Map<String, Object> avant = risque.releve();
        String titulaireAvant = titulaireAttendu(risque);
        recopier(saisie, risque);
        Risque modifie = depot.save(risque);
        journal.modifications(objet(modifie), avant, modifie.releve());
        String titulaire = titulaireAttendu(modifie);
        if (titulaire != null && !titulaire.equals(titulaireAvant)) {
            circuit.designerTitulaire(modifie.getId(), titulaire);
        }
        ReglagesRisques seuils = reglages.deLaDirection(modifie.getDirectionId());
        declarerLesFaits(modifie, seuils);
        return versDto(modifie, seuils);
    }

    /** Ajoute une cotation à l'historique et en recopie le score sur la fiche. */
    @Transactional
    public RisqueDto coter(UUID id, CotationSaisie saisie) {
        Risque risque = deLaDirection(id);
        exigerDePouvoirModifier(risque);
        ReglagesRisques seuils = reglages.deLaDirection(risque.getDirectionId());
        if (saisie == null || saisie.type() == null) {
            throw refus("Le type de cotation (brute, actuelle ou cible) est obligatoire.");
        }
        int probabilite = surLEchelle(saisie.probabilite(), "probabilité", seuils.getEchelle());
        int gravite = surLEchelle(saisie.gravite(), "gravité", seuils.getEchelle());
        int score = probabilite * gravite;

        CotationRisque cotation = CotationRisque.builder()
                .risqueId(risque.getId())
                .type(saisie.type())
                .probabilite(probabilite)
                .gravite(gravite)
                .score(score)
                .niveau(seuils.niveau(score))
                .commentaire(texte(saisie.commentaire()))
                .build();
        cotation.setDirectionId(risque.getDirectionId());
        cotations.save(cotation);

        Map<String, Object> avant = risque.releve();
        risque.noterScore(saisie.type(), score);
        if (saisie.type() == TypeCotation.ACTUELLE) {
            risque.setActuelleCoteeLe(Instant.now());
        }
        Risque cote = depot.save(risque);
        journal.modifications(objet(cote), avant, cote.releve());
        declarerLesFaits(cote, seuils);
        return versDto(cote, seuils);
    }

    @Transactional(readOnly = true)
    public List<CotationDto> cotations(UUID id) {
        Risque risque = deLaDirection(id);
        return cotations.findAllByRisqueIdOrderByCreatedAtDesc(risque.getId()).stream().map(CotationDto::de).toList();
    }

    /**
     * Ce que le moteur dit du risque après une décision (rappel du circuit).
     *
     * <p>En cours, le statut devient l'état de l'étape atteinte, et le titulaire est redésigné :
     * le pilote au suivi, le responsable aux étapes qui lui reviennent. Terminé, l'issue se lit au
     * code de la transition jouée. Sans jeton : la direction est celle de la fiche.</p>
     *
     * @param etat     l'état de l'étape atteinte ({@code etatCode} du rappel)
     * @param decision le code de la transition franchie
     */
    @Transactional
    public void surDecisionDuCircuit(UUID id, String statutDuCircuit, String etat, String decision, String commentaire) {
        Risque risque = depot.findById(id).orElse(null);
        if (risque == null) {
            log.warn("Rappel du circuit pour un risque inconnu : {}.", id);
            return;
        }
        StatutRisque avant = risque.getStatut();
        ReglagesRisques seuils = reglages.deLaDirection(risque.getDirectionId());
        StatutRisque apres = EN_COURS.equalsIgnoreCase(statutDuCircuit)
                ? statutDeLEtape(etat)
                : issue(decision, statutDuCircuit);
        if (apres == null) {
            log.warn("Risque {} : état « {} » ({}) sans statut correspondant, fiche inchangée.",
                    risque.getReference(), etat, statutDuCircuit);
            return;
        }
        risque.setStatut(apres);
        risque.setDateProchaineRevue(apres == StatutRisque.SOUS_SURVEILLANCE ? prochaineRevue(risque, seuils) : null);
        boolean reevaluationOuverte = apres == StatutRisque.A_REEVALUER && avant != apres;
        if (reevaluationOuverte) {
            // La revue se conclura sur une criticité actuelle cotée à partir de maintenant.
            risque.setReevaluationOuverteLe(Instant.now());
        }
        Risque enregistre = depot.save(risque);
        if (avant != apres) {
            journal.action(objet(enregistre), actionDuJournal(apres), "statut", avant,
                    commentaire == null || commentaire.isBlank() ? apres : apres + " — " + commentaire.strip());
        }
        String titulaire = titulaireAttendu(enregistre);
        if (titulaire != null && avant != apres) {
            circuit.designerTitulaire(enregistre.getId(), titulaire);
        }
        if (apres == StatutRisque.EN_TRAITEMENT && avant != apres) {
            // Le traitement est validé : les actions proposées deviennent exécutoires.
            circuit.engagerLesPlans(enregistre);
        }
        if (reevaluationOuverte) {
            declarerLesFaits(enregistre, seuils);
        }
    }

    /**
     * Rouvre un risque sous surveillance ou clos, à la demande du gestionnaire des risques
     * (réponses n° 10 et C10). Le motif est obligatoire et passe au journal.
     *
     * <p>Une revue commence : une nouvelle instance du circuit de revue s'ouvre à la réévaluation,
     * confiée au responsable. Un risque rejeté ne se rouvre pas : il n'a jamais été reconnu.</p>
     */
    @Transactional
    public RisqueDto rouvrir(UUID id, ReouvertureSaisie saisie) {
        Risque risque = deLaDirection(id);
        if (!perm.detient(PermissionsRisques.GESTION)) {
            throw new BusinessException("Seul le gestionnaire des risques rouvre un risque.", HttpStatus.FORBIDDEN);
        }
        String motif = saisie == null ? null : texte(saisie.motif());
        if (motif == null) {
            throw refus("Le motif de la réouverture est obligatoire.");
        }
        if (risque.getStatut() != StatutRisque.SOUS_SURVEILLANCE && risque.getStatut() != StatutRisque.CLOS) {
            throw new BusinessException("Le risque " + risque.getReference() + " est "
                    + risque.getStatut().libelle().toLowerCase() + " : seul un risque sous surveillance ou clos se rouvre.",
                    HttpStatus.CONFLICT);
        }
        ReglagesRisques seuils = reglages.deLaDirection(risque.getDirectionId());
        return versDto(ouvrirUneRevue(risque, borne(motif, ELEMENT_MAX, "Le motif"), seuils), seuils);
    }

    /**
     * Rouvre un risque sous surveillance dont la revue est échue (ronde des revues). Sans effet si,
     * entre-temps, le risque a changé de statut ou de date de revue : la ronde peut se rejouer.
     *
     * @return vrai si une revue a été ouverte
     */
    @Transactional
    public boolean rouvrirSiRevueEchue(UUID id, LocalDate jour) {
        Risque risque = depot.findById(id).orElse(null);
        if (risque == null || risque.isArchive() || risque.getStatut() != StatutRisque.SOUS_SURVEILLANCE
                || risque.getDateProchaineRevue() == null || risque.getDateProchaineRevue().isAfter(jour)) {
            return false;
        }
        ouvrirUneRevue(risque, MOTIF_REVUE_ECHUE + " (" + risque.getDateProchaineRevue() + ")",
                reglages.deLaDirection(risque.getDirectionId()));
        return true;
    }

    /** Les risques dont la revue est échue ce jour-là, à rouvrir par la ronde. */
    @Transactional(readOnly = true)
    public List<UUID> revuesEchues(LocalDate jour) {
        return depot.findAllByStatutAndArchiveFalseAndDateProchaineRevueLessThanEqual(StatutRisque.SOUS_SURVEILLANCE, jour)
                .stream().map(Risque::getId).toList();
    }

    /**
     * Ouvre le circuit de revue et met la fiche à réévaluer. Les faits de l'instance précédente ne
     * valent pas pour la nouvelle, qui n'en porte aucun : ils sont tous redéclarés.
     */
    private Risque ouvrirUneRevue(Risque risque, String motif, ReglagesRisques seuils) {
        StatutRisque avant = risque.getStatut();
        circuit.ouvrirLaRevue(risque);
        risque.setStatut(StatutRisque.A_REEVALUER);
        risque.setDateProchaineRevue(null);
        risque.setReevaluationOuverteLe(Instant.now());
        risque.setFaits(null);
        Risque rouvert = depot.save(risque);
        journal.action(objet(rouvert), ActionJournal.REOUVERTURE, "statut", avant,
                StatutRisque.A_REEVALUER + " — " + motif);
        declarerLesFaits(rouvert, seuils);
        return rouvert;
    }

    /**
     * Le relevé des plans d'action du risque, publié par amelioration-service.
     *
     * <p>Un relevé plus ancien que celui déjà appliqué est écarté : le courtier peut livrer dans le
     * désordre, et un compte attardé rouvrirait — ou refermerait — à tort la fin du traitement.</p>
     */
    @Transactional
    public void surAvancementDesPlans(UUID id, int total, int soldes, java.time.Instant calculeLe) {
        Risque risque = depot.findById(id).orElse(null);
        if (risque == null) {
            log.warn("Avancement des plans d'un risque inconnu : {}.", id);
            return;
        }
        if (calculeLe != null && risque.getPlansRelevesLe() != null && calculeLe.isBefore(risque.getPlansRelevesLe())) {
            log.debug("Risque {} : relevé des plans attardé ({}), écarté.", risque.getReference(), calculeLe);
            return;
        }
        risque.setPlansTotal(Math.max(0, total));
        risque.setPlansSoldes(Math.max(0, Math.min(soldes, total)));
        risque.setPlansRelevesLe(calculeLe);
        Risque enregistre = depot.save(risque);
        declarerLesFaits(enregistre, reglages.deLaDirection(enregistre.getDirectionId()));
    }

    /** L'état de l'étape, s'il nomme un statut du risque. */
    static StatutRisque statutDeLEtape(String etat) {
        if (etat == null) {
            return null;
        }
        try {
            return StatutRisque.valueOf(etat.strip().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** L'issue d'un circuit terminé : par la transition jouée, à défaut par la nature de la décision. */
    static StatutRisque issue(String decision, String statutDuCircuit) {
        String code = decision == null ? "" : decision.strip().toUpperCase();
        switch (code) {
            case "ACCEPTER_LE_RISQUE", "METTRE_SOUS_SURVEILLANCE":
                return StatutRisque.SOUS_SURVEILLANCE;
            case "REJETER_LE_RISQUE":
                return StatutRisque.REJETE;
            case "CLORE_LE_RISQUE":
                return StatutRisque.CLOS;
            default:
                break;
        }
        String statut = statutDuCircuit == null ? "" : statutDuCircuit.strip().toUpperCase();
        return switch (statut) {
            case "REJECTED" -> StatutRisque.REJETE;
            case "CLOSED" -> StatutRisque.CLOS;
            case "APPROVED" -> StatutRisque.SOUS_SURVEILLANCE;
            default -> null;
        };
    }

    /** Qui doit tenir l'étape où se trouve le risque : le pilote au suivi, le responsable ailleurs ; personne sinon. */
    static String titulaireAttendu(Risque r) {
        return switch (r.getStatut()) {
            case EN_SUIVI -> r.getPiloteId();
            case EN_ANALYSE, EN_TRAITEMENT, A_REEVALUER -> r.getResponsableId();
            default -> null;
        };
    }

    private static LocalDate prochaineRevue(Risque r, ReglagesRisques seuils) {
        Integer score = r.scoreCourant();
        NiveauCriticite niveau = score == null ? NiveauCriticite.FAIBLE : seuils.niveau(score);
        return LocalDate.now().plusMonths(seuils.revueMois(niveau));
    }

    private static ActionJournal actionDuJournal(StatutRisque statut) {
        return switch (statut) {
            case EN_ANALYSE -> ActionJournal.SOUMISSION;
            case REJETE -> ActionJournal.REJET;
            case EN_TRAITEMENT, SOUS_SURVEILLANCE, CLOS -> ActionJournal.VALIDATION;
            default -> ActionJournal.MODIFICATION;
        };
    }

    /** Déclare au moteur les faits qui ont changé depuis la dernière déclaration. */
    private void declarerLesFaits(Risque risque, ReglagesRisques seuils) {
        Map<FaitsDuRisque, Boolean> faits = FaitsDuRisque.etablir(risque, seuils);
        Set<String> dejaEtablis = FaitsDuRisque.lire(risque.getFaits());
        faits.forEach((fait, etabli) -> {
            if (etabli != dejaEtablis.contains(fait.name())) {
                circuit.declarer(risque.getId(), fait.name(), etabli);
            }
        });
        String ecrits = FaitsDuRisque.ecrire(faits);
        if (!ecrits.equals(risque.getFaits() == null ? "" : risque.getFaits())) {
            risque.setFaits(ecrits);
            depot.save(risque);
        }
    }

    /** Le risque, s'il est de la direction de l'appelant ; sinon introuvable. */
    Risque deLaDirection(UUID id) {
        UUID directionId = DirectionCourante.exiger();
        return depot.findById(id)
                .filter(r -> directionId.equals(r.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Aucun risque ne porte cet identifiant : " + id, HttpStatus.NOT_FOUND));
    }

    private void exigerDePouvoirModifier(Risque risque) {
        if (risque.getStatut().termine()) {
            throw new BusinessException("Le risque " + risque.getReference() + " est "
                    + risque.getStatut().libelle().toLowerCase() + " : sa fiche ne se modifie plus.", HttpStatus.CONFLICT);
        }
        String moi = SecurityUtils.getCurrentUserId();
        boolean responsable = moi != null && moi.equals(risque.getResponsableId());
        boolean declarant = moi != null && moi.equals(risque.getCreatedById()) && risque.getStatut() == StatutRisque.BROUILLON;
        if (!responsable && !declarant && !perm.detient(PermissionsRisques.GESTION)) {
            throw new BusinessException("Seuls le responsable du risque, son déclarant tant qu'il est au brouillon, "
                    + "et le gestionnaire des risques modifient cette fiche.", HttpStatus.FORBIDDEN);
        }
    }

    private void recopier(RisqueSaisie saisie, Risque cible) {
        if (saisie == null) {
            throw refus("La fiche risque est obligatoire.");
        }
        String intitule = texte(saisie.intitule());
        if (intitule == null || intitule.length() < INTITULE_MIN) {
            throw refus("L'intitulé est obligatoire (5 caractères minimum).");
        }
        if (saisie.processusId() == null) {
            throw refus("Le processus du risque est obligatoire.");
        }
        if (!saisie.processusId().equals(cible.getProcessusId())) {
            StructureDto structure = processusDeLaDirection(saisie.processusId());
            cible.setProcessusId(structure.getId());
            cible.setProcessusLibelle(structure.getLibelleLong() != null ? structure.getLibelleLong() : structure.getLibelleCourt());
        }
        cible.setIntitule(borne(intitule, TEXTE_COURT_MAX, "L'intitulé"));
        cible.setEvenementRedoute(texte(saisie.evenementRedoute()));
        cible.setCategorie(borne(texte(saisie.categorie()), CATEGORIE_MAX, "La catégorie"));
        cible.setSource(saisie.source());
        cible.setResponsableId(texte(saisie.responsableId()));
        cible.setResponsableNom(cible.getResponsableId() == null ? null : texte(saisie.responsableNom()));
        cible.setPiloteId(texte(saisie.piloteId()));
        cible.setPiloteNom(cible.getPiloteId() == null ? null : texte(saisie.piloteNom()));
        cible.setActivite(borne(texte(saisie.activite()), TEXTE_COURT_MAX, "L'activité"));
        cible.setPerimetre(borne(texte(saisie.perimetre()), TEXTE_COURT_MAX, "Le périmètre"));
        cible.setObjectifsImpactes(texte(saisie.objectifsImpactes()));
        cible.setOptionTraitement(saisie.optionTraitement());
        cible.setJustificationTraitement(texte(saisie.justificationTraitement()));
        cible.getCauses().clear();
        cible.getCauses().addAll(elements(saisie.causes(), "Une cause"));
        cible.getConsequences().clear();
        cible.getConsequences().addAll(elements(saisie.consequences(), "Une conséquence"));
    }

    /** Une structure SERVICE du référentiel, rattachée à la direction de l'appelant. */
    private StructureDto processusDeLaDirection(UUID processusId) {
        StructureDto structure = processus.processusANommer(processusId);
        if (!Objects.equals(processus.directionDe(structure), processus.maDirection())) {
            throw refus("Ce processus n'appartient pas à votre direction.");
        }
        return structure;
    }

    /** Le pilote nommé du processus, s'il n'y en a qu'un ; sans pilote nommé, la fiche reste sans pilote. */
    private void proposerLePilote(Risque risque) {
        try {
            List<DestinataireDto> pilotes = habilitations.equipeOuVide(risque.getProcessusId()).pilotes();
            if (pilotes.size() == 1) {
                risque.setPiloteId(pilotes.get(0).getUserId());
                risque.setPiloteNom(pilotes.get(0).getNomComplet());
            }
        } catch (RuntimeException e) {
            log.warn("Pilote du processus {} non proposé : {}.", risque.getProcessusId(), e.getMessage());
        }
    }

    /** Ce qui manque pour soumettre le risque (réponse n° 16). */
    static List<String> manquants(Risque r) {
        List<String> manquants = new ArrayList<>();
        if (r.getEvenementRedoute() == null) {
            manquants.add("Événement redouté");
        }
        if (r.getCategorie() == null) {
            manquants.add("Catégorie");
        }
        if (r.getSource() == null) {
            manquants.add("Source");
        }
        if (r.getResponsableId() == null) {
            manquants.add("Responsable");
        }
        return manquants;
    }

    static Journal.Objet objet(Risque r) {
        return new Journal.Objet(ENTITE, r.getId(), r.getReference(), r.getProcessusId(), r.getDirectionId());
    }

    static RisqueResumeDto resume(Risque r, ReglagesRisques seuils) {
        return new RisqueResumeDto(r.getId(), r.getReference(), r.getIntitule(), r.getProcessusId(),
                r.getProcessusLibelle(), ValeurDto.de(r.getStatut()), r.getResponsableNom(),
                CriticiteDto.de(r.scoreCourant(), seuils), CriticiteDto.de(r.getScoreCible(), seuils), r.isArchive());
    }

    private static RisqueDto versDto(Risque r, ReglagesRisques seuils) {
        return new RisqueDto(r.getId(), r.getReference(), r.getIntitule(), r.getEvenementRedoute(), r.getProcessusId(),
                r.getProcessusLibelle(), r.getCategorie(), ValeurDto.de(r.getSource()), r.getResponsableId(),
                r.getResponsableNom(), r.getPiloteId(), r.getPiloteNom(), r.getActivite(), r.getPerimetre(),
                r.getObjectifsImpactes(), List.copyOf(r.getCauses()), List.copyOf(r.getConsequences()),
                ValeurDto.de(r.getStatut()), ValeurDto.de(r.getOptionTraitement()), r.getJustificationTraitement(),
                r.isArchive(), r.getDateProchaineRevue(), CriticiteDto.de(r.getScoreBrut(), seuils), CriticiteDto.de(r.getScoreActuel(), seuils),
                CriticiteDto.de(r.getScoreCible(), seuils), CriticiteDto.de(r.scoreCourant(), seuils),
                r.getPlansTotal(), r.getPlansSoldes(), manquants(r),
                r.getCurrentUserfullName(), r.getCreatedAt(), r.getVersion());
    }

    private static int surLEchelle(Integer valeur, String axe, int echelle) {
        if (valeur == null || valeur < 1 || valeur > echelle) {
            throw refus("La " + axe + " va de 1 à " + echelle + ".");
        }
        return valeur;
    }

    private static List<String> elements(List<String> saisis, String nature) {
        if (saisis == null) {
            return List.of();
        }
        List<String> retenus = saisis.stream().map(RisqueService::texte).filter(Objects::nonNull).toList();
        retenus.forEach(e -> borne(e, ELEMENT_MAX, nature));
        return retenus;
    }

    private static String borne(String valeur, int max, String champ) {
        if (valeur != null && valeur.length() > max) {
            throw refus(champ + " tient en " + max + " caractères.");
        }
        return valeur;
    }

    private static String texte(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.strip();
    }

    private static BusinessException refus(String message) {
        return new BusinessException(message, HttpStatus.BAD_REQUEST);
    }
}
