package com.qualiapproche.planification.remontee;

import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.common.enumeration.GraviteNotification;
import com.qualiapproche.planification.pilotage.notification.Cloche;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationsRemontee implements NotificationRemontee {

    private static final String ROLE_QUALIFIEUR = "RISK_MANAGER";

    private final AnnuaireDesQualifieurs annuaire;
    private final Cloche cloche;

    @Override
    public void aQualifier(PropositionRemontee proposition) {
        notifierQualifieurs(proposition, "REMONTREE_A_QUALIFIER", "Remontée à qualifier",
                "La NC " + proposition.getNumeroNc() + " a produit " + proposition.getReference() + ".",
                GraviteNotification.INFO);
    }

    @Override
    public void horsDelai(PropositionRemontee proposition) {
        notifierQualifieurs(proposition, "REMONTREE_HORS_DELAI", "Qualification hors délai",
                proposition.getReference() + " devait être qualifiée avant " + proposition.getEcheanceQualificationLe() + ".",
                GraviteNotification.ATTENTION);
    }

    @Override
    public void ncRattachee(PropositionRemontee proposition, UUID risqueId, String responsableId) {
        if (responsableId == null || responsableId.isBlank()) {
            return;
        }
        try {
            cloche.sonner(Cloche.Source.RISQUE, responsableId, "NC_RATTACHEE:" + proposition.getId() + ":" + risqueId,
                    "NC_RATTACHEE", "NC rattachée à votre risque",
                    "La NC " + proposition.getNumeroNc() + " et sa cause ont été rattachées par "
                            + proposition.getReference() + ".", null, risqueId.toString(), "RISQUE",
                    GraviteNotification.ATTENTION);
        } catch (RuntimeException e) {
            log.warn("Notification NC_RATTACHEE impossible pour {} : {}", responsableId, e.getMessage());
        }
    }

    private void notifierQualifieurs(PropositionRemontee proposition, String code,
                                     String titre, String message, GraviteNotification gravite) {
        try {
            List<DestinataireDto> qualifieurs = annuaire.porteursDuRole(ROLE_QUALIFIEUR, null);
            for (DestinataireDto qualifieur : qualifieurs) {
                cloche.sonner(Cloche.Source.RISQUE, qualifieur.getUserId(), code + ":" + proposition.getDeclarationId(),
                        code, titre, message, null, proposition.getId().toString(), "PROPOSITION_REMONTEE", gravite);
            }
        } catch (RuntimeException e) {
            log.warn("Notification {} impossible pour {} : {}", code, proposition.getReference(), e.getMessage());
        }
    }
}
