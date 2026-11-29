package com.qualiapproche.planification.pilotage.objectif;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.planification.pilotage.calcul.MoteurDeCalcul;
import com.qualiapproche.planification.pilotage.exercice.Exercice;
import com.qualiapproche.planification.pilotage.exercice.ExerciceRepository;
import com.qualiapproche.planification.pilotage.exercice.ExerciceService;
import com.qualiapproche.planification.pilotage.indicateur.IndicateurRepository;
import com.qualiapproche.planification.pilotage.journal.Journal;
import com.qualiapproche.planification.pilotage.numerotation.NumerotationDuPilotage;
import com.qualiapproche.planification.pilotage.parametrage.TypeObjectif;
import com.qualiapproche.planification.pilotage.parametrage.TypeObjectifRepository;
import com.qualiapproche.planification.pilotage.processus.ProcessusService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Les objectifs d'un processus (UC-09, UC-04).
 *
 * <p>Seul le pilote du processus les crée et les modifie, et seulement sur un exercice ouvert.
 * Tous ceux qui peuvent ouvrir le processus les lisent. Chaque création et chaque champ modifié
 * passent au journal.</p>
 */
@Service
@RequiredArgsConstructor
public class ObjectifService {

    static final String ENTITE = "Objectif";
    private static final int INTITULE_MIN = 5;
    private static final int INTITULE_MAX = 255;

    private final ObjectifRepository depot;
    private final IndicateurRepository indicateurs;
    private final TypeObjectifRepository types;
    private final ExerciceRepository exercicesLus;
    private final ExerciceService exercices;
    private final ProcessusService processus;
    private final NumerotationDuPilotage numerotation;
    private final Journal journal;
    private final MoteurDeCalcul moteur;

