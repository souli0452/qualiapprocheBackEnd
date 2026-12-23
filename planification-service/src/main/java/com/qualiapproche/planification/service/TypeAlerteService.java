package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.ParametrageCodifie;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.planification.dto.TypeAlerteDto;
import com.qualiapproche.planification.entities.NiveauAlerte;
import com.qualiapproche.planification.entities.TypeAlerte;
import com.qualiapproche.planification.entities.mappers.TypeAlerteMapper;
import com.qualiapproche.planification.repository.NiveauAlerteRepository;
import com.qualiapproche.planification.repository.TypeAlerteRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class TypeAlerteService extends ParametrageCodifie<TypeAlerte, TypeAlerteDto> {

    private final ValeursLivrees valeursLivrees;
    private final NiveauAlerteRepository niveaux;

    public TypeAlerteService(TypeAlerteRepository depot, TypeAlerteMapper mapper, ValeursLivrees valeursLivrees, NiveauAlerteRepository niveaux) {
        super(depot, mapper::toDto);
        this.valeursLivrees = valeursLivrees;
        this.niveaux = niveaux;
    }

    @Override
    protected String nom() {
        return "règle d'alerte";
    }

    @Override
    protected TypeAlerte nouveau() {
        TypeAlerte entree = new TypeAlerte();
        entree.setActif(true);
        return entree;
    }

    @Override
    protected void avantLecture(UUID directionId) {
        valeursLivrees.garantir(directionId);
    }

    @Override
    protected void recopierPropre(TypeAlerteDto saisie, TypeAlerte cible) {
        if (saisie.getSeuil() < 0) {
            throw new BusinessException("Le seuil ne peut pas être négatif.", HttpStatus.BAD_REQUEST);
        }
        cible.setSeuil(saisie.getSeuil());
        cible.setNiveauAlerteId(niveauDeLaDirection(saisie.getNiveauAlerteId()));
        if (!cible.isSysteme()) {
            // L'unité d'une règle livrée est celle que son calcul compte : elle ne change pas.
            if (saisie.getUniteSeuil() == null) {
                throw new BusinessException("Le champ « unité du seuil » est obligatoire.", HttpStatus.BAD_REQUEST);
            }
            cible.setUniteSeuil(saisie.getUniteSeuil());
        }
        cible.setActionRecommandee(saisie.getActionRecommandee() == null || saisie.getActionRecommandee().isBlank()
                ? null : saisie.getActionRecommandee().strip());
    }

    /** Le niveau choisi, s'il est bien un niveau actif de la direction de l'appelant. */
    private UUID niveauDeLaDirection(UUID niveauId) {
        if (niveauId == null) {
            throw new BusinessException("Le champ « niveau » est obligatoire.", HttpStatus.BAD_REQUEST);
        }
        return niveaux.findById(niveauId)
                .filter(n -> n.isActif() && n.getDirectionId() != null
                        && n.getDirectionId().equals(SecurityUtils.getCurrentDirectionId()))
                .map(NiveauAlerte::getId)
                .orElseThrow(() -> new BusinessException("Ce niveau d'alerte n'existe pas ou a été retiré.", HttpStatus.BAD_REQUEST));
    }
}
