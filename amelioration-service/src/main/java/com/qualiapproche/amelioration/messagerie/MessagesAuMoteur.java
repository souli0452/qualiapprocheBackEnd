package com.qualiapproche.amelioration.messagerie;

import com.qualiapproche.common.dto.DepotNotificationDto;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.DemandeDeCourriel;
import com.qualiapproche.common.messagerie.FaitDuDossier;
import com.qualiapproche.common.messagerie.RessourceSupprimee;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Ce que ce module dit au moteur de circuit sans attendre de réponse, par le courtier.
 *
 * <p>Chaque message est déposé dans la boîte d'envoi, donc dans la transaction du geste qui le
 * motive : il ne part que si ce geste est validé, et il est retenté jusqu'à être livré. Ces trois
 * gestes passaient par HTTP, et leur échec n'était que journalisé — une transition restait fermée,
 * une instance comptée pour rien, une alerte jamais vue.</p>
 */
@Component
@RequiredArgsConstructor
public class MessagesAuMoteur {

    private final BoiteDEnvoi<MessageSortant> boiteDEnvoi;
    private final Clock horloge = Clock.systemUTC();

    /** Un fait sur un dossier, daté : le moteur ignore une déclaration plus ancienne que la sienne. */
    public void declarerFait(UUID ressourceId, String fait, boolean etabli) {
        boiteDEnvoi.deposer(AdressesMessagerie.FAITS_DES_DOSSIERS, AdressesMessagerie.TYPE_FAIT_DU_DOSSIER,
                FaitDuDossier.builder().ressourceId(ressourceId).fait(fait).etabli(etabli)
                        .declareLe(Instant.now(horloge)).build());
    }

    /** Le dossier est supprimé ici : le moteur en efface le circuit et les lignes de boîte de réception. */
    public void oublierRessource(UUID ressourceId) {
        boiteDEnvoi.deposer(AdressesMessagerie.RESSOURCES_SUPPRIMEES, AdressesMessagerie.TYPE_RESSOURCE_SUPPRIMEE,
                RessourceSupprimee.builder().ressourceId(ressourceId).build());
    }

    /** Un courriel rédigé par le moteur, hors de tout franchissement d'étape. */
    public void demanderCourriel(DemandeDeCourriel demande) {
        boiteDEnvoi.deposer(AdressesMessagerie.DEMANDES_DE_COURRIEL, AdressesMessagerie.TYPE_DEMANDE_DE_COURRIEL, demande);
    }

    /** Une notification à déposer dans la boîte de réception de quelqu'un. */
    public void deposerNotification(DepotNotificationDto depot) {
        boiteDEnvoi.deposer(AdressesMessagerie.DEPOTS_DE_NOTIFICATION, AdressesMessagerie.TYPE_DEPOT_DE_NOTIFICATION,
                depot);
    }
}
