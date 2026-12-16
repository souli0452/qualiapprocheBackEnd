package com.qualiapproche.amelioration.service.impl;

import com.qualiapproche.amelioration.entities.PlanAction;
import com.qualiapproche.amelioration.messagerie.MessageSortant;
import com.qualiapproche.amelioration.repository.PlanActionRepository;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.AvancementDesPlans;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.utils.OrigineDuPlan;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Les plans d'action dans leur rapport à la source qui les motive, quelle qu'elle soit.
 *
 * <p>Pour une non-conformité, tenue ici, le lien passe par les faits déclarés au moteur
 * ({@link PlansActionDeLaNonConformiteService}). Pour un risque, tenu par planification-service,
 * ce service publie l'avancement des plans ; c'est le registre qui en tire ses propres faits.
 * Chacun ne sait de l'autre que ce que dit le message.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlansDUneSource {

    private final PlanActionRepository planActionRepository;
    private final PlansActionDeLaNonConformiteService plansDeLaNonConformite;
    private final BoiteDEnvoi<MessageSortant> boiteDEnvoi;

    /** Les plans d'une source, dans l'ordre de leur création. */
    @Transactional(readOnly = true)
    public List<PlanAction> plans(OrigineDuPlan origine, UUID sourceId) {
        return planActionRepository.findByTypeSourceAndSourceIdOrderByCreatedAtAsc(origine, sourceId);
    }

    /**
     * Confie à leurs responsables les plans proposés pour cette source.
     *
     * <p>Rejouable : un plan déjà engagé n'est pas repris, ce qui ferait repartir de zéro un plan
     * que son responsable a peut-être déjà mené. Un plan sans responsable ne peut être confié à
     * personne : il reste une proposition, et le compte des plans soldés le retient.</p>
     *
     * @return le nombre de plans engagés par cet appel
     */
    @Transactional
    public int engager(OrigineDuPlan origine, UUID sourceId) {
        int engages = 0;
        for (PlanAction plan : plans(origine, sourceId)) {
            if (plan.getWorkflowId() != null) {
                continue;
            }
            if (plan.getResponsableId() == null) {
                log.warn("Action {} du {} {} sans responsable : elle n'est pas engagée.",
                        plan.getId(), origine, plan.getSourceReference());
                continue;
            }
            plansDeLaNonConformite.engager(plan);
            planActionRepository.save(plan);
            engages++;
        }
        publierLAvancement(origine, sourceId);
        return engages;
    }

    /**
     * Publie le relevé des plans de la source. Un relevé complet, non un incrément : il ne se
     * cumule pas, et le suivant corrige celui qui se serait perdu.
     */
    public void publierLAvancement(OrigineDuPlan origine, UUID sourceId) {
        if (origine == null || origine == OrigineDuPlan.NC || sourceId == null) {
            return;
        }
        List<PlanAction> plans = plans(origine, sourceId);
        int soldes = (int) plans.stream().filter(PlansActionDeLaNonConformiteService::estSoldee).count();
        boiteDEnvoi.deposer(AdressesMessagerie.AVANCEMENT_DES_PLANS, AdressesMessagerie.TYPE_AVANCEMENT_DES_PLANS,
                AvancementDesPlans.builder()
                        .origine(origine)
                        .sourceId(sourceId)
                        .total(plans.size())
                        .soldes(soldes)
                        .calculeLe(Instant.now())
                        .build());
    }
}
