# ADR-0018 — Lire la SIM par le fournisseur historique quand le contrat refuse son annuaire

**Statut** : Accepté
**Date** : 2026-11-19
**Décideur** : Eric Lemesre — correction demandée après la vérification sur le Fairphone du 2026-11-19
**Portée** : durable

## Contexte

L'ADR-0016 lit la SIM par `SimPhonebookContract` et écarte le fournisseur
historique `content://icc/adn`. Sur l'appareil de référence (Fairphone 6,
/e/OS, Android 16), le contrat ne déclare pour la SIM que l'annuaire des
numéros autorisés (FDN) et refuse l'annuaire principal : « adn is not
supported for SIM with subscription ID 2 ». La SIM porte pourtant quinze
entrées, que le fournisseur historique rend, comme il les rend à l'import
SIM de l'application Contacts. Faute d'annuaire lisible, la source SIM
de `req~source-sim-lecture-seule~1` restait vide sur l'appareil même que
l'exigence vise.

## Décision

Complète l'ADR-0016 sans le remplacer.

**Abonnements** : ils restent connus par les fichiers élémentaires que
déclare `SimPhonebookContract`, quel que soit leur type : aucune
permission de plus n'est demandée.

**Voie de lecture, par abonnement** : le contrat quand il déclare
l'annuaire ADN de l'abonnement ; sinon le fournisseur historique
`content://icc/adn/subId/<abonnement>`, sous la même permission de lecture
des contacts. Ses colonnes se lisent par leur nom (`_id`, `name`, `number`),
le fournisseur ignorant la projection demandée ; `_id`, rang de
l'enregistrement, désigne l'entrée comme `sim-<abonnement>-<rang>`.

**Refus** : si le fournisseur historique refuse la lecture, l'abonnement
est tenu pour illisible ; sans aucun abonnement lisible, la source est
sautée, comme le veut l'ADR-0016.

**Écriture** : toujours aucune, par aucune des deux voies.

## Alternatives écartées

### Le seul fournisseur historique

Il n'appartient pas à l'interface publique et peut disparaître ; le contrat
reste la voie première partout où il déclare l'ADN.

### Laisser la SIM vide sur les appareils dont le contrat refuse l'ADN

L'appareil de référence en fait partie : l'exigence n'y serait jamais
tenue.

## Conséquences

- Ce que cela apporte : la SIM se lit sur l'appareil de référence, sans
  permission nouvelle.
- Ce que cela coûte : une dépendance à un fournisseur hors interface
  publique, bornée au repli ; s'il disparaît, la SIM redevient illisible,
  sans perte, puisque la source est alors sautée.
- Ce que cela ferme : rien.

## Vérification

- Tests JVM : une SIM dont le contrat déclare l'ADN se lit par le contrat ;
  une SIM dont il ne déclare que d'autres annuaires se lit par le
  fournisseur historique ; sans fichier déclaré, aucune SIM n'est lue.
- Procédure manuelle `mtest~sim-en-lecture-seule-sur-l-appareil~1`
  (`docs/verification-manuelle/android.md`), exécutée sur le Fairphone 6.

## Références

- `req~source-sim-lecture-seule~1` ; ADR-0016 ; ToDo-0006.
