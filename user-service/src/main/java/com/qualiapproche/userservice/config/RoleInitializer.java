package com.qualiapproche.userservice.config;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qualiapproche.common.utils.PermissionsPortee;
import com.qualiapproche.common.utils.PermissionsTableauDeBord;
import com.qualiapproche.userservice.entities.AppRole;
import com.qualiapproche.userservice.repository.AppRoleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
@Slf4j
public class RoleInitializer implements CommandLineRunner {

    /** Permission qui commande l'installation d'une licence (cf. {@code LicenceController}). */
    private static final String PERMISSION_LICENCE = "licence-write";

    private final AppRoleRepository appRoleRepository;

    @Override
    public void run(String... args) {
        log.info("Rôles standards : création des absents, les rôles existants sont laissés tels quels.");

        // 1. SUPER_ADMIN : à sa création, littéralement toutes les permissions du dictionnaire.
        //
        // La liste était recopiée à la main, et avait déjà divergé ; elle est donc lue dans
        // permissions.json, le même fichier que sert l'écran d'attribution des rôles.
        //
        // Elle n'est plus réappliquée ensuite : le rôle appartient à l'administrateur une fois
        // créé. Le dictionnaire s'enrichissant à chaque module, penser à compléter ce rôle
        // depuis l'écran quand un module arrive.
        creerSiAbsent("SUPER_ADMIN", "Accès total à toutes les fonctionnalités", toutesLesPermissions());
        garantirLePouvoirDePoserUneLicence();

        // 2. Rôles responsables des circuits de validation.
        //
        // Ils étaient désignés par les étapes des circuits livrés sans exister nulle part :
        // aucune affectation n'était donc possible, et les étapes n'avaient ni titulaire habilité
        // à décider, ni destinataire à notifier. Les noms reprennent exactement ceux inscrits sur
        // les étapes (cf. WorkflowDataInitializer) — c'est sur cette égalité que reposent le
        // contrôle d'habilitation et la résolution des destinataires.

        creerSiAbsent("AGENT", "Déclare et suit ses propres signalements", Arrays.asList(
                "SUBMIT_NC", "NC_READ", "CONSULTATION_NC",
                "SUBMIT_RECLAMATION", "RECLAMATION_READ", "SUBMIT_RISQUE", "RISQUE_READ",
                "ACTIONS_READ", "RESOURCES_READ", "DOC_READ",
                "document-read", "document-download", "workflow-read",
                // Il demande ce qu'il ne peut pas modifier lui-même, et suit sa demande.
                "demande-document-read", "demande-document-write",
                // Signalements : il déclare et suit les siens.
                "nc-read", "nc-write", "reclamation-read", "reclamation-write",
                "risque-read", "risque-write",
                // Ce qu'il fait quand un dossier lui est imputé : le traiter, et porter son plan
                // d'action. Ces permissions venaient d'un rôle « agent imputé » qui n'en était pas
                // un ; l'habilitation à décider, elle, vient du titulaire inscrit sur le dossier.
                "TRAITEMENT_NC", "TRAITEMENT_PLAN",
                "plan-action-write", "action-write", "action-corrective-write",
                "efficacite-read", "efficacite-write", "menu-traitements",
                // Consultation seule du reste de son environnement de travail.
                "action-read", "action-corrective-read", "plan-action-read",
                "formation-read", "fournisseur-read", "prestataire-read", "produit-read",
                "reglementation-read", "exigence-read",
                "menu-accueil", "menu-gestion-documentaire", "menu-qualite",
                "menu-ressources", "menu-actions",
                // Le dénombrement de ses propres dossiers, et de rien d'autre.
                PermissionsTableauDeBord.PERSONNEL
        ));

        creerSiAbsent("PILOTE", "Réceptionne, impute et valide les dossiers de son périmètre", Arrays.asList(
                "SUBMIT_NC", "NC_READ", "CONSULTATION_NC", "RECEPTION_NC", "IMPUTATION_NC",
                "TRAITEMENT_NC", "TRAITEMENT_DEMANDES", "TRAITEMENT_PLAN", "VALIDATION_CHEF",
                "ACTIONS_READ", "RESOURCES_READ", "DOC_READ", "REGLEMENTATION_READ",
                "document-read", "document-download", "document-history",
                "workflow-read", "workflow-validate",
                "demande-document-read", "demande-document-write",
                // Les trois décisions qui font son rôle : réceptionner, imputer, valider.
                "nc-read", "nc-write", "nc-receive", "nc-impute", "nc-validate",
                "plan-action-read", "plan-action-write",
                "action-read", "action-write", "action-corrective-read", "action-corrective-write",
                "efficacite-read", "efficacite-write",
                "reclamation-read", "reclamation-write", "risque-read", "risque-write",
                "formation-read", "fournisseur-read", "prestataire-read", "produit-read",
                "reglementation-read", "exigence-read", "structure-read", "departement-read",
                "menu-accueil", "menu-gestion-documentaire", "menu-qualite",
                "menu-ressources", "menu-actions", "menu-traitements",
                // Le tableau de sa structure, en plus du sien. La structure regardée reste la
                // sienne : c'est le service qui le borne, la permission ne le dit pas.
                PermissionsTableauDeBord.PERSONNEL, PermissionsTableauDeBord.STRUCTURE
        ));

        // Le copilote seconde le pilote de son processus : il consulte et saisit les résultats,
        // il ne les valide pas. Comme le pilote, il l'est de la structure à laquelle il appartient.
        creerSiAbsent("COPILOTE", "Seconde le pilote : consulte le pilotage du processus et saisit les résultats", Arrays.asList(
                "pilotage-read", "pilotage-write",
                // Il déclare une NC sur un écart persistant (UC-17), et lit ce qui est engagé sur son
                // processus : NC, plans d'action, demandes documentaires (zone « Actions et maîtrise »).
                "nc-read", "nc-write", "SUBMIT_NC", "plan-action-read", "demande-document-read",
                "structure-read", "menu-accueil",
                PermissionsTableauDeBord.PERSONNEL
        ));

        // « Agent imputé » n'est pas un rôle : c'est une personne, désignée sur un dossier
        // précis. En faire un rôle ouvrait le traitement de *tout* dossier à *tout* agent
        // imputable. L'habilitation vient désormais du titulaire inscrit sur l'instance de
        // circuit (cf. WorkflowConditionAdapter, habilitation @TITULAIRE) ; les permissions qu'il
        // portait — traiter un dossier, écrire un plan d'action — reviennent au rôle AGENT.

        creerSiAbsent("RESPONSABLE_QUALITE", "Valide et clôt les dossiers au titre de la qualité", Arrays.asList(
                "NC_READ", "CONSULTATION_NC", "VALIDATION_RQ", "RQ_NC", "TRAITEMENT_PLAN",
                "RECEPTION_NC", "TRAITEMENT_DEMANDES",
                "ACTIONS_READ", "RESOURCES_READ", "AUDITE_READ",
                "REGLEMENTATION_READ", "CRITERE_EVAL_READ", "DOC_READ", "DOC_CAT_MANAGE",
                "document-read", "document-write", "document-download", "document-history",
                "document-audit", "document-validate", "document-archive",
                "document-type-read", "workflow-read", "workflow-validate",
                // Il instruit les demandes de modification et de suppression, et les décide.
                "demande-document-read", "demande-document-write", "demande-document-validate",
                // Seul rôle habilité à valider puis clore au titre de la qualité.
                "nc-read", "nc-write", "nc-receive", "nc-validate", "nc-close",
                "plan-action-read", "plan-action-write", "plan-action-validate",
                "action-read", "action-write", "action-corrective-read", "action-corrective-write",
                "efficacite-read", "efficacite-write",
                "reclamation-read", "reclamation-write", "risque-read", "risque-write",
                // Paramétrage qualité qui relève de sa responsabilité.
                // Les trois référentiels du document en font partie : priorité, niveau de
                // confidentialité — qui décide de qui voit quoi — et domaine d'application.
                // Sans eux, les écrans correspondants restaient invisibles au seul rôle censé
                // les administrer, et seul le SUPER_ADMIN pouvait les régler.
                "priorite-document-read", "priorite-document-write",
                "niveau-confidentialite-read", "niveau-confidentialite-write",
                "domaine-application-read", "domaine-application-write",
                "type-nc-read", "type-nc-write", "niveau-nc-read", "niveau-nc-write",
                "categorie-fichier-read", "categorie-fichier-write",
                "exigence-read", "exigence-write", "reglementation-read", "reglementation-write",
                "formation-read", "fournisseur-read", "prestataire-read", "produit-read",
                "structure-read", "departement-read", "type-processus-read", "config-global-read",
                "menu-accueil", "menu-gestion-documentaire", "menu-qualite",
                "menu-ressources", "menu-actions", "menu-traitements", "menu-configuration",
                // Les trois portées : sa fonction est transverse aux structures.
                PermissionsTableauDeBord.PERSONNEL, PermissionsTableauDeBord.STRUCTURE,
                PermissionsTableauDeBord.ORGANISME,
                // Voir les dossiers de toutes les structures. Voir, et non décider : il n'agit
                // qu'aux étapes qui lui sont confiées, comme chacun.
                PermissionsPortee.TOUTES_STRUCTURES
        ));

        ouvrirLaFaqAuSuperAdmin();
        ouvrirLAuditAuSuperAdmin();
        ouvrirLesTableauxDeBordAuxRolesExistants();
        donnerLaPorteeAuxRolesExistants();
        ouvrirLAssistantIaAuSuperAdmin();
        ouvrirLePilotageDesProcessus();
        ouvrirLeModuleRisques();
        ouvrirLeModuleEnjeux();
        ouvrirLeModulePartiesInteressees();

        log.info("Rôles standards : traitement terminé.");
    }

