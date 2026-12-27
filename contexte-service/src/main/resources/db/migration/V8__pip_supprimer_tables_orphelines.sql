-- =============================================================================
-- V8 : Suppression des tables Interaction et EvaluationSatisfaction (C12)
-- Ces tables n'ont jamais eu de service, de contrôleur ni de données.
-- Les entités Java correspondantes sont supprimées en même temps.
-- =============================================================================

DROP TABLE IF EXISTS pip_evaluation_satisfaction;
DROP TABLE IF EXISTS pip_interaction;
