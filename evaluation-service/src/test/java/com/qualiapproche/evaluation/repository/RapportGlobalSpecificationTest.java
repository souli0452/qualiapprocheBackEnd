package com.qualiapproche.evaluation.repository;

import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.entities.RapportGlobal;
import com.qualiapproche.evaluation.entities.Signature;
import com.qualiapproche.evaluation.enumeration.StatutAudit;
import com.qualiapproche.evaluation.enumeration.StatutRapportGlobal;
import com.qualiapproche.evaluation.enumeration.StatutSignature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * La sélection paginée du registre des rapports d'audit : la direction borde la sélection, et la
 * lecture restreinte — un audit piloté, mené, signé ou déjà diffusé — se décide en base.
 */
@DataJpaTest
class RapportGlobalSpecificationTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID AUTRE_DIRECTION = UUID.randomUUID();
    private static final String MOI = "utilisateur-1";
    private static final UUID PROCESSUS_PILOTE = UUID.randomUUID();
    private static final UUID AUTRE_PROCESSUS = UUID.randomUUID();

    @Autowired
    private RapportGlobalRepository depot;

    @Autowired
    private TestEntityManager em;

    private UUID duProcessusPilote;
    private UUID chezUnSignataire;
    private UUID diffuse;
    private UUID clos;
    private UUID signeALancienne;
    private UUID enAttenteDeSignature;
    private UUID sansAudit;

    @BeforeEach
    void preparer() {
        duProcessusPilote = rapport("RG-PILOTE", StatutRapportGlobal.ELABORATION, DIRECTION,
                audit("A-PILOTE", PROCESSUS_PILOTE, StatutAudit.PLANIFIE, null));
        chezUnSignataire = rapport("RG-SIGNATAIRE", StatutRapportGlobal.ELABORATION, DIRECTION,
                audit("A-SIGNATAIRE", AUTRE_PROCESSUS, StatutAudit.PLANIFIE, signature(MOI, StatutSignature.EN_ATTENTE)));
        diffuse = rapport("RG-DIFFUSE", StatutRapportGlobal.DIFFUSE, DIRECTION,
                audit("A-DIFFUSE", AUTRE_PROCESSUS, StatutAudit.PLANIFIE, null));
        clos = rapport("RG-CLOS", StatutRapportGlobal.ELABORATION, DIRECTION,
                audit("A-CLOS", AUTRE_PROCESSUS, StatutAudit.CLOTURE, null));
        signeALancienne = rapport("RG-SIGNE", StatutRapportGlobal.ELABORATION, DIRECTION,
                audit("A-SIGNE", AUTRE_PROCESSUS, StatutAudit.PLANIFIE,
                        signature("autre-signataire", StatutSignature.SIGNEE)));
        enAttenteDeSignature = rapport("RG-ATTENTE", StatutRapportGlobal.ELABORATION, DIRECTION,
                audit("A-ATTENTE", AUTRE_PROCESSUS, StatutAudit.PLANIFIE,
                        signature("autre-signataire", StatutSignature.EN_ATTENTE)));
        sansAudit = rapport("RG-VIDE", StatutRapportGlobal.ELABORATION, DIRECTION, null);
        rapport("RG-AUTRE", StatutRapportGlobal.ELABORATION, AUTRE_DIRECTION,
                audit("A-AUTRE", PROCESSUS_PILOTE, StatutAudit.PLANIFIE, null));
        em.flush();
    }

    @Test
    @DisplayName("La direction borne la sélection, page par page")
    void filtres() {
        Page<RapportGlobal> page = depot.findAll(
                RapportGlobalSpecification.de(DIRECTION), PageRequest.of(0, 20));
        assertThat(page.getContent()).extracting(RapportGlobal::getReference)
                .contains("RG-PILOTE", "RG-DIFFUSE", "RG-VIDE")
                .doesNotContain("RG-AUTRE");
        assertThat(page.getTotalElements()).isEqualTo(7);
    }

    @Test
    @DisplayName("Un lecteur restreint ne voit que les rapports couvrant un audit lisible")
    void lecture_restreinte() {
        Specification<RapportGlobal> criteres = RapportGlobalSpecification.de(DIRECTION)
                .and(RapportGlobalSpecification.avecAuditLisible(MOI, Set.of(PROCESSUS_PILOTE)));

        Page<RapportGlobal> page = depot.findAll(criteres, PageRequest.of(0, 20));
        assertThat(page.getContent()).extracting(RapportGlobal::getReference)
                .containsExactlyInAnyOrder("RG-PILOTE", "RG-SIGNATAIRE", "RG-DIFFUSE", "RG-CLOS", "RG-SIGNE")
                .doesNotContain("RG-ATTENTE", "RG-VIDE");
    }

    @Test
    @DisplayName("Sans acteur ni processus, seuls la diffusion, la clôture et l'ancien circuit signé passent")
    void lecture_restreinte_sans_acteur() {
        Specification<RapportGlobal> criteres = RapportGlobalSpecification.de(DIRECTION)
                .and(RapportGlobalSpecification.avecAuditLisible(null, Set.of()));

        Page<RapportGlobal> page = depot.findAll(criteres, PageRequest.of(0, 20));
        assertThat(page.getContent()).extracting(RapportGlobal::getReference)
                .containsExactlyInAnyOrder("RG-DIFFUSE", "RG-CLOS", "RG-SIGNE");
    }

    @Test
    @DisplayName("Le tri par date de création descendante et les bornes s'appliquent en base")
    void pagination_et_tri() {
        ancrer(duProcessusPilote, LocalDateTime.now().plusDays(3));
        ancrer(diffuse, LocalDateTime.now().plusDays(2));
        ancrer(sansAudit, LocalDateTime.now().plusDays(1));

        Page<RapportGlobal> premiere = depot.findAll(RapportGlobalSpecification.de(DIRECTION),
                PageRequest.of(0, 2, Sort.by(Sort.Direction.DESC, "createdAt")));

        assertThat(premiere.getContent()).extracting(RapportGlobal::getId)
                .containsExactly(duProcessusPilote, diffuse);
        assertThat(premiere.getTotalElements()).isEqualTo(7);
        assertThat(premiere.getTotalPages()).isEqualTo(4);
    }

    /** Les dates de création nées du précédent flush se fixent, pour un tri déterministe. */
    private void ancrer(UUID rapportId, LocalDateTime creeLe) {
        RapportGlobal rapport = em.find(RapportGlobal.class, rapportId);
        rapport.setCreatedAt(creeLe);
        em.flush();
    }

    private UUID rapport(String reference, StatutRapportGlobal statut, UUID directionId, UUID auditId) {
        RapportGlobal rapport = new RapportGlobal();
        rapport.setReference(reference);
        rapport.setIntitule("Rapport " + reference);
        rapport.setStatut(statut);
        rapport.setDirectionId(directionId);
        em.persist(rapport);
        if (auditId != null) {
            Audit audit = em.find(Audit.class, auditId);
            audit.setRapportGlobal(rapport);
            audit.setReferenceRapport(reference);
        }
        return rapport.getId();
    }

    private UUID audit(String reference, UUID processusId, StatutAudit statut, Signature visa) {
        Audit audit = new Audit();
        audit.setReference(reference);
        audit.setDirectionId(DIRECTION);
        audit.setProcessusId(processusId);
        audit.setStatut(statut);
        em.persist(audit);
        if (visa != null) {
            visa.setAudit(audit);
            em.persist(visa);
        }
        return audit.getId();
    }

    private static Signature signature(String signataireId, StatutSignature statut) {
        Signature visa = new Signature();
        visa.setSignataireId(signataireId);
        visa.setOrdre(1);
        visa.setStatut(statut);
        return visa;
    }
}