    /**
     * La seule permission que {@code SUPER_ADMIN} ne peut pas perdre : poser une licence.
     *
     * <p>Unique dérogation à la règle du dessous — les dotations ne sont pas réappliquées, le
     * rôle appartient à l'administrateur. Celle-ci l'est, parce que son absence ne se répare pas
     * depuis l'application : sans {@code licence-write}, plus personne ne peut installer de
     * licence ni démarrer d'essai, et une installation dont la licence a pris fin reste
     * définitivement en lecture seule. C'est aussi ce qui dote les installations existantes, dont
     * le rôle a été créé avant que cette permission n'entre au dictionnaire.</p>
     *
     * <p>Elle est <b>ajoutée</b>, jamais retirée : les autres permissions du rôle restent celles
     * qu'un administrateur a décidées.</p>
     */
    private void garantirLePouvoirDePoserUneLicence() {
        completer("SUPER_ADMIN",
                "sans elle, aucune licence ne pouvait plus être installée sur cette instance",
                PERMISSION_LICENCE);
    }

    /**
     * Ouvre les tableaux de bord aux rôles déjà en base.
     *
     * <p>Les dotations ci-dessus ne valent que pour un rôle <b>créé</b> : sur toute installation en
     * service, elles ne sont pas rejouées — c'est la règle, et elle est bonne, un droit accordé
     * depuis l'écran d'administration disparaîtrait sinon au redémarrage. Mais une permission
     * <b>nouvelle</b> n'atteindrait alors personne, et les tableaux de bord — jusqu'ici ouverts à
     * tout porteur de {@code nc-read} — se seraient refermés sur tout le monde le jour de la mise
     * à jour.</p>
     *
     * <p>Ajout <b>nommé</b>, jamais une remise à l'identique : seules les permissions citées sont
     * posées, et uniquement celles qui manquent. Ce qu'un administrateur a réglé depuis l'écran
     * reste intact, y compris s'il a délibérément retiré l'une d'elles à un rôle — auquel cas elle
     * lui revient, ce que dit le journal.</p>
     *
     * <p>Chaque rôle reçoit exactement la portée qui est la sienne, et le super administrateur les
     * trois : le dictionnaire lui est entièrement acquis à sa création, mais pas ce qui s'y ajoute
     * ensuite.</p>
     */
    private void ouvrirLesTableauxDeBordAuxRolesExistants() {
        String raison = "sans elle, le tableau de bord correspondant se refermait sur ce rôle";

        completer("AGENT", raison, PermissionsTableauDeBord.PERSONNEL);
        completer("PILOTE", raison,
                PermissionsTableauDeBord.PERSONNEL, PermissionsTableauDeBord.STRUCTURE);
        completer("RESPONSABLE_QUALITE", raison,
                PermissionsTableauDeBord.PERSONNEL, PermissionsTableauDeBord.STRUCTURE,
                PermissionsTableauDeBord.ORGANISME);
        completer("SUPER_ADMIN", raison,
                PermissionsTableauDeBord.PERSONNEL, PermissionsTableauDeBord.STRUCTURE,
                PermissionsTableauDeBord.ORGANISME);
    }

