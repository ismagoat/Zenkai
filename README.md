# Zenkai

> 🚧 **Bêta, en développement.** La première version officielle sera la **1.0.0**. D'ici là, les versions `1.0.0-beta.N` servent à tester :
> tout peut encore changer, alors mieux vaut garder une copie de son monde.

Mod Fabric pour Minecraft **26.1.2** : dix-neuf sorts à maîtriser, dont les cinq éléments et leurs signes de main, neuf extensions du territoire
et quatorze gardiens à vaincre, inspirés de Jujutsu Kaisen, Dragon Ball Z, Naruto et d'autres animés.
« Zenkai » veut dire « à pleine puissance ».

Le [wiki](wiki/Accueil.md) raconte tout en détail. Les signes de main sont sur une page à part, pour ne rien gâcher à ceux qui
veulent les trouver en jouant.

*Mod de fan non officiel, sans lien avec les auteurs ou éditeurs de ces œuvres.*

## Ouvrir ses chakras

Au départ, on n'a ni énergie, ni sorts. Les prêtres (villageois) devenus maîtres, le dernier niveau, échangent tous un **breuvage d'ouverture** contre
un **souffle de dragon** : le boire ouvre les chakras. Sans cela, un parchemin ne s'apprend pas.

## Le niveau général

De 1 à 100, il mesure le corps. Il monte en tuant des monstres **à mains nues** (20 zombies mènent au niveau 5) et
gagne 5 niveaux à chaque parchemin appris pour la première fois. Ni les armes ni les techniques ne le font monter.
Il ouvre peu à peu le corps à corps, et agrandit la réserve d'énergie : 300 au début, 3 000 au niveau 50, 10 000 au niveau 100.
Il endurcit aussi le corps : à partir du niveau 10, on encaisse de mieux en mieux, jusqu'à 78 % de dégâts en moins au
niveau 60. Une armure compte alors un peu moins : vers 60-70, on tient tête à un gardien sans elle.
À partir du niveau 31, l'énergie referme aussi les blessures : un demi-cœur par seconde vers le niveau 65, un cœur au niveau 100.

| Niveau | Nouveauté |
|---|---|
| 5 | Charger ses poings, recharger son énergie |
| 8 | Le poing gauche et les enchaînements, la garde |
| 10 | Le kick, la roulade |
| 15 | La barrière |
| 18 | La zone protégée, la balayette |
| 25 | Vitesse × 1,5, poings chargés |
| 30 | Étendre un territoire (il faut aussi 30 de maîtrise dans le sort) |
| 40 | Le contre |

## Le corps à corps

`V` charge les poings, tant que la main reste vide. Les coups gardent leur vitesse de départ jusqu'au niveau 10, puis
deviennent de plus en plus rapides. Tout se joue avec le clic gauche :

- **Droite, gauche, double, kick, triple** : chaque coup qui touche mène au suivant.
- **Droite, gauche, balayette, les quatre à la fois** : s'accroupir au troisième coup. La balayette ralentit ceux qu'elle fauche.
- **Rater** remet l'enchaînement à zéro.
- **La garde** : accroupi + clic droit, les deux mains vides. Une partie des dégâts est arrêtée, selon le niveau général
  et l'énergie restante. Chaque dégât arrêté consomme de l'énergie.
- **La roulade** : accroupi, trois appuis rapides dans la même direction. En l'air, c'est un salto, et on peut lancer un sort pendant.
- **Le contre** : frapper juste après avoir esquivé un coup. Il répond à une droite, à une gauche ou à une balayette,
  jamais à un coup d'enchaînement.
- **Le Rayon noir** : très rare. Sa chance par coup porté poings chargés va de 0,5 % au début à 2,5 % au niveau 100.
  S'il sort, elle monte à 4 % pour le coup suivant (16 % au niveau 100), puis encore un peu à chaque fois. Un coup sans
  Rayon noir, et tout recommence.

Contre ceux dont les chakras sont ouverts, d'autres savent se battre aux poings : un zombie sur dix, les golems de fer
et les wardens en colère, et les évocateurs, qui lancent aussi de l'énergie de loin. Leurs coups s'esquivent et se contrent.

## Les sorts

Chaque sort a sa propre maîtrise, et ses techniques se débloquent une par une. Le chiffre est la maîtrise requise.
Les sorts appris s'utilisent tous ensemble, passifs compris. On peut réunir :

- un sort spécifique et un élément, ou deux sorts spécifiques, ou les cinq éléments ;
- tous les sorts physiques, sans limite.

Un parchemin de trop demande quel sort oublier. Un sort oublié garde sa maîtrise en mémoire : réappris, il revient avec
5 à 10 niveaux en moins.

