package com.qualiapproche.planification.risque.reglages;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.planification.risque.CotationRisqueRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

/**
 * Les réglages du module Risques de la direction.
 *
 * <p>Ils existent toujours : livrés à la première lecture, ils se modifient ensuite et ne se
 * suppriment pas. Le niveau d'un risque se calcule à la lecture d'après ces seuils : un seuil
 * modifié s'applique aussitôt à tout le registre.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReglagesRisquesService {

    static final int ECHELLE_MIN = 3;
    static final int ECHELLE_MAX = 10;

    private final ReglagesRisquesRepository depot;
    private final CotationRisqueRepository cotations;
    private final PlatformTransactionManager transactions;

    @Transactional(readOnly = true)
    public ReglagesRisquesDto lire() {
        return ReglagesRisquesDto.de(deLaDirection(DirectionCourante.exiger()));
    }

    @Transactional
    public ReglagesRisquesDto modifier(ReglagesRisquesDto saisie) {
        verifier(saisie);
        ReglagesRisques reglages = deLaDirection(DirectionCourante.exiger());
        if (saisie.echelle() < reglages.getEchelle()
                && cotations.existeAuDela(reglages.getDirectionId(), saisie.echelle())) {
            throw refus("Des risques sont cotés au-delà de " + saisie.echelle()
                    + " : l'échelle ne peut pas descendre sous leurs cotations.");
        }
        reglages.setEchelle(saisie.echelle());
        reglages.setSeuilModere(saisie.seuilModere());
        reglages.setSeuilEleve(saisie.seuilEleve());
        reglages.setSeuilCritique(saisie.seuilCritique());
        reglages.setSeuilAppetence(saisie.seuilAppetence());
        reglages.setArbitrageDirection(saisie.arbitrageDirection());
        reglages.setDelaiTraitementCritiqueJours(saisie.delaiTraitementCritiqueJours());
        reglages.setDelaiTraitementEleveJours(saisie.delaiTraitementEleveJours());
        reglages.setDelaiTraitementModereJours(saisie.delaiTraitementModereJours());
        reglages.setRevueCritiqueMois(saisie.revueCritiqueMois());
        reglages.setRevueEleveMois(saisie.revueEleveMois());
        reglages.setRevueModereMois(saisie.revueModereMois());
        reglages.setRevueFaibleMois(saisie.revueFaibleMois());
        return ReglagesRisquesDto.de(depot.save(reglages));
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

    /** Une échelle de 3 à 10, des seuils croissants dans la matrice, des délais positifs. */
    static void verifier(ReglagesRisquesDto s) {
        if (s == null) {
            throw refus("Les réglages sont obligatoires.");
        }
        if (s.echelle() < ECHELLE_MIN || s.echelle() > ECHELLE_MAX) {
            throw refus("L'échelle de cotation va de " + ECHELLE_MIN + " à " + ECHELLE_MAX + " niveaux.");
        }
        int scoreMax = s.echelle() * s.echelle();
        if (!(1 < s.seuilModere() && s.seuilModere() < s.seuilEleve() && s.seuilEleve() < s.seuilCritique()
                && s.seuilCritique() <= scoreMax)) {
            throw refus("Les seuils doivent croître (Modéré < Élevé < Critique) entre 2 et " + scoreMax + ".");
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
    }

    private static BusinessException refus(String message) {
        return new BusinessException(message, HttpStatus.BAD_REQUEST);
    }
}
