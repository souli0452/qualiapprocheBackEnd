package com.qualiapproche.referentiel.service;

import com.qualiapproche.common.dto.CrictereEvaluationDto;
import com.qualiapproche.common.dto.FournisseurDto;
import com.qualiapproche.referentiel.entities.Fournisseur;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface FournisseurService {
    FournisseurDto create(FournisseurDto fournisseurDto);
    FournisseurDto update(FournisseurDto fournisseurDto);
    Page<FournisseurDto> allFournisseurs(String recherche, Pageable pageable);
    FournisseurDto getFounisseurById(UUID id);

    List<CrictereEvaluationDto> assignCriteresToFournisseur(UUID fournisseurId, List<UUID> critereEvaluationIds);

    Fournisseur getFournisseurWithCriteres(UUID fournisseurId);

    void delete(UUID id);
}
