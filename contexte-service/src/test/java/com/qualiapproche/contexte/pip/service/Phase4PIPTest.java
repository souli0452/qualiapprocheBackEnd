package com.qualiapproche.contexte.pip.service;

import com.qualiapproche.contexte.pip.entities.CampagneRevue;
import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import com.qualiapproche.contexte.pip.enumeration.Pertinence;
import com.qualiapproche.contexte.pip.enumeration.StatutCampagneRevue;
import com.qualiapproche.contexte.pip.enumeration.StatutPI;
import com.qualiapproche.contexte.pip.repository.ConfigurationPIPRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * L2, L12 — Seuils de pertinence configurables ; incrément de campagne de revue.
 */
@ExtendWith(MockitoExtension.class)
class Phase4PIPTest {

    @Mock
    ConfigurationPIPRepository configRepo;

    // -------------------------------------------------------------------------
    // L2 — PartieInteressee.qualifier() avec seuils configurables
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("qualifier seuil 70 — score 65 → A_REEXAMINER")
    void qualifier_seuilPersonnalise_70() {
        PartieInteressee pi = new PartieInteressee();
        pi.qualifier(BigDecimal.valueOf(65), false, 70, 40);
        assertThat(pi.getPertinence()).isEqualTo(Pertinence.A_REEXAMINER);
        assertThat(pi.getStatut()).isEqualTo(StatutPI.A_VALIDER);
    }

    @Test
    @DisplayName("qualifier seuils par défaut — score 60 → PERTINENTE")
    void qualifier_score60_pertinente() {
        PartieInteressee pi = new PartieInteressee();
        pi.qualifier(BigDecimal.valueOf(60), false, 60, 40);
        assertThat(pi.getPertinence()).isEqualTo(Pertinence.PERTINENTE);
    }

    @Test
    @DisplayName("qualifier pertinenteDeDroit outrepasse le seuil")
    void qualifier_pertinenteDeDroit_outrepasseSeuil() {
        PartieInteressee pi = new PartieInteressee();
        pi.qualifier(BigDecimal.valueOf(10), true, 60, 40);
        assertThat(pi.getPertinence()).isEqualTo(Pertinence.PERTINENTE);
    }

    @Test
    @DisplayName("qualifier score < seuil bas → NON_PERTINENTE")
    void qualifier_score30_nonPertinente() {
        PartieInteressee pi = new PartieInteressee();
        pi.qualifier(BigDecimal.valueOf(30), false, 60, 40);
        assertThat(pi.getPertinence()).isEqualTo(Pertinence.NON_PERTINENTE);
    }

    // -------------------------------------------------------------------------
    // L2 — ConfigurationPIPService.reglages() valeurs par défaut
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("reglages() retourne les valeurs ISO 9001 par défaut si aucune config")
    void reglages_sansConfig_retourneDefauts() {
        UUID dir = UUID.randomUUID();
        when(configRepo.findByDirectionId(dir)).thenReturn(Optional.empty());
        ConfigurationPIPService svc = new ConfigurationPIPService(configRepo, null, null);
        ConfigurationPIPService.Reglages r = svc.reglages(dir);
        assertThat(r.seuilPertinente()).isEqualTo(60);
        assertThat(r.seuilAReexaminer()).isEqualTo(40);
        assertThat(r.freqHauteMois()).isEqualTo(6);
        assertThat(r.freqStandardMois()).isEqualTo(12);
        assertThat(r.freqNonPertinenteMois()).isEqualTo(24);
    }

    // -------------------------------------------------------------------------
    // L12 — CampagneRevue.incrementerRevu()
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("incrementerRevu passe EN_COURS → TERMINEE quand toutes les parties ont été revues")
    void incrementerRevu_completeCampagne() {
        CampagneRevue c = new CampagneRevue();
        c.setStatut(StatutCampagneRevue.EN_COURS);
        c.setTotalParties(2);
        c.setPartiesRevues(1);

        c.incrementerRevu();

        assertThat(c.getPartiesRevues()).isEqualTo(2);
        assertThat(c.getStatut()).isEqualTo(StatutCampagneRevue.TERMINEE);
    }

    @Test
    @DisplayName("incrementerRevu reste EN_COURS si parties_revues < total_parties")
    void incrementerRevu_reste_EnCours() {
        CampagneRevue c = new CampagneRevue();
        c.setStatut(StatutCampagneRevue.EN_COURS);
        c.setTotalParties(5);
        c.setPartiesRevues(2);

        c.incrementerRevu();

        assertThat(c.getPartiesRevues()).isEqualTo(3);
        assertThat(c.getStatut()).isEqualTo(StatutCampagneRevue.EN_COURS);
    }
}
