# Exigences — domaine relations

**Statut : ACTIVE** — domaine acté le 2026-11-15 (D-2026-11-13) à l'ouverture
du lot 4, rédigé depuis la spécification v0.1 (§ 7). Portage dans les vCard
et dans Android : ADR-0011.

## Fiche « moi »

`req~fiche-moi~1`
**Statut : approuvée**

Le système DOIT permettre de désigner une fiche comme celle du propriétaire
(« moi »), et une seule à la fois.

Critères d'acceptation :

- Étant donné une fiche « moi », quand une autre fiche est désignée « moi »,
  alors la première perd cette qualité.

Covers:

- feat~relations-entre-contacts~1

Needs: impl, utest

## Liens typés entre fiches

`req~liens-types~1`
**Statut : approuvée**

Le système DOIT permettre de lier deux fiches quelconques par un type de
relation, prédéfini (conjoint, enfant, parent, frère/sœur, ami, collègue,
médecin) ou personnalisé par l'utilisateur.

Covers:

- feat~relations-entre-contacts~1

Needs: impl, utest

## Un lien unique, lu des deux côtés

`req~reciproques-automatiques~2`
**Statut : approuvée**

Quand l'utilisateur lie deux fiches, le système DOIT enregistrer un seul
lien et le montrer sur chacune sous le libellé qui vaut de son côté (parent ↔
enfant, conjoint ↔ conjoint), en utilisant pour un type personnalisé
l'inverse défini par l'utilisateur s'il existe.

Rationale:
D-2027-01-05. Deux personnes ont un ou plusieurs liens ; seul le libellé
s'inverse. Deux enregistrements, un par sens, pouvaient se contredire.

Critères d'acceptation :

- Étant donné A liée à B comme « parent », quand B est affichée, alors A y
  figure comme « enfant », et un seul lien est enregistré.
- Étant donné ce lien, quand l'utilisateur le pose à nouveau depuis B
  (« enfant »), alors aucun second lien n'est ajouté.
- Étant donné A et B à la fois conjoints et collègues, quand l'utilisateur
  retire « collègue » depuis l'une des fiches, alors seul « conjoint » reste
  sur les deux.
- Étant donné deux sources qui écrivent le même lien différemment (« Domestic
  Partner », « Domestic_partner »), quand la fiche est affichée, alors il n'y
  figure qu'une fois.

Covers:

- feat~relations-entre-contacts~1

Needs: impl, utest

## Réciproques déduites

`req~reciproques-deduites~1`

**Statut : approuvée**

Quand un lien n'est porté que d'un côté, le système DOIT montrer son inverse
sur l'autre fiche, quel que soit son type, sans l'écrire dans aucune source.

Rationale:
D-2026-12-17. Les carnets n'écrivent souvent le lien que d'un côté : la fiche
« moi » restait sans relation et la section « Proches » vide, alors que des
proches s'y disaient liés.

Critères d'acceptation :

- Étant donné A liée à B comme « parent » par une source, quand B est
  affichée, alors A y figure comme « enfant », et parmi les « Proches » si B
  est la fiche « moi ».
- Étant donné un type sans inverse fixé ni déclaré, quand B est affichée,
  alors l'inverse courant y figure (médecin ↔ patient, responsable ↔
  collaborateur, parrain ↔ filleul), ou à défaut le type suivi de « de »
  (témoin ↔ témoin de).
- Étant donné B déjà liée à A par un type équivalent (conjoint et
  partenaire), quand B est affichée, alors le lien n'y figure qu'une fois.
- Étant donné une réciproque déduite, quand l'utilisateur la retire, alors le
  lien que porte A est retiré.

Covers:

- feat~relations-entre-contacts~1

Needs: impl, utest

## Lien par identifiant maître

`req~lien-par-identifiant-maitre~1`
**Statut : approuvée**

Le système DOIT enregistrer un lien entre fiches par l'identifiant maître de
la fiche liée, jamais par son nom.

Critères d'acceptation :

- Étant donné A lié à B, quand B est renommée, alors le lien de A désigne
  toujours B.

Covers:

- feat~relations-entre-contacts~1

Needs: impl, utest

## Relations sans fiche

`req~relations-sans-fiche~1`
**Statut : approuvée**

Quand une source donne à une fiche une relation par un nom qu'aucune fiche ne
porte seule, le système DOIT afficher cette relation, avec son type et ce
nom, parmi les relations de la fiche.

Rationale:
D-2026-12-06. La relation était conservée pour la source, mais l'utilisateur
ne la voyait pas : il la croyait perdue.

Critères d'acceptation :

- Étant donné une carte « mère : Basile » sans fiche « Basile », quand la
  fiche est affichée, alors « Parent, Basile » y figure sans mener à une
  fiche.
