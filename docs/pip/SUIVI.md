# Suivi — alignement du module Parties intéressées

Créé le 2026-12-27. Mis à jour à chaque phase.

---

## Avancement

| Réf. (L/C) | Phase | Classe de référence réutilisée (chemin) | Fichiers modifiés | Tests ajoutés | État |
|---|---|---|---|---|---|
| C1 | 1 | `common/.../config/SecurityConfig.java` | `contexte-service/.../config/PipSecurityConfig.java` (supprimé), `contexte-service/pom.xml` | `SecuritePIPTest` (5 tests) | Terminé |
| C2 | 2 | `common/.../messagerie/AdressesMessagerie.rappelsPour()` | `AdressesMessagerie.java`, `WorkflowPIFacade.java` | `CircuitValidationPITest` (4 tests) | Terminé |
| C3 | 2 | `contexte-service/.../messagerie/RappelsDuCircuit.java` | `RappelsDuCircuit.java`, `DecisionsDuCircuitPI.java` (nouveau) | `RappelsDuCircuitTest` (1 test) | Terminé |
| L1 | 2 | `contexte-service/.../service/DecisionsDuCircuit.java` | `PartieInteresseeService.java` (suppr. valider/rejeter), `PartieInteresseeController.java` | `CircuitValidationPITest` (6 tests) | Terminé |
| L6 | 2 | (table de transitions, modèle Enjeux) | `StatutPI.java` (lire()), `PartieInteresseeService.java` (garde EN_ANALYSE) | `CircuitValidationPITest` (1 test) | Terminé |
| L5 | 3 | (ajout champ, migration Flyway) | — (date_echeance déjà en V4) | — | Terminé |
| L4 | 3 | `RelancePIPScheduler` → lire `dateEcheance` | `RelancePIPScheduler.java`, `ExigencePIRepository.java`, `PartieInteresseeRepository.java`, `application.yml` | `RelancePIPSchedulerTest` (4 tests) | Terminé |
| C6 | 3 | `contexte-service/.../messagerie/RelaisDesMessages.java` (modèle) | `RelaisDesMessagesPIP.java` (nouveau) | — | Terminé |
| C7 | 3 | `contexte-service/.../job/RondeDesActions.java` (modèle) | `RelancePIPScheduler.java` (refactorisé) | `RelancePIPSchedulerTest` (4 tests) | Terminé |
| L2 | 4 | `ConfigurationPIPService` | `ConfigurationPIPService.java` (Reglages record), `PartieInteressee.java` (seuils params), `PartieInteresseeService.java` | `Phase4PIPTest` (2 tests) | Terminé |
| L3 | 4 | `ConfigurationPIPService`, `RevuePIService` | `DecisionsDuCircuitPI.java`, `RevuePIService.java` | — | Terminé |
| L7 | 4 | — | — (ConflitPIService déjà OK ; ExigencePIService vérifié) | — | Terminé |
| L8 | 4 | — | `RevuePIService.java` (cloturer: pertinence + ARCHIVER) | — | Terminé |
| L9 | 4 | `CalculPertinence`, `ConfigurationPIPService` | `PartieInteresseeService.java` (validation notes) | — | Terminé |
| L10 | 4 | — | `ExigencePIService.java` (motif requis pour OBSOLETE) | — | Terminé |
| L11 | 4 | — | `PriseEnCompteService.java`, `ActionBrouillonPIService.java`, `LienPIService.java` | — | Terminé |
| L12 | 4 | `CampagneRevueService`, `SyntheseRDPIService` | `RevuePIService.java` (incrementerCampagne) | `Phase4PIPTest` (2 tests) | Terminé |
| L13 | 4 | — | `StatistiquesPI.java`, `PartieInteresseeRepository.java`, `ExigencePIRepository.java` | — | Terminé |
| C5 | 5 | (séries par direction, clé `BASE\|dir\|année`) | `NumerotationPI.java` (UUID param), `SerieNumero.java` (len 80), 7 callers, `V7__pip_numerotation_par_direction.sql` | — | Terminé |
| C4 | 5 | `common/.../messagerie/BoiteDEnvoi.java` | `AdaptateurEvenementsPI.java` (nouveau), `PartieInteresseeService.java`, `ExigencePIService.java`, `AdressesMessagerie.java` (PI_MODIFIES) | — | Terminé |
| C8 | 5 | `contexte-service/.../service/Journal.java` | `PartieInteresseeService.java` (CREATION/MODIFICATION/EVALUATION/ARCHIVAGE), `ExigencePIService.java` (CREATION/DECISION) | — | Terminé |
| C9 | 5 | (Pageable, Specification, COUNT/GROUP BY) | — (corrigé en Phase 3/4 : RelancePIPScheduler + StatistiquesPI) | — | Terminé |
| C10 | Toutes | (tests accompagnent chaque phase) | — | — | Continu |
| C11 | 6 | (URL `/api/v1/pip/...`) | `UrlsPIP.java` (BASE `/api/pip` → `/api/v1/pip`, +STATISTIQUES +CIRCUIT), `StatistiquesPIController.java`, `WorkflowPIController.java`, `SecuritePIPTest.java` | — | Terminé |
| L14 | 7 | `StatistiquesPI`, `ReleveEcouteRepository` | `ReleveEcouteRepository.java` (+countByDirectionId…DateReleve), `StatistiquesPI.java` (releveRepo injecté, stub 0L → vraie requête 30 jours) | — | Terminé |
| C12 | 7 | (décision : suppression — Q1 Option A) | `Interaction.java` (supprimé), `InteractionRepository.java` (supprimé), `EvaluationSatisfaction.java` (supprimé), `EvaluationSatisfactionRepository.java` (supprimé), `V8__pip_supprimer_tables_orphelines.sql` | — | Terminé |

