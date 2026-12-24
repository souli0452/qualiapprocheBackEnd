package com.qualiapproche.contexte.service;

import com.qualiapproche.common.dto.WorkflowSummaryDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.feign.RelaisDeLUtilisateur;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.DemandeDeCourriel;
import com.qualiapproche.common.messagerie.DescriptionDuDossier;
import com.qualiapproche.common.messagerie.EnjeuModifie;
import com.qualiapproche.common.messagerie.FaitDuDossier;
import com.qualiapproche.common.messagerie.RessourceSupprimee;
import com.qualiapproche.contexte.client.CircuitClient;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.enumeration.TypeRevue;
import com.qualiapproche.contexte.messagerie.MessageSortant;
import com.qualiapproche.contexte.utils.Saisie;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Ce que le registre dit au moteur de circuits : ouvrir le circuit d'un enjeu, déclarer ses faits,
 * le décrire, désigner son titulaire.
 *
 * <p>Faits et descriptions partent par la boîte d'envoi, dans la transaction du geste qui les
 * motive ; l'ouverture et la désignation sont des appels directs, comme au module Risques.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CircuitDesEnjeux {

    static final String FAMILLE = "ENJEU";
    /** La cible du circuit de revue dans la famille ({@code WorkflowDataInitializer.CIBLE_REVUE_ENJEU}). */
    static final String CIBLE_REVUE = "REVUE";

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CircuitClient circuit;
    private final BoiteDEnvoi<MessageSortant> boiteDEnvoi;
    private final Clock horloge = Clock.systemUTC();

    /** Ouvre le circuit à l'identification. Un enjeu regarde tout l'organisme : la structure est sa direction. */
    public void ouvrir(Enjeu enjeu) {
        try {
            WorkflowSummaryDto aOuvrir = circuit.circuitAOuvrir(FAMILLE);
            circuit.ouvrir(enjeu.getId(), FAMILLE, aOuvrir.getId(), enjeu.getReference(),
                    enjeu.getDirectionId().toString(), enjeu.getResponsableId());
        } catch (FeignException.NotFound e) {
            throw Saisie.conflit("Aucun circuit des enjeux n'est configuré : voyez avec l'administrateur.");
        } catch (FeignException e) {
            log.error("Circuit de l'enjeu {} non ouvert : {}.", enjeu.getReference(), e.getMessage());
            throw new BusinessException("Le moteur de circuits ne répond pas : l'enjeu n'a pas été enregistré, réessayez.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    /**
     * Ouvre une revue : une nouvelle instance, du circuit réservé à la revue, au nom du responsable.
     * L'instance précédente est terminée et le reste ; l'historique du moteur garde les deux.
     *
     * <p>Le moteur rend le circuit par défaut quand aucun n'est réservé : l'ouvrir renverrait l'enjeu
     * à l'identification. La cible rendue est donc vérifiée. Rejouer est sans effet.</p>
     */
    void ouvrirLaRevue(Enjeu enjeu) {
        try {
            RelaisDeLUtilisateur.auNomDuService(() -> {
                WorkflowSummaryDto aOuvrir = circuit.circuitReserve(FAMILLE, CIBLE_REVUE);
                if (aOuvrir == null || !CIBLE_REVUE.equals(aOuvrir.getCibleId())) {
                    throw Saisie.conflit("Aucun circuit de revue des enjeux n'est configuré : voyez avec l'administrateur.");
                }
                return circuit.ouvrirAuNomDe(enjeu.getId(), FAMILLE, aOuvrir.getId(), enjeu.getReference(),
                        enjeu.getDirectionId().toString(), enjeu.getResponsableId(), enjeu.getResponsableId());
            });
        } catch (FeignException.Conflict e) {
            throw Saisie.conflit("Un circuit est déjà en cours sur l'enjeu " + enjeu.getReference() + " : sa revue ne peut pas s'ouvrir.");
        } catch (FeignException e) {
            log.error("Revue de l'enjeu {} non ouverte : {}.", enjeu.getReference(), e.getMessage());
            throw new BusinessException("Le moteur de circuits ne répond pas : la revue n'a pas été ouverte, réessayez.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    /** Annonce la revue (E5, E8) : l'ouverture d'un circuit ne franchit aucune étape, le moteur n'en dit rien. */
    void annoncerLaRevue(UUID enjeuId, TypeRevue type, String motif) {
        if (type == TypeRevue.EVENEMENTIELLE) {
            demanderUnCourriel(enjeuId, "enjeuChangementSignificatif", "@RESPONSABLE,RESPONSABLE_QUALITE", "RISK_MANAGER", motif);
        } else {
            demanderUnCourriel(enjeuId, "enjeuAReexaminer", "@RESPONSABLE", "RESPONSABLE_QUALITE", motif);
        }
    }

    /** Prévient que la revue approche (R1). */
    public void rappelerLaRevue(Enjeu enjeu, String constat) {
        demanderUnCourriel(enjeu.getId(), "enjeuRevueProche", "@RESPONSABLE", "@SURVEILLANT",
                Map.of("observation", constat, "dateProchaineRevue", enjeu.getDateProchaineRevue().format(JOUR)));
    }

    /** Dit au moteur les faits qui ont changé depuis la dernière déclaration, et rend ceux qui sont établis. */
    void declarer(UUID enjeuId, Set<FaitsDeLEnjeu> avant, Set<FaitsDeLEnjeu> apres) {
        for (FaitsDeLEnjeu fait : FaitsDeLEnjeu.values()) {
            if (avant.contains(fait) != apres.contains(fait)) {
                boiteDEnvoi.deposer(AdressesMessagerie.FAITS_DES_DOSSIERS, AdressesMessagerie.TYPE_FAIT_DU_DOSSIER,
                        FaitDuDossier.builder().ressourceId(enjeuId).fait(fait.name()).etabli(apres.contains(fait))
                                .declareLe(Instant.now(horloge)).build());
            }
        }
    }

    /** Ce que les courriels du circuit disent du dossier : la description entière, qui remplace la précédente. */
    void decrire(UUID enjeuId, Map<String, String> valeurs) {
        boiteDEnvoi.deposer(AdressesMessagerie.DESCRIPTIONS_DES_DOSSIERS, AdressesMessagerie.TYPE_DESCRIPTION_DU_DOSSIER,
                DescriptionDuDossier.builder().ressourceId(enjeuId).valeurs(valeurs).decriteLe(Instant.now(horloge)).build());
    }

    /** Un courriel hors de tout franchissement d'étape ; le moteur le rédige d'après la description de l'enjeu. */
    void demanderUnCourriel(UUID enjeuId, String modele, String destinataires, String copies, String observation) {
        demanderUnCourriel(enjeuId, modele, destinataires, copies, Map.of("observation", observation));
    }

    private void demanderUnCourriel(UUID enjeuId, String modele, String destinataires, String copies, Map<String, String> valeurs) {
        boiteDEnvoi.deposer(AdressesMessagerie.DEMANDES_DE_COURRIEL, AdressesMessagerie.TYPE_DEMANDE_DE_COURRIEL,
                DemandeDeCourriel.builder().modele(modele).typeRessource(FAMILLE).ressourceId(enjeuId)
                        .destinataires(destinataires).copies(copies).valeurs(valeurs).build());
    }

    /** Le dossier n'existe plus : le moteur en efface le circuit. */
    void oublier(UUID enjeuId) {
        boiteDEnvoi.deposer(AdressesMessagerie.RESSOURCES_SUPPRIMEES, AdressesMessagerie.TYPE_RESSOURCE_SUPPRIMEE,
                RessourceSupprimee.builder().ressourceId(enjeuId).build());
    }

    /** Annonce aux modules qui citent les enjeux que le registre validé de la direction a changé (RG-ENJ-075). */
    void annoncerLaModification(Enjeu enjeu) {
        boiteDEnvoi.deposer(AdressesMessagerie.ENJEUX_MODIFIES, AdressesMessagerie.TYPE_ENJEU_MODIFIE,
                EnjeuModifie.builder().enjeuId(enjeu.getId()).directionId(enjeu.getDirectionId()).build());
    }

    /**
     * Désigne la personne qui répond de l'étape. Un échec annule la modification : une fiche au nom
     * de l'un dont le circuit attend l'autre laisserait l'évaluation à celui qu'on vient d'écarter.
     */
    void designerTitulaire(UUID enjeuId, String titulaireId) {
        try {
            RelaisDeLUtilisateur.auNomDuService(() -> {
                circuit.designerTitulaire(enjeuId, titulaireId);
                return null;
            });
        } catch (FeignException e) {
            log.error("Titulaire de l'enjeu {} non désigné : {}.", enjeuId, e.getMessage());
            throw new BusinessException("Le moteur de circuits ne répond pas : le responsable n'a pas été changé, réessayez.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
    }
}
