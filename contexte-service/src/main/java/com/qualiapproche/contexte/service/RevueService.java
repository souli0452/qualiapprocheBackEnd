package com.qualiapproche.contexte.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.contexte.dto.EnjeuDto;
import com.qualiapproche.contexte.dto.OuvertureRevueSaisie;
import com.qualiapproche.contexte.dto.ReportRevueSaisie;
import com.qualiapproche.contexte.dto.RevueDto;
import com.qualiapproche.contexte.dto.RevueSaisie;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.Revue;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.DecisionDeRevue;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.TypeRevue;
import com.qualiapproche.contexte.numerotation.Numerotation;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.repository.RevueRepository;
import com.qualiapproche.contexte.utils.PermissionsEnjeux;
import com.qualiapproche.contexte.utils.Saisie;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Les revues d'un enjeu validé : leur ouverture, à l'échéance ou sur événement, leur instruction par
 * le responsable, et leur clôture quand le circuit les valide (RG-ENJ-050 à 054, 092).
 */
@Service
@RequiredArgsConstructor
public class RevueService {

    private static final int TEXTE_MAX = 2000;
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final RevueRepository depot;
    private final EnjeuRepository enjeux;
    private final EnjeuService registre;
    private final AccesAuxEnjeux acces;
    private final CircuitDesEnjeux circuit;
    private final Numerotation numerotation;
    private final Journal journal;
    private final PermissionChecker perm;

    /** Les revues d'un enjeu, la dernière d'abord. */
    @Transactional
    public List<RevueDto> historique(UUID enjeuId) {
        Enjeu enjeu = acces.exiger(enjeuId);
        return depot.findAllByEnjeuIdOrderByCreatedAtDesc(enjeuId).stream()
                .map(r -> r.getDateCloture() == null ? registre.versDto(enjeu, r) : RevueDto.de(r, List.of(), List.of())).toList();
    }

    @Transactional(readOnly = true)
    public Optional<Revue> enCours(UUID enjeuId) {
        return depot.findByEnjeuIdAndDateClotureIsNull(enjeuId);
    }

    /** Ouvre une revue sans attendre l'échéance ; celle de la revue de direction revient à qui valide ou arbitre. */
    @Transactional
    public EnjeuDto ouvrir(UUID enjeuId, OuvertureRevueSaisie saisie) {
        Enjeu enjeu = acces.exiger(enjeuId);
        TypeRevue type = saisie.type() == null ? TypeRevue.EVENEMENTIELLE : saisie.type();
        if (type != TypeRevue.EVENEMENTIELLE && type != TypeRevue.REVUE_DIRECTION) {
            throw Saisie.refus("Une revue se demande sur événement ou pour la revue de direction.");
        }
        boolean permis = type == TypeRevue.REVUE_DIRECTION
                ? perm.detient(PermissionsEnjeux.VALIDATION, PermissionsEnjeux.ARBITRAGE) : perm.detient(PermissionsEnjeux.SUIVI);
        if (!permis) {
            throw new BusinessException(type == TypeRevue.REVUE_DIRECTION
                    ? "Une revue de direction se demande par le responsable qualité ou la direction."
                    : "Ouvrir une revue demande la surveillance des enjeux.", HttpStatus.FORBIDDEN);
        }
        ouvrirPour(enjeu, type, Saisie.obligatoire(saisie.motif(), TEXTE_MAX, "Le motif de la revue"));
        return registre.versDto(enjeu);
    }

    /** Rend un enjeu archivé au registre ; il n'y revient que réexaminé (RG-ENJ-092). */
    @Transactional
    public EnjeuDto reactiver(UUID enjeuId, String motif) {
        Enjeu enjeu = acces.exiger(enjeuId);
        exigerLaGestion("Réactiver un enjeu");
        if (!enjeu.isArchive()) {
            throw Saisie.conflit("Cet enjeu n'est pas archivé.");
        }
        if (enjeu.getStatut() == StatutEnjeu.REJETE) {
            throw Saisie.conflit("Un enjeu rejeté ne se réactive pas : déclarez-en un nouveau.");
        }
        String retenu = Saisie.obligatoire(motif, TEXTE_MAX, "Le motif de la réactivation");
        enjeu.setArchive(false);
        journal.action(EnjeuService.objet(enjeu), ActionJournal.REACTIVATION, "archive", enjeu.getMotifArchivage(), retenu);
        enjeu.setMotifArchivage(null);
        ouvrirPour(enjeu, TypeRevue.REACTIVATION, retenu);
        circuit.annoncerLaModification(enjeu);
        return registre.versDto(enjeu);
    }

    /**
     * Ouvre la revue d'un enjeu dont l'échéance est atteinte. Sans effet si, entre-temps, l'enjeu a
     * changé de statut ou d'échéance : la ronde peut se rejouer.
     *
     * @return vrai si une revue a été ouverte
     */
    @Transactional
    public boolean ouvrirSiEchue(UUID enjeuId, LocalDate jour) {
        Enjeu enjeu = enjeux.verrouiller(enjeuId).orElse(null);
        if (enjeu == null || enjeu.isArchive() || !StatutEnjeu.VALIDES.contains(enjeu.getStatut())
                || enjeu.getDateProchaineRevue() == null || enjeu.getDateProchaineRevue().isAfter(jour)) {
            return false;
        }
        ouvrirPour(enjeu, TypeRevue.PERIODIQUE, "Revue prévue le " + enjeu.getDateProchaineRevue().format(JOUR) + ".");
        return true;
    }

