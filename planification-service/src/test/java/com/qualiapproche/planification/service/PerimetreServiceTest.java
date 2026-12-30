package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.Connexion;
import com.qualiapproche.planification.dto.PerimetreDto;
import com.qualiapproche.planification.dto.PerimetreSaisie;
import com.qualiapproche.planification.entities.Categorie;
import com.qualiapproche.planification.entities.Perimetre;
import com.qualiapproche.planification.enumeration.TypeCategorie;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les périmètres d'analyse : validation de la saisie, rattachement du risque, retrait. */
class PerimetreServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID NIVEAU = UUID.randomUUID();

    private final PerimetreRepository depot = mock(PerimetreRepository.class);
    private final CategorieService categories = mock(CategorieService.class);
    private final PersonnesDeLaDirection personnes = mock(PersonnesDeLaDirection.class);
    private final PerimetreService service = new PerimetreService(depot, categories, personnes);

    @BeforeEach
    void preparer() {
        Connexion.en(DIRECTION, null);
        when(categories.exigerSousCategoriePourPerimetre(NIVEAU)).thenReturn(sousCategorie());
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
    @DisplayName("Le périmètre se crée actif, rattaché à la direction, son niveau validé")
    void creer() {
        PerimetreDto dto = service.creer(new PerimetreSaisie("Cartographie opérationnelle 2026", NIVEAU,
                "user-1", "Moussa OUÉDRAOGO", "Tous les processus de réalisation", "Projets d'investissement",
                "Exercice 2026"));

        assertThat(dto.id()).isNotNull();
        assertThat(dto.libelle()).isEqualTo("Cartographie opérationnelle 2026");
        assertThat(dto.niveauId()).isEqualTo(NIVEAU);
        assertThat(dto.niveauLibelle()).isEqualTo("Infrastructure");
        assertThat(dto.periode()).isEqualTo("Exercice 2026");
        assertThat(dto.actif()).isTrue();
        assertThat(capture().getDirectionId()).isEqualTo(DIRECTION);
    }

    @Test
    @DisplayName("Le libellé et le niveau sont obligatoires ; la période est bornée")
    void validations() {
        assertThatThrownBy(() -> service.creer(new PerimetreSaisie("  ", NIVEAU, null, null, null, null, null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("libellé");
        assertThatThrownBy(() -> service.creer(new PerimetreSaisie("Périmètre", null, null, null, null, null, null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("niveau");
        assertThatThrownBy(() -> service.creer(new PerimetreSaisie("Périmètre", NIVEAU, null, null, null, null,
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
    @DisplayName("La liste est paginée et bornée à la direction")
    void lister() {
        Perimetre p = perimetre("Cartographie opérationnelle 2026", true);
        when(depot.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(p), PageRequest.of(0, 10), 1));

        Page<PerimetreDto> page = service.lister(true, null, "cartographie", PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent()).extracting(PerimetreDto::libelle)
                .containsExactly("Cartographie opérationnelle 2026");
    }

    @Test
    @DisplayName("Le périmètre d'une fiche : de la direction et actif, sauf s'il est déjà porté")
    void exiger() {
        Perimetre retire = perimetre("Périmètre retiré", false);
        when(depot.findById(retire.getId())).thenReturn(Optional.of(retire));
        Perimetre actif = perimetre("Périmètre actif", true);
        when(depot.findById(actif.getId())).thenReturn(Optional.of(actif));

        assertThat(service.exiger(null, null)).isNull();
        assertThat(service.exiger(actif.getId(), null).getId()).isEqualTo(actif.getId());
        assertThat(service.exiger(retire.getId(), retire.getId()).getId()).isEqualTo(retire.getId());
        assertThatThrownBy(() -> service.exiger(retire.getId(), null))
                .isInstanceOf(BusinessException.class).hasMessageContaining("retiré");

        UUID inconnu = UUID.randomUUID();
        when(depot.findById(inconnu)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.exiger(inconnu, null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("Retirer puis remettre un périmètre ne le supprime pas")
    void changer_actif() {
        Perimetre p = perimetre("Périmètre", true);
        when(depot.findById(p.getId())).thenReturn(Optional.of(p));

        assertThat(service.changerActif(p.getId(), false).actif()).isFalse();
        assertThat(service.changerActif(p.getId(), true).actif()).isTrue();
    }

    private Perimetre capture() {
        org.mockito.ArgumentCaptor<Perimetre> captor = org.mockito.ArgumentCaptor.forClass(Perimetre.class);
        verify(depot).save(captor.capture());
        return captor.getValue();
    }

    private Perimetre perimetre(String libelle, boolean actif) {
        Perimetre p = new Perimetre();
        p.setId(UUID.randomUUID());
        p.setLibelle(libelle);
        p.setNiveau(sousCategorie());
        p.setActif(actif);
        p.setDirectionId(DIRECTION);
        return p;
    }

    private Categorie sousCategorie() {
        Categorie categorie = new Categorie();
        categorie.setId(NIVEAU);
        categorie.setLibelle("Infrastructure");
        categorie.setType(TypeCategorie.RISQUE);
        categorie.setOrdre(1);
        return categorie;
    }
}
