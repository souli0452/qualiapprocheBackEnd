package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** Comment l'organisme répond à un enjeu pertinent (RG-ENJ-150). */
public enum StrategieReponse implements Libelle {
    EXPLOITER("Exploiter", SensInfluence.FAVORABLE),
    RENFORCER("Renforcer / consolider", SensInfluence.FAVORABLE),
    ATTENUER("Atténuer / maîtriser", SensInfluence.DEFAVORABLE),
    S_ADAPTER("S'adapter", SensInfluence.DEFAVORABLE),
    /** Aucune action : l'enjeu passe sous surveillance dès sa validation. */
    SURVEILLER("Surveiller seulement", null);

    private final String libelle;
    private final SensInfluence sensAttendu;

    StrategieReponse(String libelle, SensInfluence sensAttendu) {
        this.libelle = libelle;
        this.sensAttendu = sensAttendu;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    /** Un écart reste possible, mais se justifie (RG-ENJ-152). Un enjeu mixte admet toutes les stratégies. */
    public boolean convientA(SensInfluence sens) {
        return sensAttendu == null || sens == null || sens == SensInfluence.MIXTE || sens == sensAttendu;
    }
}
