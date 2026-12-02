package com.qualiapproche.planification.pilotage.notification;

import com.qualiapproche.common.dto.DepotNotificationDto;
import com.qualiapproche.common.enumeration.GraviteNotification;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.planification.messagerie.MessageSortant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * La cloche d'une personne, depuis l'espace de pilotage : une notification déposée dans la boîte
 * d'envoi, qui part avec la transaction ou pas du tout, et mène au processus concerné.
 */
@Component
public class Cloche {

    private final BoiteDEnvoi<MessageSortant> boite;
    private final String lienProcessus;

    public Cloche(BoiteDEnvoi<MessageSortant> boite, @Value("${qualisira.pilotage.lien-processus:}") String lienProcessus) {
        this.boite = boite;
        this.lienProcessus = lienProcessus;
    }

    /**
     * @param cleUnicite une même clé ne sonne qu'une fois
     * @param objetId    ce dont il s'agit (le processus, un résultat), et {@code objetType} son type
     */
    public void sonner(String destinataireId, String cleUnicite, String code, String titre, String message,
                       UUID processusId, String objetId, String objetType) {
        String lien = lienProcessus == null || lienProcessus.isBlank() || processusId == null
                ? null : lienProcessus.replace("{id}", processusId.toString());
        boite.deposer(AdressesMessagerie.DEPOTS_DE_NOTIFICATION, AdressesMessagerie.TYPE_DEPOT_DE_NOTIFICATION,
                DepotNotificationDto.builder()
                        .destinataireId(destinataireId)
                        .cleUnicite(cleUnicite)
                        .code(code)
                        .source("PILOTAGE")
                        .titre(titre)
                        .message(message)
                        .resourceId(objetId)
                        .resourceType(objetType)
                        .lien(lien)
                        .gravite(GraviteNotification.INFO)
                        .reveiller(false)
                        .build());
    }
}
