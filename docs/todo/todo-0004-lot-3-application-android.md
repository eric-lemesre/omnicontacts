# ToDo-0004 — Lot 3 : application Android

**Statut : 🚧 en cours**

Compte système, écriture dans `ContactsContract`, écrans de liste, d'édition
et de résolution, en Kotlin / Compose relié au cœur par UniFFI (spécification
v0.1, § 3.2 et 13 ; ADR-0006). C'est ce lot qui rend le référentiel visible
au reste du téléphone.

## Reste à faire

- Exécuter une première fois les procédures de
  `docs/verification-manuelle/android.md` sur le Fairphone, consigner le
  journal des exécutions et porter les verdicts d'audit.
- Fait le 2026-11-14 : crate `ffi` (UniFFI) ; projet Gradle et porte
  « android » (lint aux avertissements bloquants, tests JVM, APK) en voie
  complète et en CI ; compte système et adaptateur de synchronisation ;
  écriture des fiches dans les contacts Android ; écrans (liste et
  compteur, fiche, sources, décisions et vue comparée) ; mots de passe au
  Keystore (ADR-0010).
- Fait le 2026-12-27 : réglages des sources (direction, autorité générale et
  par champ, suppressions, conflits) dans l'écran des sources ; premier
  essai dans un émulateur Android 16 contre Radicale : deux carnets au
  contact partagé, modification renvoyée au serveur, divergence soumise à
  décision. Cet essai ne vaut pas la vérification sur le Fairphone.
- Limites assumées : icône et nom provisoires (OQ-007) ; le carnet
  d'une source ne se change pas, il faut la retirer puis ajouter l'autre ;
  Google n'est pas offert à l'arrivée des contacts d'une source retirée,
  faute d'essai (D-2026-12-02).

## Vérifications manuelles à élever

- `req~compte-systeme-dedie~1` (à élever : vérification sur l'appareil faute de tests instrumentés en CI, ADR-0009)
- `req~ecriture-sous-compte-unique~1` (à élever : vérification sur l'appareil faute de tests instrumentés en CI, ADR-0009)
- `req~synchronisation-directe~1` (à élever : vérification sur l'appareil faute de tests instrumentés en CI, ADR-0009)
- `req~boite-de-decisions~1` (à élever : vérification sur l'appareil faute de tests instrumentés en CI, ADR-0009)
- `req~vue-comparee~1` (à élever : vérification sur l'appareil faute de tests instrumentés en CI, ADR-0009)
- `req~decouverte-du-carnet~1` (à élever : vérification sur l'appareil faute de tests instrumentés en CI, ADR-0009)
- `req~ajout-en-lecture-seule~1` (à élever : vérification sur l'appareil faute de tests instrumentés en CI, ADR-0009)
- `req~retrait-d-une-source~1` (à élever : vérification sur l'appareil faute de tests instrumentés en CI, ADR-0009)
- `req~type-d-une-valeur-propage~1`
- `req~type-personnalise~1`
- `req~edition-par-blocs~1` (à élever : vérification sur l'appareil faute de tests instrumentés en CI, ADR-0009)
- `req~portrait-du-telephone~1` (à élever : vérification sur l'appareil faute de tests instrumentés en CI, ADR-0009)
- `req~numeros-lisibles~1` (à élever : vérification sur l'appareil faute de tests instrumentés en CI, ADR-0009)
- `req~presentation-des-contacts~1` (à élever : vérification sur l'appareil faute de tests instrumentés en CI, ADR-0009)
- `req~consultation-avant-edition~1` (à élever : vérification sur l'appareil faute de tests instrumentés en CI, ADR-0009)

## Renvois

- Exigences (approuvées, D-2026-11-12) : `req~compte-systeme-dedie~1`,
  `req~ecriture-sous-compte-unique~1`, `req~synchronisation-directe~1`,
  `req~boite-de-decisions~1`, `req~vue-comparee~1`
- Décisions : ADR-0004, ADR-0006, ADR-0009, ADR-0010
