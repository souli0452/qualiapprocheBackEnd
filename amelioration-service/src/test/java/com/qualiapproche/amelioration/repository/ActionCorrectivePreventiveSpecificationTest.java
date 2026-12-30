package com.qualiapproche.amelioration.repository;

import com.qualiapproche.amelioration.entities.ActionCorrectivePreventive;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.common.utils.StatutEnum;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** La sélection paginée du registre des actions correctives et préventives : toute la table, page par page, tri borné. */
@DataJpaTest
class ActionCorrectivePreventiveSpecificationTest {

    private static final Set<String> CHAMPS_TRIABLES =
            Set.of("libelle", "responsable", "statut", "type", "dateDebut", "dateFin", "createdAt");

    @Autowired
    private ActionCorrectivePreventiveRepository depot;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void preparer() {
        ActionCorrectivePreventive ancienne = action("CAP-1", "Dupont", StatutEnum.ACTIF, "01-03-2026");
        ActionCorrectivePreventive moyenne = action("CAP-2", "Martin", StatutEnum.INACTIF, "05-03-2026");
        ActionCorrectivePreventive recente = action("CAP-3", "Dupont", StatutEnum.ACTIF, "12-03-2026");
        dater(ancienne, LocalDateTime.now().minus(3, ChronoUnit.DAYS));
        dater(recente, LocalDateTime.now().minus(1, ChronoUnit.DAYS));
        dater(moyenne, LocalDateTime.now().minus(2, ChronoUnit.DAYS));
        em.flush();
    }

    @Test
    @DisplayName("Sans filtre, la sélection rend toutes les actions, actives comme inactives")
    void sansFiltre() {
        Page<ActionCorrectivePreventive> page = depot.findAll(
                ActionCorrectivePreventiveSpecification.toutes(), PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(ActionCorrectivePreventive::getLibelle)
                .containsExactlyInAnyOrder("CAP-1", "CAP-2", "CAP-3");
        assertThat(page.getContent()).extracting(ActionCorrectivePreventive::getStatut)
                .containsExactlyInAnyOrder(StatutEnum.ACTIF, StatutEnum.INACTIF, StatutEnum.ACTIF);
    }

    @Test
    @DisplayName("Le tri et les bornes s'appliquent en base, avec le décompte du total")
    void pagination_et_tri() {
        Page<ActionCorrectivePreventive> premiere = depot.findAll(
                ActionCorrectivePreventiveSpecification.toutes(),
                PageRequest.of(0, 2, Sort.by(Sort.Direction.ASC, "libelle")));

        assertThat(premiere.getContent()).extracting(ActionCorrectivePreventive::getLibelle)
                .containsExactly("CAP-1", "CAP-2");
        assertThat(premiere.getTotalElements()).isEqualTo(3);
        assertThat(premiere.getTotalPages()).isEqualTo(2);
        assertThat(premiere.isLast()).isFalse();
    }

    @Test
    @DisplayName("Sans tri demandé, l'ordre par défaut est la date de création descendante")
    void tri_par_defaut() {
        Page<ActionCorrectivePreventive> page = depot.findAll(
                ActionCorrectivePreventiveSpecification.toutes(),
                Filtres.ordonnee(PageRequest.of(0, 10), Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES));

        assertThat(page.getContent()).extracting(ActionCorrectivePreventive::getLibelle)
                .containsExactly("CAP-3", "CAP-2", "CAP-1");
    }

    @Test
    @DisplayName("Un tri demandé sur un champ hors liste retombe sur l'ordre par défaut")
    void tri_hors_liste() {
        Page<ActionCorrectivePreventive> page = depot.findAll(
                ActionCorrectivePreventiveSpecification.toutes(),
                Filtres.ordonnee(PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "exigences")),
                        Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES));

        assertThat(page.getContent()).extracting(ActionCorrectivePreventive::getLibelle)
                .containsExactly("CAP-3", "CAP-2", "CAP-1");
    }

    @Test
    @DisplayName("Un tri demandé sur un champ de la liste survit à la borne")
    void tri_autorise() {
        Page<ActionCorrectivePreventive> page = depot.findAll(
                ActionCorrectivePreventiveSpecification.toutes(),
                Filtres.ordonnee(PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "dateDebut")),
                        Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES));

        assertThat(page.getContent()).extracting(ActionCorrectivePreventive::getLibelle)
                .containsExactly("CAP-1", "CAP-2", "CAP-3");
    }

    private ActionCorrectivePreventive action(String libelle, String responsable, StatutEnum statut, String dateDebut) {
        ActionCorrectivePreventive action = new ActionCorrectivePreventive();
        action.setLibelle(libelle);
        action.setResponsable(responsable);
        action.setStatut(statut);
        action.setType("Corrective");
        action.setDateDebut(dateDebut);
        action.setDateFin("31-12-2026");
        return em.persist(action);
    }

    private void dater(ActionCorrectivePreventive action, LocalDateTime creeeLe) {
        action.setCreatedAt(creeeLe);
        em.flush();
    }
}
