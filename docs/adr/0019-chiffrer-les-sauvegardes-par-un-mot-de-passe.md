# ADR-0019 — Chiffrer les sauvegardes par un mot de passe, dans un dossier choisi

**Statut** : Accepté
**Date** : 2026-12-29
**Décideur** : Eric Lemesre — seul (porteur), D-2026-12-21 au registre
**Portée** : durable

## Contexte

Les fiches locales, les relations, les groupes, les préférences et la
provenance n'existent que sur le téléphone. La sauvegarde d'Android est
désactivée (ADR-0010). Il faut une copie qui survive à la perte du
téléphone, se rouvre sur un autre appareil ou sous un autre identifiant
d'application, et reste illisible pour qui trouve le fichier.

## Décision

Une sauvegarde est **un seul fichier** : une copie cohérente de la base du
cœur (`VACUUM INTO`) et les réglages de l'application, réunis dans une
archive, puis chiffrés et scellés en **AES-256-GCM** par une clé tirée du
mot de passe de l'utilisateur (**PBKDF2-HMAC-SHA256**, 600 000 tours, sel
aléatoire). L'en-tête, authentifié, porte la version du format, les tours,
le sel et le vecteur.

Le fichier s'écrit dans un **dossier choisi** par le sélecteur du système,
sans autorisation de stockage ; il est relu et comparé avant que les plus
anciens de ceux que la même installation a écrits soient retirés. Le mot de passe n'est pas gardé : la clé dérivée
l'est, chiffrée par le Keystore, pour les sauvegardes planifiées
(`JobScheduler`).

Les **secrets de connexion des sources n'y entrent pas** (ADR-0010). À la
restauration, un secret présent sur l'appareil n'est gardé que pour une
source dont l'adresse et le compte sont inchangés.

La restauration contrôle la copie entière avant d'écrire, remplace le
référentiel en une transaction, et garde chaque état précédent dans l'espace
privé de l'application pour pouvoir revenir en arrière. L'archive porte
l'identifiant de son installation : restaurée ailleurs, elle oublie les copies
de la SIM et du stockage local, dont les identifiants ne valent que sur
l'appareil d'origine.

## Alternatives écartées

### Un vCard

Lisible partout, mais il perd la provenance, les liens avec les sources, les
décisions, les canaux et les réglages : ce serait un export, pas une
sauvegarde.

### La sauvegarde d'Android

Sans effort, mais elle dépend d'un service en ligne, ne se relit pas, et ne
passe pas d'un identifiant d'application à un autre.

### Argon2

Plus coûteux à attaquer que PBKDF2, mais il demande une bibliothèque de plus ;
la plateforme fournit PBKDF2. Le format porte sa version : il pourra changer.

## Conséquences

- Ce que cela apporte : un fichier autonome, vérifié à l'écriture, qui se
  restaure sur un autre appareil et sert au changement d'identifiant de
  l'application (D-2026-12-19).
- Ce que cela coûte : un mot de passe oublié rend les sauvegardes
  illisibles ; les mots de passe des sources sont à ressaisir ailleurs.
- Ce que cela ferme : aucune sauvegarde non chiffrée hors de l'application.

## Vérification

- Tests du cœur : copie fidèle, fichier étranger, absent ou tronqué refusé.
- Tests JVM (`SauvegardeTest`) : mot de passe faux, octet altéré, en-tête
  forgé, absence de secret dans l'archive, secret jamais transmis à une autre
  adresse.
- Procédure sur l'appareil : `mtest~sauvegarde-et-restauration-sur-l-appareil~1`.

## Références

- ADR-0003, ADR-0010 ; ToDo-0008 ; D-2026-12-20.
- <https://developer.android.com/training/data-storage/shared/documents-files>
