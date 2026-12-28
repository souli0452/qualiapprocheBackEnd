package com.qualiapproche.contexte.service;

import com.qualiapproche.common.dto.ValidationHistoryDto;
import com.qualiapproche.common.dto.WorkflowInstanceDto;
import com.qualiapproche.common.dto.WorkflowStateDto;
import com.qualiapproche.common.dto.WorkflowValidationRequestDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.contexte.client.CircuitClient;
import com.qualiapproche.contexte.entities.PartieInteressee;
import com.qualiapproche.contexte.enumeration.StatutPI;
import com.qualiapproche.contexte.utils.Saisie;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Ce que le module dit au moteur de circuits et ce qu'il y lit. */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowPIFacade {

    public static final String TYPE_PI = "PI_QUALIFICATION";
    public static final String TYPE_PI_REVUE = "PI_REVUE";
    public static final String TYPE_PI_CONFLIT = "PI_CONFLIT";

    private final CircuitClient circuit;
    private final AccesAuxPartiesInteressees acces;

    /** Rejouer est sans effet : le moteur rend l'instance déjà ouverte. */
    public WorkflowInstanceDto demarrerCircuitQualification(UUID piId, String reference) {
        return ouvrir(piId, TYPE_PI, reference);
    }

    public WorkflowInstanceDto demarrerCircuitRevue(UUID piId, String reference) {
        if (!acces.exiger(piId).getStatut().qualifie()) {
            throw Saisie.conflit("Seule une partie intéressée qualifiée se réexamine.");
        }
        return ouvrir(piId, TYPE_PI_REVUE, reference);
    }

    public WorkflowInstanceDto demarrerCircuitConflit(UUID piId, String reference) {
        return ouvrir(piId, TYPE_PI_CONFLIT, reference);
    }

    private WorkflowInstanceDto ouvrir(UUID piId, String type, String reference) {
        PartieInteressee pi = acces.exiger(piId);
        if (pi.isArchive()) {
            throw Saisie.conflit("Cette partie intéressée est archivée : aucun circuit ne s'y ouvre.");
        }
        try {
            var workflow = circuit.circuitAOuvrir(type);
            return circuit.ouvrir(piId, type, workflow.getId(),
                    Saisie.texte(reference) == null ? pi.getReference() : reference, null, null);
        } catch (FeignException.NotFound e) {
            throw Saisie.conflit("Aucun circuit " + type + " n'est configuré : voyez avec l'administrateur.");
        } catch (FeignException.Conflict e) {
            throw Saisie.conflit("Un circuit est déjà en cours sur la fiche " + pi.getReference() + ".");
        } catch (FeignException e) {
            log.error("Circuit {} de la fiche {} non ouvert : {}.", type, pi.getReference(), e.getMessage());
            throw new BusinessException("Le moteur de circuits ne répond pas : rien n'a été enregistré, réessayez.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    /** Une fiche se soumet à la validation une fois évaluée : le valideur n'aurait rien à juger. */
    public void validerEtape(UUID piId, String commentaire) {
        PartieInteressee pi = acces.exiger(piId);
        if (pi.getStatut() == StatutPI.EN_ANALYSE && pi.getPertinence() == null) {
            throw Saisie.conflit("Évaluez la pertinence de cette partie intéressée avant de la soumettre à la validation.");
        }
        WorkflowValidationRequestDto req = commentaire != null
                ? WorkflowValidationRequestDto.builder().comments(commentaire).build()
                : null;
        circuit.valider(piId, req);
    }

    public void rejeterEtape(UUID piId, String motif) {
        acces.exiger(piId);
        WorkflowValidationRequestDto req = WorkflowValidationRequestDto.builder()
                .comments(motif).build();
        circuit.rejeter(piId, req);
    }

    public WorkflowStateDto obtenirEtatCircuit(UUID piId) {
        acces.exiger(piId);
        return circuit.etat(piId);
    }

    public List<ValidationHistoryDto> obtenirHistorique(UUID piId) {
        acces.exiger(piId);
        return circuit.historique(piId);
    }

    public List<UUID> piADecider() {
        return circuit.aDecider(TYPE_PI);
    }

    public Map<UUID, WorkflowStateDto> obtenirEtatsCircuits(List<UUID> piIds) {
        return circuit.etats(piIds);
    }
}
