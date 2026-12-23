package com.qualiapproche.planification.service;

import com.qualiapproche.common.dto.WorkflowSummaryDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.feign.RelaisDeLUtilisateur;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.DemandeDeCourriel;
import com.qualiapproche.common.messagerie.DescriptionDuDossier;
import com.qualiapproche.common.messagerie.FaitDuDossier;
import com.qualiapproche.planification.client.CircuitClient;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.messagerie.MessageSortant;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Ce que le registre dit au moteur de circuits : ouvrir le circuit d'un risque, déclarer ses
 * faits, désigner son titulaire.
 *
 * <p>Les faits partent par la boîte d'envoi, dans la transaction du geste qui les motive ;
 * l'ouverture et la désignation sont des appels directs, comme pour les résultats de mesure.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CircuitDesRisques {

    static final String FAMILLE = "RISQUE";
    /** La cible du circuit de revue dans la famille ({@code WorkflowDataInitializer.CIBLE_REVUE_RISQUE}). */
    static final String CIBLE_REVUE = "REVUE";

    private final CircuitClient circuit;
    private final BoiteDEnvoi<MessageSortant> boiteDEnvoi;
    private final Clock horloge = Clock.systemUTC();

    /** Ouvre le circuit du risque, à l'étape d'identification, dans la structure de son processus. */
    public void ouvrir(Risque risque) {
        try {
            WorkflowSummaryDto aOuvrir = circuit.circuitAOuvrir(FAMILLE);
            circuit.ouvrir(risque.getId(), FAMILLE, aOuvrir.getId(), risque.getReference(),
                    risque.getProcessusId().toString(), risque.getResponsableId());
        } catch (FeignException.NotFound e) {
            throw new BusinessException("Aucun circuit des risques n'est configuré : voyez avec l'administrateur.",
                    HttpStatus.CONFLICT);
        } catch (FeignException e) {
            log.error("Circuit du risque {} non ouvert : {}.", risque.getReference(), e.getMessage());
            throw new BusinessException("Le moteur de circuits ne répond pas : le risque n'a pas été enregistré, réessayez.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    /**
     * Ouvre une revue du risque : une nouvelle instance du circuit de revue, à la réévaluation, avec
     * le responsable pour titulaire (réponse C10). L'instance précédente est terminée et le reste ;
     * l'historique du moteur garde les deux.
     *
     * <p>Le moteur rend le circuit par défaut quand aucun n'est réservé à la revue : l'ouvrir
     * renverrait le risque à l'identification. La cible rendue est donc vérifiée. Rejouer
     * l'ouverture après un échec est sans effet : le moteur rend l'instance déjà ouverte.</p>
     */
    public void ouvrirLaRevue(Risque risque) {
        try {
            WorkflowSummaryDto aOuvrir = circuit.circuitReserve(FAMILLE, CIBLE_REVUE);
            if (aOuvrir == null || !CIBLE_REVUE.equals(aOuvrir.getCibleId())) {
                throw new BusinessException("Aucun circuit de revue des risques n'est configuré : voyez avec l'administrateur.",
                        HttpStatus.CONFLICT);
            }
            circuit.ouvrir(risque.getId(), FAMILLE, aOuvrir.getId(), risque.getReference(),
                    risque.getProcessusId().toString(), risque.getResponsableId());
        } catch (FeignException.Conflict e) {
            throw new BusinessException("Un circuit est déjà en cours sur le risque " + risque.getReference()
                    + " : il ne peut pas être rouvert.", HttpStatus.CONFLICT);
        } catch (FeignException e) {
            log.error("Revue du risque {} non ouverte : {}.", risque.getReference(), e.getMessage());
            throw new BusinessException("Le moteur de circuits ne répond pas : le risque n'a pas été rouvert, réessayez.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    /** Un fait sur le dossier, daté : le moteur ignore une déclaration plus ancienne que la sienne. */
    public void declarer(UUID risqueId, String fait, boolean etabli) {
        boiteDEnvoi.deposer(AdressesMessagerie.FAITS_DES_DOSSIERS, AdressesMessagerie.TYPE_FAIT_DU_DOSSIER,
                FaitDuDossier.builder().ressourceId(risqueId).fait(fait).etabli(etabli)
                        .declareLe(Instant.now(horloge)).build());
    }

    /** Ce que les courriels du circuit disent du dossier : la description entière, qui remplace la précédente. */
    public void decrire(UUID risqueId, Map<String, String> valeurs) {
        boiteDEnvoi.deposer(AdressesMessagerie.DESCRIPTIONS_DES_DOSSIERS, AdressesMessagerie.TYPE_DESCRIPTION_DU_DOSSIER,
                DescriptionDuDossier.builder().ressourceId(risqueId).valeurs(valeurs)
                        .decriteLe(Instant.now(horloge)).build());
    }

    /** Annonce la revue : l'ouverture d'un circuit ne franchit aucune étape, le moteur n'en dit rien (M8). */
    public void annoncerLaRevue(UUID risqueId, String motif) {
        demanderUnCourriel(risqueId, "risqueRevue", "@RESPONSABLE", motif);
    }

    /** Prévient d'un indicateur hors seuil (M5b). */
    public void alerterSurIndicateur(UUID risqueId, String constat) {
        demanderUnCourriel(risqueId, "risqueAlerteIndicateur", "@PILOTE,@RESPONSABLE", constat);
    }

    private void demanderUnCourriel(UUID risqueId, String modele, String destinataires, String observation) {
        boiteDEnvoi.deposer(AdressesMessagerie.DEMANDES_DE_COURRIEL, AdressesMessagerie.TYPE_DEMANDE_DE_COURRIEL,
                DemandeDeCourriel.builder().modele(modele).typeRessource(FAMILLE).ressourceId(risqueId)
                        .destinataires(destinataires).copies("RISK_MANAGER")
                        .valeurs(Map.of("observation", observation)).build());
    }

    /**
     * Désigne la personne qui répond de l'étape. Un échec ne défait pas la mise à jour de la fiche :
     * il est signalé, et l'étape reste à l'ancien titulaire jusqu'à la prochaine désignation.
     */
    public boolean designerTitulaire(UUID risqueId, String titulaireId) {
        try {
            RelaisDeLUtilisateur.auNomDuService(() -> {
                circuit.designerTitulaire(risqueId, titulaireId);
                return null;
            });
            return true;
        } catch (RuntimeException e) {
            log.error("Titulaire du risque {} non désigné ({}) : {}.", risqueId, titulaireId, e.getMessage());
            return false;
        }
    }
}
