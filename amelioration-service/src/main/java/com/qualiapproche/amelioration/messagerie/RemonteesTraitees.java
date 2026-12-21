package com.qualiapproche.amelioration.messagerie;

import com.qualiapproche.amelioration.service.DeclarationRemonteeService;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.Dedoublonnage;
import com.qualiapproche.common.messagerie.LecteurDeMessages;
import com.qualiapproche.common.messagerie.RemonteeTraitee;
import jakarta.jms.Message;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class RemonteesTraitees {
    private final DeclarationRemonteeService service;
    private final Dedoublonnage<MessageTraite> dedoublonnage;
    private final LecteurDeMessages lecteur;

    @Transactional
    @JmsListener(destination = AdressesMessagerie.REMONTEES_TRAITEES)
    public void surMessage(Message message) {
        lecteur.lire(message, RemonteeTraitee.class)
                .ifPresent(remontee -> recevoir(remontee, lecteur.identifiant(message)));
    }

    public void recevoir(RemonteeTraitee remontee, String identifiant) {
        if (remontee.getDeclarationId() == null || remontee.getNonConformiteId() == null
                || remontee.getDecision() == null) {
            log.error("Remontée traitée {} écartée : déclaration, NC ou décision absente.", identifiant);
            return;
        }
        if (!dedoublonnage.premiereLivraison(identifiant)) {
            return;
        }
        service.appliquerRetour(remontee);
    }
}
