package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.DemandeDeCourriel;
import com.qualiapproche.common.messagerie.DescriptionDuDossier;
import com.qualiapproche.evaluation.client.CircuitClient;
import com.qualiapproche.evaluation.dto.CircuitDto;
import com.qualiapproche.evaluation.dto.EtapeDuCircuitDto;
import com.qualiapproche.evaluation.messagerie.MessageSortant;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Les circuits de validation du module, tenus par le moteur commun (workflow-service).
 *
 * <p>Qui vérifie et qui approuve se règle dans l'éditeur de circuits, une fois pour toutes : le
 * module ne connaît que ses trois familles, et lit les étapes pour les montrer d'avance.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CircuitsDeLAudit {

    public static final String PROGRAMME = "PROGRAMME_AUDIT";
    public static final String MODIFICATION = "MODIFICATION_PROGRAMME";
    public static final String RAPPORT = "RAPPORT_AUDIT";

    private final CircuitClient moteur;
    private final BoiteDEnvoi<MessageSortant> boiteDEnvoi;

    /** Les étapes en vigueur d'une famille, dans l'ordre : connues dès la planification. */
    public List<EtapeDuCircuitDto> etapes(String famille) {
        return etapes(enVigueur(famille));
    }

    /**
     * Ouvre le circuit d'un dossier et prévient qui décide à sa première étape : le moteur n'écrit
     * qu'aux franchissements, et l'ouverture n'en est pas un.
     *
     * @param description ce que les courriels du circuit diront du dossier
     * @return le nom de la première étape
     */
    public String soumettre(UUID dossierId, String famille, String reference, UUID structureId, Map<String, String> description) {
        CircuitDto circuit = enVigueur(famille);
        List<EtapeDuCircuitDto> etapes = etapes(circuit);
        if (etapes.isEmpty()) {
            throw nonConfigure(famille);
        }
        try {
            moteur.ouvrir(dossierId, famille, circuit.getId(), reference, structureId.toString());
        } catch (FeignException e) {
            throw injoignable(famille, e);
        }
        boiteDEnvoi.deposer(AdressesMessagerie.DESCRIPTIONS_DES_DOSSIERS, AdressesMessagerie.TYPE_DESCRIPTION_DU_DOSSIER,
                DescriptionDuDossier.builder().ressourceId(dossierId).valeurs(description).decriteLe(Instant.now()).build());
        EtapeDuCircuitDto premiere = etapes.get(0);
        if (premiere.getEmailTemplateCode() != null && premiere.getResponsableRole() != null) {
            Map<String, String> valeurs = new java.util.HashMap<>(description);
            valeurs.put("reference", reference);
            boiteDEnvoi.deposer(AdressesMessagerie.DEMANDES_DE_COURRIEL, AdressesMessagerie.TYPE_DEMANDE_DE_COURRIEL,
                    DemandeDeCourriel.builder().modele(premiere.getEmailTemplateCode()).typeRessource(famille)
                            .ressourceId(dossierId).destinataires(premiere.getResponsableRole())
                            .structureId(structureId.toString()).valeurs(valeurs).build());
        }
        return premiere.getNomEtape();
    }

    private CircuitDto enVigueur(String famille) {
        try {
            return moteur.circuitAOuvrir(famille);
        } catch (FeignException.NotFound e) {
            throw nonConfigure(famille);
        } catch (FeignException e) {
            throw injoignable(famille, e);
        }
    }

    private static List<EtapeDuCircuitDto> etapes(CircuitDto circuit) {
        return circuit == null || circuit.getSteps() == null ? List.of()
                : circuit.getSteps().stream().sorted(Comparator.comparingInt(EtapeDuCircuitDto::getStepOrder)).toList();
    }

    private static BusinessException nonConfigure(String famille) {
        return new BusinessException("Aucun circuit de validation n'est réglé pour « " + famille
                + " » : voyez avec l'administrateur.", HttpStatus.CONFLICT);
    }

    private static BusinessException injoignable(String famille, FeignException e) {
        log.error("Moteur de circuit, famille {} : {}", famille, e.getMessage());
        return new BusinessException("Le moteur de validation ne répond pas : rien n'a été envoyé, réessayez.",
                HttpStatus.SERVICE_UNAVAILABLE);
    }
}
