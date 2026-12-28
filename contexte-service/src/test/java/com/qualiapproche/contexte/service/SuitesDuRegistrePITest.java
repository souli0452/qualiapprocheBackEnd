package com.qualiapproche.contexte.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.Connexion;
import com.qualiapproche.contexte.dto.ArbitrageSaisie;
import com.qualiapproche.contexte.dto.ConclusionRevueSaisie;
import com.qualiapproche.contexte.dto.CriterePertinenceSaisie;
import com.qualiapproche.contexte.dto.ExigenceStatutSaisie;
import com.qualiapproche.contexte.dto.SyntheseRDPIDto;
import com.qualiapproche.contexte.dto.SyntheseRDPISaisie;
import com.qualiapproche.contexte.entities.ConflitPI;
import com.qualiapproche.contexte.entities.CriterePertinence;
import com.qualiapproche.contexte.entities.ExigencePI;
import com.qualiapproche.contexte.entities.PartieInteressee;
import com.qualiapproche.contexte.entities.RevuePI;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.DecisionRevue;
import com.qualiapproche.contexte.enumeration.Pertinence;
import com.qualiapproche.contexte.enumeration.StatutExigence;
import com.qualiapproche.contexte.enumeration.StatutPI;
import com.qualiapproche.contexte.enumeration.StatutPriseEnCompte;
import com.qualiapproche.contexte.numerotation.Numerotation;
import com.qualiapproche.contexte.repository.CampagneRevueRepository;
import com.qualiapproche.contexte.repository.ConfigurationPIPRepository;
import com.qualiapproche.contexte.repository.ConflitPIRepository;
import com.qualiapproche.contexte.repository.CriterePertinenceRepository;
import com.qualiapproche.contexte.repository.ExigencePIRepository;
import com.qualiapproche.contexte.repository.PartieInteresseeRepository;
import com.qualiapproche.contexte.repository.PriseEnCompteRepository;
import com.qualiapproche.contexte.repository.ReleveEcouteRepository;
import com.qualiapproche.contexte.repository.RevuePIRepository;
import com.qualiapproche.contexte.repository.SyntheseRDPIRepository;
import com.qualiapproche.contexte.utils.PermissionsPartiesInteressees;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Ce qui suit la qualification d'une partie intéressée : revues, conflits, exigences, paramétrage, synthèse. */
class SuitesDuRegistrePITest {

    private static final UUID DIRECTION = UUID.randomUUID();

    private final PartieInteresseeRepository fiches = mock(PartieInteresseeRepository.class);
    private final ConfigurationPIPService configuration = mock(ConfigurationPIPService.class);
    private final Journal journal = mock(Journal.class);
    private final PermissionChecker perm = mock(PermissionChecker.class);
    private final AccesAuxPartiesInteressees acces = new AccesAuxPartiesInteressees(fiches, perm);
    private final ApplicationEventPublisher evenements = mock(ApplicationEventPublisher.class);

