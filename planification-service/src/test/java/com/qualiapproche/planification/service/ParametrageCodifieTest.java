package com.qualiapproche.planification.service;

import com.qualiapproche.planification.entities.mappers.NiveauQualificationMapperImpl;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.Connexion;
import com.qualiapproche.planification.dto.NiveauQualificationDto;
import com.qualiapproche.planification.entities.NiveauQualification;
import com.qualiapproche.planification.repository.NiveauQualificationRepository;
import com.qualiapproche.planification.utils.CodesPilotage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Les listes codifiées du pilotage (UC-19), éprouvées sur les statuts : le code est unique et
 * figé sur une valeur système, qui ne se retire pas.
 */
class ParametrageCodifieTest {

    private static final UUID MA_DIRECTION = UUID.randomUUID();

    private final NiveauQualificationRepository depot = mock(NiveauQualificationRepository.class);
    private final ValeursLivrees valeursLivrees = mock(ValeursLivrees.class);
    private final MoteurDeCalcul moteur = mock(MoteurDeCalcul.class);
    private final NiveauQualificationService service =
            new NiveauQualificationService(depot, new NiveauQualificationMapperImpl(), valeursLivrees, moteur);

    @BeforeEach
    void connecter() {
        Connexion.en(MA_DIRECTION, null);
        when(depot.save(any(NiveauQualification.class))).thenAnswer(i -> i.getArgument(0));
        when(depot.findByDirectionIdAndCode(any(), anyString())).thenReturn(Optional.empty());
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    private static NiveauQualification nonRenseigne() {
        NiveauQualification statut = NiveauQualification.builder().code(CodesPilotage.NON_RENSEIGNE)
                .libelle("Non renseigné").ordre(4).systeme(true).actif(true)
                .couleur("#94a3b8").points(0).inclusDansIndice(false).rangGravite(0).build();
        statut.setId(UUID.randomUUID());
        statut.setDirectionId(MA_DIRECTION);
        return statut;
    }

    private static NiveauQualificationDto saisie(String code, String libelle) {
        NiveauQualificationDto dto = new NiveauQualificationDto();
        dto.setCode(code);
        dto.setLibelle(libelle);
        dto.setOrdre(5);
        dto.setActif(true);
        dto.setCouleur("#123ABC");
        dto.setPoints(25);
        dto.setInclusDansIndice(true);
        dto.setRangGravite(9);
        return dto;
    }

    @Test
    @DisplayName("La première lecture d'une direction lui livre ses valeurs de départ")
    void la_lecture_livre_les_valeurs_de_depart() {
        service.lister(false);

        verify(valeursLivrees).garantir(MA_DIRECTION);
        verify(depot).findAllByDirectionIdAndActifTrue(any(), any(Sort.class));
    }

    @Test
    @DisplayName("Une valeur système ne se retire pas")
    void une_valeur_systeme_ne_se_retire_pas() {
        NiveauQualification statut = nonRenseigne();
        when(depot.findById(statut.getId())).thenReturn(Optional.of(statut));

        assertThatThrownBy(() -> service.retirer(statut.getId()))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        assertThat(statut.isActif()).isTrue();
        verify(depot, never()).save(any());
    }

    @Test
    @DisplayName("Une valeur système garde son code et sa règle de calcul ; libellé, couleur et points changent")
    void une_valeur_systeme_garde_son_code() {
        NiveauQualification statut = nonRenseigne();
        when(depot.findById(statut.getId())).thenReturn(Optional.of(statut));

        NiveauQualificationDto modifie = service.modifier(statut.getId(), saisie("AUTRE", "Pas de mesure"));

        assertThat(modifie.getCode()).isEqualTo(CodesPilotage.NON_RENSEIGNE);
        assertThat(modifie.isInclusDansIndice()).isFalse();
        assertThat(modifie.getRangGravite()).isZero();
        assertThat(modifie.getLibelle()).isEqualTo("Pas de mesure");
        assertThat(modifie.getCouleur()).isEqualTo("#123abc");
        assertThat(modifie.getPoints()).isEqualTo(25);
        verify(moteur).recalculerDirection(MA_DIRECTION);
    }

    @Test
    @DisplayName("Un code se met en majuscules et ne se partage pas dans la direction")
    void un_code_est_unique_dans_la_direction() {
        assertThat(service.creer(saisie("en_retard", "En retard")).getCode()).isEqualTo("EN_RETARD");

        when(depot.findByDirectionIdAndCode(MA_DIRECTION, "ATTEINT")).thenReturn(Optional.of(nonRenseigne()));
        assertThatThrownBy(() -> service.creer(saisie("atteint", "Atteint bis")))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    @DisplayName("Un code mal formé ou des points hors 0–100 sont refusés")
    void les_saisies_mal_formees_sont_refusees() {
        assertThatThrownBy(() -> service.creer(saisie("code avec espaces", "X"))).isInstanceOf(BusinessException.class);
        NiveauQualificationDto trop = saisie("TROP", "Trop");
        trop.setPoints(150);
        assertThatThrownBy(() -> service.creer(trop)).isInstanceOf(BusinessException.class);
    }
}
