package com.qualiapproche.contexte.job;

import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.service.BrouillonsOublies;
import com.qualiapproche.contexte.service.CircuitDesEnjeux;
import com.qualiapproche.contexte.service.ClimatService;
import com.qualiapproche.contexte.service.RevueService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RondeDesRevuesTest {

    private static final LocalDate JOUR = LocalDate.of(2027, 5, 10);

    private final EnjeuRepository enjeux = mock(EnjeuRepository.class);
    private final RevueService revues = mock(RevueService.class);
    private final CircuitDesEnjeux circuit = mock(CircuitDesEnjeux.class);
    private final ClimatService climat = mock(ClimatService.class);
    private final RondeDesRevues ronde = new RondeDesRevues(enjeux, revues, circuit, climat, mock(BrouillonsOublies.class),
            new TransactionTemplate(mock(PlatformTransactionManager.class)));

    private Enjeu prevu(LocalDate echeance) {
        Enjeu e = Fiches.evalue(Priorite.MOYENNE);
        e.setDateProchaineRevue(echeance);
        return e;
    }

    @Test
    @DisplayName("Une revue échue s'ouvre, une revue proche se rappelle une fois, et un échec n'arrête pas les autres")
    void ronde() {
        Enjeu enPanne = prevu(JOUR);
        Enjeu echu = prevu(JOUR.minusDays(2));
        Enjeu proche = prevu(JOUR.plusDays(7));
        when(enjeux.findAllByStatutInAndArchiveFalseAndDateProchaineRevueLessThanEqual(any(), eq(JOUR.plusDays(7))))
                .thenReturn(List.of(enPanne, echu, proche));
        when(revues.ouvrirSiEchue(enPanne.getId(), JOUR)).thenThrow(new IllegalStateException("panne"));

        ronde.ronde(JOUR);
        ronde.ronde(JOUR);

        verify(revues, times(2)).ouvrirSiEchue(echu.getId(), JOUR);
        verify(circuit, times(1)).rappelerLaRevue(eq(proche), any());
    }
}
