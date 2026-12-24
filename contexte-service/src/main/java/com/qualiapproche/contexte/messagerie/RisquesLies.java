package com.qualiapproche.contexte.messagerie;

import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.Dedoublonnage;
import com.qualiapproche.common.messagerie.LecteurDeMessages;
import com.qualiapproche.common.messagerie.RisqueLieModifie;
import com.qualiapproche.contexte.service.AlertesDesLiens;
import jakarta.jms.Message;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Ce qui arrive aux risques et opportunités liés à un enjeu, annoncé par le module Risques. */
@Slf4j
@Component
@RequiredArgsConstructor
public class RisquesLies {

    private final AlertesDesLiens alertes;
    private final Dedoublonnage<MessageTraite> dedoublonnage;
    private final LecteurDeMessages lecteur;

    @Transactional
    @JmsListener(destination = AdressesMessagerie.RISQUES_LIES)
    public void surMessage(Message message) {
        lecteur.lire(message, RisqueLieModifie.class).ifPresent(m -> recevoir(m, lecteur.identifiant(message)));
    }

    public void recevoir(RisqueLieModifie modifie, String identifiant) {
        if (modifie.getEnjeuIds() == null || modifie.getEvenement() == null) {
            log.error("Événement d'un risque lié {} écarté : enjeux ou événement absents.", identifiant);
            return;
        }
        if (dedoublonnage.premiereLivraison(identifiant)) {
            alertes.prevenir(modifie);
        }
    }
}
