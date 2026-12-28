package com.qualiapproche.userservice.config;

import com.qualiapproche.common.utils.PermissionsPortee;
import com.qualiapproche.common.utils.PermissionsTableauDeBord;
import com.qualiapproche.userservice.entities.AppRole;
import com.qualiapproche.userservice.repository.AppRoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Ce qu'un démarrage ajoute aux rôles déjà en base, et ce qu'il n'y touche pas.
 *
 * <p>Les listes de permissions ne sont volontairement pas réappliquées à chaque démarrage : un
 * droit accordé depuis l'écran d'administration disparaissait sinon au redémarrage suivant, sans
 * trace ni message. Les seules exceptions sont des ajouts <b>nommés</b>, et ces cas disent
 * lesquels et pourquoi — une permission nouvelle n'atteindrait sans cela aucune installation en
 * service, et l'écran qu'elle protège se refermerait sur tout le monde le jour de la mise à
 * jour.</p>
 */
class RoleInitializerTest {

    private static final String LICENCE = "licence-write";

    private static final String[] TABLEAUX_DE_BORD = {
            PermissionsTableauDeBord.PERSONNEL,
            PermissionsTableauDeBord.STRUCTURE,
            PermissionsTableauDeBord.ORGANISME};

    /** Les portées, qui ont remplacé les listes de noms de rôles écrites dans le code. */
    private static final String[] PORTEE = {
            PermissionsPortee.TOUTES_STRUCTURES,
            PermissionsPortee.DECIDER_PARTOUT,
            PermissionsPortee.HORS_CLASSEMENT};

    /** L'assistant IA, dernier module entré au dictionnaire et rattrapé au démarrage. */
    private static final String[] ASSISTANT_IA = {"assistant-ia-read", "assistant-ia-write"};

    /** La foire aux questions, entrée au dictionnaire avec son droit de publication. */
    private static final String[] FAQ = {"faq-read", "faq-write", "faq-publish"};

    /** Le module d'audit, entré au dictionnaire avec ses cinq droits. */
    private static final String[] AUDIT = {"audit-read", "audit-write", "audit-conduct", "audit-validate", "audit-config"};

    /** Le pilotage des processus (M15), entré au dictionnaire avec ses quatre droits. */
    private static final String[] PILOTAGE = {"pilotage-read", "pilotage-write", "pilotage-validate", "pilotage-config"};

    /** Ce que le pilotage ouvre en plus aux pilotes (audits) et aux copilotes (NC, plans, demandes). */
    /** Le module Risques (annexe A4) : la dotation la plus large, celle du super administrateur. */
    private static final String[] RISQUES = {"risque-read", "risque-submit", "risque-assess", "risque-treat",
            "risque-validate", "risque-accept", "risque-accept-high", "risque-manage", "risque-report", "risque-config",
            "RSK_READ", "RSK_SUBMIT", "RSK_ASSESS", "RSK_TREAT", "RSK_VALIDATE", "RSK_ACCEPT", "RSK_ACCEPT_HIGH", "RSK_MANAGE",
            "RSK_REPORT", "RSK_CONFIG"};

    /** Le module Enjeux, tous rôles confondus. */
    private static final String[] ENJEUX = {"ENJ_READ", "ENJ_SUBMIT", "ENJ_ASSESS", "ENJ_VALIDATE", "ENJ_ARBITRATE",
            "ENJ_MONITOR", "ENJ_MANAGE", "ENJ_CONFIDENTIAL", "ENJ_REPORT", "ENJ_CONFIG"};

    /** Le module Parties intéressées, tous rôles confondus. */
    private static final String[] PARTIES_INTERESSEES = {"PI_READ", "PI_SUBMIT", "PI_ASSESS", "PI_VALIDATE", "PI_ARBITRATE",
            "PI_MONITOR", "PI_MANAGE", "PI_CONFIDENTIAL", "PI_REPORT", "PI_CONFIG"};

    private static final String[] PILOTAGE_VOISINS = {"audit-read", "nc-read", "nc-write", "SUBMIT_NC",
            "plan-action-read", "demande-document-read"};

