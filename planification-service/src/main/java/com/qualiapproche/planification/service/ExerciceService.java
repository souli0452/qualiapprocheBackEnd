package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.planification.dto.ExerciceDto;
import com.qualiapproche.planification.entities.Exercice;
import com.qualiapproche.planification.entities.Indicateur;
import com.qualiapproche.planification.entities.Objectif;
import com.qualiapproche.planification.enumeration.StatutExercice;
import com.qualiapproche.planification.enumeration.StatutResultat;
import com.qualiapproche.planification.repository.ExerciceRepository;
import com.qualiapproche.planification.repository.IndicateurRepository;
import com.qualiapproche.planification.repository.ObjectifRepository;
import com.qualiapproche.planification.repository.ResultatMesureRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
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
    private final ObjectifRepository objectifs;
    private final IndicateurRepository indicateurs;
    private final PeriodesDeMesure periodes;
    private final MoteurDeCalcul moteur;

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

    /**
     * Modifie l'exercice. Ses dates (et son année, qui nomme les périodes) découpent les périodes de
     * mesure de tous ses indicateurs : les changer les redécoupe, puis relance le calcul de ses
     * processus — sans quoi saisie, retards et tableau de bord suivraient l'ancien calendrier.
     *
     * <p>Refusé dès qu'un résultat, même en brouillon, est saisi sur une période de l'exercice : la
     * période qui le porte ne se redécoupe pas, et l'ancien calendrier côtoierait le nouveau.</p>
     */
    @Transactional
    public ExerciceDto modifier(UUID id, ExerciceDto saisie) {
        Exercice exercice = sienOuRien(id);
        exigerOuvert(exercice);
        int anneeAvant = exercice.getAnnee();
        LocalDate debutAvant = exercice.getDateDebut();
        LocalDate finAvant = exercice.getDateFin();
        recopier(saisie, exercice, exercice.getDirectionId());
        boolean calendrierChange = anneeAvant != exercice.getAnnee() || !Objects.equals(debutAvant, exercice.getDateDebut())
                || !Objects.equals(finAvant, exercice.getDateFin());
        if (!calendrierChange) {
            return ExerciceDto.de(depot.save(exercice));
        }
        long saisis = resultats.compterDansLExercice(id, EnumSet.allOf(StatutResultat.class));
        if (saisis > 0) {
            throw new BusinessException("Des résultats sont déjà saisis sur l'exercice " + anneeAvant + " (" + saisis
                    + ") : ses dates ne se changent plus, ses périodes de mesure ne pouvant plus être redécoupées.",
                    HttpStatus.CONFLICT);
        }
        Exercice modifie = depot.save(exercice);
        redecouper(modifie);
        return ExerciceDto.de(modifie);
    }

    /** Redécoupe les périodes de tous les indicateurs de l'exercice, puis recalcule ses processus. */
    private void redecouper(Exercice exercice) {
        List<Objectif> sesObjectifs = objectifs.findAllByExerciceIdOrderByCodeAsc(exercice.getId());
        if (sesObjectifs.isEmpty()) {
            return;
        }
        for (Indicateur indicateur : indicateurs.findAllByObjectifIdInOrderByCodeAsc(sesObjectifs.stream().map(Objectif::getId).toList())) {
            periodes.regenerer(indicateur, exercice);
            if (!indicateur.isActif() && indicateur.getDateDesactivation() != null) {
                // Un suivi arrêté n'attend rien après son arrêt : le nouveau découpage non plus.
                periodes.arreter(indicateur, indicateur.getDateDesactivation());
            }
        }
        sesObjectifs.stream().map(Objectif::getStructureId).distinct()
                .forEach(processus -> moteur.recalculerProcessus(processus, exercice.getId(), exercice.getDirectionId()));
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