    /**
     * Pose sur les rôles déjà en base les permissions de portée qui remplacent les tests de nom.
     *
     * <p>Jusqu'ici, voir les dossiers de toutes les structures et décider à n'importe quelle étape
     * tenaient à deux listes de <b>noms de rôles</b> écrites dans le code. Elles ont été remplacées
     * par {@link PermissionsPortee}, pour que ces privilèges s'accordent depuis l'écran à n'importe
     * quel rôle — une organisation nomme les siens, et le code n'a pas à les connaître.</p>
     *
     * <p>Sans cette reprise, la bascule serait une régression silencieuse : le jour de la mise à
     * jour, un responsable qualité déjà en base cesserait de voir les dossiers des autres
     * structures, et l'administration ne pourrait plus débloquer un dossier sans titulaire. Les
     * deux rôles semés les retrouvent donc ici.</p>
     *
     * <p><b>Ce que cette reprise ne peut pas faire :</b> un rôle créé depuis l'écran qui portait
     * l'un de ces privilèges parce qu'il s'appelait {@code SUPERADMIN} ou {@code ADMIN} ne sera pas
     * rattrapé — le code ne le connaît pas, et c'est précisément le but. Il faut lui accorder la
     * permission depuis l'écran d'administration.</p>
     */
    private void donnerLaPorteeAuxRolesExistants() {
        completer("RESPONSABLE_QUALITE",
                "sans elle, il ne voyait plus que les dossiers de sa propre structure",
                PermissionsPortee.TOUTES_STRUCTURES);
        completer("SUPER_ADMIN",
                "sans elles, l'administration ne débloquait plus un dossier sans titulaire, "
                        + "ni ne reclassait un document devenu invisible de tous",
                PermissionsPortee.TOUTES_STRUCTURES, PermissionsPortee.DECIDER_PARTOUT,
                PermissionsPortee.HORS_CLASSEMENT);
    }

