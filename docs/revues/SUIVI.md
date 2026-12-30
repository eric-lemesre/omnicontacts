# Constats de revue — suivi consolidé

<!-- GÉNÉRÉ par tools/revues.sh — ne pas éditer à la main (R8). -->

| État | Sévérité | Revue | # | Constat | Verdict |
| --- | --- | --- | --- | --- | --- |
| soldé | haute | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 1 | `decouverte.rs` : l'adresse d'un carnet annoncée par le serveur n'était pas contrôlée ; elle aurait reçu le mot de passe à chaque synchronisation, même sur un autre domaine ou en clair | Corrigé |
| soldé | haute | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 2 | `fusion.rs` : au premier rattachement d'une fiche, un numéro sans type effaçait le type du serveur | Corrigé |
| soldé | haute | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 25 | `decouverte.rs` (relevé après la correction du constat 6) : dans une adresse mal formée (`voleur.example:x.exemple.org`), le contrôle du domaine et le client HTTP pouvaient lire deux hôtes différents | Corrigé |
| soldé | haute | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 3 | `fusion.rs` : un type changé des deux côtés écrasait celui du serveur au tour suivant, sans décision | Corrigé |
| soldé | haute | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 4 | `saisie.rs`, `EcranEdition.kt` : enregistrer une saisie ouverte avant une synchronisation effaçait ce qu'elle avait apporté | Corrigé |
| soldé | haute | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 5 | `EcranEdition.kt` : changer le nom détaillé laissait l'ancien nom affiché | Corrigé |
| soldé | haute | [2026-12-29-a-venir.md](2026-12-29-a-venir.md) | 1 | Une date reçue deux fois d'une source donnait deux lignes de même clé et arrêtait l'écran ; défaut antérieur | Corrigé |
| soldé | haute | [2026-12-29-balayage.md](2026-12-29-balayage.md) | 1 | `Balayage.kt` : actions d'accessibilité posées hors de la ligne touchable, donc absentes du menu de TalkBack | Corrigé |
| soldé | haute | [2026-12-29-champs-partages.md](2026-12-29-champs-partages.md) | 1 | Mariage, fête et dates personnalisées partaient sans être proposés | Corrigé |
| soldé | haute | [2026-12-29-champs-partages.md](2026-12-29-champs-partages.md) | 2 | D'une fiche sans nom, la coordonnée décochée partait comme nom | Corrigé |
| soldé | haute | [2026-12-29-comptes-du-telephone.md](2026-12-29-comptes-du-telephone.md) | 1 | Un compte retiré puis rajouté revient sous des identifiants neufs : tout le carnet était dupliqué | Corrigé |
| soldé | haute | [2026-12-29-corbeille.md](2026-12-29-corbeille.md) | 1 | `corbeille.rs` : une copie laissée sur une source, puis effacée là-bas, faisait supprimer de nouveau la fiche restaurée, et ses autres copies avec elle | Corrigé |
| soldé | haute | [2026-12-29-identifiant.md](2026-12-29-identifiant.md) | 1 | `Sauvegardes.kt` : une sauvegarde de la 0.15 ne portait pas l'identifiant du téléphone ; au passage, les fiches de la SIM auraient perdu leur lien | Corrigé |
| soldé | haute | [2026-12-29-photos-en-ligne.md](2026-12-29-photos-en-ligne.md) | 1 | L'image annoncée par un profil était demandée à n'importe quel hôte, réseau local compris | Corrigé |
| soldé | haute | [2026-12-29-photos-en-ligne.md](2026-12-29-photos-en-ligne.md) | 2 | Des sites étrangers à Mastodon recevaient le nom du compte | Corrigé |
| soldé | haute | [2026-12-29-sauvegarde.md](2026-12-29-sauvegarde.md) | 1 | `Sauvegardes.kt` : une seconde restauration écrasait l'état d'origine, comme une restauration refusée ou une écriture interrompue | Corrigé |
| soldé | haute | [2026-12-29-sauvegarde.md](2026-12-29-sauvegarde.md) | 2 | `Sauvegardes.kt` : l'élagage suivait l'heure inscrite dans les noms ; une horloge reculée retirait la copie à peine écrite, et un second téléphone évinçait les copies du premier | Corrigé |
| soldé | haute | [2026-12-29-sauvegarde.md](2026-12-29-sauvegarde.md) | 3 | Restauration sur un autre téléphone : les rangs de la SIM et les numéros de contacts locaux désignaient d'autres personnes, dont les valeurs entraient dans les fiches restaurées | Corrigé |
| soldé | haute | [2026-12-29-selection-multiple.md](2026-12-29-selection-multiple.md) | 1 | Sa propre fiche, filtrée ou favorite, était choisie par « Tous » | Corrigé |
| soldé | haute | [2026-12-29-signes.md](2026-12-29-signes.md) | 1 | Trois nouvel an chinois faux d'un jour (1954, 2027, 2030) : la table venait d'un calcul, trop peu précis quand la nouvelle lune tombe près de minuit | Corrigé |
| soldé | haute | [2026-12-29-suites-pr-23-a-27.md](2026-12-29-suites-pr-23-a-27.md) | 1 | `Raccourci.kt` : deux raccourcis de fiche portaient la même intention pour Android, et le second ramenait la fiche du premier | Corrigé |
| soldé | moyenne | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 10 | `EcranListe.kt`, `EcranDates.kt` : filtre perdu en ouvrant une fiche | Corrigé |
| soldé | moyenne | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 11 | `EcranRetrait.kt` et dialogues de « Modifier » : choix perdus à la rotation | Corrigé |
| soldé | moyenne | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 12 | `EcranGroupes.kt` : un groupe écrit sans toucher « Ajouter » était perdu à l'enregistrement | Corrigé |
| soldé | moyenne | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 6 | `decouverte.rs` : deux hôtes de `duckdns.org` ou de `co.uk` passaient pour un même domaine ; une adresse `http` saisie partait en clair | Corrigé |
| soldé | moyenne | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 7 | `synchronisation.rs` : un contact affecté à une source y était créé alors qu'un doublon probable attendait une décision | Corrigé |
| soldé | moyenne | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 8 | `reliure.rs` : retirer un lien relié à la main, ou supprimer la fiche liée, effaçait la relation d'origine sur le serveur | Corrigé |
| soldé | moyenne | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 9 | `EcranFiche.kt` : adresses et organisations montrées avec leurs échappements | Corrigé |
| soldé | moyenne | [2026-12-29-a-venir.md](2026-12-29-a-venir.md) | 2 | Écran laissé ouvert la veille : les échéances restaient celles d'hier | Corrigé |
| soldé | moyenne | [2026-12-29-balayage.md](2026-12-29-balayage.md) | 2 | Un geste interrompu par le système ouvrait le composeur | Corrigé |
| soldé | moyenne | [2026-12-29-champs-partages.md](2026-12-29-champs-partages.md) | 3 | Une valeur arrivée pendant le choix partait sans avoir été montrée | Corrigé |
| soldé | moyenne | [2026-12-29-code-qr.md](2026-12-29-code-qr.md) | 1 | Un nom structuré vide mais écrit autrement (`N:;;`) partait encore sans nom | Corrigé |
| soldé | moyenne | [2026-12-29-comptes-du-telephone.md](2026-12-29-comptes-du-telephone.md) | 2 | Une suppression propagée revenait d'un compte en lecture seule | Corrigé |
| soldé | moyenne | [2026-12-29-comptes-du-telephone.md](2026-12-29-comptes-du-telephone.md) | 3 | Corriger la rue jetait une commune connue de la seule répétition | Corrigé |
| soldé | moyenne | [2026-12-29-comptes-du-telephone.md](2026-12-29-comptes-du-telephone.md) | 4 | Une lecture partielle du téléphone passait pour des valeurs effacées | Corrigé |
| soldé | moyenne | [2026-12-29-corbeille.md](2026-12-29-corbeille.md) | 2 | `synchronisation.rs` : une suppression refusée par la source se reprogrammait alors que la fiche venait d'être restaurée | Corrigé |
| soldé | moyenne | [2026-12-29-corbeille.md](2026-12-29-corbeille.md) | 3 | `corbeille.rs` : une fiche restaurée se détachait d'une source en lecture seule qui l'avait toujours, et y revenait en double | Corrigé |
| soldé | moyenne | [2026-12-29-corbeille.md](2026-12-29-corbeille.md) | 4 | `reliure.rs` : une relation rattachée à la main revenait avec sa forme sans fiche à côté d'elle | Corrigé |
| soldé | moyenne | [2026-12-29-corbeille.md](2026-12-29-corbeille.md) | 5 | `relations.rs` : une fusion de doublons ignorait la corbeille, et la relation se perdait au retour | Corrigé |
| soldé | moyenne | [2026-12-29-identifiant.md](2026-12-29-identifiant.md) | 2 | La sauvegarde automatique ne suit pas dans la nouvelle application, sans que rien ne le dise | Corrigé |
| soldé | moyenne | [2026-12-29-identifiant.md](2026-12-29-identifiant.md) | 3 | Le client Google repris de l'ancienne application ne vaut pas pour le nouvel identifiant | Corrigé |
| soldé | moyenne | [2026-12-29-photos-en-ligne.md](2026-12-29-photos-en-ligne.md) | 3 | Des écritures détournées d'adresses locales passaient le filtre | Corrigé |
| soldé | moyenne | [2026-12-29-photos-en-ligne.md](2026-12-29-photos-en-ligne.md) | 4 | Un service tout juste activé n'était pas coché | Corrigé |
| soldé | moyenne | [2026-12-29-photos-en-ligne.md](2026-12-29-photos-en-ligne.md) | 5 | Le nombre de demandes annoncé était trop bas | Corrigé |
| soldé | moyenne | [2026-12-29-photos-en-ligne.md](2026-12-29-photos-en-ligne.md) | 6 | Hors réseau, l'échec passait pour une absence | Corrigé |
| soldé | moyenne | [2026-12-29-photos-en-ligne.md](2026-12-29-photos-en-ligne.md) | 7 | Un refus 401 ou 403 passait pour une absence | Corrigé |
| soldé | moyenne | [2026-12-29-photos.md](2026-12-29-photos.md) | 1 | Écran tourné pendant l'enregistrement : photo gardée, mais ni affichée ni envoyée | Corrigé |
| soldé | moyenne | [2026-12-29-photos.md](2026-12-29-photos.md) | 2 | Une capture très longue pouvait épuiser la mémoire | Corrigé |
| soldé | moyenne | [2026-12-29-photos.md](2026-12-29-photos.md) | 3 | Le dernier contact ouvert s'oubliait avec le processus | Corrigé |
| soldé | moyenne | [2026-12-29-rappels.md](2026-12-29-rappels.md) | 1 | Régler le rappel d'une fiche disparue entre-temps arrêtait l'application | Corrigé |
| soldé | moyenne | [2026-12-29-rappels.md](2026-12-29-rappels.md) | 2 | Une alarme réglée tard le soir et livrée après minuit ne rappelait rien | Corrigé |
| soldé | moyenne | [2026-12-29-rappels.md](2026-12-29-rappels.md) | 3 | Une restauration ne reprogrammait pas les rappels et ne disait rien de l'autorisation | Corrigé |
| soldé | moyenne | [2026-12-29-recontacter.md](2026-12-29-recontacter.md) | 1 | Appeler par un raccourci ou une notification ne notait pas l'échange | Corrigé |
| soldé | moyenne | [2026-12-29-recontacter.md](2026-12-29-recontacter.md) | 2 | Écrire depuis une sélection ne notait rien | Corrigé |
| soldé | moyenne | [2026-12-29-recontacter.md](2026-12-29-recontacter.md) | 3 | Au retour du composeur, la fiche montrait l'ancien échange | Corrigé |
| soldé | moyenne | [2026-12-29-recontacter.md](2026-12-29-recontacter.md) | 4 | On pouvait se voir proposé à soi-même | Corrigé |
| soldé | moyenne | [2026-12-29-sauvegarde.md](2026-12-29-sauvegarde.md) | 4 | Annuler une restauration ne rendait pas les mots de passe des sources | Corrigé |
| soldé | moyenne | [2026-12-29-sauvegarde.md](2026-12-29-sauvegarde.md) | 5 | Une copie tronquée (processus tué, refus du fournisseur) comptait comme une sauvegarde | Corrigé |
| soldé | moyenne | [2026-12-29-sauvegarde.md](2026-12-29-sauvegarde.md) | 6 | `EcranSauvegarde.kt` : une rotation pendant une opération perdait son résultat et permettait d'en lancer une seconde | Corrigé |
| soldé | moyenne | [2026-12-29-sauvegarde.md](2026-12-29-sauvegarde.md) | 7 | Dossier en ligne : la relecture peut venir du cache, avant l'envoi au serveur | Corrigé |
| soldé | moyenne | [2026-12-29-selection-multiple.md](2026-12-29-selection-multiple.md) | 2 | Une fiche masquée par un filtre redevenait choisie à son retrait | Corrigé |
| soldé | moyenne | [2026-12-29-sonnerie.md](2026-12-29-sonnerie.md) | 1 | Quitter la fiche avant l'ouverture du choix pouvait arrêter l'application | Corrigé |
| soldé | moyenne | [2026-12-29-suites-pr-23-a-27.md](2026-12-29-suites-pr-23-a-27.md) | 2 | `relations.rs` : retirer un lien effaçait sur l'autre fiche une réciproque qu'un second lien justifiait | Corrigé |
| soldé | moyenne | [2026-12-29-suites-pr-23-a-27.md](2026-12-29-suites-pr-23-a-27.md) | 3 | `relations.rs` : un lien se montrait deux fois quand deux types ont le même inverse (marraine et parrain pour filleul) | Corrigé |
| soldé | moyenne | [2026-12-29-suites-pr-23-a-27.md](2026-12-29-suites-pr-23-a-27.md) | 4 | `relations_montrees` parcourait toutes les fiches pour chaque fiche publiée | Corrigé |
| soldé | moyenne | [2026-12-29-suites-pr-23-a-27.md](2026-12-29-suites-pr-23-a-27.md) | 5 | `fiche.rs` : deux postes d'un même standard (`;ext=`) étaient pris pour un même numéro, et l'un perdu sur le serveur | Corrigé |
| soldé | moyenne | [2026-12-29-suites-pr-23-a-27.md](2026-12-29-suites-pr-23-a-27.md) | 6 | `EcranMoyensPreferes.kt` : un classement emprunté à l'autre contexte se figeait à l'enregistrement, et une liste vidée revenait | Corrigé |
| soldé | moyenne | [2026-12-29-suites-pr-23-a-27.md](2026-12-29-suites-pr-23-a-27.md) | 7 | `RouesDate.kt` : en paysage, « Indiquer l'année » pouvait sortir du dialogue | Corrigé |
| soldé | moyenne | [2026-12-29-widgets.md](2026-12-29-widgets.md) | 1 | Deux dessins simultanés : l'ancien pouvait s'afficher après le nouveau | Corrigé |
| soldé | moyenne | [2026-12-29-widgets.md](2026-12-29-widgets.md) | 2 | Un Android récent peut accepter ces widgets sur l'écran verrouillé, noms visibles | Corrigé |
| soldé | moyenne | [2026-12-29-widgets.md](2026-12-29-widgets.md) | 3 | Un changement d'heure ou de fuseau laissait « aujourd'hui » faux | Corrigé |
| soldé | basse | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 13 | `transposer` perdait le libellé personnalisé d'une valeur | Corrigé |
| soldé | basse | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 14 | `transposer` régénère les propriétés interprétées sans leurs autres paramètres | Rejeté |
| soldé | basse | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 15 | `ffi/src/lib.rs` : un enregistrement refusé laissait la modification en mémoire, écrite avec la suivante | Corrigé |
| soldé | basse | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 16 | `EcranRelations.kt` : choix de la fiche signalé par le gras seul, homonymes indistincts | Corrigé |
| soldé | basse | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 17 | `EcranFiche.kt` : refus du cœur non pris (supprimer, désigner la fiche « moi ») | Corrigé |
| soldé | basse | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 18 | `EcranEdition.kt` : une rotation pendant l'enregistrement pouvait mener à un doublon | Corrigé |
| soldé | basse | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 19 | `CarteSim.kt` : une SIM illisible sur deux passait pour une lecture complète | Corrigé |
| soldé | basse | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 20 | « Origine des valeurs » montrait les numéros sans espaces | Corrigé |
| soldé | basse | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 21 | Tests : `saisieInitiale` jamais éprouvée avec une fiche du cœur | Corrigé |
| soldé | basse | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 22 | Tests : `Numeros.lisible` et la lecture des portraits non éprouvées sur la JVM | Rejeté |
| soldé | basse | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 23 | Exigences : « Là où » employé pour un état ou un événement ; étiquettes de `req~relations-sans-fiche~1` posées sur la traduction des codes | Corrigé |
| soldé | basse | [2026-12-28-application-fonctionnelle.md](2026-12-28-application-fonctionnelle.md) | 24 | `req~edition-par-blocs~1` réunit plusieurs obligations | Rejeté |
| soldé | basse | [2026-12-29-a-venir.md](2026-12-29-a-venir.md) | 3 | Le titre taisait un filtre par canal | Corrigé |
| soldé | basse | [2026-12-29-a-venir.md](2026-12-29-a-venir.md) | 4 | Le tri par âge mêlait les années de mariage aux âges | Corrigé |
| soldé | basse | [2026-12-29-a-venir.md](2026-12-29-a-venir.md) | 5 | Une rotation effaçait les cases cochées du filtre | Corrigé |
| soldé | basse | [2026-12-29-a-venir.md](2026-12-29-a-venir.md) | 6 | Changer de tri laissait la liste au milieu | Corrigé |
| soldé | basse | [2026-12-29-balayage.md](2026-12-29-balayage.md) | 3 | Déplacement perdu lors d'un geste vif | Corrigé |
| soldé | basse | [2026-12-29-champs-partages.md](2026-12-29-champs-partages.md) | 4 | Deux champs au même libellé se cochaient ensemble | Corrigé |
| soldé | basse | [2026-12-29-code-qr.md](2026-12-29-code-qr.md) | 2 | Les coins arrondis pouvaient rogner la marge claire d'un code dense | Corrigé |
| soldé | basse | [2026-12-29-code-qr.md](2026-12-29-code-qr.md) | 3 | Le test ne voyait que la première ligne du code | Corrigé |
| soldé | basse | [2026-12-29-comptes-du-telephone.md](2026-12-29-comptes-du-telephone.md) | 10 | Deux homonymes que seule distingue une relation sans fiche sont réunis | Rejeté |
| soldé | basse | [2026-12-29-comptes-du-telephone.md](2026-12-29-comptes-du-telephone.md) | 11 | « Lille France » passait pour une commune | Corrigé |
| soldé | basse | [2026-12-29-comptes-du-telephone.md](2026-12-29-comptes-du-telephone.md) | 12 | Compte retiré ou inchangé : critères sans test | Corrigé |
| soldé | basse | [2026-12-29-comptes-du-telephone.md](2026-12-29-comptes-du-telephone.md) | 5 | Deux sources pouvaient naître pour un même compte | Corrigé |
| soldé | basse | [2026-12-29-comptes-du-telephone.md](2026-12-29-comptes-du-telephone.md) | 6 | Un type de compte sans nom de service arrêtait l'application | Corrigé |
| soldé | basse | [2026-12-29-comptes-du-telephone.md](2026-12-29-comptes-du-telephone.md) | 7 | Un compte inchangé était relu après chaque redémarrage ; un groupe renommé n'était pas suivi | Corrigé |
| soldé | basse | [2026-12-29-comptes-du-telephone.md](2026-12-29-comptes-du-telephone.md) | 8 | Au premier import, une relation vers un contact du même lot restait sans fiche | Corrigé |
| soldé | basse | [2026-12-29-comptes-du-telephone.md](2026-12-29-comptes-du-telephone.md) | 9 | La carte partagée gardait la répétition d'une adresse | Corrigé |
| soldé | basse | [2026-12-29-corbeille.md](2026-12-29-corbeille.md) | 6 | `synchronisation.rs` : l'échec d'une écriture n'était pas annulé sur une fiche supprimée entre-temps | Corrigé |
| soldé | basse | [2026-12-29-corbeille.md](2026-12-29-corbeille.md) | 7 | `groupes.rs` : un groupe renommé ou supprimé réapparaissait avec une fiche restaurée | Corrigé |
| soldé | basse | [2026-12-29-corbeille.md](2026-12-29-corbeille.md) | 8 | `lib.rs` du pont : les fiches échues ne s'effaçaient qu'à l'ouverture de la corbeille, et restaient dans les sauvegardes | Corrigé |
| soldé | basse | [2026-12-29-croisement-des-signes.md](2026-12-29-croisement-des-signes.md) | 1 | Aucun test ne vérifiait que seule une naissance reçoit une formule | Corrigé |
| soldé | basse | [2026-12-29-croisement-des-signes.md](2026-12-29-croisement-des-signes.md) | 2 | Le test des 144 paires acceptait un texte vide ou mal découpé | Corrigé |
| soldé | basse | [2026-12-29-croisement-des-signes.md](2026-12-29-croisement-des-signes.md) | 3 | La procédure manuelle oubliait les dates autres qu'une naissance | Corrigé |
| soldé | basse | [2026-12-29-favoris.md](2026-12-29-favoris.md) | 1 | `lib.rs`, `favoris` : tri par points de code, « Zoé » avant « Élise » | Corrigé |
| soldé | basse | [2026-12-29-identifiant.md](2026-12-29-identifiant.md) | 4 | `docs/verification-manuelle/android.md` attendait encore un compte « unicontacts » | Corrigé |
| soldé | basse | [2026-12-29-photos-en-ligne.md](2026-12-29-photos-en-ligne.md) | 10 | Une fiche supprimée comptait comme un échec du service | Corrigé |
| soldé | basse | [2026-12-29-photos-en-ligne.md](2026-12-29-photos-en-ligne.md) | 11 | « Arrêter » semblait sans effet pendant une demande | Corrigé |
| soldé | basse | [2026-12-29-photos-en-ligne.md](2026-12-29-photos-en-ligne.md) | 12 | Un échec faisait perdre les photos déjà reçues | Corrigé |
| soldé | basse | [2026-12-29-photos-en-ligne.md](2026-12-29-photos-en-ligne.md) | 13 | Un périmètre changé pouvait rester l'ancien | Corrigé |
| soldé | basse | [2026-12-29-photos-en-ligne.md](2026-12-29-photos-en-ligne.md) | 14 | Une restauration effaçait services activés et photos à revoir | Corrigé |
| soldé | basse | [2026-12-29-photos-en-ligne.md](2026-12-29-photos-en-ligne.md) | 15 | Le motif d'un compte GitHub sans photo était proposé | Corrigé |
| soldé | basse | [2026-12-29-photos-en-ligne.md](2026-12-29-photos-en-ligne.md) | 16 | Des tests ne prouvaient pas ce qu'ils annonçaient | Corrigé |
| soldé | basse | [2026-12-29-photos-en-ligne.md](2026-12-29-photos-en-ligne.md) | 8 | La revue pouvait écarter des photos jamais montrées | Corrigé |
| soldé | basse | [2026-12-29-photos-en-ligne.md](2026-12-29-photos-en-ligne.md) | 9 | Compteur « à revoir » périmé, ou bloqué si la fiche a disparu | Corrigé |
| soldé | basse | [2026-12-29-photos.md](2026-12-29-photos.md) | 4 | Revenir à une photo déjà écrite ne la réécrivait pas, même changée par la source | Corrigé |
| soldé | basse | [2026-12-29-photos.md](2026-12-29-photos.md) | 5 | Écran tourné pendant la copie d'une image partagée : image perdue | Corrigé |
| soldé | basse | [2026-12-29-photos.md](2026-12-29-photos.md) | 6 | La carte de chaque source, photo comprise, se réécrit à chaque enregistrement | Rejeté |
| soldé | basse | [2026-12-29-rappels.md](2026-12-29-rappels.md) | 4 | Fiche supprimée pendant le rappel : aucune notification | Corrigé |
| soldé | basse | [2026-12-29-rappels.md](2026-12-29-rappels.md) | 5 | Notification laissée jusqu'au lendemain, « aujourd'hui » devenu faux | Corrigé |
| soldé | basse | [2026-12-29-recontacter.md](2026-12-29-recontacter.md) | 5 | Un report plus court que l'attente ne faisait rien | Corrigé |
| soldé | basse | [2026-12-29-recontacter.md](2026-12-29-recontacter.md) | 6 | Après minuit, « Aujourd'hui » notait la veille | Corrigé |
| soldé | basse | [2026-12-29-recontacter.md](2026-12-29-recontacter.md) | 7 | À la réunion de deux fiches, un vieux report survivait à un échange plus récent | Corrigé |
| soldé | basse | [2026-12-29-sauvegarde.md](2026-12-29-sauvegarde.md) | 8 | Une sauvegarde pendant une restauration pouvait réunir la nouvelle base et les anciens réglages | Corrigé |
| soldé | basse | [2026-12-29-sauvegarde.md](2026-12-29-sauvegarde.md) | 9 | Un fichier choisi démesuré, ou une mémoire insuffisante, arrêtait l'application | Corrigé |
| soldé | basse | [2026-12-29-selection-multiple.md](2026-12-29-selection-multiple.md) | 3 | Des milliers de destinataires pouvaient arrêter l'application | Corrigé |
| soldé | basse | [2026-12-29-selection-multiple.md](2026-12-29-selection-multiple.md) | 4 | La ligne « Mon profil » restait annoncée comme active | Corrigé |
| soldé | basse | [2026-12-29-selection-multiple.md](2026-12-29-selection-multiple.md) | 5 | Boutons muets sans rien de choisi | Corrigé |
| soldé | basse | [2026-12-29-selection-multiple.md](2026-12-29-selection-multiple.md) | 6 | La rotation fermait l'avertissement | Corrigé |
| soldé | basse | [2026-12-29-signes.md](2026-12-29-signes.md) | 2 | Une année absurde, reçue d'un import, pouvait déborder | Corrigé |
| soldé | basse | [2026-12-29-sonnerie.md](2026-12-29-sonnerie.md) | 2 | Une réponse sans sonnerie aurait valu silence | Corrigé |
| soldé | basse | [2026-12-29-sonnerie.md](2026-12-29-sonnerie.md) | 3 | La sonnerie touche toutes les fiches qu'Android réunit | Corrigé |
| soldé | basse | [2026-12-29-sonnerie.md](2026-12-29-sonnerie.md) | 4 | Pertes possibles non écrites | Corrigé |
| soldé | basse | [2026-12-29-sonnerie.md](2026-12-29-sonnerie.md) | 5 | Critère de la procédure ambigu | Corrigé |
| soldé | basse | [2026-12-29-suites-pr-23-a-27.md](2026-12-29-suites-pr-23-a-27.md) | 10 | `Raccourci.kt` : les raccourcis d'une même personne portaient le même nom | Corrigé |
| soldé | basse | [2026-12-29-suites-pr-23-a-27.md](2026-12-29-suites-pr-23-a-27.md) | 11 | `Partage.kt` : la carte partagée restait en cache, et un homonyme la remplaçait sous la même adresse | Corrigé |
| soldé | basse | [2026-12-29-suites-pr-23-a-27.md](2026-12-29-suites-pr-23-a-27.md) | 12 | `EcranMoyensPreferes.kt` : abandon sans confirmation | Corrigé |
| soldé | basse | [2026-12-29-suites-pr-23-a-27.md](2026-12-29-suites-pr-23-a-27.md) | 8 | `fiche.rs` : le type d'une écriture en double était perdu | Corrigé |
| soldé | basse | [2026-12-29-suites-pr-23-a-27.md](2026-12-29-suites-pr-23-a-27.md) | 9 | `Raccourci.kt` : un raccourci survivait à la suppression ou à la réunion de sa fiche | Corrigé |
| soldé | basse | [2026-12-29-widgets.md](2026-12-29-widgets.md) | 4 | « Demain » pouvait durer bien après minuit | Corrigé |
| soldé | basse | [2026-12-29-widgets.md](2026-12-29-widgets.md) | 5 | Réduit à une ligne, le widget des dates ne montrait que son titre | Corrigé |
| soldé | basse | [2026-12-29-widgets.md](2026-12-29-widgets.md) | 6 | Favoris dans un ordre arbitraire | Corrigé |
