package com.qualiapproche.planification.service;

import com.qualiapproche.planification.Connexion;
import com.qualiapproche.planification.entities.StrategieTraitement;
import com.qualiapproche.planification.repository.StrategieTraitementRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les stratégies de traitement : catalogue ISO livré, adaptation, bascule. */
class StrategieTraitementServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();

    private final StrategieTraitementRepository depot = mock(StrategieTraitementRepository.class);
    private final StrategieTraitementService service = new StrategieTraitementService(depot);

    @BeforeEach
    void preparer() {
        Connexion.en(DIRECTION, null);
        when(depot.save(any(StrategieTraitement.class))).thenAnswer(i -> {
            StrategieTraitement s = i.getArgument(0);
            if (s.getId() == null) {
                s.setId(UUID.randomUUID());
            }
            return s;
        });
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    @Test
    @DisplayName("Le catalogue ISO 31000 §6.5.2 est livré à la première lecture : quatre stratégies")
    void catalogue_livre() {
        when(depot.findAllByDirectionIdOrderByCreatedAtAsc(DIRECTION)).thenReturn(List.of(), List.of(existante()));

        List<StrategieTraitement> strategies = service.lister();

        assertThat(strategies).hasSize(1);
        assertThat(StrategieTraitementService.LIVREES).hasSize(4);
        assertThat(StrategieTraitementService.LIVREES.stream().map(StrategieTraitementService.Catalogue::code))
                .containsExactly("EVITER", "REDUIRE", "PARTAGER", "ACCEPTER");
        assertThat(StrategieTraitementService.LIVREES.stream()
                .filter(c -> !c.actionObligatoire()).map(StrategieTraitementService.Catalogue::code))
                .containsExactly("ACCEPTER");
        verify(depot, times(4)).save(any(StrategieTraitement.class));
    }

    @Test
    @DisplayName("Le catalogue n'est pas relivré quand des stratégies existent déjà")
    void pas_de_relivraison() {
        when(depot.findAllByDirectionIdOrderByCreatedAtAsc(DIRECTION)).thenReturn(List.of(existante()));

        service.lister();

        verify(depot, never()).save(any());
    }

    @Test
    @DisplayName("La modification change libellé, correspondance ISO et état, pas la direction")
    void modification() {
        StrategieTraitement accepte = existante();
        when(depot.findById(accepte.getId())).thenReturn(Optional.of(accepte));

        StrategieTraitement saisie = new StrategieTraitement();
        saisie.setCode("ACCEPTER");
        saisie.setLibelle("Accepter (arbitrage direction)");
        saisie.setCorrespondanceIso("Maintien du risque fondé sur une décision éclairée");
        saisie.setActionObligatoire(false);
        saisie.setActif(false);
        saisie.setOrdre(4);
        saisie.setDirectionId(UUID.randomUUID());

        StrategieTraitement modifiee = service.modifier(accepte.getId(), saisie);

        assertThat(modifiee.getLibelle()).isEqualTo("Accepter (arbitrage direction)");
        assertThat(modifiee.isActif()).isFalse();
        assertThat(modifiee.getDirectionId()).isEqualTo(DIRECTION);
    }

    private StrategieTraitement existante() {
        StrategieTraitement strategie = new StrategieTraitement();
        strategie.setId(UUID.randomUUID());
        strategie.setCode("ACCEPTER");
        strategie.setLibelle("Accepter (décision éclairée)");
        strategie.setActionObligatoire(false);
        strategie.setActif(true);
        strategie.setOrdre(4);
        strategie.setDirectionId(DIRECTION);
        return strategie;
    }
}
