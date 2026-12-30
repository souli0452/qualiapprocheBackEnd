package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.Connexion;
import com.qualiapproche.planification.dto.PerimetreDto;
import com.qualiapproche.planification.dto.PerimetreSaisie;
import com.qualiapproche.planification.entities.Categorie;
import com.qualiapproche.planification.entities.Perimetre;
import com.qualiapproche.planification.enumeration.StatutPerimetre;
import com.qualiapproche.planification.enumeration.TypeCategorie;
import com.qualiapproche.planification.numerotation.NumerotationDesPerimetres;
import com.qualiapproche.planification.repository.PerimetreRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les périmètres d'analyse : cycle de vie, référence attribuée, rattachement du risque. */
class PerimetreServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID NIVEAU = UUID.randomUUID();

    private final PerimetreRepository depot = mock(PerimetreRepository.class);
    private final CategorieService categories = mock(CategorieService.class);
    private final PersonnesDeLaDirection personnes = mock(PersonnesDeLaDirection.class);
    private final NumerotationDesPerimetres numerotation = mock(NumerotationDesPerimetres.class);
    private final PerimetreService service = new PerimetreService(depot, categories, personnes, numerotation);

    @BeforeEach
    void preparer() {
        Connexion.en(DIRECTION, null);
        when(categories.exigerSousCategoriePourPerimetre(NIVEAU)).thenReturn(sousCategorie());
        when(numerotation.perimetre(eq(DIRECTION), anyInt())).thenReturn("PER-2026-001");
        when(depot.save(any(Perimetre.class))).thenAnswer(i -> {
            Perimetre p = i.getArgument(0);
            if (p.getId() == null) {
                p.setId(UUID.randomUUID());
            }
            return p;
        });
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    @Test
    @DisplayName("Le périmètre se crée « En préparation », référence attribuée par le système")
    void creer() {
        PerimetreDto dto = service.creer(saisieComplete());

        assertThat(dto.id()).isNotNull();
        assertThat(dto.reference()).isEqualTo("PER-2026-001");
        assertThat(dto.libelle()).isEqualTo("Cartographie opérationnelle 2026");
        assertThat(dto.niveauId()).isEqualTo(NIVEAU);
        assertThat(dto.niveauLibelle()).isEqualTo("Infrastructure");
        assertThat(dto.periode()).isEqualTo("Exercice 2026");
        assertThat(dto.statut().code()).isEqualTo("EN_PREPARATION");
        assertThat(capture().getDirectionId()).isEqualTo(DIRECTION);
        verify(numerotation).perimetre(eq(DIRECTION), anyInt());
    }

    @Test
    @DisplayName("Libellé, niveau et responsable sont obligatoires ; la période est bornée")
    void validations() {
        assertThatThrownBy(() -> service.creer(new PerimetreSaisie("  ", NIVEAU, "user-1", null, null, null, null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("libellé");
        assertThatThrownBy(() -> service.creer(new PerimetreSaisie("Périmètre", null, "user-1", null, null, null, null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("niveau");
        assertThatThrownBy(() -> service.creer(new PerimetreSaisie("Périmètre", NIVEAU, null, null, null, null, null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("responsable");
        assertThatThrownBy(() -> service.creer(new PerimetreSaisie("Périmètre", NIVEAU, "user-1", null, null, null,
                "x".repeat(101))))
                .isInstanceOf(BusinessException.class).hasMessageContaining("période");
        verify(depot, never()).save(any());
    }

    @Test
    @DisplayName("Le responsable : le nom saisi prime, sinon celui de l'annuaire")
    void responsable() {
        when(personnes.nomOuRien("user-1")).thenReturn("Awa SANOU");

        PerimetreDto deLAnnuaire = service.creer(
                new PerimetreSaisie("Périmètre", NIVEAU, "user-1", null, null, null, null));
        assertThat(deLAnnuaire.responsableNom()).isEqualTo("Awa SANOU");

        PerimetreDto saisi = service.creer(
                new PerimetreSaisie("Périmètre", NIVEAU, "user-1", "Nom saisi", null, null, null));
        assertThat(saisi.responsableNom()).isEqualTo("Nom saisi");
    }

    @Test
    @DisplayName("La liste est paginée, bornée à la direction, filtrable par statut")
    void lister() {
        Perimetre p = perimetre(StatutPerimetre.ACTIF);
        when(depot.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(p), PageRequest.of(0, 10), 1));

        Page<PerimetreDto> page = service.lister(StatutPerimetre.ACTIF, null, "cartographie", PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent()).extracting(PerimetreDto::reference).containsExactly("PER-2026-001");
    }

    @Test
    @DisplayName("Le cycle de vie : activer puis clore ; un doublon est refusé")
    void cycle_de_vie() {
        Perimetre enPreparation = perimetre(StatutPerimetre.EN_PREPARATION);
        when(depot.findById(enPreparation.getId())).thenReturn(Optional.of(enPreparation));

        PerimetreDto actif = service.activer(enPreparation.getId());
        assertThat(actif.statut().code()).isEqualTo("ACTIF");
        assertThatThrownBy(() -> service.activer(enPreparation.getId()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("déjà actif");

        PerimetreDto clos = service.clore(enPreparation.getId());
        assertThat(clos.statut().code()).isEqualTo("CLOS");
        assertThatThrownBy(() -> service.clore(enPreparation.getId()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("déjà clos");
    }

    @Test
    @DisplayName("Le périmètre d'une fiche : actif et de la direction, sauf s'il est déjà porté")
    void exiger() {
        Perimetre clos = perimetre(StatutPerimetre.CLOS);
        when(depot.findById(clos.getId())).thenReturn(Optional.of(clos));
        Perimetre actif = perimetre(StatutPerimetre.ACTIF);
        when(depot.findById(actif.getId())).thenReturn(Optional.of(actif));

        assertThat(service.exiger(null, null)).isNull();
        assertThat(service.exiger(actif.getId(), null).getId()).isEqualTo(actif.getId());
        assertThat(service.exiger(clos.getId(), clos.getId()).getId()).isEqualTo(clos.getId());
        assertThatThrownBy(() -> service.exiger(clos.getId(), null))
                .isInstanceOf(BusinessException.class).hasMessageContaining("pas actif");

        UUID inconnu = UUID.randomUUID();
        when(depot.findById(inconnu)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.exiger(inconnu, null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("La fiche se lit par identifiant")
    void lire() {
        Perimetre actif = perimetre(StatutPerimetre.ACTIF);
        when(depot.findById(actif.getId())).thenReturn(Optional.of(actif));

        assertThat(service.lire(actif.getId()).id()).isEqualTo(actif.getId());
    }

    private PerimetreSaisie saisieComplete() {
        return new PerimetreSaisie("Cartographie opérationnelle 2026", NIVEAU,
                "user-1", "Moussa OUÉDRAOGO", "Tous les processus de réalisation", "Projets d'investissement",
                "Exercice 2026");
    }

    private Perimetre capture() {
        org.mockito.ArgumentCaptor<Perimetre> captor = org.mockito.ArgumentCaptor.forClass(Perimetre.class);
        verify(depot).save(captor.capture());
        return captor.getValue();
    }

    private Perimetre perimetre(StatutPerimetre statut) {
        Perimetre p = new Perimetre();
        p.setId(UUID.randomUUID());
        p.setReference("PER-2026-001");
        p.setLibelle("Cartographie opérationnelle 2026");
        p.setNiveau(sousCategorie());
        p.setResponsableId("user-1");
        p.setResponsableNom("Moussa OUÉDRAOGO");
        p.setStatut(statut);
        p.setDirectionId(DIRECTION);
        return p;
    }

    private Categorie sousCategorie() {
        Categorie categorie = new Categorie();
        categorie.setId(NIVEAU);
        categorie.setLibelle("Infrastructure");
        categorie.setType(TypeCategorie.RISQUE);
        categorie.setParentId(UUID.randomUUID());
        categorie.setOrdre(1);
        return categorie;
    }
}
