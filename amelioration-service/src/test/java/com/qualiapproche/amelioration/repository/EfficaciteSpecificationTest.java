package com.qualiapproche.amelioration.repository;

import com.qualiapproche.amelioration.entities.Efficacite;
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

/** La sélection paginée du référentiel des efficacités : toute la table, page par page, tri borné. */
@DataJpaTest
class EfficaciteSpecificationTest {

    private static final Set<String> CHAMPS_TRIABLES = Set.of("libelle", "description", "createdAt");

    @Autowired
    private EfficaciteRepository depot;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void preparer() {
        Efficacite ancienne = efficacite("Efficace", "l'action a atteint son objectif");
        Efficacite moyenne = efficacite("Partiellement efficace", "objectif partiellement atteint");
        Efficacite recente = efficacite("Non efficace", "objectif non atteint");
        dater(ancienne, LocalDateTime.now().minus(3, ChronoUnit.DAYS));
        dater(recente, LocalDateTime.now().minus(1, ChronoUnit.DAYS));
        dater(moyenne, LocalDateTime.now().minus(2, ChronoUnit.DAYS));
        em.flush();
    }

    @Test
    @DisplayName("Sans filtre, la sélection rend toutes les efficacités")
    void sansFiltre() {
        Page<Efficacite> page = depot.findAll(EfficaciteSpecification.toutes(), PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(Efficacite::getLibelle)
                .containsExactlyInAnyOrder("Efficace", "Partiellement efficace", "Non efficace");
    }

    @Test
    @DisplayName("Le tri et les bornes s'appliquent en base, avec le décompte du total")
    void pagination_et_tri() {
        Page<Efficacite> premiere = depot.findAll(EfficaciteSpecification.toutes(),
                PageRequest.of(0, 2, Sort.by(Sort.Direction.ASC, "libelle")));

        assertThat(premiere.getContent()).extracting(Efficacite::getLibelle)
                .containsExactly("Efficace", "Non efficace");
        assertThat(premiere.getTotalElements()).isEqualTo(3);
        assertThat(premiere.getTotalPages()).isEqualTo(2);
        assertThat(premiere.isLast()).isFalse();
    }

    @Test
    @DisplayName("Sans tri demandé, l'ordre par défaut est la date de création descendante")
    void tri_par_defaut() {
        Page<Efficacite> page = depot.findAll(EfficaciteSpecification.toutes(),
                Filtres.ordonnee(PageRequest.of(0, 10), Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES));

        assertThat(page.getContent()).extracting(Efficacite::getLibelle)
                .containsExactly("Non efficace", "Partiellement efficace", "Efficace");
    }

    @Test
    @DisplayName("Un tri demandé sur un champ hors liste retombe sur l'ordre par défaut")
    void tri_hors_liste() {
        Page<Efficacite> page = depot.findAll(EfficaciteSpecification.toutes(),
                Filtres.ordonnee(PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "champInconnu")),
                        Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES));

        assertThat(page.getContent()).extracting(Efficacite::getLibelle)
                .containsExactly("Non efficace", "Partiellement efficace", "Efficace");
    }

    @Test
    @DisplayName("Un tri demandé sur un champ de la liste survit à la borne")
    void tri_autorise() {
        Page<Efficacite> page = depot.findAll(EfficaciteSpecification.toutes(),
                Filtres.ordonnee(PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "description")),
                        Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES));

        assertThat(page.getContent()).extracting(Efficacite::getLibelle)
                .containsExactly("Efficace", "Non efficace", "Partiellement efficace");
    }

    private Efficacite efficacite(String libelle, String description) {
        Efficacite efficacite = new Efficacite();
        efficacite.setLibelle(libelle);
        efficacite.setDescription(description);
        return em.persist(efficacite);
    }

    private void dater(Efficacite efficacite, LocalDateTime creeeLe) {
        efficacite.setCreatedAt(creeeLe);
        em.flush();
    }
}