- Étant donné deux fiches « Basile », quand la fiche est affichée, alors la
  relation y figure sans être reliée à l'une d'elles.
- Étant donné une relation qui ne porte qu'un identifiant inconnu, quand la
  fiche est affichée, alors elle n'y figure pas.

Covers:

- feat~relations-entre-contacts~1

Needs: impl, utest, mtest

## Rattachement d'une relation sans fiche

`req~relier-une-relation~1`
**Statut : approuvée**

Quand l'utilisateur touche une relation sans fiche, le système DOIT lui
proposer les fiches au nom ressemblant et une recherche parmi toutes, puis
relier la relation à la fiche qu'il confirme, sans réécrire la relation dans
la source qui la donne.

Rationale:
D-2026-12-07. Un nom inversé ou fautif suffit à perdre le lien ; le
rapprochement d'office pourrait désigner la mauvaise personne.

Critères d'acceptation :

- Étant donné une relation vers « fictive elodie » et une fiche « Élodie
  FICTIFE », quand l'utilisateur touche la relation, alors cette fiche est
  proposée.
- Étant donné une relation reliée, quand la source est synchronisée puis que
  sa carte y change, alors la relation reste reliée et la carte n'est pas
  réécrite pour elle.
- Étant donné un type qui a un inverse, quand la relation est reliée, alors
  la fiche liée porte la réciproque.
- Étant donné une relation reliée à la main, quand le lien est retiré ou la
  fiche liée supprimée, alors la source garde sa relation, de nouveau sans
  fiche.

Covers:

- feat~relations-entre-contacts~1

Needs: impl, utest, mtest

## Catégories de liens

`req~categories-de-liens~1`
**Statut : approuvée**

Quand l'utilisateur choisit un lien, le système DOIT le proposer sous sa
catégorie : famille, amis, santé, travail ou autres ; la santé DOIT détailler
les spécialités courantes.

Rationale:
D-2027-01-12. Une seule liste de tous les liens est trop longue, et
« médecin » ne dit pas lequel. La catégorie se déduit du libellé : rien de plus
n'est enregistré ni envoyé aux carnets.

Critères d'acceptation :

- Étant donné la catégorie « Santé », quand la liste des liens se déroule,
  alors elle propose les spécialités, et l'autre fiche se lit « Patient ».
- Étant donné un lien et son inverse, alors ils ont la même catégorie.
- Étant donné un libellé inconnu, alors il va aux autres liens.

Covers:

- feat~relations-entre-contacts~1

Needs: impl, utest, mtest

## Relations d'une fiche au choix

`req~relations-de-la-fiche-au-choix~1`
**Statut : approuvée**

Le système DOIT ranger les relations d'une fiche par catégorie, et permettre de
choisir, pour chacune, si elle s'ouvre dépliée, repliée ou reste masquée.

Rationale:
D-2027-01-26. Une fiche très liée repousse ses autres informations loin en bas.

Critères d'acceptation :

- Étant donné une catégorie repliée, alors son titre dit combien de relations il
  cache, et la toucher les montre le temps de la visite.
- Étant donné une catégorie masquée, alors la fiche le signale et la gestion des
  relations les montre toujours.

Covers:

- feat~relations-entre-contacts~1

Needs: impl, utest, mtest

## Section « Proches »

`req~section-proches~2`
**Statut : approuvée**

Là où une fiche « moi » a des relations, le système DOIT montrer sous le profil,
en tête de la liste des contacts, une section par catégorie de lien, et
permettre de choisir les catégories montrées.

Rationale:
D-2027-01-12. Famille, amis et médecins mêlés sous « Proches » se cherchent
mal, et chacun n'a pas envie de les voir tous à l'accueil.

Critères d'acceptation :

- Étant donné une nièce et un dentiste liés à la fiche « moi », alors l'une
  figure sous « Famille » et l'autre sous « Santé ».
- Étant donné une catégorie décochée dans « Affichage », alors sa section
  disparaît de l'accueil ; les liens et les fiches restent.
- Étant donné un nouvel utilisateur, alors toutes les catégories sont montrées.

Covers:

- feat~relations-entre-contacts~1

Needs: impl, utest, mtest

## Synchronisation des relations

`req~synchronisation-relations~1`
**Statut : approuvée**

Quand une fiche est écrite vers une source ou vers Android, le système DOIT y
porter ses relations sous la forme que la cible accepte — `RELATED` en vCard
4.0, propriété étendue en vCard 3.0, champ « Relation » d'Android — et les
conserver dans le seul référentiel pour une cible qui n'en accepte aucune.

Covers:

- feat~relations-entre-contacts~1

Needs: impl, utest
