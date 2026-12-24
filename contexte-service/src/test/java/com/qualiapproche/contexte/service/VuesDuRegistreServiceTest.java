package com.qualiapproche.contexte.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qualiapproche.contexte.Connexion;
import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.dto.FiltreEnjeux;
import com.qualiapproche.contexte.dto.VueSaisie;
import com.qualiapproche.contexte.entities.VueDuRegistre;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.TypeEnjeu;
import com.qualiapproche.contexte.repository.VueDuRegistreRepository;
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
import static org.mockito.Mockito.when;

class VuesDuRegistreServiceTest {

    private final VueDuRegistreRepository depot = mock(VueDuRegistreRepository.class);
    private final VuesDuRegistreService service = new VuesDuRegistreService(depot, new ObjectMapper());
    private final FiltreEnjeux filtres = new FiltreEnjeux("factur", List.of(StatutEnjeu.PERTINENT), TypeEnjeu.EXTERNE, null, null,
            Priorite.HAUTE, null, null, null, true, false);

    @BeforeEach
    void preparer() {
        Connexion.en(Fiches.DIRECTION, null);
        when(depot.save(any())).thenAnswer(i -> {
            VueDuRegistre vue = i.getArgument(0);
            vue.setId(UUID.randomUUID());
            return vue;
        });
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    @Test
    @DisplayName("Une vue rend les filtres tels qu'ils ont été gardés")
    void allerRetour() {
        assertThat(service.creer(new VueSaisie(" Prioritaires en retard ", filtres)))
                .satisfies(v -> assertThat(v.filtres()).isEqualTo(filtres))
                .satisfies(v -> assertThat(v.nom()).isEqualTo("Prioritaires en retard"));
    }

    @Test
    @DisplayName("Deux vues d'une même personne ne portent pas le même nom ; celle d'un autre n'existe pas pour elle")
    void refus() {
        VueDuRegistre vue = new VueDuRegistre();
        vue.setId(UUID.randomUUID());
        vue.setNom("Mes enjeux");
        when(depot.findAllByDirectionIdAndUtilisateurIdOrderByNom(Fiches.DIRECTION, "utilisateur")).thenReturn(List.of(vue));

        assertThatThrownBy(() -> service.creer(new VueSaisie("MES ENJEUX", filtres))).hasMessageContaining("déjà une vue");
        assertThatThrownBy(() -> service.supprimer(UUID.randomUUID())).hasMessageContaining("Aucune de vos vues");
    }
}
