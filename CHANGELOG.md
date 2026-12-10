# Journal des modifications

Le projet suit le [versionnage sémantique](https://semver.org/lang/fr/).
À chaque version : incrémenter `appVersionCode` **et** `appVersionName` dans `app/build.gradle.kts`.

## [1.0.0] — 2026-12-11
Première version complète.

### Ajouté
- Enregistrement des déplacements : GPS automatique (service de premier plan, pause/reprise, filtrage des points imprécis > 30 m et des sauts aberrants), compteur kilométrique (avec photo), saisie manuelle.
- Aller-retour, trajets favoris réutilisables, duplication, déduction du trajet domicile-travail.
- Fiche déplacement complète : dates/heures, lieux et étapes, client, interlocuteur, motif, catégorie, n° d'affaire / bon de commande / centre de coût, véhicule, statut (Brouillon → Validé → Envoyé → Remboursé), refacturable, notes, pièces jointes.
- Frais annexes avec TVA (HT calculé), moyen de paiement, justificatif photo ou PDF, champs restauration et hébergement, plafonds paramétrables et avertissement « double remboursement » pour le carburant.
- Indemnités kilométriques : plusieurs véhicules, barème fiscal éditable par année/type/CV (pré-rempli, « à vérifier »), duplication d'une année sur l'autre, majoration électrique de 20 %, mode barème annuel exact (régularisation intégrée), taux fixe employeur, frais réels.
- CRUD complet (ajout, modification, duplication, suppression) avec balayage + « Annuler » et corbeille de 30 jours ; autocomplétion ; recherche globale et filtres ; verrouillage des lignes envoyées ; dates de création / modification.
- Rapports PDF A4 (jour, semaine, mois, année, dates libres) avec en-tête, véhicules, tableaux, totaux, sous-totaux, annexe des justificatifs numérotés, attestation et signatures, pagination ; partage et enregistrement dans Téléchargements ; marquage automatique « Envoyé ».
- Exports CSV (`;`, UTF-8 BOM), Excel `.xlsx`, JSON ; sauvegarde/restauration `.zip` (données + photos) via le sélecteur Android ; sauvegarde automatique planifiée ; import CSV/JSON (remplacement ou fusion).
- Interface « cockpit néon » : grille synthwave animée, cartes en verre dépoli inclinables (toucher + gyroscope), compteur kilométrique 3D, jauge néon, graphiques animés (barres 3D, anneau, top clients), thème clair, option « réduire les animations ».
- Tests unitaires : barème (tranches, changement de tranche, majoration électrique), distance GPS, totaux HT/TVA/TTC, périodes.
- Compilation, tests et publication de l'APK par GitHub Actions.

## [0.2.0]
- Version de développement (étapes 2 à 8).

## [0.1.0]
- Squelette du projet et chaîne de compilation GitHub Actions.
