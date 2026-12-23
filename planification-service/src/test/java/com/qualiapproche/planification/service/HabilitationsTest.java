package com.qualiapproche.planification.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.client.AnnuaireClient;
import com.qualiapproche.planification.entities.HabilitationProcessus;
import com.qualiapproche.planification.enumeration.RoleSurLeProcessus;
import com.qualiapproche.planification.repository.HabilitationProcessusRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.List;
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

    private final AnnuaireClient annuaire = mock(AnnuaireClient.class);

    private Habilitations habilitations(boolean repli) {
        return new Habilitations(depot, mock(PermissionChecker.class), annuaire, repli);
    }

    private static DestinataireDto porteur(String id) {
        return DestinataireDto.builder().userId(id).nomComplet("Nom de " + id).build();
    }

    @Test
    @DisplayName("Le pilote nommé est le titulaire, en transition comme après")
    void pilote_nomme() {
        when(depot.findByStructureIdAndRoleAndDateFinIsNull(GSI, RoleSurLeProcessus.PILOTE))
                .thenReturn(Optional.of(HabilitationProcessus.builder().utilisateurId("awa").build()));

        assertThat(habilitations(true).titulaireDesDecisions(GSI)).isEqualTo("awa");
        assertThat(habilitations(false).titulaireDesDecisions(GSI)).isEqualTo("awa");
    }

    @Test
    @DisplayName("En transition, le titulaire est le porteur du rôle PILOTE de la structure, s'il est seul")
    void transition_sans_equipe() {
        when(depot.findByStructureIdAndRoleAndDateFinIsNull(GSI, RoleSurLeProcessus.PILOTE)).thenReturn(Optional.empty());
        when(depot.existsByStructureIdAndDateFinIsNull(GSI)).thenReturn(false);
        // Le même porteur remonté deux fois ne fait qu'un.
        when(annuaire.porteursDuRole("PILOTE", GSI.toString())).thenReturn(List.of(porteur("awa"), porteur("awa")));

        assertThat(habilitations(true).titulaireDesDecisions(GSI)).isEqualTo("awa");
        assertThat(habilitations(true).titulaireConnu(GSI)).contains("awa");
    }

    @Test
    @DisplayName("En transition, aucun ou plusieurs porteurs du rôle PILOTE : pas de titulaire, la soumission est refusée (409)")
    void transition_sans_porteur_unique() {
        when(depot.findByStructureIdAndRoleAndDateFinIsNull(GSI, RoleSurLeProcessus.PILOTE)).thenReturn(Optional.empty());
        when(depot.existsByStructureIdAndDateFinIsNull(GSI)).thenReturn(false);

        when(annuaire.porteursDuRole("PILOTE", GSI.toString())).thenReturn(List.of());
        assertThatThrownBy(() -> habilitations(true).titulaireDesDecisions(GSI))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(e.getMessage()).contains("nommer son pilote");
                });
        assertThat(habilitations(true).titulaireConnu(GSI)).isEmpty();

        when(annuaire.porteursDuRole("PILOTE", GSI.toString())).thenReturn(List.of(porteur("awa"), porteur("ali")));
        assertThatThrownBy(() -> habilitations(true).titulaireDesDecisions(GSI))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getMessage()).contains("2 personnes"));
        assertThat(habilitations(true).titulaireConnu(GSI)).isEmpty();
    }

    @Test
    @DisplayName("Le rôle d'une autre personne : nommée d'abord ; en transition, d'après l'annuaire")
    void role_d_une_autre_personne() {
        when(depot.findByStructureIdAndUtilisateurIdAndDateFinIsNull(GSI, "ali"))
                .thenReturn(Optional.of(HabilitationProcessus.builder().utilisateurId("ali").role(RoleSurLeProcessus.COPILOTE).build()));
        assertThat(habilitations(true).roleDe(GSI, "ali")).contains(RoleSurLeProcessus.COPILOTE);

        when(depot.findByStructureIdAndUtilisateurIdAndDateFinIsNull(GSI, "awa")).thenReturn(Optional.empty());
        when(depot.existsByStructureIdAndDateFinIsNull(GSI)).thenReturn(false);
        when(annuaire.porteursDuRole("PILOTE", GSI.toString())).thenReturn(List.of(porteur("awa")));
        assertThat(habilitations(true).estPilote(GSI, "awa")).isTrue();
        assertThat(habilitations(false).roleDe(GSI, "awa")).isEmpty();
        assertThat(habilitations(true).roleDe(GSI, "inconnu")).isEmpty();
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
