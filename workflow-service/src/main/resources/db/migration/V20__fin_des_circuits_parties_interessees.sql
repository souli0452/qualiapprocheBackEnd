-- Les trois circuits des parties intéressées se terminaient par une décision sans étape suivante qui
-- n'était pas déclarée terminale : le moteur l'ignorait, et une fiche restait « à valider » sans fin.
-- L'initialiseur ne crée que les circuits absents ; ceux déjà en base se réparent donc ici.
--
-- Une telle décision est inerte : la déclarer terminale ne défait aucun réglage de l'administrateur.
UPDATE public.workflow_transition t
SET terminal = true
FROM public.workflow_step s, public.workflow w
WHERE t.from_step_id = s.id
  AND s.workflow_id = w.id
  AND w.resource_type IN ('PI_QUALIFICATION', 'PI_REVUE', 'PI_CONFLIT')
  AND s.code IN ('PI_VALIDATION', 'PI_REVUE_CLOTURE', 'PI_CONFLIT_NOTIF')
  AND t.to_step_id IS NULL
  AND t.terminal = false;
