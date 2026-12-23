package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.feign.RelaisDeLUtilisateur;
import com.qualiapproche.planification.client.ContexteClient;
import com.qualiapproche.planification.enumeration.ImportanceContexte;
import com.qualiapproche.planification.enumeration.OrientationEnjeu;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Les enjeux du module Enjeux, que les risques et opportunités citent. Une direction les adopte en
 * basculant sa source ; jusque-là, elle garde la liste importée.
 *
 * <p>Un module injoignable fait échouer la synchronisation : une liste vide passerait pour un
 * registre vidé, et rendrait obsolètes tous les liens de la direction.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ModuleEnjeux implements IFournisseurEnjeux {

    public static final String SOURCE = "MODULE_ENJEUX";

    private final ContexteClient contexte;

    @Override
    public String source() {
        return SOURCE;
    }

    @Override
    public List<EnjeuExterne> listerEnjeux(UUID directionId) {
        try {
            return RelaisDeLUtilisateur.auNomDuService(() -> contexte.publies(directionId)).enjeux().stream()
                    .map(ModuleEnjeux::versExterne).toList();
        } catch (FeignException e) {
            log.error("Registre des enjeux de la direction {} illisible : {}.", directionId, e.getMessage());
            throw new BusinessException("Le module Enjeux ne répond pas : la synchronisation n'a rien changé, réessayez.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    private static EnjeuExterne versExterne(ContexteClient.EnjeuPublie e) {
        return new EnjeuExterne(e.id().toString(), e.libelle(), e.type(), orientation(e.sens()),
                e.pertinent() ? importance(e.priorite()) : ImportanceContexte.FAIBLE, e.archive());
    }

    private static OrientationEnjeu orientation(String sens) {
        return switch (sens == null ? "" : sens) {
            case "FAVORABLE" -> OrientationEnjeu.OPPORTUNITE;
            case "DEFAVORABLE" -> OrientationEnjeu.MENACE;
            default -> OrientationEnjeu.MIXTE;
        };
    }

    private static ImportanceContexte importance(String priorite) {
        return switch (priorite == null ? "" : priorite) {
            case "HAUTE" -> ImportanceContexte.FORTE;
            case "MOYENNE" -> ImportanceContexte.MOYENNE;
            default -> ImportanceContexte.FAIBLE;
        };
    }
}
