package com.qualiapproche.planification.service;

import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.common.enumeration.GraviteNotification;
import com.qualiapproche.common.enumeration.TypeRemontee;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.DemandeDeCourriel;
import com.qualiapproche.planification.client.AnnuaireDesQualifieurs;
import com.qualiapproche.planification.entities.PropositionRemontee;
import com.qualiapproche.planification.messagerie.MessageSortant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationsRemontee implements NotificationRemontee {

    private static final String ROLE_QUALIFIEUR = "RISK_MANAGER";

    private final AnnuaireDesQualifieurs annuaire;
    private final Cloche cloche;
    private final BoiteDEnvoi<MessageSortant> boite;

    @Override
    public void aQualifier(PropositionRemontee proposition) {
        notifierQualifieurs(proposition, "REMONTREE_A_QUALIFIER", "Remontée à qualifier",
                "La NC " + proposition.getNumeroNc() + " a produit " + proposition.getReference() + ".",
                GraviteNotification.INFO);
        demanderLeCourriel(proposition);
    }

    /** Le courriel M9 : rédigé par le moteur de circuit, dont les modèles se modifient à l'écran. */
    private void demanderLeCourriel(PropositionRemontee proposition) {
        Map<String, String> valeurs = new HashMap<>();
        valeurs.put("reference", proposition.getReference());
        valeurs.put("intitule", proposition.getIntitule());
        valeurs.put("typeRemontee", proposition.getTypeRetenu() == TypeRemontee.OPPORTUNITE ? "opportunité" : "risque");
        valeurs.put("referenceNc", proposition.getNumeroNc());
        valeurs.put("createur", proposition.getDeclareParNom());
        valeurs.put("dateEcheance", DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZoneId.systemDefault())
                .format(proposition.getEcheanceQualificationLe()));
        boite.deposer(AdressesMessagerie.DEMANDES_DE_COURRIEL, AdressesMessagerie.TYPE_DEMANDE_DE_COURRIEL,
                DemandeDeCourriel.builder().modele("remonteeAQualifier").typeRessource("PROPOSITION_REMONTEE")
                        .ressourceId(proposition.getId()).destinataires(ROLE_QUALIFIEUR).valeurs(valeurs).build());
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
