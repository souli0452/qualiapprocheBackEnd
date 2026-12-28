# ANALYSE — Phase 0 : Module Parties intéressées (PIP)

> Analyse produite le 2026-12-27. Aucun code modifié à ce stade.

---

## 1. Cartographie du module Enjeux (référence)

Le module Enjeux est dans **`contexte-service`**, package `com.qualiapproche.contexte`.

### Sécurité commune

**Classe** : `common/src/main/java/com/qualiapproche/common/config/SecurityConfig.java`

```java
@Bean
@ConditionalOnMissingBean(SecurityFilterChain.class)
public SecurityFilterChain defaultSecurityFilterChain(HttpSecurity http) throws Exception {
    http.csrf(AbstractHttpConfigurer::disable)
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
            .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()
            .anyRequest().authenticated())
        .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(...)))
        .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
}
```

Clé : `@ConditionalOnMissingBean(SecurityFilterChain.class)` — dès qu'un autre `@Bean SecurityFilterChain` existe dans le contexte (c'est le cas avec `PipSecurityConfig`), ce bean commun est **sauté**.

### Circuit de validation

- **Déclaration de famille** : pas d'enum `TypeRessource` ; le type est une simple chaîne `"ENJEU"` / `"ACTION_ENJEU"`. La méthode de routage est `AdressesMessagerie.rappelsPour(typeRessource)`.
  - Fichier : `common/src/main/java/com/qualiapproche/common/messagerie/AdressesMessagerie.java`
  - Extrait :
    ```java
    public static String rappelsPour(String typeRessource) {
        return switch (typeRessource.toUpperCase()) {
            case "ENJEU", "ACTION_ENJEU" -> RAPPELS_CONTEXTE;
            case "DOCUMENT", "DEMANDE_DOCUMENT" -> RAPPELS_SUPPORT;
            // ...
            default -> null;
        };
    }
    ```
- **Réception des décisions** : `contexte-service/.../messagerie/RappelsDuCircuit.java` — écoute `RAPPELS_CONTEXTE`, filtre sur `"ENJEU"` / `"ACTION_ENJEU"`, délègue à `DecisionsDuCircuit.appliquer()`.
- **Application à la fiche** : `contexte-service/.../service/DecisionsDuCircuit.java` — applique `statutApres(enjeu, decision, etat)`, appelle `journal.action()`, `circuit.annoncerLaModification()`.

### Numérotation

**Classe** : `common/src/main/java/com/qualiapproche/common/serie/AttributionDeNumero.java`

