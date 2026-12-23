package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.ParametrageCodifie;
import com.qualiapproche.planification.dto.UniteMesureDto;
import com.qualiapproche.planification.entities.UniteMesure;
import com.qualiapproche.planification.entities.mappers.UniteMesureMapper;
import com.qualiapproche.planification.repository.UniteMesureRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class UniteMesureService extends ParametrageCodifie<UniteMesure, UniteMesureDto> {

    private final ValeursLivrees valeursLivrees;

    public UniteMesureService(UniteMesureRepository depot, UniteMesureMapper mapper, ValeursLivrees valeursLivrees) {
        super(depot, mapper::toDto);
        this.valeursLivrees = valeursLivrees;
    }

    @Override
    protected String nom() {
        return "unité de mesure";
    }

    @Override
    protected UniteMesure nouveau() {
        UniteMesure entree = new UniteMesure();
        entree.setActif(true);
        return entree;
    }

    @Override
    protected void avantLecture(UUID directionId) {
        valeursLivrees.garantir(directionId);
    }

    @Override
    protected void recopierPropre(UniteMesureDto saisie, UniteMesure cible) {
        cible.setSymbole(exigerTexte(saisie.getSymbole(), "symbole"));
        if (saisie.getNbDecimales() < 0 || saisie.getNbDecimales() > 4) {
            throw new BusinessException("Le nombre de décimales va de 0 à 4.", HttpStatus.BAD_REQUEST);
        }
        cible.setNbDecimales(saisie.getNbDecimales());
        if (saisie.getValeurMin() != null && saisie.getValeurMax() != null
                && saisie.getValeurMin().compareTo(saisie.getValeurMax()) >= 0) {
            throw new BusinessException("La borne basse doit être inférieure à la borne haute.", HttpStatus.BAD_REQUEST);
        }
        cible.setValeurMin(saisie.getValeurMin());
        cible.setValeurMax(saisie.getValeurMax());
    }
}
