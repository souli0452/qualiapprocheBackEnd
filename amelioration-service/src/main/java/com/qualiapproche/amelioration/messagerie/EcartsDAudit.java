package com.qualiapproche.amelioration.messagerie;

import com.qualiapproche.amelioration.config.JetonDuService;
import com.qualiapproche.amelioration.service.impl.NonConformitesDAuditService;
import com.qualiapproche.common.dto.NonConformiteDAuditDto;
import com.qualiapproche.common.dto.NonConformiteDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.EcartDAudit;
import com.qualiapproche.common.messagerie.EcartDAuditTransmis;
import com.qualiapproche.common.messagerie.LecteurDeMessages;
import com.qualiapproche.common.utils.IdentiteDeleguee;
import jakarta.jms.Message;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

/**
 * Reçoit les écarts d'audit publiés, en ouvre les dossiers de non-conformité, et répond à
 * evaluation-service avec le dossier ouvert.
 *
 * <p>Le dossier s'ouvre et se soumet <b>au nom de l'auditeur</b> qui a publié l'écart
 * ({@link IdentiteDeleguee#pourUnMessage}) : il en est le créateur, il le retrouve dans ses
 * dossiers, et le pilote le reçoit comme s'il l'avait transmis lui-même.</p>
 *
 * <p><b>Pas de transaction englobante.</b> La création doit être validée avant la soumission : le
 * moteur revient vers ce service pendant qu'il la traite. Pas de table de dédoublonnage non plus :
 * la clé d'origine en tient lieu — un message relivré rend le dossier déjà ouvert, sans le
 * soumettre une seconde fois, et la réponse repart, ce qui est sans effet si elle était déjà
 * arrivée.</p>
 *
 * <p>Une erreur passagère (Keycloak, base, moteur) rend le message au courtier, qui le relivre.
 * Un écart que ce service refuse pour de bon — structure auditée invalide — est journalisé puis
 * acquitté : relivré, il échouerait de même. Il reste alors sans dossier côté audit, où la
 * reprise le renverra une fois corrigé.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EcartsDAudit {

    private final NonConformitesDAuditService service;
    private final BoiteDEnvoi<MessageSortant> boiteDEnvoi;
    private final JetonDuService jetonDuService;
    private final LecteurDeMessages lecteur;

    @JmsListener(destination = AdressesMessagerie.ECARTS_D_AUDIT)
    public void surMessage(Message message) {
        lecteur.lire(message, EcartDAudit.class).ifPresent(ecart -> recevoir(ecart, lecteur.identifiant(message)));
    }

    public void recevoir(EcartDAudit message, String identifiant) {
        NonConformiteDAuditDto ecart = message.getEcart();
        if (message.isRattrapage()) {
            rattraper(ecart, identifiant);
            return;
        }
        if (ecart == null || ecart.getCleOrigine() == null || ecart.getCleOrigine().isBlank()
                || message.getAuteurId() == null || message.getAuteurId().isBlank()
                || message.getDirectionId() == null) {
            // Ne guérira pas : relivré, il reviendrait trois jours durant.
            log.error("Écart d'audit {} écarté : clé d'origine, auteur ou direction absent.", identifiant);
            return;
        }
        String jeton = jetonDuService.obtenir();
        if (jeton == null) {
            // Passager : le courtier relivrera.
            throw new IllegalStateException("Jeton du service indisponible : l'écart " + ecart.getCleOrigine()
                    + " sera relivré.");
        }

        NonConformiteDto dossier;
        try {
            dossier = IdentiteDeleguee.pourUnMessage(jeton, message.getAuteurId(), message.getAuteurNom(),
                    message.getDirectionId(), () -> ouvrirOuRetrouver(ecart, message.getAuteurId().strip()));
        } catch (BusinessException refus) {
            log.error("Écart d'audit {} refusé par le module Non-conformités, sans nouvelle livraison : {}",
                    ecart.getCleOrigine(), refus.getMessage());
            return;
        }

        repondre(ecart.getCleOrigine(), dossier);
    }

    /** Renvoie le numéro du dossier déjà ouvert pour cet écart ; n'en ouvre jamais. */
    private void rattraper(NonConformiteDAuditDto ecart, String identifiant) {
        if (ecart == null || ecart.getCleOrigine() == null || ecart.getCleOrigine().isBlank()) {
            log.error("Rattrapage {} écarté : clé d'origine absente.", identifiant);
            return;
        }
        service.dejaOuverte(ecart.getCleOrigine()).ifPresentOrElse(
                dossier -> repondre(ecart.getCleOrigine(), dossier),
                () -> log.warn("Rattrapage du numéro de l'écart {} : aucun dossier ne porte cette clé.",
                        ecart.getCleOrigine()));
    }

    private void repondre(String cleOrigine, NonConformiteDto dossier) {
        boiteDEnvoi.deposer(AdressesMessagerie.ECARTS_D_AUDIT_TRANSMIS, AdressesMessagerie.TYPE_ECART_D_AUDIT_TRANSMIS,
                EcartDAuditTransmis.builder()
                        .cleOrigine(cleOrigine)
                        .nonConformiteId(dossier.getId())
                        .numeroReference(dossier.getNumeroReference())
                        .build());
    }

    private NonConformiteDto ouvrirOuRetrouver(NonConformiteDAuditDto ecart, String auteur) {
        return service.dejaOuverte(ecart.getCleOrigine()).orElseGet(() -> {
            NonConformiteDto creee;
            try {
                creee = service.ouvrir(ecart);
            } catch (org.springframework.dao.DataIntegrityViolationException course) {
                // Une livraison concurrente du même écart vient d'ouvrir le dossier : on le rend.
                return service.dejaOuverte(ecart.getCleOrigine()).orElseThrow(() -> course);
            }
            return ecart.isSoumettre() ? service.soumettrePourLAuteur(creee.getId(), auteur) : creee;
        });
    }
}