Générique (`<E extends AbstractSerieEntity>`). La clé de série est calculée par une `StrategieDeSerie` (peut inclure la direction, l'année…). Verrou en base dans la transaction de création. Le workflow : `series.verrouiller(cle)` → incrémenter → `series.save(serie)` → tout dans la même transaction.

### Publication d'événements (BoiteDEnvoi)

**Classe** : `common/src/main/java/com/qualiapproche/common/messagerie/BoiteDEnvoi.java`

Patron « transactional outbox » : `deposer(destination, type, contenu)` écrit en base dans la même transaction que l'action métier, puis tente l'envoi JMS juste après le commit (`afterCommit()`). En cas d'échec, le relais reprend via `tournee()`.

Chaque service déclare une sous-classe de `RelaisDesMessages` (common), qui porte `@Scheduled` + `@SchedulerLock` et appelle `boite.tournee(lot)`.

Exemple Enjeux :
- `contexte-service/.../messagerie/RelaisDesMessages.java` → wired sur `BoiteDEnvoi<MessageSortant>`
- `common/.../messagerie/RelaisDesMessages.java` : relais toutes les 10 s, purge à 3 h 15, sous ShedLock

### Tâches planifiées (verrou + horaire réglable)

**Classe de référence** : `contexte-service/.../job/RondeDesActions.java`

```java
@Scheduled(cron = "${qualisira.enjeux.actions-cron:0 45 6 * * *}")
@SchedulerLock(name = "enjeux-rappels-des-actions", lockAtMostFor = "PT30M", lockAtLeastFor = "PT10M")
public void ronde() { ... }
```

La config de ShedLock est dans `common/src/main/java/com/qualiapproche/common/config/VerrouDesTachesConfig.java` (`@EnableSchedulerLock`, `LockProvider` sur `JdbcTemplateLockProvider.usingDbTime()`).

### Journal des actions

**Classe** : `contexte-service/.../service/Journal.java` — `journal.action(objet, ActionJournal, champ, avant, apres)` et `journal.modifications(...)`. Utilisé dans `DecisionsDuCircuit`, `EnjeuService`, `ActionEnjeuService`, etc.

### Pagination et filtres en base

Les repositories Enjeux exposent des méthodes typées (`findByDirectionId(dir, Pageable)`, `countByDirectionId`, `countByDirectionIdAndStatut`) ; les endpoints retournent `Page<T>`. Pas de `findAll()` suivi de filtre en mémoire.

### Préfixe des URL et DTO

- Toutes les URL Enjeux : `/api/v1/enjeux`, `/api/v1/analyses-contexte`, `/api/v1/parametrage-enjeux`, etc.
- DTOs : records Java avec méthode statique `de(entite)` ou `deMasque(entite)`.
- Pas de classe Mapper dédiée : conversion inline dans le DTO.

### Organisation des tests

24 classes de test dans `contexte-service/src/test/java/com/qualiapproche/contexte/` :
`RondeDesActionsTest`, `RondeDesRevuesTest`, `RappelsDuCircuitTest`, `AccesAuxEnjeuxTest`,
`DecisionsDuCircuitTest`, `EvaluationServiceTest`, `RevueServiceTest`, etc. — JUnit 5, Mockito, AssertJ.

---

## 2. Inventaire du module PIP

**Service** : `contexte-service`, rangé par couches sous `com.qualiapproche.contexte`

### Contrôleurs

| Contrôleur | URL racine |
|---|---|
| `PartieInteresseeController` | `/api/pip/parties` |
| `WorkflowPIController` | `/api/pip/parties-interessees` ← **doublon !** |
| `ExigencePIController` | `/api/pip/exigences` |
| `RevuePIController` | `/api/pip/revues` |
| `ConfigurationPIPController` | `/api/pip/config` |
| `PlanPriseEnCompteController` | `/api/pip/plans` |
| `ConflitPIController` | `/api/pip/conflits` |
| `CampagneRevueController` | `/api/pip/campagnes` |
| `ReleveEcouteController` | `/api/pip/releves` |
| `PriseEnCompteController` | `/api/pip/prises-en-compte` |
| `ActionBrouillonPIController` | `/api/pip/actions` |
| `LienPIController` | `/api/pip/liens/enjeux` et `/api/pip/liens/risques` |
| `SyntheseRDPIController` | `/api/pip/syntheses` |
| `StatistiquesPIController` | (stats, tableau de bord) |

**Conventions de permission** : `@PreAuthorize("@perm.detient('" + PermissionsPartiesInteressees.XXX + "')")` — même mécanique que les Enjeux, bonne cohérence.

### Services principaux

`PartieInteresseeService`, `ExigencePIService`, `NumerotationPI`, `WorkflowPIFacade`, `RelancePIPScheduler`, `ConfigurationPIPService`, `RevuePIService`, `CalculPertinence`, `NotificationPIService`, `PriseEnCompteService`, `ConflitPIService`, `PlanPriseEnCompteService`, `CampagneRevueService`, `ReleveEcouteService`, `SyntheseRDPIService`, `StatistiquesPI`, `ActionBrouillonPIService`, `LienPIService`, `CritereParDefaut`, `FournisseurPI`

### Entités

`PartieInteressee`, `ExigencePI`, `EvaluationPertinence`, `NoteCritere`, `CriterePertinence`, `ConfigurationPIP`, `RevuePI`, `CampagneEcoute`, `CampagneRevue`, `PriseEnCompte`, `PlanPriseEnCompte`, `ConflitPI`, `ActionBrouillonPI`, `ReleveEcoute`, `SyntheseRDPI`, `LienEnjeu`, `LienRO`, `LienExterne`, `ProcessusRef`, `InstanceCircuitPI`, `SerieNumero`, **`Interaction`** (sans service), **`EvaluationSatisfaction`** (sans service)

### Flyway migrations

| Fichier | Contenu |
|---|---|
| `V1__registre_des_enjeux.sql` | Schéma Enjeux |
| `V2__surveillance_et_revues.sql` | Revues Enjeux |
| `V3__actions_contributives_vues_recapitulatif.sql` | Actions/vues Enjeux |
| `V4__pip_initial_schema.sql` | Schéma PIP initial |
| `V5__pip_lot2_tables.sql` | Tables PIP lot 2 |
| `V6__pip_fix_audit_colonnes.sql` | Correction colonnes audit PIP |

### Configuration et infrastructure

- `PipSecurityConfig` — `contexte-service/.../config/PipSecurityConfig.java` (hors package `pip`)
- `MessageriePIPConfig` — crée `BoiteDEnvoi<MessageSortantPIP>` et `Courriels` ✓
- `PermissionsPartiesInteressees` — 10 constantes de permission ✓
- `UrlsPIP` — constantes URL ✓

### Tests existants

Un seul fichier : `CalculPertinenceTest.java` (8 tests unitaires sur la formule de score).

---

## 3. Vérification des 26 points du rapport

### Incohérences métier (L1 à L14)

| Réf. | Constat du rapport | Verdict | Fichier · ligne |
|---|---|---|---|
| **L1** | Deux validations indépendantes | **CONFIRMÉ** | `PartieInteresseeService.valider()` L.182–201 change le statut directement ; `WorkflowPIFacade.validerEtape()` appelle le circuit indépendamment |
| **L2** | Seuils 60 / 40 en dur | **CONFIRMÉ** | `PartieInteressee.qualifier()` L.178, 182 : `scoreEntier >= 60` et `scoreEntier >= 40` litéraux ; `ConfigurationPIPService` a des seuils configurables mais non lus |
| **L3** | Fréquences de revue non utilisées | **CONFIRMÉ** | `ConfigurationPIPService` expose des fréquences ; `dateProchainerRevue` n'est jamais calculée à la création ni à la validation |
| **L4** | `dateApplication` jamais renseignée | **CONFIRMÉ** | `ExigenceCreationSaisie` expose `dateEcheance` (L.20) ; `ExigencePI` a les deux champs (L.72 `dateApplication`, L.116 `dateEcheance`) ; `RelancePIPScheduler.relancerEcheancesExigences()` lit `e.getDateApplication()` (L.69) ; `StatistiquesPI` fait `findByDirectionIdAndStatutAndDateApplicationLessThanEqual` (L.59) — les deux lisent le mauvais champ |
| **L5** | Responsable absent des saisies | **CONFIRMÉ** | `PICreationSaisie` (record, 10 champs) : aucun `responsableId` ; `ExigenceCreationSaisie` : aucun `responsableExigenceId` ; les entités ont les colonnes (`PartieInteressee.responsableId` L.87, `ExigencePI.responsableExigenceId` L.94) |
| **L6** | Transitions interdites non bloquées | **CONFIRMÉ** | `PartieInteresseeService.rejeter()` L.204–212 : aucun contrôle du statut courant ; `evaluerPertinence()` L.133–179 : vérifie seulement l'existence de critères actifs, pas le statut |
| **L7** | Arbitrage non contrôlé | **À VÉRIFIER** dans `ExigencePIService` et `ConflitPIService` (entité `ExigencePI.arbitrageDirectionRequis` L.118 existe) |
| **L8** | Résultat de revue non reporté sur la fiche | **À VÉRIFIER** dans `RevuePIService.cloturer()` |
| **L9** | Critère non noté silencieusement à zéro | **CONFIRMÉ** | `CalculPertinence.calculer()` L.32–34 : `if (note == null) { continue; }` — aucun avertissement ; pas de validation poids = 100 |
| **L10** | Transitions libres des exigences, obsolescence sans motif | **À VÉRIFIER** dans `ExigencePIService` |
| **L11** | Pas de vérification existence/direction | **À VÉRIFIER** dans `PriseEnCompteService`, `ActionBrouillonPIService`, `LienPIService` (note : `PartieInteresseeService.trouver()` L.222–225 vérifie bien la direction) |
| **L12** | Compteur campagne jamais incrémenté | **À VÉRIFIER** dans `CampagneRevueService` |
| **L13** | Archivage ignoré | **CONFIRMÉ** | `RelancePIPScheduler.relancerRevuesPeriodiques()` L.39, 48 : `piRepo.findAll()` sans filtre `archive = false` ; `StatistiquesPI.calculerTableauBord()` L.41 : `countByDirectionId` sans filtre archive |
| **L14** | Éléments dashboard jamais alimentés | **CONFIRMÉ** | `StatutPI` n'a pas `EN_TRAITEMENT` ni `A_VERIFIER` ; aucun code ne renseigne `strategieRelation`, `priorite` depuis une règle ; `StatistiquesPI` ne calcule pas `nombreRelevesRecents` |

**Double arrondi (fin p.3 du rapport)** : `CalculPertinence.calculer()` retourne `BigDecimal` arrondi à 2 décimales (`score = somme.min(100).setScale(2, HALF_UP)`) ; `PartieInteresseeService.evaluerPertinence()` L.147 stocke dans `EvaluationPertinence.score` via `resultat.score().intValue()` = **troncature** (59.9 → 59) ; `PartieInteressee.qualifier()` L.177 fait `setScale(0, HALF_UP)` = arrondi bancaire (59.9 → 60 → PERTINENTE). Incohérence confirmée.

---

### Incohérences de convention (C1 à C12)

| Réf. | Constat du rapport | Verdict | Fichier · ligne |
|---|---|---|---|
| **C1** | Config de sécurité propre | **CONFIRMÉ + AMPLIFIÉ** (voir §4) | `contexte-service/.../config/PipSecurityConfig.java` — L.31 : `/actuator/**` permit all ; pas de `SessionCreationPolicy.STATELESS` |
| **C2** | Types de circuit non déclarés | **CONFIRMÉ** | `WorkflowPIFacade` L.18–20 : constantes `"PARTIE_INTERESSEE"`, `"PARTIE_INTERESSEE_REVUE"`, `"PARTIE_INTERESSEE_CONFLIT"` ; `WorkflowDataInitializer` crée `"PI_QUALIFICATION"`, `"PI_REVUE"`, `"PI_CONFLIT"` — aucune correspondance ; `rappelsPour()` dans `AdressesMessagerie` : ni `PARTIE_INTERESSEE` ni `PI_QUALIFICATION` n'est déclaré → circuit ne peut ni démarrer correctement ni recevoir de rappels |
| **C3** | Décisions du circuit ignorées | **CONFIRMÉ** | `RappelsDuCircuit.surMessage()` L.49–52 : `if (!surUneAction && !ENJEU.equalsIgnoreCase(rappel.getTypeRessource()))` → les types PIP sont loggués en `warn` et éliminés |
| **C4** | Pas de publication d'événements | **CONFIRMÉ + PRÉCISÉ** | `FournisseurPI` est un service in-process (interface locale, pas de JMS) ; `PartieInteresseeModifieeEvent` et `ExigencePIModifieeEvent` existent dans `integration/` mais ne sont jamais publiés via `BoiteDEnvoi` ; `AdaptateurTransitoire` absent des sources ; `AdressesMessagerie` n'a aucune file PIP |
| **C5** | Compteur maison | **CONFIRMÉ** | `NumerotationPI.formater()` L.56–62 : clé `"PI-{annee}"` sans direction — toutes les directions partagent la même série ; `AttributionDeNumero` dans common accepte une `StrategieDeSerie` qui peut inclure la direction |
| **C6** | Pas de relais | **CONFIRMÉ + PRÉCISÉ** | `MessageriePIPConfig` crée bien `BoiteDEnvoi<MessageSortantPIP>` ✓ et `Courriels` ✓ ; mais `contexte-service/.../messagerie/RelaisDesMessages.java` est wired sur `BoiteDEnvoi<MessageSortant>` (Enjeux), **pas** sur `BoiteDEnvoi<MessageSortantPIP>` → la `tournee()` PIP n'est jamais appelée → tout message dont l'envoi immédiat (post-commit async) échoue est bloqué indéfiniment |
| **C7** | Pas de verrou ni de réglage | **CONFIRMÉ** | `RelancePIPScheduler` L.32 : `@Scheduled(cron = "0 0 7 * * MON-FRI")` hardcodé, pas de propriété configurable ; aucun `@SchedulerLock` |
| **C8** | Pas de journal | **CONFIRMÉ** | Aucune injection de `Journal` dans les services PIP |
| **C9** | Chargement complet en mémoire | **CONFIRMÉ** | `RelancePIPScheduler.relancerRevuesPeriodiques()` L.39, 48 : `piRepo.findAll()` × 2 ; `StatistiquesPI.calculerTableauBord()` L.49 : `PageRequest.of(0, Integer.MAX_VALUE)` pour compter les fiches confidentielles |
| **C10** | Tests insuffisants | **CONFIRMÉ** | 1 fichier de test PIP (`CalculPertinenceTest`, 8 tests) contre 24 pour les Enjeux |
| **C11** | URL et réponses hors convention | **CONFIRMÉ** | Enjeux : `/api/v1/enjeux` ; PIP : `/api/pip/parties` (UrlsPIP) ET `/api/pip/parties-interessees` (WorkflowPIController L.23) — deux racines pour la même ressource ; réponses circuit : entités brutes |
| **C12** | Code sans usage | **CONFIRMÉ** | `Interaction.java` et `EvaluationSatisfaction.java` : entités + repositories, pas de service, pas de contrôleur |

---

## 4. Analyse de PipSecurityConfig (C1)

### Ce que fait la configuration

`PipSecurityConfig` est en `com.qualiapproche.contexte.config` (hors package `pip`) et déclare un `@Bean SecurityFilterChain`. Ce bean **remplace** le bean `SecurityConfig.defaultSecurityFilterChain()` de `common` car ce dernier porte `@ConditionalOnMissingBean(SecurityFilterChain.class)`.

**Effet réel sur tout le service `contexte-service`** (y compris le module Enjeux) :

| Point | SecurityConfig commune | PipSecurityConfig actuelle |
|---|---|---|
| Endpoints actuator publics | `/actuator/health`, `/actuator/health/**` uniquement | `/actuator/**` en entier (env, beans, mappings, info, etc.) |
| Gestion des sessions | `STATELESS` (aucune session) | Absente → Spring crée des sessions HTTP |
| JWT | `KeycloakRoleConverter` (via injection) | `KeycloakRoleConverter` (corrigé dans le dernier commit) ✓ |

### Historique Git

Deux commits concernent ce fichier :

1. `ee95fa0` (2026-12-24) : *création initiale* du module PIP — `PipSecurityConfig` introduite avec un `JwtAuthenticationConverter` inline au lieu de `KeycloakRoleConverter`. Raison : aucune raison explicite dans le message de commit pour ouvrir `/actuator/**` ; c'est simplement la config par défaut copiée sans ajustement.

2. `95c7d77` (2026-12-25) : correction du `JwtAuthenticationConverter` → `KeycloakRoleConverter` injecté. Problème `/actuator/**` non remarqué et non corrigé.

**Conclusion** : il n'y avait pas de raison métier ou opérationnelle d'ouvrir `/actuator/**`. C'est un copier-coller non aligné sur la convention. Les endpoints `env`, `beans`, `mappings` exposent la configuration de l'installation (mots de passe, propriétés sensibles) et ne doivent pas être accessibles sans jeton. La suppression de `PipSecurityConfig` rétablit immédiatement le comportement sûr commun.

---

## 5. MIGRATIONS_EXTERNES_A_VALIDER.md — Corrections nécessaires

Le fichier `contexte-service/src/main/resources/MIGRATIONS_EXTERNES_A_VALIDER.md` contient trois erreurs factuelles :

1. **§3** : « `AttributionDeNumero` / `StrategieDeSerie` existent uniquement dans `common/target` » → **FAUX** : ces classes sont présentes dans `common/src/main/java/com/qualiapproche/common/serie/`. Elles sont utilisables directement.

2. **§3** : idem pour `BoiteDEnvoi` → **FAUX** : `common/src/main/java/com/qualiapproche/common/messagerie/BoiteDEnvoi.java` existe, et est déjà utilisée par `MessageriePIPConfig`.

3. **§5** : « Tables créées automatiquement (ddl-auto: update) » → **FAUX** : le schéma PIP vient des migrations Flyway `V4`, `V5`, `V6`. L'application doit utiliser `validate` (ou `none`) en production, jamais `update`.

Ce fichier sera corrigé ou supprimé en Phase 7.
