package com.qualiapproche.workflow.adapter;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.utils.ClesReglages;
import com.qualiapproche.common.utils.PermissionsPortee;
import com.qualiapproche.common.utils.RolesPlateforme;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.workflow.core.model.ExecutionContext;
import com.qualiapproche.workflow.core.port.output.ITransitionCondition;
import com.qualiapproche.workflow.model.Cosignataires;
import com.qualiapproche.workflow.model.WorkflowValidationInstance;
import com.qualiapproche.workflow.persistence.model.IWorkflowData;
import com.qualiapproche.workflow.persistence.model.TransitionPersistante;
import com.qualiapproche.workflow.service.AbstractWorkflowService;
import com.qualiapproche.workflow.service.RolesUtilisateurService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Habilitation d'une transition : l'utilisateur courant doit porter le rôle exigé — et, pour un
 * rôle ordinaire, appartenir à la structure où le dossier se trouve.
 *
 * <p>Le rôle exigé est résolu par {@code WorkflowEngineDAOAdapter} — habilitation propre à la
 * transition, à défaut rôle responsable de l'étape d'origine — et peut être désigné aussi bien par
 * son identifiant que par son nom.</p>
 *
 * <p>Les rôles de l'appelant sont demandés à user-service, seule source qui les détienne : le jeton
 * Keycloak ne porte que des rôles techniques, et l'en-tête {@code X-User-Permissions} propagé par la
 * gateway ne transporte que des permissions. Se fier au jeton revenait à ne reconnaître aucun rôle
 * métier, donc à n'autoriser aucune transition restreinte.</p>
 *
 * <p>Porter le rôle ne suffit pas toujours : une étape qui nomme nommément ses <b>co-signataires</b>
 * en écarte celui qui a soumis le dossier — voir {@link #auteurEcarteDeLEtape}. Une étape qui n'en
 * nomme aucun — le cas de toutes les étapes livrées — se décide comme avant, à l'habilitation seule.
 * Y nommer l'auteur d'une étape réservée à {@code @CREATEUR} n'aurait donc pas de sens : elle ne
 * s'ouvrirait plus à personne.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class WorkflowConditionAdapter implements ITransitionCondition<IWorkflowData, TransitionPersistante> {

    private final RolesUtilisateurService rolesUtilisateurService;
    private final com.qualiapproche.workflow.service.StructureUtilisateurService structureUtilisateurService;
    private final PermissionChecker permissionChecker;
    private final com.qualiapproche.workflow.service.ReglagesOrganisation reglagesOrganisation;

    /**
     * Habilitation qui ne désigne pas un rôle mais la personne à qui le dossier est confié.
     *
     * <p>Écrite dans la colonne d'habilitation de la transition, elle s'y distingue d'un nom de
     * rôle par son préfixe : aucun rôle ne peut porter ce nom.</p>
     */
    private static final String HABILITATION_TITULAIRE = RolesPlateforme.HABILITATION_TITULAIRE;

    /**
     * Habilitation désignant celui qui a ouvert le dossier, distinguée d'un nom de rôle par son
     * préfixe. Voir {@link RolesPlateforme#HABILITATION_CREATEUR}.
     */
    private static final String HABILITATION_CREATEUR = RolesPlateforme.HABILITATION_CREATEUR;

    /**
     * <b>La condition métier ne se juge pas ici.</b>
     *
     * <p>Elle y retirait l'action des transitions possibles, et l'écran, qui dessine ses boutons à
     * partir de cette liste, n'en montrait aucun : le responsable qualité voyait un dossier
     * immobile, sans bouton ni raison. Une condition non remplie n'est pas une action qui n'existe
     * pas — c'est une action que le dossier n'admet pas <i>encore</i>, et la différence est tout ce
     * que l'utilisateur a besoin de savoir.</p>
     *
     * <p>L'action reste donc offerte, et c'est {@code verifierConditionMetier} qui la refuse au
     * moment où elle est demandée, en disant ce qui manque. Ce qui se juge ici ne concerne que
     * <b>l'appelant</b> : porte-t-il l'habilitation, est-il le titulaire, le créateur, un
     * signataire que l'étape n'écarte pas.</p>
     */
    @Override
    public boolean estAutorise(ExecutionContext<IWorkflowData> pContexte, TransitionPersistante pTransition) {
        // Avant l'habilitation : celui qui est écarté porte précisément le rôle attendu, et le
        // contrôle de rôle l'aurait donc laissé passer.
        if (auteurEcarteDeLEtape(pContexte, pTransition)) {
            return false;
        }

        String permission = pTransition.getRequiredPermission();
        if (permission != null && !permission.isBlank()
                && !permissionChecker.detient(permission.trim())) {
            return false;
        }

        String requiredRole = pTransition.getPermission();
        if (requiredRole == null || requiredRole.trim().isEmpty()) {
            // Transition non restreinte : ouverte à tout utilisateur authentifié.
            return true;
        }

        if (HABILITATION_TITULAIRE.equalsIgnoreCase(requiredRole.trim())) {
            return estLeTitulaire(pContexte);
        }

        if (HABILITATION_CREATEUR.equalsIgnoreCase(requiredRole.trim())) {
            return estLeCreateur(pContexte);
        }

        Set<String> rolesUtilisateur = rolesUtilisateurService.rolesDeLUtilisateurCourant();
        String attendu = requiredRole.trim().toUpperCase();

        if (peutDeciderPartout()) {
            return true;
        }

        // Les rôles applicatifs seuls : plus de repli sur les rôles du jeton. Ce repli devait
        // couvrir des circuits dont l'habilitation aurait désigné un rôle du realm Keycloak ; il
        // n'en existe aucun — l'éditeur de circuits ne propose que les rôles applicatifs, les
        // circuits livrés n'en nomment pas d'autres, et RoleResponsableNormalizer a retiré le
        // préfixe ROLE_ des anciens. Il ouvrait en revanche l'étape à quiconque portait dans le
        // realm un rôle homonyme, créé hors de l'administration des rôles applicatifs et sans
        // qu'aucun courriel d'étape ne le désigne jamais (user-service ne résout que ceux-là).
        // user-service injoignable, l'étape se refuse — après la dernière valeur connue du cache.
        boolean porteLeRole = rolesUtilisateur.contains(attendu);

        return porteLeRole && dansLaStructureDuDossier(pContexte, rolesUtilisateur);
    }

    /**
     * Le porteur du rôle décide-t-il dans la structure où le dossier se trouve ?
     *
     * <p>Le rôle seul ne suffisait pas : porté dans toutes les structures, il ouvrait chaque étape
     * à tous ses porteurs — le pilote d'une structure pouvait décider sur les dossiers de toutes
     * les autres, comme il en recevait les courriels. La comparaison porte sur la structure
     * inscrite sur le dossier : celle de son déclarant, ou du dernier transfert qu'une étape a
     * désigné.</p>
     *
     * <p>En sont dispensés : les porteurs d'un rôle à portée globale — l'administration et la
     * responsabilité qualité couvrent la plateforme par définition, et le circuit peut désigner
     * leur rôle par un identifiant que ce service ne sait pas résoudre en nom, d'où la
     * reconnaissance par les rôles de l'appelant ; le responsable qualité que désigne le
     * paramétrage, reconnu à son courriel — voir {@link #estLeResponsableQualiteDesigne} ; les
     * dossiers sans structure inscrite —
     * antérieurs à la colonne, ou ouverts par un déclarant sans structure ; et les appelants dont
     * le jeton ne porte pas de structure — on ne compare pas à l'inconnu.</p>
     */
    private boolean dansLaStructureDuDossier(ExecutionContext<IWorkflowData> pContexte,
                                             Set<String> rolesUtilisateur) {
        if (!(pContexte.getData() instanceof WorkflowValidationInstance instance)) {
            return true;
        }
        String structureDossier = instance.getStructureId();
        if (structureDossier == null || structureDossier.isBlank()) {
            return true;
        }
        if (voitToutesLesStructures()) {
            return true;
        }
        // Le jeton d'abord, user-service à défaut : le royaume Keycloak ne mappe pas l'attribut
        // structure en claim, et se fier au seul jeton laissait la comparaison sans terme — donc
        // le contrôle sans effet, pour tout le monde.
        String structureAppelant = structureUtilisateurService.structureDeLUtilisateurCourant();
        if (structureAppelant == null) {
            return true;
        }
        return structureDossier.equals(structureAppelant);
    }

    /**
     * L'appelant est-il la personne à qui ce dossier a été confié ?
     *
     * <p>L'agent à qui une non-conformité est imputée traite <b>la sienne</b>. Un rôle ne sait pas
     * exprimer cela : il aurait ouvert l'étape à tous ceux qui peuvent être imputés, sur tous les
     * dossiers. La comparaison porte donc sur le titulaire inscrit à l'imputation.</p>
     *
     * <p>L'administration et la responsabilité qualité passent outre : c'est ce qui permet de
     * débloquer un dossier dont le titulaire est absent, parti, ou n'existe plus.</p>
     */
    private boolean estLeTitulaire(ExecutionContext<IWorkflowData> pContexte) {
        if (peutDeciderPartout()) {
            return true;
        }

        if (!(pContexte.getData() instanceof WorkflowValidationInstance instance)) {
            return false;
        }

        String titulaire = instance.getTitulaireId();
        if (titulaire == null || titulaire.isBlank()) {
            // Étape réservée au titulaire sur un dossier qui n'en a pas : personne ne peut décider,
            // et c'est préférable à l'ouvrir à tous. Le blocage se lève par l'administration.
            log.warn("Le dossier {} atteint une étape réservée à son titulaire sans qu'aucun ne soit désigné.",
                    instance.getResourceId());
            return false;
        }

        return titulaire.equals(SecurityUtils.getCurrentUserId());
    }

    /**
     * L'appelant est-il celui qui a ouvert ce dossier ?
     *
     * <p>Soumettre sa propre déclaration est un acte personnel : réservé au rôle {@code AGENT}, il
     * ouvrait le brouillon de chacun à tous les autres. Et réservé au <i>titulaire</i>, il aurait
     * cessé d'ouvrir à son auteur dès que l'imputation en désigne un autre — or le circuit ramène le
     * dossier à son auteur quand on le lui renvoie.</p>
     *
     * <p>Le créateur est inscrit à l'ouverture et jamais réécrit : la même étape lui reste donc
     * ouverte au premier comme au troisième aller-retour.</p>
     *
     * <p>L'administration passe outre, comme pour le titulaire : c'est le moyen de débloquer un
     * dossier dont l'auteur a quitté l'organisation.</p>
     */
    private boolean estLeCreateur(ExecutionContext<IWorkflowData> pContexte) {
        if (peutDeciderPartout()) {
            return true;
        }

        if (!(pContexte.getData() instanceof WorkflowValidationInstance instance)) {
            return false;
        }

        String createur = instance.getCreateurId();
        if (createur == null || createur.isBlank()) {
            // Circuit ouvert avant que le créateur ne soit inscrit, ou ouvert hors requête
            // utilisateur : personne ne peut décider, ce qui vaut mieux que d'ouvrir à tous. Le
            // blocage se lève par l'administration.
            log.warn("Le dossier {} atteint une étape réservée à son créateur sans qu'aucun ne soit inscrit.",
                    instance.getResourceId());
            return false;
        }

        return createur.equals(SecurityUtils.getCurrentUserId());
    }

    /**
     * L'appelant est-il écarté de cette étape parce qu'il a lui-même soumis le dossier ?
     *
     * <p>Une étape peut nommer ses <b>co-signataires</b> : les personnes dont la signature vaut, à
     * cet endroit du circuit, engagement. Celle d'entre elles qui a ouvert le dossier n'y décide
     * plus — un pilote qui rédige un document ne le vérifie pas, un responsable qualité qui en
     * dépose un ne l'approuve pas. La séparation vaut pour l'étape entière et non pour l'une de ses
     * issues : l'auteur ne peut ni approuver ni rejeter son propre dépôt.</p>
     *
     * <p>Le rôle ne savait pas dire cela, et c'est tout l'objet de cette liste : l'étape de
     * vérification est confiée au rôle {@code PILOTE}, que l'auteur porte aussi — il se trouvait
     * donc habilité à vérifier son propre document. L'écarter par son <b>identité</b>, et non par
     * son rôle, laisse l'étape ouverte à tous les autres signataires.</p>
     *
     * <p>Trois façons de ne pas être concerné : l'étape ne nomme personne — c'est le cas de toutes
     * les étapes livrées, et la règle est alors inactive ; l'appelant n'est pas l'auteur du dossier ;
     * l'auteur ne compte pas parmi les co-signataires désignés, auquel cas l'habilitation ordinaire
     * tranche seule — il n'y avait rien à séparer.</p>
     *
     * <p>L'administration passe outre, comme partout ailleurs, et le journal en garde trace : une
     * organisation où une seule personne peut signer verrait sinon son dossier immobilisé sans
     * autre issue que de remanier le circuit.</p>
     */
    private boolean auteurEcarteDeLEtape(ExecutionContext<IWorkflowData> pContexte,
                                         TransitionPersistante pTransition) {
        Set<String> cosignataires = pTransition.getCosignataires();
        if (cosignataires == null || cosignataires.isEmpty()) {
            return false;
        }
        if (!(pContexte.getData() instanceof WorkflowValidationInstance instance)) {
            return false;
        }

        String appelant = SecurityUtils.getCurrentUserId();
        if (!Cosignataires.ecarteLAuteur(cosignataires, instance.getCreateurId(), appelant)) {
            // L'appelant n'est pas l'auteur, ou l'auteur ne signe pas ici : rien à séparer, et
            // l'habilitation ordinaire décidera — le plus souvent en le refusant, faute du rôle.
            return false;
        }

        if (peutDeciderPartout()) {
            log.warn("Le dossier {} est décidé par son auteur {} à une étape qui l'en écarte : "
                    + "l'administration passe outre.", instance.getResourceId(), appelant);
            return false;
        }

        // Le motif accompagne le refus jusqu'à l'appelant : sans lui, on répondrait à un pilote
        // qu'il n'a pas le rôle attendu — alors qu'il l'a, et que c'est justement pour cela qu'on
        // le lui refuse.
        pContexte.putParametre(AbstractWorkflowService.CLE_MOTIF_REFUS, motifDuRefus(pTransition));
        return true;
    }

    /** Ce qu'on répond à l'auteur qui tente de décider à une étape dont il est écarté. */
    private String motifDuRefus(TransitionPersistante pTransition) {
        String etape = pTransition.getEtatOrigine() != null ? pTransition.getEtatOrigine().getLibelle() : null;
        return "Vous avez soumis ce dossier : "
                + (etape != null && !etape.isBlank() ? "l'étape « " + etape + " » revient" : "cette étape revient")
                + " à un autre signataire que son auteur.";
    }

    /**
     * L'appelant peut-il décider à n'importe quelle étape ?
     *
     * <p>Le moyen de débloquer un dossier que son étape courante n'attribue à personne de
     * disponible. Voir tous les dossiers ne le donne pas : ce sont deux permissions distinctes, et
     * les confondre rouvrirait toutes les décisions de tous les dossiers à qui n'a besoin que de
     * les lire.</p>
     *
     * <p>Le test portait sur des noms de rôles — {@code SUPER_ADMIN} — écrits dans le code. Une
     * organisation nomme ses rôles comme elle l'entend : le privilège s'accorde désormais depuis
     * l'écran d'administration, à n'importe lequel d'entre eux.</p>
     */
    private boolean peutDeciderPartout() {
        return permissionChecker.detient(PermissionsPortee.DECIDER_PARTOUT);
    }

    /**
     * L'appelant voit-il les dossiers de toutes les structures ?
     *
     * <p>Dispense de la comparaison de structure : une fonction transverse décide dans la structure
     * où le dossier se trouve, quelle qu'elle soit. Elle ne dispense pas de porter le rôle que
     * l'étape exige — c'est {@link #peutDeciderPartout()} qui en dispense, et lui seul.</p>
     */
    private boolean voitToutesLesStructures() {
        return permissionChecker.detient(PermissionsPortee.TOUTES_STRUCTURES)
                || estLeResponsableQualiteDesigne();
    }

    /**
     * L'appelant est-il le responsable qualité que désigne le paramétrage ?
     *
     * <p>Le responsable qualité couvre l'organisme entier : sa structure d'affectation ne dit rien
     * de son périmètre. Il se reconnaissait à son nom de rôle, puis à la permission
     * {@code portee-toutes-structures} depuis que les habilitations se lisent sur les permissions.
     * Un rôle créé sur mesure, ou un royaume où le rattrapage des permissions n'a pas eu lieu, l'a
     * fait retomber dans sa structure : plus aucun dossier d'ailleurs ne lui était proposé, sans
     * que rien ne le dise.</p>
     *
     * <p>Le paramétrage de l'organisation le désigne déjà par son courriel — c'est ainsi que les
     * courriels d'étape le trouvent. La même désignation vaut ici : celui dont le courriel est
     * inscrit là est le responsable qualité, quel que soit le nom de son rôle. <b>Seule la
     * structure est levée</b> : le rôle qu'exige l'étape reste exigé, il décide sur ce que son
     * rôle ouvre, partout.</p>
     *
     * <p>Comparaison sans casse ni espaces : le courriel du jeton vient du royaume, celui du
     * paramétrage d'une saisie, et les deux ne se ressemblent qu'à ces détails près. Un
     * paramétrage muet, ou un référentiel injoignable — {@code valeur} rend alors ce qu'il tenait
     * en cache, ou rien —, ne désigne personne.</p>
     */
    private boolean estLeResponsableQualiteDesigne() {
        String courriel = SecurityUtils.getCurrentUserEmail();
        if (courriel == null || courriel.isBlank()) {
            return false;
        }
        String designe = reglagesOrganisation.valeur(ClesReglages.RESPONSABLE_QUALITE_EMAIL);
        return designe != null && designe.trim().equalsIgnoreCase(courriel.trim());
    }
}
