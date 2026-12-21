package com.qualiapproche.planification.pilotage.notification;

import com.qualiapproche.common.dto.DepotNotificationDto;
import com.qualiapproche.common.enumeration.GraviteNotification;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.planification.messagerie.MessageSortant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * La cloche d'une personne : une notification déposée dans la boîte d'envoi, qui part avec la
 * transaction ou pas du tout, et mène au processus concerné. Le pilotage et le registre des
 * risques la partagent ; chacun s'y annonce par sa {@link Source}, qui fixe le libellé de la
 * provenance et l'écran ouvert par le lien.
 */
@Component
public class Cloche {

    /** D'où part la notification : le pilotage par processus ou le registre des risques. */
    public enum Source {
        PILOTAGE,
        RISQUE
    }

    private final BoiteDEnvoi<MessageSortant> boite;
    private final Map<Source, String> liens = new EnumMap<>(Source.class);

    public Cloche(BoiteDEnvoi<MessageSortant> boite,
                  @Value("${qualisira.pilotage.lien-processus:}") String lienPilotage,
                  @Value("${qualisira.risques.lien-processus:}") String lienRisques) {
        this.boite = boite;
        liens.put(Source.PILOTAGE, lienPilotage);
        liens.put(Source.RISQUE, lienRisques);
    }

    /**
     * @param cleUnicite une même clé ne sonne qu'une fois
     * @param objetId    ce dont il s'agit (le processus, un résultat), et {@code objetType} son type
     */
    public void sonner(String destinataireId, String cleUnicite, String code, String titre, String message,
                       UUID processusId, String objetId, String objetType) {
        sonner(Source.PILOTAGE, destinataireId, cleUnicite, code, titre, message, processusId, objetId, objetType,
                GraviteNotification.INFO);
    }

    /** Variante dont la gravité suit l'urgence de l'échéance ou de la décision. */
    public void sonner(String destinataireId, String cleUnicite, String code, String titre, String message,
                       UUID processusId, String objetId, String objetType, GraviteNotification gravite) {
        sonner(Source.PILOTAGE, destinataireId, cleUnicite, code, titre, message, processusId, objetId, objetType, gravite);
    }

    /** Depuis une autre source que le pilotage, gravité ordinaire. */
    public void sonner(Source source, String destinataireId, String cleUnicite, String code, String titre, String message,
                       UUID processusId, String objetId, String objetType) {
        sonner(source, destinataireId, cleUnicite, code, titre, message, processusId, objetId, objetType,
                GraviteNotification.INFO);
    }

    public void sonner(Source source, String destinataireId, String cleUnicite, String code, String titre, String message,
                       UUID processusId, String objetId, String objetType, GraviteNotification gravite) {
        String modele = liens.get(source);
        String lien = modele == null || modele.isBlank() || processusId == null
                ? null : modele.replace("{id}", processusId.toString());
        boite.deposer(AdressesMessagerie.DEPOTS_DE_NOTIFICATION, AdressesMessagerie.TYPE_DEPOT_DE_NOTIFICATION,
                DepotNotificationDto.builder()
                        .destinataireId(destinataireId)
                        .cleUnicite(cleUnicite)
                        .code(code)
                        .source(source.name())
                        .titre(titre)
                        .message(message)
                        .resourceId(objetId)
                        .resourceType(objetType)
                        .lien(lien)
                        .gravite(gravite)
                        .reveiller(false)
                        .build());
    }
}