### Les spécifiques

| Sort | Passif | Techniques |
|---|---|---|
| **L'Infini** | *Six Yeux* : voit les ennemis à travers les murs en rechargeant ou derrière l'Infini | Bleu (1), Infini (10), *Rouge* (20), *Violet* (25), extension Vide infini (30) |
| **Le Tranchant** | *Soif de sang* : tuer avec une technique rend 2 cœurs | Démantèlement (1), Lacération (14), Entaille (17), Démantèlement ×5 (20), *Suture* (20), Dissection (25), extension Sanctuaire démoniaque (30) |
| **Le Sang** | *Hémorragie* : ceux qu'il touche saignent | Lames de sang (1), Armure de sang (8), Sang perforant (18), *Transfusion* (20), extension Mer de sang (30) |
| **Les Ombres** | *Enfant de la nuit* : +30 % de dégâts la nuit ou dans le noir | Extraction (1), Réveil (3), Il va faire tout noir (15), Ultralaser noir (20), *Absorption* (20), extension Invocations ténébreuses (30) |
| **L'End** | *Marcheur du vide* : aucun dégât de chute | Lévitation (1), Téléportation (8), Persistance lugubre (15), Failles (20), *Rappel* (20), extension Palais du néant (30) |
| **Le Jugement** | *Œil pour œil* : un quart de chaque coup reçu retourne à l'attaquant | Toi-même ! (1), Légitime défense (8), Requiem (18), *Grâce* (20), extension Tribunal (30) |
| **La Lumière** | *Vitesse de la lumière* : court 40 % plus vite | Flash bang (1), Ça va trop vite (8), Hologramme (14), Ultralaser (18), *Arrêt* (20), extension Escaliers du paradis (30) |
| **Le Digital** | *Recyclage* : tuer avec une technique rend 60 d'énergie | Manipulation (1), Triche (5), Corruption (15), *Ctrl+Z* (20), extension Matrice existentielle (30) |

En italique, les techniques inversées : il faut aussi [l'Inversion](#linversion).

Le Sang ne consomme pas d'énergie : il se paie en points de vie, sans jamais tuer son lanceur.

### Les éléments

Leurs techniques ne sont pas dans la roue. On y choisit « Sort élémentaire », puis :

1. on maintient `R` : une petite roue apparaît, et la souris en devient le curseur ;
2. on trace la suite de côtés de la technique, un signe de main par côté (le Katon : haut, droite, gauche, bas) ;
3. dès que la suite est complète, la technique se charge : on vise, et on relâche.

Le parchemin d'un élément montre les signes de sa première technique. Les autres s'apprennent dans des **grimoires**, cachés
dans les coffres du monde, ou en regardant les mains des gardiens. Qui connaît déjà les signes peut s'en passer.

Pas de territoire, mais une technique suprême, en gras. Elle demande aussi le niveau général 30.

| Sort | Passif | Techniques |
|---|---|---|
| **Le Feu** | *Braise* : le feu ne blesse plus | Lance-flamme (1), Katon (10), *Gel* (20), Amaterasu (22), **Soleil miniature** (30) |
| **La Foudre** | *Endurance* : l'énergie revient deux fois plus vite, la foudre ne blesse plus | Boule électrique (1), Chidori (15), *Paralysie* (20), **Kirin** (30) |
| **L'Eau** | *Marée* : on respire sous l'eau, et elle soigne | Régénération aquatique (1), Vague (10), Prison d'eau (18), *Assèchement* (20), **Tsunami** (30) |
| **Le Vent** | *Plume* : aucun dégât de chute | Bourrasque (1), Rasengan (10), *Attraction* (20), Shinra Tensei (22), **Rasenshuriken** (30) |
| **La Terre** | *Roc* : armure et résistance au recul | Muraille de terre (1), Pics (10), Séisme (18), *Engloutissement* (20), **Chibaku Tensei** (30) |

Les cinq réunis donnent **l'Avatar** : Magie élémentaire (1) et le territoire Cataclysme de mana (30). Sa maîtrise est la
moyenne des cinq.

### Les physiques

| Sort | Passif | Techniques |
|---|---|---|
| **L'Énergie** | *Zenkai* : moins il reste de vie, plus les techniques font mal (jusqu'à +50 %) | Boules de ki (1), Kamehameha (10), **Genkidama** (30) |
| **Le Clonage** | | Multi-clonage |
| **Le Déplacement** | | Déplacement instantané |
| **L'Inversion** | | Se soigner, soigner autrui, et toutes les techniques inversées |
| **Les Barrières** | | Barrière (niveau général 15), Zone protégée (niveau général 18) |

