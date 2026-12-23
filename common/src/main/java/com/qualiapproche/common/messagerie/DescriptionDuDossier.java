package com.qualiapproche.common.messagerie;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Ce qu'un module dit de l'un de ses dossiers au moteur de circuit, pour les courriels : son
 * intitulé, son processus, sa criticité, les personnes qui en répondent.
 *
 * <p>Le moteur ne connaît d'un dossier que sa référence. Les valeurs deviennent des variables de
 * modèle ({@code {intitule}}) ; celles dont le nom finit par {@code Id} ({@code piloteId}) désignent
 * une personne, qu'un circuit peut prévenir par {@code @PILOTE}.</p>
 *
 * <p>Chaque message porte la description <b>entière</b> et remplace la précédente ; {@link #decriteLe}
 * permet d'écarter une description attardée, que le courtier livrerait après une plus récente.</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DescriptionDuDossier {
    private UUID ressourceId;
    private Map<String, String> valeurs;
    /** L'instant de la description chez le module, qui fait foi pour l'ordre. */
    private Instant decriteLe;
}