    /**
     * Ce que tout rôle déjà à jour porte : le rattrapage n'a alors rien à faire.
     *
     * <p>À compléter de chaque nouvel ajout nommé, sans quoi les cas qui vérifient qu'<b>on
     * n'écrit rien</b> voient l'enregistrement d'un autre rattrapage et échouent sur un reproche
     * qui n'est pas le leur.</p>
     */
    private static List<String> aJour() {
        List<String> tout = new ArrayList<>(List.of(TABLEAUX_DE_BORD));
        tout.addAll(List.of(PORTEE));
        tout.addAll(List.of(ASSISTANT_IA));
        tout.addAll(List.of(FAQ));
        tout.addAll(List.of(AUDIT));
        tout.addAll(List.of(PILOTAGE));
        tout.addAll(List.of(PILOTAGE_VOISINS));
        tout.addAll(List.of(RISQUES));
        tout.addAll(List.of(ENJEUX));
        tout.addAll(List.of(PARTIES_INTERESSEES));
        return tout;
    }

    private AppRoleRepository repository;
    private RoleInitializer initialiseur;

    @BeforeEach
    void setUp() {
        repository = mock(AppRoleRepository.class);
        // Tous les rôles standards existent déjà — le cas d'une installation en service. Seul le
        // rattrapage nous intéresse ici, et c'est alors le seul enregistrement possible. Ils sont
        // rendus à jour de leurs tableaux de bord, pour qu'un cas ne réponde que de ce qu'il pose.
        when(repository.findByName(anyString())).thenReturn(Optional.of(AppRole.builder()
                .name("rôle déjà en base")
                .permissions(new ArrayList<>(aJour()))
                .build()));
        initialiseur = new RoleInitializer(repository);
    }

    /** Un SUPER_ADMIN déjà en base, à jour de ses tableaux de bord sauf mention contraire. */
    private AppRole superAdmin(String... permissions) {
        List<String> dotation = aJour();
        dotation.addAll(List.of(permissions));
        return role("SUPER_ADMIN", dotation);
    }

    private AppRole role(String nom, List<String> permissions) {
        AppRole role = AppRole.builder()
                .name(nom)
                .description("Rôle déjà en base")
                .permissions(new ArrayList<>(permissions))
                .build();
        when(repository.findByName(nom)).thenReturn(Optional.of(role));
        return role;
    }

    @Test
    @DisplayName("Un SUPER_ADMIN privé du droit de poser une licence le retrouve au démarrage")
    void permissionManquante_estRendue() {
        // Le cas de toute installation créée avant que cette permission n'existe au dictionnaire :
        // sans elle, plus personne ne peut installer de licence ni démarrer d'essai, et une
        // installation échue reste définitivement en lecture seule.
        superAdmin("nc-read", "structure-write");

        initialiseur.run();

        ArgumentCaptor<AppRole> enregistre = ArgumentCaptor.forClass(AppRole.class);
        verify(repository).save(enregistre.capture());
        assertThat(enregistre.getValue().getPermissions())
                .contains(LICENCE)
                .contains("nc-read", "structure-write");
    }

    @Test
    @DisplayName("Un SUPER_ADMIN d'avant l'assistant IA le reçoit au démarrage")
    void assistantIaManquant_estOuvert() {
        // Le dictionnaire s'enrichit d'un module entier : une installation en service n'y aurait
        // jamais eu accès, le démarrage ne réappliquant pas les dotations.
        AppRole superAdmin = superAdmin(LICENCE);
        superAdmin.getPermissions().removeAll(List.of(ASSISTANT_IA));

        initialiseur.run();

        ArgumentCaptor<AppRole> enregistre = ArgumentCaptor.forClass(AppRole.class);
        verify(repository).save(enregistre.capture());
        assertThat(enregistre.getValue().getPermissions())
                .contains(ASSISTANT_IA)
                .contains(LICENCE);
    }

    @Test
    @DisplayName("Le pilote d'une installation en service reçoit le pilotage, sans le paramétrage")
    void pilotageManquant_estOuvertAuPilote() {
        superAdmin(LICENCE);
        AppRole pilote = role("PILOTE", List.of("nc-read"));
        pilote.getPermissions().addAll(List.of(TABLEAUX_DE_BORD));
        pilote.getPermissions().addAll(List.of(RISQUES));
        pilote.getPermissions().addAll(List.of(ENJEUX));
        pilote.getPermissions().addAll(List.of(PARTIES_INTERESSEES));

        initialiseur.run();

        ArgumentCaptor<AppRole> enregistre = ArgumentCaptor.forClass(AppRole.class);
        verify(repository).save(enregistre.capture());
        assertThat(enregistre.getValue().getPermissions())
                .contains("pilotage-read", "pilotage-write", "pilotage-validate", "audit-read")
                .doesNotContain("pilotage-config")
                .contains("nc-read");
    }

