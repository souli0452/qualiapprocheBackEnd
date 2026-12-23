package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.Connexion;
import com.qualiapproche.planification.dto.MoyenMaitriseDto;
import com.qualiapproche.planification.dto.MoyenMaitriseSaisie;
import com.qualiapproche.planification.entities.MoyenMaitrise;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.ActionJournal;
import com.qualiapproche.planification.enumeration.EfficaciteMoyen;
import com.qualiapproche.planification.enumeration.Fonctionnalite;
import com.qualiapproche.planification.enumeration.StatutRisque;
import com.qualiapproche.planification.enumeration.TypeMoyenMaitrise;
import com.qualiapproche.planification.repository.MoyenMaitriseRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les moyens de maîtrise d'un risque : saisis par qui modifie la fiche, tracés au journal. */
class MoyenMaitriseServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();

    private final RisqueService risques = mock(RisqueService.class);
    private final MoyenMaitriseRepository depot = mock(MoyenMaitriseRepository.class);
    private final Journal journal = mock(Journal.class);
    private final ReglagesRisquesService reglages = mock(ReglagesRisquesService.class);
    private final MoyenMaitriseService service = new MoyenMaitriseService(risques, depot, journal, reglages);
    private Risque risque;

    @BeforeEach
    void preparer() {
        Connexion.en(DIRECTION, UUID.randomUUID());
        risque = Risque.builder().reference("R-2026-001").intitule("Risque").processusId(UUID.randomUUID())
                .statut(StatutRisque.EN_ANALYSE).build();
        risque.setId(UUID.randomUUID());
        risque.setDirectionId(DIRECTION);
        when(risques.deLaDirection(risque.getId())).thenReturn(risque);
        when(depot.save(any(MoyenMaitrise.class))).thenAnswer(i -> {
            MoyenMaitrise m = i.getArgument(0);
            if (m.getId() == null) {
                m.setId(UUID.randomUUID());
            }
            return m;
        });
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    @Test
    @DisplayName("Un moyen ajouté est rattaché au risque, non évalué par défaut, et tracé au journal")
    void ajout() {
        MoyenMaitriseDto ajoute = service.ajouter(risque.getId(),
                new MoyenMaitriseSaisie("  Double validation  ", TypeMoyenMaitrise.PREVENTION, null, "PR-03", null));

        assertThat(ajoute.intitule()).isEqualTo("Double validation");
        assertThat(ajoute.efficacite().code()).isEqualTo("NON_EVALUEE");
        verify(risques).exigerDePouvoirModifier(risque);
        verify(journal).action(any(), eq(ActionJournal.MODIFICATION), eq("moyenMaitrise"), eq(null),
                eq("Double validation (Non évaluée)"));
    }

    @Test
    @DisplayName("Intitulé et type sont obligatoires ; un moyen d'un autre risque est introuvable")
    void refus() {
        assertThatThrownBy(() -> service.ajouter(risque.getId(),
                new MoyenMaitriseSaisie(" ", TypeMoyenMaitrise.PREVENTION, null, null, null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("intitulé");
        assertThatThrownBy(() -> service.ajouter(risque.getId(), new MoyenMaitriseSaisie("Contrôle", null, null, null, null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("prévention");

        MoyenMaitrise ailleurs = MoyenMaitrise.builder().risqueId(UUID.randomUUID()).intitule("Autre")
                .type(TypeMoyenMaitrise.PROTECTION).build();
        ailleurs.setId(UUID.randomUUID());
        when(depot.findById(ailleurs.getId())).thenReturn(Optional.of(ailleurs));
        assertThatThrownBy(() -> service.retirer(risque.getId(), ailleurs.getId()))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(depot, never()).delete(any());
    }

    @Test
    @DisplayName("Réévaluer l'efficacité passe au journal ; sans la fonctionnalité, la saisie est refusée")
    void reevaluation_et_fonctionnalite() {
        MoyenMaitrise moyen = MoyenMaitrise.builder().risqueId(risque.getId()).intitule("Contrôle")
                .type(TypeMoyenMaitrise.DETECTION).build();
        moyen.setId(UUID.randomUUID());
        when(depot.findById(moyen.getId())).thenReturn(Optional.of(moyen));

        service.modifier(risque.getId(), moyen.getId(),
                new MoyenMaitriseSaisie("Contrôle", TypeMoyenMaitrise.DETECTION, EfficaciteMoyen.EFFICACE, null, null));
        verify(journal).action(any(), eq(ActionJournal.MODIFICATION), eq("moyenMaitrise"),
                eq("Contrôle (Non évaluée)"), eq("Contrôle (Efficace)"));

        doThrow(new BusinessException("désactivée", HttpStatus.CONFLICT)).when(reglages).exiger(Fonctionnalite.MOYENS_MAITRISE);
        assertThatThrownBy(() -> service.ajouter(risque.getId(),
                new MoyenMaitriseSaisie("Contrôle", TypeMoyenMaitrise.DETECTION, null, null, null)))
                .isInstanceOf(BusinessException.class);
    }
}
