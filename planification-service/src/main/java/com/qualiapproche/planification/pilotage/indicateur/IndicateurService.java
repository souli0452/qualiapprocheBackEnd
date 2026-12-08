package com.qualiapproche.planification.pilotage.indicateur;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.planification.pilotage.PermissionsPilotage;
import com.qualiapproche.planification.pilotage.calcul.MoteurDeCalcul;
import com.qualiapproche.planification.pilotage.exercice.Exercice;
import com.qualiapproche.planification.pilotage.exercice.ExerciceService;
import com.qualiapproche.planification.pilotage.habilitation.Habilitations;
import com.qualiapproche.planification.pilotage.habilitation.PersonnesDeLaDirection;
import com.qualiapproche.planification.pilotage.journal.ActionJournal;
import com.qualiapproche.planification.pilotage.journal.Journal;
import com.qualiapproche.planification.pilotage.numerotation.NumerotationDuPilotage;
import com.qualiapproche.planification.pilotage.objectif.Objectif;
import com.qualiapproche.planification.pilotage.objectif.ObjectifRepository;
import com.qualiapproche.planification.pilotage.objectif.ObjectifService;
import com.qualiapproche.planification.pilotage.parametrage.UniteMesure;
import com.qualiapproche.planification.pilotage.parametrage.UniteMesureRepository;
import com.qualiapproche.planification.pilotage.processus.ProcessusService;
import com.qualiapproche.planification.pilotage.resultat.ResultatMesureRepository;
import com.qualiapproche.planification.pilotage.resultat.StatutResultat;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Les indicateurs d'un processus (UC-10, UC-11, UC-05) et leurs périodes de mesure (UC-22).
 *
 * <p>Seul le pilote du processus les crée, les modifie et les désactive, sur un exercice ouvert.
 * Un indicateur ne s'efface pas : il se désactive, et son historique reste.</p>
 */
@Service
@RequiredArgsConstructor
public class IndicateurService {

    static final String ENTITE = "Indicateur";
    private static final int TEXTE_MAX = 255;
    private static final int POIDS_MIN = 1;
    private static final int POIDS_MAX = 3;
    private static final int DELAI_MAX = 365;

    private final IndicateurRepository depot;
    private final ObjectifRepository objectifsLus;
    private final ObjectifService objectifs;
    private final UniteMesureRepository unites;
    private final ExerciceService exercices;
    private final ProcessusService processus;
    private final NumerotationDuPilotage numerotation;
    private final PeriodesDeMesure periodes;
    private final ResultatMesureRepository resultats;
    private final Journal journal;
    private final MoteurDeCalcul moteur;
    private final PermissionChecker perm;
    private final Habilitations habilitations;
    private final PersonnesDeLaDirection personnes;

    /** Les indicateurs du processus, d'un exercice ou de tous ; les désactivés sur demande. */
    @Transactional(readOnly = true)
    public List<IndicateurDto> duProcessus(UUID processusId, UUID exerciceId, boolean inactifs) {
        List<UUID> objectifIds = objectifs.duProcessus(processusId, exerciceId, true).stream()
                .map(o -> o.id()).toList();
        return depot.findAllByObjectifIdInOrderByCodeAsc(objectifIds).stream()
                .filter(i -> inactifs || i.isActif())
                .map(this::versDto)
                .toList();
    }

