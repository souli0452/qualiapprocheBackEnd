package com.qualiapproche.common.utils;

/**
 * Ce qui motive un plan d'action : la source dont il traite.
 *
 * <p>Un plan naissait toujours d'une non-conformité. Le registre des risques en engage aussi — les
 * actions qui réduisent un risque — et les opportunités, puis les audits, suivront. Le module
 * Plans d'action reste unique : seule l'origine varie.</p>
 */
public enum OrigineDuPlan {
    NC,
    RISQUE,
    OPPORTUNITE,
    AUDIT;

    /** L'origine d'un plan qui n'en déclare aucune : la non-conformité, la seule qui existait. */
    public static OrigineDuPlan ouNc(OrigineDuPlan origine) {
        return origine == null ? NC : origine;
    }
}
