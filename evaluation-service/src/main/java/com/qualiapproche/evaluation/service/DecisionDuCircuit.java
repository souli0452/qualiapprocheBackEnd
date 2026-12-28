package com.qualiapproche.evaluation.service;

/**
 * Ce que le moteur de circuit rapporte d'une décision.
 *
 * @param issue       {@code EN_COURS}, {@code APPROVED}, {@code REJECTED} ou {@code CLOSED}
 * @param etape       l'étape atteinte, quand le circuit continue
 * @param nature      {@code APPROUVE}, {@code REJETE}... : la nature de l'action choisie
 * @param commentaire le motif ou l'observation, vide si rien n'a été écrit
 */
public record DecisionDuCircuit(String issue, String etape, String nature, String commentaire, String auteurId, String auteurNom) {

    public boolean approuve() {
        return "APPROVED".equalsIgnoreCase(issue);
    }

    public boolean termine() {
        return issue != null && !"EN_COURS".equalsIgnoreCase(issue);
    }

    /** L'action choisie fait-elle avancer le dossier ? Un retour à l'étape précédente, non. */
    public boolean favorable() {
        return !"REJETE".equalsIgnoreCase(nature) && !"REJECTED".equalsIgnoreCase(issue);
    }
}
