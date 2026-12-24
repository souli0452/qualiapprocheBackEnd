package com.qualiapproche.contexte.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.dto.EvaluationSaisie;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.TypeMethode;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.repository.EvaluationRepository;
import com.qualiapproche.contexte.repository.RevueRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EvaluationServiceTest {

    private static final String JUSTIFICATION = "Une justification qui compte plus de trente caractères.";

    private final EvaluationRepository depot = mock(EvaluationRepository.class);
    private final EnjeuRepository enjeux = mock(EnjeuRepository.class);
    private final EnjeuService registre = mock(EnjeuService.class);
    private final AccesAuxEnjeux acces = mock(AccesAuxEnjeux.class);
    private final ParametrageService parametrage = mock(ParametrageService.class);
    private final RevueRepository revues = mock(RevueRepository.class);
    private final EvaluationService service = new EvaluationService(depot, enjeux, registre, acces, parametrage, mock(Journal.class), revues);

    private final Enjeu enjeu = Fiches.complete(StatutEnjeu.EN_EVALUATION);

    @BeforeEach
    void preparer() {
        when(acces.exiger(enjeu.getId())).thenReturn(enjeu);
        when(acces.evaluable(enjeu)).thenReturn(true);
        when(parametrage.reglages(any())).thenReturn(Fiches.reglages());
        when(parametrage.methodeActive(any())).thenReturn(Fiches.cotation());
        when(depot.save(any())).thenAnswer(i -> i.getArgument(0));
        when(enjeux.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private void evaluer(TypeMethode methode, NiveauPertinence decision, String justification, String ecart, Priorite priorite,
                         String motifPriorite) {
        service.evaluer(enjeu.getId(), new EvaluationSaisie(methode, methode == TypeMethode.PONDEREE
                ? Fiches.notes(3, 3, 2, 4, 3) : null, decision, justification, ecart, priorite, motifPriorite));
    }

    @Test
    @DisplayName("L'évaluation se recopie sur la fiche, avec la fréquence de sa priorité, et le circuit en est informé")
    void ponderee() {
        evaluer(TypeMethode.PONDEREE, NiveauPertinence.PERTINENT, JUSTIFICATION, null, null, null);

        assertThat(enjeu.getScore()).isEqualTo(new BigDecimal("75.00"));
        assertThat(enjeu.getPriorite()).isEqualTo(Priorite.HAUTE);
        assertThat(enjeu.getFrequenceMois()).isEqualTo(6);
        verify(registre).informerLeCircuit(enjeu);
    }

    @Test
    @DisplayName("Contredire la cotation exige un motif (TST-ENJ-13)")
    void ecart() {
        assertThatThrownBy(() -> evaluer(TypeMethode.PONDEREE, NiveauPertinence.NON_PERTINENT, JUSTIFICATION, null, null, null))
                .isInstanceOf(BusinessException.class).hasMessageContaining("écarte");
        assertThat(enjeu.getNiveauPertinence()).isNull();

        evaluer(TypeMethode.PONDEREE, NiveauPertinence.NON_PERTINENT, JUSTIFICATION, "Hors du domaine d'application", null, null);

        assertThat(enjeu.getNiveauPertinence()).isEqualTo(NiveauPertinence.NON_PERTINENT);
        assertThat(enjeu.getPriorite()).isNull();
        assertThat(enjeu.getFrequenceMois()).isEqualTo(24);
    }

    @Test
    @DisplayName("Une justification de vingt caractères est refusée, même sans cotation (TST-ENJ-14)")
    void justificationCourte() {
        assertThatThrownBy(() -> evaluer(TypeMethode.QUALITATIVE, NiveauPertinence.PERTINENT, "Vingt caractères !!!", null,
                Priorite.BASSE, null)).hasMessageContaining("30");
    }

    @Test
    @DisplayName("Sans cotation, l'évaluateur choisit la priorité ; avec elle, s'en écarter se motive")
    void priorite() {
        assertThatThrownBy(() -> evaluer(TypeMethode.QUALITATIVE, NiveauPertinence.PERTINENT, JUSTIFICATION, null, null, null))
                .hasMessageContaining("priorité");
        assertThatThrownBy(() -> evaluer(TypeMethode.PONDEREE, NiveauPertinence.PERTINENT, JUSTIFICATION, null, Priorite.BASSE, null))
                .hasMessageContaining("dites pourquoi");
        evaluer(TypeMethode.PONDEREE, NiveauPertinence.PERTINENT, JUSTIFICATION, null, Priorite.BASSE, "Échéance lointaine");
        assertThat(enjeu.getPriorite()).isEqualTo(Priorite.BASSE);
    }

    @Test
    @DisplayName("Une fréquence choisie à la main survit à une nouvelle évaluation")
    void frequenceChoisie() {
        enjeu.setFrequenceMois(3);
        evaluer(TypeMethode.PONDEREE, NiveauPertinence.PERTINENT, JUSTIFICATION, null, null, null);
        evaluer(TypeMethode.PONDEREE, NiveauPertinence.PERTINENT, JUSTIFICATION, null, Priorite.MOYENNE, "Réexamen");
        assertThat(enjeu.getFrequenceMois()).isEqualTo(3);
    }

    @Test
    @DisplayName("Hors de l'étape d'évaluation, rien ne s'évalue")
    void horsEtape() {
        enjeu.setStatut(StatutEnjeu.A_VALIDER);
        assertThatThrownBy(() -> evaluer(TypeMethode.PONDEREE, NiveauPertinence.PERTINENT, JUSTIFICATION, null, null, null))
                .isInstanceOf(BusinessException.class).hasMessageContaining("À valider");
    }
}
