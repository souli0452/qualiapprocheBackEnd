package com.qualiapproche.amelioration.service.impl;

import com.qualiapproche.amelioration.entities.NonConformite;
import com.qualiapproche.amelioration.entities.PlanAction;
import com.qualiapproche.amelioration.repository.NonConformiteRepository;
import com.qualiapproche.amelioration.repository.PlanActionRepository;
import com.qualiapproche.common.dto.maitrise.NcDuProcessusDto;
import com.qualiapproche.common.dto.maitrise.PlanActionDuProcessusDto;
import com.qualiapproche.common.enumeration.Etat;
import com.qualiapproche.common.enumeration.Status;
import com.qualiapproche.common.utils.StatutEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Les NC et les plans d'action d'un processus, tels que le pilotage par processus les lit : zone
 * « Actions et maîtrise » et alertes AL-04 et AL-05 (planification-service). Lecture seule.
 *
 * <p>Un processus est une structure : ses NC sont celles qu'il a émises ou qui lui sont adressées,
 * comme dans les listes « par structure » du module.</p>
 */
@Service
@RequiredArgsConstructor
public class MaitriseDuProcessusService {

    private static final int RESUME = 200;

    private final NonConformiteRepository nonConformites;
    private final PlanActionRepository plans;

    @Transactional(readOnly = true)
    public List<NcDuProcessusDto> nonConformites(UUID structureId) {
        String id = structureId.toString();
        return nonConformites.findAllByStructureSoumissionIdOrOrigineIdOrderByCreatedAtDesc(id, id).stream()
                .filter(nc -> nc.getStatus() != Status.DRAFT)
                .map(MaitriseDuProcessusService::versDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PlanActionDuProcessusDto> plans(UUID structureId) {
        return plans.findPlanActionsByStructureId(structureId.toString()).stream()
                .map(MaitriseDuProcessusService::versDto)
                .toList();
    }

    static NcDuProcessusDto versDto(NonConformite nc) {
        boolean close = nc.getEtatTraitement() == Etat.CLOTURE || nc.getStatus() == Status.ARCHIVED;
        return new NcDuProcessusDto(nc.getId(), nc.getNumeroReference(), resume(nc.getJustification()),
                nc.getNiveauNonConformiteLibelle(), nc.getTypeNonConformiteLibelle(),
                nc.getEtatTraitement() == null ? null : nc.getEtatTraitement().name(),
                nc.getStatus() == null ? null : nc.getStatus().name(), nc.getWorkflowStatus(),
                nc.getCreatedAt() == null ? null : nc.getCreatedAt().toLocalDate(),
                nc.getUpdateAt() != null ? nc.getUpdateAt() : nc.getCreatedAt(), close);
    }

    static PlanActionDuProcessusDto versDto(PlanAction p) {
        String action = p.getActionCorrective() != null && !p.getActionCorrective().isBlank()
                ? p.getActionCorrective() : p.getSolutionRetenues();
        return new PlanActionDuProcessusDto(p.getId(), p.getNonConformeId(), p.getNumeroNc(), resume(action),
                p.getResponsableNomComplet(), p.getDateEcheance(), p.getStatus() == null ? null : p.getStatus().name(),
                p.getStatus() == StatutEnum.TRAITER);
    }

    private static String resume(String texte) {
        if (texte == null) {
            return null;
        }
        String propre = texte.strip();
        return propre.length() <= RESUME ? propre : propre.substring(0, RESUME - 1) + "…";
    }
}
