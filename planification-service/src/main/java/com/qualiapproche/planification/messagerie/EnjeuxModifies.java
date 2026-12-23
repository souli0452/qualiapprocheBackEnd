package com.qualiapproche.planification.messagerie;

import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.Dedoublonnage;
import com.qualiapproche.common.messagerie.EnjeuModifie;
import com.qualiapproche.common.messagerie.LecteurDeMessages;
import com.qualiapproche.planification.service.SynchronisationContexteService;
import jakarta.jms.Message;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Le registre validé des enjeux a changé chez son module : les références citées par les risques suivent. */
@Slf4j
@Component
@RequiredArgsConstructor
public class EnjeuxModifies {

    private final SynchronisationContexteService synchronisation;
    private final Dedoublonnage<MessageTraite> dedoublonnage;
    private final LecteurDeMessages lecteur;

    @Transactional
    @JmsListener(destination = AdressesMessagerie.ENJEUX_MODIFIES)
    public void surMessage(Message message) {
        lecteur.lire(message, EnjeuModifie.class).ifPresent(modifie -> recevoir(modifie, lecteur.identifiant(message)));
    }

    public void recevoir(EnjeuModifie modifie, String identifiant) {
        if (modifie.getDirectionId() == null) {
            log.error("Modification d'enjeu {} écartée : direction absente.", identifiant);
            return;
        }
        if (dedoublonnage.premiereLivraison(identifiant)) {
            synchronisation.surModificationDuModuleEnjeux(modifie.getDirectionId());
        }
    }
}