    /**
     * Ouvre l'assistant IA au super administrateur des installations déjà en service.
     *
     * <p>Le dictionnaire s'enrichit d'un module entier ({@code assistant-ia-read},
     * {@code assistant-ia-write}) : un rôle SUPER_ADMIN <b>créé</b> désormais le reçoit en entier,
     * mais celui déjà en base n'y aurait jamais eu accès — le démarrage ne réapplique pas les
     * dotations — et personne n'aurait pu solliciter l'assistant avant qu'un administrateur passe
     * par l'écran. Même reprise que pour la licence : ajout nommé, jamais de remise à l'identique.</p>
     */
    private void ouvrirLAssistantIaAuSuperAdmin() {
        completer("SUPER_ADMIN",
                "sans elles, l'assistant IA restait fermé même au super administrateur de cette instance",
                "assistant-ia-read", "assistant-ia-write");
    }

    /**
     * Ouvre la foire aux questions au super administrateur des installations déjà en service.
     *
     * <p>Trois permissions entrent au dictionnaire d'un coup : lire les brouillons, écrire, et
     * décider de ce qui paraît. Un rôle SUPER_ADMIN créé désormais les reçoit ; celui déjà en
     * base ne les aurait jamais eues, le démarrage ne réappliquant pas les dotations.</p>
     */
    private void ouvrirLaFaqAuSuperAdmin() {
        completer("SUPER_ADMIN",
                "sans elles, la foire aux questions restait fermée au super administrateur",
                "faq-read", "faq-write", "faq-publish");
    }