    /** L'échéance n'est pas effacée : l'enjeu reste en retard tant que sa revue n'est pas validée (RG-ENJ-052). */
    @Transactional
    public void ouvrirPour(Enjeu enjeu, TypeRevue type, String motif) {
        if (enjeu.isArchive()) {
            throw Saisie.conflit("Cet enjeu est archivé : réactivez-le pour le réexaminer.");
        }
        if (!StatutEnjeu.VALIDES.contains(enjeu.getStatut())) {
            throw Saisie.conflit("Seul un enjeu validé se réexamine : celui-ci est « " + enjeu.getStatut().libelle() + " ».");
        }
        Revue revue = new Revue();
        revue.setDirectionId(enjeu.getDirectionId());
        revue.setEnjeuId(enjeu.getId());
        revue.setReference(numerotation.revue(enjeu.getDirectionId()));
        revue.setType(type);
        revue.setMotifOuverture(motif);
        revue.setDateOuverture(LocalDate.now());
        revue.setPertinenceAvant(enjeu.getNiveauPertinence());
        revue.setPrioriteAvant(enjeu.getPriorite());
        Revue ouverte = depot.saveAndFlush(revue);
        circuit.ouvrirLaRevue(enjeu);
        StatutEnjeu avant = enjeu.getStatut();
        enjeu.setStatut(StatutEnjeu.A_REEXAMINER);
        enjeu.setRevueSoumise(false);
        // La nouvelle instance ne porte aucun fait : ceux de la précédente sont tous redéclarés.
        enjeu.setFaits(null);
        Enjeu rouvert = enjeux.save(enjeu);
        journal.action(EnjeuService.objet(rouvert), ActionJournal.REVUE, "statut", avant,
                StatutEnjeu.A_REEXAMINER + " — " + ouverte.getReference() + ", " + motif);
        registre.informerLeCircuit(rouvert);
        circuit.annoncerLaRevue(rouvert.getId(), type, motif);
    }

    /** Enregistre ce que le responsable conclut du réexamen ; la revue se soumet ensuite dans le circuit. */
    @Transactional
    public EnjeuDto instruire(UUID enjeuId, RevueSaisie saisie) {
        Enjeu enjeu = acces.exiger(enjeuId);
        Revue revue = enCours(enjeuId).orElseThrow(() -> Saisie.conflit("Cet enjeu n'a pas de revue en cours."));
        acces.exigerModifiable(enjeu);
        revue.setEvolution(Saisie.borne(saisie.evolution(), TEXTE_MAX, "L'évolution constatée"));
        revue.setDecision(saisie.decision());
        revue.setMotifDecision(Saisie.borne(saisie.motif(), TEXTE_MAX, "Le motif de la décision"));
        Revue instruite = depot.save(revue);
        journal.action(EnjeuService.objet(enjeu), ActionJournal.REVUE, instruite.getReference(), null,
                instruite.getDecision() == null ? instruite.getEvolution() : instruite.getDecision().libelle());
        registre.informerLeCircuit(enjeu);
        return registre.versDto(enjeu);
    }

    /** Repousse l'échéance de la prochaine revue : une fois par cycle, de la fréquence de l'enjeu au plus (RG-ENJ-051). */
    @Transactional
    public EnjeuDto reporter(UUID enjeuId, ReportRevueSaisie saisie) {
        Enjeu enjeu = acces.exiger(enjeuId);
        exigerLaGestion("Reporter une revue");
        if (enjeu.isArchive() || !StatutEnjeu.VALIDES.contains(enjeu.getStatut()) || enjeu.getDateProchaineRevue() == null) {
            throw Saisie.conflit("Seul un enjeu sous surveillance a une revue à reporter.");
        }
        if (enjeu.isRevueReportee()) {
            throw Saisie.conflit("Cette revue a déjà été reportée : elle ne l'est qu'une fois.");
        }
        LocalDate avant = enjeu.getDateProchaineRevue();
        LocalDate limite = avant.plusMonths(enjeu.getFrequenceMois());
        LocalDate apres = saisie.dateProchaineRevue();
        if (apres == null || !apres.isAfter(avant) || apres.isBefore(LocalDate.now()) || apres.isAfter(limite)) {
            throw Saisie.refus("La revue se reporte à une date à venir, après le " + avant.format(JOUR) + " et jusqu'au "
                    + limite.format(JOUR) + ".");
        }
        String motif = Saisie.obligatoire(saisie.motif(), TEXTE_MAX, "Le motif du report");
        enjeu.setDateProchaineRevue(apres);
        enjeu.setRevueReportee(true);
        Enjeu reporte = enjeux.save(enjeu);
        journal.action(EnjeuService.objet(reporte), ActionJournal.REVUE, "dateProchaineRevue", avant, apres + " — " + motif);
        return registre.versDto(reporte);
    }

    /** Le circuit a validé la revue : la fiche en prend acte. L'appelant enregistre l'enjeu. */
    @Transactional
    public void clore(Enjeu enjeu, Revue revue) {
        revue.setDateCloture(LocalDate.now());
        depot.save(revue);
        enjeu.setRevueSoumise(false);
        Map<String, Object> avant = enjeu.releve();
        enjeu.setEvolutionConstatee(revue.getEvolution());
        journal.modifications(EnjeuService.objet(enjeu), avant, enjeu.releve());
        if (revue.getDecision() == DecisionDeRevue.ARCHIVER) {
            enjeu.setArchive(true);
            enjeu.setMotifArchivage(revue.getMotifDecision());
            journal.action(EnjeuService.objet(enjeu), ActionJournal.ARCHIVAGE, "archive", null, revue.getMotifDecision());
        }
    }

    private void exigerLaGestion(String geste) {
        if (!acces.gere()) {
            throw new BusinessException(geste + " demande la gestion des enjeux.", HttpStatus.FORBIDDEN);
        }
    }
}
