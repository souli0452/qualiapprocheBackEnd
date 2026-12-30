package com.qualiapproche.planification.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.messagerie.RisqueLieModifie;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.planification.dto.CotationDto;
import com.qualiapproche.planification.dto.CotationSaisie;
import com.qualiapproche.planification.dto.CoteDuRisque;
import com.qualiapproche.planification.dto.CriticiteDto;
import com.qualiapproche.planification.dto.Evaluation;
import com.qualiapproche.planification.dto.FiltreRisques;
import com.qualiapproche.planification.dto.JournalDto;
import com.qualiapproche.planification.dto.MoyenMaitriseDto;
import com.qualiapproche.planification.dto.PerimetreDto;
import com.qualiapproche.planification.dto.ReglagesRisquesModifies;
import com.qualiapproche.planification.dto.ReouvertureSaisie;
import com.qualiapproche.planification.dto.RisqueDto;
import com.qualiapproche.planification.dto.RisqueResumeDto;
import com.qualiapproche.planification.dto.RisqueSaisie;
import com.qualiapproche.planification.dto.ValeurDto;
import com.qualiapproche.planification.entities.CotationRisque;
import com.qualiapproche.planification.entities.ReglagesRisques;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.ActionJournal;
import com.qualiapproche.planification.enumeration.NiveauCriticite;
import com.qualiapproche.planification.enumeration.RegleCalcul;
import com.qualiapproche.planification.enumeration.StatutRisque;
import com.qualiapproche.planification.enumeration.TypeCotation;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import com.qualiapproche.planification.numerotation.NumerotationDesRisques;
import com.qualiapproche.planification.repository.CotationRisqueRepository;
import com.qualiapproche.planification.repository.JournalPilotageRepository;
import com.qualiapproche.planification.repository.MoyenMaitriseRepository;
import com.qualiapproche.planification.repository.RisqueRepository;
import com.qualiapproche.planification.repository.RisqueSpecification;
import com.qualiapproche.planification.utils.PermissionsRisques;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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
import java.util.stream.Collectors;

