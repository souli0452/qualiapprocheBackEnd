package com.qualiapproche.planification.pilotage.parametrage;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.parametrage.ParametrageCodifie;
import com.qualiapproche.planification.pilotage.calcul.MoteurDeCalcul;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class NiveauQualificationService extends ParametrageCodifie<NiveauQualification, NiveauQualificationDto> {

    private final ValeursLivrees valeursLivrees;
    private final MoteurDeCalcul moteur;

    public NiveauQualificationService(NiveauQualificationRepository depot, NiveauQualificationMapper mapper, ValeursLivrees valeursLivrees,
                                      MoteurDeCalcul moteur) {
        super(depot, mapper::toDto);
        this.valeursLivrees = valeursLivrees;
        this.moteur = moteur;
    }

    /** Les points d'un statut entrent dans l'indice : le modifier fait recalculer les tableaux de bord (UC-18). */
    @Override
    @Transactional
    public NiveauQualificationDto modifier(UUID id, NiveauQualificationDto saisie) {
        NiveauQualificationDto modifie = super.modifier(id, saisie);
        moteur.recalculerDirection(DirectionCourante.exiger());
        return modifie;
    }

    @Override
    protected String nom() {
        return "statut de pilotage";
    }

    @Override
    protected NiveauQualification nouveau() {
        NiveauQualification entree = new NiveauQualification();
        entree.setActif(true);
        return entree;
    }

    @Override
    protected void avantLecture(UUID directionId) {
        valeursLivrees.garantir(directionId);
    }

    @Override
    protected void recopierPropre(NiveauQualificationDto saisie, NiveauQualification cible) {
        cible.setCouleur(Couleurs.exiger(saisie.getCouleur()));
        if (saisie.getPoints() < 0 || saisie.getPoints() > 100) {
            throw new BusinessException("Les points vont de 0 à 100.", HttpStatus.BAD_REQUEST);
        }
        cible.setPoints(saisie.getPoints());
        if (!cible.isSysteme()) {
            // Sur une valeur système, le programme décide : « Non renseigné » reste hors de l'indice.
            cible.setInclusDansIndice(saisie.isInclusDansIndice());
            cible.setRangGravite(saisie.getRangGravite());
        }
    }
}
