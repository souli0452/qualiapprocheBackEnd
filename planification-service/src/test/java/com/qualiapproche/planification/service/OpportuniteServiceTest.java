package com.qualiapproche.planification.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.planification.Connexion;
import com.qualiapproche.planification.dto.OpportuniteResumeDto;
import com.qualiapproche.planification.entities.Opportunite;
import com.qualiapproche.planification.enumeration.StatutOpportunite;
import com.qualiapproche.planification.numerotation.NumerotationDesOpportunites;
import com.qualiapproche.planification.repository.CotationOpportuniteRepository;
import com.qualiapproche.planification.repository.JournalPilotageRepository;
import com.qualiapproche.planification.repository.MesureBeneficeRepository;
import com.qualiapproche.planification.repository.OpportuniteRepository;
import com.qualiapproche.planification.repository.RisqueRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Le registre paginé des opportunités : bornes et tri en base, page projetée en DTO. */
class OpportuniteServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID PROCESSUS = UUID.randomUUID();

    private final OpportuniteRepository depot = mock(OpportuniteRepository.class);
    private final OpportuniteService service = new OpportuniteService(depot,
            mock(CotationOpportuniteRepository.class), mock(MesureBeneficeRepository.class),
            mock(ProcessusService.class), mock(NumerotationDesOpportunites.class),
            mock(RisqueRepository.class), mock(Journal.class), mock(JournalPilotageRepository.class),
            mock(PermissionChecker.class), mock(CircuitDesOpportunites.class), mock(CategorieService.class),
            mock(EngagementDesActions.class), mock(AnnonceAuxEnjeux.class));

    @BeforeEach
    void preparer() {
        Connexion.en(DIRECTION, PROCESSUS);
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    @Test
    @DisplayName("Le registre se borne et se trie en base, puis projette la page en DTO")
    void registre_pagine() {
        Opportunite identifiee = new Opportunite();
        identifiee.setReference("O-2026-002");
        identifiee.setIntitule("Nouveau marché");
        identifiee.setProcessusId(PROCESSUS);
        identifiee.setStatut(StatutOpportunite.IDENTIFIEE);
        identifiee.setDirectionId(DIRECTION);
        when(depot.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(identifiee), PageRequest.of(0, 10), 15));

        Page<OpportuniteResumeDto> page = service.registre(null, null, PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(15);
        assertThat(page.getContent()).extracting(OpportuniteResumeDto::reference).containsExactly("O-2026-002");
        assertThat(page.getContent()).extracting(OpportuniteResumeDto::statut)
                .allSatisfy(s -> assertThat(s.code()).isEqualTo("IDENTIFIEE"));
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(depot).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getSort().getOrderFor("reference").getDirection())
                .isEqualTo(Sort.Direction.DESC);
    }

    @Test
    @DisplayName("Le tri se limite aux colonnes de la fiche ; toute autre demande se replie sur la référence")
    void tri_verrouille() {
        when(depot.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

        service.registre(null, null, PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "risquesIds")));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(depot).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getSort().getOrderFor("reference").getDirection())
                .isEqualTo(Sort.Direction.DESC);

        service.registre(null, null, PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "intitule")));

        verify(depot, org.mockito.Mockito.times(2)).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getSort().getOrderFor("intitule").getDirection())
                .isEqualTo(Sort.Direction.ASC);
    }
}
