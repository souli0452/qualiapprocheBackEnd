package com.qualiapproche.planification.service;

import com.qualiapproche.planification.dto.Fenetre;
import com.qualiapproche.planification.entities.EvaluationIndicateur;
import com.qualiapproche.planification.entities.Exercice;
import com.qualiapproche.planification.entities.Indicateur;
import com.qualiapproche.planification.entities.Objectif;
import com.qualiapproche.planification.entities.PeriodeMesure;
import com.qualiapproche.planification.enumeration.FrequenceMesure;
import com.qualiapproche.planification.enumeration.SensPerformance;
import com.qualiapproche.planification.utils.CodesPilotage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * La situation d'un processus pour une fenêtre : quelle mesure retenir pour chaque indicateur, qui
 * est attendu, ce qui est en retard.
 */
class SituationDuProcessusTest {

    private static final LocalDate DEBUT = LocalDate.of(2026, 1, 1);
    private static final LocalDate FIN = LocalDate.of(2026, 12, 31);
    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 11, 20);

    private final Exercice exercice = Exercice.builder().annee(2026).dateDebut(DEBUT).dateFin(FIN).build();
    private final Objectif objectif = Objectif.builder().code("OBJ-GSI-01").actif(true).build();
    private final Map<UUID, List<PeriodeMesure>> periodes = new HashMap<>();
    private final Map<UUID, EvaluationIndicateur> evaluations = new HashMap<>();
    private final Set<UUID> validees = new HashSet<>();
    private final List<Indicateur> indicateurs = new ArrayList<>();

    {
        objectif.setId(UUID.randomUUID());
    }

    private Indicateur indicateur(String code, FrequenceMesure frequence, int poids) {
        Indicateur i = Indicateur.builder().code(code).objectifId(objectif.getId()).frequence(frequence).poids(poids)
                .sens(SensPerformance.MAXIMISER).actif(true).dateActivation(DEBUT).build();
        i.setId(UUID.randomUUID());
        List<PeriodeMesure> liste = new ArrayList<>();
        com.qualiapproche.planification.service.CalendrierDeMesure.periodes(DEBUT, FIN, 2026, frequence, 5, DEBUT)
                .forEach(p -> {
                    PeriodeMesure periode = PeriodeMesure.builder().indicateurId(i.getId()).libelle(p.libelle())
                            .dateDebut(p.dateDebut()).dateFin(p.dateFin()).dateEcheance(p.dateEcheance()).build();
                    periode.setId(UUID.randomUUID());
                    liste.add(periode);
                });
        periodes.put(i.getId(), liste);
        indicateurs.add(i);
        return i;
    }

    private void valider(Indicateur i, String libelle, String statut) {
        PeriodeMesure p = periodes.get(i.getId()).stream().filter(x -> x.getLibelle().equals(libelle)).findFirst().orElseThrow();
        evaluations.put(p.getId(), EvaluationIndicateur.builder().periodeMesureId(p.getId()).statut(statut)
                .valeur(BigDecimal.ONE).build());
        validees.add(p.getId());
    }

    private SituationDuProcessus.Situation situation(Fenetre fenetre) {
        return situation(fenetre, AUJOURDHUI);
    }

    private SituationDuProcessus.Situation situation(Fenetre fenetre, LocalDate aujourdhui) {
        SituationDuProcessus.Donnees donnees = new SituationDuProcessus.Donnees(UUID.randomUUID(), exercice, List.of(objectif),
                indicateurs, periodes, evaluations, validees, CalculDeLaPerformance.NIVEAUX_PAR_DEFAUT, 50);
        return SituationDuProcessus.calculer(donnees, fenetre, aujourdhui);
    }

    private static Fenetre fenetre(String cle) {
        return Fenetre.de(DEBUT, FIN, 2026).stream().filter(f -> f.cle().equals(cle)).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("Un indicateur trimestriel vu sur un mois est lu sur son dernier trimestre terminé")
    void trimestriel_sur_un_mois() {
        Indicateur trimestriel = indicateur("IND-01", FrequenceMesure.TRIMESTRIELLE, 2);
        valider(trimestriel, "T3 2026", CodesPilotage.ATTEINT);

        SituationDuProcessus.Situation s = situation(fenetre("MOIS:2026-10-01"));

        assertThat(s.indicateurs()).singleElement().satisfies(l -> {
            assertThat(l.periodeRetenue().getLibelle()).isEqualTo("T3 2026");
            assertThat(l.statut()).isEqualTo(CodesPilotage.ATTEINT);
        });
        assertThat(s.indice()).isEqualByComparingTo("100");
    }

    @Test
    @DisplayName("Un indicateur sans période terminée n'est pas attendu ; une période retenue sans résultat est non renseignée")
    void attendu_ou_non() {
        indicateur("IND-ANNUEL", FrequenceMesure.ANNUELLE, 1);
        Indicateur mensuel = indicateur("IND-MENSUEL", FrequenceMesure.MENSUELLE, 1);
        valider(mensuel, "Sept. 2026", CodesPilotage.ATTEINT);

        SituationDuProcessus.Situation s = situation(fenetre("MOIS:2026-10-01"));

        assertThat(s.indicateurs()).singleElement().satisfies(l -> {
            assertThat(l.indicateur().getCode()).isEqualTo("IND-MENSUEL");
            assertThat(l.periodeRetenue().getLibelle()).isEqualTo("Oct. 2026");
            assertThat(l.statut()).isEqualTo(CodesPilotage.NON_RENSEIGNE);
        });
        assertThat(s.agregat().mesurePartielle()).isTrue();
        assertThat(s.indice()).isNull();
    }

    @Test
    @DisplayName("Fenêtre en cours vue aujourd'hui : la période qui court encore n'est pas retenue, la dernière échue l'est")
    void fenetre_en_cours_vue_aujourdhui() {
        Indicateur trimestriel = indicateur("IND-TRIM", FrequenceMesure.TRIMESTRIELLE, 1);
        Indicateur mensuel = indicateur("IND-MENS", FrequenceMesure.MENSUELLE, 1);
        valider(trimestriel, "T3 2026", CodesPilotage.ATTEINT);
        valider(mensuel, "Oct. 2026", CodesPilotage.ATTEINT);

        // Le 20 novembre, le quatrième trimestre, novembre et l'exercice courent encore.
        for (String cle : List.of("TRIMESTRE:2026-10-01", "EXERCICE:2026-01-01", "SEMESTRE:2026-07-01")) {
            SituationDuProcessus.Situation s = situation(fenetre(cle));
            assertThat(s.indicateurs()).extracting(l -> l.periodeRetenue().getLibelle()).containsExactly("T3 2026", "Oct. 2026");
            assertThat(s.indicateurs()).extracting(SituationDuProcessus.LigneIndicateur::statut)
                    .containsOnly(CodesPilotage.ATTEINT);
            assertThat(s.indice()).isEqualByComparingTo("100");
        }
        assertThat(situation(fenetre("MOIS:2026-11-01")).indicateurs())
                .extracting(l -> l.periodeRetenue().getLibelle()).containsExactly("T3 2026", "Oct. 2026");

        // Une période qui finit aujourd'hui compte, comme à la saisie.
        SituationDuProcessus.Situation finDuTrimestre = situation(fenetre("TRIMESTRE:2026-07-01"), LocalDate.of(2026, 9, 30));
        assertThat(finDuTrimestre.indicateurs()).extracting(l -> l.periodeRetenue().getLibelle())
                .containsExactly("T3 2026", "Sept. 2026");
    }

    @Test
    @DisplayName("Les mesures en retard : échéance passée sans résultat validé, jusqu'à la fin de la fenêtre")
    void mesures_en_retard() {
        Indicateur mensuel = indicateur("IND-MENSUEL", FrequenceMesure.MENSUELLE, 1);
        for (String mois : List.of("Janv. 2026", "Févr. 2026", "Mars 2026", "Avr. 2026", "Mai 2026", "Juin 2026",
                "Juil. 2026", "Août 2026")) {
            valider(mensuel, mois, CodesPilotage.ATTEINT);
        }

        assertThat(situation(fenetre("MOIS:2026-10-01")).nbMesuresEnRetard()).isEqualTo(2);
        assertThat(situation(fenetre("MOIS:2026-08-01")).nbMesuresEnRetard()).isZero();
    }

    @Test
    @DisplayName("Un indicateur arrêté avant la fin de la fenêtre n'est plus attendu")
    void indicateur_arrete() {
        Indicateur arrete = indicateur("IND-ARRETE", FrequenceMesure.MENSUELLE, 1);
        arrete.setActif(false);
        arrete.setDateDesactivation(LocalDate.of(2026, 6, 30));

        assertThat(situation(fenetre("MOIS:2026-06-01")).indicateurs()).hasSize(1);
        assertThat(situation(fenetre("MOIS:2026-10-01")).indicateurs()).isEmpty();
    }

    @Test
    @DisplayName("Un exercice compte 12 mois, 4 trimestres, 2 semestres et lui-même")
    void fenetres_de_l_exercice() {
        assertThat(Fenetre.de(DEBUT, FIN, 2026)).hasSize(19)
                .extracting(Fenetre::cle).contains("MOIS:2026-01-01", "TRIMESTRE:2026-10-01", "SEMESTRE:2026-07-01",
                        "EXERCICE:2026-01-01");
    }
}
