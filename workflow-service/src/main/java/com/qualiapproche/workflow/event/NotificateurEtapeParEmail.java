package com.qualiapproche.workflow.event;

import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.workflow.model.EmailTemplate;
import com.qualiapproche.workflow.model.WorkflowStep;
import com.qualiapproche.workflow.model.WorkflowValidationInstance;
import com.qualiapproche.workflow.repository.EmailTemplateRepository;
import com.qualiapproche.workflow.config.LienVersLeDossier;
import com.qualiapproche.common.messagerie.Courriels;
import com.qualiapproche.common.messagerie.DemandeDeCourriel;
import com.qualiapproche.workflow.model.ValidationStatus;
import com.qualiapproche.workflow.repository.WorkflowStepRepository;
import com.qualiapproche.workflow.service.DescriptionsDesDossiers;
import com.qualiapproche.workflow.service.CopieAuResponsableQualite;
import com.qualiapproche.workflow.service.EcheanceDEtape;
import com.qualiapproche.workflow.service.RenduDesCourriels;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import com.qualiapproche.workflow.repository.WorkflowValidationInstanceRepository;

/**
 * Prévient par courriel les responsables de l'étape qu'un dossier vient d'atteindre.
 *
 * <p>Bean à part entière, et non méthode de {@link WorkflowEventListener} : {@code @Async} ne
 * s'applique qu'aux appels passant par le proxy Spring, dont un appel d'une méthode à l'autre au
 * sein d'une même classe s'affranchit. L'envoi serait resté synchrone. La séparation vaut par
 * ailleurs pour elle-même — l'écouteur dépose les rappels du circuit, composer un
 * courriel est un autre métier.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NotificateurEtapeParEmail {

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final EmailTemplateRepository emailTemplateRepository;
    private final Courriels courriels;
    private final RenduDesCourriels rendu;
    private final CopieAuResponsableQualite copieAuResponsableQualite;
    private final DestinatairesDeLEtape destinatairesDeLEtape;
    private final com.qualiapproche.workflow.service.DestinatairesEtapeService destinatairesEtapeService;
    /** Adresse du dossier dans le frontal, par type de ressource : le bouton des courriels. */
    private final LienVersLeDossier lienVersLeDossier;
    private final WorkflowValidationInstanceRepository
            validationInstanceRepository;
    private final com.qualiapproche.workflow.service.StructureUtilisateurService structureUtilisateurService;
    private final DescriptionsDesDossiers descriptions;
    private final WorkflowStepRepository stepRepository;

    /**
     * Compose et envoie le courriel d'étape à chacun de ses responsables.
     *
     * <p>Les destinataires sont résolus auprès de user-service à partir du rôle responsable de
     * l'étape. L'adresse était auparavant fabriquée en accolant le nom du rôle à un domaine
     * ({@code role_VERIFICATEUR@qualiapproche.com}), une boîte qui n'a jamais existé : aucune
     * notification n'atteignait son destinataire, et rien ne le signalait — un envoi vers une
     * adresse syntaxiquement valide n'échoue pas.</p>
     *
     * <p>Asynchrone : l'envoi se déroulait sur le fil de la requête HTTP, après commit, la
     * réponse à l'utilisateur attendant donc le serveur SMTP. Le multiplier par le nombre de
     * responsables aurait rendu ce délai franchement visible.</p>
     */
    @Async
    public void notifier(WorkflowStep step, TransitionFranchieEvent event) {
        notifier(step, null, event);
    }

    @Async
    public void notifier(WorkflowStep step, com.qualiapproche.workflow.model.WorkflowTransition transition,
                         TransitionFranchieEvent event) {
        String templateCode = transition != null && transition.getEmailTemplateCode() != null
                && !transition.getEmailTemplateCode().isBlank()
                ? transition.getEmailTemplateCode() : step.getEmailTemplateCode();
        if (templateCode == null || templateCode.isBlank()) {
            return;
        }
        List<DestinataireDto> copies = transition == null ? List.of()
                : destinatairesDeLEtape.designes(transition.getCopieCourriel(), event, null, Map.of());
        expedier(step, templateCode, event, destinatairesDeLEtape.resoudre(step, transition, event), copies, Map.of());
    }

    /** Relance ou escalade, dont les destinataires ont déjà été résolus par la tâche quotidienne. */
    @Async
    public void notifier(WorkflowStep step, String templateCode, TransitionFranchieEvent event,
                         List<DestinataireDto> destinataires) {
        expedier(step, templateCode, event, destinataires, List.of(), Map.of());
    }

    /**
     * Un courriel demandé par un module, hors de tout franchissement. Synchrone : l'appelant consomme
     * un message du courtier, et le dépôt dans la boîte d'envoi doit tenir dans sa transaction.
     */
    public void surDemande(DemandeDeCourriel demande) {
        String ressource = demande.getRessourceId() == null ? null : demande.getRessourceId().toString();
        WorkflowValidationInstance instance = ressource == null ? null : validationInstanceRepository
                .findTopByResourceIdAndStatusOrderByStartedAtDesc(ressource, ValidationStatus.EN_COURS).orElse(null);
        String etat = instance == null ? null : instance.getEtatCode();
        WorkflowStep etape = etat == null || !etat.matches("\\d+") ? new WorkflowStep()
                : stepRepository.findById(Long.valueOf(etat)).orElseGet(WorkflowStep::new);
        TransitionFranchieEvent event = new TransitionFranchieEvent(WorkflowValidationInstance.class.getName(),
                instance == null ? "" : instance.getId().toString(), null, null, etat, etat, null, null);
        event.setResourceId(ressource);
        event.setResourceType(demande.getTypeRessource());

        Map<String, String> valeurs = demande.getValeurs() == null ? Map.of() : demande.getValeurs();
        expedier(etape, demande.getModele(), event,
                destinatairesDeLEtape.designes(demande.getDestinataires(), event, demande.getStructureId(), valeurs),
                destinatairesDeLEtape.designes(demande.getCopies(), event, demande.getStructureId(), valeurs), valeurs);
    }

    private void expedier(WorkflowStep step, String templateCode, TransitionFranchieEvent event,
                          List<DestinataireDto> destinataires, List<DestinataireDto> copies,
                          Map<String, String> fournies) {
        if (templateCode == null || templateCode.isBlank()) {
            return;
        }

        EmailTemplate template = emailTemplateRepository.findByCode(templateCode).orElse(null);
        if (template == null) {
            log.warn("Modèle d'e-mail introuvable pour le code '{}'.", templateCode);
            return;
        }
        if (destinataires.isEmpty()) {
            log.warn("Étape « {} » : aucun destinataire joignable pour le courriel {}.",
                    step.getNomEtape(), templateCode);
            return;
        }

        // Les copies n'accompagnent que le premier envoi : un courriel part par destinataire, et une
        // personne en copie le recevrait autant de fois.
        String enCopie = adressesEnCopie(copies, destinataires);
        for (DestinataireDto destinataire : destinataires) {
            try {
                Map<String, String> variables = variables(template, step, event, destinataire);
                fournies.forEach((nom, valeur) -> {
                    if (valeur != null) {
                        variables.put(nom, valeur);
                    }
                });
                String copie = joindre(copieAuResponsableQualite.pour(event.getResourceType()), enCopie);
                enCopie = null;
                String sujet = RenduDesCourriels.sujet(template.getSubject(), variables);
                if (template.getContenu() != null) {
                    courriels.envoyerGabarit(destinataire.getEmail(), copie, sujet,
                            com.qualiapproche.workflow.service.RemplissageDuContenu.remplir(template.getContenu(), variables),
                            "etape-" + templateCode);
                } else {
                    courriels.envoyer(destinataire.getEmail(), copie, sujet,
                            rendu.corps(template.getBody(), variables), "etape-" + templateCode);
                }
            } catch (Exception e) {
                log.error("Courriel d'étape '{}' non déposé pour {} à l'étape '{}' : {}",
                        templateCode, destinataire.getEmail(), step.getNomEtape(), e.getMessage());
            }
        }
    }

    /** Les adresses en copie, sans celles qui reçoivent déjà le courriel. */
    private static String adressesEnCopie(List<DestinataireDto> copies, List<DestinataireDto> destinataires) {
        String adresses = copies.stream().map(DestinataireDto::getEmail)
                .filter(c -> destinataires.stream().noneMatch(d -> c.equalsIgnoreCase(d.getEmail())))
                .collect(Collectors.joining(","));
        return adresses.isEmpty() ? null : adresses;
    }

    private static String joindre(String responsableQualite, String autres) {
        if (responsableQualite == null || responsableQualite.isBlank()) {
            return autres;
        }
        if (autres == null) {
            return responsableQualite;
        }
        return List.of(autres.split(",")).stream().anyMatch(a -> a.equalsIgnoreCase(responsableQualite.trim()))
                ? autres : responsableQualite.trim() + "," + autres;
    }

    /**
     * Valeurs exposées au gabarit.
     *
     * <p>Les noms suivent ceux qu'emploient les gabarits livrés — {@code fullName}, {@code link},
     * {@code observation} : les précédents ({@code user}, {@code entityId}, {@code etatApres})
     * n'y figuraient nulle part et n'auraient rien rempli. Les anciens noms sont conservés en plus
     * des nouveaux, pour les gabarits qu'un administrateur aurait écrits en s'y fiant.</p>
     */
    private Map<String, String> variables(EmailTemplate template, WorkflowStep step,
                                          TransitionFranchieEvent event, DestinataireDto destinataire) {
        // D'abord ce que le module dit du dossier : les noms ci-dessous, propres au franchissement, priment.
        Map<String, String> variables = new HashMap<>(descriptions.valeurs(event.getResourceId(), event.getEntityId()));
        // Noms attendus par les gabarits livrés.
        variables.put("fullName", destinataire.getNomComplet());
        variables.put("link", lienVersLaRessource(event));
        variables.put("observation", event.getCommentaire());
        variables.put("subject", template.getSubject());
        // La référence lisible du dossier, transmise par le module à l'ouverture du circuit.
        // « numeroNc » est le nom qu'emploient les gabarits livrés ; « reference » le nom neutre,
        // pour les gabarits de documents et de demandes.
        String reference = destinatairesDeLEtape.surLInstance(event, WorkflowValidationInstance::getReferenceLisible);
        variables.put("numeroNc", reference);
        variables.put("reference", reference);

        // Qui vient de décider. Les gabarits livrés le nomment — « soumise par X », « mise en œuvre
        // par Y » : sans lui, chaque message décrivait une action dont l'auteur restait anonyme, et
        // le destinataire devait ouvrir le dossier rien que pour savoir à qui répondre.
        variables.put("auteur", nomDeLAuteur(event));

        // Contexte du franchissement, pour les gabarits propres au workflow.
        variables.put("etape", step.getNomEtape());
        LocalDate echeance = echeance(step, event);
        variables.put("dateEcheance", echeance == null ? "" : echeance.format(JOUR));
        variables.put("joursRestants", echeance == null ? ""
                : String.valueOf(Math.abs(ChronoUnit.DAYS.between(LocalDate.now(), echeance))));
        variables.put("resourceId", event.getResourceId());
        variables.put("resourceType", event.getResourceType());

        // Conservés par compatibilité avec d'éventuels gabarits existants.
        variables.put("user", destinataire.getNomComplet());
        variables.put("entityId", event.getEntityId());
        variables.put("etatAvant", event.getEtatAvant());
        variables.put("etatApres", step.getNomEtape());
        variables.put("auteurId", event.getAuteurId());
        variables.put("commentaire", event.getCommentaire());
        return variables;
    }

    /**
     * Nom de la personne qui vient de décider, lu chez user-service.
     *
     * <p>Une chaîne vide plutôt que l'identifiant technique quand il est introuvable : « soumise par
     * 8f3c-… » ne dit rien à personne, et le gabarit se lit encore sans le nom.</p>
     */
    private String nomDeLAuteur(TransitionFranchieEvent event) {
        List<DestinataireDto> auteur = destinatairesEtapeService.destinataire(event.getAuteurId());
        return auteur.isEmpty() || auteur.get(0).getNomComplet() == null
                ? "" : auteur.get(0).getNomComplet();
    }

    /** L'échéance de l'étape où se trouve le dossier ; {@code null} sans délai, ou s'il n'y est plus. */
    private LocalDate echeance(WorkflowStep step, TransitionFranchieEvent event) {
        String date = destinatairesDeLEtape.surLInstance(event, instance -> {
            if (step.getId() == null || !step.getId().toString().equals(instance.getEtatCode())
                    || instance.getEtapeEntreeLe() == null) {
                return null;
            }
            LocalDate echeance = EcheanceDEtape.de(step, instance.getEtapeEntreeLe().toLocalDate());
            return echeance == null ? null : echeance.toString();
        });
        return date == null ? null : LocalDate.parse(date);
    }

    /** Adresse du dossier dans le frontal — vide plutôt qu'un lien mort. */
    private String lienVersLaRessource(TransitionFranchieEvent event) {
        return lienVersLeDossier.pour(event.getResourceType(), event.getResourceId());
    }
}
