package com.qualiapproche.contexte.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.contexte.Connexion;
import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.dto.ClimatSaisie;
import com.qualiapproche.contexte.dto.DeclarationClimatDto;
import com.qualiapproche.contexte.entities.AxeExamine;
import com.qualiapproche.contexte.entities.DeclarationClimat;
import com.qualiapproche.contexte.entities.LienClimat;
import com.qualiapproche.contexte.enumeration.AxeClimat;
import com.qualiapproche.contexte.enumeration.CibleClimat;
import com.qualiapproche.contexte.enumeration.ConclusionAxe;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.StatutClimat;
import com.qualiapproche.contexte.numerotation.Numerotation;
import com.qualiapproche.contexte.repository.DeclarationClimatRepository;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClimatServiceTest {

    private static final LocalDate JOUR = LocalDate.of(2027, 3, 1);
    private static final String JUSTIFICATION = "Les agences ont subi trois inondations en deux ans, et les coupures d'électricité "
            + "de la saison chaude interrompent les services numériques.";

    private final DeclarationClimatRepository depot = mock(DeclarationClimatRepository.class);
    private final EnjeuRepository enjeux = mock(EnjeuRepository.class);
    private final PermissionChecker perm = mock(PermissionChecker.class);
    private final Numerotation numerotation = mock(Numerotation.class);
    private final CourrielsDuContexte courriels = mock(CourrielsDuContexte.class);
    private final ClimatService service = new ClimatService(depot, enjeux, new AccesAuxEnjeux(enjeux, perm), mock(Organisme.class),
            mock(LiensAvecLesRisques.class), numerotation, courriels, mock(Journal.class), perm);

    @BeforeEach
    void preparer() {
        Connexion.en(Fiches.DIRECTION, null);
        when(depot.save(any())).thenAnswer(i -> i.getArgument(0));
        when(depot.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    private DeclarationClimat declaration(StatutClimat statut) {
        DeclarationClimat d = new DeclarationClimat();
        d.setId(UUID.randomUUID());
        d.setDirectionId(DirectionCourante.exiger());
        d.setReference("CLIM-2027-01");
        d.setStatut(statut);
        d.setDecision(NiveauPertinence.PERTINENT);
        d.setJustification(JUSTIFICATION);
        d.setConsequences("Agences fermées");
        d.setSurveillance("Relevé trimestriel");
        d.setDateReexamen(LocalDate.now().plusMonths(12));
        for (AxeClimat axe : List.of(AxeClimat.PHY_AIGU, AxeClimat.PHY_CHRO, AxeClimat.TR_REG, AxeClimat.PI)) {
            d.getAxes().add(new AxeExamine(axe, ConclusionAxe.PERTINENT, null));
        }
        d.getLiens().add(new LienClimat(CibleClimat.PROCESSUS, UUID.randomUUID(), "Accueil"));
        when(depot.findById(d.getId())).thenReturn(Optional.of(d));
        return d;
    }

    @Test
    @DisplayName("Rien n'est pertinent par défaut : un brouillon vide reste « Non déterminé » et ne se soumet pas (RG-ENJ-080, 083)")
    void nonDetermine() {
        when(numerotation.climat(any())).thenReturn("CLIM-2027-01");

        DeclarationClimatDto d = service.enregistrer(new ClimatSaisie(null, null, null, null, null, null, null, null, null, null));

        assertThat(d.decisionLibelle()).isEqualTo("Non déterminé");
        assertThat(d.manquants()).hasSize(4);
    }

    @Test
    @DisplayName("Trois axes, une justification courte ou un réexamen au-delà de 24 mois : la déclaration est incomplète")
    void incomplete() {
        DeclarationClimat d = declaration(StatutClimat.BROUILLON);
        d.getAxes().remove(d.getAxes().iterator().next());
        d.setJustification("Trop court");
        d.setDateReexamen(JOUR.plusMonths(24).plusDays(1));

        assertThat(ClimatService.manquants(d, JOUR)).hasSize(3);
        assertThatThrownBy(() -> service.soumettre(d.getId())).hasMessageContaining("incomplète");
    }

    @Test
    @DisplayName("Validée, la déclaration entre en vigueur et archive la précédente")
    void validation() {
        DeclarationClimat precedente = declaration(StatutClimat.ACTIVE);
        DeclarationClimat d = declaration(StatutClimat.SOUMISE);
        when(depot.findFirstByDirectionIdAndStatutIn(any(), eq(Set.of(StatutClimat.ACTIVE)))).thenReturn(Optional.of(precedente));

        service.valider(d.getId());

        assertThat(d.getStatut()).isEqualTo(StatutClimat.ACTIVE);
        assertThat(d.getValideurId()).isEqualTo("utilisateur");
        assertThat(precedente.getStatut()).isEqualTo(StatutClimat.ARCHIVEE);
    }

    @Test
    @DisplayName("Pertinente sans enjeu lié, elle est signalée chaque mois, pas chaque jour (RG-ENJ-082)")
    void sansEnjeu() {
        DeclarationClimat d = declaration(StatutClimat.ACTIVE);
        d.setDateReexamen(JOUR.plusMonths(6));

        service.controler(d.getId(), JOUR);
        service.controler(d.getId(), JOUR.plusDays(1));
        verify(courriels, times(1)).demander(eq("climatSansEnjeu"), any(), any(), any(), any(), any());

        service.controler(d.getId(), JOUR.plusDays(30));
        verify(courriels, times(2)).demander(eq("climatSansEnjeu"), any(), any(), any(), any(), any());
        verify(courriels, never()).demander(eq("climatAReexaminer"), any(), any(), any(), any(), any());
    }
}
