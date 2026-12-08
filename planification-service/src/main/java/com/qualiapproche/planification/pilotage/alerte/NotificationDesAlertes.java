package com.qualiapproche.planification.pilotage.alerte;

import com.qualiapproche.common.dto.DepotNotificationDto;
import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.enumeration.GraviteNotification;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.Courriels;
import com.qualiapproche.common.messagerie.courriel.EmailCta;
import com.qualiapproche.common.messagerie.courriel.EmailHighlight;
import com.qualiapproche.common.messagerie.courriel.EmailMetaItem;
import com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload;
import com.qualiapproche.common.messagerie.courriel.EmailTone;
import com.qualiapproche.planification.messagerie.MessageSortant;
import com.qualiapproche.planification.pilotage.parametrage.CodesPilotage;
import com.qualiapproche.planification.pilotage.parametrage.NiveauAlerte;
import com.qualiapproche.planification.pilotage.parametrage.TypeAlerte;
import com.qualiapproche.planification.pilotage.habilitation.Habilitations;
import com.qualiapproche.planification.pilotage.processus.ReferentielClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Prévient le pilote et les copilotes d'une alerte nouvelle, selon son niveau : dans la cloche de
 * QUALI SIRA, et par courriel (paramétrage des niveaux d'alerte).
 *
 * <p>Tout passe par la boîte d'envoi, publiée après la transaction et rejouée si le courtier est
 * injoignable. Si l'annuaire l'est, rien ne part et l'alerte reste « non notifiée » : la ronde du
 * lendemain la reprend (UC-24, exception 3a).</p>
 *
 * <p>Le courriel est décrit, pas rendu : workflow-service le met en page dans le gabarit maître
 * QualiSira, à la couleur de la gravité de l'alerte.</p>
 */
@Slf4j
@Component
public class NotificationDesAlertes {

    static final String SOURCE = "PILOTAGE";

    private final Habilitations habilitations;
    private final ReferentielClient referentiel;
    private final BoiteDEnvoi<MessageSortant> boite;
    private final Courriels courriels;
    private final String lienProcessus;

    public NotificationDesAlertes(Habilitations habilitations, ReferentielClient referentiel, BoiteDEnvoi<MessageSortant> boite,
                                  Courriels courriels,
                                  @Value("${qualisira.pilotage.lien-processus:}") String lienProcessus) {
        this.habilitations = habilitations;
        this.referentiel = referentiel;
        this.boite = boite;
        this.courriels = courriels;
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
                courriels.envoyerGabarit(d.getEmail(), null, "Alerte " + niveau.getLibelle() + " — " + processus,
                        courriel(alerte, regle, niveau, processus, lien, d.getNomComplet()), "pilotage-alerte");
            }
        }
        return true;
    }

    /** Le contenu du courriel d'alerte, à mettre en page dans le gabarit maître. */
    static EmailTemplatePayload courriel(AlertePilotage alerte, TypeAlerte regle, NiveauAlerte niveau, String processus,
                                         String lien, String nomComplet) {
        return EmailTemplatePayload.builder()
                .tone(ton(niveau))
                .module("Pilotage")
                .kicker("Alerte " + niveau.getLibelle())
                .code(regle.getCode())
                .title("Le pilotage du processus signale une alerte")
                .preheader(alerte.getMessage() + " — " + processus)
                .recipientName(nomComplet)
                .paragraphs(List.of("Le dispositif de pilotage du processus « " + processus
                        + " » a détecté une situation qui demande votre attention."))
                .highlight(EmailHighlight.callout("Détail de l'alerte", alerte.getMessage(), null))
                .metadata(List.of(
                        new EmailMetaItem("Processus", processus),
                        new EmailMetaItem("Niveau", regle.getCode() == null ? niveau.getLibelle()
                                : niveau.getLibelle() + " (" + regle.getCode() + ")")))
                .recommendedAction(regle.getActionRecommandee())
                .cta(lien == null ? null : new EmailCta("Ouvrir le tableau de bord du processus", lien))
                .reason("Vous recevez ce message en tant que pilote ou copilote du processus.")
                .build();
    }

    /** Même échelle que la cloche : critique en rouge, élevé en orange, le reste en information. */
    static EmailTone ton(NiveauAlerte niveau) {
        return switch (gravite(niveau)) {
            case URGENT -> EmailTone.DANGER;
            case ATTENTION -> EmailTone.WARNING;
            default -> EmailTone.INFO;
        };
    }

    /** Le pilote et les copilotes du processus, une fois chacun : son équipe nommée (UC-20). */
    private List<DestinataireDto> destinataires(UUID structureId) {
        return habilitations.equipe(structureId).tous();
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
