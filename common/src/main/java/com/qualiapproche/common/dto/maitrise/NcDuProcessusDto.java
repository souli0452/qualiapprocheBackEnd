package com.qualiapproche.common.dto.maitrise;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Une non-conformité du processus, telle que le pilotage la lit (onglet « Non-conformités », alerte AL-04).
 *
 * @param derniereEvolution la dernière modification du dossier : faute de date d'étape, c'est elle qui
 *                          dit depuis quand il n'a pas bougé
 */
public record NcDuProcessusDto(UUID id, String numeroReference, String resume, String niveauLibelle, String typeLibelle,
                               String etatTraitement, String statut, String etape, LocalDate dateDeclaration,
                               LocalDateTime derniereEvolution, boolean close) {
}
