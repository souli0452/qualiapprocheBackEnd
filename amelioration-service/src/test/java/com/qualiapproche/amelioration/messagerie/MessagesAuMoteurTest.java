package com.qualiapproche.amelioration.messagerie;

import com.qualiapproche.common.dto.DepotNotificationDto;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.FaitDuDossier;
import com.qualiapproche.common.messagerie.RessourceSupprimee;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

/** Chaque message au moteur part par la boîte d'envoi, vers sa file, avec son type. */
class MessagesAuMoteurTest {

    @SuppressWarnings("unchecked")
    private final BoiteDEnvoi<MessageSortant> boite = Mockito.mock(BoiteDEnvoi.class);
    private final MessagesAuMoteur messages = new MessagesAuMoteur(boite);
    private final UUID dossier = UUID.randomUUID();

    private Object depose(String file, String type) {
        ArgumentCaptor<Object> contenu = ArgumentCaptor.forClass(Object.class);
        verify(boite).deposer(eq(file), eq(type), contenu.capture());
        return contenu.getValue();
    }

    @Test
    @DisplayName("Un fait part daté, vers la file des faits")
    void un_fait_part_date() {
        messages.declarerFait(dossier, "PLANS_SOLDES", true);

        FaitDuDossier fait = (FaitDuDossier) depose(AdressesMessagerie.FAITS_DES_DOSSIERS,
                AdressesMessagerie.TYPE_FAIT_DU_DOSSIER);
        assertThat(fait.getRessourceId()).isEqualTo(dossier);
        assertThat(fait.getFait()).isEqualTo("PLANS_SOLDES");
        assertThat(fait.isEtabli()).isTrue();
        assertThat(fait.getDeclareLe()).isNotNull();
    }

    @Test
    @DisplayName("Une suppression part vers la file des ressources supprimées")
    void une_suppression_part() {
        messages.oublierRessource(dossier);

        assertThat(((RessourceSupprimee) depose(AdressesMessagerie.RESSOURCES_SUPPRIMEES,
                AdressesMessagerie.TYPE_RESSOURCE_SUPPRIMEE)).getRessourceId()).isEqualTo(dossier);
    }

    @Test
    @DisplayName("Une notification part telle quelle vers la file des dépôts")
    void une_notification_part() {
        DepotNotificationDto depot = DepotNotificationDto.builder().destinataireId("agent").cleUnicite("cle").build();

        messages.deposerNotification(depot);

        assertThat(depose(AdressesMessagerie.DEPOTS_DE_NOTIFICATION, AdressesMessagerie.TYPE_DEPOT_DE_NOTIFICATION))
                .isSameAs(depot);
    }
}
