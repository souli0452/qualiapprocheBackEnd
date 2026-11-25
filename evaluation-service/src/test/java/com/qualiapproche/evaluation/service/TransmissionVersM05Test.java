package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.dto.NonConformiteDAuditDto;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.EcartDAudit;
import com.qualiapproche.evaluation.messagerie.MessageSortant;
import com.qualiapproche.evaluation.dto.TransmissionDto;
import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.entities.Constat;
import com.qualiapproche.evaluation.entities.EvaluationRQAPBF;
import com.qualiapproche.evaluation.entities.NoeudReferentiel;
import com.qualiapproche.evaluation.entities.NotationCritere;
import com.qualiapproche.evaluation.entities.TypeAudit;
import com.qualiapproche.evaluation.entities.TypeConstat;
import com.qualiapproche.evaluation.enumeration.NiveauNotationRQAPBF;
import com.qualiapproche.evaluation.enumeration.StatutAudit;
import com.qualiapproche.evaluation.enumeration.StatutConstat;
import com.qualiapproche.evaluation.enumeration.StatutNotation;
import com.qualiapproche.evaluation.repository.ConstatRepository;
import com.qualiapproche.evaluation.repository.NotationCritereRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.junit.jupiter.api.AfterEach;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Ce qui part vers le module Non-conformités par le courtier, au nom de qui, et ce qui reste quand rien ne part. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TransmissionVersM05Test {

    @Mock private ConstatRepository constats;
    @Mock private NotationCritereRepository notations;
    @Mock private RegleEcartRQAPBFService regles;
    @Mock private BoiteDEnvoi<MessageSortant> boiteDEnvoi;

    @InjectMocks private TransmissionVersM05 transmission;

    private final UUID processus = UUID.randomUUID();
    private final UUID origineM05 = UUID.randomUUID();
    private final UUID graviteM05 = UUID.randomUUID();
    private final UUID dossier = UUID.randomUUID();
    private final UUID direction = UUID.randomUUID();

    @BeforeEach
    void preparer() {
        Jwt jwt = Jwt.withTokenValue("jeton").header("alg", "none").subject("auditeur-1")
                .claim("name", "Awa Traoré").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
        when(regles.niveauxEnEcart(any())).thenReturn(EnumSet.of(NiveauNotationRQAPBF.NON_CONFORME,
                NiveauNotationRQAPBF.A_AMELIORER));
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    /** Les messages déposés dans la boîte d'envoi, vers M05. */
    private List<EcartDAudit> deposes(int combien) {
        ArgumentCaptor<Object> contenu = ArgumentCaptor.forClass(Object.class);
        verify(boiteDEnvoi, times(combien)).deposer(eq(AdressesMessagerie.ECARTS_D_AUDIT),
                eq(AdressesMessagerie.TYPE_ECART_D_AUDIT), contenu.capture());
        return contenu.getAllValues().stream().map(EcartDAudit.class::cast).toList();
    }

    private Audit audit(UUID processusAudite) {
        Audit audit = Audit.builder().reference("AUD-2026-012").statut(StatutAudit.EN_COURS).processusId(processusAudite)
                .type(TypeAudit.builder().libelle("Audit interne").typeNonConformiteId(origineM05).build()).build();
        audit.setDirectionId(direction);
        return audit;
    }

    private Constat constatPublie(Audit audit) {
        Constat c = Constat.builder().audit(audit).statut(StatutConstat.PUBLIE)
                .observation("Registres non complétés le jour même.")
                .nature(TypeConstat.builder().libelle("Non-conformité mineure").genereNonConformite(true)
                        .niveauNonConformiteId(graviteM05).build())
                .build();
        c.setId(UUID.randomUUID());
        when(constats.findById(c.getId())).thenReturn(Optional.of(c));
        return c;
    }

    @Test
    @DisplayName("Un constat publié part au courtier : structure auditée, soumission, au nom de qui publie")
    void un_constat_publie_part_au_courtier_au_nom_de_qui_publie() {
        Constat c = constatPublie(audit(processus));

        TransmissionDto resultat = transmission.transmettre(EcartsPublies.deConstats(List.of(c.getId())));

        EcartDAudit message = deposes(1).get(0);
        NonConformiteDAuditDto ecart = message.getEcart();
        assertThat(ecart.getCleOrigine()).isEqualTo("AUDIT-CONSTAT:" + c.getId());
        assertThat(ecart.getStructureConcerneeId()).isEqualTo(processus.toString());
        assertThat(ecart.getTypeNonConformiteId()).isEqualTo(origineM05);
        assertThat(ecart.getNiveauNonConformiteId()).isEqualTo(graviteM05);
        assertThat(ecart.isSoumettre()).isTrue();
        assertThat(ecart.getJustification()).contains("AUD-2026-012", "Registres non complétés");
        assertThat(message.getAuteurId()).isEqualTo("auditeur-1");
        assertThat(message.getAuteurNom()).isEqualTo("Awa Traoré");
        assertThat(message.getDirectionId()).isEqualTo(direction);
        assertThat(resultat.getTransmis()).isEqualTo(1);
        assertThat(resultat.getRestants()).isZero();
        // Le dossier n'est inscrit qu'à la réponse du module Non-conformités.
        assertThat(c.getNonConformiteId()).isNull();
    }

    @Test
    @DisplayName("Sans requête, l'auteur est la personne qui a publié l'écart")
    void sans_requete_l_auteur_est_celui_qui_a_publie() {
        SecurityContextHolder.clearContext();
        Constat c = constatPublie(audit(processus));
        c.setCreatedById("redacteur");
        c.setUpdateById("valideur");

        transmission.transmettre(EcartsPublies.deConstats(List.of(c.getId())));

        assertThat(deposes(1).get(0).getAuteurId()).isEqualTo("valideur");
    }

    @Test
    @DisplayName("Sans processus audité rien ne part et l'écart reste à transmettre")
    void sans_processus_audite_rien_ne_part_et_l_ecart_reste_a_transmettre() {
        Constat c = constatPublie(audit(null));

        TransmissionDto resultat = transmission.transmettre(EcartsPublies.deConstats(List.of(c.getId())));

        verify(boiteDEnvoi, never()).deposer(any(), any(), any());
        assertThat(resultat.getEchecs()).singleElement().asString().contains("processus audité");
        assertThat(c.getNonConformiteId()).isNull();
    }

    @Test
    @DisplayName("Un écart déjà transmis ne repart pas")
    void un_ecart_deja_transmis_ne_repart_pas() {
        Constat c = constatPublie(audit(processus));
        c.setNonConformiteId(UUID.randomUUID());

        transmission.transmettre(EcartsPublies.deConstats(List.of(c.getId())));

        verify(boiteDEnvoi, never()).deposer(any(), any(), any());
    }

    @Test
    @DisplayName("La réponse du module Non-conformités s'inscrit sur le constat ou le critère d'origine")
    void la_reponse_s_inscrit_sur_l_ecart() {
        Constat c = constatPublie(audit(processus));
        NotationCritere n = notationPubliee(NiveauNotationRQAPBF.NON_CONFORME);

        transmission.inscrire("AUDIT-CONSTAT:" + c.getId(), dossier, "NFQT-DOC-2026-00001");
        transmission.inscrire("AUDIT-RQAPBF:" + n.getId(), dossier, "NFQT-DOC-2026-00002");
        transmission.inscrire("AUTRE:" + UUID.randomUUID(), UUID.randomUUID(), "X");

        assertThat(c.getNonConformiteId()).isEqualTo(dossier);
        assertThat(c.getNumeroNonConformite()).isEqualTo("NFQT-DOC-2026-00001");
        assertThat(n.getNonConformiteId()).isEqualTo(dossier);
        assertThat(n.getNumeroNonConformite()).isEqualTo("NFQT-DOC-2026-00002");
        verify(constats).save(c);
        verify(notations).save(n);
    }

    private NotationCritere notationPubliee(NiveauNotationRQAPBF niveau) {
        EvaluationRQAPBF evaluation = EvaluationRQAPBF.builder().audit(audit(processus)).build();
        NoeudReferentiel critere = NoeudReferentiel.builder().code("E1.1-C1").libelle("Texte d'organisation").build();
        NotationCritere n = NotationCritere.builder().evaluation(evaluation).noeud(critere)
                .niveau(niveau).statut(StatutNotation.PUBLIE).build();
        n.setId(UUID.randomUUID());
        when(notations.findById(n.getId())).thenReturn(Optional.of(n));
        return n;
    }

    @Test
    @DisplayName("Par défaut, « À améliorer » est un écart ; « Acceptable » et « Conforme » non")
    void par_defaut_a_ameliorer_part_mais_ni_acceptable_ni_conforme() {
        NotationCritere aAmeliorer = notationPubliee(NiveauNotationRQAPBF.A_AMELIORER);
        NotationCritere acceptable = notationPubliee(NiveauNotationRQAPBF.ACCEPTABLE);
        NotationCritere conforme = notationPubliee(NiveauNotationRQAPBF.CONFORME);

        TransmissionDto resultat = transmission.transmettre(
                EcartsPublies.deNotations(List.of(aAmeliorer.getId(), acceptable.getId(), conforme.getId())));

        NonConformiteDAuditDto ecart = deposes(1).get(0).getEcart();
        assertThat(ecart.getCleOrigine()).isEqualTo("AUDIT-RQAPBF:" + aAmeliorer.getId());
        assertThat(ecart.getJustification()).contains("E1.1-C1", "À améliorer");
        assertThat(resultat.getTransmis()).isEqualTo(1);
    }

    @Test
    @DisplayName("Une direction qui tient « Acceptable » pour un écart le transmet")
    void une_direction_qui_tient_acceptable_pour_un_ecart_le_transmet() {
        when(regles.niveauxEnEcart(any())).thenReturn(EnumSet.of(NiveauNotationRQAPBF.NON_CONFORME,
                NiveauNotationRQAPBF.A_AMELIORER, NiveauNotationRQAPBF.ACCEPTABLE));
        NotationCritere acceptable = notationPubliee(NiveauNotationRQAPBF.ACCEPTABLE);

        TransmissionDto resultat = transmission.transmettre(EcartsPublies.deNotations(List.of(acceptable.getId())));

        assertThat(resultat.getTransmis()).isEqualTo(1);
    }

    @Test
    @DisplayName("Cent vingt écarts partent d'un coup : plus de plafond par passage")
    void cent_vingt_ecarts_partent_d_un_coup() {
        List<UUID> ids = new java.util.ArrayList<>();
        for (int i = 0; i < 120; i++) {
            ids.add(notationPubliee(NiveauNotationRQAPBF.NON_CONFORME).getId());
        }

        TransmissionDto resultat = transmission.transmettre(EcartsPublies.deNotations(ids));

        assertThat(deposes(120)).hasSize(120);
        assertThat(resultat.getTransmis()).isEqualTo(120);
        assertThat(resultat.getRestants()).isZero();
    }
}
