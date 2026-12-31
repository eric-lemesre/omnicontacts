# Revue de code — recherche de photos en ligne — 2026-12-29

- **Périmètre** : branche `feat/fournisseurs` à `db9c147` : module des services,
  pont, récupération, écrans, tests, ADR-0023. Non relus : documents générés.
- **Relecteur** : lecture indépendante, par un modèle différent de celui du
  code ; chaque constat vérifié ensuite dans le code avant verdict.
- **Verdict global** : approuvé avec réserves (essai sur l'appareil à jouer)

## Constats

| # | Sévérité | Constat | Verdict | Résolution |
| --- | --- | --- | --- | --- |
| 1 | haute | L'image annoncée par un profil était demandée à n'importe quel hôte, réseau local compris | Corrigé | hôte public exigé, autres services refusés, `cdn.bsky.app` seul pour Bluesky |
| 2 | haute | Des sites étrangers à Mastodon recevaient le nom du compte | Corrigé | exclusion des grands services, sous-domaines compris ; serveurs nommés avant la demande |
| 3 | moyenne | Des écritures détournées d'adresses locales passaient le filtre | Corrigé | dernière partie du nom contrôlée, fins privées ajoutées ; résidu décrit à l'ADR-0023 |
| 4 | moyenne | Un service tout juste activé n'était pas coché | Corrigé | seuls les services écartés sont retenus |
| 5 | moyenne | Le nombre de demandes annoncé était trop bas | Corrigé | profil et image comptés, « jusqu'à » |
| 6 | moyenne | Hors réseau, l'échec passait pour une absence | Corrigé | seules les demandes réelles comptent ; motif et nombre d'échecs affichés |
| 7 | moyenne | Un refus 401 ou 403 passait pour une absence | Corrigé | erreur, motif affiché |
| 8 | basse | La revue pouvait écarter des photos jamais montrées | Corrigé | seules les photos affichées sont closes ; liste changée sous verrou |
| 9 | basse | Compteur « à revoir » périmé, ou bloqué si la fiche a disparu | Corrigé | liste observable, orphelines retirées à l'ouverture |
| 10 | basse | Une fiche supprimée comptait comme un échec du service | Corrigé | traitée à part |
| 11 | basse | « Arrêter » semblait sans effet pendant une demande | Corrigé | « Arrêt en cours » ; la demande partie s'achève sans servir |
| 12 | basse | Un échec faisait perdre les photos déjà reçues | Corrigé | chaque adresse est traitée séparément |
| 13 | basse | Un périmètre changé pouvait rester l'ancien | Corrigé | état écrit après l'appel, abandonné avec lui |
| 14 | basse | Une restauration effaçait services activés et photos à revoir | Corrigé | réglages en texte ; recherche arrêtée avant de restaurer |
| 15 | basse | Le motif d'un compte GitHub sans photo était proposé | Corrigé | image à deux couleurs écartée |
| 16 | basse | Des tests ne prouvaient pas ce qu'ils annonçaient | Corrigé | redirection essayée sur un vrai serveur local ; réglage d'origine et échecs testés |

## Points vérifiés hors constats

- Aucune demande hors du bouton « Chercher » ; compter n'émet rien
- Référentiel libre pendant les demandes ; réponses bornées en taille et en durée
- Aucune photo retenue sans revue ; une photo déjà retenue n'est pas remplacée
- Parcours joué sur un émulateur avec un compte officiel public, puis en mode avion
