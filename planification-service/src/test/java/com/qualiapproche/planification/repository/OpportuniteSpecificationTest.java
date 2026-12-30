package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.Opportunite;
import com.qualiapproche.planification.enumeration.PrioriteOpportunite;
import com.qualiapproche.planification.enumeration.StatutOpportunite;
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

/** La sélection paginée du registre des opportunités : direction, processus et statut en base. */
@DataJpaTest
class OpportuniteSpecificationTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID AUTRE_DIRECTION = UUID.randomUUID();

    @Autowired
    private OpportuniteRepository depot;

    @Autowired
    private TestEntityManager em;

    private UUID processus;
    private UUID autreProcessus;

    @BeforeEach
    void preparer() {
        processus = UUID.randomUUID();
        autreProcessus = UUID.randomUUID();

        opportunite("O-2026-001", StatutOpportunite.BROUILLON, processus, DIRECTION);
        opportunite("O-2026-002", StatutOpportunite.IDENTIFIEE, processus, DIRECTION);
        opportunite("O-2026-003", StatutOpportunite.EN_CONCRETISATION, autreProcessus, DIRECTION);
        opportunite("O-2026-004", StatutOpportunite.BROUILLON, processus, AUTRE_DIRECTION);
        em.flush();
    }

    @Test
    @DisplayName("La direction borne la sélection, le processus et le statut la restreignent")
    void filtres() {
        Page<Opportunite> page = depot.findAll(
                OpportuniteSpecification.de(DIRECTION, null, null), PageRequest.of(0, 20));
        assertThat(page.getContent()).extracting(Opportunite::getReference)
                .containsExactlyInAnyOrder("O-2026-001", "O-2026-002", "O-2026-003");

        Page<Opportunite> duProcessus = depot.findAll(
                OpportuniteSpecification.de(DIRECTION, processus, null), PageRequest.of(0, 20));
        assertThat(duProcessus.getContent()).extracting(Opportunite::getReference)
                .containsExactlyInAnyOrder("O-2026-001", "O-2026-002");

        Page<Opportunite> identifiees = depot.findAll(
                OpportuniteSpecification.de(DIRECTION, null, StatutOpportunite.IDENTIFIEE), PageRequest.of(0, 20));
        assertThat(identifiees.getContent()).extracting(Opportunite::getReference).containsExactly("O-2026-002");
    }

    @Test
    @DisplayName("Le tri et les bornes s'appliquent en base, avec le décompte du total")
    void pagination_et_tri() {
        Page<Opportunite> premiere = depot.findAll(
                OpportuniteSpecification.de(DIRECTION, null, null),
                PageRequest.of(0, 2, Sort.by(Sort.Direction.DESC, "reference")));

        assertThat(premiere.getContent()).extracting(Opportunite::getReference)
                .containsExactly("O-2026-003", "O-2026-002");
        assertThat(premiere.getTotalElements()).isEqualTo(3);
        assertThat(premiere.getTotalPages()).isEqualTo(2);
        assertThat(premiere.isLast()).isFalse();
    }

    @Test
    @DisplayName("Le tri par score classe les non cotées dernières en base descendante")
    void tri_par_score() {
        Opportunite cote = depot.findAll(OpportuniteSpecification.de(DIRECTION, null, null),
                PageRequest.of(0, 20)).getContent().stream()
                .filter(o -> o.getReference().equals("O-2026-002")).findFirst().orElseThrow();
        cote.setScore(20);
        cote.setPriorite(PrioriteOpportunite.de(20));
        em.flush();

        Page<Opportunite> page = depot.findAll(OpportuniteSpecification.de(DIRECTION, null, null),
                PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "score")));

        assertThat(page.getContent().get(0).getReference()).isEqualTo("O-2026-002");
    }

    private Opportunite opportunite(String reference, StatutOpportunite statut, UUID processusId, UUID directionId) {
        Opportunite o = new Opportunite();
        o.setReference(reference);
        o.setIntitule("Opportunité " + reference);
        o.setProcessusId(processusId);
        o.setProcessusLibelle("Processus");
        o.setStatut(statut);
        o.setDirectionId(directionId);
        return em.persist(o);
    }
}
