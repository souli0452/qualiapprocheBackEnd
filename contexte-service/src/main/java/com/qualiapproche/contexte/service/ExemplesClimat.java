package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.dto.ExempleClimatDto;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;

import java.util.List;

/** Les quatre exemples sectoriels livrés avec le module, à copier et à adapter. */
final class ExemplesClimat {

    static final List<ExempleClimatDto> TOUS = List.of(
            new ExempleClimatDto("Entreprise industrielle (agroalimentaire)", NiveauPertinence.PERTINENT,
                    "Pénurie d'eau et chaleur affectant la chaîne du froid ; récoltes irrégulières ; exigences bas carbone des distributeurs.",
                    "Production, Achats, Logistique, Maintenance",
                    "Risque : arrêt de ligne par manque d'eau. Opportunité : récupération de chaleur.",
                    "Consommation d'eau par tonne, jours au-delà de 40 °C, incidents de la chaîne du froid"),
            new ExempleClimatDto("Organisme public (caisse de sécurité sociale)", NiveauPertinence.PERTINENT,
                    "Inondations sur des agences ; coupures d'électricité en saison chaude perturbant les services numériques ; "
                            + "directives nationales de sobriété.",
                    "Accueil des usagers, Système d'information, Patrimoine",
                    "Risque : indisponibilité du centre de données. Opportunité : solaire hybride.",
                    "Heures d'indisponibilité liées à l'énergie, agences fermées pour intempéries"),
            new ExempleClimatDto("Entreprise de services (cabinet de conseil, 12 personnes)", NiveauPertinence.NON_PERTINENT,
                    "Activité intellectuelle, locaux loués, clients ne formulant aucune exigence climatique ; dépendance énergétique "
                            + "couverte par onduleur.",
                    null, null, "Réexamen à 24 mois ou si un client formule une exigence"),
            new ExempleClimatDto("PME de BTP", NiveauPertinence.PERTINENT,
                    "Arrêts de chantier pour intempéries, chaleur et santé des ouvriers, exigences environnementales des marchés publics.",
                    "Réalisation des chantiers, Ressources humaines, Achats",
                    "Risque : retards de chantier. Opportunité : offre de bâtiments bioclimatiques.",
                    "Jours d'arrêt météo, clauses environnementales des appels d'offres"));

    private ExemplesClimat() {
    }
}
