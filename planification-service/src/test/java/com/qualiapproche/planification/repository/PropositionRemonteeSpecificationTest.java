package com.qualiapproche.planification.repository;

import com.qualiapproche.common.enumeration.NiveauPressenti;
import com.qualiapproche.common.enumeration.StatutRemontee;
import com.qualiapproche.common.enumeration.TypeRemontee;
import com.qualiapproche.planification.entities.PropositionRemontee;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** La sélection paginée des remontées : direction, statut et hors-délai en base. */
@DataJpaTest
class PropositionRemonteeSpecificationTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID AUTRE_DIRECTION = UUID.randomUUID();
    private static final Instant MAINTENANT = Instant.parse("2026-12-15T00:00:00Z");

    @Autowired
    private PropositionRemonteeRepository depot;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void preparer() {
        Instant recue = Instant.parse("2026-12-01T00:00:00Z");
        // Dans les délais, toujours à qualifier : l'échéance tombe après l'instant présent.
        remontee("NC-001", StatutRemontee.A_QUALIFIER, DIRECTION, recue, MAINTENANT.plus(5, ChronoUnit.DAYS), null);
        // Hors délais à qualifier : l'échéance est passée, la jauge est l'instant présent.
        remontee("NC-002", StatutRemontee.A_QUALIFIER, DIRECTION, recue,
                MAINTENANT.minus(1, ChronoUnit.DAYS), null);
        // Qualifiée dans les délais : la jauge est la qualification, avant l'échéance.
        remontee("NC-003", StatutRemontee.INTEGRE, DIRECTION, recue, recue.plus(10, ChronoUnit.DAYS),
                recue.plus(2, ChronoUnit.DAYS));
        // Qualifiée hors délais : la qualification dépasse l'échéance.
        remontee("NC-004", StatutRemontee.INTEGRE, DIRECTION, recue,
                MAINTENANT.minus(3, ChronoUnit.DAYS), MAINTENANT.minus(2, ChronoUnit.DAYS));
        remontee("NC-005", StatutRemontee.A_QUALIFIER, AUTRE_DIRECTION, recue,
                MAINTENANT.minus(1, ChronoUnit.DAYS), null);
        em.flush();
    }

    @Test
    @DisplayName("La direction borne la sélection, le statut la restreint")
    void direction_et_statut() {
        Page<PropositionRemontee> page = depot.findAll(
                PropositionRemonteeSpecification.de(DIRECTION, null, null, MAINTENANT), PageRequest.of(0, 20));
        assertThat(page.getContent()).extracting(PropositionRemontee::getReference)
                .containsExactlyInAnyOrder("NC-001", "NC-002", "NC-003", "NC-004");

        Page<PropositionRemontee> aQualifier = depot.findAll(
                PropositionRemonteeSpecification.de(DIRECTION, StatutRemontee.A_QUALIFIER, null, MAINTENANT),
                PageRequest.of(0, 20));
        assertThat(aQualifier.getContent()).extracting(PropositionRemontee::getReference)
                .containsExactlyInAnyOrder("NC-001", "NC-002");
    }

    @Test
    @DisplayName("Le hors-délai se lit sur la qualification si elle est connue, sur l'instant présent sinon")
    void hors_delai() {
        Page<PropositionRemontee> hors = depot.findAll(
                PropositionRemonteeSpecification.de(DIRECTION, null, true, MAINTENANT), PageRequest.of(0, 20));
        assertThat(hors.getContent()).extracting(PropositionRemontee::getReference)
                .containsExactlyInAnyOrder("NC-002", "NC-004");

        Page<PropositionRemontee> dans = depot.findAll(
                PropositionRemonteeSpecification.de(DIRECTION, null, false, MAINTENANT), PageRequest.of(0, 20));
        assertThat(dans.getContent()).extracting(PropositionRemontee::getReference)
                .containsExactlyInAnyOrder("NC-001", "NC-003");
    }

    @Test
    @DisplayName("Le tri et les bornes s'appliquent en base, avec le décompte du total")
    void pagination_et_tri() {
        Page<PropositionRemontee> premiere = depot.findAll(
                PropositionRemonteeSpecification.de(DIRECTION, null, null, MAINTENANT),
                PageRequest.of(0, 2, Sort.by(Sort.Direction.DESC, "reference")));

        assertThat(premiere.getContent()).extracting(PropositionRemontee::getReference)
                .containsExactly("NC-004", "NC-003");
        assertThat(premiere.getTotalElements()).isEqualTo(4);
        assertThat(premiere.getTotalPages()).isEqualTo(2);
        assertThat(premiere.isLast()).isFalse();
    }

    private void remontee(String reference, StatutRemontee statut, UUID directionId, Instant recueLe,
                          Instant echeance, Instant qualifieeLe) {
        PropositionRemontee p = new PropositionRemontee();
        p.setReference(reference);
        p.setDeclarationId(UUID.randomUUID());
        p.setNonConformiteId(UUID.randomUUID());
        p.setNumeroNc("NC-2026-" + reference);
        p.setTypeInitial(TypeRemontee.RISQUE);
        p.setTypeRetenu(TypeRemontee.RISQUE);
        p.setIntitule("Remontée " + reference);
        p.setNiveauPressenti(NiveauPressenti.ELEVE);
        p.setDeclareParId("declarant");
        p.setRecueLe(recueLe);
        p.setEcheanceQualificationLe(echeance);
        p.setStatut(statut);
        p.setQualifieeLe(qualifieeLe);
        p.setDirectionId(directionId);
        em.persist(p);
    }
}