### Reprise du 2026-12-28

Plusieurs points marqués « Terminé » ci-dessus ne l'étaient qu'en partie. Corrigés depuis :

| Réf. | Ce qui manquait | Correction |
|---|---|---|
| — | `update_at` obligatoire dans dix tables : aucune fiche ne pouvait être créée | `V9__pip_date_de_modification_facultative.sql` |
| — | Aucun rôle ne recevait les droits `PI_*` | `RoleInitializer`, `permissions.json` (matrice des Enjeux) |
| L1, L3 | Les trois circuits ne s'achevaient jamais (décision finale non terminale) | `WorkflowDataInitializer`, `V20__fin_des_circuits_parties_interessees.sql` (workflow-service) |
| L1 | Soumettre n'ouvrait pas le circuit ; un refus final valait validation | `PartieInteresseeService`, `WorkflowPIFacade`, `DecisionsDuCircuitPI` |
| L5 | Aucun responsable saisi ; courriels de statut déposés après la transaction, donc perdus | Saisies, `Organisme.personneRetenue`, `PINotificationEventListener` |
| L7 | Arbitrage de la direction jamais contrôlé | `ConflitPIService`, `ExigencePIService` |
| L8 | Score et statut non reportés à la clôture d'une revue | `RevuePIService` |
| L9 | Total des poids non contrôlé | `ConfigurationPIPService` (100 au plus), `PartieInteresseeService` (100 exactement) |
| L10 | Tout statut d'exigence menait à tout autre | `StatutExigence.peutDevenir` |
| L12 | Totaux de la synthèse saisis à la main | `SyntheseRDPIService` |
| L13 | Fiches archivées encore listées, relancées, comptées par leurs exigences | Dépôts, `RelancePIPScheduler`, `StatistiquesPI` |
| L14 | Stratégie et priorité jamais remplies ; deux statuts sans usage | `PartieInteressee.situer`, `StatutPI` |
| C8 | Journal absent de la soumission, du circuit, des revues, des conflits | Services concernés |
| C10 | Pas de test sur les conflits, l'archivage, les revues | `PartieInteresseeServiceTest`, `SuitesDuRegistrePITest`, `CircuitsDesPartiesInteresseesTest` |

