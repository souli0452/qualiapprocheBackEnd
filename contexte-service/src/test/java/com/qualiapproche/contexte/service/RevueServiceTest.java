package com.qualiapproche.contexte.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.Connexion;
import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.dto.OuvertureRevueSaisie;
import com.qualiapproche.contexte.dto.ReportRevueSaisie;
import com.qualiapproche.contexte.dto.RevueSaisie;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.Revue;
import com.qualiapproche.contexte.enumeration.DecisionDeRevue;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.TypeRevue;
import com.qualiapproche.contexte.numerotation.Numerotation;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.repository.RevueRepository;
import com.qualiapproche.contexte.utils.PermissionsEnjeux;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RevueServiceTest {

    private final RevueRepository depot = mock(RevueRepository.class);
    private final EnjeuRepository enjeux = mock(EnjeuRepository.class);
    private final EnjeuService registre = mock(EnjeuService.class);
    private final PermissionChecker perm = mock(PermissionChecker.class);
    private final CircuitDesEnjeux circuit = mock(CircuitDesEnjeux.class);
    private final Numerotation numerotation = mock(Numerotation.class);
    private final RevueService service = new RevueService(depot, enjeux, registre, new AccesAuxEnjeux(enjeux, perm), circuit,
            numerotation, mock(Journal.class), perm);
    private final Enjeu enjeu = Fiches.evalue(Priorite.HAUTE);

    @BeforeEach
    void preparer() {
        Connexion.en(Fiches.DIRECTION, null);
        enjeu.setStatut(StatutEnjeu.PERTINENT);
        enjeu.setDateDerniereRevue(LocalDate.now().minusMonths(12));
        enjeu.setDateProchaineRevue(LocalDate.now());
        enjeu.setFaits("ENJEU_FICHE_COMPLETE");
        enjeu.setResponsableId("utilisateur");
        when(enjeux.findByIdAndDirectionId(eq(enjeu.getId()), any())).thenReturn(Optional.of(enjeu));
        when(enjeux.verrouiller(enjeu.getId())).thenReturn(Optional.of(enjeu));
        when(enjeux.save(any())).thenAnswer(i -> i.getArgument(0));
        when(depot.saveAndFlush(any())).thenAnswer(i -> i.getArgument(0));
        when(depot.save(any())).thenAnswer(i -> i.getArgument(0));
        when(numerotation.revue(any())).thenReturn("REV-ENJ-2026-001");
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    @Test
    @DisplayName("À l'échéance, la revue s'ouvre une fois : l'enjeu passe à réexaminer et reste en retard (RG-ENJ-052)")
    void echeance() {
        assertThat(service.ouvrirSiEchue(enjeu.getId(), LocalDate.now())).isTrue();

        assertThat(enjeu.getStatut()).isEqualTo(StatutEnjeu.A_REEXAMINER);
        assertThat(enjeu.getDateProchaineRevue()).isEqualTo(LocalDate.now());
        assertThat(enjeu.getFaits()).isNull();
        verify(circuit).ouvrirLaRevue(enjeu);
        ArgumentCaptor<Revue> revue = ArgumentCaptor.forClass(Revue.class);
        verify(depot).saveAndFlush(revue.capture());
        assertThat(revue.getValue().getPrioriteAvant()).isEqualTo(Priorite.HAUTE);

        assertThat(service.ouvrirSiEchue(enjeu.getId(), LocalDate.now())).isFalse();
    }

    @Test
    @DisplayName("Une revue événementielle exige un motif et la permission de surveiller")
    void evenementielle() {
        assertThatThrownBy(() -> service.ouvrir(enjeu.getId(), new OuvertureRevueSaisie(null, "Nouvelle loi")))
                .hasMessageContaining("surveillance");
        when(perm.detient(PermissionsEnjeux.SUIVI)).thenReturn(true);
        assertThatThrownBy(() -> service.ouvrir(enjeu.getId(), new OuvertureRevueSaisie(null, " "))).hasMessageContaining("motif");
        assertThat(enjeu.getStatut()).isEqualTo(StatutEnjeu.PERTINENT);

        service.ouvrir(enjeu.getId(), new OuvertureRevueSaisie(null, "Nouvelle loi"));

        verify(circuit).annoncerLaRevue(enjeu.getId(), TypeRevue.EVENEMENTIELLE, "Nouvelle loi");
    }

    @Test
    @DisplayName("Une échéance ne se reporte qu'une fois par cycle, et de la fréquence de l'enjeu au plus (RG-ENJ-051)")
    void report() {
        LocalDate echeance = enjeu.getDateProchaineRevue();
        assertThatThrownBy(() -> service.reporter(enjeu.getId(), new ReportRevueSaisie(echeance.plusMonths(1), "Congés")))
                .hasMessageContaining("gestion");
        when(perm.detient(PermissionsEnjeux.GESTION)).thenReturn(true);
        assertThatThrownBy(() -> service.reporter(enjeu.getId(), new ReportRevueSaisie(echeance.plusMonths(12).plusDays(1), "Congés")))
                .hasMessageContaining("jusqu'au");

        service.reporter(enjeu.getId(), new ReportRevueSaisie(echeance.plusMonths(12), "Congés"));

        assertThat(enjeu.getDateProchaineRevue()).isEqualTo(echeance.plusMonths(12));
        assertThatThrownBy(() -> service.reporter(enjeu.getId(), new ReportRevueSaisie(echeance.plusMonths(13), "Encore")))
                .hasMessageContaining("déjà été reportée");
    }

    @Test
    @DisplayName("Un enjeu archivé revient par une revue ; un rejeté ne revient pas (RG-ENJ-092)")
    void reactivation() {
        when(perm.detient(PermissionsEnjeux.GESTION)).thenReturn(true);
        enjeu.setArchive(true);

        service.reactiver(enjeu.getId(), "Le sujet redevient d'actualité");

        assertThat(enjeu.isArchive()).isFalse();
        assertThat(enjeu.getStatut()).isEqualTo(StatutEnjeu.A_REEXAMINER);

        enjeu.setArchive(true);
        enjeu.setStatut(StatutEnjeu.REJETE);
        assertThatThrownBy(() -> service.reactiver(enjeu.getId(), "Motif")).hasMessageContaining("rejeté");
    }

    @Test
    @DisplayName("Soumise, la revue ne s'instruit plus")
    void soumise() {
        enjeu.setStatut(StatutEnjeu.A_REEXAMINER);
        when(depot.findByEnjeuIdAndDateClotureIsNull(enjeu.getId())).thenReturn(Optional.of(new Revue()));
        service.instruire(enjeu.getId(), new RevueSaisie("Stable", DecisionDeRevue.MAINTENIR, null));
        enjeu.setRevueSoumise(true);

        assertThatThrownBy(() -> service.instruire(enjeu.getId(), new RevueSaisie("Autre", DecisionDeRevue.ARCHIVER, "x")))
                .hasMessageContaining("soumise");
    }

    @Test
    @DisplayName("Close sur un archivage, la revue archive l'enjeu avec son motif")
    void cloture() {
        Revue revue = new Revue();
        revue.setEvolution("Le marché a disparu");
        revue.setDecision(DecisionDeRevue.ARCHIVER);
        revue.setMotifDecision("Activité cédée");

        service.clore(enjeu, revue);

        assertThat(enjeu.isArchive()).isTrue();
        assertThat(enjeu.getMotifArchivage()).isEqualTo("Activité cédée");
        assertThat(enjeu.getEvolutionConstatee()).isEqualTo("Le marché a disparu");
        assertThat(revue.getDateCloture()).isEqualTo(LocalDate.now());
    }
}
