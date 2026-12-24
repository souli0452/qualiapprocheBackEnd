# Migrations externes à valider — Module PIP

> Ce fichier recense les évolutions nécessaires **hors** du périmètre créé dans `contexte-service/src/main/java/com/qualiapproche/contexte/pip/`.
> Aucun fichier existant n'a été modifié. Les points ci-dessous doivent être validés et intégrés manuellement.

---

## 1. Dépendances manquantes dans `contexte-service/pom.xml`

Les artefacts suivants sont utilisés par le module PIP mais absents du `pom.xml` actuel :

| Artefact | Usage |
|---|---|
| `spring-boot-starter-validation` | `@Valid`, `@NotBlank`, `@Size`, `@Min`, `@Max` sur les records Saisie |
| `springdoc-openapi-starter-webmvc-ui` | Documentation Swagger (optionnel mais recommandé) |

Bloc à ajouter dans `contexte-service/pom.xml` :
```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-validation</artifactId>
</dependency>
```

---

## 2. Permissions Keycloak à déclarer

Les permissions suivantes doivent être créées dans le realm `quali` de Keycloak et attribuées aux rôles appropriés :

| Permission | Description |
|---|---|
| `PI_READ` | Lecture de toutes les parties intéressées et leurs exigences |
| `PI_SUBMIT` | Création et soumission d'une nouvelle partie intéressée |
| `PI_ASSESS` | Évaluation de la pertinence (Mendelow + score critères) |
| `PI_VALIDATE` | Validation/rejet d'une partie intéressée qualifiée ; changement de statut d'exigence |
| `PI_ARBITRATE` | Arbitrage direction sur conflit |
| `PI_MONITOR` | Création et clôture des revues périodiques |
| `PI_CONFIDENTIAL` | Accès aux données confidentielles (interlocuteur, coordonnées masquées) |
| `PI_REPORT` | Accès aux rapports et tableaux de bord PIP |
| `PI_MANAGE` | Gestion complète (archivage, plans de prise en compte, conflits) |
| `PI_CONFIG` | Configuration du module PIP (critères, paramètres) |

---

## 3. Patterns common indisponibles en source

Les classes suivantes existent uniquement dans `common/target` (compilées) mais pas dans `common/src`.
Elles ne peuvent donc pas être réutilisées directement et nécessitent soit :
- une exposition de leur code source, soit
- un portage local dans `contexte-service`

| Classe | Usage attendu |
|---|---|
| `AttributionDeNumero` / `StrategieDeSerie` | Numérotation séquentielle — **remplacé** par `SerieNumero` + `NumerotationPI` locaux |
| `AdressesMessagerie` | Adresses destinataires pour notifications par courriel |
| `BoiteDEnvoi` | Envoi de courriels via outbox |
| `Journal` | Journalisation des actions métier |
| `FaitDuDossier` | Entrée de journal attachée à un dossier |

---

## 4. Outbox/messagerie non disponible dans contexte-service

Le pattern outbox (`BoiteDEnvoi`, canal messagerie) n'est pas encore intégré dans `contexte-service`.
Pour publier les événements `PartieInteresseeModifieeEvent` et `ExigencePIModifieeEvent` vers d'autres services :

**À faire** :
1. Ajouter la table `outbox_message` dans `bd_quali_sira_contexte`
2. Créer un `OutboxService` local ou importer le pattern depuis `common`
3. Brancher les événements dans `PartieInteresseeService` et `ExigencePIService` via `ApplicationEventPublisher`

---

## 5. Tables créées automatiquement (ddl-auto: update)

Les tables suivantes seront créées au démarrage de `contexte-service` grâce à `spring.jpa.hibernate.ddl-auto: update` :

| Table | Entité |
|---|---|
| `pip_partie_interessee` | `PartieInteressee` |
| `pip_exigence` | `ExigencePI` |
| `pip_evaluation_pertinence` | `EvaluationPertinence` |
| `pip_note_critere` | `NoteCritere` |
| `pip_evaluation_satisfaction` | `EvaluationSatisfaction` |
| `pip_revue` | `RevuePI` |
| `pip_interaction` | `Interaction` |
| `pip_campagne_ecoute` | `CampagneEcoute` |
| `pip_plan_prise_en_compte` | `PlanPriseEnCompte` |
| `pip_conflit` | `ConflitPI` |
| `pip_configuration` | `ConfigurationPIP` |
| `pip_critere_pertinence` | `CriterePertinence` |
| `pip_serie_numero` | `SerieNumero` |

---

## 6. Variable de configuration optionnelle

La variable `qualisira.permissions.secret` est utilisée par `PipSecurityConfig` pour valider l'entête `X-User-Permissions`.
Si elle est vide, la validation de signature est désactivée.
À déclarer dans le fichier de configuration de déploiement ou dans Vault.

---

## 7. Initialisation PIP par direction

Après déploiement, chaque direction doit appeler une fois :
```
POST /api/pip/config/initialiser
```
(nécessite la permission `PI_CONFIG`)

Cet appel crée la `ConfigurationPIP` par défaut et initialise les 5 critères de pertinence standard (C1–C5).
