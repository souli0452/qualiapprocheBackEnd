package com.qualiapproche.common.utils;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.exception.BusinessException;
import org.springframework.http.HttpStatus;

import java.util.UUID;

/**
 * Qui lit ce qui se passe dans un processus, depuis le pilotage (planification-service) :
 *
 * <ul>
 *   <li>un <b>service</b> (compte de service Keycloak) — la ronde nocturne des alertes de pilotage ;</li>
 *   <li>la <b>portée « toutes structures »</b> — responsable qualité, direction ;</li>
 *   <li>un membre de la <b>structure du processus</b> — son pilote, son copilote.</li>
 * </ul>
 *
 * <p>Le droit de lire le module (NC, plans, audits, demandes) reste vérifié par l'annotation du
 * contrôleur ; ceci n'en borne que le périmètre. Un processus hors de ce périmètre est déclaré
 * introuvable.</p>
 */
public final class AccesAuProcessus {

    private AccesAuProcessus() {
    }

    public static void exiger(UUID structureId, PermissionChecker perm) {
        if (perm.appelDeService() || perm.detient(PermissionsPortee.TOUTES_STRUCTURES)) {
            return;
        }
        String sienne = SecurityUtils.getCurrentUserStructureId();
        if (sienne == null || !sienne.equals(structureId.toString())) {
            throw new BusinessException("Aucun processus ne porte cet identifiant : " + structureId, HttpStatus.NOT_FOUND);
        }
    }
}
