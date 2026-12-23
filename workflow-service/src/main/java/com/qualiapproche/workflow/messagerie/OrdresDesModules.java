package com.qualiapproche.workflow.messagerie;

import com.qualiapproche.common.dto.DepotNotificationDto;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.Dedoublonnage;
import com.qualiapproche.common.messagerie.DemandeDeCourriel;
import com.qualiapproche.common.messagerie.DescriptionDuDossier;
import com.qualiapproche.common.messagerie.FaitDuDossier;
import com.qualiapproche.common.messagerie.LecteurDeMessages;
import com.qualiapproche.common.messagerie.RessourceSupprimee;
import com.qualiapproche.workflow.event.NotificateurEtapeParEmail;
import com.qualiapproche.workflow.service.DescriptionsDesDossiers;
import com.qualiapproche.workflow.service.NotificationsUtilisateurService;
import com.qualiapproche.workflow.service.WorkflowService;
import jakarta.jms.Message;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ce que les modules disent au moteur sans attendre de réponse : un fait sur un dossier, un
 * dossier supprimé ou décrit, une notification à déposer, un courriel à envoyer.
 *
 * <p>Les premiers de ces gestes passaient par HTTP, et leur échec était avalé chez l'appelant : un fait
 * perdu laissait une transition fermée, un oubli perdu une instance comptée pour toujours, une
 * notification perdue une alerte jamais vue. Par le courtier, ils arrivent. Chaque message est
 * traité une fois ({@link Dedoublonnage}) dans la transaction qui l'applique : un échec annule
 * les deux, et le courtier le relivre.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrdresDesModules {

    private final WorkflowService workflowService;
    private final NotificationsUtilisateurService notifications;
    private final DescriptionsDesDossiers descriptions;
    private final NotificateurEtapeParEmail courriels;
    private final Dedoublonnage<MessageTraite> dedoublonnage;
    private final LecteurDeMessages lecteur;

    @Transactional
    @JmsListener(destination = AdressesMessagerie.FAITS_DES_DOSSIERS)
    public void surFait(Message message) {
        lecteur.lire(message, FaitDuDossier.class).ifPresent(f -> appliquer(f, lecteur.identifiant(message)));
    }

    public void appliquer(FaitDuDossier fait, String identifiant) {
        if (fait.getRessourceId() == null || fait.getFait() == null || fait.getFait().isBlank()) {
            log.error("Fait {} écarté : dossier ou fait absent.", identifiant);
            return;
        }
        if (!dedoublonnage.premiereLivraison(identifiant)) {
            return;
        }
        workflowService.declarerFait(fait.getRessourceId(), fait.getFait(), fait.isEtabli(), fait.getDeclareLe());
    }

    @Transactional
    @JmsListener(destination = AdressesMessagerie.RESSOURCES_SUPPRIMEES)
    public void surSuppression(Message message) {
        lecteur.lire(message, RessourceSupprimee.class).ifPresent(r -> oublier(r, lecteur.identifiant(message)));
    }

    public void oublier(RessourceSupprimee ressource, String identifiant) {
        if (ressource.getRessourceId() == null) {
            log.error("Suppression {} écartée : dossier absent.", identifiant);
            return;
        }
        if (!dedoublonnage.premiereLivraison(identifiant)) {
            return;
        }
        int instances = workflowService.oublierRessource(ressource.getRessourceId());
        descriptions.oublier(ressource.getRessourceId());
        int lignes = notifications.oublierRessource(ressource.getRessourceId());
        log.info("Ressource {} supprimée chez son module : {} instance(s) et {} ligne(s) de boîte de réception"
                + " effacées.", ressource.getRessourceId(), instances, lignes);
    }

    @Transactional
    @JmsListener(destination = AdressesMessagerie.DEPOTS_DE_NOTIFICATION)
    public void surDepot(Message message) {
        lecteur.lire(message, DepotNotificationDto.class).ifPresent(d -> deposer(d, lecteur.identifiant(message)));
    }

    public void deposer(DepotNotificationDto depot, String identifiant) {
        if (!dedoublonnage.premiereLivraison(identifiant)) {
            return;
        }
        notifications.deposer(depot);
    }

    @Transactional
    @JmsListener(destination = AdressesMessagerie.DESCRIPTIONS_DES_DOSSIERS)
    public void surDescription(Message message) {
        lecteur.lire(message, DescriptionDuDossier.class).ifPresent(d -> decrire(d, lecteur.identifiant(message)));
    }

    public void decrire(DescriptionDuDossier description, String identifiant) {
        if (description.getRessourceId() == null) {
            log.error("Description {} écartée : dossier absent.", identifiant);
            return;
        }
        if (dedoublonnage.premiereLivraison(identifiant)) {
            descriptions.enregistrer(description);
        }
    }

    @Transactional
    @JmsListener(destination = AdressesMessagerie.DEMANDES_DE_COURRIEL)
    public void surDemandeDeCourriel(Message message) {
        lecteur.lire(message, DemandeDeCourriel.class).ifPresent(d -> envoyer(d, lecteur.identifiant(message)));
    }

    public void envoyer(DemandeDeCourriel demande, String identifiant) {
        if (demande.getModele() == null || demande.getDestinataires() == null) {
            log.error("Demande de courriel {} écartée : modèle ou destinataires absents.", identifiant);
            return;
        }
        if (dedoublonnage.premiereLivraison(identifiant)) {
            courriels.surDemande(demande);
        }
    }
}
