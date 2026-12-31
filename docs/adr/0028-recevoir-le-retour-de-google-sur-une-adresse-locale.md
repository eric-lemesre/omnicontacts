# ADR-0028 — Recevoir le retour de Google sur une adresse locale

**Statut** : Accepté
**Date** : 2026-12-30
**Décideur** : Eric Lemesre — réalisation demandée (D-2027-02-06), conception déléguée
**Portée** : phase (condition de réouverture : Google retire l'adresse locale aux clients de bureau)

## Contexte

L'ADR-0017 fait revenir l'autorisation Google par un schéma d'URI propre à
l'application, et prévoit sa réouverture si Google retire ce moyen. Sa
documentation l'écrit désormais : ces schémas ne sont plus pris en charge sur
Android, car une autre application peut se déclarer sur le même. L'adresse
locale (RFC 8252, § 7.3) y est refusée aux clients « Android », mais demeure pour
ceux du type « Application de bureau ».

## Décision

**Client** : l'utilisateur crée un client « Application de bureau ». La console lui
remet un code secret ; il n'authentifie rien dans une application installée, mais
le serveur peut l'exiger. Il se saisit donc, se garde chiffré comme un mot de
passe de source, et reste hors des sauvegardes.

**Retour** : l'application ouvre sur `127.0.0.1` un port libre, que le système
choisit, et le donne pour adresse de retour. Elle n'y répond qu'à une demande
portant l'état attendu, puis le ferme ; il se ferme aussi au bout de dix minutes.
Une demande étrangère est écartée sans interrompre l'attente. Le défi PKCE, déjà
en place, rend un code intercepté inutilisable.

**Repli** : Android peut suspendre ou arrêter l'application pendant que le
navigateur est ouvert. L'adresse que celui-ci affiche alors se colle dans
l'application, qui la vérifie de même.

Le reste de l'ADR-0017 est inchangé : portée, jetons, carnet, `invalid_grant`.

## Alternatives écartées

### Lien d'application vérifié (App Link)

Il demande un site, un fichier signé par la clé de l'application, et une
vérification qu'Android fait par le réseau : un tiers de plus, pour une
application que chacun peut construire et signer lui-même.

### Bibliothèque d'identité de Google

C'est la voie que Google recommande, mais elle passe par les services Play,
absents de /e/OS.

### Service au premier plan pendant l'attente

Il empêcherait la suspension, au prix d'une notification et d'une permission ; le
retour à l'application, ou l'adresse collée, suffisent.

## Conséquences

- Ce que cela apporte : une connexion qui suit la documentation actuelle ; plus
  d'activité ouverte aux autres applications ; plus d'empreinte de certificat à
  déclarer chez Google.
- Ce que cela coûte : un code secret à recopier une fois ; un client Android déjà
  créé est à refaire.
- Ce que cela ferme : rien.

## Vérification

- Tests JVM, avec de vraies connexions : bon retour, visite étrangère, refus,
  délai, adresse collée.
- Tests unitaires : secret présenté à l'échange et au renouvellement, absent de
  l'adresse ouverte et du `Debug`.
- Procédure sur l'appareil : `mtest~google-sans-services-play~1`.

## Références

- ADR-0010, ADR-0017 ; D-2027-02-06 ; RFC 8252.
- <https://developers.google.com/identity/protocols/oauth2/native-app>
- <https://developers.google.com/identity/protocols/oauth2/resources/loopback-migration>
