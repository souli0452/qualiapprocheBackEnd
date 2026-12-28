package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.evaluation.client.Annuaire;
import com.qualiapproche.evaluation.dto.AuditDto;
import com.qualiapproche.evaluation.dto.RapportGlobalDto;
import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.entities.Constat;
import com.qualiapproche.evaluation.entities.RapportGlobal;
import com.qualiapproche.evaluation.entities.Signature;
import com.qualiapproche.evaluation.entities.VisaDuRapport;
import com.qualiapproche.evaluation.enumeration.StatutAudit;
import com.qualiapproche.evaluation.enumeration.StatutConstat;
import com.qualiapproche.evaluation.enumeration.StatutRapportGlobal;
import com.qualiapproche.evaluation.enumeration.StatutSignature;
import com.qualiapproche.evaluation.repository.AuditRepository;
import com.qualiapproche.evaluation.repository.ConstatRepository;
import com.qualiapproche.evaluation.repository.EvaluationRQAPBFRepository;
import com.qualiapproche.evaluation.repository.PlanAuditRepository;
import com.qualiapproche.evaluation.repository.PreuveConstatRepository;
import com.qualiapproche.evaluation.repository.RapportGlobalRepository;
import com.qualiapproche.evaluation.repository.SignatureRepository;
import com.qualiapproche.evaluation.repository.TypeConstatRepository;
import com.qualiapproche.storage.RenduDocument;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Le rapport d'un ou plusieurs audits, son circuit et ce que chaque pilote en voit (points 11 et 12). */
class RapportGlobalTest {

    private static final UUID DIRECTION = UUID.randomUUID();

    private final RapportGlobalRepository depot = mock(RapportGlobalRepository.class);
    private final AuditRepository depotDesAudits = mock(AuditRepository.class);
    private final AuditService audits = mock(AuditService.class);
    private final SignatureRepository signatures = mock(SignatureRepository.class);
    private final ConstatRepository constats = mock(ConstatRepository.class);
    private final CircuitsDeLAudit circuits = mock(CircuitsDeLAudit.class);
    private final VisibiliteDesAudits visibilite = mock(VisibiliteDesAudits.class);
    private final CodificationDocumentService codification = mock(CodificationDocumentService.class);
    private final ApplicationEventPublisher evenements = mock(ApplicationEventPublisher.class);
    private RapportGlobalService service;
    private RapportGlobal rapport;
    private Audit achats;
    private Audit paie;

