package com.qualiapproche.contexte.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.contexte.Connexion;
import com.qualiapproche.contexte.dto.ActionBrouillonSaisie;
import com.qualiapproche.contexte.dto.CampagneRevueSaisie;
import com.qualiapproche.contexte.dto.ConfigurationPIPSaisie;
import com.qualiapproche.contexte.dto.LienEnjeuSaisie;
import com.qualiapproche.contexte.dto.LienROSaisie;
import com.qualiapproche.contexte.dto.PriseEnCompteSaisie;
import com.qualiapproche.contexte.entities.ConfigurationPIP;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.ExigencePI;
import com.qualiapproche.contexte.entities.PartieInteressee;
import com.qualiapproche.contexte.enumeration.ActionJournal;
import com.qualiapproche.contexte.enumeration.DecisionTraitement;
import com.qualiapproche.contexte.enumeration.NatureLienEnjeu;
import com.qualiapproche.contexte.enumeration.NiveauPriorite;
import com.qualiapproche.contexte.enumeration.StatutPI;
import com.qualiapproche.contexte.enumeration.TypeActionPI;
import com.qualiapproche.contexte.enumeration.TypeElementLie;
import com.qualiapproche.contexte.numerotation.Numerotation;
import com.qualiapproche.contexte.repository.ActionBrouillonPIRepository;
import com.qualiapproche.contexte.repository.CampagneRevueRepository;
import com.qualiapproche.contexte.repository.CategorieRepository;
import com.qualiapproche.contexte.repository.ConfigurationPIPRepository;
import com.qualiapproche.contexte.repository.CriterePertinenceRepository;
import com.qualiapproche.contexte.repository.ExigencePIRepository;
import com.qualiapproche.contexte.repository.LienEnjeuRepository;
import com.qualiapproche.contexte.repository.LienRORepository;
import com.qualiapproche.contexte.repository.PartieInteresseeRepository;
import com.qualiapproche.contexte.repository.PriseEnCompteRepository;
import com.qualiapproche.contexte.utils.Saisie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Ce qui se rattache à une fiche désigne des exigences, des enjeux et des personnes qui existent, et laisse sa trace. */
class ControlesDesSuitesPITest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID INCONNU = UUID.randomUUID();

    private final PartieInteresseeRepository fiches = mock(PartieInteresseeRepository.class);
    private final ExigencePIRepository depotExigences = mock(ExigencePIRepository.class);
    private final Organisme organisme = mock(Organisme.class);
    private final Journal journal = mock(Journal.class);
    private final PermissionChecker perm = mock(PermissionChecker.class);
    private final AccesAuxPartiesInteressees acces = new AccesAuxPartiesInteressees(fiches, perm);
    private final ExigencePIService exigences = new ExigencePIService(depotExigences, acces, mock(Numerotation.class), journal,
            organisme, perm, mock(ApplicationEventPublisher.class));

    @BeforeEach
    void connecter() {
        Connexion.en(DIRECTION, null);
        when(organisme.personneRetenue(eq(INCONNU), any())).thenThrow(Saisie.refus("Aucun utilisateur ne porte cet identifiant"));
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    @Test
    @DisplayName("Une prise en compte porte sur une exigence de la fiche, pas d'une autre ni d'aucune")
    void exigenceDeLaFiche() {
        PriseEnCompteRepository depot = depotQuiRend(mock(PriseEnCompteRepository.class));
        PriseEnCompteService service = new PriseEnCompteService(depot, acces, exigences, organisme, journal);
        PartieInteressee pi = fiche();
        ExigencePI dUneAutre = exigence(fiche());

        assertThatThrownBy(() -> service.creer(prise(dUneAutre.getId(), pi, null))).hasMessageContaining("n'est pas celle");
        assertThatThrownBy(() -> service.creer(prise(UUID.randomUUID(), pi, null))).hasMessageContaining("introuvable");
        ExigencePI sienne = exigence(pi);
        assertThatThrownBy(() -> service.creer(prise(sienne.getId(), pi, INCONNU))).hasMessageContaining("Aucun utilisateur");
        verify(depot, never()).save(any());

        service.creer(prise(sienne.getId(), pi, null));
        verify(journal).action(eq(PartieInteresseeService.objet(pi)), eq(ActionJournal.DECISION), eq("priseEnCompte"), any(), any());
    }

    @Test
    @DisplayName("Une action proposée se passe d'exigence, jamais d'un responsable connu")
    void actionProposee() {
        ActionBrouillonPIRepository depot = depotQuiRend(mock(ActionBrouillonPIRepository.class));
        ActionBrouillonPIService service = new ActionBrouillonPIService(depot, mock(Numerotation.class), acces, exigences, organisme, journal);
        PartieInteressee pi = fiche();

        assertThatThrownBy(() -> service.creer(action(pi, null, INCONNU))).hasMessageContaining("Aucun utilisateur");
        assertThatThrownBy(() -> service.creer(action(pi, exigence(fiche()).getId(), UUID.randomUUID()))).hasMessageContaining("n'est pas celle");
        service.creer(action(pi, null, UUID.randomUUID()));
        verify(journal).action(any(), eq(ActionJournal.CREATION), eq("action"), any(), any());
    }

    @Test
    @DisplayName("Un lien reprend l'intitulé de l'enjeu ; confidentiel, sa seule référence")
    void lienVersUnEnjeu() {
        LienEnjeuRepository depot = depotQuiRend(mock(LienEnjeuRepository.class));
        AccesAuxEnjeux enjeux = mock(AccesAuxEnjeux.class);
        LienPIService service = new LienPIService(depot, mock(LienRORepository.class), acces, enjeux, mock(CategorieRepository.class),
                mock(LiensAvecLesRisques.class), journal);
        Enjeu enjeu = new Enjeu();
        enjeu.setId(UUID.randomUUID());
        enjeu.setReference("ENJ-2026-001");
        enjeu.setIntitule("Facturation électronique");
        when(enjeux.exiger(enjeu.getId())).thenReturn(enjeu);
        LienEnjeuSaisie saisie = new LienEnjeuSaisie(fiche().getId(), enjeu.getId(), "Inventé", "Inventée", NatureLienEnjeu.INTERNE, null);

        assertThat(service.lierEnjeu(saisie).enjeuLibelle()).isEqualTo("Facturation électronique");
        enjeu.setConfidentiel(true);
        assertThat(service.lierEnjeu(saisie).enjeuLibelle()).isEqualTo("ENJ-2026-001");
        enjeu.setArchive(true);
        assertThatThrownBy(() -> service.lierEnjeu(saisie)).hasMessageContaining("archivé");
    }

    @Test
    @DisplayName("Un risque se vérifie au registre des risques, son type étant dit")
    void lienVersUnRisque() {
        LienRORepository depot = depotQuiRend(mock(LienRORepository.class));
        LiensAvecLesRisques risques = mock(LiensAvecLesRisques.class);
        LienPIService service = new LienPIService(mock(LienEnjeuRepository.class), depot, acces, mock(AccesAuxEnjeux.class),
                mock(CategorieRepository.class), risques, journal);
        UUID pi = fiche().getId();
        UUID risque = UUID.randomUUID();

        assertThatThrownBy(() -> service.lierRO(new LienROSaisie(pi, risque, null, null))).hasMessageContaining("risque ou");
        service.lierRO(new LienROSaisie(pi, risque, "risque", null));
        verify(risques).exigerElement(TypeElementLie.RISQUE, risque, DIRECTION);
        when(risques.exigerElement(TypeElementLie.RISQUE, INCONNU, DIRECTION)).thenThrow(Saisie.refus("Aucun élément"));
        assertThatThrownBy(() -> service.lierRO(new LienROSaisie(pi, INCONNU, "RISQUE", null))).hasMessageContaining("Aucun élément");
    }

    @Test
    @DisplayName("Une campagne ne compte que des fiches du registre, chacune une fois")
    void fichesDUneCampagne() {
        CampagneRevueRepository depot = depotQuiRend(mock(CampagneRevueRepository.class));
        CampagneRevueService service = new CampagneRevueService(depot, mock(Numerotation.class), acces, organisme, journal);
        String pi = fiche().getId().toString();

        assertThat(service.creer(campagne(pi + ", " + pi + ",")).totalParties()).isEqualTo(1);
        assertThatThrownBy(() -> service.creer(campagne("abc"))).hasMessageContaining("abc");
        assertThatThrownBy(() -> service.creer(campagne(UUID.randomUUID().toString()))).hasMessageContaining("introuvable");
    }

    @Test
    @DisplayName("Régler un seuil ne revérifie pas le responsable en place, et s'inscrit au journal")
    void reglages() {
        ConfigurationPIPRepository depot = depotQuiRend(mock(ConfigurationPIPRepository.class));
        ConfigurationPIP enPlace = new ConfigurationPIP();
        enPlace.setId(UUID.randomUUID());
        enPlace.setResponsablePipId(INCONNU);
        enPlace.setResponsablePipNom("Awa Diallo");
        when(depot.findByDirectionId(DIRECTION)).thenReturn(Optional.of(enPlace));
        UUID nouveau = UUID.randomUUID();
        when(organisme.exigerPersonne(nouveau.toString())).thenReturn("Issa Koné");
        ConfigurationPIPService service = new ConfigurationPIPService(depot, mock(CriterePertinenceRepository.class),
                mock(CritereParDefaut.class), organisme, journal);

        assertThat(service.enregistrer(reglage(INCONNU)).responsablePipNom()).isEqualTo("Awa Diallo");
        verify(organisme, never()).exigerPersonne(any());
        assertThat(service.enregistrer(reglage(nouveau)).responsablePipNom()).isEqualTo("Issa Koné");
        verify(journal, times(2)).modifications(any(), any(), any());
    }

    private static <R extends JpaRepository<?, UUID>> R depotQuiRend(R depot) {
        when(depot.save(any())).thenAnswer(i -> i.getArgument(0));
        return depot;
    }

    private static PriseEnCompteSaisie prise(UUID exigence, PartieInteressee pi, UUID responsable) {
        return new PriseEnCompteSaisie(exigence, pi.getId(), null, null, responsable, DecisionTraitement.RETENUE, null, null, null,
                null, null, null);
    }

    private static ActionBrouillonSaisie action(PartieInteressee pi, UUID exigence, UUID responsable) {
        return new ActionBrouillonSaisie(pi.getId(), exigence, TypeActionPI.AUTRE, "Former", null, responsable, null,
                NiveauPriorite.HAUTE, null);
    }

    private static CampagneRevueSaisie campagne(String fiches) {
        return new CampagneRevueSaisie(2026, 1, LocalDate.now(), null, UUID.randomUUID(), fiches, null);
    }

    private static ConfigurationPIPSaisie reglage(UUID responsable) {
        return new ConfigurationPIPSaisie(70, 40, 6, 12, 24, 30, responsable, "Inventé", false, null, null);
    }

    private PartieInteressee fiche() {
        PartieInteressee pi = new PartieInteressee();
        pi.setId(UUID.randomUUID());
        pi.setDirectionId(DIRECTION);
        pi.setReference("PI-2026-001");
        pi.setStatut(StatutPI.PERTINENTE);
        when(fiches.findById(pi.getId())).thenReturn(Optional.of(pi));
        return pi;
    }

    private ExigencePI exigence(PartieInteressee pi) {
        ExigencePI exigence = new ExigencePI();
        exigence.setId(UUID.randomUUID());
        exigence.setDirectionId(DIRECTION);
        exigence.setReference("EXI-2026-001");
        exigence.setPartieInteresseeId(pi.getId());
        when(depotExigences.findById(exigence.getId())).thenReturn(Optional.of(exigence));
        return exigence;
    }
}
