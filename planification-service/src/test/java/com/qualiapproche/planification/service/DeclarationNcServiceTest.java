package com.qualiapproche.planification.service;

import com.qualiapproche.common.dto.NiveauNonConformiteDto;
import com.qualiapproche.common.dto.NonConformiteDto;
import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.dto.TypeNonConformiteDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.Connexion;
import com.qualiapproche.planification.client.AmeliorationClient;
import com.qualiapproche.planification.client.ReferentielClient;
import com.qualiapproche.planification.dto.DeclarationNcDto;
import com.qualiapproche.planification.dto.DeclarationNcSaisie;
import com.qualiapproche.planification.dto.PropositionDeNcDto;
import com.qualiapproche.planification.entities.AlertePilotage;
import com.qualiapproche.planification.entities.DeclenchementNC;
import com.qualiapproche.planification.entities.EvaluationIndicateur;
import com.qualiapproche.planification.entities.Indicateur;
import com.qualiapproche.planification.entities.PeriodeMesure;
import com.qualiapproche.planification.enumeration.SensPerformance;
import com.qualiapproche.planification.enumeration.StatutAlerte;
import com.qualiapproche.planification.repository.AlertePilotageRepository;
import com.qualiapproche.planification.repository.DeclenchementNCRepository;
import com.qualiapproche.planification.repository.EvaluationIndicateurRepository;
import com.qualiapproche.planification.repository.PeriodeMesureRepository;
import com.qualiapproche.planification.repository.UniteMesureRepository;
import com.qualiapproche.planification.utils.CodesPilotage;
import feign.FeignException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Déclarer une NC depuis un écart (UC-17) : préconditions, NC créée dans son module, lien gardé, alerte traitée. */
class DeclarationNcServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID PROCESSUS = UUID.randomUUID();

    private final IndicateurService indicateurs = mock(IndicateurService.class);
    private final EvaluationIndicateurRepository evaluations = mock(EvaluationIndicateurRepository.class);
    private final PeriodeMesureRepository periodes = mock(PeriodeMesureRepository.class);
    private final UniteMesureRepository unites = mock(UniteMesureRepository.class);
    private final ProcessusService processus = mock(ProcessusService.class);
    private final ReferentielClient referentiel = mock(ReferentielClient.class);
    private final AmeliorationClient amelioration = mock(AmeliorationClient.class);
    private final DeclenchementNCRepository declenchements = mock(DeclenchementNCRepository.class);
    private final AlertePilotageRepository alertes = mock(AlertePilotageRepository.class);
    private final Journal journal = mock(Journal.class);
    private final DeclarationNcService service = new DeclarationNcService(indicateurs, evaluations, periodes, unites, processus,
            referentiel, amelioration, declenchements, alertes, journal);

    private Indicateur indicateur;
    private PeriodeMesure octobre;
    private final TypeNonConformiteDto revue = TypeNonConformiteDto.builder().libelle("Revue de processus").build();
    private final NiveauNonConformiteDto majeure = NiveauNonConformiteDto.builder().libelle("Majeure").score(3).build();

    @BeforeEach
    void preparer() {
        Connexion.en(DIRECTION, PROCESSUS);
        indicateur = Indicateur.builder().code("IND-GSI-05").intitule("Disponibilité").structureId(PROCESSUS)
                .uniteMesureId(UUID.randomUUID()).sens(SensPerformance.MAXIMISER).cible(new BigDecimal("98"))
                .seuilCritique(new BigDecimal("95")).actif(true).build();
        indicateur.setId(UUID.randomUUID());
        indicateur.setDirectionId(DIRECTION);
        octobre = PeriodeMesure.builder().libelle("Oct. 2026").dateDebut(LocalDate.of(2026, 10, 1)).build();
        octobre.setId(UUID.randomUUID());
        revue.setId(UUID.randomUUID());
        majeure.setId(UUID.randomUUID());

        when(indicateurs.deLaDirection(indicateur.getId())).thenReturn(indicateur);
        when(processus.estPiloteOuCopilote(PROCESSUS)).thenReturn(true);
        when(periodes.findById(octobre.getId())).thenReturn(Optional.of(octobre));
        when(unites.findById(any())).thenReturn(Optional.empty());
        StructureDto gsi = StructureDto.builder().libelleCourt("GSI").libelleLong("Gestion des SI").typeProcessusLibelle("Support").build();
        when(referentiel.structure(PROCESSUS)).thenReturn(gsi);
        when(amelioration.types(anyInt())).thenReturn(new AmeliorationClient.PageDeTypes(List.of(revue)));
        when(amelioration.niveaux(anyInt())).thenReturn(new AmeliorationClient.PageDeNiveaux(List.of(majeure)));
        when(declenchements.findByIndicateurIdAndPeriodeMesureId(any(), any())).thenReturn(Optional.empty());
        when(declenchements.save(any(DeclenchementNC.class))).thenAnswer(i -> {
            DeclenchementNC d = i.getArgument(0);
            d.setId(UUID.randomUUID());
            return d;
        });
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    private void derniere(String statut) {
        when(evaluations.findAllByIndicateurIdOrderByDateDebutAsc(indicateur.getId())).thenReturn(List.of(
                EvaluationIndicateur.builder().periodeMesureId(octobre.getId()).statut(statut).valeur(new BigDecimal("90"))
                        .periodesSousSeuil(2).build()));
    }

    private DeclarationNcSaisie saisie(UUID alerteId) {
        return new DeclarationNcSaisie(revue.getId(), majeure.getId(), "Écart constaté en revue.", alerteId);
    }

    @Test
    @DisplayName("Le formulaire propose « Revue de processus », la gravité la plus haute et la description de l'écart")
    void proposition() {
        derniere(CodesPilotage.NON_ATTEINT);

        PropositionDeNcDto proposition = service.proposition(indicateur.getId());

        assertThat(proposition.typePropose()).isEqualTo(revue.getId());
        assertThat(proposition.gravitePropose()).isEqualTo(majeure.getId());
        assertThat(proposition.periodeLibelle()).isEqualTo("Oct. 2026");
        assertThat(proposition.description()).contains("IND-GSI-05").contains("Oct. 2026 : 90").contains("depuis 2 périodes");
        assertThat(proposition.dejaDeclaree()).isNull();
    }

    @Test
    @DisplayName("Un indicateur qui n'est pas en écart ne fait pas déclarer de NC")
    void pas_en_ecart() {
        derniere(CodesPilotage.VIGILANCE);

        assertThatThrownBy(() -> service.declarer(indicateur.getId(), saisie(null)))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        verify(amelioration, never()).creer(any(), anyBoolean());
    }

    @Test
    @DisplayName("La NC est créée et soumise dans le processus, le lien gardé, l'alerte d'origine traitée")
    void declarer() {
        derniere(CodesPilotage.NON_ATTEINT);
        AlertePilotage al01 = AlertePilotage.builder().structureId(PROCESSUS).statut(StatutAlerte.ACTIVE).build();
        al01.setId(UUID.randomUUID());
        al01.setDirectionId(DIRECTION);
        when(alertes.findById(al01.getId())).thenReturn(Optional.of(al01));
        NonConformiteDto creee = NonConformiteDto.builder().numeroReference("NFQT-GSI-2026-00007").build();
        creee.setId(UUID.randomUUID());
        when(amelioration.creer(any(), eq(true))).thenReturn(creee);

        DeclarationNcDto declaration = service.declarer(indicateur.getId(), saisie(al01.getId()));

        ArgumentCaptor<NonConformiteDto> nc = ArgumentCaptor.forClass(NonConformiteDto.class);
        verify(amelioration).creer(nc.capture(), eq(true));
        assertThat(nc.getValue().getStructureSoumissionId()).isEqualTo(PROCESSUS.toString());
        assertThat(nc.getValue().getStructureSoumissionLibelle()).isEqualTo("Gestion des SI");
        assertThat(nc.getValue().getTypeNonConformiteLibelle()).isEqualTo("Revue de processus");
        assertThat(nc.getValue().getNiveauNonConformiteLibelle()).isEqualTo("Majeure");
        assertThat(nc.getValue().getOriginNonConformiteLibelle()).contains("IND-GSI-05").contains("Oct. 2026");
        assertThat(declaration.numeroNc()).isEqualTo("NFQT-GSI-2026-00007");
        assertThat(al01.getStatut()).isEqualTo(StatutAlerte.TRAITEE);
    }

    @Test
    @DisplayName("Un écart déjà déclaré ne l'est pas deux fois")
    void deja_declare() {
        derniere(CodesPilotage.NON_ATTEINT);
        when(declenchements.findByIndicateurIdAndPeriodeMesureId(indicateur.getId(), octobre.getId()))
                .thenReturn(Optional.of(DeclenchementNC.builder().numeroNc("NFQT-GSI-2026-00007").build()));

        assertThatThrownBy(() -> service.declarer(indicateur.getId(), saisie(null))).hasMessageContaining("NFQT-GSI-2026-00007");
        verify(amelioration, never()).creer(any(), anyBoolean());
    }

    @Test
    @DisplayName("Module NC indisponible : rien n'est créé, et la saisie est à garder")
    void module_indisponible() {
        derniere(CodesPilotage.NON_ATTEINT);
        when(amelioration.creer(any(), eq(true))).thenThrow(mock(FeignException.ServiceUnavailable.class));

        assertThatThrownBy(() -> service.declarer(indicateur.getId(), saisie(null)))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
        verify(declenchements, never()).save(any());
    }

    @Test
    @DisplayName("Ni pilote ni copilote : la déclaration est refusée")
    void reserve_au_pilote_et_au_copilote() {
        when(processus.estPiloteOuCopilote(PROCESSUS)).thenReturn(false);

        assertThatThrownBy(() -> service.proposition(indicateur.getId()))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }
}
