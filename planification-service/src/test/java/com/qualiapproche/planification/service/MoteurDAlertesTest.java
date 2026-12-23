package com.qualiapproche.planification.service;

import com.qualiapproche.planification.dto.Candidat;
import com.qualiapproche.planification.entities.AlertePilotage;
import com.qualiapproche.planification.entities.NiveauAlerte;
import com.qualiapproche.planification.entities.TypeAlerte;
import com.qualiapproche.planification.enumeration.ObjetCible;
import com.qualiapproche.planification.enumeration.StatutAlerte;
import com.qualiapproche.planification.repository.AlertePilotageRepository;
import com.qualiapproche.planification.repository.NiveauAlerteRepository;
import com.qualiapproche.planification.repository.TypeAlerteRepository;
import com.qualiapproche.planification.utils.CodesPilotage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Le moteur d'alertes (UC-24) : créer, garder sans renotifier, lever — et ne rien lever d'une source en panne. */
class MoteurDAlertesTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID PROCESSUS = UUID.randomUUID();

    private final AlertePilotageRepository depot = mock(AlertePilotageRepository.class);
    private final TypeAlerteRepository regles = mock(TypeAlerteRepository.class);
    private final NiveauAlerteRepository niveaux = mock(NiveauAlerteRepository.class);
    private final NotificationDesAlertes notification = mock(NotificationDesAlertes.class);
    private final List<Candidat> releves = new ArrayList<>();
    private boolean enPanne;

    private final SourceDAlertes source = new SourceDAlertes() {
        @Override
        public Set<String> regles() {
            return Set.of("AL-01", "AL-03");
        }

        @Override
        public List<Candidat> candidats(Contexte contexte) {
            if (enPanne) {
                throw new IllegalStateException("module voisin injoignable");
            }
            return releves;
        }
    };
    private final MoteurDAlertes moteur = new MoteurDAlertes(List.of(source), depot, regles, niveaux, notification);

    private TypeAlerte al01;
    private NiveauAlerte critique;
    private NiveauAlerte eleve;

    @BeforeEach
    void preparer() {
        critique = NiveauAlerte.builder().code(CodesPilotage.CRITIQUE).rang(1).build();
        critique.setId(UUID.randomUUID());
        eleve = NiveauAlerte.builder().code(CodesPilotage.ELEVE).rang(2).build();
        eleve.setId(UUID.randomUUID());
        al01 = TypeAlerte.builder().code("AL-01").niveauAlerteId(critique.getId()).seuil(2).build();
        al01.setId(UUID.randomUUID());
        TypeAlerte al03 = TypeAlerte.builder().code("AL-03").niveauAlerteId(critique.getId()).seuil(0).build();
        al03.setId(UUID.randomUUID());
        when(regles.findAllByDirectionIdAndActifTrue(any(), any())).thenReturn(List.of(al01, al03));
        when(niveaux.findAllByDirectionId(any(), any())).thenReturn(List.of(critique, eleve));
        when(depot.save(any(AlertePilotage.class))).thenAnswer(i -> i.getArgument(0));
        when(notification.notifier(any(), any(), any())).thenReturn(true);
    }

    private AlertePilotage enVie(UUID objetId, StatutAlerte statut) {
        AlertePilotage a = AlertePilotage.builder().typeAlerteId(al01.getId()).typeCode("AL-01").objetId(objetId)
                .niveauAlerteId(critique.getId()).message("ancien").statut(statut).dateDetection(LocalDateTime.now()).build();
        when(depot.findAllByDirectionIdAndStructureIdAndStatutIn(any(), any(), any())).thenReturn(List.of(a));
        return a;
    }

    @Test
    @DisplayName("Une condition nouvelle crée une alerte active, dans la direction donnée, et la notifie")
    void nouvelle_alerte() {
        UUID indicateur = UUID.randomUUID();
        releves.add(new Candidat("AL-01", ObjetCible.INDICATEUR, indicateur, "IND-GSI-05 au-delà du seuil"));

        moteur.detecter(PROCESSUS, DIRECTION);

        ArgumentCaptor<AlertePilotage> creee = ArgumentCaptor.forClass(AlertePilotage.class);
        verify(depot).save(creee.capture());
        assertThat(creee.getValue().getStatut()).isEqualTo(StatutAlerte.ACTIVE);
        assertThat(creee.getValue().getDirectionId()).isEqualTo(DIRECTION);
        assertThat(creee.getValue().isNotifiee()).isTrue();
        verify(notification).notifier(creee.getValue(), al01, critique);
    }

    @Test
    @DisplayName("Une condition qui demeure garde son alerte, mise à jour, sans nouvelle notification")
    void condition_qui_demeure() {
        UUID indicateur = UUID.randomUUID();
        AlertePilotage traitee = enVie(indicateur, StatutAlerte.TRAITEE);
        releves.add(new Candidat("AL-01", ObjetCible.INDICATEUR, indicateur, "nouveau message"));

        moteur.detecter(PROCESSUS, DIRECTION);

        assertThat(traitee.getStatut()).isEqualTo(StatutAlerte.TRAITEE);
        assertThat(traitee.getMessage()).isEqualTo("nouveau message");
        verify(depot, never()).save(any());
        verify(notification, never()).notifier(any(), any(), any());
    }

    @Test
    @DisplayName("Une alerte dont la condition a disparu est levée")
    void condition_disparue() {
        AlertePilotage active = enVie(UUID.randomUUID(), StatutAlerte.ACTIVE);

        moteur.detecter(PROCESSUS, DIRECTION);

        assertThat(active.getStatut()).isEqualTo(StatutAlerte.LEVEE_AUTO);
        assertThat(active.getDateResolution()).isNotNull();
    }

    @Test
    @DisplayName("Une source en panne ne lève pas ses alertes")
    void source_en_panne() {
        AlertePilotage active = enVie(UUID.randomUUID(), StatutAlerte.ACTIVE);
        enPanne = true;

        moteur.detecter(PROCESSUS, DIRECTION);

        assertThat(active.getStatut()).isEqualTo(StatutAlerte.ACTIVE);
    }

    @Test
    @DisplayName("Le niveau proposé par la source remplace celui de la règle ; l'échec de notification est noté")
    void niveau_propose_et_notification_ratee() {
        when(notification.notifier(any(), any(), any())).thenReturn(false);
        releves.add(new Candidat("AL-03", ObjetCible.PERIODE_MESURE, UUID.randomUUID(), "retard de 20 jours",
                CodesPilotage.ELEVE));

        moteur.detecter(PROCESSUS, DIRECTION);

        ArgumentCaptor<AlertePilotage> creee = ArgumentCaptor.forClass(AlertePilotage.class);
        verify(depot).save(creee.capture());
        assertThat(creee.getValue().getNiveauAlerteId()).isEqualTo(eleve.getId());
        assertThat(creee.getValue().isNotifiee()).isFalse();
    }
}
