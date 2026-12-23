package com.qualiapproche.planification.service;

import com.qualiapproche.planification.entities.ReglagesRisques;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.OptionTraitement;
import com.qualiapproche.planification.enumeration.SourceIdentification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Les aiguillages du circuit : une seule voie de validation ouverte à la fois. */
class FaitsDuRisqueTest {

    private final ReglagesRisques reglages = ReglagesRisques.parDefaut();

    private static Risque analyse(OptionTraitement option, int actuel, Integer cible, String justification) {
        Risque r = Risque.builder().reference("R-2026-001").intitule("Risque").processusId(UUID.randomUUID())
                .evenementRedoute("Événement").categorie("Achats").categorieId(UUID.randomUUID()).source(SourceIdentification.AUDIT)
                .responsableId("resp").optionTraitement(option).justificationTraitement(justification)
                .scoreBrut(20).scoreActuel(actuel).scoreCible(cible).build();
        r.getCauses().addAll(List.of("Cause"));
        r.getConsequences().addAll(List.of("Conséquence"));
        return r;
    }

    private static List<FaitsDuRisque> voies(Map<FaitsDuRisque, Boolean> faits) {
        return faits.entrySet().stream()
                .filter(e -> e.getValue() && e.getKey().name().startsWith("RISQUE_VERS_"))
                .map(Map.Entry::getKey).toList();
    }

    @Test
    @DisplayName("Traiter dans l'appétence : vers le traitement")
    void traitement() {
        Map<FaitsDuRisque, Boolean> faits = FaitsDuRisque.etablir(analyse(OptionTraitement.REDUIRE, 8, 4, null), reglages);

        assertThat(faits.get(FaitsDuRisque.RISQUE_ANALYSE_COMPLETE)).isTrue();
        assertThat(voies(faits)).containsExactly(FaitsDuRisque.RISQUE_VERS_TRAITEMENT);
    }

    @Test
    @DisplayName("Hors appétence : vers la direction, quelle que soit l'option ; sans arbitrage, la voie ordinaire")
    void arbitrage() {
        Risque accepte = analyse(OptionTraitement.ACCEPTER, 16, null, "Coût disproportionné");
        assertThat(voies(FaitsDuRisque.etablir(accepte, reglages))).containsExactly(FaitsDuRisque.RISQUE_VERS_ARBITRAGE);

        reglages.setArbitrageDirection(false);
        assertThat(voies(FaitsDuRisque.etablir(accepte, reglages))).containsExactly(FaitsDuRisque.RISQUE_VERS_ACCEPTATION);
    }

    @Test
    @DisplayName("L'analyse n'est complète qu'avec la cible d'un traitement, ou la justification d'une acceptation")
    void analyse_incomplete() {
        assertThat(FaitsDuRisque.etablir(analyse(OptionTraitement.REDUIRE, 8, null, null), reglages)
                .get(FaitsDuRisque.RISQUE_ANALYSE_COMPLETE)).isFalse();
        assertThat(FaitsDuRisque.etablir(analyse(OptionTraitement.ACCEPTER, 8, null, null), reglages)
                .get(FaitsDuRisque.RISQUE_ANALYSE_COMPLETE)).isFalse();
    }

    @Test
    @DisplayName("Cible atteinte et retour dans l'appétence ouvrent la clôture")
    void cloture() {
        Map<FaitsDuRisque, Boolean> atteinte = FaitsDuRisque.etablir(analyse(OptionTraitement.REDUIRE, 4, 6, null), reglages);
        assertThat(atteinte.get(FaitsDuRisque.RISQUE_CIBLE_ATTEINTE)).isTrue();
        assertThat(atteinte.get(FaitsDuRisque.RISQUE_CIBLE_NON_ATTEINTE)).isFalse();
        assertThat(atteinte.get(FaitsDuRisque.RISQUE_CLOTURABLE)).isTrue();

        Map<FaitsDuRisque, Boolean> manquee = FaitsDuRisque.etablir(analyse(OptionTraitement.REDUIRE, 12, 6, null), reglages);
        assertThat(manquee.get(FaitsDuRisque.RISQUE_CIBLE_NON_ATTEINTE)).isTrue();
        assertThat(manquee.get(FaitsDuRisque.RISQUE_CLOTURABLE)).isFalse();
    }

    @Test
    @DisplayName("Le traitement n'est réalisé qu'avec des actions, toutes soldées")
    void plans_soldes() {
        Risque r = analyse(OptionTraitement.REDUIRE, 8, 4, null);
        assertThat(FaitsDuRisque.etablir(r, reglages).get(FaitsDuRisque.RISQUE_PLANS_SOLDES)).isFalse();

        r.setPlansTotal(3);
        r.setPlansSoldes(2);
        assertThat(FaitsDuRisque.etablir(r, reglages).get(FaitsDuRisque.RISQUE_PLANS_SOLDES)).isFalse();

        r.setPlansSoldes(3);
        assertThat(FaitsDuRisque.etablir(r, reglages).get(FaitsDuRisque.RISQUE_PLANS_SOLDES)).isTrue();
    }

