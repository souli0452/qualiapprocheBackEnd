package com.qualiapproche.planification.service;

import com.qualiapproche.common.dto.DepotNotificationDto;
import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.messagerie.BoiteDEnvoi;
import com.qualiapproche.planification.Connexion;
import com.qualiapproche.planification.client.AnnuaireClient;
import com.qualiapproche.planification.client.ReferentielClient;
import com.qualiapproche.planification.dto.ClotureSaisie;
import com.qualiapproche.planification.dto.HabilitationDto;
import com.qualiapproche.planification.dto.NominationSaisie;
import com.qualiapproche.planification.dto.PiloteChange;
import com.qualiapproche.planification.dto.RemplacementSaisie;
import com.qualiapproche.planification.entities.HabilitationProcessus;
import com.qualiapproche.planification.enumeration.ActionJournal;
import com.qualiapproche.planification.enumeration.MotifFin;
import com.qualiapproche.planification.enumeration.RoleSurLeProcessus;
import com.qualiapproche.planification.messagerie.MessageSortant;
import com.qualiapproche.planification.repository.HabilitationProcessusRepository;
import feign.FeignException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Désigner pilotes et copilotes (UC-20) : contrôles, unicité du pilote, remplacement sans trou, clôture. */
class HabilitationServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID AUTRE_DIRECTION = UUID.randomUUID();
    private static final UUID GSI = UUID.randomUUID();
    private static final UUID SERVICE_DE_AWA = UUID.randomUUID();

    private final HabilitationProcessusRepository depot = mock(HabilitationProcessusRepository.class);
    private final ProcessusService processus = mock(ProcessusService.class);
    private final ReferentielClient referentiel = mock(ReferentielClient.class);
    private final AnnuaireClient annuaire = mock(AnnuaireClient.class);
    private final Journal journal = mock(Journal.class);
    @SuppressWarnings("unchecked")
    private final BoiteDEnvoi<MessageSortant> boite = mock(BoiteDEnvoi.class);
    private final ApplicationEventPublisher evenements = mock(ApplicationEventPublisher.class);
    private final HabilitationService service = new HabilitationService(depot, processus,
            new PersonnesDeLaDirection(annuaire, referentiel, processus), journal,
            new Cloche(boite, "https://app/pilotage/processus/{id}", ""), evenements);

    private static StructureDto structure(UUID id, String type, UUID direction, String libelle) {
        StructureDto s = StructureDto.builder().typeStructure(type).directionId(direction).libelleLong(libelle).build();
        s.setId(id);
        return s;
    }

    private static Map<String, Object> fiche(String id, String structure, boolean actif) {
        Map<String, Object> fiche = new HashMap<>();
        fiche.put("userId", id);
        fiche.put("firstName", "Awa");
        fiche.put("lastName", "Ouédraogo");
        fiche.put("email", "awa@x.bf");
        fiche.put("structure", structure);
        fiche.put("enabled", actif);
        return fiche;
    }

    @BeforeEach
    void preparer() {
        Connexion.en(DIRECTION, UUID.randomUUID());
        StructureDto gsi = structure(GSI, "SERVICE", DIRECTION, "Gestion des SI");
        when(processus.processusANommer(GSI)).thenReturn(gsi);
        when(processus.directionDe(any())).thenAnswer(i -> {
            StructureDto s = i.getArgument(0);
            return "DIRECTION".equals(s.getTypeStructure()) ? s.getId() : s.getDirectionId();
        });
        when(processus.maDirection()).thenReturn(DIRECTION);
        when(referentiel.structure(SERVICE_DE_AWA)).thenReturn(structure(SERVICE_DE_AWA, "SERVICE", DIRECTION, "DSI"));
        when(annuaire.utilisateur("awa")).thenReturn(Map.of("data", fiche("awa", SERVICE_DE_AWA.toString(), true)));
        when(depot.findByStructureIdAndUtilisateurIdAndDateFinIsNull(any(), anyString())).thenReturn(Optional.empty());
        when(depot.findByStructureIdAndRoleAndDateFinIsNull(any(), any())).thenReturn(Optional.empty());
        when(depot.saveAndFlush(any(HabilitationProcessus.class))).thenAnswer(i -> {
            HabilitationProcessus h = i.getArgument(0);
            if (h.getId() == null) {
                h.setId(UUID.randomUUID());
                h.setDirectionId(DIRECTION);
            }
            return h;
        });
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    private static HabilitationProcessus enCours(String qui, RoleSurLeProcessus role) {
        HabilitationProcessus h = HabilitationProcessus.builder().utilisateurId(qui).utilisateurNom("Nom de " + qui)
                .structureId(GSI).role(role).dateDebut(LocalDate.now().minusMonths(3)).build();
        h.setId(UUID.randomUUID());
        h.setDirectionId(DIRECTION);
        return h;
    }

    private static void refuse(Runnable geste, HttpStatus attendu) {
        assertThatThrownBy(geste::run)
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus()).isEqualTo(attendu));
    }

    @Test
    @DisplayName("Nommer : la personne et le processus vérifiés, le nom relevé, le journal tenu, la personne prévenue")
    void nommer() {
        HabilitationDto nommee = service.nommer(new NominationSaisie("awa", GSI, RoleSurLeProcessus.PILOTE));

        assertThat(nommee.utilisateurNom()).isEqualTo("Awa Ouédraogo");
        assertThat(nommee.structureLibelle()).isEqualTo("Gestion des SI");
        assertThat(nommee.dateDebut()).isEqualTo(LocalDate.now());
        assertThat(nommee.enCours()).isTrue();
        verify(journal).creation(any());
        ArgumentCaptor<Object> depot = ArgumentCaptor.forClass(Object.class);
        verify(boite).deposer(anyString(), anyString(), depot.capture());
        assertThat(((DepotNotificationDto) depot.getValue()).destinataireId()).isEqualTo("awa");
    }

    @Test
    @DisplayName("Un processus qui a déjà son pilote n'en reçoit pas un second : il se remplace")
    void un_seul_pilote() {
        when(depot.findByStructureIdAndRoleAndDateFinIsNull(GSI, RoleSurLeProcessus.PILOTE))
                .thenReturn(Optional.of(enCours("ali", RoleSurLeProcessus.PILOTE)));

        refuse(() -> service.nommer(new NominationSaisie("awa", GSI, RoleSurLeProcessus.PILOTE)), HttpStatus.CONFLICT);
        verify(depot, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Une personne n'est pas nommée deux fois sur un même processus")
    void pas_deux_fois() {
        when(depot.findByStructureIdAndUtilisateurIdAndDateFinIsNull(GSI, "awa"))
                .thenReturn(Optional.of(enCours("awa", RoleSurLeProcessus.COPILOTE)));

        refuse(() -> service.nommer(new NominationSaisie("awa", GSI, RoleSurLeProcessus.COPILOTE)), HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("La consultation ne se nomme pas ; les champs sont obligatoires")
    void saisie_incomplete() {
        refuse(() -> service.nommer(new NominationSaisie("awa", GSI, RoleSurLeProcessus.CONSULTATION)), HttpStatus.BAD_REQUEST);
        refuse(() -> service.nommer(new NominationSaisie(" ", GSI, RoleSurLeProcessus.PILOTE)), HttpStatus.BAD_REQUEST);
        refuse(() -> service.nommer(new NominationSaisie("awa", null, RoleSurLeProcessus.PILOTE)), HttpStatus.BAD_REQUEST);
    }

    @Test
    @DisplayName("Un processus d'une autre direction est introuvable")
    void processus_d_ailleurs() {
        UUID ailleurs = UUID.randomUUID();
        when(processus.processusANommer(ailleurs)).thenReturn(structure(ailleurs, "SERVICE", AUTRE_DIRECTION, "Autre"));

        refuse(() -> service.nommer(new NominationSaisie("awa", ailleurs, RoleSurLeProcessus.PILOTE)), HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("Une personne d'une autre direction, inconnue ou désactivée n'est pas nommée")
    void personne_refusee() {
        UUID serviceAilleurs = UUID.randomUUID();
        when(referentiel.structure(serviceAilleurs)).thenReturn(structure(serviceAilleurs, "SERVICE", AUTRE_DIRECTION, "X"));
        when(annuaire.utilisateur("ext")).thenReturn(fiche("ext", serviceAilleurs.toString(), true));
        when(annuaire.utilisateur("inactif")).thenReturn(fiche("inactif", SERVICE_DE_AWA.toString(), false));
        when(annuaire.utilisateur("inconnu")).thenThrow(mock(FeignException.NotFound.class));

        refuse(() -> service.nommer(new NominationSaisie("ext", GSI, RoleSurLeProcessus.COPILOTE)), HttpStatus.BAD_REQUEST);
        refuse(() -> service.nommer(new NominationSaisie("inactif", GSI, RoleSurLeProcessus.COPILOTE)), HttpStatus.BAD_REQUEST);
        refuse(() -> service.nommer(new NominationSaisie("inconnu", GSI, RoleSurLeProcessus.COPILOTE)), HttpStatus.BAD_REQUEST);
        verify(depot, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Un directeur rattaché à la direction elle-même peut être nommé")
    void rattache_a_la_direction() {
        when(referentiel.structure(DIRECTION)).thenReturn(structure(DIRECTION, "DIRECTION", null, "Direction"));
        when(annuaire.utilisateur("dg")).thenReturn(fiche("dg", DIRECTION.toString(), true));

        assertThat(service.nommer(new NominationSaisie("dg", GSI, RoleSurLeProcessus.PILOTE)).enCours()).isTrue();
    }

    @Test
    @DisplayName("Annuaire injoignable : la nomination attend, rien n'est écrit")
    void annuaire_injoignable() {
        when(annuaire.utilisateur("awa")).thenThrow(mock(FeignException.ServiceUnavailable.class));

        refuse(() -> service.nommer(new NominationSaisie("awa", GSI, RoleSurLeProcessus.PILOTE)), HttpStatus.SERVICE_UNAVAILABLE);
        verify(depot, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Deux nominations simultanées : la base refuse la seconde, qui reçoit un 409")
    void course() {
        when(depot.saveAndFlush(any(HabilitationProcessus.class))).thenThrow(new DataIntegrityViolationException("ux_habilitation"));

        refuse(() -> service.nommer(new NominationSaisie("awa", GSI, RoleSurLeProcessus.PILOTE)), HttpStatus.CONFLICT);
        verify(journal, never()).creation(any());
    }

    @Test
    @DisplayName("Remplacer : l'ancien pilote est clos avant que le nouveau soit écrit, et devenu pilote il n'est plus copilote")
    void remplacer() {
        HabilitationProcessus ancien = enCours("ali", RoleSurLeProcessus.PILOTE);
        HabilitationProcessus copilote = enCours("awa", RoleSurLeProcessus.COPILOTE);
        when(depot.findByStructureIdAndRoleAndDateFinIsNull(GSI, RoleSurLeProcessus.PILOTE)).thenReturn(Optional.of(ancien));
        when(depot.findByStructureIdAndUtilisateurIdAndDateFinIsNull(GSI, "awa")).thenReturn(Optional.of(copilote));

        HabilitationDto nouveau = service.remplacerLePilote(GSI, new RemplacementSaisie("awa"));

        assertThat(ancien.getDateFin()).isEqualTo(LocalDate.now());
        assertThat(ancien.getMotifFin()).isEqualTo(MotifFin.REMPLACEMENT);
        assertThat(copilote.enCours()).isFalse();
        assertThat(nouveau.role()).isEqualTo(RoleSurLeProcessus.PILOTE);
        assertThat(nouveau.utilisateurId()).isEqualTo("awa");
        InOrder ordre = inOrder(depot);
        ordre.verify(depot).saveAndFlush(ancien);
        ordre.verify(depot).saveAndFlush(copilote);
        ordre.verify(depot).saveAndFlush(any(HabilitationProcessus.class));
        verify(journal, org.mockito.Mockito.times(2)).action(any(), eq(ActionJournal.DESACTIVATION), eq("motif"), any(), eq("REMPLACEMENT"));
        verify(evenements).publishEvent(new PiloteChange(DIRECTION, GSI, "awa"));
    }

    @Test
    @DisplayName("Les résultats en attente suivent le pilote : nommé, il devient leur titulaire ; parti, ils n'en ont plus")
    void le_pilote_change() {
        service.nommer(new NominationSaisie("awa", GSI, RoleSurLeProcessus.PILOTE));
        verify(evenements).publishEvent(new PiloteChange(DIRECTION, GSI, "awa"));

        HabilitationProcessus pilote = enCours("ali", RoleSurLeProcessus.PILOTE);
        when(depot.findById(pilote.getId())).thenReturn(Optional.of(pilote));
        service.clore(pilote.getId(), new ClotureSaisie(MotifFin.DEPART));
        verify(evenements).publishEvent(new PiloteChange(DIRECTION, GSI, null));
    }

    @Test
    @DisplayName("Nommer ou retirer un copilote ne touche pas au titulaire des résultats")
    void le_copilote_ne_change_rien() {
        service.nommer(new NominationSaisie("awa", GSI, RoleSurLeProcessus.COPILOTE));
        HabilitationProcessus copilote = enCours("ali", RoleSurLeProcessus.COPILOTE);
        when(depot.findById(copilote.getId())).thenReturn(Optional.of(copilote));
        service.clore(copilote.getId(), new ClotureSaisie(MotifFin.DEPART));

        verify(evenements, never()).publishEvent(any(Object.class));
    }

    @Test
    @DisplayName("Remplacer le pilote par lui-même ne change rien et se dit")
    void remplacer_par_lui_meme() {
        when(depot.findByStructureIdAndRoleAndDateFinIsNull(GSI, RoleSurLeProcessus.PILOTE))
                .thenReturn(Optional.of(enCours("awa", RoleSurLeProcessus.PILOTE)));

        refuse(() -> service.remplacerLePilote(GSI, new RemplacementSaisie("awa")), HttpStatus.CONFLICT);
        verify(depot, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Clore : avec un motif, une seule fois ; le remplacement a son propre geste")
    void clore() {
        HabilitationProcessus h = enCours("awa", RoleSurLeProcessus.COPILOTE);
        when(depot.findById(h.getId())).thenReturn(Optional.of(h));

        refuse(() -> service.clore(h.getId(), new ClotureSaisie(null)), HttpStatus.BAD_REQUEST);
        refuse(() -> service.clore(h.getId(), new ClotureSaisie(MotifFin.REMPLACEMENT)), HttpStatus.BAD_REQUEST);

        HabilitationDto close = service.clore(h.getId(), new ClotureSaisie(MotifFin.DEPART));
        assertThat(close.enCours()).isFalse();
        assertThat(close.motifFin()).isEqualTo(MotifFin.DEPART);

        refuse(() -> service.clore(h.getId(), new ClotureSaisie(MotifFin.DEPART)), HttpStatus.CONFLICT);
    }

    @Test
    @DisplayName("Une habilitation d'une autre direction est introuvable")
    void clore_ailleurs() {
        HabilitationProcessus h = enCours("awa", RoleSurLeProcessus.COPILOTE);
        h.setDirectionId(AUTRE_DIRECTION);
        when(depot.findById(h.getId())).thenReturn(Optional.of(h));

        refuse(() -> service.clore(h.getId(), new ClotureSaisie(MotifFin.DEPART)), HttpStatus.NOT_FOUND);
    }
}
