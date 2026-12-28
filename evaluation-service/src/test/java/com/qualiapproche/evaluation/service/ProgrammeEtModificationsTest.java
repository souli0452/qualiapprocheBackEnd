package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.evaluation.dto.DemandeDeModificationDto;
import com.qualiapproche.evaluation.dto.LigneDeModificationDto;
import com.qualiapproche.evaluation.dto.ProgrammeAuditDto;
import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.entities.Auditeur;
import com.qualiapproche.evaluation.entities.DemandeDeModification;
import com.qualiapproche.evaluation.entities.ProgrammeAudit;
import com.qualiapproche.evaluation.enumeration.NatureDeModification;
import com.qualiapproche.evaluation.enumeration.StatutAudit;
import com.qualiapproche.evaluation.enumeration.StatutDemande;
import com.qualiapproche.evaluation.enumeration.StatutProgramme;
import com.qualiapproche.evaluation.repository.AuditRepository;
import com.qualiapproche.evaluation.repository.AuditeurRepository;
import com.qualiapproche.evaluation.repository.DemandeDeModificationRepository;
import com.qualiapproche.evaluation.repository.LigneDeModificationRepository;
import com.qualiapproche.evaluation.repository.ProgrammeAuditRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Le programme annuel et ses demandes de modification (rapport d'observations, points 2 et 3). */
class ProgrammeEtModificationsTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final DecisionDuCircuit APPROUVE = new DecisionDuCircuit("APPROVED", null, "APPROUVE", null, "dg", "La directrice");
    private static final DecisionDuCircuit REFUSE = new DecisionDuCircuit("REJECTED", null, "REJETE", "Trop tard", "dg", "La directrice");

    private final ProgrammeAuditRepository depot = mock(ProgrammeAuditRepository.class);
    private final AuditRepository depotDesAudits = mock(AuditRepository.class);
    private final AuditService audits = mock(AuditService.class);
    private final CircuitsDeLAudit circuits = mock(CircuitsDeLAudit.class);
    private final JournalDeLAudit journal = mock(JournalDeLAudit.class);
    private final VisibiliteDesAudits visibilite = mock(VisibiliteDesAudits.class);
    private final ApplicationEventPublisher evenements = mock(ApplicationEventPublisher.class);
    private final CodificationDocumentService codification = mock(CodificationDocumentService.class);
    private final DemandeDeModificationRepository depotDesDemandes = mock(DemandeDeModificationRepository.class);
    private final LigneDeModificationRepository lignes = mock(LigneDeModificationRepository.class);
    private final AuditeurService auditeurs = mock(AuditeurService.class);
    private final AuditeurRepository vivier = mock(AuditeurRepository.class);
    private final com.qualiapproche.common.config.PermissionChecker permissions =
            mock(com.qualiapproche.common.config.PermissionChecker.class);

    private final ProgrammeAuditService programmes = new ProgrammeAuditService(depot, depotDesAudits, audits, codification, circuits,
            journal, visibilite, evenements);
    private final DemandeDeModificationService demandes = new DemandeDeModificationService(depotDesDemandes, lignes, programmes, depot,
            depotDesAudits, audits, auditeurs, vivier, circuits, journal, visibilite, evenements, permissions);

    private final List<Audit> auProgramme = new ArrayList<>();
    private ProgrammeAudit programme;
    private Auditeur awa;
    private Auditeur issa;

    @BeforeEach
    void preparer() {
        Jwt jwt = Jwt.withTokenValue("jeton").header("alg", "none").subject("rq").claim("direction_id", DIRECTION.toString()).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
        programme = ProgrammeAudit.builder().reference("QS-PRG-2027-001").annee(2027).intitule("Programme 2027").build();
        programme.setId(UUID.randomUUID());
        programme.setDirectionId(DIRECTION);
        when(depot.findById(programme.getId())).thenReturn(Optional.of(programme));
        when(depot.save(any())).thenAnswer(i -> i.getArgument(0));
        when(depotDesAudits.findAllByProgrammeIdOrderByDateDebutPrevueAsc(programme.getId())).thenReturn(auProgramme);
        when(depotDesDemandes.save(any())).thenAnswer(i -> {
            DemandeDeModification d = i.getArgument(0);
            if (d.getId() == null) {
                d.setId(UUID.randomUUID());
            }
            when(depotDesDemandes.findById(d.getId())).thenReturn(Optional.of(d));
            return d;
        });
        when(visibilite.voit(any())).thenReturn(true);
        when(permissions.detient("audit-write")).thenReturn(true);
        awa = auditeur("awa");
        issa = auditeur("issa");
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    private Auditeur auditeur(String compte) {
        Auditeur a = Auditeur.builder().utilisateurId(compte).build();
        a.setId(UUID.randomUUID());
        when(auditeurs.sienOuRien(a.getId())).thenReturn(a);
        when(vivier.findById(a.getId())).thenReturn(Optional.of(a));
        return a;
    }

    private Audit audit(String reference, StatutAudit statut, ProgrammeAudit dansLe) {
        Audit a = Audit.builder().reference(reference).statut(statut).processusId(UUID.randomUUID()).responsableEquipe(awa)
                .dateDebutPrevue(LocalDate.of(2027, 3, 1)).dateFinPrevue(LocalDate.of(2027, 3, 3)).dureeEstimeeJours(3)
                .programme(dansLe).build();
        a.setId(UUID.randomUUID());
        when(audits.sienOuRien(a.getId())).thenReturn(a);
        if (dansLe != null) {
            auProgramme.add(a);
        }
        return a;
    }

    private DemandeDeModificationDto demande(LigneDeModificationDto ligne) {
        return DemandeDeModificationDto.builder().motif("Auditeur indisponible").lignes(List.of(ligne)).build();
    }

    private LigneDeModificationDto deplacer(Audit a) {
        return LigneDeModificationDto.builder().auditId(a.getId()).nature(NatureDeModification.MODIFICATION)
                .dateDebutPrevue(LocalDate.of(2027, 5, 10)).dateFinPrevue(LocalDate.of(2027, 5, 11))
                .responsableEquipeId(issa.getId()).build();
    }

    // ------------------------------------------------------------------ programme

    @Test
    @DisplayName("Un programme sans audit, ou dont l'équipe d'un audit ne tient pas, ne part pas à l'approbation")
    void soumission_controlee() {
        assertThatThrownBy(() -> programmes.soumettre(programme.getId())).hasMessageContaining("aucun audit");

        Audit a = audit("AUD-1", StatutAudit.PLANIFIE, programme);
        doThrow(new BusinessException("déjà engagé", HttpStatus.CONFLICT)).when(audits).verifierLEquipe(a);
        assertThatThrownBy(() -> programmes.soumettre(programme.getId())).hasMessageContaining("déjà engagé");
        verify(circuits, never()).soumettre(any(), any(), any(), any(), any());
        assertThat(programme.getStatut()).isEqualTo(StatutProgramme.BROUILLON);
    }

    @Test
    @DisplayName("L'approbation valide les audits planifiés, et eux seuls ; rejouée, elle ne refait rien")
    void approbation() {
        Audit planifie = audit("AUD-1", StatutAudit.PLANIFIE, programme);
        Audit annule = audit("AUD-2", StatutAudit.ANNULE, programme);
        programmes.soumettre(programme.getId());

        programmes.surDecision(programme.getId(), APPROUVE);
        programmes.surDecision(programme.getId(), APPROUVE);

        assertThat(programme.getStatut()).isEqualTo(StatutProgramme.APPROUVE);
        assertThat(programme.getApprouvePar()).isEqualTo("La directrice");
        assertThat(planifie.getStatut()).isEqualTo(StatutAudit.EN_PREPARATION);
        assertThat(annule.getStatut()).isEqualTo(StatutAudit.ANNULE);
        verify(evenements).publishEvent(any(AnnoncesDeLAudit.Annonce.class));
    }

    @Test
    @DisplayName("Renvoyé, le programme garde l'observation, laisse ses audits planifiés et se soumet de nouveau")
    void renvoi() {
        Audit a = audit("AUD-1", StatutAudit.PLANIFIE, programme);
        programmes.soumettre(programme.getId());
        programmes.surDecision(programme.getId(), REFUSE);

        assertThat(programme.getStatut()).isEqualTo(StatutProgramme.A_REPRENDRE);
        assertThat(programme.getObservation()).isEqualTo("Trop tard");
        assertThat(a.getStatut()).isEqualTo(StatutAudit.PLANIFIE);
        assertThat(programmes.soumettre(programme.getId()).getStatut()).isEqualTo(StatutProgramme.EN_APPROBATION);
    }

    @Test
    @DisplayName("Un audit d'une autre année, ou déjà à un autre programme, n'entre pas au programme")
    void composition() {
        Audit autreAnnee = audit("AUD-1", StatutAudit.PLANIFIE, null);
        autreAnnee.setDateDebutPrevue(LocalDate.of(2028, 1, 5));
        assertThatThrownBy(() -> programmes.composer(programme.getId(), List.of(autreAnnee.getId()))).hasMessageContaining("2028");

        ProgrammeAudit autre = ProgrammeAudit.builder().reference("QS-PRG-X").annee(2027).build();
        autre.setId(UUID.randomUUID());
        Audit pris = audit("AUD-2", StatutAudit.PLANIFIE, null);
        pris.setProgramme(autre);
        assertThatThrownBy(() -> programmes.composer(programme.getId(), List.of(pris.getId()))).hasMessageContaining("QS-PRG-X");
    }

    @Test
    @DisplayName("Un seul programme par année et par direction")
    void unParAnnee() {
        when(depot.existsByDirectionIdAndAnnee(DIRECTION, 2027)).thenReturn(true);
        assertThatThrownBy(() -> programmes.creer(ProgrammeAuditDto.builder().annee(2027).build())).hasMessageContaining("déjà un programme");
    }

    // ------------------------------------------------------------------ demandes de modification

    @Test
    @DisplayName("Tant que la demande n'est pas approuvée, l'audit garde ses dates et son responsable")
    void enAttente_rienNeChange() {
        programme.setStatut(StatutProgramme.APPROUVE);
        Audit a = audit("AUD-1", StatutAudit.EN_PREPARATION, programme);

        DemandeDeModificationDto deposee = demandes.demander(programme.getId(), demande(deplacer(a)));

        assertThat(deposee.getStatut()).isEqualTo(StatutDemande.EN_APPROBATION);
        assertThat(a.getDateDebutPrevue()).isEqualTo(LocalDate.of(2027, 3, 1));
        assertThat(a.getResponsableEquipe()).isSameAs(awa);
        verify(circuits).soumettre(eq(deposee.getId()), eq(CircuitsDeLAudit.MODIFICATION), any(), eq(DIRECTION), any());

        demandes.surDecision(deposee.getId(), REFUSE);
        assertThat(a.getResponsableEquipe()).isSameAs(awa);
        assertThat(programme.getVersion()).isEqualTo(1);
    }

    @Test
    @DisplayName("Approuvée, elle s'applique, avance la version et prévient l'ancienne équipe comme la nouvelle")
    void approuvee_sApplique() {
        programme.setStatut(StatutProgramme.APPROUVE);
        Audit a = audit("AUD-1", StatutAudit.EN_PREPARATION, programme);
        UUID id = demandes.demander(programme.getId(), demande(deplacer(a))).getId();

        demandes.surDecision(id, APPROUVE);
        demandes.surDecision(id, APPROUVE);

        assertThat(a.getDateDebutPrevue()).isEqualTo(LocalDate.of(2027, 5, 10));
        assertThat(a.getDureeEstimeeJours()).isEqualTo(2);
        assertThat(a.getResponsableEquipe()).isSameAs(issa);
        assertThat(programme.getVersion()).isEqualTo(2);
        ArgumentCaptor<Object> annonce = ArgumentCaptor.forClass(Object.class);
        verify(evenements).publishEvent(annonce.capture());
        AnnoncesDuProgramme.AuditModifie m = (AnnoncesDuProgramme.AuditModifie) annonce.getValue();
        assertThat(m.avant()).isEqualTo(Set.of("awa"));
        assertThat(m.apres()).isEqualTo(Set.of("issa"));
    }

    @Test
    @DisplayName("L'audit a démarré avant l'approbation : le changement est écarté avec sa raison, la version ne bouge pas")
    void approuveeTropTard() {
        programme.setStatut(StatutProgramme.APPROUVE);
        Audit a = audit("AUD-1", StatutAudit.EN_PREPARATION, programme);
        UUID id = demandes.demander(programme.getId(), demande(deplacer(a))).getId();
        a.setStatut(StatutAudit.EN_COURS);

        demandes.surDecision(id, APPROUVE);

        assertThat(a.getResponsableEquipe()).isSameAs(awa);
        assertThat(programme.getVersion()).isEqualTo(1);
        assertThat(demandes.lire(preparerLecture(id)).getLignes().get(0).getNonAppliquee()).contains("AUD-1");
    }

    private UUID preparerLecture(UUID id) {
        depotDesDemandes.findById(id).orElseThrow().setDirectionId(DIRECTION);
        return id;
    }

    @Test
    @DisplayName("Ajouter et annuler passent aussi par la demande")
    void ajoutEtAnnulation() {
        programme.setStatut(StatutProgramme.APPROUVE);
        Audit nouveau = audit("AUD-9", StatutAudit.PLANIFIE, null);
        Audit retire = audit("AUD-1", StatutAudit.EN_PREPARATION, programme);
        UUID id = demandes.demander(programme.getId(), DemandeDeModificationDto.builder().motif("Réorganisation").lignes(List.of(
                LigneDeModificationDto.builder().auditId(nouveau.getId()).nature(NatureDeModification.AJOUT).build(),
                LigneDeModificationDto.builder().auditId(retire.getId()).nature(NatureDeModification.ANNULATION).build())).build()).getId();
        assertThat(nouveau.getProgramme()).isNull();

        demandes.surDecision(id, APPROUVE);

        assertThat(nouveau.getProgramme()).isSameAs(programme);
        assertThat(nouveau.getStatut()).isEqualTo(StatutAudit.EN_PREPARATION);
        assertThat(retire.getStatut()).isEqualTo(StatutAudit.ANNULE);
    }

    @Test
    @DisplayName("Sans motif, sans changement réel, ou en double, la demande est refusée")
    void demandesRefusees() {
        programme.setStatut(StatutProgramme.APPROUVE);
        Audit a = audit("AUD-1", StatutAudit.EN_PREPARATION, programme);
        DemandeDeModificationDto sansMotif = demande(deplacer(a));
        sansMotif.setMotif(" ");
        assertThatThrownBy(() -> demandes.demander(programme.getId(), sansMotif)).hasMessageContaining("pourquoi");

        assertThatThrownBy(() -> demandes.demander(programme.getId(), demande(LigneDeModificationDto.builder().auditId(a.getId())
                .nature(NatureDeModification.MODIFICATION).build()))).hasMessageContaining("ne change rien");

        when(lignes.existsByAuditIdAndDemandeStatut(a.getId(), StatutDemande.EN_APPROBATION)).thenReturn(true);
        assertThatThrownBy(() -> demandes.demander(programme.getId(), demande(deplacer(a)))).hasMessageContaining("attend déjà");
    }

    @Test
    @DisplayName("Le responsable d'équipe demande à modifier l'audit qu'il mène : ni celui d'un autre, ni une annulation")
    void responsableDEquipe() {
        programme.setStatut(StatutProgramme.APPROUVE);
        when(permissions.detient("audit-write")).thenReturn(false);
        Audit a = audit("AUD-1", StatutAudit.EN_PREPARATION, programme);
        assertThatThrownBy(() -> demandes.demander(programme.getId(), demande(deplacer(a)))).hasMessageContaining("responsable");

        a.setResponsableEquipe(Auditeur.builder().utilisateurId("rq").build());
        assertThatThrownBy(() -> demandes.demander(programme.getId(), demande(LigneDeModificationDto.builder().auditId(a.getId())
                .nature(NatureDeModification.ANNULATION).build()))).hasMessageContaining("responsable");
        assertThat(demandes.demander(programme.getId(), demande(deplacer(a))).getStatut()).isEqualTo(StatutDemande.EN_APPROBATION);
    }
}
