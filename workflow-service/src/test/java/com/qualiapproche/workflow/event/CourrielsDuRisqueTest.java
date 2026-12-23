package com.qualiapproche.workflow.event;

import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.common.messagerie.Courriels;
import com.qualiapproche.common.messagerie.DemandeDeCourriel;
import com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload;
import com.qualiapproche.workflow.config.EmailTemplateDataInitializer;
import com.qualiapproche.workflow.config.LienVersLeDossier;
import com.qualiapproche.workflow.config.WorkflowDataInitializerAcces;
import com.qualiapproche.workflow.model.EmailTemplate;
import com.qualiapproche.workflow.model.ValidationStatus;
import com.qualiapproche.workflow.model.Workflow;
import com.qualiapproche.workflow.model.WorkflowStep;
import com.qualiapproche.workflow.model.WorkflowTransition;
import com.qualiapproche.workflow.model.WorkflowValidationInstance;
import com.qualiapproche.workflow.repository.EmailTemplateRepository;
import com.qualiapproche.workflow.repository.WorkflowStepRepository;
import com.qualiapproche.workflow.repository.WorkflowValidationInstanceRepository;
import com.qualiapproche.workflow.service.ContenusLivres;
import com.qualiapproche.workflow.service.CopieAuResponsableQualite;
import com.qualiapproche.workflow.service.DescriptionsDesDossiers;
import com.qualiapproche.workflow.service.DestinatairesEtapeService;
import com.qualiapproche.workflow.service.RenduDesCourriels;
import com.qualiapproche.workflow.service.StructureUtilisateurService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Les courriels du module Risques, tels que le guide les décrit (section 6) : à qui chaque décision
 * s'annonce, qui est en copie, sous quel objet — avec le vrai circuit et les vrais modèles livrés.
 */
class CourrielsDuRisqueTest {

    private final UUID risque = UUID.randomUUID();
    private final DestinatairesEtapeService annuaire = mock(DestinatairesEtapeService.class);
    private final WorkflowValidationInstanceRepository instances = mock(WorkflowValidationInstanceRepository.class);
    private final WorkflowStepRepository etapes = mock(WorkflowStepRepository.class);
    private final EmailTemplateRepository modeles = mock(EmailTemplateRepository.class);
    private final DescriptionsDesDossiers descriptions = mock(DescriptionsDesDossiers.class);
    private final Courriels courriels = mock(Courriels.class);
    private NotificateurEtapeParEmail notificateur;
    private WorkflowValidationInstance instance;

    @BeforeEach
    void preparer() {
        Map<String, String> valeurs = new HashMap<>(Map.of("intitule", "Rupture de stock", "niveauCriticite", "Élevé",
                "criticiteActuelle", "12 (Élevé)", "dateProchaineRevue", "15/07/2027"));
        valeurs.putAll(Map.of("declarantId", "declarant", "responsableId", "responsable", "piloteId", "pilote"));
        when(descriptions.valeurs(any(), any())).thenReturn(valeurs);
        when(annuaire.destinataire(anyString())).thenAnswer(i -> List.of(personne(i.getArgument(0))));
        when(annuaire.destinatairesDuRole(anyString(), any())).thenAnswer(i -> List.of(personne(i.getArgument(0))));
        ContenusLivres contenus = new ContenusLivres();
        when(modeles.findByCode(anyString())).thenAnswer(i -> EmailTemplateDataInitializer.definition(i.getArgument(0))
                .map(d -> EmailTemplate.builder().code(d.code()).subject(d.subject())
                        .contenu(contenus.pour(d.code()).orElseThrow()).build()));
        // Le titulaire est encore celui de l'étape quittée : le module le redésigne après coup.
        instance = WorkflowValidationInstance.builder().id(UUID.randomUUID()).resourceId(risque.toString())
                .resourceType("RISQUE").referenceLisible("R-2026-001").titulaireId("ancien-titulaire")
                .createurId("declarant").structureId("achats").etatCode("0").etapeEntreeLe(LocalDateTime.now()).build();
        when(instances.findById(instance.getId())).thenReturn(Optional.of(instance));

        StructureUtilisateurService structures = mock(StructureUtilisateurService.class);
        notificateur = new NotificateurEtapeParEmail(modeles, courriels, mock(RenduDesCourriels.class),
                mock(CopieAuResponsableQualite.class),
                new DestinatairesDeLEtape(annuaire, instances, structures, descriptions), annuaire,
                new LienVersLeDossier(), instances, structures, descriptions, etapes);
    }

