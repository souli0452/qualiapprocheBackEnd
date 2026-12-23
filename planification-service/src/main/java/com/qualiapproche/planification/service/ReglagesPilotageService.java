package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.planification.dto.ReglagesPilotageDto;
import com.qualiapproche.planification.entities.ReglagesPilotage;
import com.qualiapproche.planification.repository.ReglagesPilotageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Les réglages généraux du pilotage de la direction (UC-18, bloc « Calcul de l'indice »).
 *
 * <p>Ils existent toujours : livrés à la première lecture, ils se modifient ensuite et ne se
 * suppriment pas. Une modification fait recalculer les tableaux de bord de la direction.</p>
 */
@Service
@RequiredArgsConstructor
public class ReglagesPilotageService {

    private final ReglagesPilotageRepository depot;
    private final ValeursLivrees valeursLivrees;
    private final MoteurDeCalcul moteur;

    @Transactional(readOnly = true)
    public ReglagesPilotageDto lire() {
        return ReglagesPilotageDto.de(ceuxDeLaDirection());
    }

    /** Le délai de saisie d'un indicateur qui n'en fixe pas. */
    @Transactional(readOnly = true)
    public int delaiDeSaisieParDefaut() {
        return ceuxDeLaDirection().getDelaiSaisieDefautJours();
    }

    @Transactional
    public ReglagesPilotageDto modifier(ReglagesPilotageDto saisie) {
        verifier(saisie);
        ReglagesPilotage reglages = ceuxDeLaDirection();
        reglages.setSeuilIndiceVert(saisie.seuilIndiceVert());
        reglages.setSeuilIndiceOrange(saisie.seuilIndiceOrange());
        reglages.setCouvertureMinimalePct(saisie.couvertureMinimalePct());
        reglages.setDelaiSaisieDefautJours(saisie.delaiSaisieDefautJours());
        reglages.setSeuilTendancePct(saisie.seuilTendancePct());
        reglages.setNbAlertesMax(saisie.nbAlertesMax());
        ReglagesPilotageDto enregistres = ReglagesPilotageDto.de(depot.save(reglages));
        // Couverture minimale et seuil de tendance changent les tableaux de bord : ils sont repris (UC-18, étape 3).
        moteur.recalculerDirection(reglages.getDirectionId());
        return enregistres;
    }

    /** Les règles de la page Paramétrage : des pourcentages, un vert au-dessus de l'orange, rien de négatif. */
    static void verifier(ReglagesPilotageDto saisie) {
        if (saisie == null) {
            throw refus("Les réglages sont obligatoires.");
        }
        if (!pourcentage(saisie.seuilIndiceVert()) || !pourcentage(saisie.seuilIndiceOrange())
                || !pourcentage(saisie.couvertureMinimalePct())) {
            throw refus("Les seuils de l'indice et la couverture minimale vont de 0 à 100.");
        }
        if (saisie.seuilIndiceVert() <= saisie.seuilIndiceOrange()) {
            throw refus("Le seuil vert doit être supérieur au seuil orange.");
        }
        if (saisie.delaiSaisieDefautJours() < 0) {
            throw refus("Le délai de saisie ne peut pas être négatif.");
        }
        if (saisie.seuilTendancePct() == null || saisie.seuilTendancePct().signum() < 0
                || saisie.seuilTendancePct().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw refus("Le seuil de tendance va de 0 à 100 % de la cible.");
        }
        if (saisie.nbAlertesMax() < 1) {
            throw refus("Le tableau de bord affiche au moins une alerte.");
        }
    }

    private ReglagesPilotage ceuxDeLaDirection() {
        UUID directionId = DirectionCourante.exiger();
        valeursLivrees.garantir(directionId);
        return depot.findByDirectionId(directionId)
                .orElseThrow(() -> new BusinessException("Les réglages du pilotage n'ont pas pu être livrés.",
                        HttpStatus.SERVICE_UNAVAILABLE));
    }

    private static boolean pourcentage(int valeur) {
        return valeur >= 0 && valeur <= 100;
    }

    private static BusinessException refus(String message) {
        return new BusinessException(message, HttpStatus.BAD_REQUEST);
    }
}