    /**
     * Ouvre le module d'audit (M13) au super administrateur des installations déjà en service.
     *
     * <p>Cinq permissions entrent au dictionnaire : consulter, planifier, conduire, valider et
     * paramétrer. Un rôle SUPER_ADMIN créé désormais les reçoit ; celui déjà en base ne les aurait
     * jamais eues, le démarrage ne réappliquant pas les dotations.</p>
     */
    private void ouvrirLAuditAuSuperAdmin() {
        completer("SUPER_ADMIN",
                "sans elles, le module d'audit restait fermé au super administrateur",
                "audit-read", "audit-write", "audit-conduct", "audit-validate", "audit-config");
        completer("DIRECTION", "sans elle, la direction ne pouvait pas lire le programme et les rapports d'audit"
                + " qu'elle approuve", "audit-read");
    }

    /**
     * Ouvre le pilotage des processus (M15) aux rôles déjà en base.
     *
     * <p>Quatre permissions entrent au dictionnaire. Le pilote définit les objectifs de son
     * processus et valide les résultats ; le responsable qualité consulte tous les processus et
     * paramètre le module ; le super administrateur reçoit les quatre. Le copilote, rôle nouveau,
     * est créé avec les siennes. Même reprise que pour l'audit : ajout nommé, jamais de remise à
     * l'identique.</p>
     */
    private void ouvrirLePilotageDesProcessus() {
        String raison = "sans elles, le pilotage des processus restait fermé à ce rôle";
        // Le pilote lit aussi les audits de son processus, dans la zone « Actions et maîtrise ».
        completer("PILOTE", raison, "pilotage-read", "pilotage-write", "pilotage-validate", "audit-read");
        completer("COPILOTE", raison, "nc-read", "nc-write", "SUBMIT_NC", "plan-action-read", "demande-document-read");
        completer("RESPONSABLE_QUALITE", raison, "pilotage-read", "pilotage-config");
        completer("SUPER_ADMIN", raison, "pilotage-read", "pilotage-write", "pilotage-validate", "pilotage-config");
    }

    /**
     * Ouvre le module Risques et opportunités : la matrice des rôles par défaut (réponses de
     * l'auteur, annexe A4).
     *
     * <p>Deux rôles entrent : le gestionnaire des risques et la direction, tous deux transverses aux
     * structures. Les autres profils des cas d'utilisation ne sont pas des rôles : le responsable
     * du risque est le titulaire de la fiche, le valideur est le responsable qualité. Les droits
     * d'agir ne suffisent pas seuls : le circuit n'ouvre une étape qu'à son titulaire. Même reprise
     * que pour le pilotage : ajout nommé aux rôles existants, jamais de remise à l'identique.</p>
     */
    private void ouvrirLeModuleRisques() {
        creerSiAbsent("RISK_MANAGER", "Gère le registre des risques : qualifie, clôture et rouvre", Arrays.asList(
                "structure-read", "menu-accueil", PermissionsTableauDeBord.PERSONNEL,
                PermissionsPortee.TOUTES_STRUCTURES
        ));
        creerSiAbsent("DIRECTION", "Arbitre les risques et les enjeux, et décide des opportunités", Arrays.asList(
                "structure-read", "menu-accueil", PermissionsTableauDeBord.PERSONNEL,
                PermissionsPortee.TOUTES_STRUCTURES
        ));

        ouvrirLesRisques("AGENT", "READ", "SUBMIT", "ASSESS", "TREAT");
        ouvrirLesRisques("PILOTE", "READ", "SUBMIT", "ASSESS", "TREAT", "REPORT");
        ouvrirLesRisques("RESPONSABLE_QUALITE", "READ", "SUBMIT", "ASSESS", "TREAT", "VALIDATE", "ACCEPT", "REPORT");
        ouvrirLesRisques("RISK_MANAGER", "READ", "SUBMIT", "ASSESS", "TREAT", "VALIDATE", "ACCEPT", "MANAGE", "REPORT", "CONFIG");
        ouvrirLesRisques("DIRECTION", "READ", "SUBMIT", "ACCEPT", "ACCEPT_HIGH", "REPORT");
        ouvrirLesRisques("SUPER_ADMIN", "READ", "SUBMIT", "ASSESS", "TREAT", "VALIDATE", "ACCEPT", "ACCEPT_HIGH", "MANAGE",
                "REPORT", "CONFIG");
    }

