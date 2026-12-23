package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.dto.EvaluationEfficaciteSaisie;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.PlanTraitement;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.ResultatEfficacite;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.StrategieReponse;
import com.qualiapproche.contexte.repository.EvaluationEfficaciteRepository;
import com.qualiapproche.contexte.repository.PlanTraitementRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PlanTraitementServiceTest {

    private final PlanTraitementRepository depot = mock(PlanTraitementRepository.class);
    private final CircuitDesEnjeux circuit = mock(CircuitDesEnjeux.class);
    private final AccesAuxEnjeux acces = mock(AccesAuxEnjeux.class);
    private final PlanTraitementService service = new PlanTraitementService(depot, mock(EvaluationEfficaciteRepository.class),
            mock(LectureDuTraitement.class), acces, mock(EnjeuService.class), mock(ParametrageService.class), mock(Preuves.class),
            mock(PresentationDesActions.class), circuit, mock(Journal.class));
    private final Enjeu enjeu = Fiches.evalue(Priorite.MOYENNE);

    @Test
    @DisplayName("La première relance ouvre une boucle, la deuxième alerte la direction et la qualité (TST-ENJ-110)")
    void relances() {
        PlanTraitement plan = Fiches.plan(enjeu, StrategieReponse.S_ADAPTER);
        plan.setEvaluationSoumise(true);
        when(depot.findByEnjeuId(enjeu.getId())).thenReturn(Optional.of(plan));

        service.relancer(enjeu);
        assertThat(plan.getNbBoucles()).isEqualTo(1);
        assertThat(plan.isEvaluationSoumise()).isFalse();
        verify(circuit, never()).demanderUnCourriel(any(), any(), any(), any(), any());

        service.relancer(enjeu);
        verify(circuit).demanderUnCourriel(eq(enjeu.getId()), eq("enjeuPlanNonEfficace"), eq("DIRECTION,RESPONSABLE_QUALITE"), any(), any());
    }

    @Test
    @DisplayName("L'efficacité ne s'évalue ni avant la fin des actions, ni après sa soumission")
    void evaluationHorsDeSonTemps() {
        PlanTraitement plan = Fiches.plan(enjeu, StrategieReponse.S_ADAPTER);
        when(acces.exiger(enjeu.getId())).thenReturn(enjeu);
        when(depot.findByEnjeuId(enjeu.getId())).thenReturn(Optional.of(plan));
        EvaluationEfficaciteSaisie saisie = new EvaluationEfficaciteSaisie(ResultatEfficacite.EFFICACE, "100 %", "Cible atteinte");
        enjeu.setStatut(StatutEnjeu.EN_TRAITEMENT);
        assertThatThrownBy(() -> service.evaluer(enjeu.getId(), saisie)).hasMessageContaining("toutes ses actions terminées");

        enjeu.setStatut(StatutEnjeu.A_EVALUER_EFFICACITE);
        plan.setEvaluationSoumise(true);
        assertThatThrownBy(() -> service.evaluer(enjeu.getId(), saisie)).hasMessageContaining("déjà soumise");
    }
}
