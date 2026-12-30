package com.qualiapproche.amelioration.repository;

import com.qualiapproche.amelioration.entities.Action;
import com.qualiapproche.common.spec.Filtres;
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

/** La sélection paginée du référentiel des actions : toute la table, page par page, tri borné. */
@DataJpaTest
class ActionSpecificationTest {

    private static final Set<String> CHAMPS_TRIABLES = Set.of("libelle", "description", "createdAt");

    @Autowired
    private ActionRepository depot;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void preparer() {
        Action former = action("Action A", "former les agents");
        Action auditer = action("Action B", "auditer le processus");
        Action suivre = action("Action C", "suivre les indicateurs");
        dater(former, LocalDateTime.now().minus(3, ChronoUnit.DAYS));
        dater(suivre, LocalDateTime.now().minus(1, ChronoUnit.DAYS));
        dater(auditer, LocalDateTime.now().minus(2, ChronoUnit.DAYS));
        em.flush();
    }

    @Test
    @DisplayName("Sans filtre, la sélection rend toutes les actions")
    void sansFiltre() {
        Page<Action> page = depot.findAll(ActionSpecification.toutes(), PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(Action::getLibelle)
                .containsExactlyInAnyOrder("Action A", "Action B", "Action C");
    }

    @Test
    @DisplayName("Le tri et les bornes s'appliquent en base, avec le décompte du total")
    void pagination_et_tri() {
        Page<Action> premiere = depot.findAll(ActionSpecification.toutes(),
                PageRequest.of(0, 2, Sort.by(Sort.Direction.ASC, "libelle")));

        assertThat(premiere.getContent()).extracting(Action::getLibelle)
                .containsExactly("Action A", "Action B");
        assertThat(premiere.getTotalElements()).isEqualTo(3);
        assertThat(premiere.getTotalPages()).isEqualTo(2);
        assertThat(premiere.isLast()).isFalse();
    }

    @Test
    @DisplayName("Sans tri demandé, l'ordre par défaut est la date de création descendante")
    void tri_par_defaut() {
        Page<Action> page = depot.findAll(ActionSpecification.toutes(),
                Filtres.ordonnee(PageRequest.of(0, 10), Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES));

        assertThat(page.getContent()).extracting(Action::getLibelle)
                .containsExactly("Action C", "Action B", "Action A");
    }

    @Test
    @DisplayName("Un tri demandé sur un champ hors liste retombe sur l'ordre par défaut")
    void tri_hors_liste() {
        Page<Action> page = depot.findAll(ActionSpecification.toutes(),
                Filtres.ordonnee(PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "champInconnu")),
                        Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES));

        assertThat(page.getContent()).extracting(Action::getLibelle)
                .containsExactly("Action C", "Action B", "Action A");
    }

    @Test
    @DisplayName("Un tri demandé sur un champ de la liste survit à la borne")
    void tri_autorise() {
        Page<Action> page = depot.findAll(ActionSpecification.toutes(),
                Filtres.ordonnee(PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "description")),
                        Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES));

        assertThat(page.getContent()).extracting(Action::getDescription)
                .containsExactly("suivre les indicateurs", "former les agents", "auditer le processus");
    }

    private Action action(String libelle, String description) {
        Action action = new Action();
        action.setLibelle(libelle);
        action.setDescription(description);
        return em.persist(action);
    }

    private void dater(Action action, LocalDateTime creeeLe) {
        action.setCreatedAt(creeeLe);
        em.flush();
    }
}