    @BeforeEach
    void preparer() {
        Jwt jwt = Jwt.withTokenValue("jeton").header("alg", "none").subject("awa").claim("name", "Awa Traoré")
                .claim("direction_id", DIRECTION.toString()).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
        Annuaire annuaire = mock(Annuaire.class);
        when(annuaire.structure(any())).thenReturn("Processus");
        DocumentsAuditService documents = new DocumentsAuditService(audits, constats, mock(TypeConstatRepository.class),
                mock(PlanAuditRepository.class), signatures, mock(EvaluationRQAPBFRepository.class), annuaire, new RenduDocument(),
                mock(PreuveConstatRepository.class), mock(GrilleDesMentionsRQAPBF.class), mock(IdentiteDeLOrganisme.class));
        service = new RapportGlobalService(depot, depotDesAudits, audits, signatures, constats, codification, circuits, documents,
                visibilite, mock(JournalDeLAudit.class), evenements);
        rapport = RapportGlobal.builder().reference("QS-RAP-2027-001").intitule("Audits du 1er trimestre")
                .synthese("Synthese commune des deux audits").build();
        rapport.setId(UUID.randomUUID());
        rapport.setDirectionId(DIRECTION);
        when(depot.findById(rapport.getId())).thenReturn(Optional.of(rapport));
        when(depot.save(any())).thenAnswer(i -> i.getArgument(0));
        achats = audit("AUD-ACHATS");
        paie = audit("AUD-PAIE");
        when(depotDesAudits.findAllByRapportGlobalIdOrderByDateDebutPrevueAsc(rapport.getId())).thenReturn(new ArrayList<>(List.of(achats, paie)));
        when(visibilite.voit(any())).thenReturn(true);
        when(visibilite.voitLeRapport(any())).thenReturn(true);
        when(circuits.soumettre(any(), any(), any(), any(), any())).thenReturn("Vérification du rapport");
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    private Audit audit(String reference) {
        Audit a = Audit.builder().reference(reference).statut(StatutAudit.EN_COURS).processusId(UUID.randomUUID())
                .conclusionsRapport("Conclusion propre a " + reference).dateDebutPrevue(LocalDate.of(2027, 2, 1))
                .dateFinPrevue(LocalDate.of(2027, 2, 2)).rapportGlobal(rapport).build();
        a.setId(UUID.randomUUID());
        when(audits.sienOuRien(a.getId())).thenReturn(a);
        when(audits.exigerRapportLisible(a.getId())).thenReturn(a);
        when(audits.lire(a.getId())).thenReturn(AuditDto.builder().id(a.getId()).reference(reference).build());
        when(constats.countByAuditIdAndStatutIn(a.getId(), List.of(StatutConstat.PUBLIE))).thenReturn(1L);
        Constat c = Constat.builder().audit(a).statut(StatutConstat.PUBLIE).observation("Observation de " + reference).build();
        c.setId(UUID.randomUUID());
        when(constats.findAllByAuditIdAndStatutOrderByDateSaisieAsc(a.getId(), StatutConstat.PUBLIE)).thenReturn(List.of(c));
        return a;
    }

    private static DecisionDuCircuit decision(String issue, String etape, String nature, String commentaire) {
        return new DecisionDuCircuit(issue, etape, nature, commentaire, "x", "Un décideur");
    }

    @Test
    @DisplayName("Élaboration, vérification, approbation, diffusion : chaque visa s'inscrit, la diffusion n'arrive qu'à la fin")
    void circuitComplet() {
        service.soumettre(rapport.getId());
        assertThat(rapport.getEtape()).isEqualTo("Vérification du rapport");

        service.surDecision(rapport.getId(), decision("EN_COURS", "Approbation du rapport", "APPROUVE", null));
        assertThat(rapport.getStatut()).isEqualTo(StatutRapportGlobal.EN_VALIDATION);
        verify(evenements, never()).publishEvent(any());

        service.surDecision(rapport.getId(), decision("APPROVED", null, "APPROUVE", null));
        service.surDecision(rapport.getId(), decision("APPROVED", null, "APPROUVE", null));
        assertThat(rapport.getStatut()).isEqualTo(StatutRapportGlobal.DIFFUSE);
        assertThat(rapport.getVisas()).extracting(VisaDuRapport::getEtape)
                .containsExactly("Élaboration", "Vérification du rapport", "Approbation du rapport");
        verify(evenements).publishEvent(new AnnoncesDuProgramme.RapportDiffuse(rapport.getId()));
    }

    @Test
    @DisplayName("Renvoyé, le rapport dit pourquoi et redevient modifiable ; resoumis, il repart sans les anciens visas")
    void renvoi() {
        service.soumettre(rapport.getId());
        assertThatThrownBy(rapport::exigerModifiable).hasMessageContaining("en validation");
        service.surDecision(rapport.getId(), decision("REJECTED", null, "REJETE", "Conclusions à préciser"));

        assertThat(rapport.getStatut()).isEqualTo(StatutRapportGlobal.A_REPRENDRE);
        assertThat(rapport.getMotifRenvoi()).isEqualTo("Conclusions à préciser");
        assertThat(rapport.getVisas().get(1).isFavorable()).isFalse();

        service.soumettre(rapport.getId());
        assertThat(rapport.getVisas()).hasSize(1);
        assertThat(rapport.getMotifRenvoi()).isNull();
    }

    @Test
    @DisplayName("Sans synthèse commune ou avec un audit sans conclusions, le rapport ne part pas")
    void soumission_controlee() {
        rapport.setSynthese(null);
        assertThatThrownBy(() -> service.soumettre(rapport.getId())).hasMessageContaining("synthèse commune");
        rapport.setSynthese("ok");
        paie.setConclusionsRapport(" ");
        assertThatThrownBy(() -> service.soumettre(rapport.getId())).hasMessageContaining("AUD-PAIE");
        verify(circuits, never()).soumettre(any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Un audit dont le rapport se signe déjà à l'ancienne n'est pas repris par un rapport global")
    void ancienCircuitRespecte() {
        achats.setRapportGlobal(null);
        when(signatures.findAllByAuditIdOrderByOrdreAsc(achats.getId()))
                .thenReturn(List.of(Signature.builder().statut(StatutSignature.EN_ATTENTE).build()));
        assertThatThrownBy(() -> service.creer(RapportGlobalDto.builder().intitule("R").auditIds(List.of(achats.getId())).build()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("circuit de signature");
    }

    @Test
    @DisplayName("Un pilote ne lit que la part de son processus : ni l'autre audit, ni la synthèse commune, à l'écran comme en PDF")
    void extraitDuPilote() throws Exception {
        rapport.setStatut(StatutRapportGlobal.DIFFUSE);
        when(visibilite.estRestreinte()).thenReturn(true);
        when(visibilite.voit(paie)).thenReturn(false);

        RapportGlobalDto lu = service.lire(rapport.getId());
        assertThat(lu.isExtrait()).isTrue();
        assertThat(lu.getSynthese()).isNull();
        assertThat(lu.getAuditIds()).containsExactly(achats.getId());
        assertThat(lu.getSections()).hasSize(1);

        assertThat(texte(service.exporter(rapport.getId(), RenduDocument.Format.PDF)))
                .contains("EXTRAIT", "Observation de AUD-ACHATS").doesNotContain("AUD-PAIE", "Synthese commune");
    }

    @Test
    @DisplayName("L'équipe reçoit le rapport entier, chaque audit sous son nom")
    void rapportEntier() throws Exception {
        assertThat(texte(service.exporter(rapport.getId(), RenduDocument.Format.PDF))).contains("Synthese commune des deux audits",
                "Observation de AUD-ACHATS", "Observation de AUD-PAIE", "Conclusion propre a AUD-PAIE");
    }

    @Test
    @DisplayName("Avant la diffusion, un pilote ne trouve pas le rapport")
    void avantDiffusion() {
        when(visibilite.estRestreinte()).thenReturn(true);
        when(visibilite.voitLeRapport(any())).thenReturn(false);
        assertThatThrownBy(() -> service.lire(rapport.getId())).hasMessageContaining("Aucun rapport");
    }

    private static String texte(DocumentsAuditService.Fichier fichier) throws Exception {
        try (var pdf = PDDocument.load(fichier.contenu())) {
            return new PDFTextStripper().getText(pdf).replaceAll("\\s+", " ");
        }
    }
}
