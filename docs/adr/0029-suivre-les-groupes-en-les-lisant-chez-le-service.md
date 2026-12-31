# ADR-0029 — Suivre les groupes en les lisant chez le service

**Statut** : Accepté
**Date** : 2026-12-30
**Décideur** : Eric Lemesre — réalisation demandée (D-2027-02-06), conception déléguée
**Portée** : phase (condition de réouverture : les applications de compte inscrivent leurs groupes dans Android)

## Contexte

Les applications de compte du téléphone n'inscrivent pas toujours les groupes
dans Android, et l'interface CardDAV de Google ne les rend pas. La reprise d'un
export (D-2027-01-28) ne vaut que pour le jour où elle est faite.

## Décision

**Lecture seule, chez le service** : l'application relit elle-même, une fois par
jour, les libellés d'un compte Google par son API People, avec la portée
`contacts.readonly`, et les catégories d'un carnet CardDAV. Seuls les groupes en
sont pris ; ni fiche ni valeur n'en viennent, et rien n'y est écrit.

**Accès à part** : cet accès est distinct d'une source de contacts. L'utilisateur
le donne lui-même, le voit et le retire. Ses secrets se gardent chiffrés, hors
des sauvegardes.

**Seul ce qui change là-bas change ici** : l'application retient, par service, les
rangements de la dernière relecture (table `groupes_recus`, schéma 12), et ne
reporte que les différences. Un retrait ou une suppression faits dans
l'application ne sont donc pas défaits.

**Prudence** : un contact que la relecture ne reconnaît pas avec certitude garde
ses groupes ; une lecture incomplète échoue en entier ; un groupe que deux
services donnent ne se quitte qu'une fois retiré des deux.

## Alternatives écartées

### Portée `contacts`, en écriture

Elle permettrait de renvoyer les groupes à Google, mais ouvrirait en écriture un
accès dont la lecture suffit à la demande.

### Une source de contacts de plus

Elle doublerait les fiches que le téléphone donne déjà.

### Aligner l'application sur le service à chaque relecture

Plus simple, et sans mémoire, mais tout rangement fait dans l'application serait
effacé le lendemain.

## Conséquences

- Ce que cela apporte : des groupes à jour sans export.
- Ce que cela coûte : un accès de plus à donner, et l'API People à activer dans la
  console de l'utilisateur ; un jeton à redonner tous les sept jours tant que son
  application Google reste en mode test.
- Ce que cela ferme : rien ; l'écriture des groupes vers le service reste à décider.

## Vérification

- Tests unitaires du cœur : ajout, retrait, retrait local conservé, contact absent,
  groupe supprimé ou renommé, deux services, groupe écarté, réouverture de la base.
- Tests du client sur un serveur local : pages, libellés du système écartés, page
  refusée, jeton absent du `Debug`.
- Procédure sur l'appareil : `mtest~groupes-suivis-sur-l-appareil~1`.

## Références

- ADR-0012, ADR-0017, ADR-0028 ; D-2027-01-28, D-2027-02-06.
- <https://developers.google.com/people/api/rest/v1/contactGroups/list>
- <https://developers.google.com/people/api/rest/v1/people.connections/list>
