package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.Revue;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DecisionsDuCircuitTest {

    private final EnjeuRepository depot = mock(EnjeuRepository.class);
    private final EnjeuService registre = mock(EnjeuService.class);
    private final ParametrageService parametrage = mock(ParametrageService.class);
    private final Organisme organisme = mock(Organisme.class);
    private final CircuitDesEnjeux circuit = mock(CircuitDesEnjeux.class);
    private final Journal journal = mock(Journal.class);
    private final ActionEnjeuService actions = mock(ActionEnjeuService.class);
    private final PlanTraitementService plans = mock(PlanTraitementService.class);
    private final RevueService revues = mock(RevueService.class);
    private final DecisionsDuCircuit decisions = new DecisionsDuCircuit(depot, registre, parametrage, organisme, circuit, journal,
            actions, plans, revues);

    private Enjeu connu(Enjeu enjeu) {
        when(depot.findById(enjeu.getId())).thenReturn(Optional.of(enjeu));
        when(depot.save(any())).thenAnswer(i -> i.getArgument(0));
        when(parametrage.reglages(any())).thenReturn(Fiches.reglages());
        return enjeu;
    }

    @Test
    @DisplayName("Validé, un enjeu prend la décision de sa fiche et sa prochaine revue, et les risques en sont avertis (TST-ENJ-30)")
    void validation() {
        Enjeu e = connu(Fiches.evalue(Priorite.MOYENNE));

        decisions.appliquer(e.getId(), "TERMINE", "VALIDER_L_ENJEU", null, Map.of());

        assertThat(e.getStatut()).isEqualTo(StatutEnjeu.PERTINENT);
        assertThat(e.getDateProchaineRevue()).isEqualTo(LocalDate.now().plusMonths(12));
        verify(circuit).annoncerLaModification(e);
    }

    @Test
    @DisplayName("La direction confirme un enjeu non pertinent : il reste au registre, réexaminé à 24 mois")
    void nonPertinent() {
        Enjeu e = connu(Fiches.complete(StatutEnjeu.A_VALIDER));
        e.setNiveauPertinence(NiveauPertinence.NON_PERTINENT);

        decisions.appliquer(e.getId(), null, "CONFIRMER_L_ENJEU", null, Map.of());

        assertThat(e.getStatut()).isEqualTo(StatutEnjeu.NON_PERTINENT);
        assertThat(e.getDateProchaineRevue()).isEqualTo(LocalDate.now().plusMonths(24));
    }

    @Test
    @DisplayName("Rejeté, l'enjeu n'est annoncé à personne et n'a pas de revue")
    void rejet() {
        Enjeu e = connu(Fiches.evalue(Priorite.HAUTE));

        decisions.appliquer(e.getId(), "TERMINE", "REJETER_L_ENJEU", "Doublon", Map.of());

        assertThat(e.getStatut()).isEqualTo(StatutEnjeu.REJETE);
        assertThat(e.getDateProchaineRevue()).isNull();
        verify(circuit, never()).annoncerLaModification(any());
        verify(journal).action(any(), eq(ActionJournal.DECISION), eq("statut"), eq(StatutEnjeu.A_VALIDER), eq("REJETE — Doublon"));
    }

    @Test
    @DisplayName("La réaffectation inscrit sur la fiche le responsable désigné dans le circuit")
    void reaffectation() {
        Enjeu e = connu(Fiches.complete(StatutEnjeu.EN_EVALUATION));
        when(organisme.nomOuRien("autre")).thenReturn("Issa Koné");

        decisions.appliquer(e.getId(), "EN_EVALUATION", "REAFFECTER_L_ENJEU", null, Map.of("responsableId", "autre"));

        assertThat(e.getResponsableId()).isEqualTo("autre");
        assertThat(e.getResponsableNom()).isEqualTo("Issa Koné");
        verify(registre).informerLeCircuit(e);
    }

    @Test
    @DisplayName("Un état inconnu laisse la fiche inchangée")
    void etatInconnu() {
        Enjeu e = connu(Fiches.complete(StatutEnjeu.EN_EVALUATION));

        decisions.appliquer(e.getId(), "N_IMPORTE_QUOI", "AUTRE", null, Map.of());

        assertThat(e.getStatut()).isEqualTo(StatutEnjeu.EN_EVALUATION);
        verify(depot, never()).save(any());
    }

    @Test
    @DisplayName("Un plan validé engage ses actions, et l'enjeu passe en traitement sans être encore publié (TST-ENJ-105)")
    void traitementEngage() {
        Enjeu e = connu(Fiches.evalue(Priorite.MOYENNE));

        decisions.appliquer(e.getId(), "EN_TRAITEMENT", "ENGAGER_LE_TRAITEMENT", null, Map.of());

        assertThat(e.getStatut()).isEqualTo(StatutEnjeu.EN_TRAITEMENT);
        verify(actions).engagerLePlan(e);
        verify(registre).informerLeCircuit(e);
        verify(circuit, never()).annoncerLaModification(any());
    }

    @Test
    @DisplayName("Relancé, le traitement reprend une boucle ; clos malgré tout, le journal garde la justification (TST-ENJ-109, 111)")
    void clotureEtRelance() {
        Enjeu e = connu(Fiches.evalue(Priorite.MOYENNE));
        e.setStatut(StatutEnjeu.A_EVALUER_EFFICACITE);

        decisions.appliquer(e.getId(), "EN_TRAITEMENT", "RELANCER_LE_TRAITEMENT", "Cible non atteinte", Map.of());
        assertThat(e.getStatut()).isEqualTo(StatutEnjeu.EN_TRAITEMENT);
        verify(plans).relancer(e);

        e.setStatut(StatutEnjeu.A_EVALUER_EFFICACITE);
        decisions.appliquer(e.getId(), "TERMINE", "CLOTURER_AVEC_JUSTIFICATION", null, Map.of("justificationCloture", "Reliquat suivi"));
        assertThat(e.getStatut()).isEqualTo(StatutEnjeu.PERTINENT);
        assertThat(e.getDateProchaineRevue()).isEqualTo(LocalDate.now().plusMonths(12));
        verify(journal).action(any(), eq(ActionJournal.DECISION), eq("statut"), eq(StatutEnjeu.A_EVALUER_EFFICACITE),
                eq("PERTINENT — Reliquat suivi"));
    }

    @Test
    @DisplayName("La revue validée se clôt, l'enjeu repart pour un cycle et les risques en sont avertis (RG-ENJ-053)")
    void revueValidee() {
        Enjeu e = connu(Fiches.evalue(Priorite.MOYENNE));
        e.setStatut(StatutEnjeu.A_REEXAMINER);
        e.setRevueReportee(true);
        e.setDateDerniereRevue(LocalDate.now().minusMonths(13));
        Revue revue = new Revue();
        when(revues.enCours(e.getId())).thenReturn(Optional.of(revue));

        decisions.appliquer(e.getId(), "TERMINE", "VALIDER_LA_REVUE", null, Map.of());

        assertThat(e.getStatut()).isEqualTo(StatutEnjeu.PERTINENT);
        assertThat(e.getDateProchaineRevue()).isEqualTo(LocalDate.now().plusMonths(12));
        assertThat(e.isRevueReportee()).isFalse();
        verify(revues).clore(e, revue);
        verify(circuit).annoncerLaModification(e);
    }

    @Test
    @DisplayName("Soumise, la revue fige la fiche ; retournée, elle la rend au responsable")
    void revueRetournee() {
        Enjeu e = connu(Fiches.evalue(Priorite.MOYENNE));
        e.setStatut(StatutEnjeu.A_REEXAMINER);

        decisions.appliquer(e.getId(), "A_REEXAMINER", "SOUMETTRE_LA_REVUE", null, Map.of());
        assertThat(e.isRevueSoumise()).isTrue();

        decisions.appliquer(e.getId(), "A_REEXAMINER", "RETOURNER_LA_REVUE", "À compléter", Map.of());
        assertThat(e.isRevueSoumise()).isFalse();
        verify(revues, never()).clore(any(), any());
    }

    @Test
    @DisplayName("Une revue qui relance un traitement ouvre un nouveau cycle avant d'engager ses actions")
    void revueQuiRelance() {
        Enjeu e = connu(Fiches.evalue(Priorite.MOYENNE));
        e.setStatut(StatutEnjeu.A_REEXAMINER);
        when(revues.enCours(e.getId())).thenReturn(Optional.of(new Revue()));

        decisions.appliquer(e.getId(), "EN_TRAITEMENT", "ENGAGER_LE_TRAITEMENT", null, Map.of());

        InOrder ordre = inOrder(plans, actions);
        ordre.verify(plans).recommencer(e);
        ordre.verify(actions).engagerLePlan(e);
        assertThat(e.getStatut()).isEqualTo(StatutEnjeu.EN_TRAITEMENT);
    }
}
