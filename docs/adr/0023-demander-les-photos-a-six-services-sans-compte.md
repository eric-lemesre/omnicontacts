# ADR-0023 — Demander les photos à six services sans compte

**Statut** : Accepté
**Date** : 2026-12-29
**Décideur** : Eric Lemesre — seul (porteur), D-2026-12-30 au registre
**Portée** : durable

## Contexte

Des services publient la photo de leurs membres. Les interroger révèle qu'on
cherche une personne : par l'empreinte de son adresse électronique ou par le nom
de son compte. Les accès ont été vérifiés le 2026-12-29 par des demandes
anonymes, sur des comptes officiels et une adresse fictive.

## Décision

Un module à part, `unicontacts-fournisseurs`, interroge **six services qui
répondent sans compte ni clé** :

| Service | Ce qui part | Absence de photo |
| --- | --- | --- |
| Gravatar | empreinte SHA-256 de l'adresse | 404 |
| Libravatar | empreinte SHA-256 de l'adresse | renvoi vers un relais de Gravatar |
| Mastodon | nom du compte, à l'instance du profil | 404, ou image « missing » |
| Bluesky | nom du compte | 400 |
| GitHub | nom du compte (60 demandes par heure) | 404 |
| GitLab | nom du compte | aucune, ou renvoi vers Gravatar |

Le nom de compte vient des sites de la fiche, jamais d'une déduction à partir du
nom de la personne. **Aucune redirection n'est suivie** : un renvoi vaut absence,
sans quoi un service non choisi serait interrogé. Seul HTTPS est admis, et une
adresse locale ou munie d'un port est ignorée.

Les photos trouvées sont réduites au carré de l'ADR-0021 et rejoignent les
candidates ; aucune n'est retenue sans revue.

## Alternatives écartées

### Telegram et Matrix

Leurs photos demandent d'être connecté, donc un compte à confier à
l'application.

### Fédération de Libravatar

Un domaine peut tenir son propre serveur, trouvé par le DNS : une demande de
plus, et vers un hôte que l'utilisateur n'a pas choisi.

### Recherche par le nom de la personne

Trop d'homonymes, et une collecte que D-2026-11-14 écarte.

## Conséquences

- Ce que cela apporte : aucun compte, aucune clé dans l'application.
- Ce que cela coûte : ces accès peuvent changer ; un service qui refuse est
  abandonné pour la récupération en cours, et le motif est affiché. Une instance
  Mastodon peut refuser les demandes anonymes. Les conditions d'utilisation de
  Gravatar n'ont pas été retrouvées à l'adresse consultée : à relire avant une
  publication.
- Ce que cela ferme : rien.

## Vérification

- Tests du module, sur un service simulé : adresses demandées, renvois,
  adresses locales, limite atteinte.
- Tests de l'application : aucun service activé d'origine, revue.
- Procédure sur l'appareil : `mtest~photos-en-ligne~1`.

## Références

- ADR-0007, ADR-0021 ; D-2026-11-14 ; ToDo-0007