    private static DestinataireDto personne(String id) {
        return DestinataireDto.builder().userId(id).email(id + "@test").nomComplet(id).build();
    }

    @ParameterizedTest(name = "{0} / {1} → {2}, copie {3}")
    @DisplayName("Chaque décision du circuit s'annonce à qui le guide le dit")
    @CsvSource(nullValues = "-", value = {
            "RISQUE_IDENTIFICATION, SOUMETTRE,                 responsable,         RESPONSABLE_QUALITE,                        risqueAAnalyser",
            "RISQUE_ANALYSE,        PROPOSER_A_LA_VALIDATION,  RESPONSABLE_QUALITE, -,                                          risqueAValider",
            "RISQUE_ANALYSE,        REFUSER_LA_RESPONSABILITE, RESPONSABLE_QUALITE, -,                                          risqueAReaffecter",
            // La fiche nomme encore celui qui a refusé : c'est le titulaire du circuit qu'on prévient.
            "RISQUE_REAFFECTATION,  REAFFECTER_LE_RISQUE,      ancien-titulaire,    -,                                          risqueAAnalyser",
            "RISQUE_VALIDATION,     VALIDER_LE_TRAITEMENT,     responsable,         'declarant,pilote',                         risqueATraiter",
            "RISQUE_VALIDATION,     ACCEPTER_LE_RISQUE,        responsable,         'declarant,pilote',                         risqueAccepte",
            "RISQUE_VALIDATION,     RENVOYER_A_L_ANALYSE,      responsable,         -,                                          risqueACompleter",
            "RISQUE_VALIDATION,     REJETER_LE_RISQUE,         declarant,           responsable,                                risqueRejete",
            "RISQUE_VALIDATION,     TRANSMETTRE_A_LA_DIRECTION, DIRECTION,          RISK_MANAGER,                               risqueAArbitrer",
            "RISQUE_TRAITEMENT,     TRAITEMENT_REALISE,        pilote,              responsable,                                risqueASuivre",
            "RISQUE_SUIVI,          DEMANDER_LA_REEVALUATION,  responsable,         -,                                          risqueAReevaluer",
            "RISQUE_REEVALUATION,   PROPOSER_LA_CLOTURE,       RISK_MANAGER,        -,                                          risqueACloturer",
            "RISQUE_REEVALUATION,   RELANCER_LE_TRAITEMENT,    responsable,         RESPONSABLE_QUALITE,                        risqueCibleNonAtteinte",
            "RISQUE_CLOTURE,        METTRE_SOUS_SURVEILLANCE,  responsable,         'declarant,pilote,RESPONSABLE_QUALITE',     risqueSousSurveillance",
            "RISQUE_CLOTURE,        CLORE_LE_RISQUE,           responsable,         'declarant,pilote,RESPONSABLE_QUALITE',     risqueClos",
            "RISQUE_CLOTURE,        REFUSER_LA_CLOTURE,        responsable,         -,                                          risqueClotureRefusee"})
    void decision(String depuis, String action, String destinataire, String copies, String modele) {
        WorkflowTransition decision = transition(depuis, action);
        WorkflowStep etape = decision.getToStep() == null ? decision.getFromStep() : decision.getToStep();

        notificateur.notifier(etape, decision, evenement());

        ArgumentCaptor<String> sujet = ArgumentCaptor.forClass(String.class);
        verify(courriels).envoyerGabarit(org.mockito.ArgumentMatchers.eq(destinataire + "@test"),
                org.mockito.ArgumentMatchers.eq(copies == null ? null : String.join(",",
                        java.util.Arrays.stream(copies.split(",")).map(c -> c + "@test").toList())),
                sujet.capture(), any(EmailTemplatePayload.class), org.mockito.ArgumentMatchers.eq("etape-" + modele));
        assertThat(sujet.getValue()).startsWith("[QualiSira] ").contains("R-2026-001 : Rupture de stock");
    }