### L'Inversion

Elle ne se trouve dans aucun parchemin. En duel, le premier coup qui devrait tuer laisse un demi-cœur, une seule fois. Gagner ce
duel après être tombé si bas donne l'Inversion, à n'importe quel niveau, face à n'importe quel gardien.

### Les barrières

- **Barrière** : le territoire d'un autre n'atteint plus celui qui la porte, et ne neutralise plus ses techniques. Elle
  consomme de l'énergie, bien plus quand un territoire appuie dessus.
- **Zone protégée** : une sphère aussi large que le territoire qu'on pourrait ouvrir, pour 1 à 3 minutes. Ceux qui ne se battent pas y sont à l'abri, même des techniques de son lanceur.

### Dessiner le Démantèlement

Maintenir `R` fige la vue : la souris dessine alors le trait de coupe à l'écran, et relâcher le lance. Tout ce que
le trait traverse est tranché. Un clic gauche recommence le trait, et un appui bref lance une entaille simple.
Le Démantèlement ×5 enchaîne les entailles tout seul.

### Lacération

Cette technique arme la main : elle part au prochain coup, ou au simple contact d'un
ennemi. Elle achève les créatures qui ont moins de vie que le lanceur et entaille les autres.

### Les ombres

L'Extraction prend l'ombre des monstres qu'on vient de tuer : jusqu'à 10 ombres (15 au niveau 40) sont gardées, même après
la mort ou une reconnexion, et ne s'en prennent qu'aux ennemis. L'Ender Dragon et le Wither n'en laissent pas.

### Les Failles

Deux portes reliées, posées là où l'on vise. Tout ce qui entre par l'une sort par l'autre : créatures, flèches et techniques.

### Les pouvoirs des niveaux 35 à 50

Une fois toutes les techniques connues, chaque sort donne encore trois pouvoirs, puis son éveil.

| Sort | 35 | 40 | 45 | Éveil (50) |
|---|---|---|---|---|
| **L'Infini** | *Yeux parfaits* : Tes techniques de l'Infini coûtent 30 % moins cher | *Rouge double* : À puissance max, un deuxième Rouge suit le premier | *Violet géant* : Le Violet devient 40 % plus gros | *Vide illimité* : À la fin du territoire, tous les esprits piégés s'éteignent |
| **Le Tranchant** | *Carnage* : Tuer avec une technique rend 4 cœurs et 40 d'énergie | *Étincelle noire* : Le premier Rayon noir a deux fois plus de chances de sortir | *Coupe combinée* : Relancer aussitôt le Démantèlement fait partir les deux coupes ensemble | *Fournaise* : À la fin du Sanctuaire, tout ce qui reste s'embrase |
| **Le Sang** | *Sangsue* : Le saignement fait plus mal et te soigne | *Nuée* : Quatre lames de plus | *Croûte* : L'Armure tient 45 s et protège deux fois plus | *Marée rouge* : À la fin de la Mer de sang, tout le sang se dresse |
| **Les Ombres** | *Nuit noire* : +50 % de dégâts dans le noir au lieu de +30 % | *Légion* : Ton armée passe de 10 à 15 ombres | *Ombres d'élite* : Au Réveil, tes ombres frappent 50 % plus fort, 30 s de plus | *Monarque* : Deux Ravageurs d'ombre mènent l'armée du territoire |
| **L'End** | *Pas du vide* : Tombé dans le vide, tu reviens sur le dernier sol ferme | *Chute libre* : La Lévitation touche plus large, puis écrase au sol | *Souffle avide* : Le nuage est bien plus large et te soigne | *Effondrement* : À la fin, le Palais s'écroule sur les survivants |
| **Le Jugement** | *Loi du talion* : La moitié de chaque coup reçu retourne à l'attaquant | *Double peine* : « Toi-même ! » rend les coups en double | *Glas pressé* : Le Requiem tombe en 30 s au lieu d'une minute | *Juge suprême* : Verdict en 3 s, et tu ne paies plus jamais |
| **La Lumière** | *Photon* : Tu cours 60 % plus vite au lieu de 40 % | *Supernova* : Flash bang : 30 blocs, et deux fois plus de dégâts | *Temps arrêté* : « Ça va trop vite » fige complètement les ennemis | *Dernière marche* : Plus personne n'est assez rapide pour les Escaliers |
| **Le Digital** | *Recyclage +* : Un kill rend 120 d'énergie et 1 cœur | *Glisser-jeter* : Manipulation : de plus loin, et lancer deux fois plus fort | *Virus* : La Corruption se propage à 3 ennemis proches | *Accès root* : La Matrice ne te punit plus après coup |
| **L'Énergie** | *Zenkai ultime* : Jusqu'à +100 % de dégâts quand tu es presque mort | *Tir jumeau* : Les Boules de ki partent par deux | *Super Kaméha* : Kamehameha 40 % plus large et plus fort | *Pluie d'étoiles* : Genkidama deux fois plus forte, suivie d'une pluie de ki |
| **Le Feu** | *Phénix* : Le feu te soigne | *Souffle de dragon* : Le Lance-flamme va 40 % plus loin | *Trois têtes* : À puissance max, le Katon part trois fois | *Zénith* : Soleil miniature deux fois plus fort |
| **La Foudre** | *Mode ermite* : Énergie 3 fois plus rapide, et la charge ne donne plus faim | *Mille oiseaux* : Le Chidori fonce 50 % plus loin | *Foudre en chaîne* : La Boule électrique rebondit sur 4 ennemis | *Colère du ciel* : Kirin frappe deux fois de plus |
| **L'Eau** | *Source* : L'eau te soigne deux fois plus vite | *Eau vive* : La Régénération soigne comme dans l'eau, partout | *Grande vague* : La Vague est 40 % plus large | *Déluge* : Le Tsunami est 40 % plus large |
| **Le Vent** | *Vent arrière* : Tu cours 20 % plus vite | *Tempête* : La Bourrasque va 40 % plus loin | *Orbe géant* : Le Rasengan explose 50 % plus large et plus fort | *Six Chemins* : Shinra Tensei : 40 blocs et deux fois plus fort ; Rasenshuriken 40 % plus large |
| **La Terre** | *Peau de pierre* : La protection de roc double | *Rempart* : La Muraille est plus grande et tient 40 s | *Forêt de pierre* : Les Pics sortent sur trois rangs | *Lune noire* : Chibaku Tensei attire de plus loin et frappe plus fort |