    /** Les objectifs du processus, d'un exercice ou de tous ; les désactivés sur demande. */
    @Transactional(readOnly = true)
    public List<ObjectifDto> duProcessus(UUID processusId, UUID exerciceId, boolean inactifs) {
        processus.exigerAcces(processusId);
        UUID directionId = DirectionCourante.exiger();
        List<Objectif> objectifs = exerciceId == null
                ? depot.findAllByStructureIdOrderByCodeAsc(processusId)
                : depot.findAllByStructureIdAndExerciceIdOrderByCodeAsc(processusId, exerciceId);
        return objectifs.stream()
                .filter(o -> directionId.equals(o.getDirectionId()))
                .filter(o -> inactifs || o.isActif())
                .map(this::versDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public ObjectifDto lire(UUID id) {
        return versDto(lisible(id));
    }

    /** L'objectif, si l'appelant peut ouvrir son processus. */
    @Transactional(readOnly = true)
    public Objectif lisible(UUID id) {
        Objectif objectif = deLaDirection(id);
        processus.exigerAcces(objectif.getStructureId());
        return objectif;
    }

    /** L'objectif, s'il est de la direction de l'appelant ; sinon introuvable. */
    @Transactional(readOnly = true)
    public Objectif deLaDirection(UUID id) {
        UUID directionId = DirectionCourante.exiger();
        return depot.findById(id)
                .filter(o -> directionId.equals(o.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Aucun objectif ne porte cet identifiant : " + id, HttpStatus.NOT_FOUND));
    }

    @Transactional
    public ObjectifDto creer(UUID processusId, ObjectifSaisie saisie) {
        processus.exigerPilote(processusId);
        UUID directionId = DirectionCourante.exiger();
        Objectif objectif = new Objectif();
        objectif.setActif(true);
        objectif.setStructureId(processusId);
        recopier(saisie, objectif);
        objectif.setCode(numerotation.objectif(processusId, processus.sigle(processusId), directionId));
        Objectif cree = depot.save(objectif);
        journal.creation(objet(cree));
        moteur.recalculerProcessus(processusId, cree.getExerciceId(), directionId);
        return versDto(cree);
    }

    @Transactional
    public ObjectifDto modifier(UUID id, ObjectifSaisie saisie) {
        Objectif objectif = deLaDirection(id);
        processus.exigerPilote(objectif.getStructureId());
        exercices.ouvert(objectif.getExerciceId());
        if (!objectif.isActif()) {
            throw new BusinessException("L'objectif " + objectif.getCode() + " est désactivé : il ne se modifie plus.",
                    HttpStatus.CONFLICT);
        }
        Map<String, Object> avant = objectif.releve();
        UUID exerciceAvant = objectif.getExerciceId();
        recopier(saisie, objectif);
        Objectif modifie = depot.save(objectif);
        journal.modifications(objet(modifie), avant, modifie.releve());
        moteur.recalculerProcessus(modifie.getStructureId(), modifie.getExerciceId(), modifie.getDirectionId());
        if (!exerciceAvant.equals(modifie.getExerciceId())) {
            moteur.recalculerProcessus(modifie.getStructureId(), exerciceAvant, modifie.getDirectionId());
        }
        return versDto(modifie);
    }

    static Journal.Objet objet(Objectif objectif) {
        return new Journal.Objet(ENTITE, objectif.getId(), objectif.getCode(), objectif.getStructureId(),
                objectif.getDirectionId());
    }

    private void recopier(ObjectifSaisie saisie, Objectif cible) {
        if (saisie == null) {
            throw refus("L'objectif est obligatoire.");
        }
        String intitule = saisie.intitule() == null ? "" : saisie.intitule().strip();
        if (intitule.length() < INTITULE_MIN) {
            throw refus("L'intitulé est obligatoire (5 caractères minimum).");
        }
        if (intitule.length() > INTITULE_MAX) {
            throw refus("L'intitulé tient en 255 caractères.");
        }
        if (saisie.responsableId() == null || saisie.responsableId().isBlank()) {
            throw refus("Le responsable de l'objectif est obligatoire.");
        }

        Exercice exercice = exercices.ouvert(saisie.exerciceId());
        if (cible.getId() != null && !exercice.getId().equals(cible.getExerciceId())
                && indicateurs.countByObjectifIdAndActifTrue(cible.getId()) > 0) {
            throw refus("L'objectif a des indicateurs suivis : il ne change plus d'exercice.");
        }

        LocalDate debut = saisie.dateDebut() != null ? saisie.dateDebut() : exercice.getDateDebut();
        LocalDate fin = saisie.dateFin() != null ? saisie.dateFin() : exercice.getDateFin();
        if (fin.isBefore(debut)) {
            throw refus("La date d'échéance de l'objectif doit suivre sa date de début.");
        }

        cible.setIntitule(intitule);
        cible.setDescription(saisie.description() == null || saisie.description().isBlank() ? null : saisie.description().strip());
        cible.setExerciceId(exercice.getId());
        cible.setTypeObjectifId(typeChoisi(saisie.typeObjectifId(), cible.getTypeObjectifId()));
        cible.setObjectifParentId(parentChoisi(saisie.objectifParentId(), cible, exercice.getId()));
        cible.setResponsableId(saisie.responsableId().strip());
        cible.setDateDebut(debut);
        cible.setDateFin(fin);
    }

    /** Un type actif de la direction ; un type retiré depuis reste admis sur l'objectif qui le porte déjà. */
    private UUID typeChoisi(UUID typeId, UUID typeActuel) {
        if (typeId == null) {
            throw refus("Le type de l'objectif est obligatoire.");
        }
        UUID directionId = DirectionCourante.exiger();
        return types.findById(typeId)
                .filter(t -> directionId.equals(t.getDirectionId()))
                .filter(t -> t.isActif() || t.getId().equals(typeActuel))
                .map(TypeObjectif::getId)
                .orElseThrow(() -> refus("Ce type d'objectif n'existe pas ou a été retiré."));
    }

    /** Un objectif parent actif, du même exercice, et qui ne descend pas de celui-ci. */
    private UUID parentChoisi(UUID parentId, Objectif cible, UUID exerciceId) {
        if (parentId == null) {
            return null;
        }
        if (parentId.equals(cible.getId())) {
            throw refus("Un objectif ne se décline pas lui-même.");
        }
        Objectif parent = deLaDirection(parentId);
        if (!parent.isActif() || !exerciceId.equals(parent.getExerciceId())) {
            throw refus("L'objectif parent doit être actif et du même exercice.");
        }
        Set<UUID> vus = new HashSet<>();
        UUID ancetre = parent.getObjectifParentId();
        while (ancetre != null && vus.add(ancetre)) {
            if (ancetre.equals(cible.getId())) {
                throw refus("L'objectif parent descend de cet objectif : la déclinaison tournerait en rond.");
            }
            ancetre = depot.findById(ancetre).map(Objectif::getObjectifParentId).orElse(null);
        }
        return parent.getId();
    }

    private ObjectifDto versDto(Objectif o) {
        String exercice = exercicesLus.findById(o.getExerciceId()).map(Exercice::getLibelle).orElse(null);
        String type = types.findById(o.getTypeObjectifId()).map(TypeObjectif::getLibelle).orElse(null);
        String parent = o.getObjectifParentId() == null ? null
                : depot.findById(o.getObjectifParentId()).map(Objectif::getCode).orElse(null);
        return new ObjectifDto(o.getId(), o.getCode(), o.getIntitule(), o.getDescription(), o.getStructureId(),
                o.getExerciceId(), exercice, o.getTypeObjectifId(), type, o.getObjectifParentId(), parent,
                o.getResponsableId(), o.getDateDebut(), o.getDateFin(), o.isActif(),
                o.getId() == null ? 0 : indicateurs.countByObjectifIdAndActifTrue(o.getId()));
    }

    private static BusinessException refus(String message) {
        return new BusinessException(message, HttpStatus.BAD_REQUEST);
    }
}
