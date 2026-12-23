package com.qualiapproche.contexte.dto;

import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.contexte.enumeration.FrequenceSuivi;
import com.qualiapproche.contexte.enumeration.MethodeVerification;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.TypeActionEnjeu;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Une action telle que l'écran la montre.
 *
 * @param enjeuIntitule {@code null} si l'enjeu est confidentiel et que le lecteur n'y a pas accès
 * @param manquants     ce qu'il reste à remplir pour qu'elle soit complète (RG-ENJ-153)
 */
public record ActionEnjeuDto(UUID id, String numero, UUID enjeuId, String enjeuReference, String enjeuIntitule, int boucle,
                             String intitule, String description, TypeActionEnjeu typeAction, UUID processusId,
                             String processusLibelle, Priorite priorite, UUID responsableId, String responsableNom,
                             String contributeurs, String designeParNom, LocalDate dateDebutPrevue, LocalDate dateEcheance,
                             LocalDate dateRealisation, int nbReports, int avancement, String ressourcesHumaines,
                             String ressourcesMaterielles, String ressourcesExternes, BigDecimal budgetEstime,
                             BigDecimal budgetConsomme, String critereEfficacite, String valeurCible,
                             MethodeVerification methodeVerification, LocalDate dateVerificationPrevue, String constatEfficacite,
                             String moyensSurveillance, FrequenceSuivi frequenceSuivi, StatutAction statut, String statutLibelle,
                             boolean enRetard, String motifAnnulation, List<String> manquants, List<PreuveDto> preuves) {
}
