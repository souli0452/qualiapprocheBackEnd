package com.qualiapproche.planification.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.enumeration.GraviteNotification;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.ConnexionTest;
import com.qualiapproche.planification.dto.AlerteSurveillanceDto;
import com.qualiapproche.planification.dto.ClassementSaisie;
import com.qualiapproche.planification.dto.OuvertureAlerte;
import com.qualiapproche.planification.dto.ReouvertureRisqueDemandee;
import com.qualiapproche.planification.entities.AlerteSurveillance;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.NatureAlerte;
import com.qualiapproche.planification.enumeration.StatutAlerteSurveillance;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import com.qualiapproche.planification.repository.AlerteSurveillanceRepository;
import com.qualiapproche.planification.repository.RisqueRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AlerteSurveillanceServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();

    private final AlerteSurveillanceRepository depot = mock(AlerteSurveillanceRepository.class);
    private final RisqueRepository risques = mock(RisqueRepository.class);
    private final Cloche cloche = mock(Cloche.class);
    private final Journal journal = mock(Journal.class);
    private final PermissionChecker perm = mock(PermissionChecker.class);
    private final ApplicationEventPublisher evenements = mock(ApplicationEventPublisher.class);
    private final AlerteSurveillanceService service = new AlerteSurveillanceService(depot, risques, cloche, journal,
            perm, evenements);

    @BeforeEach
    void preparer() {
        ConnexionTest.en(DIRECTION);
        when(depot.save(any())).thenAnswer(i -> {
            AlerteSurveillance alerte = i.getArgument(0);
            if (alerte.getId() == null) {
                alerte.setId(UUID.randomUUID());
            }
            return alerte;
        });
    }

    @AfterEach
    void deconnecter() {
        ConnexionTest.fermer();
    }

    @Test
    void ouvrirNotifieLeResponsableParLaCloche() {
        Risque risque = risque();
        when(risques.findById(risque.getId())).thenReturn(Optional.of(risque));
        when(depot.findByCleUnicite("cle-1")).thenReturn(Optional.empty());

        service.ouvrir(new OuvertureAlerte(DIRECTION, NatureAlerte.KRI_SEUIL_CRITIQUE, TypeElementRO.RISQUE,
                risque.getId(), "KRI:1", "Seuil critique franchi", "cle-1", GraviteNotification.URGENT));

        verify(cloche).sonner(eq(Cloche.Source.RISQUE), eq("responsable-1"), eq("cle-1"), eq("KRI_SEUIL_CRITIQUE"), anyString(),
                eq("Seuil critique franchi"), eq(risque.getProcessusId()), eq(risque.getId().toString()),
                eq("RISQUE"), eq(GraviteNotification.URGENT));
        verify(journal).action(any(), any(), anyString(), any(), anyString());
    }

    @Test
    void classerSansJustificationEstRefuse() {
        AlerteSurveillance alerte = alerte();
        when(depot.findById(alerte.getId())).thenReturn(Optional.of(alerte));

        assertThatThrownBy(() -> service.classer(alerte.getId(), new ClassementSaisie(" ")))
                .isInstanceOf(BusinessException.class).hasMessageContaining("justification");
        verify(depot, never()).save(any());
    }

    @Test
    void demanderUneReevaluationPublieUnEvenementSansModifierRisqueService() {
        AlerteSurveillance alerte = alerte();
        Risque risque = risque();
        alerte.setElementId(risque.getId());
        when(depot.findById(alerte.getId())).thenReturn(Optional.of(alerte));
        when(risques.findById(risque.getId())).thenReturn(Optional.of(risque));

        AlerteSurveillanceDto dto = service.demanderReevaluation(alerte.getId());

        ArgumentCaptor<ReouvertureRisqueDemandee> evenement = ArgumentCaptor.forClass(ReouvertureRisqueDemandee.class);
        verify(evenements).publishEvent(evenement.capture());
        assertThat(evenement.getValue().risqueId()).isEqualTo(risque.getId());
        assertThat(evenement.getValue().directionId()).isEqualTo(DIRECTION);
        assertThat(dto.statut()).isEqualTo(StatutAlerteSurveillance.REEVALUATION_DEMANDEE);
    }

    private static Risque risque() {
        Risque risque = Risque.builder().reference("R-2026-001").processusId(UUID.randomUUID())
                .responsableId("responsable-1").build();
        risque.setId(UUID.randomUUID());
        risque.setDirectionId(DIRECTION);
        return risque;
    }

    private static AlerteSurveillance alerte() {
        AlerteSurveillance alerte = new AlerteSurveillance();
        alerte.setId(UUID.randomUUID());
        alerte.setDirectionId(DIRECTION);
        alerte.setNature(NatureAlerte.CONTEXTE_IMPORTANCE_MODIFIEE);
        alerte.setElementType(TypeElementRO.RISQUE);
        alerte.setElementId(UUID.randomUUID());
        alerte.setResponsableId("utilisateur");
        alerte.setSource("TRANSITOIRE");
        alerte.setDetail("Importance modifiée");
        alerte.setCleUnicite("cle-1");
        return alerte;
    }
}
