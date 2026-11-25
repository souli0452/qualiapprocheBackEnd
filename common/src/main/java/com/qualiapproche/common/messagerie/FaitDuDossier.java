package com.qualiapproche.common.messagerie;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

/**
 * Un fait qu'un module déclare au moteur sur l'un de ses dossiers — « plans soldés » — et dont
 * une condition de transition dépend.
 *
 * <p>Perdu, il laissait la transition fermée sans que personne le sache. Par le courtier, il est
 * garanti. Mais le courtier peut livrer dans le désordre — plusieurs consommateurs, relivraisons
 * retardées : {@link #declareLe} permet au moteur d'ignorer une déclaration plus ancienne que
 * celle qu'il a déjà appliquée, sans quoi un « établi » attardé effacerait un « retiré » récent.</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FaitDuDossier {
    private UUID ressourceId;
    private String fait;
    private boolean etabli;
    /** L'instant de la déclaration chez le module, qui fait foi pour l'ordre. */
    private Instant declareLe;
}
