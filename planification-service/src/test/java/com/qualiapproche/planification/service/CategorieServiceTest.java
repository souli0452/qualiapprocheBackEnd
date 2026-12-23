package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.Connexion;
import com.qualiapproche.planification.dto.CategorieDto;
import com.qualiapproche.planification.dto.CategorieSaisie;
import com.qualiapproche.planification.entities.Categorie;
import com.qualiapproche.planification.enumeration.TypeCategorie;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import com.qualiapproche.planification.repository.CategorieRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les catégories paramétrables : liste livrée, deux niveaux, types cohérents, retrait plutôt que suppression. */
class CategorieServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();

    private final List<Categorie> base = new ArrayList<>();
    private final CategorieRepository depot = mock(CategorieRepository.class);
    private final CategoriesUtilisees registre = mock(CategoriesUtilisees.class);
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
    private final Journal journal = mock(Journal.class);
    private final CategorieService service = new CategorieService(depot, List.of(registre), transactions, journal);

    @BeforeEach
    void preparer() {
        Connexion.en(DIRECTION, UUID.randomUUID());
        when(transactions.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        when(depot.existsByDirectionId(DIRECTION)).thenAnswer(i -> !base.isEmpty());
        when(depot.findAllByDirectionIdOrderByOrdreAscLibelleAsc(DIRECTION)).thenAnswer(i -> List.copyOf(base));
        when(depot.findById(any())).thenAnswer(i -> base.stream().filter(c -> c.getId().equals(i.getArgument(0))).findFirst());
        when(depot.findAllByParentId(any())).thenAnswer(i -> base.stream()
                .filter(c -> i.getArgument(0).equals(c.getParentId())).toList());
        when(depot.save(any(Categorie.class))).thenAnswer(i -> {
            Categorie c = i.getArgument(0);
            if (c.getId() == null) {
                c.setId(UUID.randomUUID());
                base.add(c);
            }
            return c;
        });
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    private Categorie livree(String libelle) {
        service.lister(null, false);
        return base.stream().filter(c -> c.getLibelle().equals(libelle)).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("La première lecture livre la liste par défaut ; le filtre par type écarte ce qui ne classe pas les risques")
    void liste_livree() {
        List<CategorieDto> toutes = service.lister(null, false);
        assertThat(toutes).hasSize(CategorieService.LIVREES.size());
        assertThat(toutes.get(0).libelle()).isEqualTo("Stratégique");
        assertThat(service.lister(TypeElementRO.RISQUE, true)).extracting(CategorieDto::libelle)
                .contains("Conformité réglementaire").doesNotContain("Partenariats et marchés");
    }

    @Test
    @DisplayName("Une sous-catégorie se range sous sa catégorie, avec son chemin ; pas de troisième niveau ni de doublon")
    void sous_categories() {
        Categorie fournisseurs = livree("Fournisseurs et sous-traitance");
        CategorieDto achats = service.creer(new CategorieSaisie("Approvisionnement", null, TypeCategorie.RISQUE,
                fournisseurs.getId(), null, null));
        assertThat(achats.chemin()).isEqualTo("Fournisseurs et sous-traitance › Approvisionnement");
        assertThat(achats.niveau()).isEqualTo(2);

        assertThatThrownBy(() -> service.creer(new CategorieSaisie("Matières premières", null, TypeCategorie.RISQUE,
                achats.id(), null, null))).isInstanceOf(BusinessException.class).hasMessageContaining("Deux niveaux");
        assertThatThrownBy(() -> service.creer(new CategorieSaisie(" approvisionnement ", null, TypeCategorie.RISQUE,
                fournisseurs.getId(), null, null))).isInstanceOf(BusinessException.class).hasMessageContaining("existe déjà");
        Categorie conformite = livree("Conformité réglementaire");
        assertThatThrownBy(() -> service.creer(new CategorieSaisie("Subventions", null, TypeCategorie.OPPORTUNITE,
                conformite.getId(), null, null))).isInstanceOf(BusinessException.class).hasMessageContaining("classe les risques");
        assertThat(service.etSesSousCategories(fournisseurs.getId())).containsExactlyInAnyOrder(fournisseurs.getId(), achats.id());
    }

    @Test
    @DisplayName("Une catégorie utilisée ne se supprime pas ; retirée, ses sous-catégories le sont aussi")
    void retrait_plutot_que_suppression() {
        Categorie fournisseurs = livree("Fournisseurs et sous-traitance");
        CategorieDto achats = service.creer(new CategorieSaisie("Approvisionnement", null, TypeCategorie.LES_DEUX,
                fournisseurs.getId(), null, null));
        when(registre.utilisations(achats.id())).thenReturn(3L);

        assertThatThrownBy(() -> service.supprimer(achats.id())).isInstanceOf(BusinessException.class)
                .hasMessageContaining("3 fiche(s)")
                .extracting(e -> ((BusinessException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThatThrownBy(() -> service.supprimer(fournisseurs.getId())).isInstanceOf(BusinessException.class)
                .hasMessageContaining("sous-catégories");
        verify(depot, never()).delete(any());

        service.modifier(fournisseurs.getId(), new CategorieSaisie("Fournisseurs et sous-traitance", null,
                TypeCategorie.LES_DEUX, null, null, false));
        assertThat(fournisseurs.isActive()).isFalse();
        assertThat(base.stream().filter(c -> c.getId().equals(achats.id())).findFirst().orElseThrow().isActive()).isFalse();
    }

    @Test
    @DisplayName("Renommer recopie le chemin sur les fiches, sous-catégories comprises, et passe au journal")
    void renommer() {
        Categorie fournisseurs = livree("Fournisseurs et sous-traitance");
        CategorieDto achats = service.creer(new CategorieSaisie("Approvisionnement", null, TypeCategorie.LES_DEUX,
                fournisseurs.getId(), null, null));

        service.modifier(fournisseurs.getId(), new CategorieSaisie("Fournisseurs", null, TypeCategorie.LES_DEUX, null, null, null));

        verify(registre).renommer(fournisseurs.getId(), "Fournisseurs");
        verify(registre).renommer(achats.id(), "Fournisseurs › Approvisionnement");
        verify(journal).modifications(any(), anyMap(), anyMap());
    }

    @Test
    @DisplayName("Une fiche ne prend qu'une catégorie active de son type ; une catégorie retirée reste sur la fiche qui l'avait")
    void choix_pour_une_fiche() {
        Categorie conformite = livree("Conformité réglementaire");
        Categorie partenariats = livree("Partenariats et marchés");
        assertThat(service.exigerPour(conformite.getId(), TypeElementRO.RISQUE, null)).isEqualTo("Conformité réglementaire");
        assertThatThrownBy(() -> service.exigerPour(partenariats.getId(), TypeElementRO.RISQUE, null))
                .isInstanceOf(BusinessException.class).hasMessageContaining("ne classe pas les risques");

        conformite.setActive(false);
        assertThatThrownBy(() -> service.exigerPour(conformite.getId(), TypeElementRO.RISQUE, null))
                .isInstanceOf(BusinessException.class).hasMessageContaining("retirée");
        assertThat(service.exigerPour(conformite.getId(), TypeElementRO.RISQUE, conformite.getId()))
                .isEqualTo("Conformité réglementaire");

        Categorie autre = Categorie.builder().libelle("Ailleurs").type(TypeCategorie.LES_DEUX).build();
        autre.setId(UUID.randomUUID());
        autre.setDirectionId(UUID.randomUUID());
        when(depot.findById(autre.getId())).thenReturn(Optional.of(autre));
        assertThatThrownBy(() -> service.exigerPour(autre.getId(), TypeElementRO.RISQUE, null))
                .isInstanceOf(BusinessException.class).hasMessageContaining("n'existe pas");
        assertThat(service.exigerPour(null, TypeElementRO.RISQUE, null)).isNull();
        verify(journal, never()).action(any(), any(), eq("categorie"), any(), any());
    }
}
