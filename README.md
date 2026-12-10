# KM Pro Tracker

Application Android (Kotlin, Jetpack Compose) pour **enregistrer vos déplacements professionnels**, calculer les **indemnités kilométriques** (barème fiscal URSSAF / impots.gouv.fr ou taux employeur), gérer vos **notes de frais** avec justificatifs photo et produire des **rapports PDF** pour la comptabilité.

Toutes les données restent **sur votre téléphone**. Rien n'est envoyé sur Internet, sauf ce que vous exportez vous-même. Seule exception : l'affichage de la carte télécharge les tuiles OpenStreetMap.

---

## 📲 Installer l'application depuis le téléphone

1. Sur votre téléphone, ouvrez la page **Releases** du dépôt :
   **https://github.com/chiquardmickael-rgb/km-pro-tracker/releases/latest**
2. Dans « Assets », touchez **`KmProTracker-vX.Y.Z.apk`** pour le télécharger.
3. Ouvrez le fichier téléchargé (notification ou application « Fichiers » > Téléchargements).
4. La première fois, Android affiche « Pour votre sécurité, l'installation d'applications inconnues est bloquée » :
   touchez **Paramètres**, activez **Autoriser depuis cette source** pour votre navigateur (Chrome) ou votre gestionnaire de fichiers, puis revenez en arrière.
5. Touchez **Installer**. Si Play Protect affiche un avertissement, choisissez **Installer quand même** : l'application n'est pas publiée sur le Play Store, c'est normal.
6. Ouvrez **KM Pro**.

> Chemin selon les marques : *Paramètres > Applications > Accès spécial > Installer des applis inconnues* (Samsung : *Paramètres > Applications > ⋮ > Accès spéciaux*).

## 🔄 Mettre à jour sans perdre ses données

- Téléchargez le nouvel APK depuis la page Releases et installez-le **par-dessus** l'ancien : **ne désinstallez pas** l'application, sinon les données sont effacées.
- La base de données est migrée automatiquement : chaque changement de structure passe par une migration Room versionnée, jamais par une remise à zéro.
- Par précaution, faites avant chaque mise à jour une **sauvegarde complète** : *Plus > Sauvegarde et exports > Sauvegarder (.zip)*, idéalement vers Google Drive.
- Si Android refuse la mise à jour avec « Application non installée / conflit de signature », l'APK a été signé avec une autre clé : voir « Signature » plus bas.

## ✨ Fonctionnalités

| Domaine | Détail |
|---|---|
| Déplacements | GPS automatique (écran éteint, pause/reprise), compteur kilométrique (+ photo), saisie manuelle ; aller-retour ; favoris ; duplication ; déduction domicile-travail |
| Fiche | Date, heures, date de retour, départ/arrivée/étapes, client, interlocuteur, motif, catégorie, projet/n° d'affaire, bon de commande, centre de coût, véhicule, statut, refacturable, notes, pièces jointes |
| Frais | Péage, parking, repas (couverts, invités), hôtel (nuitées, petit-déjeuner, taxe de séjour), carburant (alerte double remboursement), transports… TTC / TVA / HT, moyen de paiement, justificatif photo ou PDF, plafonds |
| Indemnités | Multi-véhicules, barème éditable `d × a + b` par année / type / CV, majoration électrique 20 %, barème annuel exact, taux fixe employeur, frais réels, détail du calcul |
| Données | Ajouter / modifier / dupliquer / supprimer partout, balayage + « Annuler », corbeille 30 jours, recherche, filtres, verrouillage des lignes envoyées, historique (création / modification) |
| Rapports | PDF A4 sobre : jour, semaine, mois, année, entre deux dates ; totaux, sous-totaux, justificatifs en annexe, attestation, signatures, « page X/Y » ; partage et Téléchargements |
| Sauvegarde | `.zip` complet (données + photos), JSON, CSV `;` UTF-8 BOM, Excel `.xlsx`, import CSV / JSON (remplacer ou fusionner), sauvegarde automatique planifiée |
| Design | Cockpit néon, grille synthwave animée, verre dépoli, cartes 3D inclinables (toucher + gyroscope), compteur kilométrique 3D, graphiques animés, thème clair, « réduire les animations » |

### Captures d'écran

Placez vos captures dans `docs/` (par exemple `docs/tableau-de-bord.png`) puis référencez-les ici :

```markdown
![Tableau de bord](docs/tableau-de-bord.png)
```

## 📐 Modifier le barème kilométrique

