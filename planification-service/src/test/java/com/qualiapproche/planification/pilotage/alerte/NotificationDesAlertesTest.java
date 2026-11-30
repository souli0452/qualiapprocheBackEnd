package com.qualiapproche.planification.pilotage.alerte;

import com.qualiapproche.common.dto.DepotNotificationDto;
import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.enumeration.GraviteNotification;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.Courriels;
import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.planification.messagerie.MessageSortant;
import com.qualiapproche.planification.pilotage.habilitation.HabilitationProcessus;
import com.qualiapproche.planification.pilotage.habilitation.HabilitationProcessusRepository;
import com.qualiapproche.planification.pilotage.habilitation.Habilitations;
import com.qualiapproche.planification.pilotage.processus.RoleSurLeProcessus;
import com.qualiapproche.planification.pilotage.parametrage.CodesPilotage;
import com.qualiapproche.planification.pilotage.parametrage.NiveauAlerte;
import com.qualiapproche.planification.pilotage.parametrage.TypeAlerte;
import com.qualiapproche.planification.pilotage.processus.AnnuaireClient;
import com.qualiapproche.planification.pilotage.processus.ReferentielClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.IContext;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** La notification d'une alerte : au pilote et aux copilotes, dans la cloche et par courriel selon le niveau. */
class NotificationDesAlertesTest {

    private static final UUID PROCESSUS = UUID.randomUUID();

    private final AnnuaireClient annuaire = mock(AnnuaireClient.class);
    private final ReferentielClient referentiel = mock(ReferentielClient.class);
    @SuppressWarnings("unchecked")
    private final BoiteDEnvoi<MessageSortant> boite = mock(BoiteDEnvoi.class);
    private final Courriels courriels = mock(Courriels.class);
    private final TemplateEngine gabarits = mock(TemplateEngine.class);
    private final HabilitationProcessusRepository nommes = mock(HabilitationProcessusRepository.class);
    private final Habilitations habilitations = new Habilitations(nommes, mock(PermissionChecker.class), annuaire, true);
    private final NotificationDesAlertes notification = new NotificationDesAlertes(habilitations, referentiel, boite, courriels,
            gabarits, "https://app/pilotage/processus/{id}");

    private final TypeAlerte regle = TypeAlerte.builder().code("AL-01").actionRecommandee("Déclarer une NC").build();

    private static NiveauAlerte niveau(String code, boolean cloche, boolean courriel) {
        return NiveauAlerte.builder().code(code).libelle(code).couleur("#dc2626").notifierCloche(cloche).notifierEmail(courriel).build();
    }

    private AlertePilotage alerte() {
        AlertePilotage a = AlertePilotage.builder().structureId(PROCESSUS).objetType(ObjetCible.INDICATEUR)
                .objetId(UUID.randomUUID()).message("IND-GSI-05 au-delà du seuil").build();
        a.setId(UUID.randomUUID());
        return a;
    }

    private void equipe() {
        StructureDto gsi = StructureDto.builder().libelleLong("Gestion des SI").build();
        when(referentiel.structure(PROCESSUS)).thenReturn(gsi);
        DestinataireDto pilote = DestinataireDto.builder().userId("p1").email("p1@x.bf").nomComplet("Pilote").build();
        when(annuaire.porteursDuRole("PILOTE", PROCESSUS.toString())).thenReturn(List.of(pilote));
        // Pilote et copilote à la fois : une seule notification.
        when(annuaire.porteursDuRole("COPILOTE", PROCESSUS.toString())).thenReturn(List.of(pilote,
                DestinataireDto.builder().userId("c1").email("c1@x.bf").build()));
        when(gabarits.process(anyString(), any(IContext.class))).thenReturn("<html/>");
    }

    @Test
    @DisplayName("Critique : cloche urgente et courriel, une fois par personne, avec le lien du processus")
    void critique() {
        equipe();
        AlertePilotage alerte = alerte();

        assertThat(notification.notifier(alerte, regle, niveau(CodesPilotage.CRITIQUE, true, true))).isTrue();

        ArgumentCaptor<Object> depots = ArgumentCaptor.forClass(Object.class);
        verify(boite, times(2)).deposer(eq(AdressesMessagerie.DEPOTS_DE_NOTIFICATION), eq(AdressesMessagerie.TYPE_DEPOT_DE_NOTIFICATION),
                depots.capture());
        DepotNotificationDto depot = (DepotNotificationDto) depots.getAllValues().get(0);
        assertThat(depot.gravite()).isEqualTo(GraviteNotification.URGENT);
        assertThat(depot.cleUnicite()).isEqualTo("PILOTAGE_ALERTE:" + alerte.getId());
        assertThat(depot.lien()).isEqualTo("https://app/pilotage/processus/" + PROCESSUS);
        verify(courriels, times(2)).envoyer(anyString(), any(), anyString(), eq("<html/>"), eq("pilotage-alerte"));
    }

    @Test
    @DisplayName("Un niveau sans canal ne notifie personne, et l'alerte est tenue pour notifiée")
    void sans_canal() {
        assertThat(notification.notifier(alerte(), regle, niveau(CodesPilotage.INFO, false, false))).isTrue();
        verify(annuaire, never()).porteursDuRole(anyString(), anyString());
    }

    @Test
    @DisplayName("Annuaire injoignable : rien ne part, la notification est à reprendre")
    void annuaire_injoignable() {
        when(annuaire.porteursDuRole(anyString(), anyString())).thenThrow(new IllegalStateException("503"));

        assertThat(notification.notifier(alerte(), regle, niveau(CodesPilotage.ELEVE, true, false))).isFalse();
        verify(boite, never()).deposer(anyString(), anyString(), any());
    }

    @Test
    @DisplayName("Un processus qui a son équipe nommée la notifie elle seule, sans interroger l'annuaire")
    void equipe_nommee() {
        when(referentiel.structure(PROCESSUS)).thenReturn(StructureDto.builder().libelleLong("Gestion des SI").build());
        when(nommes.findAllByStructureIdAndDateFinIsNullOrderByRoleAscUtilisateurNomAsc(PROCESSUS)).thenReturn(List.of(
                HabilitationProcessus.builder().utilisateurId("p9").utilisateurNom("Awa").utilisateurEmail("awa@x.bf")
                        .structureId(PROCESSUS).role(RoleSurLeProcessus.PILOTE).build()));

        assertThat(notification.notifier(alerte(), regle, niveau(CodesPilotage.ELEVE, true, false))).isTrue();

        ArgumentCaptor<Object> depots = ArgumentCaptor.forClass(Object.class);
        verify(boite).deposer(anyString(), anyString(), depots.capture());
        assertThat(((DepotNotificationDto) depots.getValue()).destinataireId()).isEqualTo("p9");
        verify(annuaire, never()).porteursDuRole(anyString(), anyString());
    }
}
