package com.qualiapproche.support.service;

import com.qualiapproche.common.dto.maitrise.DemandeDocumentDuProcessusDto;
import com.qualiapproche.support.model.DemandeDocument;
import com.qualiapproche.support.repository.DemandeDocumentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Les demandes de modification ou de suppression de document émises par un processus, telles que
 * le pilotage par processus les lit : zone « Actions et maîtrise » et alerte AL-08. Lecture seule.
 */
@Service
@RequiredArgsConstructor
public class MaitriseDuProcessusService {

    private final DemandeDocumentRepository demandes;

    @Transactional(readOnly = true)
    public List<DemandeDocumentDuProcessusDto> demandes(UUID structureId) {
        return demandes.findByStructureIdOrderByCreatedAtDesc(structureId.toString()).stream()
                .map(MaitriseDuProcessusService::versDto)
                .toList();
    }

    static DemandeDocumentDuProcessusDto versDto(DemandeDocument d) {
        return new DemandeDocumentDuProcessusDto(d.getId(), d.getType() == null ? null : d.getType().name(),
                d.getEtat() == null ? null : d.getEtat().name(), d.getDocumentNumber(), d.getDocumentTitre(),
                d.getObjectif(), d.getDemandeurNom(), d.getCreatedAt());
    }
}
