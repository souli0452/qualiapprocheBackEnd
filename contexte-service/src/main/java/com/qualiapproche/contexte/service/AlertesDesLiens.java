package com.qualiapproche.contexte.service;

import com.qualiapproche.common.messagerie.RisqueLieModifie;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.repository.EnjeuRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Prévient quand un risque ou une opportunité lié évolue ; rien ne s'ouvre tout seul (E8, RG-ENJ-076). */
@Service
@RequiredArgsConstructor
public class AlertesDesLiens {

    private final EnjeuRepository enjeux;
    private final CircuitDesEnjeux circuit;

    @Transactional
    public void prevenir(RisqueLieModifie modifie) {
        String element = modifie.getReference() + " « " + modifie.getIntitule() + " »";
        for (Enjeu enjeu : enjeux.findAllByDirectionIdAndIdIn(modifie.getDirectionId(), modifie.getEnjeuIds())) {
            if (enjeu.isArchive()) {
                continue;
            }
            if (modifie.getEvenement() != RisqueLieModifie.Evenement.LIE) {
                circuit.demanderUnCourriel(enjeu.getId(), "enjeuEvenementLie", "@RESPONSABLE,RESPONSABLE_QUALITE", "RISK_MANAGER",
                        switch (modifie.getEvenement()) {
                            case CLOS -> element + " est clos.";
                            case ROUVERT -> element + " est rouvert.";
                            default -> element + " est devenu critique.";
                        });
            } else if (enjeu.getNiveauPertinence() == NiveauPertinence.NON_PERTINENT) {
                circuit.demanderUnCourriel(enjeu.getId(), "enjeuLienIncoherent", "RESPONSABLE_QUALITE", "@RESPONSABLE",
                        element + " vient d'être lié à cet enjeu, jugé non pertinent.");
            }
        }
    }
}
