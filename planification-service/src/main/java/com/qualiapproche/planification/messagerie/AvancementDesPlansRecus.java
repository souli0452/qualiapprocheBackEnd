package com.qualiapproche.planification.messagerie;

import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.AvancementDesPlans;
import com.qualiapproche.common.messagerie.Dedoublonnage;
import com.qualiapproche.common.messagerie.LecteurDeMessages;
import com.qualiapproche.common.utils.OrigineDuPlan;
import com.qualiapproche.planification.opportunite.OpportuniteService;
import com.qualiapproche.planification.risque.RisqueService;
import jakarta.jms.Message;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jms.annotation.JmsListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * L'avancement des plans d'action d'un risque ou d'une opportunité, publié par amelioration-service.
 *
 * <p>Le relevé est complet et daté : relivré, il est écarté par le dédoublonnage ; attardé, par
 * la fiche elle-même. Une exception rend le message au courtier.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AvancementDesPlansRecus {

    private final RisqueService risques;
    private final OpportuniteService opportunites;
    private final Dedoublonnage<MessageTraite> dedoublonnage;
    private final LecteurDeMessages lecteur;

    @Transactional
    @JmsListener(destination = AdressesMessagerie.AVANCEMENT_DES_PLANS)
    public void surMessage(Message message) {
        lecteur.lire(message, AvancementDesPlans.class).ifPresent(releve -> recevoir(releve, lecteur.identifiant(message)));
    }

    public void recevoir(AvancementDesPlans releve, String identifiant) {
        if (releve.getOrigine() == null || releve.getSourceId() == null) {
            log.error("Relevé des plans {} écarté : origine ou source absente.", identifiant);
            return;
        }
        if (releve.getOrigine() != OrigineDuPlan.RISQUE && releve.getOrigine() != OrigineDuPlan.OPPORTUNITE) {
            log.warn("Relevé des plans ignoré : l'origine {} n'est pas encore suivie par planification-service.",
                    releve.getOrigine());
            return;
        }
        if (!dedoublonnage.premiereLivraison(identifiant)) {
            return;
        }
        if (releve.getOrigine() == OrigineDuPlan.RISQUE) {
            risques.surAvancementDesPlans(releve.getSourceId(), releve.getTotal(), releve.getSoldes(), releve.getCalculeLe());
        } else {
            opportunites.surAvancementDesPlans(releve.getSourceId(), releve.getTotal(), releve.getSoldes(),
                    releve.getCalculeLe());
        }
    }
}
