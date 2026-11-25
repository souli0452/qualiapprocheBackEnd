package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.utils.ClesReglages;
import com.qualiapproche.common.utils.LogoDeLOrganisation;
import com.qualiapproche.evaluation.client.ParametrageClient;
import com.qualiapproche.storage.ModeleDeDocument;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * L'organisme émetteur, en tête des plans et rapports d'audit exportés (recette du 17 oct. 2026,
 * obs. 17) : nom, logo, adresse et contacts, tels que ses réglages les décrivent.
 *
 * <p>Tolérant de bout en bout : un référentiel injoignable, un réglage vide ou un logo refusé
 * laissent seulement la ligne ou l'image correspondante absente. Un document sans en-tête vaut
 * mieux qu'un export qui échoue. Le logo est chargé par {@link LogoDeLOrganisation}, qui refuse
 * toute adresse interne : l'adresse est un réglage saisi, et c'est le serveur qui la suit.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IdentiteDeLOrganisme {

    private final ParametrageClient parametrage;
    private final LogoDeLOrganisation logo;

    public ModeleDeDocument.EnTete enTete() {
        Map<String, String> reglages;
        try {
            reglages = parametrage.parametresPublics();
        } catch (Exception e) {
            log.warn("Réglages de l'organisation illisibles : le document part sans en-tête d'organisme ({}).",
                    e.getMessage());
            return null;
        }
        if (reglages == null || reglages.isEmpty()) {
            return null;
        }
        String logoDataUri = null;
        try {
            logoDataUri = logo.enDataUri(valeur(reglages, ClesReglages.LOGO_URL));
        } catch (Exception e) {
            log.warn("Logo de l'organisation non chargé : {}", e.getMessage());
        }
        return new ModeleDeDocument.EnTete(valeur(reglages, ClesReglages.ORGANISATION_NOM),
                valeur(reglages, ClesReglages.ADRESSE_POSTALE), valeur(reglages, ClesReglages.CONTACT_EMAIL),
                valeur(reglages, ClesReglages.CONTACT_TELEPHONE), logoDataUri);
    }

    private static String valeur(Map<String, String> reglages, String cle) {
        String v = reglages.get(cle);
        return v == null || v.isBlank() ? null : v.strip();
    }
}
