package com.qualiapproche.workflow.config;

import com.qualiapproche.workflow.model.EmailTemplate;
import com.qualiapproche.workflow.repository.EmailTemplateRepository;
import com.qualiapproche.workflow.service.ContenusLivres;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StreamUtils;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class EmailTemplateDataInitializer implements CommandLineRunner {

    private final EmailTemplateRepository emailTemplateRepository;
    private final ContenusLivres contenusLivres;

    /**
     * Réécrit en base les gabarits livrés, au lieu de se contenter d'ajouter les manquants.
     *
     * <p>Une refonte des gabarits livrés n'atteint pas une installation déjà démarrée : les corps
     * vivent en base dès le premier lancement, et l'insertion seule ne les touche plus. Sans ce
     * drapeau, il faudrait rejouer une quinzaine de {@code PUT} à la main pour porter une nouvelle
     * version en production.</p>
     *
     * <p>Désactivé par défaut, et c'est délibéré : l'activer écrase les gabarits retouchés depuis
     * l'écran d'administration, sans possibilité de les retrouver. Il s'agit d'un geste
     * d'exploitation — on l'active le temps d'un redémarrage, puis on le remet à {@code false}.
     * Laissé actif, il rétablirait la version livrée à <b>chaque</b> démarrage, défaisant en
     * silence le travail de l'administrateur ; d'où la trace en {@code WARN} à chaque réécriture.</p>
     */
    @Value("${workflow.gabarits-courriel.rafraichir-au-demarrage:false}")
    private boolean rafraichirAuDemarrage;

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        // Rapprochement par code, insertion seule.
        //
        // La condition portait sur le nombre total de modèles : dès qu'un seul existait, aucun
        // des modèles livrés ensuite n'atteignait plus la base — une notification restait alors
        // sans gabarit, et partait telle quelle. Un modèle retouché depuis l'écran n'est pas
        // davantage réécrit, sauf demande explicite : le corps de l'e-mail appartient à qui l'a
        // rédigé.
        initializeTemplates();
    }

    /** Le modèle livré sous ce code — objet et description —, ou rien. */
    public static Optional<TemplateDef> definition(String code) {
        return DEFINITIONS.stream().filter(d -> d.code.equals(code)).findFirst();
    }

    /** Les codes de tous les modèles livrés. */
    public static java.util.List<String> codesLivres() {
        return DEFINITIONS.stream().map(TemplateDef::code).toList();
    }

    /** Le corps HTML livré sous ce code ({@code templates/<code>.html}), ou rien. */
    public static Optional<String> corpsLivre(String code) {
        ClassPathResource resource = new ClassPathResource("templates/" + code + ".html");
        if (!resource.exists()) {
            return Optional.empty();
        }
        try {
            return Optional.of(StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8));
        } catch (java.io.IOException e) {
            log.error("Gabarit livré « {} » illisible : {}", code, e.getMessage());
            return Optional.empty();
        }
    }

    // {numeroNc} dans l'objet : la même syntaxe {variable} que le corps, substituée à l'envoi.
    // Une référence absente s'efface avec son séparateur — l'objet reste propre.
    private static final List<TemplateDef> DEFINITIONS = List.of(
            // Un gabarit par étape du circuit des non-conformités, et un par étape du circuit d'une
            // action corrective. Une poignée de modèles génériques servait jusqu'ici l'ensemble du
            // parcours, et disait donc à peu près n'importe quoi : l'agent dont la déclaration
            // revenait pour correction recevait « Nouvelle non-conformité imputée ». Chacun dit
            // maintenant à son destinataire ce qu'on attend précisément de lui, et ce qui vient de
            // se passer.
            new TemplateDef("ncRecue", "Nouvelle non-conformité soumise à votre processus – {numeroNc}",
                    "Étape 1 — soumission par un agent, au pilote du processus concerné"),
            new TemplateDef("ncAApprecier", "Non-conformité en attente de votre appréciation – {numeroNc}",
                    "Étape 2 — validation du pilote, au responsable qualité"),
            new TemplateDef("ncTransmise", "Non-conformité transmise à votre processus pour traitement – {numeroNc}",
                    "Étape 3 — orientation par le responsable qualité, au processus destinataire"),
            new TemplateDef("ncImputee", "Non-conformité qui vous est imputée – plan d'action attendu – {numeroNc}",
                    "Étape 4 — imputation, à la personne chargée du traitement"),
            new TemplateDef("ncPlanAValider", "Plan d'action soumis à votre validation – {numeroNc}",
                    "Étape 5 — soumission du plan d'action, au supérieur hiérarchique"),
            new TemplateDef("ncPlanAContresigner", "Plan d'action en attente de votre approbation – {numeroNc}",
                    "Contre-validation qualité du plan d'action"),
            new TemplateDef("ncAClore", "Actions réalisées et vérifiées – clôture à envisager – {numeroNc}",
                    "Étape 8 — actions soldées, au responsable qualité"),
            new TemplateDef("ncCloturee", "Non-conformité clôturée – {numeroNc}",
                    "Étape 9 — clôture, au pilote du processus soumissionnaire"),
            new TemplateDef("ncRenvoyeeAuDeclarant", "Non-conformité à corriger – {numeroNc}",
                    "Dossier renvoyé à son auteur pour correction"),
            new TemplateDef("actionAMener", "Action à mettre en œuvre – plan d'action validé – {numeroNc}",
                    "Étape 6 — action confiée à son responsable"),
            new TemplateDef("actionAVerifier", "Action mise en œuvre – vérification requise – {numeroNc}",
                    "Étape 7 — réalisation à constater par le pilote"),
            new TemplateDef("actionEfficaciteAMesurer", "Action réalisée – efficacité à mesurer – {numeroNc}",
                    "Efficacité à confronter au critère fixé, par le responsable qualité"),
            new TemplateDef("actionSoldee", "Action reconnue efficace et soldée – {numeroNc}",
                    "Fin de parcours d'une action corrective"),

            // Un gabarit par étape des deux circuits documentaires — le document lui-même, et les
            // demandes de modification ou de suppression qui le visent une fois en vigueur. Ils
            // empruntaient jusqu'ici les modèles génériques des non-conformités : le rédacteur d'une
            // procédure recevait « Nouvelle Non-Conformité imputée », et le responsable qualité à qui
            // un document était transmis pour approbation, « Validation attendue - Non-Conformité ».
            // La référence du document — {reference} — remplace {numeroNc}, qui n'a jamais rien
            // désigné ici.
            new TemplateDef("documentAVerifier", "Document à vérifier – {reference}",
                    "Circuit documentaire, étape 2 — document déposé, au pilote du processus"),
            new TemplateDef("documentAApprouver", "Document à approuver et mettre en vigueur – {reference}",
                    "Circuit documentaire, étape 3 — document vérifié, au responsable qualité"),
            new TemplateDef("documentRenvoyeAuRedacteur", "Document à corriger – {reference}",
                    "Circuit documentaire — document retourné à son rédacteur"),
            new TemplateDef("demandeAInstruire", "Demande sur document à instruire – {reference}",
                    "Demande sur document, étape 2 — au responsable qualité"),
            new TemplateDef("demandeRetenue", "Demande retenue – décision attendue – {reference}",
                    "Demande sur document, étape 3 — suite à donner"),
            new TemplateDef("demandeRenvoyeeAuDemandeur", "Demande à reprendre – {reference}",
                    "Demande sur document — renvoyée à son auteur"),
            new TemplateDef("resultatAValider", "Résultat de mesure à valider – {reference}",
                    "Pilotage des processus — résultat d'indicateur soumis, au pilote du processus"),

            // Le module Audit : programme annuel, demandes de modification, rapports.
            new TemplateDef("programmeAuditAApprouver", "[QualiSira] Programme d'audit à approuver – {reference}",
                    "Programme annuel soumis, à qui l'approuve"),
            new TemplateDef("programmeAuditApprouve", "[QualiSira] Programme d'audit approuvé – {reference}",
                    "Programme approuvé, à qui l'a soumis"),
            new TemplateDef("programmeAuditRenvoye", "[QualiSira] Programme d'audit à reprendre – {reference}",
                    "Programme renvoyé avec observations, à qui l'a soumis"),
            new TemplateDef("modificationProgrammeAApprouver", "[QualiSira] Modification du programme d'audit à approuver – {reference}",
                    "Demande de modification, à qui l'approuve"),
            new TemplateDef("modificationProgrammeApprouvee", "[QualiSira] Modification du programme d'audit approuvée – {reference}",
                    "Modification approuvée, à qui l'a demandée"),
            new TemplateDef("modificationProgrammeRefusee", "[QualiSira] Modification du programme d'audit refusée – {reference}",
                    "Modification refusée, à qui l'a demandée"),
            new TemplateDef("rapportAuditAVerifier", "[QualiSira] Rapport d'audit à vérifier – {reference}",
                    "Rapport soumis, à qui le vérifie"),
            new TemplateDef("rapportAuditAApprouver", "[QualiSira] Rapport d'audit à approuver – {reference}",
                    "Rapport vérifié, à qui l'approuve"),
            new TemplateDef("rapportAuditApprouve", "[QualiSira] Rapport d'audit approuvé et diffusé – {reference}",
                    "Rapport approuvé, à qui l'a soumis"),
            new TemplateDef("rapportAuditRenvoye", "[QualiSira] Rapport d'audit à corriger – {reference}",
                    "Rapport renvoyé, à qui l'a soumis"),

            // Un gabarit par étape du circuit par défaut d'un risque (module Risques et opportunités).
            new TemplateDef("risqueAIdentifier", "[QualiSira] Risque à compléter et soumettre – {reference} : {intitule}",
                    "M0 — brouillon à compléter, au déclarant"),
            new TemplateDef("risqueAAnalyser", "[QualiSira] Nouveau risque à analyser – {reference} : {intitule}",
                    "M1 — risque soumis, à son responsable"),
            new TemplateDef("risqueAValider", "[QualiSira] Risque à valider – {reference} : {intitule} ({niveauCriticite})",
                    "M2 — analyse terminée, au responsable qualité"),
            new TemplateDef("risqueAArbitrer", "[QualiSira] Décision de la direction requise – {reference} : {intitule} ({niveauCriticite})",
                    "M3d — risque hors appétence, à la direction"),
            new TemplateDef("risqueATraiter", "[QualiSira] Risque validé – {reference} : {intitule} (passage en traitement)",
                    "M3a — traitement validé, au responsable du risque"),
            new TemplateDef("risqueASuivre", "[QualiSira] Suivi à réaliser – {reference} : {intitule}",
                    "M4b — actions réalisées, au pilote du processus"),
            new TemplateDef("risqueAReevaluer", "[QualiSira] Réévaluation demandée – {reference} : {intitule}",
                    "M5 — suivi terminé, au responsable du risque"),
            new TemplateDef("risqueACloturer", "[QualiSira] Clôture proposée – {reference} : {intitule}",
                    "M6a — risque maîtrisé, au gestionnaire des risques"),
            new TemplateDef("risqueRejete", "[QualiSira] Risque non retenu – {reference} : {intitule}",
                    "M3c — risque rejeté, à son déclarant"),
            new TemplateDef("risqueAccepte", "[QualiSira] Risque accepté – {reference} : {intitule} (sous surveillance)",
                    "M3a — risque accepté sans traitement, à son responsable"),
            new TemplateDef("risqueSousSurveillance", "[QualiSira] Risque maîtrisé – {reference} : {intitule}",
                    "M7a — risque mis sous surveillance, à son responsable"),
            new TemplateDef("risqueClos", "[QualiSira] Risque clôturé – {reference} : {intitule}",
                    "M7b — clôture définitive, aux acteurs du risque"),

            new TemplateDef("risqueACompleter", "[QualiSira] Complément demandé – {reference} : {intitule}",
                    "M3b — analyse retournée, au responsable du risque"),
            new TemplateDef("risqueAlerteIndicateur", "[QualiSira] ALERTE : indicateur hors seuil – {reference} : {intitule}",
                    "M5b — indicateur hors seuil, au pilote et au responsable"),
            new TemplateDef("risqueCibleNonAtteinte", "[QualiSira] Cible non atteinte – {reference} : {intitule} (nouvelles actions nécessaires)",
                    "M6b — cible non atteinte, au responsable du risque"),
            new TemplateDef("risqueClotureRefusee", "[QualiSira] Clôture refusée – {reference} : {intitule}",
                    "M7c — clôture refusée, au responsable du risque"),
            new TemplateDef("risqueRevue", "[QualiSira] Revue du risque – {reference} : {intitule}",
                    "M8 — revue à échéance ou réouverture, au responsable du risque"),
            new TemplateDef("risqueSurvenu", "[QualiSira] Le risque s'est produit – {reference} : {intitule}",
                    "Risque survenu pendant le suivi, à son responsable"),
            new TemplateDef("risqueAReanalyser", "[QualiSira] Nouvelle analyse demandée – {reference} : {intitule}",
                    "Risque qui a changé, à analyser de nouveau par son responsable"),
            new TemplateDef("remonteeAQualifier", "[QualiSira] Proposition de {typeRemontee} issue de la NC {referenceNc}",
                    "M9 — proposition née d'une non-conformité, au gestionnaire des risques"),
            new TemplateDef("remonteeTraitee", "[QualiSira] Suite donnée à votre proposition – NC {referenceNc}",
                    "M10 — proposition traitée, à son déclarant"),

            new TemplateDef("risqueAReaffecter", "[QualiSira] Réaffectation nécessaire – {reference} : {intitule}",
                    "M2b — responsabilité refusée, au responsable qualité"),
            new TemplateDef("opportuniteAReexaminer", "[QualiSira] Opportunité à réexaminer – {reference} : {intitule}",
                    "M8 — date de réexamen atteinte, à la direction"),


            new TemplateDef("enjeuAIdentifier", "[QualiSira] Enjeu à compléter et soumettre – {reference} : {intitule}",
                    "Brouillon à compléter, au déclarant"),
            new TemplateDef("enjeuAEvaluer", "[QualiSira] Enjeu à évaluer – {reference} : {intitule}",
                    "E1 — enjeu soumis, à son responsable"),
            new TemplateDef("enjeuAReaffecter", "[QualiSira] Réaffectation nécessaire – {reference} : {intitule}",
                    "E2b — responsabilité refusée, au responsable qualité"),
            new TemplateDef("enjeuAValider", "[QualiSira] Enjeu à valider – {reference} : {intitule}",
                    "E2 — évaluation terminée, au responsable qualité"),
            new TemplateDef("enjeuAArbitrer", "[QualiSira] Décision de la direction requise – {reference} : {intitule}",
                    "E3d — arbitrage, à la direction"),
            new TemplateDef("enjeuValide", "[QualiSira] Enjeu validé – {reference} : {intitule}",
                    "E3a — enjeu validé et mis sous surveillance, à son responsable"),
            new TemplateDef("enjeuACompleter", "[QualiSira] Complément demandé – {reference} : {intitule}",
                    "E3b — évaluation retournée, au responsable de l'enjeu"),
            new TemplateDef("enjeuRejete", "[QualiSira] Enjeu non retenu – {reference} : {intitule}",
                    "E3c — enjeu rejeté, à son déclarant"),

            new TemplateDef("actionConfiee", "[QualiSira] Action à réaliser – {reference} : {intitule}",
                    "A1 — action confiée, à son responsable"),
            new TemplateDef("actionRealiseeAVerifier", "[QualiSira] Réalisation à vérifier – {reference} : {intitule}",
                    "Action déclarée réalisée, au pilote du processus"),
            new TemplateDef("actionEfficaciteAVerifier", "[QualiSira] Efficacité à mesurer – {reference} : {intitule}",
                    "Réalisation confirmée, au responsable qualité"),
            new TemplateDef("actionAReprendre", "[QualiSira] Action à reprendre – {reference} : {intitule}",
                    "Reprise demandée ou efficacité non atteinte, au responsable de l'action"),
            new TemplateDef("actionAReaffecter", "[QualiSira] Responsable à désigner – {reference} : {intitule}",
                    "Action déclinée, à celui qui répond du dossier"),
            new TemplateDef("actionReconnueEfficace", "[QualiSira] Action soldée – {reference} : {intitule}",
                    "Action reconnue efficace, à son responsable"),
            new TemplateDef("actionEcheanceProche", "[QualiSira] Action à suivre – {reference} : {intitule}",
                    "R4 — rappel avant échéance ou point de suivi, au responsable de l'action"),
            new TemplateDef("actionEnRetard", "[QualiSira] Action en retard – {reference} : {intitule}",
                    "R3 — échéance dépassée, au responsable de l'action"),
            new TemplateDef("enjeuTraitementEngage", "[QualiSira] Plan d'actions engagé – {reference} : {intitule}",
                    "E10 — plan validé, au responsable de l'enjeu"),
            new TemplateDef("enjeuPlanModifie", "[QualiSira] Plan d'actions modifié – {reference} : {intitule}",
                    "E10b — action ajoutée, annulée ou reportée en cours de traitement, au responsable qualité"),
            new TemplateDef("enjeuEfficaciteAEvaluer", "[QualiSira] Efficacité du plan à évaluer – {reference} : {intitule}",
                    "E11 — toutes les actions sont soldées, au responsable de l'enjeu"),
            new TemplateDef("enjeuEfficaciteSoumise", "[QualiSira] Évaluation de l'efficacité à valider – {reference} : {intitule}",
                    "E12 — évaluation du plan soumise, au responsable qualité"),
            new TemplateDef("enjeuTraitementClos", "[QualiSira] Traitement clos – {reference} : {intitule}",
                    "E13a — traitement clos, au responsable de l'enjeu"),
            new TemplateDef("enjeuTraitementRelance", "[QualiSira] Traitement relancé – {reference} : {intitule}",
                    "E13b — plan partiellement ou non efficace, au responsable de l'enjeu"),
            new TemplateDef("enjeuPlanNonEfficace", "[QualiSira] Plan non efficace à plusieurs reprises – {reference} : {intitule}",
                    "Deux boucles de traitement non efficaces, à la direction et au responsable qualité"),
            new TemplateDef("enjeuAReexaminer", "[QualiSira] Enjeu à réexaminer – {reference} : {intitule}",
                    "E5 — revue ouverte, au responsable de l'enjeu"),
            new TemplateDef("enjeuRevueAValider", "[QualiSira] Revue à valider – {reference} : {intitule}",
                    "E6 — réexamen soumis, au responsable qualité"),
            new TemplateDef("enjeuRevueValidee", "[QualiSira] Revue validée – {reference} : {intitule}",
                    "E7a — revue validée, au responsable de l'enjeu"),
            new TemplateDef("enjeuRevueRetournee", "[QualiSira] Revue à compléter – {reference} : {intitule}",
                    "E7b — revue retournée, au responsable de l'enjeu"),
            new TemplateDef("enjeuChangementSignificatif", "[QualiSira] Changement significatif – {reference} : {intitule}",
                    "E8 — changement relevé, au responsable de l'enjeu et au responsable qualité"),
            new TemplateDef("enjeuEvenementLie", "[QualiSira] Événement lié à un enjeu – {reference} : {intitule}",
                    "E8 — risque ou opportunité lié clos, rouvert ou critique"),
            new TemplateDef("enjeuLienIncoherent", "[QualiSira] Cohérence à vérifier – {reference} : {intitule}",
                    "Nouveau lien sur un enjeu non pertinent, au responsable qualité"),
            new TemplateDef("enjeuRecapitulatif", "[QualiSira] Enjeux : ce qui vous attend aujourd'hui",
                    "Récapitulatif quotidien, si l'organisme l'a activé"),
            new TemplateDef("enjeuRevueProche", "[QualiSira] Revue à venir – {reference} : {intitule}",
                    "R1 — revue dans sept jours, au responsable de l'enjeu"),
            new TemplateDef("enjeuSyntheseDeDirection", "[QualiSira] Synthèse des enjeux pour la revue de direction – {reference}",
                    "E9 — synthèse figée, à la direction"),
            new TemplateDef("climatAValider", "[QualiSira] Déclaration climat à valider – {reference}",
                    "Déclaration climat soumise, à la direction"),
            new TemplateDef("climatValidee", "[QualiSira] Déclaration climat validée – {reference}",
                    "Déclaration climat active, à son auteur"),
            new TemplateDef("climatRetournee", "[QualiSira] Déclaration climat à compléter – {reference}",
                    "Déclaration climat retournée, à son auteur"),
            new TemplateDef("climatAReexaminer", "[QualiSira] Déclaration climat à réexaminer – {reference}",
                    "Date de réexamen atteinte, au responsable qualité"),
            new TemplateDef("climatSansEnjeu", "[QualiSira] Déclaration climat sans enjeu lié – {reference}",
                    "Climat pertinent sans enjeu climatique validé, au responsable qualité"),


            new TemplateDef("opportuniteAIdentifier", "[QualiSira] Opportunité à compléter et soumettre – {reference} : {intitule}",
                    "M0 — brouillon à compléter, au déclarant"),
            new TemplateDef("opportuniteAEvaluer", "[QualiSira] Nouvelle opportunité à évaluer – {reference} : {intitule}",
                    "M1 — opportunité soumise, à son porteur"),
            new TemplateDef("opportuniteADecider", "[QualiSira] Opportunité à décider – {reference} : {intitule}",
                    "M2 — évaluation terminée, à la direction"),
            new TemplateDef("opportuniteAConcretiser", "[QualiSira] Opportunité à concrétiser – {reference} : {intitule}",
                    "Concrétisation, au porteur"),
            new TemplateDef("opportuniteABilan", "[QualiSira] Bilan à établir – {reference} : {intitule}",
                    "Bilan, au gestionnaire des risques"),
            new TemplateDef("opportuniteRetenue", "[QualiSira] Opportunité retenue – {reference} : {intitule}",
                    "M3a — opportunité retenue, à son porteur"),
            new TemplateDef("opportuniteReportee", "[QualiSira] Opportunité reportée – {reference} : {intitule}",
                    "Report, au porteur"),
            new TemplateDef("opportuniteAbandonnee", "[QualiSira] Opportunité abandonnée – {reference} : {intitule}",
                    "M7b — abandon, aux acteurs de l'opportunité"),
            new TemplateDef("opportuniteACompleter", "[QualiSira] Complément demandé – {reference} : {intitule}",
                    "M3b — évaluation retournée, au porteur"),
            new TemplateDef("opportunitePretePourBilan", "[QualiSira] Bilan à établir – {reference} : {intitule}",
                    "M6a — actions soldées, au gestionnaire des risques"),
            new TemplateDef("opportuniteRealisee", "[QualiSira] Opportunité réalisée – {reference} : {intitule}",
                    "M7b — opportunité réalisée, à ses acteurs"),

            new TemplateDef("R1", "[QualiSira] {etape} – {reference} : échéance le {dateEcheance}",
                    "R1 — rappel avant l'échéance, à l'acteur de l'étape"),
            new TemplateDef("R2", "[QualiSira] {etape} – {reference} : échéance atteinte ({dateEcheance})",
                    "R2 — échéance atteinte, à l'acteur de l'étape"),
            new TemplateDef("R3", "[QualiSira] {etape} – {reference} : étape en retard ({dateEcheance})",
                    "Escalade à l'échéance, au rôle désigné par l'étape"),

            // Modèles antérieurs, conservés : les circuits recomposés à la main et les modules qui
            // n'ont pas d'étape propre s'y réfèrent encore, et un gabarit retiré laisserait une
            // notification partir sans corps.
            new TemplateDef("emailTemplate", "Nouvelle Non-Conformité imputée – {numeroNc}", "Attribution d'une NC à un utilisateur"),
            new TemplateDef("structureToStructure", "Non-Conformité transmise – {numeroNc}", "NC relevée par une structure envers une autre"),
            new TemplateDef("validationNonConformite", "Validation requise - Non-Conformité {numeroNc}", "Validation hiérarchique requise"),
            new TemplateDef("rejectNonConformite", "Non-Conformité {numeroNc} rejetée", "Rejet d'une NC"),
            new TemplateDef("emailPlanAction", "Nouveau plan d'action correctif – {numeroNc}", "Attribution d'un plan d'action correctif"),
            new TemplateDef("validationPlanRequise", "Validation requise - Plans d'actions – {numeroNc}", "Validation des plans d'actions par RQ"),
            new TemplateDef("validationRq", "Validation attendue - Non-Conformité {numeroNc}", "Validation attendue par RQ"),
            new TemplateDef("emailRqPlan", "Mise en œuvre du plan d'action – {numeroNc}", "Info au RQ : plan mis en œuvre"),
            new TemplateDef("validationAfterPlan", "Validation requise - Clôture NC {numeroNc}", "Validation pour clôture après plan"),
            new TemplateDef("succesTraitementNonformite", "Traitement NC {numeroNc} réussi", "Traitement NC terminé avec succès"),
            new TemplateDef("traitementReussi", "Non-conformité {numeroNc} traitée avec succès", "Traitement NC terminé (notification)"),
            new TemplateDef("alertePlanAction", "Alerte : échéance plan d'action", "Alerte sur échéance de plan d'action"),
            new TemplateDef("alerteLastDay", "Alerte : dernier jour échéance", "Alerte dernier jour avant échéance"),
            new TemplateDef("alerteEpuise", "Alerte : délai épuisé", "Alerte délai plan d'action épuisé"),
            new TemplateDef("rejectPlanAction", "Rejet d'un plan d'action – {numeroNc}", "Rejet d'un plan d'action")
    );

    private void initializeTemplates() {
        List<TemplateDef> definitions = DEFINITIONS;

        int crees = 0;
        int rafraichis = 0;
        int repris = 0;
        for (TemplateDef def : definitions) {
            Optional<EmailTemplate> existant = emailTemplateRepository.findByCode(def.code);
            if (existant.isPresent() && !rafraichirAuDemarrage) {
                if (reprendre(existant.get())) {
                    repris++;
                }
                continue;
            }
            try {
                ClassPathResource resource = new ClassPathResource("templates/" + def.code + ".html");
                if (!resource.exists()) {
                    log.warn("Gabarit absent du classpath : templates/{}.html", def.code);
                    continue;
                }
                String body = StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8);

                if (existant.isPresent()) {
                    if (rafraichir(existant.get(), def, body)) {
                        rafraichis++;
                    }
                    continue;
                }

                EmailTemplate template = EmailTemplate.builder()
                        .code(def.code)
                        .subject(def.subject)
                        .body(body)
                        .contenu(contenusLivres.pour(def.code).orElse(null))
                        .description(def.description)
                        .build();

                emailTemplateRepository.save(template);
                crees++;
                log.info("Modèle d'e-mail « {} » ajouté.", def.code);
            } catch (Exception e) {
                // Un gabarit illisible ne doit pas empêcher les autres d'être posés : sans cela,
                // un seul fichier fautif priverait de gabarit toutes les étapes suivantes.
                log.error("Modèle d'e-mail « {} » non chargé.", def.code, e);
            }
        }

        journaliser(crees, rafraichis, definitions.size());
        if (repris > 0) {
            log.info("Modèles d'e-mail : {} modèle(s) jamais retouché(s) passent au gabarit maître QualiSira.", repris);
        }
    }

    /**
     * Fait passer au gabarit maître un modèle déjà en base qui n'a jamais été retouché : son corps
     * est encore celui livré, et le produit livre un contenu pour lui.
     *
     * <p>Un modèle retouché depuis l'écran d'administration garde son corps HTML, et part tel que
     * l'administrateur l'a écrit : son travail ne doit pas disparaître à une mise à jour. Il pourra
     * passer au gabarit maître en rétablissant la version livrée.</p>
     *
     * @return vrai si le modèle a été repris
     */
    boolean reprendre(EmailTemplate enBase) {
        if (enBase.getContenu() != null) {
            return false;
        }
        Optional<com.qualiapproche.common.messagerie.courriel.ContenuDeCourriel> contenu =
                contenusLivres.pour(enBase.getCode());
        Optional<String> livre = corpsLivre(enBase.getCode());
        if (contenu.isEmpty() || livre.isEmpty() || enBase.getBody() == null
                || !normaliser(enBase.getBody()).equals(normaliser(livre.get()))) {
            return false;
        }
        enBase.setContenu(contenu.get());
        emailTemplateRepository.save(enBase);
        return true;
    }

    /** Fins de ligne et blancs d'extrémité ne comptent pas : une base restaurée sous Windows n'est pas une retouche. */
    private static String normaliser(String corps) {
        return corps.replace("\r\n", "\n").strip();
    }

    /**
     * Rétablit le gabarit livré par-dessus celui de la base.
     *
     * <p>Écriture évitée quand rien ne diffère : un drapeau resté actif ne doit pas repousser les
     * quinze lignes à chaque démarrage, ni faire croire à une réécriture dans le journal.</p>
     *
     * @return {@code true} si la ligne a effectivement changé
     */
    private boolean rafraichir(EmailTemplate enBase, TemplateDef def, String body) {
        var contenu = contenusLivres.pour(def.code).orElse(null);
        if (Objects.equals(enBase.getBody(), body)
                && Objects.equals(enBase.getSubject(), def.subject)
                && Objects.equals(enBase.getDescription(), def.description)
                && Objects.equals(enBase.getContenu(), contenu)) {
            return false;
        }
        enBase.setSubject(def.subject);
        enBase.setBody(body);
        enBase.setContenu(contenu);
        enBase.setDescription(def.description);
        emailTemplateRepository.save(enBase);
        log.warn("Modèle d'e-mail « {} » rétabli dans sa version livrée : toute retouche faite "
                + "depuis l'écran d'administration est perdue.", def.code);
        return true;
    }

    private void journaliser(int crees, int rafraichis, int livres) {
        if (rafraichis > 0) {
            log.warn("Modèles d'e-mail : {} rétabli(s) dans leur version livrée sur {}. Remettez "
                    + "« workflow.gabarits-courriel.rafraichir-au-demarrage » à false : laissé actif, "
                    + "il défera à chaque démarrage les modèles retouchés depuis l'écran.",
                    rafraichis, livres);
        }
        if (crees > 0) {
            log.info("Modèles d'e-mail : {} ajouté(s) sur {} livré(s).", crees, livres);
        }
        if (crees == 0 && rafraichis == 0) {
            log.info("Modèles d'e-mail : les {} modèles livrés sont déjà présents et à jour.", livres);
        }
    }

    /** Un modèle livré : son code, son objet, sa description. */
    public static final class TemplateDef {
        private final String code;
        private final String subject;
        private final String description;

        public String code() {
            return code;
        }

        public String subject() {
            return subject;
        }

        public String description() {
            return description;
        }

        TemplateDef(String code, String subject, String description) {
            this.code = code;
            this.subject = subject;
            this.description = description;
        }
    }
}
