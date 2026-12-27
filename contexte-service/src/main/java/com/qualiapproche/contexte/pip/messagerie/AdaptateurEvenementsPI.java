package com.qualiapproche.contexte.pip.messagerie;

import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.contexte.pip.integration.ExigencePIModifieeEvent;
import com.qualiapproche.contexte.pip.integration.PartieInteresseeModifieeEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Reçoit les événements de domaine PIP et les inscrit dans la boîte d'envoi
 * dans la même transaction (BEFORE_COMMIT), garantissant l'atomicité.
 */
@Component
@RequiredArgsConstructor
public class AdaptateurEvenementsPI {

    private final BoiteDEnvoi<MessageSortantPIP> boiteDEnvoi;

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void surPIModifiee(PartieInteresseeModifieeEvent event) {
        boiteDEnvoi.deposer(AdressesMessagerie.PI_MODIFIES,
                AdressesMessagerie.TYPE_PI_MODIFIEE, event);
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void surExigenceModifiee(ExigencePIModifieeEvent event) {
        boiteDEnvoi.deposer(AdressesMessagerie.PI_MODIFIES,
                AdressesMessagerie.TYPE_EXIGENCE_PI_MODIFIEE, event);
    }
}
