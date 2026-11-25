package com.qualiapproche.evaluation.messagerie;

import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.EcartDAuditTransmis;
import com.qualiapproche.common.messagerie.LecteurDeMessages;
import com.qualiapproche.evaluation.service.TransmissionVersM05;
import jakarta.jms.Message;
import lombok.RequiredArgsConstructor;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;

/**
 * Reçoit d'amelioration-service le dossier ouvert pour chaque écart d'audit, et l'inscrit sur
 * l'écart. L'inscription est idempotente : une réponse relivrée réécrit la même chose.
 */
@Component
@RequiredArgsConstructor
public class EcartsTransmis {

    private final TransmissionVersM05 transmission;
    private final LecteurDeMessages lecteur;

    @JmsListener(destination = AdressesMessagerie.ECARTS_D_AUDIT_TRANSMIS)
    public void surMessage(Message message) {
        lecteur.lire(message, EcartDAuditTransmis.class).ifPresent(reponse -> transmission.inscrire(
                reponse.getCleOrigine(), reponse.getNonConformiteId(), reponse.getNumeroReference()));
    }
}
