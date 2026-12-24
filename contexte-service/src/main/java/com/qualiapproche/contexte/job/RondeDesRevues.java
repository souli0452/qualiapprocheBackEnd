package com.qualiapproche.contexte.job;

import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import com.qualiapproche.contexte.service.BrouillonsOublies;
import com.qualiapproche.contexte.service.CircuitDesEnjeux;
import com.qualiapproche.contexte.service.ClimatService;
import com.qualiapproche.contexte.service.RevueService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Chaque matin : les revues arrivées à échéance s'ouvrent, celles qui approchent se rappellent, et la
 * déclaration sur le changement climatique se vérifie (RG-ENJ-052, 082, 141).
 *
 * <p>Une transaction par enjeu, et rien qui ne se rejoue sans dommage : une ronde manquée se rattrape
 * le lendemain. Le retard d'une revue ouverte est celui de son étape : le moteur le relance.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RondeDesRevues {

    private static final int JOURS_DE_RAPPEL = 7;

    private final EnjeuRepository enjeux;
    private final RevueService revues;
    private final CircuitDesEnjeux circuit;
    private final ClimatService climat;
    private final BrouillonsOublies brouillons;
    private final TransactionTemplate transactions;

    @Scheduled(cron = "${qualisira.enjeux.revues-cron:0 15 6 * * *}")
    @SchedulerLock(name = "enjeux-revues", lockAtMostFor = "PT30M", lockAtLeastFor = "PT10M")
    public void ronde() {
        ronde(LocalDate.now());
    }

    void ronde(LocalDate jour) {
        LocalDate horizon = jour.plusDays(JOURS_DE_RAPPEL);
        for (Enjeu enjeu : enjeux.findAllByStatutInAndArchiveFalseAndDateProchaineRevueLessThanEqual(StatutEnjeu.VALIDES, horizon)) {
            tenter("Revue de l'enjeu " + enjeu.getReference(), () -> {
                if (enjeu.getDateProchaineRevue().isAfter(jour)) {
                    rappeler(enjeu, jour);
                } else {
                    revues.ouvrirSiEchue(enjeu.getId(), jour);
                }
            });
        }
        for (UUID declaration : climat.actives()) {
            tenter("Déclaration climat " + declaration, () -> climat.controler(declaration, jour));
        }
        tenter("Brouillons oubliés", () -> brouillons.rappeler(jour));
    }

    private void rappeler(Enjeu enjeu, LocalDate jour) {
        LocalDate echeance = enjeu.getDateProchaineRevue();
        if (echeance.equals(enjeu.getRappelDeRevue())) {
            return;
        }
        long reste = ChronoUnit.DAYS.between(jour, echeance);
        circuit.rappelerLaRevue(enjeu, "La revue de cet enjeu s'ouvrira dans " + reste + (reste > 1 ? " jours." : " jour."));
        enjeu.setRappelDeRevue(echeance);
        enjeux.save(enjeu);
    }

    private void tenter(String objet, Runnable geste) {
        try {
            transactions.executeWithoutResult(t -> geste.run());
        } catch (RuntimeException e) {
            log.error("{} : ronde sans effet, {}", objet, e.getMessage());
        }
    }
}