    /** Les indicateurs d'un objectif, pour sa fiche. */
    @Transactional(readOnly = true)
    public List<IndicateurDto> deLObjectif(UUID objectifId, boolean inactifs) {
        Objectif objectif = objectifs.lisible(objectifId);
        return depot.findAllByObjectifIdOrderByCodeAsc(objectif.getId()).stream()
                .filter(i -> inactifs || i.isActif())
                .map(this::versDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public IndicateurDetailDto lire(UUID id) {
        Indicateur indicateur = deLaDirection(id);
        processus.exigerAcces(indicateur.getStructureId());
        return new IndicateurDetailDto(versDto(indicateur),
                periodes.de(indicateur).stream().map(PeriodeMesureDto::de).toList());
    }

    @Transactional
    public IndicateurDto creer(UUID objectifId, IndicateurSaisie saisie) {
        Objectif objectif = objectifs.deLaDirection(objectifId);
        processus.exigerPilote(objectif.getStructureId());
        if (!objectif.isActif()) {
            throw refus("L'objectif " + objectif.getCode() + " est désactivé : il ne reçoit plus d'indicateur.");
        }
        Exercice exercice = exercices.ouvert(objectif.getExerciceId());

        Indicateur indicateur = new Indicateur();
        indicateur.setActif(true);
        indicateur.setObjectifId(objectif.getId());
        indicateur.setStructureId(objectif.getStructureId());
        recopier(saisie, indicateur, exercice);
        indicateur.setCode(numerotation.indicateur(objectif.getStructureId(), processus.sigle(objectif.getStructureId()),
                DirectionCourante.exiger()));
        Indicateur cree = depot.save(indicateur);
        journal.creation(objet(cree));
        periodes.generer(cree, exercice);
        // Un indicateur de plus est attendu : la couverture du processus change.
        moteur.recalculerIndicateur(cree.getId());
        return versDto(cree);
    }

    @Transactional
    public IndicateurDto modifier(UUID id, IndicateurSaisie saisie) {
        Indicateur indicateur = modifiable(id);
        Exercice exercice = exercices.ouvert(objectifs.deLaDirection(indicateur.getObjectifId()).getExerciceId());
        Map<String, Object> avant = indicateur.releve();

        if (saisie != null && saisie.objectifId() != null && !saisie.objectifId().equals(indicateur.getObjectifId())) {
            indicateur.setObjectifId(autreObjectif(saisie.objectifId(), indicateur, exercice).getId());
        }
        recopier(saisie, indicateur, exercice);
        Indicateur modifie = depot.save(indicateur);
        Map<String, Object> apres = modifie.releve();
        journal.modifications(objet(modifie), avant, apres);

        if (!Objects.equals(avant.get("frequence"), apres.get("frequence"))
                || !Objects.equals(avant.get("delaiSaisieJours"), apres.get("delaiSaisieJours"))
                || !Objects.equals(avant.get("dateActivation"), apres.get("dateActivation"))) {
            periodes.regenerer(modifie, exercice);
        }
        if (!avant.equals(apres)) {
            // Cible, seuil, sens, pondération : les évaluations de l'exercice sont reprises (UC-10, 6a).
            moteur.recalculerIndicateur(modifie.getId());
        }
        return versDto(modifie);
    }

    /** Arrête le suivi : l'indicateur sort des calculs à venir, son historique reste (UC-11). */
    @Transactional
    public IndicateurDto desactiver(UUID id, DesactivationSaisie saisie) {
        Indicateur indicateur = modifiable(id);
        if (saisie == null || saisie.motif() == null || saisie.motif().isBlank()) {
            throw refus("Le motif de l'arrêt du suivi est obligatoire.");
        }
        if (resultats.existsByIndicateurIdAndStatutIn(indicateur.getId(), StatutResultat.EN_ATTENTE)) {
            throw new BusinessException("Un résultat de l'indicateur attend une décision : le suivi s'arrêtera"
                    + " une fois ce résultat validé ou rejeté.", HttpStatus.CONFLICT);
        }
        LocalDate dateArret = saisie.dateArret() != null ? saisie.dateArret() : LocalDate.now();
        if (dateArret.isBefore(indicateur.getDateActivation())) {
            throw refus("L'arrêt du suivi ne peut précéder sa mise en suivi (" + indicateur.getDateActivation() + ").");
        }
        indicateur.setActif(false);
        indicateur.setDateDesactivation(dateArret);
        indicateur.setMotifDesactivation(saisie.motif().strip());
        Indicateur desactive = depot.save(indicateur);
        periodes.arreter(desactive, dateArret);
        journal.action(objet(desactive), ActionJournal.DESACTIVATION, "actif", true, false);
        moteur.recalculerIndicateur(desactive.getId());
        return versDto(desactive);
    }

    static Journal.Objet objet(Indicateur indicateur) {
        return new Journal.Objet(ENTITE, indicateur.getId(), indicateur.getCode(), indicateur.getStructureId(),
                indicateur.getDirectionId());
    }

    /**
     * Les règles du formulaire (UC-10) : textes obligatoires, listes du paramétrage, cible et seuil
     * critique dans les bornes de l'unité, seuil du bon côté de la cible selon le sens.
     */
    static void verifierCibleEtSeuil(SensPerformance sens, BigDecimal cible, BigDecimal seuil, UniteMesure unite) {
        if (cible == null || seuil == null) {
            throw refus("Renseignez l'intitulé, la cible et le seuil critique.");
        }
        int ecart = seuil.compareTo(cible);
        if (sens == SensPerformance.MAXIMISER && ecart >= 0) {
            throw refus("Pour un indicateur à maximiser, le seuil critique est inférieur à la cible.");
        }
        if (sens == SensPerformance.MINIMISER && ecart <= 0) {
            throw refus("Pour un indicateur à minimiser, le seuil critique est supérieur à la cible.");
        }
        if (unite != null) {
            for (BigDecimal valeur : List.of(cible, seuil)) {
                if (unite.getValeurMin() != null && valeur.compareTo(unite.getValeurMin()) < 0
                        || unite.getValeurMax() != null && valeur.compareTo(unite.getValeurMax()) > 0) {
                    throw refus("La cible et le seuil critique doivent rester dans les bornes de l'unité « "
                            + unite.getLibelle() + " ».");
                }
            }
        }
    }

    private void recopier(IndicateurSaisie saisie, Indicateur cible, Exercice exercice) {
        if (saisie == null) {
            throw refus("L'indicateur est obligatoire.");
        }
        String intitule = texteObligatoire(saisie.intitule(), "Renseignez l'intitulé, la cible et le seuil critique.");
        if (intitule.length() > TEXTE_MAX) {
            throw refus("L'intitulé tient en 255 caractères.");
        }
        String definition = texteObligatoire(saisie.definition(), "La définition de l'indicateur est obligatoire.");
        String modeCalcul = texteObligatoire(saisie.modeCalcul(), "Le mode de calcul de l'indicateur est obligatoire.");
        String responsable = texteObligatoire(saisie.responsableMesureId(), "Le responsable de la mesure est obligatoire.");
        if (saisie.sens() == null || saisie.frequence() == null || saisie.origine() == null) {
            throw refus("Le sens, la fréquence et l'origine des données sont obligatoires.");
        }
        if (saisie.poids() < POIDS_MIN || saisie.poids() > POIDS_MAX) {
            throw refus("La pondération va de 1 à 3.");
        }
        if (saisie.delaiSaisieJours() != null && (saisie.delaiSaisieJours() < 0 || saisie.delaiSaisieJours() > DELAI_MAX)) {
            throw refus("Le délai de saisie va de 0 à 365 jours.");
        }
        UniteMesure unite = uniteChoisie(saisie.uniteMesureId(), cible.getUniteMesureId());
        verifierCibleEtSeuil(saisie.sens(), saisie.cible(), saisie.seuilCritique(), unite);

        LocalDate activation = saisie.dateActivation() != null ? saisie.dateActivation()
                : cible.getDateActivation() != null ? cible.getDateActivation() : exercice.getDateDebut();
        if (activation.isBefore(exercice.getDateDebut()) || activation.isAfter(exercice.getDateFin())) {
            throw refus("La mise en suivi tombe dans l'exercice, du " + exercice.getDateDebut() + " au "
                    + exercice.getDateFin() + ".");
        }

        cible.setIntitule(intitule);
        cible.setDefinition(definition);
        cible.setModeCalcul(modeCalcul);
        String source = saisie.sourceDonnees() == null || saisie.sourceDonnees().isBlank() ? null : saisie.sourceDonnees().strip();
        if (source != null && source.length() > TEXTE_MAX) {
            throw refus("La source des données tient en 255 caractères.");
        }
        cible.setSourceDonnees(source);
        cible.setUniteMesureId(unite.getId());
        cible.setSens(saisie.sens());
        cible.setFrequence(saisie.frequence());
        cible.setPoids(saisie.poids());
        cible.setOrigine(saisie.origine());
        cible.setCible(saisie.cible());
        cible.setSeuilCritique(saisie.seuilCritique());
        cible.setDelaiSaisieJours(saisie.delaiSaisieJours());
        cible.setPreuveObligatoire(saisie.preuveObligatoire());
        recopierLaDoubleValidation(saisie, cible);
        cible.setResponsableMesureId(responsable);
        cible.setDateActivation(activation);
    }

    /**
     * La double validation et son autorité : un paramètre de l'organisation, pas du pilote.
     *
     * <p>Le pilote a la main sur le reste de l'indicateur ; s'il l'avait aussi sur ce paramètre, il
     * pourrait retirer la double validation le temps de valider seul, puis la remettre — ou choisir
     * pour autorité son copilote. Le changer (l'activer, la retirer, changer d'autorité) demande donc
     * la permission de paramétrage ; un formulaire qui la renvoie inchangée passe sans elle.</p>
     *
     * <p>L'autorité n'est ni le pilote ni un copilote du processus — elle confirme ce qu'ils ont
     * validé — et c'est une personne active de la direction, vérifiée comme à la nomination. Le
     * changement passe au journal avec les autres champs de l'indicateur ({@link Indicateur#releve}).</p>
     */
    private void recopierLaDoubleValidation(IndicateurSaisie saisie, Indicateur cible) {
        boolean doubleValidation = Boolean.TRUE.equals(saisie.doubleValidation());
        String autorite = doubleValidation ? texteObligatoire(saisie.autoriteValidationId(),
                "La double validation demande la personne qui confirmera les résultats.") : null;
        if (doubleValidation == cible.isDoubleValidation() && Objects.equals(autorite, cible.getAutoriteValidationId())) {
            return;
        }
        if (!perm.detient(PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION)) {
            throw new BusinessException("La double validation et son autorité se règlent avec la permission de paramétrage"
                    + " du pilotage : voyez avec le responsable qualité.", HttpStatus.FORBIDDEN);
        }
        if (doubleValidation) {
            if (autorite.equals(SecurityUtils.getCurrentUserId())) {
                throw refus("Le pilote ne confirme pas ses propres validations : choisissez une autre personne.");
            }
            exigerUneAutoriteHorsDuProcessus(autorite, cible.getStructureId());
        }
        if (cible.getId() != null && cible.isDoubleValidation() && !doubleValidation
                && resultats.existsByIndicateurIdAndStatutIn(cible.getId(), List.of(StatutResultat.A_CONFIRMER))) {
            throw new BusinessException("Des résultats de l'indicateur " + cible.getCode() + " attendent leur confirmation :"
                    + " qu'ils soient confirmés ou renvoyés avant de retirer la double validation.", HttpStatus.CONFLICT);
        }
        cible.setDoubleValidation(doubleValidation);
        cible.setAutoriteValidationId(autorite);
    }

    /** Ni pilote ni copilote du processus, et une personne active de la direction. */
    private void exigerUneAutoriteHorsDuProcessus(String autorite, UUID processusId) {
        boolean deLEquipe;
        try {
            deLEquipe = habilitations.roleDe(processusId, autorite).isPresent();
        } catch (FeignException e) {
            throw new BusinessException("L'annuaire des utilisateurs est momentanément indisponible.", HttpStatus.SERVICE_UNAVAILABLE);
        }
        if (deLEquipe) {
            throw refus("L'autorité de validation confirme ce que l'équipe du processus a validé : elle n'en est ni le pilote"
                    + " ni un copilote. Choisissez une autre personne.");
        }
        personnes.exiger(autorite, processus.maDirection());
    }

    /** L'indicateur, si l'appelant en est le pilote et qu'il est encore suivi. */
    private Indicateur modifiable(UUID id) {
        Indicateur indicateur = deLaDirection(id);
        processus.exigerPilote(indicateur.getStructureId());
        if (!indicateur.isActif()) {
            throw new BusinessException("L'indicateur " + indicateur.getCode() + " n'est plus suivi : il ne se modifie plus.",
                    HttpStatus.CONFLICT);
        }
        return indicateur;
    }

    /** Un autre objectif de rattachement : actif, du même processus et du même exercice. */
    private Objectif autreObjectif(UUID objectifId, Indicateur indicateur, Exercice exercice) {
        Objectif autre = objectifs.deLaDirection(objectifId);
        if (!autre.isActif() || !autre.getStructureId().equals(indicateur.getStructureId())
                || !autre.getExerciceId().equals(exercice.getId())) {
            throw refus("L'objectif de rattachement doit être actif, du même processus et du même exercice.");
        }
        return autre;
    }

    /** Une unité active de la direction ; une unité retirée depuis reste admise sur l'indicateur qui la porte. */
    private UniteMesure uniteChoisie(UUID uniteId, UUID uniteActuelle) {
        if (uniteId == null) {
            throw refus("L'unité de mesure est obligatoire.");
        }
        UUID directionId = DirectionCourante.exiger();
        return unites.findById(uniteId)
                .filter(u -> directionId.equals(u.getDirectionId()))
                .filter(u -> u.isActif() || u.getId().equals(uniteActuelle))
                .orElseThrow(() -> refus("Cette unité de mesure n'existe pas ou a été retirée."));
    }

    /** L'indicateur, s'il est de la direction de l'appelant ; sinon introuvable. */
    public Indicateur deLaDirection(UUID id) {
        UUID directionId = DirectionCourante.exiger();
        return depot.findById(id)
                .filter(i -> directionId.equals(i.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Aucun indicateur ne porte cet identifiant : " + id, HttpStatus.NOT_FOUND));
    }

    private IndicateurDto versDto(Indicateur i) {
        String objectif = objectifsLus.findById(i.getObjectifId()).map(Objectif::getCode).orElse(null);
        String symbole = unites.findById(i.getUniteMesureId()).map(UniteMesure::getSymbole).orElse(null);
        return new IndicateurDto(i.getId(), i.getCode(), i.getIntitule(), i.getDefinition(), i.getModeCalcul(),
                i.getSourceDonnees(), i.getObjectifId(), objectif, i.getStructureId(), i.getUniteMesureId(), symbole,
                i.getSens(), i.getFrequence(), i.getPoids(), i.getOrigine(), i.getCible(), i.getSeuilCritique(),
                i.getDelaiSaisieJours(), i.isPreuveObligatoire(), i.getResponsableMesureId(), i.isActif(),
                i.getDateActivation(), i.getDateDesactivation(), i.getMotifDesactivation(), i.isDoubleValidation(),
                i.getAutoriteValidationId());
    }

    private static String texteObligatoire(String valeur, String message) {
        if (valeur == null || valeur.isBlank()) {
            throw refus(message);
        }
        return valeur.strip();
    }

    private static BusinessException refus(String message) {
        return new BusinessException(message, HttpStatus.BAD_REQUEST);
    }
}