1. *Plus > Barèmes kilométriques*. Choisissez l'année en haut.
2. Touchez une tranche, par exemple « Voitures — 5 CV », pour modifier les coefficients :
   - **Tranche 1** (≤ 5 000 km, ou ≤ 3 000 km pour les deux-roues) : `d × a`
   - **Tranche 2** : `d × a + b`
   - **Tranche 3** : `d × a`
   - `d` est le **cumul annuel** de kilomètres du véhicule.
3. Nouvelle année : utilisez **Dupliquer vers N+1**, puis corrigez les valeurs dès la publication du nouveau barème officiel. Au 1er janvier, l'application duplique aussi automatiquement le dernier barème connu.
4. **Barème officiel** remet les valeurs pré-remplies dans l'application.
5. Les tranches marquées « à vérifier » doivent être contrôlées sur impots.gouv.fr ou urssaf.fr. Une fois vérifiées, choisissez *⋮ > Marquer comme vérifié*.

Modes de calcul (*Paramètres > Indemnités kilométriques*) :
- **Barème fiscal annuel exact** : chaque trajet vaut `f(cumul après) − f(cumul avant)`. La somme de l'année correspond donc exactement au barème, et le changement de tranche est régularisé automatiquement.
- **Taux fixe employeur** : `km × taux`.
- **Frais réels** : pas d'indemnité kilométrique ; vous saisissez les frais (carburant, péages…).

## 🛠 Compilation (GitHub Actions)

Le workflow `.github/workflows/build.yml` :
- se déclenche à chaque push, sur les tags `v*` et manuellement (*Actions > Build APK > Run workflow*) ;
- installe le JDK 17, lance les **tests unitaires**, puis compile `assembleRelease` ;
- signe l'APK, le publie en **artefact** et dans la **Release** `vX.Y.Z` sous le nom `KmProTracker-vX.Y.Z.apk`.

### Signature (important pour les mises à jour)

Android n'accepte une mise à jour que si elle est signée avec **la même clé**. Le workflow utilise les secrets suivants s'ils existent :

| Secret | Contenu |
|---|---|
| `KEYSTORE_BASE64` | le fichier keystore (`.jks`) encodé en base64 |
| `KEYSTORE_PASSWORD` | mot de passe du keystore |
| `KEY_ALIAS` | alias de la clé |
| `KEY_PASSWORD` | mot de passe de la clé |

Sans ces secrets, le build **réussit quand même** avec une clé temporaire, mais chaque version aura alors une clé différente et il faudra désinstaller l'application, donc **sauvegarder d'abord**, avant d'installer la suivante.

**Créer les secrets depuis le téléphone** (navigateur, version « ordinateur » du site GitHub) : *dépôt > Settings > Secrets and variables > Actions > New repository secret*, une fois pour chacun des 4 noms ci-dessus.

Pour obtenir un keystore sans ordinateur, vous pouvez par exemple utiliser l'application Android **Termux** :
```sh
pkg install openjdk-17
keytool -genkeypair -keystore kmpro.jks -alias kmpro -keyalg RSA -keysize 4096 -validity 20000 -dname "CN=KM Pro, C=FR"
base64 -w0 kmpro.jks > kmpro.b64   # copier le contenu de ce fichier dans KEYSTORE_BASE64
```
**Conservez précieusement `kmpro.jks` et ses mots de passe** : sans eux, plus aucune mise à jour n'est possible.

### Publier une nouvelle version
1. Incrémentez `appVersionCode` et `appVersionName` dans `app/build.gradle.kts`.
2. Complétez `CHANGELOG.md`.
3. Poussez sur GitHub : la Release `vX.Y.Z` est créée automatiquement avec l'APK.

## 🧱 Architecture

- Kotlin, Jetpack Compose, Material 3 (thème personnalisé), une seule activité, Navigation Compose, MVVM.
- Room (migrations versionnées, schémas exportés dans `app/schemas/`), DataStore, WorkManager.
- FusedLocationProvider dans un service de premier plan, osmdroid (OpenStreetMap, sans clé), `PdfDocument` natif.
- Injection de dépendances manuelle (`AppContainer`) pour une compilation CI simple et fiable.
- `domain/` : logique métier pure et testée (barème, distance GPS, TVA, totaux, périodes).

## 🔐 Confidentialité
Aucune donnée n'est collectée ni transmise. Les permissions sont demandées au moment où elles servent :
- localisation : uniquement pendant un trajet GPS ;
- notifications : notification d'enregistrement ;
- caméra : photo d'un justificatif.

Si une permission est refusée, l'application bascule sur la saisie manuelle.
