package com.qualiapproche.planification.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.dto.DestinataireDto;
import com.qualiapproche.common.dto.StructureDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.Connexion;
import com.qualiapproche.planification.dto.CotationSaisie;
import com.qualiapproche.planification.dto.CoteDuRisque;
import com.qualiapproche.planification.dto.ReouvertureSaisie;
import com.qualiapproche.planification.dto.RisqueDto;
import com.qualiapproche.planification.dto.RisqueResumeDto;
import com.qualiapproche.planification.dto.RisqueSaisie;
import com.qualiapproche.planification.entities.CotationRisque;
import com.qualiapproche.planification.entities.ReglagesRisques;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.NiveauCriticite;
import com.qualiapproche.planification.enumeration.OptionTraitement;
import com.qualiapproche.planification.enumeration.SourceIdentification;
import com.qualiapproche.planification.enumeration.StatutRisque;
import com.qualiapproche.planification.enumeration.TypeCotation;
import com.qualiapproche.planification.numerotation.NumerotationDesRisques;
import com.qualiapproche.planification.repository.CotationRisqueRepository;
import com.qualiapproche.planification.repository.JournalPilotageRepository;
import com.qualiapproche.planification.repository.MoyenMaitriseRepository;
import com.qualiapproche.planification.repository.RisqueRepository;
import com.qualiapproche.planification.utils.PermissionsRisques;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Le registre des risques : déclaration au brouillon, droits de modification, cotation sur l'échelle. */
class RisqueServiceTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID PROCESSUS = UUID.randomUUID();
    /** Le sujet du jeton de test (voir {@link Connexion}). */
    private static final String MOI = "utilisateur";

    private final RisqueRepository depot = mock(RisqueRepository.class);
    private final CotationRisqueRepository cotations = mock(CotationRisqueRepository.class);
    private final ReglagesRisquesService reglages = mock(ReglagesRisquesService.class);
    private final ProcessusService processus = mock(ProcessusService.class);
    private final Habilitations habilitations = mock(Habilitations.class);
    private final NumerotationDesRisques numerotation = mock(NumerotationDesRisques.class);
    private final Journal journal = mock(Journal.class);
    private final JournalPilotageRepository historique = mock(JournalPilotageRepository.class);
    private final PermissionChecker perm = mock(PermissionChecker.class);
    private final CircuitDesRisques circuit = mock(CircuitDesRisques.class);
    private final MoyenMaitriseRepository moyens = mock(MoyenMaitriseRepository.class);
    private final CategorieService categories = mock(CategorieService.class);
    private final PersonnesDeLaDirection personnes = mock(PersonnesDeLaDirection.class);
    private final PerimetreService perimetres = mock(PerimetreService.class);
    private final EngagementDesActions engagement = mock(EngagementDesActions.class);
    private final AnnonceAuxEnjeux annonces = mock(AnnonceAuxEnjeux.class);
    private final RisqueService service = new RisqueService(depot, cotations, reglages, processus, habilitations,
            numerotation, journal, historique, perm, circuit, moyens, categories, personnes, perimetres, engagement,
            annonces);
    private static final UUID ACHATS = UUID.randomUUID();

    @BeforeEach
    void preparer() {
        Connexion.en(DIRECTION, PROCESSUS);
        StructureDto structure = new StructureDto();
        structure.setId(PROCESSUS);
        structure.setLibelleLong("Gestion des systèmes d'information");
        structure.setTypeStructure("SERVICE");
        when(processus.processusANommer(PROCESSUS)).thenReturn(structure);
        when(processus.directionDe(structure)).thenReturn(DIRECTION);
        when(processus.maDirection()).thenReturn(DIRECTION);
        when(processus.sigles(any())).thenReturn(Map.of());
        when(reglages.deLaDirection(DIRECTION)).thenReturn(ReglagesRisques.parDefaut());
        when(numerotation.risque(eq(DIRECTION), anyInt())).thenReturn("R-2026-001");
        when(habilitations.equipeOuVide(PROCESSUS)).thenReturn(new Habilitations.Equipe(List.of(), List.of()));
        when(depot.save(any(Risque.class))).thenAnswer(i -> {
            Risque r = i.getArgument(0);
            if (r.getId() == null) {
                r.setId(UUID.randomUUID());
                r.setCreatedById(MOI);
            }
            return r;
        });
    }

    @AfterEach
    void deconnecter() {
        Connexion.fermer();
    }

    private static RisqueSaisie saisie(String intitule, UUID processusId) {
        return new RisqueSaisie(intitule, null, processusId, null, null, null, null, null, null, null, null, null,
                List.of("Fournisseur unique", "  "), null, null, null);
    }

    private Risque existant(StatutRisque statut, String responsable, String createur) {
        Risque r = Risque.builder().reference("R-2026-001").intitule("Risque existant").processusId(PROCESSUS)
                .statut(statut).responsableId(responsable).build();
        r.setId(UUID.randomUUID());
        r.setDirectionId(DIRECTION);
        r.setCreatedById(createur);
        when(depot.findById(r.getId())).thenReturn(Optional.of(r));
        return r;
    }

    @Test
    @DisplayName("Un risque se déclare au brouillon, référencé, et sa fiche dit ce qui manque pour le soumettre")
    void declarer() {
        RisqueDto cree = service.creer(saisie("Rupture d'approvisionnement", PROCESSUS));

        assertThat(cree.reference()).isEqualTo("R-2026-001");
        assertThat(cree.statut().code()).isEqualTo("BROUILLON");
        assertThat(cree.processusLibelle()).isEqualTo("Gestion des systèmes d'information");
        assertThat(cree.causes()).containsExactly("Fournisseur unique");
        assertThat(cree.manquants()).containsExactly("Événement redouté", "Catégorie", "Source", "Responsable");
        assertThat(cree.courante()).isNull();
        verify(journal).creation(any());
        // Le circuit s'ouvre à l'identification ; seule l'absence de plan non soldé est déjà établie.
        verify(circuit).ouvrir(any(Risque.class));
        verify(circuit).declarer(any(), eq("RISQUE_AUCUN_PLAN_NON_SOLDE"), eq(true));
    }

    @Test
    @DisplayName("Le pilote nommé du processus est proposé quand il est seul")
    void pilote_propose() {
        DestinataireDto pilote = new DestinataireDto();
        pilote.setUserId("pilote-1");
        pilote.setNomComplet("Awa Ouédraogo");
        when(habilitations.equipeOuVide(PROCESSUS)).thenReturn(new Habilitations.Equipe(List.of(pilote), List.of()));

        RisqueDto cree = service.creer(saisie("Rupture d'approvisionnement", PROCESSUS));

        assertThat(cree.piloteId()).isEqualTo("pilote-1");
        assertThat(cree.piloteNom()).isEqualTo("Awa Ouédraogo");
    }

    @Test
    @DisplayName("Un intitulé trop court, ou un processus d'une autre direction, est refusé")
    void declaration_refusee() {
        assertThatThrownBy(() -> service.creer(saisie("abc", PROCESSUS)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("intitulé");

        when(processus.maDirection()).thenReturn(UUID.randomUUID());
        assertThatThrownBy(() -> service.creer(saisie("Rupture d'approvisionnement", PROCESSUS)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("direction");
        verify(depot, never()).save(any());
    }

    @Test
    @DisplayName("Un tiers ne modifie pas la fiche ; le gestionnaire des risques, si")
    void droits_de_modification() {
        Risque risque = existant(StatutRisque.EN_ANALYSE, "responsable-1", "declarant-1");

        assertThatThrownBy(() -> service.modifier(risque.getId(), saisie("Nouvel intitulé", PROCESSUS)))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));

        when(perm.detient(PermissionsRisques.GESTION)).thenReturn(true);
        assertThat(service.modifier(risque.getId(), saisie("Nouvel intitulé", PROCESSUS)).intitule())
                .isEqualTo("Nouvel intitulé");
        verify(journal).modifications(any(), anyMap(), anyMap());
    }

    @Test
    @DisplayName("Le déclarant modifie son brouillon ; une fiche close ne se modifie plus")
    void declarant_et_fiche_close() {
        Risque brouillon = existant(StatutRisque.BROUILLON, null, MOI);
        assertThat(service.modifier(brouillon.getId(), saisie("Intitulé corrigé", PROCESSUS)).intitule())
                .isEqualTo("Intitulé corrigé");

        Risque clos = existant(StatutRisque.CLOS, MOI, MOI);
        assertThatThrownBy(() -> service.modifier(clos.getId(), saisie("Intitulé corrigé", PROCESSUS)))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    @DisplayName("Une cotation donne score et niveau, entre à l'historique et devient la criticité courante")
    void coter() {
        Risque risque = existant(StatutRisque.EN_ANALYSE, MOI, "declarant-1");

        RisqueDto cote = service.coter(risque.getId(), new CotationSaisie(TypeCotation.BRUTE, 3, 4, "Avant contrôles"));

        ArgumentCaptor<CotationRisque> enregistree = ArgumentCaptor.forClass(CotationRisque.class);
        verify(cotations).save(enregistree.capture());
        assertThat(enregistree.getValue().getScore()).isEqualTo(12);
        assertThat(enregistree.getValue().getNiveau()).isEqualTo(NiveauCriticite.ELEVE);
        assertThat(cote.brute().score()).isEqualTo(12);
        assertThat(cote.courante().niveau().code()).isEqualTo("ELEVE");
        assertThat(cote.courante().horsAppetence()).isTrue();

        RisqueDto actuelle = service.coter(risque.getId(), new CotationSaisie(TypeCotation.ACTUELLE, 2, 3, null));
        assertThat(actuelle.courante().score()).isEqualTo(6);
        assertThat(actuelle.courante().horsAppetence()).isFalse();
    }

    @Test
    @DisplayName("Avec la règle P × G × (1 − maîtrise), l'actuelle exige la maîtrise ; la cotation garde son paramétrage")
    void coter_avec_la_maitrise() {
        ReglagesRisques regles = ReglagesRisques.parDefaut();
        regles.setRegleCalcul(com.qualiapproche.planification.enumeration.RegleCalcul.PRODUIT_MAITRISE);
        when(reglages.deLaDirection(DIRECTION)).thenReturn(regles);
        Risque risque = existant(StatutRisque.EN_ANALYSE, MOI, "declarant-1");

        service.coter(risque.getId(), new CotationSaisie(TypeCotation.BRUTE, 4, 5, null, 3));
        assertThat(risque.getScoreBrut()).isEqualTo(20);
        assertThat(risque.cote(TypeCotation.BRUTE).maitrise()).isNull();

        assertThatThrownBy(() -> service.coter(risque.getId(), new CotationSaisie(TypeCotation.ACTUELLE, 4, 5, null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("maîtrise");
        assertThatThrownBy(() -> service.coter(risque.getId(), new CotationSaisie(TypeCotation.ACTUELLE, 4, 5, null, 9)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("de 1 à 4");

        RisqueDto cote = service.coter(risque.getId(), new CotationSaisie(TypeCotation.ACTUELLE, 4, 5, null, 3));
        assertThat(cote.actuelle().score()).isEqualTo(10);
        assertThat(cote.actuelle().maitrise()).isEqualTo(3);
        assertThat(cote.actuelle().libelleProbabilite()).isEqualTo("Probable");
        assertThat(cote.actuelle().decideur()).isEqualTo("Direction");
        ArgumentCaptor<CotationRisque> enregistrees = ArgumentCaptor.forClass(CotationRisque.class);
        verify(cotations, org.mockito.Mockito.times(2)).save(enregistrees.capture());
        CotationRisque actuelle = enregistrees.getAllValues().get(1);
        assertThat(actuelle.getCoefficientMaitrise()).isEqualTo(0.5);
        assertThat(actuelle.getRegleCalcul()).isEqualTo(com.qualiapproche.planification.enumeration.RegleCalcul.PRODUIT_MAITRISE);
        assertThat(actuelle.getEchelleProbabilite()).isEqualTo(5);
    }

    @Test
    @DisplayName("Passer de 5 à 3 niveaux projette les cotations des fiches et les reclasse ; les faits sont redéclarés")
    void reclassement_apres_changement_d_echelle() {
        Risque risque = existant(StatutRisque.EN_TRAITEMENT, "responsable-1", MOI);
        risque.noter(TypeCotation.BRUTE, 4, 5, null, 20);
        risque.noter(TypeCotation.ACTUELLE, 2, 3, 2, 6);
        when(depot.findAllByDirectionIdOrderByReferenceDesc(DIRECTION)).thenReturn(List.of(risque));
        ReglagesRisques trois = ReglagesRisques.parDefaut();
        trois.setEchelleProbabilite(3);
        trois.setEchelleGravite(3);
        trois.setSeuilModere(3);
        trois.setSeuilEleve(5);
        trois.setSeuilCritique(7);
        trois.setSeuilAppetence(4);
        when(reglages.deLaDirection(DIRECTION)).thenReturn(trois);

        service.surReglagesModifies(new com.qualiapproche.planification.dto.ReglagesRisquesModifies(
                DIRECTION, 5, 5, 4));

        assertThat(risque.cote(TypeCotation.BRUTE)).isEqualTo(new CoteDuRisque(3, 3, null, 9));
        assertThat(risque.cote(TypeCotation.ACTUELLE)).isEqualTo(new CoteDuRisque(2, 2, 2, 4));
        verify(journal).modifications(any(), anyMap(), anyMap());
        // Actuelle 4 sur 3 × 3 : revenue dans l'appétence (4), la clôture s'ouvre.
        verify(circuit).declarer(risque.getId(), "RISQUE_CLOTURABLE", true);
    }

    @Test
    @DisplayName("Une cotation hors de l'échelle est refusée")
    void cotation_hors_echelle() {
        Risque risque = existant(StatutRisque.EN_ANALYSE, MOI, "declarant-1");

        assertThatThrownBy(() -> service.coter(risque.getId(), new CotationSaisie(TypeCotation.BRUTE, 6, 2, null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("de 1 à 5");
        verify(cotations, never()).save(any());
    }

    @Test
    @DisplayName("Le registre ne montre que la direction de l'appelant, sans les archivés par défaut")
    void registre() {
        Risque visible = Risque.builder().reference("R-2026-002").intitule("Visible").processusId(PROCESSUS)
                .statut(StatutRisque.EN_ANALYSE).build();
        visible.setEvenementRedoute("Panne générale");
        visible.setCategorieId(ACHATS);
        visible.setCategorie("Fournisseurs › Achats");
        Risque archive = Risque.builder().reference("R-2026-001").intitule("Archivé").processusId(PROCESSUS)
                .statut(StatutRisque.CLOS).archive(true).build();
        when(depot.findAllByDirectionIdOrderByReferenceDesc(DIRECTION)).thenReturn(List.of(visible, archive));
        when(processus.sigles(any())).thenReturn(Map.of(PROCESSUS, "GSI"));

        assertThat(service.registre(null, null, false)).extracting(RisqueResumeDto::reference).containsExactly("R-2026-002");
        assertThat(service.registre(null, null, true)).hasSize(2);
        assertThat(service.registre(null, StatutRisque.CLOS, true)).extracting(RisqueResumeDto::reference)
                .containsExactly("R-2026-001");

        RisqueResumeDto ligne = service.registre(null, null, false).get(0);
        assertThat(ligne.evenementRedoute()).isEqualTo("Panne générale");
        assertThat(ligne.processusCode()).isEqualTo("GSI");
        assertThat(ligne.categorieId()).isEqualTo(ACHATS);
        assertThat(ligne.categorieLibelle()).isEqualTo("Fournisseurs");
        assertThat(ligne.sousCategorieLibelle()).isEqualTo("Achats");
    }

    @Test
    @DisplayName("Le registre paginé se borne et se trie en base, puis projette la page en DTO")
    void registre_pagine() {
        Risque visible = Risque.builder().reference("R-2026-002").intitule("Visible").processusId(PROCESSUS)
                .statut(StatutRisque.EN_ANALYSE).build();
        visible.setEvenementRedoute("Panne générale");
        when(depot.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(visible), PageRequest.of(0, 10), 27));
        when(processus.sigles(any())).thenReturn(Map.of(PROCESSUS, "GSI"));

        Page<RisqueResumeDto> page = service.registre(null, PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(27);
        assertThat(page.getContent()).extracting(RisqueResumeDto::evenementRedoute).containsExactly("Panne générale");
        assertThat(page.getContent()).extracting(RisqueResumeDto::processusCode).containsExactly("GSI");
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(depot).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getSort().getOrderFor("reference").getDirection())
                .isEqualTo(Sort.Direction.DESC);
    }

    @Test
    @DisplayName("Le tri se limite aux colonnes de la fiche ; toute autre demande se replie sur la référence")
    void tri_verrouille() {
        when(depot.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

        service.registre(null, PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "causes")));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(depot).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getSort().getOrderFor("reference").getDirection())
                .isEqualTo(Sort.Direction.DESC);

        service.registre(null, PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "intitule")));

        verify(depot, org.mockito.Mockito.times(2)).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getSort().getOrderFor("intitule").getDirection())
                .isEqualTo(Sort.Direction.ASC);
    }

    @Test
    @DisplayName("Le nom du responsable est persisté tel quel s'il est transmis, sinon il se résout à l'annuaire")
    void responsable_nom_ou_annuaire() {
        when(personnes.nomOuRien("responsable-1")).thenReturn("Moussa OUÉDRAOGO");

        RisqueSaisie sansNom = new RisqueSaisie("Rupture d'approvisionnement", null, PROCESSUS, null, null,
                "responsable-1", null, null, null, null, null, null, List.of(), null, null, null);
        assertThat(service.creer(sansNom).responsableNom()).isEqualTo("Moussa OUÉDRAOGO");

        RisqueSaisie avecNom = new RisqueSaisie("Rupture d'approvisionnement", null, PROCESSUS, null, null,
                "responsable-1", "Nom transmis", null, null, null, null, null, List.of(), null, null, null);
        assertThat(service.creer(avecNom).responsableNom()).isEqualTo("Nom transmis");
    }

    @Test
    @DisplayName("Un risque d'une autre direction est introuvable")
    void autre_direction() {
        Risque ailleurs = existant(StatutRisque.EN_ANALYSE, MOI, MOI);
        ailleurs.setDirectionId(UUID.randomUUID());

        assertThatThrownBy(() -> service.lire(ailleurs.getId()))
                .isInstanceOf(BusinessException.class)
                .satisfies(e -> assertThat(((BusinessException) e).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    @DisplayName("La catégorie choisie est contrôlée par le paramétrage et son chemin recopié sur la fiche")
    void categorie_parametree() {
        Risque risque = existant(StatutRisque.BROUILLON, MOI, MOI);
        when(categories.exigerPour(ACHATS, com.qualiapproche.planification.enumeration.TypeElementRO.RISQUE, null))
                .thenReturn("Fournisseurs › Achats");
        RisqueSaisie saisie = new RisqueSaisie("Rupture d'approvisionnement", null, PROCESSUS, ACHATS, null, null, null,
                null, null, null, null, null, List.of(), List.of(), null, null);

        RisqueDto modifie = service.modifier(risque.getId(), saisie);

        assertThat(modifie.categorieId()).isEqualTo(ACHATS);
        assertThat(modifie.categorie()).isEqualTo("Fournisseurs › Achats");
        assertThat(modifie.manquants()).doesNotContain("Catégorie");
    }

    @Test
    @DisplayName("Une fiche complétée déclare au moteur les faits qui ouvrent la soumission, une seule fois")
    void faits_declares() {
        Risque risque = existant(StatutRisque.BROUILLON, MOI, MOI);
        RisqueSaisie complete = new RisqueSaisie("Rupture d'approvisionnement", "Arrêt de la production", PROCESSUS,
                ACHATS, SourceIdentification.ATELIER, MOI, "Moi", null, null, null, null, null,
                List.of("Fournisseur unique"), List.of("Retard de livraison"), OptionTraitement.REDUIRE, null);

        service.modifier(risque.getId(), complete);
        verify(circuit).declarer(risque.getId(), "RISQUE_FICHE_COMPLETE", true);
        verify(circuit).declarer(risque.getId(), "RISQUE_OPTION_TRAITER", true);
        assertThat(risque.getFaits()).isEqualTo("RISQUE_AUCUN_PLAN_NON_SOLDE,RISQUE_FICHE_COMPLETE,RISQUE_OPTION_TRAITER");

        service.modifier(risque.getId(), complete);
        verify(circuit, org.mockito.Mockito.times(1)).declarer(risque.getId(), "RISQUE_FICHE_COMPLETE", true);
    }

    @Test
    @DisplayName("Le rappel du circuit recopie l'état de l'étape et confie le suivi au pilote")
    void rappel_en_cours() {
        Risque risque = existant(StatutRisque.EN_TRAITEMENT, "responsable-1", MOI);
        risque.setPiloteId("pilote-1");

        service.surDecisionDuCircuit(risque.getId(), "EN_COURS", "EN_SUIVI", "TRAITEMENT_REALISE", null, Map.of());

        assertThat(risque.getStatut()).isEqualTo(StatutRisque.EN_SUIVI);
        verify(circuit).designerTitulaire(risque.getId(), "pilote-1");

        service.surDecisionDuCircuit(risque.getId(), "EN_COURS", "A_REEVALUER", "DEMANDER_LA_REEVALUATION", null, Map.of());
        verify(circuit).designerTitulaire(risque.getId(), "responsable-1");
    }

    @Test
    @DisplayName("Responsabilité refusée : le journal le dit ; réaffecté, la fiche et les courriels suivent le nouveau")
    void refus_puis_reaffectation() {
        Risque risque = existant(StatutRisque.EN_ANALYSE, "responsable-1", MOI);
        when(personnes.nomOuRien("responsable-2")).thenReturn("Issa Traoré");

        service.surDecisionDuCircuit(risque.getId(), "EN_COURS", "EN_ANALYSE", "REFUSER_LA_RESPONSABILITE",
                "Relève des achats", Map.of());
        assertThat(risque.getStatut()).isEqualTo(StatutRisque.EN_ANALYSE);
        assertThat(risque.getResponsableId()).isEqualTo("responsable-1");
        verify(journal).action(any(), eq(com.qualiapproche.planification.enumeration.ActionJournal.RENVOI),
                eq("responsable"), any(), eq("Responsabilité refusée — Relève des achats"));

        service.surDecisionDuCircuit(risque.getId(), "EN_COURS", "EN_ANALYSE", "REAFFECTER_LE_RISQUE", "Achats",
                Map.of("responsableId", "responsable-2"));
        assertThat(risque.getResponsableId()).isEqualTo("responsable-2");
        assertThat(risque.getResponsableNom()).isEqualTo("Issa Traoré");
        verify(journal).modifications(any(), anyMap(), anyMap());
        verify(circuit).decrire(eq(risque.getId()),
                org.mockito.ArgumentMatchers.argThat(v -> "responsable-2".equals(v.get("responsableId"))));
    }

    @Test
    @DisplayName("Les courriels connaissent le risque : criticité, délai de revue et personnes ; rien de vide")
    void description_pour_les_courriels() {
        Risque risque = existant(StatutRisque.EN_ANALYSE, "responsable-1", MOI);
        risque.noter(TypeCotation.ACTUELLE, 4, 4, null, 16);
        risque.setOptionTraitement(OptionTraitement.REDUIRE);

        assertThat(DescriptionDuRisque.de(risque, ReglagesRisques.parDefaut()))
                .containsEntry("intitule", "Risque existant").containsEntry("criticiteActuelle", "16 (Critique)")
                .containsEntry("niveauCriticite", "Critique").containsEntry("optionTraitement", "Réduire")
                .containsEntry("moisAvantRevue", "3").containsEntry("responsableId", "responsable-1")
                .containsEntry("declarantId", MOI).doesNotContainKeys("piloteId", "criticiteCible");
    }

    @Test
    @DisplayName("Un risque accepté passe sous surveillance avec une date de revue ; un rejet le termine")
    void issues() {
        Risque accepte = existant(StatutRisque.A_VALIDER, MOI, MOI);
        accepte.setScoreActuel(16);
        service.surDecisionDuCircuit(accepte.getId(), "APPROVED", "A_VALIDER", "ACCEPTER_LE_RISQUE", null, Map.of());
        assertThat(accepte.getStatut()).isEqualTo(StatutRisque.SOUS_SURVEILLANCE);
        // Critique : revue à 3 mois.
        assertThat(accepte.getDateProchaineRevue()).isEqualTo(java.time.LocalDate.now().plusMonths(3));

        Risque rejete = existant(StatutRisque.A_VALIDER, MOI, MOI);
        service.surDecisionDuCircuit(rejete.getId(), "REJECTED", "A_VALIDER", "REJETER_LE_RISQUE", "Doublon de R-2026-001", Map.of());
        assertThat(rejete.getStatut()).isEqualTo(StatutRisque.REJETE);
        assertThat(rejete.getDateProchaineRevue()).isNull();

        assertThat(RisqueService.issue("CLORE_LE_RISQUE", "CLOSED")).isEqualTo(StatutRisque.CLOS);
        assertThat(RisqueService.issue(null, "APPROVED")).isEqualTo(StatutRisque.SOUS_SURVEILLANCE);
    }

    @Test
    @DisplayName("Un état d'étape inconnu laisse la fiche telle quelle")
    void etat_inconnu() {
        Risque risque = existant(StatutRisque.EN_ANALYSE, MOI, MOI);

        service.surDecisionDuCircuit(risque.getId(), "EN_COURS", "ETAPE_MAISON", null, null, Map.of());

        assertThat(risque.getStatut()).isEqualTo(StatutRisque.EN_ANALYSE);
        verify(circuit, never()).designerTitulaire(any(), any());
    }

    @Test
    @DisplayName("La validation du traitement demande l'engagement des actions proposées, une fois")
    void engagement_des_plans() {
        Risque risque = existant(StatutRisque.A_VALIDER, "responsable-1", MOI);

        service.surDecisionDuCircuit(risque.getId(), "EN_COURS", "EN_TRAITEMENT", "VALIDER_LE_TRAITEMENT", null, Map.of());
        service.surDecisionDuCircuit(risque.getId(), "EN_COURS", "EN_TRAITEMENT", "VALIDER_LE_TRAITEMENT", null, Map.of());

        verify(engagement, org.mockito.Mockito.times(1)).duRisque(risque);
    }

    @Test
    @DisplayName("L'entrée en traitement fixe l'échéance selon la criticité courante ; un risque faible n'en a pas")
    void echeance_selon_la_criticite() {
        List<Integer> scores = java.util.Arrays.asList(15, 10, 5, 4, null);
        List<Integer> delais = java.util.Arrays.asList(30, 60, 90, null, null);
        for (int i = 0; i < scores.size(); i++) {
            Risque risque = existant(StatutRisque.A_VALIDER, MOI, MOI);
            risque.setScoreActuel(scores.get(i));

            RisqueDto enTraitement = service.lire(risque.getId());
            service.surDecisionDuCircuit(risque.getId(), "EN_COURS", "EN_TRAITEMENT", "VALIDER_LE_TRAITEMENT", null, Map.of());

            Integer delai = delais.get(i);
            assertThat(risque.getDateEcheanceTraitement()).as("score %s", scores.get(i))
                    .isEqualTo(delai == null ? null : java.time.LocalDate.now().plusDays(delai));
            assertThat(enTraitement.dateEcheanceTraitement()).isNull();
        }
    }

    @Test
    @DisplayName("Une nouvelle cotation ne déplace pas l'échéance du traitement ouvert ; sa sortie l'efface")
    void echeance_figee_puis_effacee() {
        Risque risque = existant(StatutRisque.A_VALIDER, MOI, MOI);
        risque.setScoreActuel(10);
        service.surDecisionDuCircuit(risque.getId(), "EN_COURS", "EN_TRAITEMENT", "VALIDER_LE_TRAITEMENT", null, Map.of());
        java.time.LocalDate echeance = risque.getDateEcheanceTraitement();

        risque.setScoreActuel(20);
        service.surDecisionDuCircuit(risque.getId(), "EN_COURS", "EN_TRAITEMENT", "VALIDER_LE_TRAITEMENT", null, Map.of());
        assertThat(risque.getDateEcheanceTraitement()).isEqualTo(echeance);

        service.surDecisionDuCircuit(risque.getId(), "EN_COURS", "EN_SUIVI", "TRAITEMENT_REALISE", null, Map.of());
        assertThat(risque.getDateEcheanceTraitement()).isNull();
    }

    @Test
    @DisplayName("Le registre signale un traitement en retard, jamais un risque qui a quitté le traitement")
    void retard_dans_le_registre() {
        Risque risque = existant(StatutRisque.EN_TRAITEMENT, MOI, MOI);
        risque.setDateEcheanceTraitement(java.time.LocalDate.now().minusDays(1));
        assertThat(RisqueService.resume(risque, ReglagesRisques.parDefaut()).traitementEnRetard()).isTrue();

        risque.setDateEcheanceTraitement(java.time.LocalDate.now());
        assertThat(RisqueService.resume(risque, ReglagesRisques.parDefaut()).traitementEnRetard()).isFalse();

        risque.setStatut(StatutRisque.EN_SUIVI);
        risque.setDateEcheanceTraitement(java.time.LocalDate.now().minusDays(1));
        assertThat(RisqueService.resume(risque, ReglagesRisques.parDefaut()).traitementEnRetard()).isFalse();
    }

    @Test
    @DisplayName("Les actions toutes soldées ouvrent la fin du traitement ; une action de plus la referme")
    void avancement_des_plans() {
        Risque risque = existant(StatutRisque.EN_TRAITEMENT, "responsable-1", MOI);

        service.surAvancementDesPlans(risque.getId(), 2, 2);
        assertThat(risque.getPlansSoldes()).isEqualTo(2);
        verify(circuit).declarer(risque.getId(), "RISQUE_PLANS_SOLDES", true);

        service.surAvancementDesPlans(risque.getId(), 3, 2);
        assertThat(risque.getPlansTotal()).isEqualTo(3);
        verify(circuit).declarer(risque.getId(), "RISQUE_PLANS_SOLDES", false);
    }

    @Test
    @DisplayName("Le gestionnaire rouvre un risque sous surveillance : revue ouverte, faits redéclarés, motif au journal")
    void reouverture() {
        when(perm.detient(PermissionsRisques.GESTION)).thenReturn(true);
        Risque risque = existant(StatutRisque.SOUS_SURVEILLANCE, "responsable-1", MOI);
        risque.setDateProchaineRevue(java.time.LocalDate.now().plusMonths(2));
        risque.setFaits("RISQUE_FICHE_COMPLETE,RISQUE_OPTION_TRAITER");
        risque.setEvenementRedoute("Arrêt");
        risque.setCategorie("Achats");
        risque.setCategorieId(ACHATS);
        risque.setSource(SourceIdentification.AUDIT);
        risque.setOptionTraitement(OptionTraitement.REDUIRE);

        RisqueDto rouvert = service.rouvrir(risque.getId(), new ReouvertureSaisie("  Incident fournisseur  "));

        assertThat(rouvert.statut().code()).isEqualTo("A_REEVALUER");
        assertThat(risque.getDateProchaineRevue()).isNull();
        assertThat(risque.getReevaluationOuverteLe()).isNotNull();
        verify(circuit).ouvrirLaRevue(risque);
        verify(journal).action(any(), eq(com.qualiapproche.planification.enumeration.ActionJournal.REOUVERTURE),
                eq("statut"), eq(StatutRisque.SOUS_SURVEILLANCE), eq("A_REEVALUER — Incident fournisseur"));
        verify(circuit).annoncerLaRevue(risque.getId(), "Incident fournisseur");
        // La nouvelle instance ne porte aucun fait : ceux de la fiche sont redéclarés.
        verify(circuit).declarer(risque.getId(), "RISQUE_FICHE_COMPLETE", true);
        verify(circuit).declarer(risque.getId(), "RISQUE_OPTION_TRAITER", true);
    }

    @Test
    @DisplayName("Un risque clos se rouvre aussi ; ni rejeté ni en cours de circuit")
    void reouverture_selon_le_statut() {
        when(perm.detient(PermissionsRisques.GESTION)).thenReturn(true);
        Risque clos = existant(StatutRisque.CLOS, "responsable-1", MOI);
        service.rouvrir(clos.getId(), new ReouvertureSaisie("Nouvelle exigence réglementaire"));
        assertThat(clos.getStatut()).isEqualTo(StatutRisque.A_REEVALUER);

        for (StatutRisque statut : List.of(StatutRisque.REJETE, StatutRisque.EN_TRAITEMENT)) {
            Risque autre = existant(statut, "responsable-1", MOI);
            assertThatThrownBy(() -> service.rouvrir(autre.getId(), new ReouvertureSaisie("Motif")))
                    .isInstanceOf(BusinessException.class)
                    .extracting(e -> ((BusinessException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT);
            verify(circuit, never()).ouvrirLaRevue(autre);
        }
    }

    @Test
    @DisplayName("Depuis une alerte, le responsable rouvre un risque sous surveillance sans être gestionnaire")
    void reouverture_sur_alerte() {
        Risque risque = existant(StatutRisque.SOUS_SURVEILLANCE, "responsable-1", MOI);
        risque.setDateProchaineRevue(java.time.LocalDate.now().plusMonths(2));

        boolean rouvert = service.rouvrirSurAlerte(risque.getId(), "Alerte KRI_SEUIL_CRITIQUE — Seuil franchi");

        assertThat(rouvert).isTrue();
        assertThat(risque.getStatut()).isEqualTo(StatutRisque.A_REEVALUER);
        verify(circuit).ouvrirLaRevue(risque);
        verify(journal).action(any(), eq(com.qualiapproche.planification.enumeration.ActionJournal.REOUVERTURE),
                eq("statut"), eq(StatutRisque.SOUS_SURVEILLANCE),
                eq("A_REEVALUER — Alerte KRI_SEUIL_CRITIQUE — Seuil franchi"));
    }

    @Test
    @DisplayName("Depuis une alerte, un risque déjà dans son circuit garde son statut ; clos ou archivé, il est refusé")
    void reouverture_sur_alerte_selon_le_statut() {
        Risque enTraitement = existant(StatutRisque.EN_TRAITEMENT, "responsable-1", MOI);
        assertThat(service.rouvrirSurAlerte(enTraitement.getId(), "Alerte")).isFalse();
        assertThat(enTraitement.getStatut()).isEqualTo(StatutRisque.EN_TRAITEMENT);
        verify(circuit, never()).ouvrirLaRevue(enTraitement);

        Risque clos = existant(StatutRisque.CLOS, "responsable-1", MOI);
        Risque archive = existant(StatutRisque.SOUS_SURVEILLANCE, "responsable-1", MOI);
        archive.setArchive(true);
        for (Risque refuse : List.of(clos, archive)) {
            assertThatThrownBy(() -> service.rouvrirSurAlerte(refuse.getId(), "Alerte"))
                    .isInstanceOf(BusinessException.class)
                    .extracting(e -> ((BusinessException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT);
            verify(circuit, never()).ouvrirLaRevue(refuse);
        }
    }

    @Test
    @DisplayName("La réouverture exige le gestionnaire des risques et un motif")
    void reouverture_refusee() {
        Risque risque = existant(StatutRisque.SOUS_SURVEILLANCE, "responsable-1", MOI);

        assertThatThrownBy(() -> service.rouvrir(risque.getId(), new ReouvertureSaisie("Motif")))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getStatus()).isEqualTo(HttpStatus.FORBIDDEN);

        when(perm.detient(PermissionsRisques.GESTION)).thenReturn(true);
        assertThatThrownBy(() -> service.rouvrir(risque.getId(), new ReouvertureSaisie("   ")))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(circuit, never()).ouvrirLaRevue(any());
        assertThat(risque.getStatut()).isEqualTo(StatutRisque.SOUS_SURVEILLANCE);
    }

    @Test
    @DisplayName("La ronde rouvre un risque dont la revue est échue, et lui seul")
    void revue_echue() {
        java.time.LocalDate aujourdhui = java.time.LocalDate.now();
        Risque echu = existant(StatutRisque.SOUS_SURVEILLANCE, "responsable-1", MOI);
        echu.setDateProchaineRevue(aujourdhui);
        Risque aVenir = existant(StatutRisque.SOUS_SURVEILLANCE, "responsable-1", MOI);
        aVenir.setDateProchaineRevue(aujourdhui.plusDays(1));
        Risque archive = existant(StatutRisque.SOUS_SURVEILLANCE, "responsable-1", MOI);
        archive.setDateProchaineRevue(aujourdhui.minusDays(3));
        archive.setArchive(true);

        assertThat(service.rouvrirSiRevueEchue(echu.getId(), aujourdhui)).isTrue();
        assertThat(echu.getStatut()).isEqualTo(StatutRisque.A_REEVALUER);
        verify(journal).action(any(), eq(com.qualiapproche.planification.enumeration.ActionJournal.REOUVERTURE),
                eq("statut"), eq(StatutRisque.SOUS_SURVEILLANCE),
                eq("A_REEVALUER — " + RisqueService.MOTIF_REVUE_ECHUE + " (" + aujourdhui + ")"));

        assertThat(service.rouvrirSiRevueEchue(aVenir.getId(), aujourdhui)).isFalse();
        assertThat(service.rouvrirSiRevueEchue(archive.getId(), aujourdhui)).isFalse();
        // Rejouée, la ronde ne rouvre pas deux fois.
        assertThat(service.rouvrirSiRevueEchue(echu.getId(), aujourdhui)).isFalse();
        verify(circuit, org.mockito.Mockito.times(1)).ouvrirLaRevue(any());
    }

    @Test
    @DisplayName("Entrer en réévaluation date l'ouverture ; une cotation actuelle ultérieure ouvre la conclusion de la revue")
    void reevaluation_datee() {
        Risque risque = existant(StatutRisque.EN_SUIVI, MOI, MOI);
        risque.setScoreCible(6);

        service.surDecisionDuCircuit(risque.getId(), "EN_COURS", "A_REEVALUER", "DEMANDER_LA_REEVALUATION", null, Map.of());
        assertThat(risque.getReevaluationOuverteLe()).isNotNull();
        verify(circuit, never()).declarer(risque.getId(), "RISQUE_REVUE_MAITRISE", true);

        service.coter(risque.getId(), new CotationSaisie(TypeCotation.ACTUELLE, 2, 2, null));
        assertThat(risque.getActuelleCoteeLe()).isNotNull();
        verify(circuit).declarer(risque.getId(), "RISQUE_REVUE_MAITRISE", true);
    }

    @Test
    @DisplayName("La cotation actuelle ne dépasse la brute qu'avec un commentaire justificatif")
    void coherence_des_cotations() {
        Risque risque = existant(StatutRisque.EN_ANALYSE, MOI, MOI);
        risque.setScoreBrut(9);

        assertThatThrownBy(() -> service.coter(risque.getId(),
                new CotationSaisie(TypeCotation.ACTUELLE, 3, 4, "  ")))
                .isInstanceOf(BusinessException.class).hasMessageContaining("commentaire justificatif");
        verify(cotations, never()).save(any());

        service.coter(risque.getId(), new CotationSaisie(TypeCotation.ACTUELLE, 3, 4, "Nouvelle menace"));
        assertThat(risque.getScoreActuel()).isEqualTo(12);
    }

    @Test
    @DisplayName("Une nouvelle brute sous l'actuelle exige que l'actuelle soit déjà justifiée")
    void brute_devenue_inferieure() {
        Risque risque = existant(StatutRisque.EN_ANALYSE, MOI, MOI);
        risque.setScoreActuel(12);
        when(cotations.findFirstByRisqueIdAndTypeOrderByCreatedAtDesc(risque.getId(), TypeCotation.ACTUELLE))
                .thenReturn(CotationRisque.builder().commentaire(null).build());

        assertThatThrownBy(() -> service.coter(risque.getId(), new CotationSaisie(TypeCotation.BRUTE, 2, 4, null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("commentaire justificatif");
        verify(cotations, never()).save(any());
    }

    @Test
    @DisplayName("L'archivage fige la fiche et le désarchivage restaure son état, avec historique")
    void archivage_et_desarchivage() {
        when(perm.detient(PermissionsRisques.GESTION)).thenReturn(true);
        Risque risque = existant(StatutRisque.CLOS, MOI, MOI);

        assertThat(service.archiver(risque.getId()).archive()).isTrue();
        assertThatThrownBy(() -> service.modifier(risque.getId(), saisie("Intitulé corrigé", PROCESSUS)))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT);
        verify(journal).action(any(), eq(com.qualiapproche.planification.enumeration.ActionJournal.ARCHIVAGE),
                eq("archive"), eq(false), eq(true));

        assertThat(service.desarchiver(risque.getId()).archive()).isFalse();
        verify(journal).action(any(), eq(com.qualiapproche.planification.enumeration.ActionJournal.DESARCHIVAGE),
                eq("archive"), eq(true), eq(false));
    }

    @Test
    @DisplayName("Un risque dont le circuit est actif ne peut pas être archivé")
    void archivage_actif_refuse() {
        when(perm.detient(PermissionsRisques.GESTION)).thenReturn(true);
        Risque risque = existant(StatutRisque.EN_TRAITEMENT, MOI, MOI);

        assertThatThrownBy(() -> service.archiver(risque.getId()))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(risque.isArchive()).isFalse();
    }

    @Test
    @DisplayName("L'historique est borné à la direction et au risque demandé")
    void historique_du_risque() {
        Risque risque = existant(StatutRisque.CLOS, MOI, MOI);
        when(historique.findAllByDirectionIdAndEntiteIdOrderByCreatedAtDesc(DIRECTION, risque.getId()))
                .thenReturn(List.of());

        assertThat(service.historique(risque.getId())).isEmpty();
        verify(historique).findAllByDirectionIdAndEntiteIdOrderByCreatedAtDesc(DIRECTION, risque.getId());
    }
}
