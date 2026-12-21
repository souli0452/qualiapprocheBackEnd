package com.qualiapproche.planification.risque;

import com.qualiapproche.planification.risque.categorie.CategoriesUtilisees;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Les catégories que portent les fiches du registre. */
@Component
@RequiredArgsConstructor
public class CategoriesDuRegistre implements CategoriesUtilisees {

    private final RisqueRepository depot;

    @Override
    public long utilisations(UUID categorieId) {
        return depot.countByCategorieId(categorieId);
    }

    @Override
    public void renommer(UUID categorieId, String libelle) {
        depot.renommerCategorie(categorieId, libelle);
    }
}