Le package `pip` est désormais rangé par couches (les chemins cités plus haut datent d'avant).
Il s'appuie sur les briques du service : `Numerotation`, `BoiteDEnvoi<MessageSortant>`, `CircuitClient`, `Organisme`
(`V10` reprend les séries et les messages en attente, puis supprime les trois tables devenues inutiles).
Les droits suivent la règle des Enjeux (`AccesAuxFiches`, commune aux deux registres) : le brouillon est à son créateur,
l'analyse au responsable, et une fiche confidentielle est introuvable (404), avec tout ce qui s'y rattache, pour qui
n'en est ni le créateur, ni le responsable, ni habilité. `PermissionsPIP` devient `PermissionsPartiesInteressees`.
Ce qui se rattache à une fiche est contrôlé (exigence de la même fiche, enjeu, risque, personnes) et inscrit au journal de
la fiche ; campagnes, synthèses, réglages et critères ont le leur. `enjeuLibelle`, `enjeuCategorie`, `responsablePipNom`
et `responsableNom` (si `responsableId` est donné) ne se lisent plus dans la saisie ; `typeRO` devient obligatoire.
Reste ouvert : l'étape « Analyse » du circuit revient au rôle `PILOTE`, l'évaluation au responsable de la fiche ; le circuit `PI_CONFLIT`
porte sur la fiche et ne clôture pas le conflit ; personne ne consomme encore `PI_MODIFIES`.

---

## Questions ouvertes (à trancher par moi)

| # | Sujet | Options | Recommandation |
|---|---|---|---|
| Q1 | **C12 — `Interaction` et `EvaluationSatisfaction`** : que faire de ces deux entités qui ont une table mais ni service ni URL ? | A) Supprimer les entités + migration de suppression des tables. B) Implémenter service + contrôleur + tests sur le modèle des autres ressources PIP. | **Option A recommandée** : il n'existe aucun code appelant ces entités, aucun cas d'utilisation documenté dans le code ou les DTO existants. Les tables vides peuvent être supprimées par migration Flyway. Si un cas d'usage émerge plus tard, il sera plus propre de le créer complètement que de partir d'un squelette inutilisé. ⚠️ **Migration de suppression à montrer avant d'écrire.** |
| Q2 | **L2 / L3 — Valeurs par défaut** : si `ConfigurationPIP` n'existe pas encore pour une direction (non initialisée), quelles valeurs par défaut pour les seuils et fréquences ? | A) Refuser l'opération tant que la config n'est pas initialisée. B) Utiliser des valeurs par défaut codées : seuils 60/40, fréquences 6/12/24 mois. | **Option B recommandée** : les seuils 60/40 et les fréquences 6/12/24 sont ceux de la spécification ISO 9001. Les utiliser comme défaut évite de bloquer une direction qui n'a pas encore personnalisé sa config. |
| Q3 | **L8 — Décision « Archiver » lors d'une revue** : quand `RevuePIService.cloturer()` trouve `DecisionRevue.ARCHIVER`, comment archiver la fiche ? | A) Archivage automatique immédiat (service interne, même transaction). B) Lancer le circuit d'archivage (passe par une étape de validation). | **Option A recommandée** : la revue est elle-même validée (dans un circuit ou par un responsable habilité). La décision « Archiver » en fin de revue est une décision métier déjà prise. L'archiver immédiatement dans la même transaction est cohérent avec le fonctionnement de `RevuePIService`. Un second circuit serait une sur-ingénierie pour ce cas précis. |
| Q4 | **C5 — Données existantes** : faut-il renuméroter les fiches existantes (compteur maison → `AttributionDeNumero` par direction) ? | A) Ne pas renuméroter : adapter la contrainte d'unicité, créer les séries par direction à partir du max existant par direction. B) Renuméroter : migration qui réattribue toutes les références (risque de rupture des liens front). | **Option A recommandée** : renuméroter en base casse tous les liens URL côté front (bookmarks, e-mails, historique). Mieux vaut initialiser les séries par direction au max existant + 1 (migration idempotente) et laisser les références existantes intactes. ⚠️ **Migration à montrer avant d'écrire.** |
| Q5 | **C2 — Nom unifié du type de circuit** : aligner `WorkflowPIFacade` sur les types réels créés par `WorkflowDataInitializer` (`PI_QUALIFICATION`, `PI_REVUE`, `PI_CONFLIT`) ou adapter `WorkflowDataInitializer` pour créer `PARTIE_INTERESSEE`, `PARTIE_INTERESSEE_REVUE`, `PARTIE_INTERESSEE_CONFLIT` ? | A) Aligner PIP sur les types existants du `WorkflowDataInitializer` (`PI_QUALIFICATION`, etc.) — déjà en base. B) Modifier `WorkflowDataInitializer` pour créer les types avec le nommage PIP (risque : types existants en base non migrés). | **Option A recommandée** : `WorkflowDataInitializer` crée déjà les types `PI_QUALIFICATION`, `PI_REVUE`, `PI_CONFLIT` en base. Les aligner côté `WorkflowPIFacade` est moins risqué que de changer les types côté moteur. Il faudra aussi ajouter ces trois types dans `AdressesMessagerie.rappelsPour()`. |