    @Test
    @DisplayName("Sans pilote nommé, le suivi s'annonce au titulaire du dossier")
    void sansPilote() {
        when(descriptions.valeurs(any(), any())).thenReturn(Map.of("responsableId", "responsable"));
        WorkflowTransition decision = transition("RISQUE_TRAITEMENT", "TRAITEMENT_REALISE");

        notificateur.notifier(decision.getToStep(), decision, evenement());

        verify(courriels).envoyerGabarit(org.mockito.ArgumentMatchers.eq("ancien-titulaire@test"), any(), any(),
                any(EmailTemplatePayload.class), any());
    }

    @Test
    @DisplayName("Un courriel demandé par le module : pilote et responsable, la copie une seule fois")
    void demande() {
        when(instances.findTopByResourceIdAndStatusOrderByStartedAtDesc(risque.toString(), ValidationStatus.EN_COURS))
                .thenReturn(Optional.of(instance));

        notificateur.surDemande(DemandeDeCourriel.builder().modele("risqueAlerteIndicateur").typeRessource("RISQUE")
                .ressourceId(risque).destinataires("@PILOTE,@RESPONSABLE").copies("RISK_MANAGER,@PILOTE")
                .valeurs(Map.of("observation", "Le KRI vaut 9.")).build());

        ArgumentCaptor<EmailTemplatePayload> contenu = ArgumentCaptor.forClass(EmailTemplatePayload.class);
        verify(courriels).envoyerGabarit(org.mockito.ArgumentMatchers.eq("pilote@test"),
                org.mockito.ArgumentMatchers.eq("RISK_MANAGER@test"), any(), contenu.capture(), any());
        verify(courriels).envoyerGabarit(org.mockito.ArgumentMatchers.eq("responsable@test"),
                org.mockito.ArgumentMatchers.isNull(), any(), any(EmailTemplatePayload.class), any());
        assertThat(contenu.getValue().metadata()).anyMatch(l -> "Le KRI vaut 9.".equals(l.value()));
    }

    @Test
    @DisplayName("Une demande sans destinataire joignable n'envoie rien, même s'il y a des copies")
    void demandeSansDestinataire() {
        when(annuaire.destinatairesDuRole(anyString(), any())).thenReturn(List.of());

        notificateur.surDemande(DemandeDeCourriel.builder().modele("remonteeAQualifier")
                .destinataires("RISK_MANAGER").copies("@PILOTE").build());

        verify(courriels, never()).envoyerGabarit(any(), any(), any(), any(EmailTemplatePayload.class), any());
    }

    private WorkflowTransition transition(String depuis, String action) {
        Workflow circuit = WorkflowDataInitializerAcces.circuitRisque();
        long rang = 1;
        for (WorkflowStep etape : circuit.getSteps()) {
            etape.setId(rang++);
        }
        return circuit.getSteps().stream().filter(e -> depuis.equals(e.getCode()))
                .flatMap(e -> e.getTransitions().stream()).filter(t -> action.equals(t.getCode()))
                .findFirst().orElseThrow();
    }

    private TransitionFranchieEvent evenement() {
        TransitionFranchieEvent event = new TransitionFranchieEvent(WorkflowValidationInstance.class.getName(),
                instance.getId().toString(), "circuit", "1", "1", "2", "valideur", "Commentaire");
        event.setResourceId(risque.toString());
        event.setResourceType("RISQUE");
        return event;
    }
}
