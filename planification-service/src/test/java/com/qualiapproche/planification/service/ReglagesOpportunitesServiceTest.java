package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.Connexion;
import com.qualiapproche.planification.entities.ReglagesOpportunites;
import com.qualiapproche.planification.repository.ReglagesOpportunitesRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les critères des opportunités : échelles et seuils, valeurs livrées, validations. */
class ReglagesOpportunitesServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();

    private final ReglagesOpportunitesRepository depot = mock(ReglagesOpportunitesRepository.class);
    private final ReglagesOpportunitesService service = new ReglagesOpportunitesService(depot);

    @BeforeEach
    void preparer() {
        Connexion.en(DIRECTION, null);
        when(depot.save(any(ReglagesOpportunites.class))).thenAnswer(i -> i.getArgument(0));
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    @Test
    @DisplayName("Sans ligne en base, les échelles livrées de la maquette s'appliquent")
    void defauts() {
        when(depot.findByDirectionId(DIRECTION)).thenReturn(Optional.empty());

        ReglagesOpportunites reglages = service.lire();

        assertThat(reglages.getEchellePotentiel()).containsExactly("Très faible", "Faible", "Moyen", "Élevé", "Très élevé");
        assertThat(reglages.getEchelleFaisabilite()).containsExactly("Très difficile", "Difficile", "Moyenne", "Facile", "Très facile");
        assertThat(reglages.getEchelleInteret()).containsExactly("Faible", "Moyen", "Fort");
        assertThat(reglages.getSeuilAEtudier()).isEqualTo(8);
        assertThat(reglages.getSeuilPrioritaire()).isEqualTo(15);
    }

    @Test
    @DisplayName("L'enregistrement remplace les échelles et les seuils de la direction")
    void enregistrer() {
        when(depot.findByDirectionId(DIRECTION)).thenReturn(Optional.empty());

        ReglagesOpportunites saisie = new ReglagesOpportunites();
        saisie.setEchellePotentiel(List.of("Faible", "Fort"));
        saisie.setEchelleFaisabilite(List.of("Difficile", "Facile"));
        saisie.setEchelleInteret(List.of("Secondaire", "Stratégique"));
        saisie.setSeuilAEtudier(5);
        saisie.setSeuilPrioritaire(12);

        ReglagesOpportunites enregistres = service.enregistrer(saisie);

        assertThat(enregistres.getEchellePotentiel()).containsExactly("Faible", "Fort");
        assertThat(enregistres.getSeuilPrioritaire()).isEqualTo(12);
        assertThat(enregistres.getDirectionId()).isEqualTo(DIRECTION);
        verify(depot).save(any());
    }

    @Test
    @DisplayName("Une échelle compte au moins deux niveaux sans vide, et Prioritaire dépasse À étudier")
    void validations() {
        ReglagesOpportunites tropCourte = new ReglagesOpportunites();
        tropCourte.setEchellePotentiel(List.of("Seul"));
        tropCourte.setEchelleFaisabilite(List.of("A", "B"));
        tropCourte.setEchelleInteret(List.of("A", "B"));
        assertThatThrownBy(() -> service.enregistrer(tropCourte))
                .isInstanceOf(BusinessException.class).hasMessageContaining("Potentiel");

        ReglagesOpportunites niveauVide = new ReglagesOpportunites();
        niveauVide.setEchellePotentiel(List.of("A", " "));
        niveauVide.setEchelleFaisabilite(List.of("A", "B"));
        niveauVide.setEchelleInteret(List.of("A", "B"));
        assertThatThrownBy(() -> service.enregistrer(niveauVide))
                .isInstanceOf(BusinessException.class).hasMessageContaining("sans libellé");

        ReglagesOpportunites seuilsInverses = saisieValide();
        seuilsInverses.setSeuilAEtudier(15);
        seuilsInverses.setSeuilPrioritaire(8);
        assertThatThrownBy(() -> service.enregistrer(seuilsInverses))
                .isInstanceOf(BusinessException.class).hasMessageContaining("Prioritaire");
    }

    private static ReglagesOpportunites saisieValide() {
        ReglagesOpportunites saisie = new ReglagesOpportunites();
        saisie.setEchellePotentiel(List.of("A", "B"));
        saisie.setEchelleFaisabilite(List.of("A", "B"));
        saisie.setEchelleInteret(List.of("A", "B"));
        saisie.setSeuilAEtudier(4);
        saisie.setSeuilPrioritaire(9);
        return saisie;
    }
}
