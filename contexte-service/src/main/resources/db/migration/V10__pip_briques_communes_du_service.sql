-- Le module Parties intéressées rejoint les briques du service : une seule table de séries, une
-- seule boîte d'envoi, et le suivi du circuit au moteur seul.

-- 1. Les séries continuent où elles en étaient. La clé porte désormais le préfixe de la référence.
--    Les clés d'avant V7, sans direction, ne servent plus.
INSERT INTO serie_numero (cle_serie, valeur_courante)
SELECT CASE SPLIT_PART(cle, '|', 1)
           WHEN 'REV'  THEN 'REV-PI'
           WHEN 'REL'  THEN 'REL-PI'
           WHEN 'CAMP' THEN 'CAMP-PI'
           WHEN 'ACT'  THEN 'ACT-PI'
           ELSE SPLIT_PART(cle, '|', 1)
       END || '|' || SPLIT_PART(cle, '|', 2) || '|' || SPLIT_PART(cle, '|', 3),
       valeur
FROM pip_serie_numero
WHERE cle LIKE '%|%|%'
ON CONFLICT (cle_serie) DO UPDATE
    SET valeur_courante = GREATEST(EXCLUDED.valeur_courante, serie_numero.valeur_courante);

DROP TABLE pip_serie_numero;

-- 2. Ce qui n'est pas encore parti part par la boîte du service.
INSERT INTO message_sortant (id, destination, type, contenu, statut, tentatives, prochaine_tentative_at,
                             derniere_erreur, cree_le, publie_le)
SELECT id, destination, type, contenu, 'A_PUBLIER', tentatives, prochaine_tentative_at, derniere_erreur, cree_le, NULL
FROM pip_message_sortant
WHERE statut <> 'PUBLIE'
ON CONFLICT (id) DO NOTHING;

DROP TABLE pip_message_sortant;

-- 3. Jamais alimentée : l'instance d'un circuit se lit au moteur.
DROP TABLE pip_instance_circuit;
