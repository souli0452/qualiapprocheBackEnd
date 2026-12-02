package com.qualiapproche.planification.pilotage.habilitation;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.pilotage.processus.AnnuaireClient;
import com.qualiapproche.planification.pilotage.processus.RoleSurLeProcessus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Qui décide des résultats soumis : le pilote nommé, titulaire du dossier dans le circuit. */
class HabilitationsTest {

    private static final UUID GSI = UUID.randomUUID();

    private final HabilitationProcessusRepository depot = mock(HabilitationProcessusRepository.class);

    private Habilitations habilitations(boolean repli) {
        return new Habilitations(depot, mock(PermissionChecker.class), mock(AnnuaireClient.class), repli);
    }

    @Test
    @DisplayName("Le pilote nommé est le titulaire, en transition comme après")
    void pilote_nomme() {
        when(depot.findByStructureIdAndRoleAndDateFinIsNull(GSI, RoleSurLeProcessus.PILOTE))
                .thenReturn(Optional.of(HabilitationProcessus.builder().utilisateurId("awa").build()));

        assertThat(habilitations(true).titulaireDesDecisions(GSI)).contains("awa");
        assertThat(habilitations(false).titulaireDesDecisions(GSI)).contains("awa");
    }

    @Test
    @DisplayName("En transition, un processus sans équipe n'a pas de titulaire : le circuit s'en tient au rôle")
    void transition_sans_equipe() {
        when(depot.findByStructureIdAndRoleAndDateFinIsNull(GSI, RoleSurLeProcessus.PILOTE)).thenReturn(Optional.empty());
        when(depot.existsByStructureIdAndDateFinIsNull(GSI)).thenReturn(false);

        assertThat(habilitations(true).titulaireDesDecisions(GSI)).isEmpty();
    }

    @Test
    @DisplayName("Sans pilote nommé hors transition — ou avec une équipe sans pilote — personne ne décide : 409")
    void personne_ne_decide() {
        when(depot.findByStructureIdAndRoleAndDateFinIsNull(GSI, RoleSurLeProcessus.PILOTE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> habilitations(false).titulaireDesDecisions(GSI))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));

        when(depot.existsByStructureIdAndDateFinIsNull(GSI)).thenReturn(true);
        assertThatThrownBy(() -> habilitations(true).titulaireDesDecisions(GSI)).isInstanceOf(BusinessException.class);
    }
}