L'Avatar n'a qu'un éveil, au niveau 50 : *Fin des temps*, le Cataclysme frappe aussi les ennemis.

### Les extensions du territoire

Maintenir la touche agrandit le territoire à venir, de plus en plus vite : un cercle au sol montre sa taille. Un simple appui
donne 10 blocs de rayon ; le maximum passe de 17 à 40 blocs au niveau 30, selon le territoire, à 100 blocs au niveau 50.
Un même lanceur peut en ouvrir plusieurs à la fois : elles sont indépendantes. À partir du niveau 30, chaque niveau
renforce aussi les dégâts du territoire, jusqu'à +50 % au niveau 50.

| Territoire | Effet |
|---|---|
| Vide infini | L'esprit des ennemis s'arrête, submergé |
| Sanctuaire démoniaque | Tout est tranché sans fin ; les autres techniques y font deux fois plus mal |
| Mer de sang | Tous les ennemis saignent, et la vie qu'ils perdent revient au lanceur |
| Invocations ténébreuses | Une armée d'ombres intuables, sans barrière |
| Cataclysme de mana | Techniques gratuites et presque sans attente |
| Palais du néant | Les ennemis suffoquent, et leurs attaques ressortent dans leur propre dos |
| Tribunal | Ceux qui ont blessé le lanceur sont exécutés. Si personne n'est coupable, c'est le lanceur qui paie |
| Escaliers du paradis | Plus lent que le lanceur : la mort. Plus rapide : cloué au sol sous la foudre |
| Matrice existentielle | 30 secondes de toute-puissance (vol, invulnérabilité, un coup supprime sa cible), puis 1 minute en mode aventure |

Les boss et les créatures de plus de 100 points de vie ne meurent pas d'une sentence : ils perdent la moitié de leur vie (un gardien, 8 %).

## La progression en survie

