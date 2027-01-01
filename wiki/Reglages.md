# Réglages

[Accueil](Accueil.md) · [Débuter](Debuter.md) · [Corps à corps](Corps-a-corps.md) · [Sorts](Sorts.md) · [Éléments](Elements.md) · [Inversion et barrières](Inversion-et-barrieres.md) · [Territoires](Territoires.md) · [Gardiens](Gardiens.md) · [Réglages](Reglages.md)

## Les touches

Modifiables dans **Options → Contrôles → Zenkai**.

| Touche | Action |
|---|---|
| `R` | Lancer la technique choisie ; maintenir pour charger une attaque |
| Boutons latéraux de la souris | Deux techniques rapides, lancées sans ouvrir la roue |
| `G` (maintenir) | Roue des techniques ; la molette change de sort inné |
| `V` | Charger ses poings (la main vide) |
| Accroupi + clic droit | Garde (les deux mains vides) |
| Accroupi + trois fois la même direction | Roulade |
| `H` (maintenir) | Recharger l'énergie (donne faim) |

Pour choisir une technique rapide : ouvrir la roue, viser la technique et appuyer sur le bouton voulu.

## La visée

Les techniques partent vers la croix au centre de l'écran, même en vue à la troisième personne ou avec un mod de
caméra comme Shoulder Surfing Reloaded : le corps se tourne vers la cible.

## Le fichier de réglages

Le fichier `config/zenkai.properties` est créé au premier lancement :

| Réglage | Effet |
|---|---|
| `casserLesBlocs` | Autorise ou non la destruction du terrain |
| `energieInfinie` | Lancer sans limite, même en survie |
| `energieMax` | Base de la réserve d'énergie : environ celle du niveau général 25 |
| `toutDebloquer` | Tout ouvrir à pleine puissance, même en survie |
| `multiplicateurMaitrise` | Vitesse de progression de la maîtrise |
| `multiplicateurRecuperation` | Vitesse de récupération de l'énergie |
| `multiplicateurDegats` | Puissance de tous les sorts |

## Commandes

Pour les joueurs qui ont droit aux commandes, avec `infini`, `tranchant`, `sang`, `ombres`, `end`, `jugement`, `lumiere`, `digital`, `feu`, `foudre`, `eau`, `vent`, `terre`, `energie`, `clonage` ou `deplacement` comme sort (`apprendre` accepte aussi `inversion`) :

| Commande | Effet |
|---|---|
| `/zenkai apprendre <sort>` | Apprend un sort inné |
| `/zenkai maitrise <1 à 50> [sort]` | Change la maîtrise (sans sort précisé : le dernier utilisé) |
| `/zenkai niveau <0 à 100>` | Change le niveau général (0 = chakras fermés) |
| `/zenkai gardien <sort>` | Fait venir ce gardien devant soi |
| `/zenkai carte <sort>` | Donne la carte de ce gardien |