    /**
     * Ajoute les droits du module Risques sous leurs deux noms : {@code RSK_ACCEPT_HIGH}, que les
     * services exigent, et {@code risque-accept-high}, leur nom d'avant, que le frontal peut encore lire.
     */
    private void ouvrirLesRisques(String role, String... droits) {
        completer(role, "sans elles, le module Risques restait fermé à ce rôle", Arrays.stream(droits)
                .flatMap(droit -> Stream.of("RSK_" + droit, "risque-" + droit.toLowerCase(Locale.ROOT).replace('_', '-')))
                .toArray(String[]::new));
    }

    /**
     * Ouvre le module Enjeux : la matrice des rôles de son dossier de conception. Tous consultent ;
     * évaluer, valider et arbitrer restent en outre réservés, par le circuit, à l'acteur de l'étape.
     */
    private void ouvrirLeModuleEnjeux() {
        String raison = "sans elles, le module Enjeux restait fermé à ce rôle";
        completer("AGENT", raison, "ENJ_READ", "ENJ_SUBMIT");
        completer("COPILOTE", raison, "ENJ_READ");
        completer("PILOTE", raison, "ENJ_READ", "ENJ_SUBMIT", "ENJ_ASSESS", "ENJ_MONITOR", "ENJ_REPORT");
        completer("RESPONSABLE_QUALITE", raison, "ENJ_READ", "ENJ_SUBMIT", "ENJ_ASSESS", "ENJ_VALIDATE", "ENJ_MONITOR",
                "ENJ_MANAGE", "ENJ_CONFIDENTIAL", "ENJ_REPORT", "ENJ_CONFIG");
        completer("RISK_MANAGER", raison, "ENJ_READ", "ENJ_SUBMIT", "ENJ_ASSESS", "ENJ_MONITOR", "ENJ_REPORT");
        completer("DIRECTION", raison, "ENJ_READ", "ENJ_SUBMIT", "ENJ_ARBITRATE", "ENJ_CONFIDENTIAL", "ENJ_REPORT");
        completer("SUPER_ADMIN", raison, "ENJ_READ", "ENJ_SUBMIT", "ENJ_ASSESS", "ENJ_VALIDATE", "ENJ_ARBITRATE",
                "ENJ_MONITOR", "ENJ_MANAGE", "ENJ_CONFIDENTIAL", "ENJ_REPORT", "ENJ_CONFIG");
    }

    /**
     * Ouvre le module Parties intéressées, sur la matrice des Enjeux dont il est le pendant (ISO 9001
     * §4.1 et §4.2). Écarter une exigence légale et arbitrer un conflit restent à la direction.
     */
    private void ouvrirLeModulePartiesInteressees() {
        String raison = "sans elles, le module Parties intéressées restait fermé à ce rôle";
        completer("AGENT", raison, "PI_READ", "PI_SUBMIT");
        completer("COPILOTE", raison, "PI_READ");
        completer("PILOTE", raison, "PI_READ", "PI_SUBMIT", "PI_ASSESS", "PI_MONITOR", "PI_REPORT");
        completer("RESPONSABLE_QUALITE", raison, "PI_READ", "PI_SUBMIT", "PI_ASSESS", "PI_VALIDATE", "PI_MONITOR",
                "PI_MANAGE", "PI_CONFIDENTIAL", "PI_REPORT", "PI_CONFIG");
        completer("RISK_MANAGER", raison, "PI_READ", "PI_SUBMIT", "PI_ASSESS", "PI_MONITOR", "PI_REPORT");
        completer("DIRECTION", raison, "PI_READ", "PI_SUBMIT", "PI_ARBITRATE", "PI_CONFIDENTIAL", "PI_REPORT");
        completer("SUPER_ADMIN", raison, "PI_READ", "PI_SUBMIT", "PI_ASSESS", "PI_VALIDATE", "PI_ARBITRATE",
                "PI_MONITOR", "PI_MANAGE", "PI_CONFIDENTIAL", "PI_REPORT", "PI_CONFIG");
    }

