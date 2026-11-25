package com.qualiapproche.common.messagerie;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * Un module a supprimé l'un de ses dossiers : le moteur en efface le circuit et les lignes de
 * boîte de réception. Déposé dans la transaction qui supprime, il ne part que si la suppression
 * est validée ; perdu, il laissait une instance « en cours » comptée pour toujours.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RessourceSupprimee {
    private UUID ressourceId;
}