    @Test
    @DisplayName("Le responsable qualité d'une installation en service reçoit le module Risques, sans l'arbitrage ni la gestion")
    void risquesManquants_sontOuvertsAuResponsableQualite() {
        superAdmin(LICENCE);
        List<String> dotation = new ArrayList<>(aJour());
        dotation.removeAll(List.of(RISQUES));
        role("RESPONSABLE_QUALITE", dotation);

        initialiseur.run();

        ArgumentCaptor<AppRole> enregistre = ArgumentCaptor.forClass(AppRole.class);
        verify(repository).save(enregistre.capture());
        assertThat(enregistre.getValue().getPermissions())
                .contains("risque-read", "risque-submit", "risque-assess", "risque-treat", "risque-validate",
                        "risque-accept", "risque-report")
                .contains("RSK_READ", "RSK_SUBMIT", "RSK_ASSESS", "RSK_TREAT", "RSK_VALIDATE", "RSK_ACCEPT", "RSK_REPORT")
                .doesNotContain("risque-accept-high", "risque-manage", "risque-config", "RSK_ACCEPT_HIGH", "RSK_MANAGE", "RSK_CONFIG");
    }

    @Test
    @DisplayName("Le module Parties intéressées s'ouvre à chaque rôle, l'arbitrage restant à la direction")
    void partiesInteressees_suiventLaMatriceDesRoles() {
        List<String> dotation = new ArrayList<>(aJour());
        dotation.removeAll(List.of(PARTIES_INTERESSEES));
        AppRole agent = role("AGENT", dotation);
        AppRole pilote = role("PILOTE", dotation);
        AppRole qualite = role("RESPONSABLE_QUALITE", dotation);
        AppRole direction = role("DIRECTION", dotation);

        initialiseur.run();

        assertThat(agent.getPermissions()).contains("PI_READ", "PI_SUBMIT").doesNotContain("PI_ASSESS", "PI_CONFIDENTIAL");
        assertThat(pilote.getPermissions()).contains("PI_ASSESS", "PI_MONITOR").doesNotContain("PI_VALIDATE", "PI_MANAGE");
        assertThat(qualite.getPermissions()).contains("PI_VALIDATE", "PI_MANAGE", "PI_CONFIG").doesNotContain("PI_ARBITRATE");
        assertThat(direction.getPermissions()).contains("PI_ARBITRATE").doesNotContain("PI_VALIDATE");
    }

    @Test
    @DisplayName("Chacun reçoit du module Enjeux ce que prévoit la matrice, et la confidentialité reste à la qualité et à la direction")
    void enjeux_suiventLaMatriceDesRoles() {
        List<String> dotation = new ArrayList<>(aJour());
        dotation.removeAll(List.of(ENJEUX));
        AppRole agent = role("AGENT", dotation);
        AppRole pilote = role("PILOTE", dotation);
        AppRole qualite = role("RESPONSABLE_QUALITE", dotation);
        AppRole direction = role("DIRECTION", dotation);

        initialiseur.run();

        assertThat(agent.getPermissions()).contains("ENJ_READ", "ENJ_SUBMIT").doesNotContain("ENJ_ASSESS", "ENJ_CONFIDENTIAL");
        assertThat(pilote.getPermissions()).contains("ENJ_ASSESS").doesNotContain("ENJ_VALIDATE", "ENJ_CONFIDENTIAL");
        assertThat(qualite.getPermissions()).contains("ENJ_VALIDATE", "ENJ_MANAGE", "ENJ_CONFIDENTIAL", "ENJ_CONFIG")
                .doesNotContain("ENJ_ARBITRATE");
        assertThat(direction.getPermissions()).contains("ENJ_ARBITRATE", "ENJ_CONFIDENTIAL").doesNotContain("ENJ_VALIDATE");
    }