/**
 * Le registre des risques : la fiche et ses cotations.
 *
 * <p>Ce service ne fait pas avancer un risque dans son cycle de vie : le circuit du moteur s'en
 * charge (réponse C3). Un risque créé ici ouvre son circuit à l'identification ; chaque décision
 * revient par {@link #surDecisionDuCircuit}, qui recopie le statut de l'étape atteinte. Après
 * chaque modification, les faits de la fiche sont déclarés au moteur : ce sont eux qui ouvrent
 * les actions du circuit (soumettre, proposer à la validation, traiter, accepter…).</p>
 *
 * <p>Le registre se lit dans toute la direction avec {@code RSK_READ}. La fiche se modifie par
 * son responsable, par son déclarant tant qu'elle est au brouillon, et par le gestionnaire des
 * risques ({@code RSK_MANAGE}) ; plus du tout une fois close, rejetée ou archivée.</p>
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
    private static final int ELEMENT_MAX = 500;
    private static final String REFUSER_LA_RESPONSABILITE = "REFUSER_LA_RESPONSABILITE";
    private static final String REAFFECTER_LE_RISQUE = "REAFFECTER_LE_RISQUE";
    static final String MOTIF_REVUE_ECHUE = "Revue périodique échue";

    private final RisqueRepository depot;
    private final CotationRisqueRepository cotations;
    private final ReglagesRisquesService reglages;
    private final ProcessusService processus;
    private final Habilitations habilitations;
    private final NumerotationDesRisques numerotation;
    private final Journal journal;
    private final JournalPilotageRepository historique;
    private final PermissionChecker perm;
    private final CircuitDesRisques circuit;
    private final MoyenMaitriseRepository moyens;
    private final CategorieService categories;
    private final PersonnesDeLaDirection personnes;
    private final PerimetreService perimetres;
    private final EngagementDesActions engagement;
    private final AnnonceAuxEnjeux annonces;

    /** Le registre de la direction, d'un processus et d'un statut si on les précise ; les archivés sur demande. */
    @Transactional(readOnly = true)
    public List<RisqueResumeDto> registre(UUID processusId, StatutRisque statut, boolean archives) {
        return registre(FiltreRisques.duProcessus(processusId, statut, archives));
    }

    /** Le registre filtré : par processus, statut, catégorie, niveau, case de la matrice ou appétence. */
    @Transactional(readOnly = true)
    public List<RisqueResumeDto> registre(FiltreRisques filtre) {
        ReglagesRisques seuils = reglages.deLaDirection(DirectionCourante.exiger());
        return resumes(selection(filtre), seuils);
    }

    /** Le registre paginé en base : mêmes filtres que {@link #registre(FiltreRisques)}, tri et bornes en SQL. */
    @Transactional(readOnly = true)
    public Page<RisqueResumeDto> registre(FiltreRisques filtre, Pageable pageable) {
        UUID directionId = DirectionCourante.exiger();
        ReglagesRisques seuils = reglages.deLaDirection(directionId);
        FiltreRisques f = filtre == null ? FiltreRisques.aucun() : filtre;
        Page<Risque> page = depot.findAll(RisqueSpecification.de(directionId, f, seuils),
                Filtres.ordonnee(pageable, Sort.by(Sort.Direction.DESC, "reference"), CHAMPS_TRIABLES));
        Map<UUID, String> codes = processus.sigles(
                page.getContent().stream().map(Risque::getProcessusId).collect(Collectors.toSet()));
        return page.map(r -> resume(r, seuils, codes));
    }

    /** Les champs sur lesquels le tri se laisse demander ; les autres se replient sur la référence descendante. */
    private static final Set<String> CHAMPS_TRIABLES = Set.of("reference", "intitule", "statut", "responsableNom",
            "dateEcheanceTraitement", "dateProchaineRevue", "categorie", "processusLibelle");

    /** Les fiches de la direction de l'appelant que ces filtres retiennent, de la plus récente à la plus ancienne. */
    @Transactional(readOnly = true)
    public List<Risque> selection(FiltreRisques filtre) {
        UUID directionId = DirectionCourante.exiger();
        FiltreRisques f = filtre == null ? FiltreRisques.aucun() : filtre;
        List<Risque> risques = f.processusId() == null
                ? depot.findAllByDirectionIdOrderByReferenceDesc(directionId)
                : depot.findAllByDirectionIdAndProcessusIdOrderByReferenceDesc(directionId, f.processusId());
        ReglagesRisques seuils = reglages.deLaDirection(directionId);
        Set<UUID> retenues = f.categorieId() == null ? null : categories.etSesSousCategories(f.categorieId());
        return risques.stream().filter(r -> f.retient(r, seuils, retenues)).toList();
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
        int probabilite = surLEchelle(saisie.probabilite(), "probabilité", seuils.getEchelleProbabilite());
        int gravite = surLEchelle(saisie.gravite(), "gravité", seuils.getEchelleGravite());
        Integer maitrise = maitrise(saisie, seuils);
        Evaluation evaluation = seuils.evaluer(probabilite, gravite, maitrise);
        int score = evaluation.score();
        String commentaire = texte(saisie.commentaire());
        verifierCoherenceDesCotations(risque, saisie.type(), score, commentaire);

        CotationRisque cotation = CotationRisque.builder()
                .risqueId(risque.getId())
                .type(saisie.type())
                .probabilite(probabilite)
                .gravite(gravite)
                .score(score)
                .niveau(evaluation.niveau())
                .commentaire(commentaire)
                .maitrise(maitrise)
                .coefficientMaitrise(maitrise == null ? null : seuils.coefficient(maitrise))
                .regleCalcul(seuils.getRegleCalcul())
                .echelleProbabilite(seuils.getEchelleProbabilite())
                .echelleGravite(seuils.getEchelleGravite())
                .versionReglages(seuils.getVersion())
                .build();
        cotation.setDirectionId(risque.getDirectionId());
        cotations.save(cotation);

        boolean etaitCritique = critique(risque, seuils);
        Map<String, Object> avant = risque.releve();
        risque.noter(saisie.type(), probabilite, gravite, maitrise, score);
        if (saisie.type() == TypeCotation.ACTUELLE) {
            risque.setActuelleCoteeLe(Instant.now());
        }
        Risque cote = depot.save(risque);
        journal.modifications(objet(cote), avant, cote.releve());
        declarerLesFaits(cote, seuils);
        if (!etaitCritique && critique(cote, seuils)) {
            annonces.risque(cote, RisqueLieModifie.Evenement.CRITIQUE);
        }
        return versDto(cote, seuils);
    }

    private static boolean critique(Risque risque, ReglagesRisques seuils) {
        Evaluation evaluation = seuils.evaluer(risque.coteCourante());
        return evaluation != null && evaluation.niveau() == NiveauCriticite.CRITIQUE;
    }

    @Transactional(readOnly = true)
    public List<CotationDto> cotations(UUID id) {
        Risque risque = deLaDirection(id);
        return cotations.findAllByRisqueIdOrderByCreatedAtDesc(risque.getId()).stream().map(CotationDto::de).toList();
    }

    @Transactional(readOnly = true)
    public List<JournalDto> historique(UUID id) {
        Risque risque = deLaDirection(id);
        return historique.findAllByDirectionIdAndEntiteIdOrderByCreatedAtDesc(risque.getDirectionId(), risque.getId())
                .stream().map(JournalDto::de).toList();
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
     * @param champs   les valeurs saisies sur la transition, indexées par nom : responsableId
     */
    @Transactional
    public void surDecisionDuCircuit(UUID id, String statutDuCircuit, String etat, String decision, String commentaire,
                                     Map<String, Object> champs) {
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
        if (apres == StatutRisque.EN_TRAITEMENT && avant != apres) {
            risque.setDateEcheanceTraitement(echeanceTraitement(risque, seuils, LocalDate.now()));
        } else if (apres != StatutRisque.EN_TRAITEMENT) {
            risque.setDateEcheanceTraitement(null);
        }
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
        if (apres == StatutRisque.CLOS && avant != apres) {
            annonces.risque(enregistre, RisqueLieModifie.Evenement.CLOS);
        }
        String titulaire = titulaireAttendu(enregistre);
        if (titulaire != null && avant != apres) {
            circuit.designerTitulaire(enregistre.getId(), titulaire);
        }
        if (apres == StatutRisque.EN_TRAITEMENT && avant != apres) {
            // Le traitement est validé : les actions proposées deviennent exécutoires.
            engagement.duRisque(enregistre);
        }
        if (reevaluationOuverte) {
            declarerLesFaits(enregistre, seuils);
        }
        if (REFUSER_LA_RESPONSABILITE.equals(decision)) {
            // Le statut ne change pas : sans cette ligne, le journal ne dirait rien du refus.
            journal.action(objet(enregistre), ActionJournal.RENVOI, "responsable", enregistre.getResponsableNom(),
                    commentaire == null || commentaire.isBlank() ? "Responsabilité refusée"
                            : "Responsabilité refusée — " + commentaire.strip());
        } else if (REAFFECTER_LE_RISQUE.equals(decision)) {
            changerDeResponsable(enregistre, champs == null ? null : champs.get("responsableId"), seuils);
        }
    }

    /**
     * Inscrit sur la fiche le responsable que le responsable qualité vient de désigner dans le
     * circuit. Le moteur l'a déjà fait titulaire de l'étape : il n'y a que la fiche à accorder.
     */
    private void changerDeResponsable(Risque risque, Object designe, ReglagesRisques seuils) {
        String nouveau = designe == null ? null : texte(designe.toString());
        if (nouveau == null) {
            log.warn("Risque {} réaffecté sans que le nouveau responsable soit nommé, fiche inchangée.",
                    risque.getReference());
            return;
        }
        if (nouveau.equals(risque.getResponsableId())) {
            return;
        }
        Map<String, Object> avant = risque.releve();
        risque.setResponsableId(nouveau);
        risque.setResponsableNom(personnes.nomOuRien(nouveau));
        Risque reaffecte = depot.save(risque);
        journal.modifications(objet(reaffecte), avant, reaffecte.releve());
        declarerLesFaits(reaffecte, seuils);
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
        exigerGestion();
        if (risque.isArchive()) {
            throw new BusinessException("Un risque archivé doit être désarchivé avant de pouvoir être rouvert.",
                    HttpStatus.CONFLICT);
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

    @Transactional
    public RisqueDto archiver(UUID id) {
        Risque risque = deLaDirection(id);
        exigerGestion();
        if (risque.isArchive()) {
            return versDto(risque, reglages.deLaDirection(risque.getDirectionId()));
        }
        if (risque.getStatut() != StatutRisque.SOUS_SURVEILLANCE && !risque.getStatut().termine()) {
            throw new BusinessException("Seul un risque sous surveillance, clos ou rejeté peut être archivé.",
                    HttpStatus.CONFLICT);
        }
        risque.setArchive(true);
        Risque archive = depot.save(risque);
        journal.action(objet(archive), ActionJournal.ARCHIVAGE, "archive", false, true);
        return versDto(archive, reglages.deLaDirection(archive.getDirectionId()));
    }

    @Transactional
    public RisqueDto desarchiver(UUID id) {
        Risque risque = deLaDirection(id);
        exigerGestion();
        if (!risque.isArchive()) {
            return versDto(risque, reglages.deLaDirection(risque.getDirectionId()));
        }
        risque.setArchive(false);
        Risque desarchive = depot.save(risque);
        journal.action(objet(desarchive), ActionJournal.DESARCHIVAGE, "archive", true, false);
        return versDto(desarchive, reglages.deLaDirection(desarchive.getDirectionId()));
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

    /**
     * La réévaluation demandée depuis une alerte de surveillance (UC-26, UC-32), par le responsable
     * du risque ou le gestionnaire : l'alerte a déjà vérifié qui la demande.
     *
     * <p>Réponse n° 27 : un risque sous surveillance est rouvert en réévaluation ; un risque déjà
     * dans son circuit garde son statut, l'alerte suffisant à prévenir son responsable. Un risque
     * clos, rejeté ou archivé ne se rouvre pas ainsi : sa réouverture revient au gestionnaire des
     * risques, avec son propre motif. Le refus annule la demande, et l'alerte reste ouverte.</p>
     *
     * @return vrai si une revue a été ouverte
     */
    @Transactional
    public boolean rouvrirSurAlerte(UUID id, String motif) {
        Risque risque = deLaDirection(id);
        if (risque.isArchive() || risque.getStatut().termine()) {
            throw new BusinessException("Le risque " + risque.getReference() + " est "
                    + (risque.isArchive() ? "archivé" : risque.getStatut().libelle().toLowerCase())
                    + " : seul le gestionnaire des risques peut le rouvrir. Classez l'alerte ou adressez-vous à lui.",
                    HttpStatus.CONFLICT);
        }
        if (risque.getStatut() != StatutRisque.SOUS_SURVEILLANCE) {
            return false;
        }
        String raison = texte(motif);
        ouvrirUneRevue(risque, borne(raison == null ? "Réévaluation demandée depuis une alerte" : raison,
                ELEMENT_MAX, "Le motif"), reglages.deLaDirection(risque.getDirectionId()));
        return true;
    }

    /**
     * Le paramétrage de la direction a changé (UC-03) : les cotations des fiches sont projetées sur
     * les nouvelles échelles et recalculées selon la règle, puis les faits redéclarés au moteur,
     * car l'appétence et la cible se lisent sur le nouveau classement. L'historique des cotations,
     * lui, garde ses échelles d'origine. Synchrone : un échec annule la modification du paramétrage.
     */
    @EventListener
    @Transactional
    public void surReglagesModifies(ReglagesRisquesModifies modifies) {
        ReglagesRisques seuils = reglages.deLaDirection(modifies.directionId());
        int reclasses = 0;
        for (Risque risque : depot.findAllByDirectionIdOrderByReferenceDesc(modifies.directionId())) {
            Map<String, Object> avant = risque.releve();
            if (projeter(risque, modifies, seuils)) {
                reclasses++;
                Risque projete = depot.save(risque);
                journal.modifications(objet(projete), avant, projete.releve());
            }
            if (!risque.isArchive() && !risque.getStatut().termine()) {
                declarerLesFaits(risque, seuils);
            }
        }
        log.info("Paramétrage des risques de la direction {} modifié : {} fiche(s) recotée(s).",
                modifies.directionId(), reclasses);
    }

    /** Projette les trois cotations de la fiche ; vrai si l'une d'elles a changé. */
    private static boolean projeter(Risque risque, ReglagesRisquesModifies avant, ReglagesRisques seuils) {
        boolean change = false;
        for (TypeCotation type : TypeCotation.values()) {
            CoteDuRisque cote = risque.cote(type);
            if (cote == null || cote.probabilite() == null || cote.gravite() == null) {
                continue;
            }
            int probabilite = ParametrageParDefaut.projeter(cote.probabilite(), avant.echelleProbabilite(),
                    seuils.getEchelleProbabilite());
            int gravite = ParametrageParDefaut.projeter(cote.gravite(), avant.echelleGravite(), seuils.getEchelleGravite());
            Integer maitrise = cote.maitrise() == null ? null
                    : ParametrageParDefaut.projeter(cote.maitrise(), avant.niveauxMaitrise(), seuils.getNiveauxMaitrise().size());
            int score = seuils.score(probabilite, gravite, maitrise);
            if (probabilite != cote.probabilite() || gravite != cote.gravite()
                    || !Objects.equals(maitrise, cote.maitrise()) || score != cote.score()) {
                risque.noter(type, probabilite, gravite, maitrise, score);
                change = true;
            }
        }
        return change;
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
        circuit.annoncerLaRevue(rouvert.getId(), motif);
        annonces.risque(rouvert, RisqueLieModifie.Evenement.ROUVERT);
        return rouvert;
    }

    /** Le compte des actions du risque a changé : les faits de son circuit s'en déduisent. */
    @Transactional
    public void surAvancementDesPlans(UUID id, int total, int soldes) {
        Risque risque = depot.findById(id).orElse(null);
        if (risque == null) {
            log.warn("Avancement des actions d'un risque inconnu : {}.", id);
            return;
        }
        risque.setPlansTotal(total);
        risque.setPlansSoldes(soldes);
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
        Evaluation courante = seuils.evaluer(r.coteCourante());
        NiveauCriticite niveau = courante == null ? NiveauCriticite.FAIBLE : courante.niveau();
        return LocalDate.now().plusMonths(seuils.revueMois(niveau));
    }

    /** Le délai court à partir de la validation ; la cotation ultérieure ne le déplace plus. */
    private static LocalDate echeanceTraitement(Risque r, ReglagesRisques seuils, LocalDate ouverture) {
        Evaluation courante = seuils.evaluer(r.coteCourante());
        Integer delai = courante == null ? null : seuils.delaiTraitementJours(courante.niveau());
        return delai == null ? null : ouverture.plusDays(delai);
    }

    /**
     * Le rang de maîtrise de la cotation : sans objet pour la brute (le risque inhérent), exigé
     * pour l'actuelle et la cible quand la règle de calcul en tient compte.
     */
    private static Integer maitrise(CotationSaisie saisie, ReglagesRisques seuils) {
        if (saisie.type() == TypeCotation.BRUTE) {
            return null;
        }
        int niveaux = seuils.getNiveauxMaitrise().size();
        if (saisie.maitrise() == null) {
            if (seuils.getRegleCalcul() == RegleCalcul.PRODUIT_MAITRISE) {
                throw refus("La règle de calcul tient compte de la maîtrise : choisissez le niveau de maîtrise "
                        + "des moyens existants.");
            }
            return null;
        }
        if (saisie.maitrise() < 1 || saisie.maitrise() > niveaux) {
            throw refus("Le niveau de maîtrise va de 1 à " + niveaux + ".");
        }
        return saisie.maitrise();
    }

    public static boolean traitementEnRetard(Risque r) {
        return r.getStatut() == StatutRisque.EN_TRAITEMENT && r.getDateEcheanceTraitement() != null
                && r.getDateEcheanceTraitement().isBefore(LocalDate.now());
    }

    private static ActionJournal actionDuJournal(StatutRisque statut) {
        return switch (statut) {
            case EN_ANALYSE -> ActionJournal.SOUMISSION;
            case REJETE -> ActionJournal.REJET;
            case EN_TRAITEMENT, SOUS_SURVEILLANCE, CLOS -> ActionJournal.VALIDATION;
            default -> ActionJournal.MODIFICATION;
        };
    }

    /** Décrit la fiche au moteur, et lui déclare les faits qui ont changé depuis la dernière déclaration. */
    private void declarerLesFaits(Risque risque, ReglagesRisques seuils) {
        circuit.decrire(risque.getId(), DescriptionDuRisque.de(risque, seuils));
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

    void exigerDePouvoirModifier(Risque risque) {
        if (risque.isArchive()) {
            throw new BusinessException("Le risque " + risque.getReference()
                    + " est archivé : désarchivez-le avant de le modifier.", HttpStatus.CONFLICT);
        }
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

    private void exigerGestion() {
        if (!perm.detient(PermissionsRisques.GESTION)) {
            throw new BusinessException("Cette action est réservée au gestionnaire des risques.", HttpStatus.FORBIDDEN);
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
        cible.setCategorie(categories.exigerPour(saisie.categorieId(), TypeElementRO.RISQUE, cible.getCategorieId()));
        cible.setCategorieId(saisie.categorieId());
        cible.setSource(saisie.source());
        cible.setResponsableId(texte(saisie.responsableId()));
        cible.setResponsableNom(nomOuAnnuaire(cible.getResponsableId(), saisie.responsableNom()));
        cible.setPiloteId(texte(saisie.piloteId()));
        cible.setPiloteNom(nomOuAnnuaire(cible.getPiloteId(), saisie.piloteNom()));
        cible.setActivite(borne(texte(saisie.activite()), TEXTE_COURT_MAX, "L'activité"));
        cible.setPerimetre(perimetres.exiger(saisie.perimetreId(),
                cible.getPerimetre() == null ? null : cible.getPerimetre().getId()));
        cible.setObjectifsImpactes(texte(saisie.objectifsImpactes()));
        cible.setOptionTraitement(saisie.optionTraitement());
        cible.setJustificationTraitement(texte(saisie.justificationTraitement()));
        cible.getCauses().clear();
        cible.getCauses().addAll(elements(saisie.causes(), "Une cause"));
        cible.getConsequences().clear();
        cible.getConsequences().addAll(elements(saisie.consequences(), "Une conséquence"));
    }

    /** Le nom saisi s'il y en a un, sinon celui que l'annuaire connaît ; rien sans identifiant. */
    private String nomOuAnnuaire(String utilisateurId, String nomSaisi) {
        if (utilisateurId == null) {
            return null;
        }
        String saisi = texte(nomSaisi);
        return saisi != null ? saisi : personnes.nomOuRien(utilisateurId);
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
        if (r.getCategorieId() == null) {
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

    public static RisqueResumeDto resume(Risque r, ReglagesRisques seuils) {
        return resume(r, seuils, Map.of());
    }

    /** Les lignes du registre : leurs codes processus se lisent en un seul appel au référentiel. */
    public List<RisqueResumeDto> resumes(List<Risque> liste, ReglagesRisques seuils) {
        Set<UUID> processusIds = liste.stream().map(Risque::getProcessusId).collect(Collectors.toSet());
        Map<UUID, String> codes = processus.sigles(processusIds);
        return liste.stream().map(r -> resume(r, seuils, codes)).toList();
    }

    static RisqueResumeDto resume(Risque r, ReglagesRisques seuils, Map<UUID, String> codesProcessus) {
        String chemin = r.getCategorie();
        String categorieLibelle = chemin;
        String sousCategorieLibelle = null;
        if (chemin != null) {
            int separateur = chemin.lastIndexOf(CategorieService.SEPARATEUR);
            if (separateur >= 0) {
                categorieLibelle = chemin.substring(0, separateur);
                sousCategorieLibelle = chemin.substring(separateur + CategorieService.SEPARATEUR.length());
            }
        }
        return new RisqueResumeDto(r.getId(), r.getReference(), r.getIntitule(), r.getEvenementRedoute(),
                r.getProcessusId(), codesProcessus.getOrDefault(r.getProcessusId(), null), r.getProcessusLibelle(),
                r.getCategorieId(), categorieLibelle, sousCategorieLibelle, ValeurDto.de(r.getStatut()), r.getResponsableNom(),
                CriticiteDto.de(r.cote(TypeCotation.BRUTE), seuils), CriticiteDto.de(r.coteCourante(), seuils),
                CriticiteDto.de(r.cote(TypeCotation.CIBLE), seuils), r.getDateEcheanceTraitement(),
                r.getDateProchaineRevue(), traitementEnRetard(r), r.isArchive());
    }

    private RisqueDto versDto(Risque r, ReglagesRisques seuils) {
        return new RisqueDto(r.getId(), r.getReference(), r.getIntitule(), r.getEvenementRedoute(), r.getProcessusId(),
                r.getProcessusLibelle(), r.getCategorieId(), r.getCategorie(), ValeurDto.de(r.getSource()), r.getResponsableId(),
                r.getResponsableNom(), r.getPiloteId(), r.getPiloteNom(), r.getActivite(),
                r.getPerimetre() == null ? null : PerimetreDto.de(r.getPerimetre()),
                r.getObjectifsImpactes(), List.copyOf(r.getCauses()), List.copyOf(r.getConsequences()),
                ValeurDto.de(r.getStatut()), ValeurDto.de(r.getOptionTraitement()), r.getJustificationTraitement(),
                r.isArchive(), r.getDateProchaineRevue(), r.getDateEcheanceTraitement(), traitementEnRetard(r),
                CriticiteDto.de(r.cote(TypeCotation.BRUTE), seuils), CriticiteDto.de(r.cote(TypeCotation.ACTUELLE), seuils),
                CriticiteDto.de(r.cote(TypeCotation.CIBLE), seuils), CriticiteDto.de(r.coteCourante(), seuils),
                r.getPlansTotal(), r.getPlansSoldes(), manquants(r),
                moyens.findAllByRisqueIdOrderByCreatedAtAsc(r.getId()).stream().map(MoyenMaitriseDto::de).toList(),
                r.getCurrentUserfullName(), r.getCreatedAt(), r.getVersion());
    }

    private void verifierCoherenceDesCotations(Risque risque, TypeCotation type, int score, String commentaire) {
        if (type == TypeCotation.ACTUELLE && risque.getScoreBrut() != null && score > risque.getScoreBrut()
                && commentaire == null) {
            throw refus("La cotation actuelle ne peut dépasser la brute qu'avec un commentaire justificatif.");
        }
        if (type == TypeCotation.BRUTE && risque.getScoreActuel() != null && risque.getScoreActuel() > score) {
            CotationRisque actuelle = cotations.findFirstByRisqueIdAndTypeOrderByCreatedAtDesc(
                    risque.getId(), TypeCotation.ACTUELLE);
            if (actuelle == null || texte(actuelle.getCommentaire()) == null) {
                throw refus("La nouvelle cotation brute devient inférieure à l'actuelle : la cotation actuelle doit "
                        + "porter un commentaire justificatif.");
            }
        }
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
