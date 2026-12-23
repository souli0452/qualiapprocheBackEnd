package com.qualiapproche.planification.dto;

import java.util.List;

/** Le résultat d'une période : sa valeur, ses pièces et l'historique de sa saisie et de sa validation. */
public record ResultatDetailDto(ResultatDto resultat, List<PieceDto> pieces, List<JournalDto> historique,
                                /* Toutes les versions de la période, de la première à la dernière demande de rectification. */
                                List<ResultatDto> versions) {
}