    @Test
    @DisplayName("Rien n'est réécrit quand la permission est déjà là")
    void permissionPresente_riennEstReecrit() {
        superAdmin("nc-read", LICENCE);

        initialiseur.run();

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Le reste de la dotation n'est pas rétabli : le rôle appartient à l'administrateur")
    void autresPermissions_nesontPasRetablies() {
        // Un administrateur qui a délibérément retiré des droits au rôle les retrouverait sinon
        // au redémarrage, sans le savoir.
        superAdmin(LICENCE);

        initialiseur.run();

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Un rôle existant reçoit la portée de tableau de bord qui est la sienne")
    void tableauxDeBord_ouvertsAuxRolesExistants() {
        // Le cas de toute installation antérieure à ces permissions : les dotations ci-dessus ne
        // valent que pour un rôle créé, si bien que la nouveauté n'atteindrait personne et que
        // l'écran se refermerait sur tout le monde.
        AppRole agent = role("AGENT", List.of("nc-read"));
        AppRole pilote = role("PILOTE", List.of("nc-read"));
        AppRole qualite = role("RESPONSABLE_QUALITE", List.of("nc-read"));

        initialiseur.run();

        // Chacun reçoit exactement sa portée, et pas celle du voisin : l'agent ne gagne pas la vue
        // d'ensemble de l'organisme en passant par ce chemin.
        assertThat(agent.getPermissions())
                .contains("nc-read", PermissionsTableauDeBord.PERSONNEL)
                .doesNotContain(PermissionsTableauDeBord.STRUCTURE,
                        PermissionsTableauDeBord.ORGANISME);
        assertThat(pilote.getPermissions())
                .contains(PermissionsTableauDeBord.PERSONNEL, PermissionsTableauDeBord.STRUCTURE)
                .doesNotContain(PermissionsTableauDeBord.ORGANISME);
        assertThat(qualite.getPermissions()).contains(TABLEAUX_DE_BORD);
    }

    @Test
    @DisplayName("Un rôle existant reçoit la portée qui remplaçait les tests sur son nom")
    void portee_donneeAuxRolesExistants() {
        // Sans ce rattrapage, la bascule des noms de rôles vers les permissions serait une
        // régression silencieuse : le jour de la mise à jour, un responsable qualité déjà en base
        // cesserait de voir les dossiers des autres structures.
        AppRole qualite = role("RESPONSABLE_QUALITE", List.of("nc-read"));
        AppRole admin = role("SUPER_ADMIN", List.of(LICENCE));

        initialiseur.run();

        // Voir n'est pas décider : le responsable qualité ne gagne pas le droit de décider partout
        // en passant par ce chemin, ni celui de passer outre le classement des documents.
        assertThat(qualite.getPermissions())
                .contains("nc-read", PermissionsPortee.TOUTES_STRUCTURES)
                .doesNotContain(PermissionsPortee.DECIDER_PARTOUT,
                        PermissionsPortee.HORS_CLASSEMENT);
        assertThat(admin.getPermissions()).contains(PORTEE);
    }

    @Test
    @DisplayName("Un rôle déjà à jour n'est pas réécrit")
    void tableauxDeBordPresents_rienNestReecrit() {
        superAdmin(LICENCE);
        // L'agent à jour porte aussi ce que le module Risques lui ouvre.
        role("AGENT", List.of(PermissionsTableauDeBord.PERSONNEL,
                "risque-read", "risque-submit", "risque-assess", "risque-treat",
                "RSK_READ", "RSK_SUBMIT", "RSK_ASSESS", "RSK_TREAT", "ENJ_READ", "ENJ_SUBMIT", "PI_READ", "PI_SUBMIT"));

        initialiseur.run();

        // Un démarrage sur une base à jour ne touche aucune ligne.
        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("Les trois permissions figurent au dictionnaire servi à l'écran des rôles")
    void tableauxDeBord_declaresAuDictionnaire() throws Exception {
        // Le nom est écrit à trois endroits — dictionnaire, dotation, protection du point d'entrée.
        // Une divergence entre deux d'entre eux ne se manifeste que par un refus d'accès, sans rien
        // qui l'explique : l'écran d'attribution ne proposerait pas un droit que le serveur exige.
        List<Map<String, String>> dictionnaire;
        try (java.io.InputStream flux =
                     new org.springframework.core.io.ClassPathResource("permissions.json").getInputStream()) {
            dictionnaire = new com.fasterxml.jackson.databind.ObjectMapper()
                    .readValue(flux, new com.fasterxml.jackson.core.type.TypeReference<>() { });
        }

        assertThat(dictionnaire).extracting(entree -> entree.get("value"))
                .contains(TABLEAUX_DE_BORD);
        // Les services les exigent sous ce nom exact : absentes, un module entier répondait 403.
        assertThat(dictionnaire).extracting(entree -> entree.get("value")).contains(RISQUES).contains(ENJEUX)
                .contains(PARTIES_INTERESSEES)
                .doesNotHaveDuplicates();
    }
}
