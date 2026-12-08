package com.qualiapproche.planification.pilotage.indicateur;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.pilotage.Connexion;
import com.qualiapproche.planification.pilotage.PermissionsPilotage;
import com.qualiapproche.planification.pilotage.calcul.MoteurDeCalcul;
import com.qualiapproche.planification.pilotage.exercice.Exercice;
import com.qualiapproche.planification.pilotage.exercice.ExerciceService;
import com.qualiapproche.planification.pilotage.exercice.StatutExercice;
import com.qualiapproche.planification.pilotage.habilitation.Habilitations;
import com.qualiapproche.planification.pilotage.habilitation.PersonnesDeLaDirection;
import com.qualiapproche.planification.pilotage.journal.ActionJournal;
import com.qualiapproche.planification.pilotage.journal.Journal;
import com.qualiapproche.planification.pilotage.numerotation.NumerotationDuPilotage;
import com.qualiapproche.planification.pilotage.objectif.Objectif;
import com.qualiapproche.planification.pilotage.objectif.ObjectifRepository;
import com.qualiapproche.planification.pilotage.objectif.ObjectifService;
import com.qualiapproche.planification.pilotage.parametrage.UniteMesure;
import com.qualiapproche.planification.pilotage.parametrage.UniteMesureRepository;
import com.qualiapproche.planification.pilotage.processus.ProcessusService;
import com.qualiapproche.planification.pilotage.processus.RoleSurLeProcessus;
import com.qualiapproche.planification.pilotage.resultat.ResultatMesureRepository;
import com.qualiapproche.planification.pilotage.resultat.StatutResultat;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Les indicateurs (UC-10, UC-11) : cible et seuil cohérents, périodes générées, arrêt du suivi tracé. */
class IndicateurServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID PROCESSUS = UUID.randomUUID();

    private final IndicateurRepository depot = mock(IndicateurRepository.class);
    private final ObjectifRepository objectifsLus = mock(ObjectifRepository.class);
    private final ObjectifService objectifs = mock(ObjectifService.class);
    private final UniteMesureRepository unites = mock(UniteMesureRepository.class);
    private final ExerciceService exercices = mock(ExerciceService.class);
    private final ProcessusService processus = mock(ProcessusService.class);
    private final NumerotationDuPilotage numerotation = mock(NumerotationDuPilotage.class);
    private final PeriodesDeMesure periodes = mock(PeriodesDeMesure.class);
    private final ResultatMesureRepository resultats = mock(ResultatMesureRepository.class);
    private final Journal journal = mock(Journal.class);
    private final MoteurDeCalcul moteur = mock(MoteurDeCalcul.class);
    private final PermissionChecker perm = mock(PermissionChecker.class);
    private final Habilitations habilitations = mock(Habilitations.class);
    private final PersonnesDeLaDirection personnes = mock(PersonnesDeLaDirection.class);
    private final IndicateurService service = new IndicateurService(depot, objectifsLus, objectifs, unites, exercices,
            processus, numerotation, periodes, resultats, journal, moteur, perm, habilitations, personnes);

    private Exercice exercice;
    private Objectif objectif;
    private UniteMesure pourcent;

    @BeforeEach
    void preparer() {
        Connexion.en(DIRECTION, PROCESSUS);
        exercice = Exercice.builder().annee(2026).statut(StatutExercice.OUVERT)
                .dateDebut(LocalDate.of(2026, 1, 1)).dateFin(LocalDate.of(2026, 12, 31)).build();
        exercice.setId(UUID.randomUUID());
        objectif = Objectif.builder().code("OBJ-GSI-01").structureId(PROCESSUS).exerciceId(exercice.getId()).actif(true).build();
        objectif.setId(UUID.randomUUID());
        objectif.setDirectionId(DIRECTION);
        pourcent = UniteMesure.builder().code("POURCENT").libelle("Pourcentage").symbole("%").actif(true)
                .valeurMin(BigDecimal.ZERO).valeurMax(new BigDecimal("100")).build();
        pourcent.setId(UUID.randomUUID());
        pourcent.setDirectionId(DIRECTION);

        when(objectifs.deLaDirection(objectif.getId())).thenReturn(objectif);
        when(exercices.ouvert(exercice.getId())).thenReturn(exercice);
        when(unites.findById(pourcent.getId())).thenReturn(Optional.of(pourcent));
        when(processus.sigle(PROCESSUS)).thenReturn("GSI");
        when(numerotation.indicateur(PROCESSUS, "GSI", DIRECTION)).thenReturn("IND-GSI-01");
        when(processus.maDirection()).thenReturn(DIRECTION);
        jeParametre(true);
        when(depot.save(any(Indicateur.class))).thenAnswer(i -> {
            Indicateur ind = i.getArgument(0);
            if (ind.getId() == null) {
                ind.setId(UUID.randomUUID());
                ind.setDirectionId(DIRECTION);
            }
            return ind;
        });
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    private IndicateurSaisie saisie(SensPerformance sens, String cible, String seuil) {
        return new IndicateurSaisie("Taux de disponibilité", "Disponibilité des applications", "H dispo / H ouvrées",
                null, null, pourcent.getId(), sens, FrequenceMesure.MENSUELLE, 2, OrigineDonnee.MANUELLE,
                new BigDecimal(cible), new BigDecimal(seuil), null, true, "resp-mesure", null, null, null);
    }

    private IndicateurSaisie aDoubleValidation(String autorite) {
        IndicateurSaisie s = saisie(SensPerformance.MAXIMISER, "98", "95");
        return new IndicateurSaisie(s.intitule(), s.definition(), s.modeCalcul(), null, null, s.uniteMesureId(), s.sens(),
                s.frequence(), 2, s.origine(), s.cible(), s.seuilCritique(), null, true, s.responsableMesureId(), null,
                true, autorite);
    }

    @Test
    @DisplayName("Le seuil critique est sous la cible à maximiser, au-dessus à minimiser")
    void seuil_du_bon_cote() {
        assertThatCode(() -> IndicateurService.verifierCibleEtSeuil(SensPerformance.MAXIMISER,
                new BigDecimal("98"), new BigDecimal("95"), pourcent)).doesNotThrowAnyException();
        assertThatThrownBy(() -> IndicateurService.verifierCibleEtSeuil(SensPerformance.MAXIMISER,
                new BigDecimal("98"), new BigDecimal("99"), pourcent)).hasMessageContaining("inférieur");
        assertThatThrownBy(() -> IndicateurService.verifierCibleEtSeuil(SensPerformance.MINIMISER,
                new BigDecimal("2"), new BigDecimal("2"), pourcent)).hasMessageContaining("supérieur");
        assertThatThrownBy(() -> IndicateurService.verifierCibleEtSeuil(SensPerformance.MAXIMISER,
                new BigDecimal("98"), null, pourcent)).hasMessageContaining("seuil critique");
    }

    @Test
    @DisplayName("La cible et le seuil restent dans les bornes de l'unité")
    void bornes_de_l_unite() {
        assertThatThrownBy(() -> IndicateurService.verifierCibleEtSeuil(SensPerformance.MAXIMISER,
                new BigDecimal("120"), new BigDecimal("95"), pourcent)).hasMessageContaining("bornes");
    }

    @Test
    @DisplayName("Un indicateur créé reçoit son code, le processus de son objectif, ses périodes et une ligne de journal")
    void creer_un_indicateur() {
        IndicateurDto cree = service.creer(objectif.getId(), saisie(SensPerformance.MAXIMISER, "98", "95"));

        assertThat(cree.code()).isEqualTo("IND-GSI-01");
        assertThat(cree.structureId()).isEqualTo(PROCESSUS);
        assertThat(cree.dateActivation()).isEqualTo(exercice.getDateDebut());
        verify(processus).exigerPilote(PROCESSUS);
        verify(periodes).generer(any(Indicateur.class), eq(exercice));
        verify(journal).creation(any());
    }

    /** L'appelant détient-il la permission de paramétrage du pilotage ? */
    private void jeParametre(boolean oui) {
        when(perm.detient(PermissionsPilotage.PARAMETRAGE, PermissionsPilotage.CONFIG_GESTION)).thenReturn(oui);
    }

    @Test
    @DisplayName("Double validation : la personne qui confirme est choisie sur l'indicateur, et ce n'est pas le pilote")
    void double_validation_choisit_son_autorite() {
        assertThatThrownBy(() -> service.creer(objectif.getId(), aDoubleValidation(" "))).hasMessageContaining("confirmera");
        assertThatThrownBy(() -> service.creer(objectif.getId(), aDoubleValidation("utilisateur")))
                .hasMessageContaining("propres validations");

        IndicateurDto cree = service.creer(objectif.getId(), aDoubleValidation("dg"));

        assertThat(cree.doubleValidation()).isTrue();
        assertThat(cree.autoriteValidationId()).isEqualTo("dg");
    }

    @Test
    @DisplayName("Sans double validation, l'autorité saisie est ignorée ; on ne la retire pas tant qu'un résultat attend sa confirmation")
    void retirer_la_double_validation() {
        Indicateur indicateur = suivi();
        indicateur.setDoubleValidation(true);
        indicateur.setAutoriteValidationId("dg");
        when(resultats.existsByIndicateurIdAndStatutIn(eq(indicateur.getId()), any())).thenReturn(true);

        assertThatThrownBy(() -> service.modifier(indicateur.getId(), saisie(SensPerformance.MAXIMISER, "98", "95")))
                .hasMessageContaining("attendent leur confirmation");

        when(resultats.existsByIndicateurIdAndStatutIn(eq(indicateur.getId()), any())).thenReturn(false);
        IndicateurDto modifie = service.modifier(indicateur.getId(), saisie(SensPerformance.MAXIMISER, "98", "95"));
        assertThat(modifie.doubleValidation()).isFalse();
        assertThat(modifie.autoriteValidationId()).isNull();
    }

    @Test
    @DisplayName("Une pondération hors 1–3 est refusée")
    void ponderation_hors_bornes() {
        IndicateurSaisie s = saisie(SensPerformance.MAXIMISER, "98", "95");
        IndicateurSaisie lourde = new IndicateurSaisie(s.intitule(), s.definition(), s.modeCalcul(), null, null,
                s.uniteMesureId(), s.sens(), s.frequence(), 4, s.origine(), s.cible(), s.seuilCritique(), null, false,
                s.responsableMesureId(), null, null, null);

        assertThatThrownBy(() -> service.creer(objectif.getId(), lourde)).hasMessageContaining("pondération");
        verify(depot, never()).save(any());
    }

    private Indicateur suivi() {
        Indicateur i = Indicateur.builder().code("IND-GSI-01").objectifId(objectif.getId()).structureId(PROCESSUS)
                .uniteMesureId(pourcent.getId()).sens(SensPerformance.MAXIMISER).frequence(FrequenceMesure.MENSUELLE)
                .poids(2).origine(OrigineDonnee.MANUELLE).cible(new BigDecimal("98")).seuilCritique(new BigDecimal("95"))
                .intitule("Taux").definition("D").modeCalcul("M").responsableMesureId("r").actif(true)
                .dateActivation(LocalDate.of(2026, 1, 1)).build();
        i.setId(UUID.randomUUID());
        i.setDirectionId(DIRECTION);
        when(depot.findById(i.getId())).thenReturn(Optional.of(i));
        return i;
    }

    @Test
    @DisplayName("Changer de fréquence régénère les périodes ; changer la cible ne les touche pas")
    void regeneration_des_periodes() {
        Indicateur indicateur = suivi();

        service.modifier(indicateur.getId(), saisie(SensPerformance.MAXIMISER, "99", "95"));
        verify(periodes, never()).regenerer(any(), any());
        verify(journal).modifications(any(), anyMap(), anyMap());

        IndicateurSaisie s = saisie(SensPerformance.MAXIMISER, "99", "95");
        service.modifier(indicateur.getId(), new IndicateurSaisie(s.intitule(), s.definition(), s.modeCalcul(), null,
                null, s.uniteMesureId(), s.sens(), FrequenceMesure.TRIMESTRIELLE, 2, s.origine(), s.cible(),
                s.seuilCritique(), null, true, s.responsableMesureId(), null, null, null));
        verify(periodes).regenerer(indicateur, exercice);
        verify(moteur, atLeastOnce()).recalculerIndicateur(indicateur.getId());
    }

    @Test
    @DisplayName("Arrêter le suivi exige un motif, retire les périodes suivantes et se journalise")
    void desactiver() {
        Indicateur indicateur = suivi();

        assertThatThrownBy(() -> service.desactiver(indicateur.getId(), new DesactivationSaisie(null, " ")))
                .isInstanceOf(BusinessException.class).hasMessageContaining("motif");

        LocalDate arret = LocalDate.of(2026, 9, 30);
        IndicateurDto desactive = service.desactiver(indicateur.getId(), new DesactivationSaisie(arret, "Processus refondu"));

        assertThat(desactive.actif()).isFalse();
        assertThat(desactive.dateDesactivation()).isEqualTo(arret);
        verify(periodes).arreter(indicateur, arret);
        verify(journal).action(any(), eq(ActionJournal.DESACTIVATION), eq("actif"), eq(true), eq(false));
    }

    @Test
    @DisplayName("Un résultat en attente de décision retient l'arrêt du suivi")
    void desactivation_refusee_si_resultat_soumis() {
        Indicateur indicateur = suivi();
        when(resultats.existsByIndicateurIdAndStatutIn(indicateur.getId(), StatutResultat.EN_ATTENTE)).thenReturn(true);

        assertThatThrownBy(() -> service.desactiver(indicateur.getId(), new DesactivationSaisie(null, "Refonte")))
                .isInstanceOf(BusinessException.class).hasMessageContaining("attend une décision");
        assertThat(indicateur.isActif()).isTrue();
    }

    @Test
    @DisplayName("Un indicateur désactivé ne se modifie plus")
    void desactive_fige() {
        Indicateur indicateur = suivi();
        indicateur.setActif(false);

        assertThatThrownBy(() -> service.modifier(indicateur.getId(), saisie(SensPerformance.MAXIMISER, "98", "95")))
                .isInstanceOf(BusinessException.class).hasMessageContaining("plus suivi");
    }

    @Test
    @DisplayName("Double validation : sans la permission de paramétrage, le pilote ne l'active, ne la retire ni ne change d'autorité")
    void double_validation_reservee_au_parametrage() {
        jeParametre(false);
        assertThatThrownBy(() -> service.creer(objectif.getId(), aDoubleValidation("dg")))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));

        Indicateur indicateur = suivi();
        indicateur.setDoubleValidation(true);
        indicateur.setAutoriteValidationId("dg");
        // La retirer le temps de valider seul, puis la remettre : refusé.
        assertThatThrownBy(() -> service.modifier(indicateur.getId(), saisie(SensPerformance.MAXIMISER, "98", "95")))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        assertThatThrownBy(() -> service.modifier(indicateur.getId(), aDoubleValidation("copain")))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        assertThat(indicateur.isDoubleValidation()).isTrue();
        assertThat(indicateur.getAutoriteValidationId()).isEqualTo("dg");

        // Le formulaire qui la renvoie inchangée passe sans la permission.
        assertThat(service.modifier(indicateur.getId(), aDoubleValidation("dg")).autoriteValidationId()).isEqualTo("dg");
    }

    @Test
    @DisplayName("Double validation : l'autorité n'est ni pilote ni copilote du processus, et c'est une personne active de la direction")
    void autorite_hors_de_l_equipe_et_de_la_direction() {
        when(habilitations.roleDe(PROCESSUS, "copilote")).thenReturn(Optional.of(RoleSurLeProcessus.COPILOTE));
        when(habilitations.roleDe(PROCESSUS, "pilote")).thenReturn(Optional.of(RoleSurLeProcessus.PILOTE));
        when(personnes.exiger("inconnu", DIRECTION))
                .thenThrow(new BusinessException("Aucun utilisateur ne porte cet identifiant : inconnu", HttpStatus.BAD_REQUEST));

        assertThatThrownBy(() -> service.creer(objectif.getId(), aDoubleValidation("copilote"))).hasMessageContaining("ni le pilote");
        assertThatThrownBy(() -> service.creer(objectif.getId(), aDoubleValidation("pilote"))).hasMessageContaining("ni le pilote");
        assertThatThrownBy(() -> service.creer(objectif.getId(), aDoubleValidation("inconnu"))).hasMessageContaining("Aucun utilisateur");
        verify(depot, never()).save(any());

        assertThat(service.creer(objectif.getId(), aDoubleValidation("dg")).autoriteValidationId()).isEqualTo("dg");
        verify(personnes).exiger("dg", DIRECTION);
    }
}
