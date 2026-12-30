package com.qualiapproche.planification.service;

import com.qualiapproche.planification.Connexion;
import com.qualiapproche.planification.entities.ParametresRemontee;
import com.qualiapproche.planification.enumeration.EtapeQuestionNc;
import com.qualiapproche.planification.enumeration.QualifieurRemontee;
import com.qualiapproche.planification.repository.ParametresRemonteeRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les paramètres des remontées NC : valeurs livrées, enregistrement, délai appliqué par direction. */
class ParametresRemonteeServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final Instant RECEPTION = Instant.parse("2026-03-01T10:00:00Z");

    private final ParametresRemonteeRepository depot = mock(ParametresRemonteeRepository.class);
    private final ParametresRemonteeService service = new ParametresRemonteeService(depot);
    private final ReglagesRemontees reglages = new ReglagesRemontees(depot);

    @BeforeEach
    void preparer() {
        Connexion.en(DIRECTION, null);
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    @Test
    @DisplayName("Sans ligne en base, les valeurs livrées de la maquette s'appliquent")
    void defauts() {
        when(depot.findByDirectionId(DIRECTION)).thenReturn(Optional.empty());

        ParametresRemontee parametres = service.lire();

        assertThat(parametres.getEtapeQuestion()).isEqualTo(EtapeQuestionNc.SUIVI_RQ);
        assertThat(parametres.isReponseObligatoire()).isTrue();
        assertThat(parametres.isRenvoyerDecisionNc()).isTrue();
        assertThat(parametres.getQualifieur()).isEqualTo(QualifieurRemontee.RESPONSABLE_RISQUES);
        assertThat(parametres.getDelaiQualificationJours()).isEqualTo(15);
    }

    @Test
    @DisplayName("L'enregistrement crée puis met à jour la ligne de la direction")
    void enregistrer() {
        when(depot.findByDirectionId(DIRECTION)).thenReturn(Optional.empty());
        when(depot.save(any(ParametresRemontee.class))).thenAnswer(i -> i.getArgument(0));

        ParametresRemontee saisie = new ParametresRemontee();
        saisie.setEtapeQuestion(EtapeQuestionNc.CLOTURE);
        saisie.setReponseObligatoire(false);
        saisie.setRenvoyerDecisionNc(false);
        saisie.setQualifieur(QualifieurRemontee.PILOTE_PROCESSUS);
        saisie.setDelaiQualificationJours(7);
        saisie.setDirectionId(UUID.randomUUID());

        ParametresRemontee enregistres = service.enregistrer(saisie);

        assertThat(enregistres.getEtapeQuestion()).isEqualTo(EtapeQuestionNc.CLOTURE);
        assertThat(enregistres.isRenvoyerDecisionNc()).isFalse();
        assertThat(enregistres.getDelaiQualificationJours()).isEqualTo(7);
        assertThat(enregistres.getDirectionId()).isEqualTo(DIRECTION);
        verify(depot).save(any());
    }

    @Test
    @DisplayName("L'échéance de qualification prend le délai persisté de la direction, sinon la propriété")
    void echeance() {
        ParametresRemontee persistes = new ParametresRemontee();
        persistes.setDelaiQualificationJours(10);
        when(depot.findByDirectionId(DIRECTION)).thenReturn(Optional.of(persistes));

        assertThat(reglages.echeance(DIRECTION, RECEPTION)).isEqualTo(RECEPTION.plusSeconds(10 * 24 * 3600));
        assertThat(reglages.echeance(UUID.randomUUID(), RECEPTION)).isEqualTo(RECEPTION.plusSeconds(3 * 24 * 3600));
    }
}
