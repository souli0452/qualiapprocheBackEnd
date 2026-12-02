package com.qualiapproche.planification.pilotage.exercice;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.planification.pilotage.resultat.ResultatMesureRepository;
import com.qualiapproche.planification.pilotage.resultat.StatutResultat;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Les exercices de la direction (UC-21) : en ouvrir un par année, le clôturer en fin d'année.
 *
 * <p>Un exercice clôturé ne se modifie plus et ne se rouvre pas. La vérification des résultats
 * encore en attente avant clôture viendra avec la saisie des résultats.</p>
 */
@Service
@RequiredArgsConstructor
public class ExerciceService {

    private static final int PREMIERE_ANNEE = 2000;
    private static final int DERNIERE_ANNEE = 2100;

    private final ExerciceRepository depot;
    private final ResultatMesureRepository resultats;

    @Transactional(readOnly = true)
    public List<ExerciceDto> lister() {
        return depot.findAllByDirectionIdOrderByAnneeDesc(DirectionCourante.exiger()).stream()
                .map(ExerciceDto::de).toList();
    }

    @Transactional(readOnly = true)
    public ExerciceDto lire(UUID id) {
        return ExerciceDto.de(sienOuRien(id));
    }

    @Transactional
    public ExerciceDto creer(ExerciceDto saisie) {
        UUID directionId = DirectionCourante.exiger();
        Exercice exercice = new Exercice();
        exercice.setStatut(StatutExercice.OUVERT);
        recopier(saisie, exercice, directionId);
        return ExerciceDto.de(depot.save(exercice));
    }

    @Transactional
    public ExerciceDto modifier(UUID id, ExerciceDto saisie) {
        Exercice exercice = sienOuRien(id);
        exigerOuvert(exercice);
        recopier(saisie, exercice, exercice.getDirectionId());
        return ExerciceDto.de(depot.save(exercice));
    }

    /**
     * Fige l'exercice : plus aucune saisie, ni modification. Des résultats encore en brouillon ou
     * soumis sont signalés, et la clôture attend une confirmation : elle les figerait en l'état.
     */
    @Transactional
    public ExerciceDto cloturer(UUID id, boolean confirme) {
        Exercice exercice = sienOuRien(id);
        exigerOuvert(exercice);
        long enSuspens = resultats.compterDansLExercice(id, List.of(StatutResultat.BROUILLON, StatutResultat.SOUMIS, StatutResultat.A_CONFIRMER));
        if (enSuspens > 0 && !confirme) {
            throw new BusinessException(enSuspens + " résultat(s) de l'exercice " + exercice.getAnnee()
                    + " sont encore en brouillon ou en attente de validation. Confirmez la clôture pour les figer en l'état.",
                    HttpStatus.CONFLICT);
        }
        exercice.setStatut(StatutExercice.CLOTURE);
        return ExerciceDto.de(depot.save(exercice));
    }

    /** L'exercice, s'il est de la direction de l'appelant. */
    @Transactional(readOnly = true)
    public Exercice deLaDirection(UUID id) {
        if (id == null) {
            throw refus("L'exercice est obligatoire.");
        }
        return sienOuRien(id);
    }

    /** L'exercice, s'il est de la direction de l'appelant et encore ouvert : on n'y définit ni ne saisit rien une fois clôturé. */
    @Transactional(readOnly = true)
    public Exercice ouvert(UUID id) {
        Exercice exercice = deLaDirection(id);
        exigerOuvert(exercice);
        return exercice;
    }

    /** Recopie l'année, le libellé et les dates, complétés par défaut et contrôlés. */
    static void recopierSansUnicite(ExerciceDto saisie, Exercice cible) {
        if (saisie == null) {
            throw refus("L'exercice est obligatoire.");
        }
        int annee = saisie.annee();
        if (annee < PREMIERE_ANNEE || annee > DERNIERE_ANNEE) {
            throw refus("L'année de l'exercice va de " + PREMIERE_ANNEE + " à " + DERNIERE_ANNEE + ".");
        }
        LocalDate debut = saisie.dateDebut() != null ? saisie.dateDebut() : LocalDate.of(annee, 1, 1);
        LocalDate fin = saisie.dateFin() != null ? saisie.dateFin() : LocalDate.of(annee, 12, 31);
        if (!debut.isBefore(fin)) {
            throw refus("La date de fin de l'exercice doit suivre sa date de début.");
        }
        String libelle = saisie.libelle() == null || saisie.libelle().isBlank()
                ? "Exercice " + annee : saisie.libelle().strip();
        if (libelle.length() > 50) {
            throw refus("Le libellé de l'exercice tient en 50 caractères.");
        }
        cible.setAnnee(annee);
        cible.setLibelle(libelle);
        cible.setDateDebut(debut);
        cible.setDateFin(fin);
    }

    private void recopier(ExerciceDto saisie, Exercice cible, UUID directionId) {
        recopierSansUnicite(saisie, cible);
        depot.findByDirectionIdAndAnnee(directionId, cible.getAnnee())
                .filter(autre -> !autre.getId().equals(cible.getId()))
                .ifPresent(autre -> {
                    throw new BusinessException("L'exercice " + cible.getAnnee() + " existe déjà.", HttpStatus.CONFLICT);
                });
    }

    private static void exigerOuvert(Exercice exercice) {
        if (exercice.getStatut() == StatutExercice.CLOTURE) {
            throw new BusinessException("L'exercice " + exercice.getAnnee() + " est clôturé : il ne se modifie plus.",
                    HttpStatus.CONFLICT);
        }
    }

    private Exercice sienOuRien(UUID id) {
        UUID directionId = DirectionCourante.exiger();
        return depot.findById(id)
                .filter(e -> directionId.equals(e.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Aucun exercice ne porte cet identifiant : " + id,
                        HttpStatus.NOT_FOUND));
    }

    private static BusinessException refus(String message) {
        return new BusinessException(message, HttpStatus.BAD_REQUEST);
    }
}