    /**
     * Ajoute à un rôle existant les permissions nommées qui lui manquent, et rien d'autre.
     *
     * <p>N'écrit que s'il manque quelque chose : un démarrage sur une base à jour ne touche aucune
     * ligne. Un rôle absent est ignoré — une installation qui ne l'a pas voulu ne le verra pas
     * apparaître par ce chemin.</p>
     *
     * @param raison ce que l'absence de ces permissions empêchait, pour le journal
     */
    private void completer(String role, String raison, String... permissions) {
        appRoleRepository.findByName(role).ifPresent(existant -> {
            List<String> manquantes = Arrays.stream(permissions)
                    .filter(permission -> !existant.getPermissions().contains(permission))
                    .toList();
            if (manquantes.isEmpty()) {
                return;
            }
            List<String> completees = new ArrayList<>(existant.getPermissions());
            completees.addAll(manquantes);
            existant.setPermissions(completees);
            appRoleRepository.save(existant);
            log.info("Permissions {} ajoutées au rôle {} : {}.", manquantes, role, raison);
        });
    }

    /**
     * Toutes les valeurs du dictionnaire {@code permissions.json}, celui-là même que sert
     * {@code AppRoleController#getPermissionsDictionary} à l'écran d'attribution des rôles.
     *
     * <p>Un dictionnaire illisible interrompt le démarrage : un SUPER_ADMIN silencieusement
     * privé de ses permissions serait plus coûteux à diagnostiquer qu'un démarrage refusé.</p>
     */
    private List<String> toutesLesPermissions() {
        try (InputStream flux = new ClassPathResource("permissions.json").getInputStream()) {
            List<Map<String, String>> dictionnaire =
                    new ObjectMapper().readValue(flux, new TypeReference<>() { });
            return dictionnaire.stream().map(entree -> entree.get("value")).toList();
        } catch (Exception e) {
            throw new IllegalStateException(
                    "Dictionnaire des permissions (permissions.json) illisible : "
                            + "impossible de constituer le rôle SUPER_ADMIN.", e);
        }
    }

    /**
     * Crée le rôle s'il n'existe pas, et ne touche à rien s'il existe déjà.
     *
     * <p>Ces listes ne sont qu'une dotation de départ, pas une vérité à rétablir. Elles étaient
     * réappliquées à chaque démarrage : une permission accordée depuis l'écran d'administration
     * tenait jusqu'au redémarrage suivant, puis disparaissait sans trace ni message. Le rôle
     * appartient à l'administrateur dès lors qu'il existe.</p>
     *
     * <p>Conséquence assumée : les permissions d'un module livré plus tard n'atteignent pas
     * d'elles-mêmes les rôles déjà en base — il faut les y ajouter depuis l'écran. Le démarrage
     * le signale, pour que la question se pose au bon moment plutôt qu'à l'usage.</p>
     */
    private void creerSiAbsent(String name, String description, List<String> permissions) {
        if (appRoleRepository.findByName(name).isPresent()) {
            log.debug("Rôle {} déjà présent : ses permissions restent celles enregistrées.", name);
            return;
        }
        appRoleRepository.save(AppRole.builder()
                .name(name)
                .description(description)
                .permissions(permissions)
                .build());
        log.info("Rôle {} créé avec {} permissions.", name, permissions.size());
    }
}
