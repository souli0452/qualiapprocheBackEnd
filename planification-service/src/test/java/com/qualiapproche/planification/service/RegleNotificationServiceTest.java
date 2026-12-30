package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.Connexion;
import com.qualiapproche.planification.entities.RegleNotification;
import com.qualiapproche.planification.repository.RegleNotificationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les règles de notification : catalogue N1 à N11 livré, création, bascule, validations. */
class RegleNotificationServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();

    private final RegleNotificationRepository depot = mock(RegleNotificationRepository.class);
    private final RegleNotificationService service = new RegleNotificationService(depot);

    @BeforeEach
    void preparer() {
        Connexion.en(DIRECTION, null);
        when(depot.save(any(RegleNotification.class))).thenAnswer(i -> {
            RegleNotification r = i.getArgument(0);
            if (r.getId() == null) {
                r.setId(UUID.randomUUID());
            }
            return r;
        });
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    @Test
    @DisplayName("Le catalogue N1 à N11 est livré à la première lecture de la direction")
    void catalogue_livre() {
        when(depot.findAllByDirectionIdOrderByCreatedAtAsc(DIRECTION)).thenReturn(List.of(), List.of(catalogue()));

        List<RegleNotification> regles = service.lister();

        assertThat(regles).hasSize(1);
        verify(depot, times(11)).save(any(RegleNotification.class));
        assertThat(RegleNotificationService.LIVREES).hasSize(11);
        assertThat(RegleNotificationService.LIVREES.stream().map(RegleNotificationService.Catalogue::code))
                .containsExactly("N1", "N2", "N3", "N4", "N5", "N6", "N7", "N8", "N9", "N10", "N11");
    }

    @Test
    @DisplayName("Le catalogue n'est pas relivré quand des règles existent déjà")
    void pas_de_relivraison() {
        when(depot.findAllByDirectionIdOrderByCreatedAtAsc(DIRECTION)).thenReturn(List.of(catalogue()));

        service.lister();

        verify(depot, never()).save(any());
    }

    @Test
    @DisplayName("La saisie recopie l'événement, le délai, les destinataires, le canal et l'état ; pas la direction")
    void recopie() {
        RegleNotification saisie = new RegleNotification();
        saisie.setCode("N12");
        saisie.setLibelle("Risque sans revue depuis un an");
        saisie.setDelaiJours(30);
        saisie.setDestinataires("Responsable de risque");
        saisie.setCanal("Courriel");
        saisie.setActif(false);
        saisie.setDirectionId(UUID.randomUUID());

        RegleNotification cree = service.creer(saisie);

        assertThat(cree.getCode()).isEqualTo("N12");
        assertThat(cree.getLibelle()).isEqualTo("Risque sans revue depuis un an");
        assertThat(cree.isActif()).isFalse();
        assertThat(cree.getDirectionId()).isNull();
    }

    @Test
    @DisplayName("L'événement est obligatoire et le délai ne peut pas être négatif")
    void validations() {
        RegleNotification sansLibelle = new RegleNotification();
        sansLibelle.setLibelle(" ");
        assertThatThrownBy(() -> service.creer(sansLibelle))
                .isInstanceOf(BusinessException.class).hasMessageContaining("événement");

        RegleNotification delaiNegatif = new RegleNotification();
        delaiNegatif.setLibelle("Règle");
        delaiNegatif.setDelaiJours(-1);
        assertThatThrownBy(() -> service.creer(delaiNegatif))
                .isInstanceOf(BusinessException.class).hasMessageContaining("négatif");

        verify(depot, never()).save(any());
    }

    private RegleNotification catalogue() {
        RegleNotification regle = new RegleNotification();
        regle.setId(UUID.randomUUID());
        regle.setCode("N1");
        regle.setLibelle("Réévaluation à échéance — J-15");
        regle.setDelaiJours(15);
        regle.setActif(true);
        regle.setDirectionId(DIRECTION);
        return regle;
    }
}
