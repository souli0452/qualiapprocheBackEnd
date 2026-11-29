package com.qualiapproche.planification.pilotage.processus;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.utils.PermissionsPortee;
import com.qualiapproche.planification.pilotage.Connexion;
import feign.FeignException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Le choix du processus (UC-01) : selon le rôle dans sa structure, ou la portée « toutes structures ». */
class ProcessusServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID GSI = UUID.randomUUID();
    private static final UUID ACHATS = UUID.randomUUID();

    private final ReferentielClient referentiel = mock(ReferentielClient.class);
    private final AnnuaireClient annuaire = mock(AnnuaireClient.class);
    private final PermissionChecker perm = mock(PermissionChecker.class);
    private final ProcessusService service = new ProcessusService(referentiel, annuaire, perm);

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    private static StructureDto structure(UUID id, String sigle, String libelle) {
        StructureDto structure = StructureDto.builder().libelleCourt(sigle).libelleLong(libelle)
                .typeStructure("SERVICE").typeProcessusLibelle("Support").build();
        structure.setId(id);
        return structure;
    }

    @Test
    @DisplayName("Un pilote voit son seul processus, à titre de pilote")
    void un_pilote_voit_son_processus() {
        Connexion.en(DIRECTION, GSI);
        when(perm.detient(ProcessusService.ROLE_PILOTE)).thenReturn(true);
        when(referentiel.structure(GSI)).thenReturn(structure(GSI, "GSI", "Gestion des SI"));

        List<ProcessusPiloteDto> processus = service.mesProcessus();

        assertThat(processus).singleElement().satisfies(p -> {
            assertThat(p.id()).isEqualTo(GSI);
            assertThat(p.monRole()).isEqualTo(RoleSurLeProcessus.PILOTE);
        });
        verify(referentiel, never()).structures(anyString(), any(), anyInt());
    }

    @Test
    @DisplayName("Sans rôle de pilotage ni portée globale, aucun processus n'est attribué")
    void sans_role_aucun_processus() {
        Connexion.en(DIRECTION, GSI);

        assertThat(service.mesProcessus()).isEmpty();
        verify(referentiel, never()).structure(any());
    }

    @Test
    @DisplayName("La portée globale ouvre tous les processus en consultation, sauf le sien")
    void la_portee_globale_ouvre_tout() {
        Connexion.en(DIRECTION, GSI);
        when(perm.detient(PermissionsPortee.TOUTES_STRUCTURES)).thenReturn(true);
        when(perm.detient(ProcessusService.ROLE_COPILOTE)).thenReturn(true);
        when(referentiel.structures("SERVICE", DIRECTION, 500)).thenReturn(new ReferentielClient.PageDeStructures(List.of(
                structure(GSI, "GSI", "Gestion des SI"), structure(ACHATS, "ACH", "Achats"))));

        List<ProcessusPiloteDto> processus = service.mesProcessus();

        assertThat(processus).extracting(ProcessusPiloteDto::libelleLong).containsExactly("Achats", "Gestion des SI");
        assertThat(processus).extracting(ProcessusPiloteDto::monRole)
                .containsExactly(RoleSurLeProcessus.CONSULTATION, RoleSurLeProcessus.COPILOTE);
    }

    @Test
    @DisplayName("Le référentiel indisponible se dit, au lieu d'une liste vide")
    void le_referentiel_indisponible_se_dit() {
        Connexion.en(DIRECTION, GSI);
        when(perm.detient(ProcessusService.ROLE_PILOTE)).thenReturn(true);
        when(referentiel.structure(GSI)).thenThrow(mock(FeignException.class));

        assertThatThrownBy(service::mesProcessus)
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    @Test
    @DisplayName("L'équipe d'un autre processus est introuvable pour un pilote")
    void l_equipe_d_un_autre_processus_est_introuvable() {
        Connexion.en(DIRECTION, GSI);
        when(perm.detient(ProcessusService.ROLE_PILOTE)).thenReturn(true);

        assertThatThrownBy(() -> service.equipe(ACHATS))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(annuaire, never()).porteursDuRole(anyString(), anyString());
    }

    @Test
    @DisplayName("L'équipe se lit dans l'annuaire ; indisponible, elle est vide sans bloquer")
    void l_equipe_se_lit_dans_l_annuaire() {
        Connexion.en(DIRECTION, GSI);
        when(perm.detient(ProcessusService.ROLE_PILOTE)).thenReturn(true);
        when(annuaire.porteursDuRole("PILOTE", GSI.toString()))
                .thenReturn(List.of(DestinataireDto.builder().userId("u1").nomComplet("Awa Ouédraogo").build()));
        when(annuaire.porteursDuRole("COPILOTE", GSI.toString())).thenThrow(mock(FeignException.class));

        EquipeDuProcessusDto equipe = service.equipe(GSI);

        assertThat(equipe.pilotes()).extracting(DestinataireDto::getNomComplet).containsExactly("Awa Ouédraogo");
        assertThat(equipe.copilotes()).isEmpty();
    }
}
