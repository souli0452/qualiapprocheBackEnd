package com.qualiapproche.planification.pilotage.alerte;

import com.qualiapproche.common.dto.DepotNotificationDto;
import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.enumeration.GraviteNotification;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.Courriels;
import com.qualiapproche.planification.messagerie.MessageSortant;
import com.qualiapproche.planification.pilotage.parametrage.CodesPilotage;
import com.qualiapproche.planification.pilotage.parametrage.NiveauAlerte;
import com.qualiapproche.planification.pilotage.parametrage.TypeAlerte;
import com.qualiapproche.planification.pilotage.processus.AnnuaireClient;
import com.qualiapproche.planification.pilotage.processus.ReferentielClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Prévient le pilote et les copilotes d'une alerte nouvelle, selon son niveau : dans la cloche de
 * QUALI SIRA, et par courriel (paramétrage des niveaux d'alerte).
 *
 * <p>Tout passe par la boîte d'envoi, publiée après la transaction et rejouée si le courtier est
 * injoignable. Si l'annuaire l'est, rien ne part et l'alerte reste « non notifiée » : la ronde du
 * lendemain la reprend (UC-24, exception 3a).</p>
 */
@Slf4j
@Component
public class NotificationDesAlertes {

    static final String GABARIT = "courriel/alertePilotage";
    static final String SOURCE = "PILOTAGE";

    private final AnnuaireClient annuaire;
    private final ReferentielClient referentiel;
    private final BoiteDEnvoi<MessageSortant> boite;
    private final Courriels courriels;
    private final TemplateEngine gabarits;
    private final String lienProcessus;

    public NotificationDesAlertes(AnnuaireClient annuaire, ReferentielClient referentiel, BoiteDEnvoi<MessageSortant> boite,
                                  Courriels courriels, TemplateEngine gabarits,
                                  @Value("${qualisira.pilotage.lien-processus:}") String lienProcessus) {
        this.annuaire = annuaire;
        this.referentiel = referentiel;
        this.boite = boite;
        this.courriels = courriels;
        this.gabarits = gabarits;
        this.lienProcessus = lienProcessus;
    }

    /**
     * Notifie une alerte. Rend vrai si la notification est partie — ou si son niveau n'en demande
     * aucune —, faux si elle est à reprendre.
     */
    public boolean notifier(AlertePilotage alerte, TypeAlerte regle, NiveauAlerte niveau) {
        if (!niveau.isNotifierCloche() && !niveau.isNotifierEmail()) {
            return true;
        }
        List<DestinataireDto> destinataires;
        String processus;
        try {
            destinataires = destinataires(alerte.getStructureId());
            processus = nomDuProcessus(alerte.getStructureId());
        } catch (RuntimeException e) {
            log.warn("Alerte {} non notifiée : annuaire ou référentiel injoignable ({}). La ronde la reprendra.",
                    alerte.getId(), e.getMessage());
            return false;
        }
        String lien = lienProcessus == null || lienProcessus.isBlank() ? null
                : lienProcessus.replace("{id}", alerte.getStructureId().toString());
        for (DestinataireDto d : destinataires) {
            if (niveau.isNotifierCloche() && d.getUserId() != null) {
                boite.deposer(AdressesMessagerie.DEPOTS_DE_NOTIFICATION, AdressesMessagerie.TYPE_DEPOT_DE_NOTIFICATION,
                        DepotNotificationDto.builder()
                                .destinataireId(d.getUserId())
                                .cleUnicite("PILOTAGE_ALERTE:" + alerte.getId())
                                .code("PILOTAGE_" + regle.getCode())
                                .source(SOURCE)
                                .titre("Alerte " + niveau.getLibelle() + " — " + processus)
                                .message(alerte.getMessage())
                                .resourceId(alerte.getObjetId().toString())
                                .resourceType(alerte.getObjetType().name())
                                .lien(lien)
                                .gravite(gravite(niveau))
                                .reveiller(true)
                                .build());
            }
            if (niveau.isNotifierEmail() && d.getEmail() != null && !d.getEmail().isBlank()) {
                Context contexte = new Context();
                contexte.setVariable("nomComplet", d.getNomComplet() == null ? "" : d.getNomComplet());
                contexte.setVariable("niveau", niveau.getLibelle());
                contexte.setVariable("couleur", niveau.getCouleur());
                contexte.setVariable("regle", regle.getCode());
                contexte.setVariable("processus", processus);
                contexte.setVariable("message", alerte.getMessage());
                contexte.setVariable("action", regle.getActionRecommandee());
                contexte.setVariable("lien", lien);
                courriels.envoyer(d.getEmail(), null, "Alerte " + niveau.getLibelle() + " — " + processus,
                        gabarits.process(GABARIT, contexte), "pilotage-alerte");
            }
        }
        return true;
    }

    /** Le pilote et les copilotes du processus, une fois chacun. */
    private List<DestinataireDto> destinataires(UUID structureId) {
        Map<String, DestinataireDto> parPersonne = new LinkedHashMap<>();
        for (String role : List.of("PILOTE", "COPILOTE")) {
            List<DestinataireDto> porteurs = annuaire.porteursDuRole(role, structureId.toString());
            for (DestinataireDto d : porteurs == null ? List.<DestinataireDto>of() : porteurs) {
                parPersonne.putIfAbsent(d.getUserId() != null ? d.getUserId() : d.getEmail(), d);
            }
        }
        return new ArrayList<>(parPersonne.values());
    }

    private String nomDuProcessus(UUID structureId) {
        StructureDto structure = referentiel.structure(structureId);
        return structure == null || structure.getLibelleLong() == null ? "—" : structure.getLibelleLong();
    }

    /** Critique : urgent ; Élevé : à regarder ; le reste : information. */
    static GraviteNotification gravite(NiveauAlerte niveau) {
        if (CodesPilotage.CRITIQUE.equals(niveau.getCode())) {
            return GraviteNotification.URGENT;
        }
        return CodesPilotage.ELEVE.equals(niveau.getCode()) ? GraviteNotification.ATTENTION : GraviteNotification.INFO;
    }
}
