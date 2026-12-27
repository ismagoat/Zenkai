# Zenkai

Mod Fabric pour Minecraft **26.1.2** : 20 sorts inspirés de Jujutsu Kaisen, Dragon Ball Z et Naruto.
« Zenkai » veut dire « à pleine puissance ».

*Mod de fan non officiel, sans lien avec les auteurs ou éditeurs de ces œuvres.*

## Les sorts

| Univers | Sorts |
|---|---|
| Jujutsu Kaisen | Bleu, Rouge, Violet, Infini, Démantèlement, Rayon noir, Inversion du sort, Vide infini, Sanctuaire démoniaque |
| Dragon Ball Z | Kamehameha, Boules de ki, Super Saiyan, Genkidama, Déplacement instantané |
| Naruto | Rasengan, Chidori, Katon, Shinra Tensei, Multi-clonage, Amaterasu |

## Les touches

Modifiables dans **Options → Contrôles → Zenkai**.

| Touche | Action |
|---|---|
| `R` | Lancer le sort choisi ; maintenir pour charger une attaque |
| `G` (maintenir) | Roue des sorts ; la molette change d'univers |
| `H` (maintenir) | Recharger l'énergie |

## La charge en deux paliers

Onze attaques se chargent en maintenant `R` :

1. **Puissance** : les dégâts montent jusqu'au maximum, sans casser un seul bloc.
2. **Destruction** : si on continue de maintenir, l'attaque ravage aussi le terrain.

Les coffres et la bedrock sont toujours épargnés. Le Sanctuaire démoniaque ne se charge pas et casse
toujours des blocs.

## Installation

Il faut [Fabric Loader](https://fabricmc.net/use/) et [Fabric API](https://modrinth.com/mod/fabric-api).
En multijoueur, le mod doit être installé sur le serveur et chez les joueurs.

## Réglages

Le fichier `config/zenkai.properties` est créé au premier lancement :

| Réglage | Effet |
|---|---|
| `casserLesBlocs` | Autorise ou non la destruction du terrain |
| `energieInfinie` | Lancer sans limite, même en survie |
| `energieMax` | Taille de la jauge d'énergie |
| `multiplicateurRecuperation` | Vitesse de récupération de l'énergie |
| `multiplicateurDegats` | Puissance de tous les sorts |

## Construire

Avec Java 25 :

```powershell
.\gradlew.bat build
```

Le mod est créé dans `build/libs`.

## Licence

[MIT](LICENSE)
