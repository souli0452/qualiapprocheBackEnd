package com.qualiapproche.referentiel.service;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.qualiapproche.common.dto.ProduitDto;

public interface ProduitService {

    ProduitDto create(ProduitDto produitDto);
    ProduitDto update(ProduitDto produitDto);
    Page<ProduitDto> allProduits(String recherche, Pageable pageable);
    ProduitDto getProduitById(UUID id);

    void delete(UUID id);
}
