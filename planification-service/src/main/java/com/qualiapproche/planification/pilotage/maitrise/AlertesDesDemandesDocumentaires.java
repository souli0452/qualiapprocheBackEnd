package com.qualiapproche.planification.pilotage.maitrise;

import com.qualiapproche.common.dto.maitrise.DemandeDocumentDuProcessusDto;
import com.qualiapproche.common.feign.RelaisDeLUtilisateur;
import com.qualiapproche.planification.pilotage.alerte.Candidat;
import com.qualiapproche.planification.pilotage.alerte.ObjetCible;
import com.qualiapproche.planification.pilotage.alerte.SourceDAlertes;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** <b>AL-08</b> — demande documentaire du processus encore en cours {@code seuil} jours après sa création (module Documents). */
@Component
@RequiredArgsConstructor
public class AlertesDesDemandesDocumentaires implements SourceDAlertes {

    static final String AL_08 = "AL-08";

    private final SupportClient support;

    @Override
    public Set<String> regles() {
        return Set.of(AL_08);
    }

    @Override
    public List<Candidat> candidats(Contexte c) {
        if (!c.active(AL_08)) {
            return List.of();
        }
        List<Candidat> candidats = new ArrayList<>();
        for (DemandeDocumentDuProcessusDto d : RelaisDeLUtilisateur.auNomDuService(() -> support.demandes(c.structureId()))) {
            if (!MaitriseDuProcessusService.demandeEnCours(d) || d.dateDemande() == null) {
                continue;
            }
            long attente = ChronoUnit.DAYS.between(d.dateDemande().toLocalDate(), c.aujourdhui());
            if (attente > c.seuil(AL_08)) {
                candidats.add(new Candidat(AL_08, ObjetCible.DEMANDE_DOCUMENT, d.id(), "Demande de "
                        + (d.type() == null ? "" : d.type().toLowerCase()) + " du document "
                        + (d.documentNumero() == null ? "" : d.documentNumero() + " ") + "en attente depuis " + attente + " jours."));
            }
        }
        return candidats;
    }
}
