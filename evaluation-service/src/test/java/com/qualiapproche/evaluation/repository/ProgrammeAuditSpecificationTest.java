package com.qualiapproche.evaluation.repository;

import com.qualiapproche.evaluation.entities.ProgrammeAudit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** La sélection paginée du registre des programmes d'audit : la direction borde la sélection en base. */
@DataJpaTest
class ProgrammeAuditSpecificationTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID AUTRE_DIRECTION = UUID.randomUUID();

    @Autowired
    private ProgrammeAuditRepository depot;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void preparer() {
        em.persist(programme(2024, DIRECTION));
        em.persist(programme(2025, DIRECTION));
        em.persist(programme(2026, DIRECTION));
        em.persist(programme(2026, AUTRE_DIRECTION));
        em.flush();
    }

    @Test
    @DisplayName("La direction borne la sélection, page par page")
    void filtres() {
        Page<ProgrammeAudit> page = depot.findAll(
                ProgrammeAuditSpecification.de(DIRECTION), PageRequest.of(0, 20));
        assertThat(page.getContent()).extracting(ProgrammeAudit::getReference)
                .containsExactlyInAnyOrder("PA-2024", "PA-2025", "PA-2026");
        assertThat(page.getTotalElements()).isEqualTo(3);
    }

    @Test
    @DisplayName("Le tri et les bornes s'appliquent en base, avec le décompte du total")
    void pagination_et_tri() {
        Page<ProgrammeAudit> premiere = depot.findAll(
                ProgrammeAuditSpecification.de(DIRECTION),
                PageRequest.of(0, 2, Sort.by(Sort.Direction.DESC, "annee")));

        assertThat(premiere.getContent()).extracting(ProgrammeAudit::getAnnee).containsExactly(2026, 2025);
        assertThat(premiere.getTotalElements()).isEqualTo(3);
        assertThat(premiere.getTotalPages()).isEqualTo(2);
        assertThat(premiere.isLast()).isFalse();
    }

    private static ProgrammeAudit programme(int annee, UUID directionId) {
        ProgrammeAudit programme = new ProgrammeAudit();
        programme.setReference("PA-" + annee);
        programme.setAnnee(annee);
        programme.setIntitule("Programme d'audit " + annee);
        programme.setDirectionId(directionId);
        return programme;
    }
}
