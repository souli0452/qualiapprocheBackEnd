package com.qualiapproche.amelioration.repository;

import com.qualiapproche.amelioration.entities.Reclamation;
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
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** La sélection paginée du registre des réclamations : toute la table, page par page, tri borné. */
@DataJpaTest
class ReclamationSpecificationTest {

    private static final Set<String> CHAMPS_TRIABLES =
            Set.of("numeroReference", "nomDemendeur", "dateReclamation", "createdAt");

    @Autowired
    private ReclamationRepository depot;

    @Autowired
    private TestEntityManager em;

    private Reclamation ancienne;
    private Reclamation recente;
    private Reclamation moyenne;

    @BeforeEach
    void preparer() {
        ancienne = reclamation("REC-2026-001", "Dupont", "01-02-2026");
        moyenne = reclamation("REC-2026-002", "Martin", "15-02-2026");
        recente = reclamation("REC-2026-003", "Dupont", "28-02-2026");
        dater(ancienne, LocalDateTime.now().minus(3, ChronoUnit.DAYS));
        dater(recente, LocalDateTime.now().minus(1, ChronoUnit.DAYS));
        dater(moyenne, LocalDateTime.now().minus(2, ChronoUnit.DAYS));
        em.flush();
    }

    @Test
    @DisplayName("Sans filtre, la sélection rend toutes les réclamations")
    void sansFiltre() {
        Page<Reclamation> page = depot.findAll(ReclamationSpecification.toutes(), PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(Reclamation::getNumeroReference)
                .containsExactlyInAnyOrder("REC-2026-001", "REC-2026-002", "REC-2026-003");
    }

    @Test
    @DisplayName("Le tri et les bornes s'appliquent en base, avec le décompte du total")
    void pagination_et_tri() {
        Page<Reclamation> premiere = depot.findAll(ReclamationSpecification.toutes(),
                PageRequest.of(0, 2, Sort.by(Sort.Direction.ASC, "numeroReference")));

        assertThat(premiere.getContent()).extracting(Reclamation::getNumeroReference)
                .containsExactly("REC-2026-001", "REC-2026-002");
        assertThat(premiere.getTotalElements()).isEqualTo(3);
        assertThat(premiere.getTotalPages()).isEqualTo(2);
        assertThat(premiere.isLast()).isFalse();

        Page<Reclamation> derniere = depot.findAll(ReclamationSpecification.toutes(),
                PageRequest.of(1, 2, Sort.by(Sort.Direction.ASC, "numeroReference")));
        assertThat(derniere.getContent()).extracting(Reclamation::getNumeroReference)
                .containsExactly("REC-2026-003");
        assertThat(derniere.isLast()).isTrue();
    }

    @Test
    @DisplayName("Sans tri demandé, l'ordre par défaut est la date de création descendante")
    void tri_par_defaut() {
        Page<Reclamation> page = depot.findAll(ReclamationSpecification.toutes(),
                Filtres.ordonnee(PageRequest.of(0, 10), Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES));

        assertThat(page.getContent()).extracting(Reclamation::getNumeroReference)
                .containsExactly("REC-2026-003", "REC-2026-002", "REC-2026-001");
    }

    @Test
    @DisplayName("Un tri demandé sur un champ hors liste retombe sur l'ordre par défaut")
    void tri_hors_liste() {
        Page<Reclamation> page = depot.findAll(ReclamationSpecification.toutes(),
                Filtres.ordonnee(PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "champInconnu")),
                        Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES));

        assertThat(page.getContent()).extracting(Reclamation::getNumeroReference)
                .containsExactly("REC-2026-003", "REC-2026-002", "REC-2026-001");
    }

    @Test
    @DisplayName("Un tri demandé sur un champ de la liste survit à la borne")
    void tri_autorise() {
        Page<Reclamation> page = depot.findAll(ReclamationSpecification.toutes(),
                Filtres.ordonnee(PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "nomDemendeur")),
                        Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES));

        List<String> demandeurs = page.getContent().stream().map(Reclamation::getNomDemendeur).toList();
        assertThat(demandeurs).containsExactly("Dupont", "Dupont", "Martin");
    }

    private Reclamation reclamation(String numeroReference, String nomDemendeur, String dateReclamation) {
        Reclamation reclamation = new Reclamation();
        reclamation.setNumeroReference(numeroReference);
        reclamation.setNomDemendeur(nomDemendeur);
        reclamation.setDateReclamation(dateReclamation);
        return em.persist(reclamation);
    }

    private void dater(Reclamation reclamation, LocalDateTime creeeLe) {
        reclamation.setCreatedAt(creeeLe);
        em.flush();
    }
}
