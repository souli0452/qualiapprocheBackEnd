package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.Synthese;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** La sélection paginée des synthèses figées : la direction borne la sélection en base. */
@DataJpaTest
class SyntheseSpecificationTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID AUTRE_DIRECTION = UUID.randomUUID();

    @Autowired
    private SyntheseRepository depot;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void preparer() {
        synthese("S-2026-001", DIRECTION);
        synthese("S-2026-002", DIRECTION);
        synthese("S-2026-003", DIRECTION);
        synthese("S-2026-004", AUTRE_DIRECTION);
        em.flush();
    }

    @Test
    @DisplayName("La direction borne la sélection : l'autre direction n'y figure pas")
    void direction() {
        Page<Synthese> page = depot.findAll(SyntheseSpecification.deLaDirection(DIRECTION),
                PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(Synthese::getReference)
                .containsExactlyInAnyOrder("S-2026-001", "S-2026-002", "S-2026-003");
    }

    @Test
    @DisplayName("Le tri et les bornes s'appliquent en base, avec le décompte du total")
    void pagination_et_tri() {
        Page<Synthese> premiere = depot.findAll(SyntheseSpecification.deLaDirection(DIRECTION),
                PageRequest.of(0, 2, Sort.by(Sort.Direction.DESC, "reference")));

        assertThat(premiere.getContent()).extracting(Synthese::getReference)
                .containsExactly("S-2026-003", "S-2026-002");
        assertThat(premiere.getTotalElements()).isEqualTo(3);
        assertThat(premiere.getTotalPages()).isEqualTo(2);
        assertThat(premiere.isLast()).isFalse();
    }

    private Synthese synthese(String reference, UUID directionId) {
        Synthese s = new Synthese();
        s.setReference(reference);
        s.setDirectionId(directionId);
        s.setPeriodeDebut(LocalDate.of(2026, 1, 1));
        s.setPeriodeFin(LocalDate.of(2026, 6, 30));
        s.setContenu("{}");
        return em.persist(s);
    }
}
