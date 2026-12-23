package com.qualiapproche.planification.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.utils.PermissionsPortee;
import com.qualiapproche.planification.Connexion;
import com.qualiapproche.planification.client.AnnuaireClient;
import com.qualiapproche.planification.client.ReferentielClient;
import com.qualiapproche.planification.dto.EquipeDuProcessusDto;
import com.qualiapproche.planification.dto.ProcessusPiloteDto;
import com.qualiapproche.planification.entities.HabilitationProcessus;
import com.qualiapproche.planification.enumeration.RoleSurLeProcessus;
import com.qualiapproche.planification.repository.HabilitationProcessusRepository;
import feign.FeignException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Le choix du processus (UC-01) et les droits qui s'ensuivent : selon les habilitations (UC-20),
 * la portée « toutes structures » et, en transition, les rôles portés dans sa structure.
 */
class ProcessusServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID GSI = UUID.randomUUID();
    private static final UUID ACHATS = UUID.randomUUID();
    private static final String MOI = "utilisateur";

    private final ReferentielClient referentiel = mock(ReferentielClient.class);
    private final AnnuaireClient annuaire = mock(AnnuaireClient.class);
    private final PermissionChecker perm = mock(PermissionChecker.class);
    private final HabilitationProcessusRepository nommes = mock(HabilitationProcessusRepository.class);

    private ProcessusService service(boolean repli) {
        return new ProcessusService(referentiel, new Habilitations(nommes, perm, annuaire, repli), perm);
    }

    private final ProcessusService service = service(true);

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    private static StructureDto structure(UUID id, String sigle, String libelle) {
        StructureDto structure = StructureDto.builder().libelleCourt(sigle).libelleLong(libelle)
                .typeStructure("SERVICE").typeProcessusLibelle("Support").directionId(DIRECTION).build();
        structure.setId(id);
        return structure;
    }

    private static HabilitationProcessus nomination(UUID processus, RoleSurLeProcessus role, String qui) {
        return HabilitationProcessus.builder().utilisateurId(qui).utilisateurNom("Nom de " + qui).structureId(processus)
                .role(role).build();
    }

    /** L'appelant est nommé sur ces processus ; chacun a donc son équipe. */
    private void jeSuisNomme(HabilitationProcessus... habilitations) {
        when(nommes.findAllByDirectionIdAndUtilisateurIdAndDateFinIsNull(DIRECTION, MOI)).thenReturn(List.of(habilitations));
        for (HabilitationProcessus h : habilitations) {
            when(nommes.findByStructureIdAndUtilisateurIdAndDateFinIsNull(h.getStructureId(), MOI)).thenReturn(Optional.of(h));
            when(nommes.existsByStructureIdAndDateFinIsNull(h.getStructureId())).thenReturn(true);
        }
    }

    @Nested
    @DisplayName("Avec les habilitations")
    class AvecLesHabilitations {

        @Test
        @DisplayName("Nommé sur deux processus, hors de sa structure : il les voit tous deux, chacun à son titre")
        void plusieurs_processus() {
            Connexion.en(DIRECTION, UUID.randomUUID());
            jeSuisNomme(nomination(GSI, RoleSurLeProcessus.PILOTE, MOI), nomination(ACHATS, RoleSurLeProcessus.COPILOTE, MOI));
            when(referentiel.structure(GSI)).thenReturn(structure(GSI, "GSI", "Gestion des SI"));
            when(referentiel.structure(ACHATS)).thenReturn(structure(ACHATS, "ACH", "Achats"));

            List<ProcessusPiloteDto> processus = service.mesProcessus();

            assertThat(processus).extracting(ProcessusPiloteDto::libelleLong).containsExactly("Achats", "Gestion des SI");
            assertThat(processus).extracting(ProcessusPiloteDto::monRole)
                    .containsExactly(RoleSurLeProcessus.COPILOTE, RoleSurLeProcessus.PILOTE);
        }

        @Test
        @DisplayName("Pilote de l'un, copilote de l'autre : il ne décide que sur le premier")
        void pilote_ici_copilote_la() {
            Connexion.en(DIRECTION, UUID.randomUUID());
            jeSuisNomme(nomination(GSI, RoleSurLeProcessus.PILOTE, MOI), nomination(ACHATS, RoleSurLeProcessus.COPILOTE, MOI));

            assertThatCode(() -> service.exigerPilote(GSI)).doesNotThrowAnyException();
            assertThat(service.estPiloteOuCopilote(ACHATS)).isTrue();
            assertThatThrownBy(() -> service.exigerPilote(ACHATS))
                    .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        }

        @Test
        @DisplayName("Un processus qui a son équipe n'écoute plus le rôle porté dans sa structure")
        void l_equipe_nommee_l_emporte_sur_le_role() {
            Connexion.en(DIRECTION, GSI);
            when(perm.detient("PILOTE")).thenReturn(true);
            when(nommes.existsByStructureIdAndDateFinIsNull(GSI)).thenReturn(true);

            assertThat(service.mesProcessus()).isEmpty();
            assertThatThrownBy(() -> service.exigerPilote(GSI))
                    .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        }

        @Test
        @DisplayName("Repli fermé : le rôle porté ne donne plus rien, même sans équipe nommée")
        void repli_ferme() {
            Connexion.en(DIRECTION, GSI);
            when(perm.detient("PILOTE")).thenReturn(true);

            assertThat(service(false).mesProcessus()).isEmpty();
            assertThat(service(false).estPiloteOuCopilote(GSI)).isFalse();
        }

        @Test
        @DisplayName("L'équipe se lit dans les habilitations, sans l'annuaire")
        void equipe_nommee() {
            Connexion.en(DIRECTION, UUID.randomUUID());
            jeSuisNomme(nomination(GSI, RoleSurLeProcessus.COPILOTE, MOI));
            when(nommes.findAllByStructureIdAndDateFinIsNullOrderByRoleAscUtilisateurNomAsc(GSI)).thenReturn(List.of(
                    nomination(GSI, RoleSurLeProcessus.PILOTE, "awa"), nomination(GSI, RoleSurLeProcessus.COPILOTE, MOI)));

            EquipeDuProcessusDto equipe = service.equipe(GSI);

            assertThat(equipe.pilotes()).extracting(DestinataireDto::getUserId).containsExactly("awa");
            assertThat(equipe.copilotes()).extracting(DestinataireDto::getUserId).containsExactly(MOI);
            verify(annuaire, never()).porteursDuRole(anyString(), anyString());
        }

        @Test
        @DisplayName("La portée globale garde son rôle nommé sur ses processus, la consultation sur les autres")
        void portee_globale_et_nomination() {
            Connexion.en(DIRECTION, UUID.randomUUID());
            when(perm.detient(PermissionsPortee.TOUTES_STRUCTURES)).thenReturn(true);
            jeSuisNomme(nomination(ACHATS, RoleSurLeProcessus.PILOTE, MOI));
            when(referentiel.structures("SERVICE", DIRECTION, 500)).thenReturn(new ReferentielClient.PageDeStructures(List.of(
                    structure(GSI, "GSI", "Gestion des SI"), structure(ACHATS, "ACH", "Achats"))));

            assertThat(service.mesProcessus()).extracting(ProcessusPiloteDto::monRole)
                    .containsExactly(RoleSurLeProcessus.PILOTE, RoleSurLeProcessus.CONSULTATION);
        }

        @Test
        @DisplayName("Jeton sans direction_id : la portée globale liste les processus de la direction de sa structure")
        void jeton_sans_direction() {
            UUID monService = UUID.randomUUID();
            Connexion.sansDirection(monService);
            when(perm.detient(PermissionsPortee.TOUTES_STRUCTURES)).thenReturn(true);
            when(referentiel.structure(monService)).thenReturn(structure(monService, "DQ", "Direction qualité"));
            when(referentiel.structures("SERVICE", DIRECTION, 500)).thenReturn(new ReferentielClient.PageDeStructures(List.of(
                    structure(GSI, "GSI", "Gestion des SI"))));

            assertThat(service.mesProcessus()).extracting(ProcessusPiloteDto::id).containsExactly(GSI);
        }
    }

    @Nested
    @DisplayName("Compte rattaché à aucune structure ni direction (super admin)")
    class SansRattachement {

        @Test
        @DisplayName("Même avec la portée globale, la liste est refusée en 403, sans interroger le référentiel")
        void super_admin_sans_direction() {
            Connexion.sansRattachement("SUPER_ADMIN");
            when(perm.detient(PermissionsPortee.TOUTES_STRUCTURES)).thenReturn(true);

            assertThatThrownBy(service::mesProcessus)
                    .isInstanceOfSatisfying(BusinessException.class, e -> {
                        assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                        assertThat(e.getMessage()).contains("rattaché à aucune direction");
                    });
            verify(referentiel, never()).structures(anyString(), any(), anyInt());
            verify(nommes, never()).findAllByDirectionIdAndUtilisateurIdAndDateFinIsNull(any(), anyString());
        }
    }

    @Nested
    @DisplayName("En transition, sans équipe nommée : l'ancienne règle")
    class EnTransition {

        @Test
        @DisplayName("Un pilote voit son seul processus, à titre de pilote")
        void un_pilote_voit_son_processus() {
            Connexion.en(DIRECTION, GSI);
            when(perm.detient("PILOTE")).thenReturn(true);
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
            when(perm.detient("COPILOTE")).thenReturn(true);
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
            when(perm.detient("PILOTE")).thenReturn(true);
            when(referentiel.structure(GSI)).thenThrow(mock(FeignException.class));

            assertThatThrownBy(service::mesProcessus)
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        }

        @Test
        @DisplayName("L'équipe d'un autre processus est introuvable pour un pilote")
        void l_equipe_d_un_autre_processus_est_introuvable() {
            Connexion.en(DIRECTION, GSI);
            when(perm.detient("PILOTE")).thenReturn(true);

            assertThatThrownBy(() -> service.equipe(ACHATS))
                    .isInstanceOfSatisfying(BusinessException.class,
                            e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
            verify(annuaire, never()).porteursDuRole(anyString(), anyString());
        }

        @Test
        @DisplayName("L'équipe se lit dans l'annuaire ; indisponible, elle est vide sans bloquer")
        void l_equipe_se_lit_dans_l_annuaire() {
            Connexion.en(DIRECTION, GSI);
            when(perm.detient("PILOTE")).thenReturn(true);
            when(annuaire.porteursDuRole("PILOTE", GSI.toString()))
                    .thenReturn(List.of(DestinataireDto.builder().userId("u1").nomComplet("Awa Ouédraogo").build()));
            when(annuaire.porteursDuRole("COPILOTE", GSI.toString())).thenThrow(mock(FeignException.class));

            EquipeDuProcessusDto equipe = service.equipe(GSI);

            assertThat(equipe.pilotes()).extracting(DestinataireDto::getNomComplet).containsExactly("Awa Ouédraogo");
            assertThat(equipe.copilotes()).isEmpty();
        }
    }
}
