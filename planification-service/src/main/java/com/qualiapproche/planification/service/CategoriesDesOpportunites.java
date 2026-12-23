package com.qualiapproche.planification.service;

import com.qualiapproche.planification.repository.OpportuniteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Les catégories que portent les opportunités. */
@Component
@RequiredArgsConstructor
public class CategoriesDesOpportunites implements CategoriesUtilisees {

    private final OpportuniteRepository depot;

    @Override
    public long utilisations(UUID categorieId) {
        return depot.countByCategorieId(categorieId);
    }

    @Override
    public void renommer(UUID categorieId, String libelle) {
        depot.renommerCategorie(categorieId, libelle);
    }
}
