package com.qualiapproche.amelioration.messagerie;

import com.qualiapproche.amelioration.config.JetonDuService;
import com.qualiapproche.amelioration.service.impl.NonConformitesDAuditService;
import com.qualiapproche.common.dto.NonConformiteDAuditDto;
import com.qualiapproche.common.dto.NonConformiteDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.messagerie.AdressesMessagerie;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.common.messagerie.EcartDAudit;
import com.qualiapproche.common.messagerie.EcartDAuditTransmis;
import com.qualiapproche.common.messagerie.LecteurDeMessages;
import com.qualiapproche.common.utils.SecurityUtils;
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
import org.springframework.http.HttpStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Un écart reçu du courtier s'ouvre et se soumet au nom de son auteur, puis la réponse repart. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EcartsDAuditTest {

    @Mock private NonConformitesDAuditService service;
    @Mock private BoiteDEnvoi<MessageSortant> boiteDEnvoi;
    @Mock private JetonDuService jetonDuService;
    @Mock private LecteurDeMessages lecteur;

    @InjectMocks private EcartsDAudit reception;

    private final UUID direction = UUID.randomUUID();
    private final NonConformiteDto dossier = new NonConformiteDto();

    @BeforeEach
    void preparer() {
        dossier.setId(UUID.randomUUID());
        dossier.setNumeroReference("NFQT-DOC-2026-00001");
        when(jetonDuService.obtenir()).thenReturn("jeton-du-service");
        when(service.dejaOuverte(any())).thenReturn(Optional.empty());
    }

    private EcartDAudit message(String auteur) {
        return EcartDAudit.builder()
                .ecart(NonConformiteDAuditDto.builder().cleOrigine("AUDIT-RQAPBF:" + UUID.randomUUID())
                        .structureConcerneeId(UUID.randomUUID().toString()).justification("Écart").soumettre(true).build())
                .auteurId(auteur).auteurNom("Awa Traoré").directionId(direction).build();
    }

    private EcartDAuditTransmis reponse() {
        ArgumentCaptor<Object> contenu = ArgumentCaptor.forClass(Object.class);
        verify(boiteDEnvoi).deposer(eq(AdressesMessagerie.ECARTS_D_AUDIT_TRANSMIS),
                eq(AdressesMessagerie.TYPE_ECART_D_AUDIT_TRANSMIS), contenu.capture());
        return (EcartDAuditTransmis) contenu.getValue();
    }

    @Test
    @DisplayName("Le dossier s'ouvre et se soumet au nom de l'auteur, dans sa direction, puis la réponse repart")
    void le_dossier_s_ouvre_au_nom_de_l_auteur() {
        EcartDAudit message = message("auditeur-1");
        List<String> identites = new ArrayList<>();
        when(service.ouvrir(any())).thenAnswer(i -> {
            identites.add(SecurityUtils.getCurrentUserId() + "|" + SecurityUtils.getCurrentDirectionId()
                    + "|" + SecurityUtils.getJwt().getTokenValue());
            return dossier;
        });
        when(service.soumettrePourLAuteur(dossier.getId(), "auditeur-1")).thenReturn(dossier);

        reception.recevoir(message, "m-1");

        assertThat(identites).containsExactly("auditeur-1|" + direction + "|jeton-du-service");
        verify(service).soumettrePourLAuteur(dossier.getId(), "auditeur-1");
        EcartDAuditTransmis reponse = reponse();
        assertThat(reponse.getCleOrigine()).isEqualTo(message.getEcart().getCleOrigine());
        assertThat(reponse.getNonConformiteId()).isEqualTo(dossier.getId());
        assertThat(reponse.getNumeroReference()).isEqualTo("NFQT-DOC-2026-00001");
        assertThat(SecurityUtils.getJwt()).isNull();
    }

    @Test
    @DisplayName("Relivré, le message rend le dossier déjà ouvert sans le rouvrir ni le resoumettre")
    void un_message_relivre_ne_double_rien() {
        when(service.dejaOuverte(any())).thenReturn(Optional.of(dossier));

        reception.recevoir(message("auditeur-1"), "m-1");

        verify(service, never()).ouvrir(any());
        verify(service, never()).soumettrePourLAuteur(any(), any());
        assertThat(reponse().getNonConformiteId()).isEqualTo(dossier.getId());
    }

    @Test
    @DisplayName("Sans auteur, le message est écarté : relivré, il échouerait de même")
    void sans_auteur_le_message_est_ecarte() {
        reception.recevoir(message(null), "m-1");

        verify(service, never()).ouvrir(any());
        verify(boiteDEnvoi, never()).deposer(any(), any(), any());
    }

    @Test
    @DisplayName("Sans jeton du service, le message est rendu au courtier pour être relivré")
    void sans_jeton_le_message_est_relivre() {
        when(jetonDuService.obtenir()).thenReturn(null);

        assertThatThrownBy(() -> reception.recevoir(message("auditeur-1"), "m-1"))
                .isInstanceOf(IllegalStateException.class);
        verify(service, never()).ouvrir(any());
    }

    @Test
    @DisplayName("Un refus définitif du module est journalisé et acquitté, sans réponse")
    void un_refus_definitif_est_acquitte() {
        when(service.ouvrir(any())).thenThrow(new BusinessException("Structure invalide", HttpStatus.BAD_REQUEST));

        reception.recevoir(message("auditeur-1"), "m-1");

        verify(boiteDEnvoi, never()).deposer(any(), any(), any());
        assertThat(SecurityUtils.getJwt()).isNull();
    }

    @Test
    @DisplayName("Rattrapage : le numéro du dossier déjà ouvert repart, sans jeton ni ouverture")
    void le_rattrapage_renvoie_le_numero() {
        when(service.dejaOuverte("AUDIT-CONSTAT:1")).thenReturn(Optional.of(dossier));

        reception.recevoir(EcartDAudit.builder().rattrapage(true)
                .ecart(NonConformiteDAuditDto.builder().cleOrigine("AUDIT-CONSTAT:1").build()).build(), "m-1");

        assertThat(reponse().getNumeroReference()).isEqualTo("NFQT-DOC-2026-00001");
        verify(service, never()).ouvrir(any());
        verify(jetonDuService, never()).obtenir();
    }

    @Test
    @DisplayName("Rattrapage d'un écart introuvable : rien n'est ouvert, rien ne repart")
    void le_rattrapage_n_ouvre_jamais() {
        reception.recevoir(EcartDAudit.builder().rattrapage(true)
                .ecart(NonConformiteDAuditDto.builder().cleOrigine("AUDIT-CONSTAT:2").build()).build(), "m-1");

        verify(service, never()).ouvrir(any());
        verify(boiteDEnvoi, never()).deposer(any(), any(), any());
    }
}
