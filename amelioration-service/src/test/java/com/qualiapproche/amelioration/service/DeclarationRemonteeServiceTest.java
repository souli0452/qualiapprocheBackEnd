package com.qualiapproche.amelioration.service;

import com.qualiapproche.amelioration.entities.DeclarationRemontee;
import com.qualiapproche.amelioration.entities.NonConformite;
import com.qualiapproche.amelioration.messagerie.RemonteesDeclarees;
import com.qualiapproche.amelioration.repository.DeclarationRemonteeRepository;
import com.qualiapproche.amelioration.repository.NonConformiteRepository;
import com.qualiapproche.common.dto.DeclarationRemonteeDto;
import com.qualiapproche.common.dto.RemonteesDeClotureDto;
import com.qualiapproche.common.enumeration.DecisionRemontee;
import com.qualiapproche.common.enumeration.NiveauPressenti;
import com.qualiapproche.common.enumeration.StatutRemontee;
import com.qualiapproche.common.enumeration.TypeRemontee;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.messagerie.RemonteeDeclaree;
import com.qualiapproche.common.messagerie.RemonteeTraitee;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeclarationRemonteeServiceTest {
    @Mock private DeclarationRemonteeRepository repository;
    @Mock private NonConformiteRepository nonConformiteRepository;
    @Mock private RemonteesDeclarees publications;
    @Mock private ParametreRemontee parametre;
    @Mock private com.qualiapproche.amelioration.messagerie.MessagesAuMoteur moteur;
    @InjectMocks private DeclarationRemonteeService service;

    private final UUID ncId = UUID.randomUUID();
    private final UUID declarationId = UUID.randomUUID();
    private final UUID directionId = UUID.randomUUID();
    private NonConformite nc;

    @BeforeEach
    void preparer() {
        nc = new NonConformite();
        nc.setId(ncId);
        nc.setNumeroReference("NC-2026-001");
        nc.setDirectionId(directionId);
        lenient().when(parametre.declarationObligatoire()).thenReturn(true);
    }

    @Test
    void enregistrer_unBrouillon_nePublieRien() {
        when(nonConformiteRepository.findById(ncId)).thenReturn(Optional.of(nc));
        when(repository.findByNonConformiteIdOrderByCreatedAtAsc(ncId)).thenReturn(List.of());

        service.enregistrer(ncId, RemonteesDeClotureDto.builder()
                .declarations(List.of(saisie())).aucunRisqueIdentifie(false).build());

        verify(repository).saveAll(any());
        verify(nonConformiteRepository).save(nc);
        verify(publications, never()).publier(any());
        assertThat(nc.getAucunRisqueIdentifie()).isFalse();
    }

    @Test
    void cloture_sansDeclaration_niReponseExplicite_estRefuseeParDefaut() {
        when(repository.findByNonConformiteIdOrderByCreatedAtAsc(ncId)).thenReturn(List.of());

        assertThatThrownBy(() -> service.publierALaCloture(nc))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(e.getMessage()).contains("aucun risque identifié");
                });
        verify(publications, never()).publier(any());
    }

    @Test
    void cloture_sansReponse_estPermiseSiLeParametrageLaRendFacultative() {
        when(parametre.declarationObligatoire()).thenReturn(false);
        when(repository.findByNonConformiteIdOrderByCreatedAtAsc(ncId)).thenReturn(List.of());

        service.publierALaCloture(nc);

        verify(publications, never()).publier(any());
    }

    @Test
    void aucunRisqueIdentifie_estUneReponseComplete_sansMessage() {
        nc.setAucunRisqueIdentifie(true);
        when(repository.findByNonConformiteIdOrderByCreatedAtAsc(ncId)).thenReturn(List.of());

        service.publierALaCloture(nc);

        verify(publications, never()).publier(any());
    }

    @Test
    void cloture_persisteAvantDepotDansLOutbox_etPublieUneFois() {
        DeclarationRemontee declaration = declaration();
        when(repository.findByNonConformiteIdOrderByCreatedAtAsc(ncId)).thenReturn(List.of(declaration));

        service.publierALaCloture(nc);

        InOrder ordre = inOrder(repository, publications);
        ordre.verify(repository).saveAllAndFlush(List.of(declaration));
        ArgumentCaptor<RemonteeDeclaree> message = ArgumentCaptor.forClass(RemonteeDeclaree.class);
        ordre.verify(publications).publier(message.capture());
        assertThat(declaration.getStatut()).isEqualTo(StatutRemontee.A_QUALIFIER);
        assertThat(declaration.getDirectionId()).isEqualTo(directionId);
        assertThat(message.getValue().getDeclarationId()).isEqualTo(declarationId);
        assertThat(message.getValue().getNonConformiteId()).isEqualTo(ncId);
        assertThat(message.getValue().getNumeroNc()).isEqualTo("NC-2026-001");
        assertThat(message.getValue().getDirectionId()).isEqualTo(directionId);
        assertThat(message.getValue().getType()).isEqualTo(TypeRemontee.RISQUE);
        assertThat(message.getValue().getNiveauPressenti()).isEqualTo(NiveauPressenti.ELEVE);
        assertThat(message.getValue().getRisqueExistantProcheReference()).isEqualTo("R-2026-003");
        assertThat(message.getValue().getDeclareeLe()).isNotNull();

        service.publierALaCloture(nc);
        verify(publications).publier(any());
    }

    @Test
    void retour_estVisibleSurLaDeclaration() {
        DeclarationRemontee declaration = declaration();
        declaration.setStatut(StatutRemontee.A_QUALIFIER);
        when(repository.findById(declarationId)).thenReturn(Optional.of(declaration));
        UUID elementId = UUID.randomUUID();

        service.appliquerRetour(RemonteeTraitee.builder()
                .declarationId(declarationId).nonConformiteId(ncId)
                .decision(DecisionRemontee.REQUALIFIEE).elementId(elementId)
                .reference("O-2026-002").typeRetenu(TypeRemontee.OPPORTUNITE)
                .motif("Bénéfice à exploiter").traiteeLe(Instant.parse("2026-12-18T13:00:00Z")).build());

        assertThat(declaration.getStatut()).isEqualTo(StatutRemontee.REQUALIFIEE);
        assertThat(declaration.getDecisionRetour()).isEqualTo(DecisionRemontee.REQUALIFIEE);
        assertThat(declaration.getElementId()).isEqualTo(elementId);
        assertThat(declaration.getReferenceRetour()).isEqualTo("O-2026-002");
        assertThat(declaration.getTypeRetenu()).isEqualTo(TypeRemontee.OPPORTUNITE);
        assertThat(declaration.getMotifRetour()).isEqualTo("Bénéfice à exploiter");
        assertThat(declaration.getTraiteeLe()).isNotNull();
        verify(repository).save(declaration);
    }

    @Test
    void retour_estAnnonceAuDeclarant_copieAuPiloteDeLaStructure() {
        DeclarationRemontee declaration = declaration();
        declaration.setDeclareParId("rq-1");
        nc.setStructureSoumissionId("structure-1");
        when(repository.findById(declarationId)).thenReturn(Optional.of(declaration));
        when(nonConformiteRepository.findById(ncId)).thenReturn(Optional.of(nc));

        service.appliquerRetour(RemonteeTraitee.builder()
                .declarationId(declarationId).nonConformiteId(ncId)
                .decision(DecisionRemontee.REJETE).motif("Déjà couvert").build());

        ArgumentCaptor<com.qualiapproche.common.messagerie.DemandeDeCourriel> demande =
                ArgumentCaptor.forClass(com.qualiapproche.common.messagerie.DemandeDeCourriel.class);
        verify(moteur).demanderCourriel(demande.capture());
        assertThat(demande.getValue().getModele()).isEqualTo("remonteeTraitee");
        assertThat(demande.getValue().getDestinataires()).isEqualTo("@DECLARANT");
        assertThat(demande.getValue().getCopies()).isEqualTo("PILOTE");
        assertThat(demande.getValue().getStructureId()).isEqualTo("structure-1");
        assertThat(demande.getValue().getValeurs()).containsEntry("declarantId", "rq-1")
                .containsEntry("suite", "non retenue").containsEntry("observation", "Déjà couvert");
    }

    @Test
    void retourDeRejet_exigeUnMotif() {
        DeclarationRemontee declaration = declaration();
        when(repository.findById(declarationId)).thenReturn(Optional.of(declaration));

        assertThatThrownBy(() -> service.appliquerRetour(RemonteeTraitee.builder()
                .declarationId(declarationId).nonConformiteId(ncId)
                .decision(DecisionRemontee.REJETE).build()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("motif");
        verify(repository, never()).save(any());
    }

    private DeclarationRemontee declaration() {
        return DeclarationRemontee.builder()
                .id(declarationId).nonConformiteId(ncId).type(TypeRemontee.RISQUE)
                .intitule("Rupture").evenementRedouteOuBenefice("Stock épuisé")
                .cause("Fournisseur unique").consequenceOuGain("Arrêt de production")
                .niveauPressenti(NiveauPressenti.ELEVE)
                .risqueExistantProcheId(UUID.randomUUID()).risqueExistantProcheReference("R-2026-003")
                .statut(StatutRemontee.BROUILLON).build();
    }

    private DeclarationRemonteeDto saisie() {
        return DeclarationRemonteeDto.builder().type(TypeRemontee.OPPORTUNITE)
                .intitule("Réemploi").evenementRedouteOuBenefice("Réduction des achats")
                .cause("Invendus réutilisables").consequenceOuGain("Économies")
                .niveauPressenti(NiveauPressenti.MODERE).build();
    }
}