---

## Fichiers hors module modifiés

*(aucun pour l'instant — sera rempli à partir de la Phase 1)*

| Fichier | Modification | Raison |
|---|---|---|
| — | — | — |

---

## Changements de contrat d'API (pour le front)

*(sera rempli en Phase 6)*

| Ancienne URL / réponse | Nouvelle URL / réponse |
|---|---|
| `GET /api/pip/parties` | `GET /api/v1/pip/parties` |
| `POST /api/pip/parties` | `POST /api/v1/pip/parties` |
| `GET /api/pip/exigences` | `GET /api/v1/pip/exigences` |
| `GET /api/pip/revues` | `GET /api/v1/pip/revues` |
| `GET /api/pip/conflits` | `GET /api/v1/pip/conflits` |
| `GET /api/pip/statistiques/**` | `GET /api/v1/pip/statistiques/**` |
| `GET /api/pip/parties-interessees/**` | `GET /api/v1/pip/parties-interessees/**` |
| *(toutes les URLs `/api/pip/...`)* | *(toutes passent en `/api/v1/pip/...`)* |
| `POST /parties/{id}/archiver` sans corps | corps `{"motif": "…"}` obligatoire |
| `GET /parties` : toutes les fiches | fiches actives ; `?archives=true` pour les archivées |
| `POST /parties/{id}/soumettre` | ouvre aussi le circuit ; `circuit/demarrer` reste possible, sans effet s'il est ouvert |
| Saisies de fiche | `responsableId`, `responsableSurveillanceId` ; en modification, `strategieRelation`, `priorite` (facultatifs) |
| Saisies d'exigence | `responsableExigenceId` (facultatif) ; en modification, `priorite` est un code (`HAUTE`…) et non un nombre |
| `PATCH /exigences/{id}/statut` | 409 sur une suite interdite ; 403 ou 400 si l'arbitrage de la direction manque |
| `POST /conflits/{id}/arbitrer` | l'arbitre est la personne connectée ; `arbitreId` et `arbitreNom` sont ignorés |
| `POST /conflits/{id}/cloturer` | 409 sans l'arbitrage requis, ou si le conflit est déjà clos |
| `POST /syntheses` | totaux calculés ; ceux envoyés sont ignorés |
| `POST /syntheses/{id}/valider?valideurId=` | le valideur est la personne connectée |
| Statuts `EN_TRAITEMENT` et `A_VERIFIER` | supprimés : ils n'étaient jamais posés |

---

## Points vus hors périmètre (non traités)

| Point | Description |
|---|---|
| — | — |
