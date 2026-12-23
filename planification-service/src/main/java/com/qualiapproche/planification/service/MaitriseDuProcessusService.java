package com.qualiapproche.planification.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.dto.maitrise.AuditDuProcessusDto;
import com.qualiapproche.common.dto.maitrise.DemandeDocumentDuProcessusDto;
import com.qualiapproche.planification.client.AmeliorationClient;
import com.qualiapproche.planification.client.EvaluationClient;
import com.qualiapproche.planification.client.SupportClient;
import com.qualiapproche.planification.dto.MaitriseDto;
import com.qualiapproche.planification.dto.OngletDto;
import com.qualiapproche.planification.dto.RisqueResumeDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * La zone « Actions et maîtrise » (UC-06) : les modules voisins interrogés par processus, avec le
 * jeton de l'utilisateur — chacun ne voit que ce que le module lui ouvre. Un module qui ne répond
 * pas, ou qui refuse, rend son onglet indisponible sans bloquer les autres. Lecture seule : rien ne
 * se traite d'ici, l'écran ouvre l'élément dans son module d'origine.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MaitriseDuProcessusService {

    static final String INDISPONIBLE = "Données momentanément indisponibles";
    static final String REGISTRE_FERME = "Le registre des risques ne vous est pas ouvert";
    static final String STATUT_AUDIT_CLOS = "CLOTURE";
    static final String STATUT_AUDIT_ANNULE = "ANNULE";
    static final String DEMANDE_EN_COURS = "EN_COURS";
    static final String RSK_READ = "RSK_READ";
    static final String RSK_MANAGE = "RSK_MANAGE";

    private final ProcessusService processus;
    private final AmeliorationClient amelioration;
    private final EvaluationClient evaluation;
    private final SupportClient support;
    private final RisqueService risques;
    private final PermissionChecker perm;

    public MaitriseDto lire(UUID processusId) {
        processus.exigerAcces(processusId);
        return new MaitriseDto(processusId,
                onglet("plans d'action", () -> amelioration.plans(processusId), p -> !p.soldee()),
                onglet("non-conformités", () -> amelioration.nonConformites(processusId), nc -> !nc.close()),
                onglet("audits", () -> evaluation.audits(processusId), MaitriseDuProcessusService::auditEnCours),
                onglet("documents", () -> support.demandes(processusId), MaitriseDuProcessusService::demandeEnCours),
                risquesDuProcessus(processusId));
    }

    /** Les risques du processus, lus dans le registre de la direction de l'appelant, archives exclues. */
    private OngletDto<RisqueResumeDto> risquesDuProcessus(UUID processusId) {
        if (!perm.detient(RSK_READ, RSK_MANAGE)) {
            return OngletDto.indisponible(REGISTRE_FERME);
        }
        return onglet("risques", () -> risques.registre(processusId, null, false), RisqueResumeDto::enCours);
    }

    static boolean auditEnCours(AuditDuProcessusDto a) {
        return !STATUT_AUDIT_CLOS.equals(a.statut()) && !STATUT_AUDIT_ANNULE.equals(a.statut());
    }

    static boolean demandeEnCours(DemandeDocumentDuProcessusDto d) {
        return DEMANDE_EN_COURS.equals(d.etat());
    }

    private static <T> OngletDto<T> onglet(String nom, Supplier<List<T>> lecture, Predicate<T> enCours) {
        try {
            List<T> elements = lecture.get();
            List<T> liste = elements == null ? List.of() : elements;
            return OngletDto.de(liste, (int) liste.stream().filter(enCours).count());
        } catch (RuntimeException e) {
            log.warn("Zone « Actions et maîtrise » : {} indisponibles ({}).", nom, e.getMessage());
            return OngletDto.indisponible(INDISPONIBLE);
        }
    }
}