    @Test
    @DisplayName("La clôture n'a aucun plan non soldé, y compris quand le risque n'a aucun plan")
    void aucun_plan_non_solde() {
        Risque r = analyse(OptionTraitement.REDUIRE, 4, 6, null);
        assertThat(FaitsDuRisque.etablir(r, reglages).get(FaitsDuRisque.RISQUE_AUCUN_PLAN_NON_SOLDE)).isTrue();

        r.setPlansTotal(2);
        r.setPlansSoldes(1);
        assertThat(FaitsDuRisque.etablir(r, reglages).get(FaitsDuRisque.RISQUE_AUCUN_PLAN_NON_SOLDE)).isFalse();

        r.setPlansSoldes(2);
        assertThat(FaitsDuRisque.etablir(r, reglages).get(FaitsDuRisque.RISQUE_AUCUN_PLAN_NON_SOLDE)).isTrue();
    }

    @Test
    @DisplayName("Une action encore en cours ferme la clôture, même dans l'appétence (réponse n° 9)")
    void cloture_fermee_par_une_action_en_cours() {
        Risque r = analyse(OptionTraitement.REDUIRE, 4, 6, null);
        r.setPlansTotal(3);
        r.setPlansSoldes(2);
        assertThat(FaitsDuRisque.etablir(r, reglages).get(FaitsDuRisque.RISQUE_CLOTURABLE)).isFalse();

        r.setPlansSoldes(3);
        assertThat(FaitsDuRisque.etablir(r, reglages).get(FaitsDuRisque.RISQUE_CLOTURABLE)).isTrue();
    }

    @Test
    @DisplayName("Revue : rien ne se conclut tant que la criticité actuelle n'a pas été recotée pendant la revue")
    void revue_sans_nouvelle_cotation() {
        Risque r = analyse(OptionTraitement.REDUIRE, 4, 6, null);
        java.time.Instant ouverture = java.time.Instant.now();
        r.setActuelleCoteeLe(ouverture.minusSeconds(3600));
        r.setReevaluationOuverteLe(ouverture);

        Map<FaitsDuRisque, Boolean> faits = FaitsDuRisque.etablir(r, reglages);
        assertThat(faits.get(FaitsDuRisque.RISQUE_REVUE_MAITRISE)).isFalse();
        assertThat(faits.get(FaitsDuRisque.RISQUE_REVUE_A_TRAITER)).isFalse();
    }

    @Test
    @DisplayName("Revue : cible atteinte, ou sans cible dans l'appétence, le risque reste maîtrisé ; sinon à traiter")
    void revue_apres_nouvelle_cotation() {
        java.time.Instant ouverture = java.time.Instant.now();

        Risque atteinte = analyse(OptionTraitement.REDUIRE, 4, 6, null);
        atteinte.setReevaluationOuverteLe(ouverture);
        atteinte.setActuelleCoteeLe(ouverture.plusSeconds(60));
        assertThat(FaitsDuRisque.etablir(atteinte, reglages).get(FaitsDuRisque.RISQUE_REVUE_MAITRISE)).isTrue();

        Risque manquee = analyse(OptionTraitement.REDUIRE, 12, 6, null);
        manquee.setReevaluationOuverteLe(ouverture);
        manquee.setActuelleCoteeLe(ouverture.plusSeconds(60));
        Map<FaitsDuRisque, Boolean> faits = FaitsDuRisque.etablir(manquee, reglages);
        assertThat(faits.get(FaitsDuRisque.RISQUE_REVUE_MAITRISE)).isFalse();
        assertThat(faits.get(FaitsDuRisque.RISQUE_REVUE_A_TRAITER)).isTrue();

        Risque accepteDansLAppetence = analyse(OptionTraitement.ACCEPTER, 6, null, "Coût disproportionné");
        accepteDansLAppetence.setReevaluationOuverteLe(ouverture);
        accepteDansLAppetence.setActuelleCoteeLe(ouverture.plusSeconds(60));
        assertThat(FaitsDuRisque.etablir(accepteDansLAppetence, reglages).get(FaitsDuRisque.RISQUE_REVUE_MAITRISE)).isTrue();

        Risque accepteHorsAppetence = analyse(OptionTraitement.ACCEPTER, 16, null, "Coût disproportionné");
        accepteHorsAppetence.setReevaluationOuverteLe(ouverture);
        accepteHorsAppetence.setActuelleCoteeLe(ouverture.plusSeconds(60));
        assertThat(FaitsDuRisque.etablir(accepteHorsAppetence, reglages).get(FaitsDuRisque.RISQUE_REVUE_A_TRAITER)).isTrue();
    }
}