    @BeforeEach
    void connecter() {
        Connexion.en(DIRECTION, null);
        when(fiches.save(any())).thenAnswer(i -> i.getArgument(0));
        when(configuration.reglages(DIRECTION)).thenReturn(new ConfigurationPIPService.Reglages(60, 40, 6, 12, 24));
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    // --- Revues

    @Test
    @DisplayName("Clôturer une revue reporte sur la fiche le score, la pertinence, le statut et l'échéance")
    void revueReportee() {
        PartieInteressee pi = fiche(StatutPI.PERTINENTE);

        revues(pi).cloturer(REVUE, new ConclusionRevueSaisie("Influence en baisse", DecisionRevue.REVISER, null,
                new BigDecimal("30"), Pertinence.NON_PERTINENTE));

        assertThat(pi.getScore()).isEqualByComparingTo("30");
        assertThat(pi.getStatut()).isEqualTo(StatutPI.NON_PERTINENTE);
        assertThat(pi.getDateProchainerRevue()).isEqualTo(LocalDate.now().plusMonths(24));
        verify(journal).modifications(any(), any(), any());
    }

    @Test
    @DisplayName("Une revue ne valide pas à la place du circuit une fiche qui attend sa qualification")
    void revuePendantLaQualification() {
        PartieInteressee pi = fiche(StatutPI.A_VALIDER);

        revues(pi).cloturer(REVUE, new ConclusionRevueSaisie("Vu", DecisionRevue.MAINTENIR, null, null, Pertinence.PERTINENTE));

        assertThat(pi.getStatut()).isEqualTo(StatutPI.A_VALIDER);
    }

    @Test
    @DisplayName("Décider l'archivage archive la fiche, la conclusion tenant lieu de motif")
    void revueQuiArchive() {
        PartieInteressee pi = fiche(StatutPI.PERTINENTE);

        revues(pi).cloturer(REVUE, new ConclusionRevueSaisie("x".repeat(600), DecisionRevue.ARCHIVER, null, null, null));

        assertThat(pi.isArchive()).isTrue();
        assertThat(pi.getMotifArchivage()).hasSize(500);
        verify(journal).action(any(), eq(ActionJournal.ARCHIVAGE), any(), any(), any());
    }

    // --- Conflits

    @Test
    @DisplayName("Un conflit qui attend la direction ne se clôture qu'arbitré, et une seule fois")
    void conflitArbitre() {
        ConflitPIRepository depot = mock(ConflitPIRepository.class);
        ConflitPI conflit = new ConflitPI();
        conflit.setId(UUID.randomUUID());
        conflit.setDirectionId(DIRECTION);
        conflit.setPartieInteresseeId(fiche(StatutPI.PERTINENTE).getId());
        conflit.setArbitrageDirectionRequis(true);
        when(depot.findById(conflit.getId())).thenReturn(Optional.of(conflit));
        when(depot.save(any())).thenAnswer(i -> i.getArgument(0));
        ConflitPIService service = new ConflitPIService(depot, acces, mock(Numerotation.class), journal);

        assertThatThrownBy(() -> service.cloturer(conflit.getId())).hasMessageContaining("arbitrage");
        service.arbitrer(conflit.getId(), new ArbitrageSaisie("Maintien du contrat"));
        assertThat(service.cloturer(conflit.getId()).cloture()).isTrue();
        assertThatThrownBy(() -> service.cloturer(conflit.getId())).hasMessageContaining("déjà clôturé");
        assertThatThrownBy(() -> service.arbitrer(conflit.getId(), new ArbitrageSaisie("Autre"))).hasMessageContaining("déjà clôturé");
    }

    // --- Exigences

    @Test
    @DisplayName("Écarter une exigence légale revient à la direction, motif à l'appui ; la retenir, à qui valide")
    void exigenceLegale() {
        ExigencePI exigence = exigence(StatutExigence.A_ANALYSER, true);
        ExigencePIService service = exigences(exigence);
        when(perm.detient(PermissionsPartiesInteressees.VALIDATION)).thenReturn(true);

        assertThatThrownBy(() -> service.changerStatut(exigence.getId(), new ExigenceStatutSaisie(StatutExigence.NON_TRAITEE, "Coût")))
                .hasMessageContaining("direction");
        when(perm.detient(PermissionsPartiesInteressees.ARBITRAGE)).thenReturn(true);
        assertThatThrownBy(() -> service.changerStatut(exigence.getId(), new ExigenceStatutSaisie(StatutExigence.NON_TRAITEE, null)))
                .hasMessageContaining("motivé");
        service.changerStatut(exigence.getId(), new ExigenceStatutSaisie(StatutExigence.NON_TRAITEE, "Coût"));
        assertThat(exigence.getMotifNonTraitement()).isEqualTo("Coût");
        service.changerStatut(exigence.getId(), new ExigenceStatutSaisie(StatutExigence.RETENUE, null));
        assertThat(exigence.getMotifNonTraitement()).isNull();
    }

    @Test
    @DisplayName("Une exigence obsolète est close, et une non pertinente repasse par l'analyse avant d'être retenue")
    void suitesDUneExigence() {
        when(perm.detient(PermissionsPartiesInteressees.VALIDATION)).thenReturn(true);
        ExigencePI obsolete = exigence(StatutExigence.OBSOLETE, false);

        assertThatThrownBy(() -> exigences(obsolete).changerStatut(obsolete.getId(),
                new ExigenceStatutSaisie(StatutExigence.RETENUE, null))).hasMessageContaining("ne peut pas devenir");
        assertThat(StatutExigence.NON_PERTINENTE.peutDevenir(StatutExigence.RETENUE)).isFalse();
        assertThat(StatutExigence.NON_PERTINENTE.peutDevenir(StatutExigence.A_ANALYSER)).isTrue();
        assertThat(StatutExigence.values()).noneMatch(s -> s.peutDevenir(s));
    }

    // --- Paramétrage

    @Test
    @DisplayName("Les poids des critères actifs ne dépassent jamais 100 ; un critère inactif ne compte pas")
    void poidsDesCriteres() {
        CriterePertinenceRepository criteres = mock(CriterePertinenceRepository.class);
        CriterePertinence existant = new CriterePertinence();
        existant.setCode("C1");
        existant.setPoids(70);
        when(criteres.findByDirectionIdAndActifTrueOrderByOrdre(DIRECTION)).thenReturn(List.of(existant));
        when(criteres.save(any())).thenAnswer(i -> i.getArgument(0));
        ConfigurationPIPService service = new ConfigurationPIPService(mock(ConfigurationPIPRepository.class), criteres,
                mock(CritereParDefaut.class), mock(Organisme.class), journal);

        assertThatThrownBy(() -> service.enregistrerCritere(critere("C2", 31, true))).hasMessageContaining("30");
        assertThat(service.enregistrerCritere(critere("C2", 30, true)).poids()).isEqualTo(30);
        assertThat(service.enregistrerCritere(critere("C2", 90, false)).poids()).isEqualTo(90);
        assertThat(service.enregistrerCritere(critere("C1", 100, true)).poids()).isEqualTo(100);
    }

    // --- Synthèse

    @Test
    @DisplayName("La synthèse relève ses totaux dans le registre, sur la période écoulée depuis la précédente")
    void syntheseRelevee() {
        SyntheseRDPIRepository depot = mock(SyntheseRDPIRepository.class);
        ExigencePIRepository exigences = mock(ExigencePIRepository.class);
        PriseEnCompteRepository prises = mock(PriseEnCompteRepository.class);
        ReleveEcouteRepository releves = mock(ReleveEcouteRepository.class);
        LocalDate jour = LocalDate.of(2026, 12, 15);
        when(depot.save(any())).thenAnswer(i -> i.getArgument(0));
        when(fiches.countByDirectionIdAndArchiveFalse(DIRECTION)).thenReturn(7L);
        when(fiches.countByDirectionIdAndStatutAndArchiveFalse(DIRECTION, StatutPI.PERTINENTE)).thenReturn(4L);
        when(exigences.compterParStatut(DIRECTION, StatutExigence.RETENUE)).thenReturn(5L);
        when(prises.compterParStatut(DIRECTION, StatutPriseEnCompte.REALISEE)).thenReturn(2L);
        when(releves.countByDirectionIdAndDateReleveBetween(DIRECTION, LocalDate.of(2026, 1, 1), jour)).thenReturn(3L);

        SyntheseRDPIDto synthese = new SyntheseRDPIService(depot, fiches, exigences, prises, releves,
                mock(Organisme.class), journal)
                .creer(new SyntheseRDPISaisie(2026, 1, jour, null, null, null, null, null, null));

        assertThat(synthese.totalPartiesActives()).isEqualTo(7);
        assertThat(synthese.totalPertinentes()).isEqualTo(4);
        assertThat(synthese.totalExigencesRetenues()).isEqualTo(5);
        assertThat(synthese.totalExigencesTraitees()).isEqualTo(2);
        assertThat(synthese.relevesPeriode()).isEqualTo(3);
    }

    private static final UUID REVUE = UUID.randomUUID();

    private RevuePIService revues(PartieInteressee pi) {
        RevuePIRepository depot = mock(RevuePIRepository.class);
        RevuePI revue = new RevuePI();
        revue.setId(REVUE);
        revue.setDirectionId(DIRECTION);
        revue.setReference("REV-PI-2026-001");
        revue.setPartieInteresseeId(pi.getId());
        when(depot.findById(REVUE)).thenReturn(Optional.of(revue));
        when(depot.save(any())).thenAnswer(i -> i.getArgument(0));
        return new RevuePIService(depot, fiches, acces, mock(Numerotation.class), configuration,
                mock(CampagneRevueRepository.class), journal, evenements);
    }

    private PartieInteressee fiche(StatutPI statut) {
        PartieInteressee pi = new PartieInteressee();
        pi.setId(UUID.randomUUID());
        pi.setDirectionId(DIRECTION);
        pi.setReference("PI-2026-001");
        pi.setPertinence(Pertinence.PERTINENTE);
        pi.setStatut(statut);
        when(fiches.findById(pi.getId())).thenReturn(Optional.of(pi));
        return pi;
    }

    private ExigencePI exigence(StatutExigence statut, boolean arbitrage) {
        ExigencePI exigence = new ExigencePI();
        exigence.setId(UUID.randomUUID());
        exigence.setDirectionId(DIRECTION);
        exigence.setPartieInteresseeId(fiche(StatutPI.PERTINENTE).getId());
        exigence.setStatut(statut);
        exigence.setArbitrageDirectionRequis(arbitrage);
        return exigence;
    }

    private ExigencePIService exigences(ExigencePI exigence) {
        ExigencePIRepository depot = mock(ExigencePIRepository.class);
        when(depot.findById(exigence.getId())).thenReturn(Optional.of(exigence));
        when(depot.save(any())).thenAnswer(i -> i.getArgument(0));
        return new ExigencePIService(depot, acces, mock(Numerotation.class), journal, mock(Organisme.class), perm, evenements);
    }

    private static CriterePertinenceSaisie critere(String code, int poids, boolean actif) {
        return new CriterePertinenceSaisie(code, code, null, poids, false, actif, 1);
    }
}
