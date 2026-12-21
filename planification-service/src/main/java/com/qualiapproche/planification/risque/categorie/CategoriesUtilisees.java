package com.qualiapproche.planification.risque.categorie;

import java.util.UUID;

/**
 * Ce que les fiches font des catégories : combien les portent, et la recopie du libellé quand
 * une catégorie est renommée. Réalisé par le registre et les opportunités, qui gardent le libellé
 * pour l'affichage.
 */
public interface CategoriesUtilisees {

    long utilisations(UUID categorieId);

    void renommer(UUID categorieId, String libelle);
}
