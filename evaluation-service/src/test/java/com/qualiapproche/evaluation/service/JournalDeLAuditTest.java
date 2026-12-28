package com.qualiapproche.evaluation.service;

import com.qualiapproche.evaluation.client.Annuaire;
import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.entities.Auditeur;
import com.qualiapproche.evaluation.entities.LigneDeJournal;
import com.qualiapproche.evaluation.enumeration.ActionJournal;
import com.qualiapproche.evaluation.repository.LigneDeJournalRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** L'historique d'un audit : ce qui a changé, avec des noms, et rien d'autre. */
class JournalDeLAuditTest {

    private final LigneDeJournalRepository depot = Mockito.mock(LigneDeJournalRepository.class);
    private final Annuaire annuaire = Mockito.mock(Annuaire.class);
    private final JournalDeLAudit journal = new JournalDeLAudit(depot, annuaire);

    private static Audit audit() {
        Audit audit = Audit.builder().reference("AUD-2026-050").processusId(UUID.randomUUID())
                .dateDebutPrevue(LocalDate.of(2026, 12, 25))
                .responsableEquipe(Auditeur.builder().utilisateurId("awa").build()).build();
        audit.setId(UUID.randomUUID());
        return audit;
    }

    @Test
    @DisplayName("Une ligne par champ changé, les personnes nommées, le motif retenu")
    void une_ligne_par_champ_change() {
        when(annuaire.personne("awa")).thenReturn("Awa Traoré");
        when(annuaire.personne("issa")).thenReturn("Issa Kaboré");
        Audit audit = audit();
        Map<String, String> avant = JournalDeLAudit.releve(audit);
        audit.setDateDebutPrevue(LocalDate.of(2026, 12, 28));
        audit.setResponsableEquipe(Auditeur.builder().utilisateurId("issa").build());

        journal.modifications(audit, JournalDeLAudit.AUDIT, avant, JournalDeLAudit.releve(audit), " Indisponibilité ");

        ArgumentCaptor<LigneDeJournal> lignes = ArgumentCaptor.forClass(LigneDeJournal.class);
        verify(depot, times(2)).save(lignes.capture());
        assertThat(lignes.getAllValues()).extracting(LigneDeJournal::getAction, LigneDeJournal::getChamp,
                LigneDeJournal::getAncienneValeur, LigneDeJournal::getNouvelleValeur, LigneDeJournal::getMotif)
                .containsExactly(
                        tuple(ActionJournal.MODIFICATION, "Date de début", "2026-12-25", "2026-12-28", "Indisponibilité"),
                        tuple(ActionJournal.MODIFICATION, "Responsable d'équipe", "Awa Traoré", "Issa Kaboré", "Indisponibilité"));
    }

    @Test
    @DisplayName("Enregistrer sans rien changer n'écrit rien et n'interroge pas l'annuaire")
    void sans_changement_rien() {
        Audit audit = audit();

        journal.modifications(audit, JournalDeLAudit.AUDIT, JournalDeLAudit.releve(audit), JournalDeLAudit.releve(audit), null);

        verify(depot, never()).save(any());
        Mockito.verifyNoInteractions(annuaire);
    }
}
