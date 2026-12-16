package com.qualiapproche.planification.risque;

/** Les chemins du module Risques, sous {@code /planification-service} côté gateway. */
public final class UrlsRisques {

    public static final String RISQUES = "/api/v1/risques";
    public static final String REGLAGES = RISQUES + "/reglages";
    public static final String LISTES = RISQUES + "/listes";

    private UrlsRisques() {
    }
}
