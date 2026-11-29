package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.dto.maitrise.AuditDuProcessusDto;
import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.repository.AuditRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Les audits d'un processus, tels que le pilotage par processus les lit : zone « Actions et
 * maîtrise » et alertes AL-06 (audits en retard) et AL-07 (audit à venir). Lecture seule.
 */
@Service
@RequiredArgsConstructor
public class MaitriseDuProcessusService {

    private final AuditRepository audits;

    @Transactional(readOnly = true)
    public List<AuditDuProcessusDto> audits(UUID processusId) {
        LocalDate aujourdhui = LocalDate.now();
        return audits.findAllByProcessusIdOrderByDateDebutPrevueDesc(processusId).stream()
                .map(a -> versDto(a, aujourdhui))
                .toList();
    }

    static AuditDuProcessusDto versDto(Audit a, LocalDate aujourdhui) {
        return new AuditDuProcessusDto(a.getId(), a.getReference(), a.getType() == null ? null : a.getType().getLibelle(),
                a.getDateDebutPrevue(), a.getDateFinPrevue(), a.getStatut() == null ? null : a.getStatut().name(),
                a.getStatut() != null && a.estEnRetard(aujourdhui), a.getStatut() == null ? null : a.joursDeRetard(aujourdhui));
    }
}
