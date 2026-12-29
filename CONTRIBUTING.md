# Contribuer

Les règles complètes sont dans [AGENTS.md](AGENTS.md) (contrat faisant
autorité) et la méthode dans [docs/methode/](docs/methode/README.md). Résumé
opérationnel :

## Mise en place

```bash
just setup   # accueil complet : dépendances, hooks, portes, orientation
```

(ou `sh tools/setup.sh` sans façade). Le script est idempotent ; il enchaîne
`bootstrap` (socle + modules du projet, installation consentie des manquants —
ADR-0014), l'installation des hooks, puis l'**état** des portes : il en
rapporte le bilan et ne fait jamais de leur verdict un échec de l'accueil —
un dépôt dont la spécification précède la réalisation a des portes
légitimement rouges, et ce n'est pas à un arrivant de les porter. La sanction
reste à `just ci`. Détail des cibles : AGENTS.md §3.

Prérequis : git, un shell `sh` POSIX (fourni par Git sous Windows), curl,
Java 17+ (pour OpenFastTrace, téléchargé automatiquement et vérifié par
empreinte). [just](https://just.systems/) est la façade retenue (ADR-0002) ;
elle est optionnelle, les scripts de `tools/` s'appelant aussi directement.

## Flux

1. Branche `type/sujet-court` depuis `main` : un seul sujet, logique ou
   fonctionnel, par branche et par pull request. Un sujet qui s'appuie sur un
   autre non fusionné part de sa branche, et sa pull request la prend pour base.
2. Suivre la boucle de travail d'AGENTS.md §2 : exigence d'abord, tags de
   couverture, tests du niveau déclaré, `just ci` vert.
3. Commits conventionnels en français, l'identifiant d'exigence dans le sujet.
4. Pull request : la checklist du modèle est la Definition of Done.
5. Revue par un second regard ; chaque constat est soldé avant fusion.
6. Version : une pull request qui change le logiciel livré finit par un commit
   `chore: version X.Y.Z`. Une correction seule augmente le correctif ; une
   fonction ajoutée, le mineur ; un retrait ou une rupture, le majeur, ou le
   mineur tant que la version commence par 0. `tools/bump.sh X.Y.Z`, puis le
   même numéro dans les `Cargo.toml`, `Cargo.lock` et
   `android/app/build.gradle.kts`, où `versionCode` augmente de un ; la section
   « Non publié » du journal prend ce numéro. L'étiquette `vX.Y.Z` se pose
   après la fusion.

## Ce qui bloque une contribution

- Une exigence orpheline ou un tag fantôme (`just trace` échoue).
- Un ADR accepté sans section Vérification (`just check` échoue).
- Un message de commit non conventionnel, ou ne respectant pas la politique
  de mention de l'IA du projet — ici, aucune mention d'agent, de co-auteur
  généré ni d'outil d'IA n'est admise (R0, ADR-0011 du gabarit).
- Un contrôle introduit sans démonstration de son cas d'échec (R3).
- Un secret dans une contribution (`just secrets` — bloquant en CI ; les faux
  positifs passent par une entrée justifiée de `.gitleaks.toml`).
