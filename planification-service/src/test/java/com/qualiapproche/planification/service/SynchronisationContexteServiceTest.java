package com.qualiapproche.planification.service;

import com.qualiapproche.planification.ConnexionTest;
import com.qualiapproche.planification.dto.BasculeSaisie;
import com.qualiapproche.planification.dto.OuvertureAlerte;
import com.qualiapproche.planification.dto.SourceReferentielDto;
import com.qualiapproche.planification.entities.EnjeuRef;
import com.qualiapproche.planification.entities.ExigencePIRef;
import com.qualiapproche.planification.entities.LienContexte;
import com.qualiapproche.planification.entities.PartieInteresseeRef;
import com.qualiapproche.planification.entities.SourceReferentiel;
import com.qualiapproche.planification.enumeration.ImportanceContexte;
import com.qualiapproche.planification.enumeration.NatureAlerte;
import com.qualiapproche.planification.enumeration.OrientationEnjeu;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import com.qualiapproche.planification.enumeration.TypeEnjeu;
import com.qualiapproche.planification.repository.EnjeuRefRepository;
import com.qualiapproche.planification.repository.ExigencePIRefRepository;
import com.qualiapproche.planification.repository.LienContexteRepository;
import com.qualiapproche.planification.repository.PartieInteresseeRefRepository;
import com.qualiapproche.planification.repository.SourceReferentielRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SynchronisationContexteServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();

    private final EnjeuRefRepository enjeux = mock(EnjeuRefRepository.class);
    private final PartieInteresseeRefRepository parties = mock(PartieInteresseeRefRepository.class);
    private final ExigencePIRefRepository exigences = mock(ExigencePIRefRepository.class);
    private final LienContexteRepository liens = mock(LienContexteRepository.class);
    private final SourceReferentielRepository sources = mock(SourceReferentielRepository.class);
    private final FournisseursContexte fournisseurs = mock(FournisseursContexte.class);
    private final AdaptateurTransitoire transitoire = mock(AdaptateurTransitoire.class);
    private final AlerteSurveillanceService alertes = mock(AlerteSurveillanceService.class);
    private final IFournisseurEnjeux fournisseurEnjeux = mock(IFournisseurEnjeux.class);
    private final IFournisseurPI fournisseurPI = mock(IFournisseurPI.class);
    private final SynchronisationContexteService service = new SynchronisationContexteService(enjeux, parties,
            exigences, liens, sources, fournisseurs, transitoire, alertes);

    @BeforeEach
    void preparer() {
        ConnexionTest.en(DIRECTION);
        when(sources.findByDirectionIdAndTypeReferentiel(any(), any())).thenReturn(Optional.empty());
        when(fournisseurs.enjeux(AdaptateurTransitoire.SOURCE)).thenReturn(fournisseurEnjeux);
        when(fournisseurs.parties(AdaptateurTransitoire.SOURCE)).thenReturn(fournisseurPI);
        when(fournisseurEnjeux.source()).thenReturn(AdaptateurTransitoire.SOURCE);
        when(fournisseurPI.source()).thenReturn(AdaptateurTransitoire.SOURCE);
        when(enjeux.save(any())).thenAnswer(i -> i.getArgument(0));
        when(parties.save(any())).thenAnswer(i -> i.getArgument(0));
        when(exigences.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @AfterEach
    void deconnecter() {
        ConnexionTest.fermer();
    }

    @Test
    void uneImportanceModifieeCreeUneAlertePourChaqueLien() {
        EnjeuRef existant = enjeu(ImportanceContexte.MOYENNE);
        LienContexte lien = lienEnjeu(existant);
        when(enjeux.findAllByDirectionId(DIRECTION)).thenReturn(List.of(existant));
        when(fournisseurEnjeux.listerEnjeux(DIRECTION)).thenReturn(List.of(externe(ImportanceContexte.FORTE)));
        when(liens.findAllByDirectionIdAndEnjeuIdAndObsoleteFalse(DIRECTION, existant.getId())).thenReturn(List.of(lien));

        service.synchroniserEnjeux();

        ArgumentCaptor<OuvertureAlerte> evenement = ArgumentCaptor.forClass(OuvertureAlerte.class);
        verify(alertes).ouvrir(evenement.capture());
        assertThat(evenement.getValue().nature()).isEqualTo(NatureAlerte.CONTEXTE_IMPORTANCE_MODIFIEE);
        assertThat(evenement.getValue().detail()).contains("MOYENNE", "FORTE");
        assertThat(lien.isObsolete()).isFalse();
    }

    @Test
    void uneSuppressionRendLeLienObsoleteEtAlerteSansLeDetruire() {
        EnjeuRef existant = enjeu(ImportanceContexte.FORTE);
        LienContexte lien = lienEnjeu(existant);
        when(enjeux.findAllByDirectionId(DIRECTION)).thenReturn(List.of(existant));
        when(fournisseurEnjeux.listerEnjeux(DIRECTION)).thenReturn(List.of());
        when(liens.findAllByDirectionIdAndEnjeuIdAndObsoleteFalse(DIRECTION, existant.getId())).thenReturn(List.of(lien));

        service.synchroniserEnjeux();

        assertThat(existant.isObsolete()).isTrue();
        assertThat(lien.isObsolete()).isTrue();
        ArgumentCaptor<OuvertureAlerte> evenement = ArgumentCaptor.forClass(OuvertureAlerte.class);
        verify(alertes).ouvrir(evenement.capture());
        assertThat(evenement.getValue().nature()).isEqualTo(NatureAlerte.CONTEXTE_SUPPRIME);
        verify(liens).saveAll(List.of(lien));
    }

    @Test
    void uneExigenceQuiDevientNonSatisfaiteAlerteLesElementsLies() {
        PartieInteresseeRef partie = partie();
        ExigencePIRef exigence = exigence(partie, true);
        LienContexte lien = new LienContexte();
        lien.setId(UUID.randomUUID());
        lien.setDirectionId(DIRECTION);
        lien.setExigencePiId(exigence.getId());
        lien.setElementType(TypeElementRO.RISQUE);
        lien.setElementId(UUID.randomUUID());
        when(parties.findAllByDirectionId(DIRECTION)).thenReturn(List.of(partie));
        when(exigences.findAllByDirectionId(DIRECTION)).thenReturn(List.of(exigence));
        when(fournisseurPI.listerParties(DIRECTION)).thenReturn(List.of(
                new IFournisseurPI.PartieExterne("PI-1", "Clients", ImportanceContexte.FORTE, false)));
        when(fournisseurPI.listerExigences(DIRECTION)).thenReturn(List.of(
                new IFournisseurPI.ExigenceExterne("EX-1", "PI-1", "Livrer à temps", false, false)));
        when(parties.findByDirectionIdAndIdExterne(DIRECTION, "PI-1")).thenReturn(Optional.of(partie));
        when(liens.findAllByDirectionIdAndExigencePiIdAndObsoleteFalse(DIRECTION, exigence.getId()))
                .thenReturn(List.of(lien));

        service.synchroniserParties();

        ArgumentCaptor<OuvertureAlerte> evenement = ArgumentCaptor.forClass(OuvertureAlerte.class);
        verify(alertes).ouvrir(evenement.capture());
        assertThat(evenement.getValue().nature()).isEqualTo(NatureAlerte.EXIGENCE_NON_SATISFAITE);
        assertThat(exigence.getSatisfaite()).isFalse();
    }

    @Test
    void laBasculeConserveLesLiensEtRafraichitLeLibelle() {
        EnjeuRef existant = enjeu(ImportanceContexte.FORTE);
        when(enjeux.findAllByDirectionId(DIRECTION)).thenReturn(List.of(existant));
        when(fournisseurs.enjeux("MODULE_ENJEUX")).thenReturn(fournisseurEnjeux);
        when(fournisseurEnjeux.source()).thenReturn("MODULE_ENJEUX");
        when(fournisseurEnjeux.listerEnjeux(DIRECTION)).thenReturn(List.of(externe(ImportanceContexte.FORTE)));
        when(liens.countByDirectionId(DIRECTION)).thenReturn(7L);

        SourceReferentielDto resultat = service.basculerEnjeux(new BasculeSaisie("MODULE_ENJEUX"));

        assertThat(resultat.nombreLiensConserves()).isEqualTo(7);
        assertThat(resultat.source()).isEqualTo("MODULE_ENJEUX");
        assertThat(existant.getSource()).isEqualTo("MODULE_ENJEUX");
        assertThat(existant.getLibelle()).isEqualTo("Enjeu synchronisé");
        verify(sources).save(any(SourceReferentiel.class));
    }

    @Test
    void auPassageAuModuleUnEnjeuDeMemeIntituleGardeSesLiens() {
        EnjeuRef existant = enjeu(ImportanceContexte.FORTE);
        UUID id = existant.getId();
        when(enjeux.findAllByDirectionId(DIRECTION)).thenReturn(List.of(existant));
        when(fournisseurs.enjeux(ModuleEnjeux.SOURCE)).thenReturn(fournisseurEnjeux);
        when(fournisseurEnjeux.source()).thenReturn(ModuleEnjeux.SOURCE);
        when(fournisseurEnjeux.listerEnjeux(DIRECTION)).thenReturn(List.of(new IFournisseurEnjeux.EnjeuExterne("nouvel-id",
                "ENJ-2026-001 — ancien libellé", TypeEnjeu.EXTERNE, OrientationEnjeu.MENACE, ImportanceContexte.FORTE, false)));

        service.basculerEnjeux(new BasculeSaisie(ModuleEnjeux.SOURCE));

        assertThat(existant.getId()).isEqualTo(id);
        assertThat(existant.getIdExterne()).isEqualTo("nouvel-id");
        assertThat(existant.isObsolete()).isFalse();
    }

    @Test
    void uneModificationDuModuleNeTouchePasUneDirectionResteeSurSaListeImportee() {
        service.surModificationDuModuleEnjeux(DIRECTION);

        org.mockito.Mockito.verifyNoInteractions(fournisseurEnjeux, enjeux);
    }

    private static EnjeuRef enjeu(ImportanceContexte importance) {
        EnjeuRef ref = new EnjeuRef();
        ref.setId(UUID.randomUUID());
        ref.setDirectionId(DIRECTION);
        ref.setIdExterne("E-1");
        ref.setLibelle("Ancien libellé");
        ref.setType(TypeEnjeu.EXTERNE);
        ref.setImportance(importance);
        ref.setSource(AdaptateurTransitoire.SOURCE);
        return ref;
    }

    private static IFournisseurEnjeux.EnjeuExterne externe(ImportanceContexte importance) {
        return new IFournisseurEnjeux.EnjeuExterne("E-1", "Enjeu synchronisé", TypeEnjeu.EXTERNE,
                OrientationEnjeu.MENACE, importance, false);
    }

    private static LienContexte lienEnjeu(EnjeuRef enjeu) {
        LienContexte lien = new LienContexte();
        lien.setId(UUID.randomUUID());
        lien.setDirectionId(DIRECTION);
        lien.setEnjeuId(enjeu.getId());
        lien.setElementType(TypeElementRO.RISQUE);
        lien.setElementId(UUID.randomUUID());
        return lien;
    }

    private static PartieInteresseeRef partie() {
        PartieInteresseeRef ref = new PartieInteresseeRef();
        ref.setId(UUID.randomUUID());
        ref.setDirectionId(DIRECTION);
        ref.setIdExterne("PI-1");
        ref.setLibelle("Clients");
        ref.setInfluence(ImportanceContexte.FORTE);
        ref.setSource(AdaptateurTransitoire.SOURCE);
        return ref;
    }

    private static ExigencePIRef exigence(PartieInteresseeRef partie, boolean satisfaite) {
        ExigencePIRef ref = new ExigencePIRef();
        ref.setId(UUID.randomUUID());
        ref.setDirectionId(DIRECTION);
        ref.setIdExterne("EX-1");
        ref.setPartieInteresseeId(partie.getId());
        ref.setLibelle("Livrer à temps");
        ref.setSatisfaite(satisfaite);
        ref.setSource(AdaptateurTransitoire.SOURCE);
        return ref;
    }
}
