package com.qualiapproche.common.messagerie;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;
import java.util.UUID;

/**
 * Un courriel qu'un module demande au moteur de circuit, hors de tout franchissement d'étape : une
 * revue qui s'ouvre, un indicateur hors seuil, une remontée à qualifier.
 *
 * <p>Le module nomme le modèle et les destinataires ; workflow-service rédige. Le texte reste ainsi
 * modifiable depuis l'écran des modèles, comme celui des courriels d'étape.</p>
 *
 * <p>{@link #destinataires} et {@link #copies} sont des désignations séparées par des virgules : un
 * rôle ({@code RISK_MANAGER}) ou une personne nommée par le dossier ({@code @PILOTE} lit
 * {@code piloteId} dans {@link #valeurs}, à défaut dans la {@link DescriptionDuDossier}).</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DemandeDeCourriel {
    /** Code du modèle de courriel. */
    private String modele;
    private String typeRessource;
    private UUID ressourceId;
    private String destinataires;
    private String copies;
    /** Structure où chercher les porteurs d'un rôle ; absente, celle du dossier s'il a un circuit. */
    private String structureId;
    /** Valeurs propres à ce courriel ; elles priment sur la description du dossier. */
    private Map<String, String> valeurs;
}
