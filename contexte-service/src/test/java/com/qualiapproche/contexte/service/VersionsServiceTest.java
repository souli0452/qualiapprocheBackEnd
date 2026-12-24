package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.dto.ComparaisonDto;
import com.qualiapproche.contexte.dto.EcartDto;
import com.qualiapproche.contexte.dto.VersionDto;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.LigneDeJournal;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.repository.CategorieRepository;
import com.qualiapproche.contexte.repository.JournalRepository;
import com.qualiapproche.contexte.repository.RepereRepository;
import com.qualiapproche.contexte.repository.RevueRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VersionsServiceTest {

    private final AccesAuxEnjeux acces = mock(AccesAuxEnjeux.class);
    private final JournalRepository journal = mock(JournalRepository.class);
    private final VersionsService service = new VersionsService(acces, journal, mock(CategorieRepository.class), mock(RepereRepository.class),
            mock(RevueRepository.class));
    private final Enjeu enjeu = Fiches.evalue(Priorite.HAUTE);

    private LigneDeJournal ligne(String champ, String avant, String apres, LocalDateTime date) {
        LigneDeJournal l = new LigneDeJournal();
        l.setAction(ActionJournal.MODIFICATION);
        l.setChamp(champ);
        l.setAncienneValeur(avant);
        l.setNouvelleValeur(apres);
        l.setCreatedAt(date);
        return l;
    }

    @Test
    @DisplayName("Les versions se reconstituent du journal, et leur comparaison ne montre que ce qui diffère (US-ENJ-17)")
    void comparaison() {
        LocalDateTime premier = LocalDateTime.of(2027, 1, 10, 9, 0);
        LocalDateTime second = premier.plusMonths(6);
        enjeu.setDateDerniereRevue(second.toLocalDate());
        when(acces.exiger(enjeu.getId())).thenReturn(enjeu);
        when(journal.findAllByDirectionIdAndEntiteIdOrderByCreatedAtDesc(any(), eq(enjeu.getId()))).thenReturn(List.of(
                ligne("priorite", "MOYENNE", "HAUTE", second.plusNanos(3_000_000)),
                ligne("statut", "A_VALIDER", "PERTINENT", second.plusNanos(2_000_000)),
                ligne("influence", "Ancienne influence", enjeu.getInfluence(), second),
                ligne("intitule", "Facturation", enjeu.getIntitule(), premier)));

        List<VersionDto> versions = service.liste(enjeu.getId());
        ComparaisonDto ecarts = service.comparer(enjeu.getId(), 2, 3);

        assertThat(versions).hasSize(3);
        assertThat(versions.get(1).champs()).containsExactly("Intitulé");
        assertThat(ecarts.ecarts()).extracting(EcartDto::champ).containsExactlyInAnyOrder("influence", "priorite");
        assertThat(ecarts.ecarts()).filteredOn(e -> "priorite".equals(e.champ())).extracting(EcartDto::avant).containsExactly("Moyenne");
        assertThat(service.comparer(enjeu.getId(), 1, 3).ecarts()).hasSize(3);
        assertThatThrownBy(() -> service.comparer(enjeu.getId(), 1, 4)).hasMessageContaining("version 4");
    }
}