1. **Ouvrir ses chakras**, puis **vaincre un gardien** (voir [Les gardiens](#les-gardiens)). Seuls le Clonage et le
   Déplacement n'en ont pas : leurs parchemins sont dans les mêmes coffres que la pomme de Notch, aussi rares qu'elle.
2. **Le lire** (clic droit).
3. **Se battre** : chaque point de vie enlevé à un monstre avec une technique fait monter la maîtrise, de 1 à 50.
   Pour les sorts qui frappent peu (Ombres, End, Jugement, Lumière, Digital), les coups normaux comptent aussi.
   L'expérience va au sort inné utilisé. Ses dégâts passent de 40 % à 100 %, et ses temps de recharge baissent
   jusqu'à -40 %. Les sorts élémentaires n'en ont pas. Le palier destruction s'ouvre au niveau 10, puis grandit.

L'énergie revient lentement toute seule. La recharger avec `H` est bien plus rapide, mais donne faim. Le ventre
vide (3 cuisses ou moins), elle ne revient plus. La maîtrise est gardée à la mort.

En créatif, tout est ouvert et à pleine puissance.

**En venant des premières bêtas (1.1.0 à 1.5.0)** : les sorts appris sont scellés et les chakras refermés, mais la maîtrise est gardée en
mémoire. Réapprendre un sort la rend telle qu'elle était. L'Esprit devient le Sang. La maîtrise du Ki va à l'Énergie, celle du Chakra au Feu, à la
Foudre et au Vent, celle de l'Avatar aux cinq éléments. Les anciens parchemins restent valables.

## Les gardiens

| Gardien | Sort |
|---|---|
| Sorane, l'Œil sans fond | L'Infini |
| Kagero, le Roi des lames | Le Tranchant |
| Ondée, la Saignée | Le Sang |
| Morkai, le Roi sans soleil | Les Ombres |
| Vael, l'Enfant du vide | L'End |
| Dame Ira, la Balance | Le Jugement |
| Asahi, le Pas de l'aube | La Lumière |
| N0VA, l'Erreur | Le Digital |
| Enzan, le Dernier du village | Le Feu |
| Tenrai, le Cri de l'orage | La Foudre |
| Namiko, la Marée haute | L'Eau |
| Raïdo, le Dernier Souffle | Le Vent |
| Dorgan, la Montagne | La Terre |
| Goran, le Poing du ciel | L'Énergie |

- **Les trouver** : chacun vit à un endroit fixe de la surface, entre 2 000 et 8 000 blocs du départ. Chaque prêtre devenu maître vend
  la carte d'un des plus proches. À l'approche, un message indique sa direction.
- **Le livre de la connaissance** : les 8 parchemins spécifiques autour d'un livre, dans un établi. Tant qu'il est dans la barre
  d'inventaire, tous les sorts sont utilisables, chacun à son propre niveau.
- **Leur parler** (clic droit) : ils proposent un duel, qu'on peut refuser.
- **Le duel** se passe dans une arène, dans une autre dimension. On n'en sort que lorsque l'un des deux est mort. Quitter
  la partie met le combat en pause : il reprend au retour.
- **Perdre** : tout ce qu'on portait est perdu à jamais, même si le monde garde les inventaires. La maîtrise et les
  sorts appris restent. Le gardien retourne chez lui.
- **Gagner** : un coffre apparaît au centre, avec le parchemin et du butin, ainsi qu'une faille pour rentrer.
- **Le rappeler** : un gardien battu ne revient pas tout seul. Il faut poser un bloc de diamant chez lui et l'allumer au
  briquet.

Le combat a quatre phases :

1. **Pleine vie** : il vient au corps à corps et utilise quelques techniques.
2. **Mi-vie** : des techniques plus fortes et plus fréquentes.
3. **À terre, il se relève** : sa vie revient, deux fois plus longue à enlever, avec tout ce qu'il sait faire, territoire
   ou technique suprême compris.
4. **Mi-vie, encore** : il les enchaîne presque sans pause.

Il fonce, enchaîne les coups, poursuit celui qu'il a envoyé voler, garde, roule, et contre un coup qui l'a manqué. Une partie de ses coups traverse l'armure, et ils font tomber
ceux qui volent.
Sa force ne dépend pas du joueur : c'est à lui de se préparer.
Son aura arrête une partie des techniques, et aucun coup ne lui enlève plus de 8 % de sa vie.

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

## La charge en deux paliers

Une vingtaine d'attaques se chargent en maintenant leur touche :

1. **Puissance** : les dégâts montent jusqu'au maximum, sans casser un seul bloc.
2. **Destruction** : si on continue de maintenir, l'attaque ravage aussi le terrain. À partir du niveau 20
   de l'Infini, le Bleu le fait déjà pendant qu'on le tient.

Les coffres et la bedrock sont toujours épargnés. Le Sanctuaire démoniaque ne se charge pas et casse
toujours des blocs.

## La visée

Les techniques partent vers la croix au centre de l'écran, même en vue à la troisième personne ou avec un mod de
caméra comme Shoulder Surfing Reloaded : le corps se tourne vers la cible.

## Installation

Il faut [Fabric Loader](https://fabricmc.net/use/) et [Fabric API](https://modrinth.com/mod/fabric-api).
En multijoueur, le mod doit être installé sur le serveur et chez les joueurs.

## Réglages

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

## Construire

Avec Java 25 :

```powershell
.\gradlew.bat build
```

Le mod est créé dans `build/libs`.

## Licence

[MIT](LICENSE)
