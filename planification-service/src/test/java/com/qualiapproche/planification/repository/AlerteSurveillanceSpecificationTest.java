package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.AlerteSurveillance;
import com.qualiapproche.planification.enumeration.NatureAlerte;
import com.qualiapproche.planification.enumeration.StatutAlerteSurveillance;
import com.qualiapproche.planification.enumeration.TypeElementRO;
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

/** La sélection paginée des alertes de surveillance : direction et statut en base. */
@DataJpaTest
class AlerteSurveillanceSpecificationTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID AUTRE_DIRECTION = UUID.randomUUID();

    @Autowired
    private AlerteSurveillanceRepository depot;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void preparer() {
        alerte(DIRECTION, StatutAlerteSurveillance.OUVERTE);
        alerte(DIRECTION, StatutAlerteSurveillance.OUVERTE);
        alerte(DIRECTION, StatutAlerteSurveillance.CLASSEE);
        alerte(AUTRE_DIRECTION, StatutAlerteSurveillance.OUVERTE);
        em.flush();
    }

    @Test
    @DisplayName("Seules les alertes ouvertes de la direction se lisent, de la plus récente à la plus ancienne")
    void ouvertes_de_la_direction() {
        Page<AlerteSurveillance> page = depot.findAll(
                AlerteSurveillanceSpecification.de(DIRECTION, StatutAlerteSurveillance.OUVERTE),
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt")));

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent()).allSatisfy(a -> {
            assertThat(a.getDirectionId()).isEqualTo(DIRECTION);
            assertThat(a.getStatut()).isEqualTo(StatutAlerteSurveillance.OUVERTE);
        });
    }

    private void alerte(UUID directionId, StatutAlerteSurveillance statut) {
        AlerteSurveillance a = new AlerteSurveillance();
        a.setDirectionId(directionId);
        a.setNature(NatureAlerte.KRI_SEUIL_ALERTE);
        a.setElementType(TypeElementRO.RISQUE);
        a.setElementId(UUID.randomUUID());
        a.setSource("Test");
        a.setDetail("Détail de l'alerte");
        a.setCleUnicite(UUID.randomUUID().toString());
        a.setStatut(statut);
        em.persist(a);
    }
}
