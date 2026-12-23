package com.qualiapproche.planification.service;

import com.qualiapproche.planification.entities.Exercice;
import com.qualiapproche.planification.entities.Indicateur;
import com.qualiapproche.planification.entities.PeriodeMesure;
import com.qualiapproche.planification.repository.PeriodeMesureRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Les périodes de mesure d'un indicateur (UC-22), enregistrées d'après {@link CalendrierDeMesure}.
 *
 * <p>Régénérer remplace les périodes sans résultat ; celles qui en portent un restent telles
 * quelles, et le nouveau découpage ne les recrée pas. Régénère l'indicateur dont la fréquence, le
 * délai ou la mise en suivi change, et tous ceux d'un exercice dont les dates changent.</p>
 */
@Component
@RequiredArgsConstructor
public class PeriodesDeMesure {

    private final PeriodeMesureRepository depot;
    private final ReglagesPilotageService reglages;

    void generer(Indicateur indicateur, Exercice exercice) {
        int delai = indicateur.getDelaiSaisieJours() != null ? indicateur.getDelaiSaisieJours() : reglages.delaiDeSaisieParDefaut();
        Set<LocalDate> dejaLa = depot.findAllByIndicateurIdOrderByDateDebutAsc(indicateur.getId()).stream()
                .map(PeriodeMesure::getDateDebut).collect(Collectors.toSet());
        List<PeriodeMesure> periodes = CalendrierDeMesure.periodes(exercice.getDateDebut(), exercice.getDateFin(),
                        exercice.getAnnee(), indicateur.getFrequence(), delai, indicateur.getDateActivation()).stream()
                .filter(p -> !dejaLa.contains(p.dateDebut()))
                .<PeriodeMesure>map(p -> PeriodeMesure.builder().indicateurId(indicateur.getId()).libelle(p.libelle())
                        .dateDebut(p.dateDebut()).dateFin(p.dateFin()).dateEcheance(p.dateEcheance()).build())
                .toList();
        depot.saveAll(periodes);
    }

    public void regenerer(Indicateur indicateur, Exercice exercice) {
        depot.supprimerSansResultat(indicateur.getId());
        generer(indicateur, exercice);
    }

    /** L'arrêt du suivi : les périodes qui commencent après n'ont plus de mesure à attendre. */
    public void arreter(Indicateur indicateur, LocalDate dateArret) {
        depot.supprimerApres(indicateur.getId(), dateArret);
    }

    List<PeriodeMesure> de(Indicateur indicateur) {
        return depot.findAllByIndicateurIdOrderByDateDebutAsc(indicateur.getId());
    }
}
