package com.qualiapproche.planification.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.ConnexionTest;
import com.qualiapproche.planification.dto.CouvertureEnjeuDto;
import com.qualiapproche.planification.dto.CouvertureEnjeuxDto;
import com.qualiapproche.planification.dto.LienSaisie;
import com.qualiapproche.planification.dto.PreremplissageContexteDto;
import com.qualiapproche.planification.entities.EnjeuRef;
import com.qualiapproche.planification.entities.LienContexte;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.ImportanceContexte;
import com.qualiapproche.planification.enumeration.NatureLienContexte;
import com.qualiapproche.planification.enumeration.OrientationEnjeu;
import com.qualiapproche.planification.enumeration.TypeContexte;
import com.qualiapproche.planification.enumeration.TypeElementRO;
import com.qualiapproche.planification.enumeration.TypeEnjeu;
import com.qualiapproche.planification.repository.EnjeuRefRepository;
import com.qualiapproche.planification.repository.ExigencePIRefRepository;
import com.qualiapproche.planification.repository.LienContexteRepository;
import com.qualiapproche.planification.repository.OpportuniteRepository;
import com.qualiapproche.planification.repository.PartieInteresseeRefRepository;
import com.qualiapproche.planification.repository.RisqueRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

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

class LienContexteServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();

    private final LienContexteRepository depot = mock(LienContexteRepository.class);
    private final EnjeuRefRepository enjeux = mock(EnjeuRefRepository.class);
    private final PartieInteresseeRefRepository parties = mock(PartieInteresseeRefRepository.class);
    private final ExigencePIRefRepository exigences = mock(ExigencePIRefRepository.class);
    private final RisqueRepository risques = mock(RisqueRepository.class);
    private final Journal journal = mock(Journal.class);
    private final AnnonceAuxEnjeux annonces = mock(AnnonceAuxEnjeux.class);
    private final LienContexteService service = new LienContexteService(depot, enjeux, parties, exigences, risques, journal,
            mock(OpportuniteRepository.class), annonces);

    @BeforeEach
    void connecter() {
        ConnexionTest.en(DIRECTION);
    }

    @AfterEach
    void deconnecter() {
        ConnexionTest.fermer();
    }

    @Test
    void unLienReferenceExactementUnElementDeContexte() {
        LienContexte lien = new LienContexte();
        lien.setElementType(TypeElementRO.RISQUE);
        lien.setElementId(UUID.randomUUID());
        lien.setNature(NatureLienContexte.A_L_ORIGINE);

        assertThatThrownBy(lien::valider).isInstanceOf(IllegalStateException.class).hasMessageContaining("exactement");

        lien.setEnjeuId(UUID.randomUUID());
        lien.setExigencePiId(UUID.randomUUID());
        assertThatThrownBy(lien::valider).isInstanceOf(IllegalStateException.class);

        lien.setExigencePiId(null);
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(lien::valider);
    }

    @Test
    void laCouvertureCompteLesEnjeuxFortsNonCouverts() {
        EnjeuRef couvert = enjeu("E-1", ImportanceContexte.MOYENNE);
        EnjeuRef nonCouvert = enjeu("E-2", ImportanceContexte.FORTE);
        LienContexte lien = new LienContexte();
        lien.setId(UUID.randomUUID());
        lien.setEnjeuId(couvert.getId());
        lien.setElementType(TypeElementRO.RISQUE);
        lien.setElementId(UUID.randomUUID());
        lien.setNature(NatureLienContexte.A_L_ORIGINE);
        lien.setJustification("Origine");
        when(enjeux.findAllByDirectionIdAndObsoleteFalseOrderByLibelle(DIRECTION)).thenReturn(List.of(couvert, nonCouvert));
        when(depot.findAllByDirectionIdAndEnjeuIdAndObsoleteFalse(DIRECTION, couvert.getId())).thenReturn(List.of(lien));
        when(depot.findAllByDirectionIdAndEnjeuIdAndObsoleteFalse(DIRECTION, nonCouvert.getId())).thenReturn(List.of());
        when(enjeux.findById(couvert.getId())).thenReturn(Optional.of(couvert));

        CouvertureEnjeuxDto couverture = service.couvertureEnjeux();

        assertThat(couverture.nonCouverts()).isEqualTo(1);
        assertThat(couverture.importanceForteNonCouverts()).isEqualTo(1);
        assertThat(couverture.enjeux()).extracting(CouvertureEnjeuDto::couvert).containsExactly(true, false);
        assertThat(couverture.enjeux().get(0).liens().get(0).nature()).isEqualTo(NatureLienContexte.A_L_ORIGINE);
    }

    @Test
    void unDoublonActifEstRefuse() {
        UUID risqueId = UUID.randomUUID();
        EnjeuRef enjeu = enjeu("E-1", ImportanceContexte.FORTE);
        Risque risque = Risque.builder().reference("R-2026-001").processusId(UUID.randomUUID()).build();
        risque.setId(risqueId);
        risque.setDirectionId(DIRECTION);
        when(risques.findById(risqueId)).thenReturn(Optional.of(risque));
        when(enjeux.findByDirectionIdAndIdExterne(DIRECTION, "E-1")).thenReturn(Optional.of(enjeu));
        when(depot.existsByDirectionIdAndElementTypeAndElementIdAndEnjeuIdAndObsoleteFalse(
                DIRECTION, TypeElementRO.RISQUE, risqueId, enjeu.getId())).thenReturn(true);
        LienSaisie saisie = new LienSaisie(TypeElementRO.RISQUE, risqueId, TypeContexte.ENJEU, "E-1",
                NatureLienContexte.A_L_ORIGINE, "Enjeu à l'origine");

        assertThatThrownBy(() -> service.lier(saisie)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("existe déjà");
        verify(depot, never()).save(any());
    }

    @Test
    void lePreremplissageConserveLesIdentifiantsEtChoisitLOrientation() {
        EnjeuRef enjeu = enjeu("E-OPP", ImportanceContexte.FORTE);
        enjeu.setOrientation(OrientationEnjeu.OPPORTUNITE);
        when(enjeux.findByDirectionIdAndIdExterne(DIRECTION, "E-OPP")).thenReturn(Optional.of(enjeu));

        PreremplissageContexteDto dto = service.preremplir(TypeContexte.ENJEU, "E-OPP", null);

        assertThat(dto.elementType()).isEqualTo(TypeElementRO.OPPORTUNITE);
        assertThat(dto.idExterne()).isEqualTo("E-OPP");
        assertThat(dto.nature()).isEqualTo(NatureLienContexte.A_L_ORIGINE);
    }

    private static EnjeuRef enjeu(String externe, ImportanceContexte importance) {
        EnjeuRef ref = new EnjeuRef();
        ref.setId(UUID.randomUUID());
        ref.setDirectionId(DIRECTION);
        ref.setIdExterne(externe);
        ref.setLibelle("Enjeu " + externe);
        ref.setType(TypeEnjeu.INTERNE);
        ref.setOrientation(OrientationEnjeu.MENACE);
        ref.setImportance(importance);
        ref.setSource(ModuleEnjeux.SOURCE);
        return ref;
    }
}
