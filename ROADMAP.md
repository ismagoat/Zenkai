# Zenkai : feuille de route

Le mod est en bêta. Ce qui s'appelait « 2.0 » deviendra la **1.0.0**, la première version officielle.
En attendant, les versions s'appellent `1.0.0-beta.1`, `1.0.0-beta.2`…

Les points marqués 💡 sont des propositions, pas encore validées. Tout le reste a été décidé.

## L'idée

Un mod d'endgame. On y entre quand on peut battre le dragon, en netherite entièrement enchantée au minimum.
On progresse d'abord avec ses poings, ensuite avec ses sorts.

## Le niveau général (1 à 100)

- Il monte en tuant des mobs à mains nues. Tuer avec une arme ne rapporte rien.
- 20 mobs suffisent pour arriver au niveau 5, puis ça ralentit.
- 💡 Plus un mob a de vie, plus il rapporte. Un gardien rapporte beaucoup.
- 💡 Tuer avec un sort fait monter le sort, pas le niveau général.
- Apprendre un sort par parchemin donne +5 niveaux. 💡 Une seule fois par sort, sinon il suffirait d'alterner deux parchemins.
- Il décide de la réserve d'énergie, de la force des poings et de la garde.
- Il ne se voit que dans la roue des sorts.

Chaque sort garde son propre niveau (1 à 50), qui monte avec les dégâts infligés.

## La run moyenne

| Niveau général | Ce qu'on débloque |
|---|---|
| 1 | Le breuvage d'ouverture : barre d'énergie et niveau général |
| 5 | Charger ses poings, recharger son énergie. Le rayon noir devient possible |
| 8 | Coup du gauche, enchaînement de premier ordre, garde |
| 10 | Kick, enchaînement de second ordre, roulade |
| 15 | Barrière : tenir dans un territoire adverse et y bouger normalement |
| 18 | Barrière de zone pour les mobs non hostiles, balayette, enchaînement de troisième ordre |
| 25 | Poings chargés : vitesse x1,5 |
| 30 | La clé des territoires et des techniques suprêmes (il faut aussi le niveau 30 dans le sort) |
| 40 | Le contre |
| 100 | Réserve d'énergie au maximum |

Le moine est le villageois clerc, au dernier niveau. Contre une fiole de souffle du dragon, il donne le **breuvage d'ouverture** : le boire ouvre les chakras.

L'Inversion ne dépend d'aucun niveau : seul son défi compte.

## Le corps à corps

Ce ne sont pas des techniques à choisir dans la roue : elles viennent de la façon de frapper.

- **Poings chargés** : une technique qui coûte de l'énergie. Elle s'arrête dès qu'on prend un objet en main. Sans elle, on frappe comme en vanilla. 💡 Environ 12 de dégâts au niveau 5, 24 au niveau 30, 45 au niveau 100.
- **Premier ordre** : droite, gauche, droite + gauche. Le dernier coup fait les dégâts des deux. Il faut la main gauche vide.
- **Second ordre** : droite, gauche, droite + gauche, kick, droite + gauche + kick.
- **Troisième ordre** : droite, gauche, balayette, puis droite + gauche + balayette + kick.
- **Balayette** : frapper accroupi. 💡 Elle fait tomber l'ennemi un instant.
- **Garde** : bras croisés, accroupi, elle réduit les dégâts. Elle remplace l'ancienne protection accroupie. 💡 Accroupi + clic droit maintenu, pour ne pas gêner la balayette ni la roulade.
- **Roulade** : accroupi, trois appuis rapides dans une direction. En l'air, c'est un salto.
- **Contre** : l'adversaire frappe et rate, on le touche pendant son geste. On attrape le membre qui attaquait, on tire, et l'autre main frappe au visage. Le côté suit celui de l'attaque. Contre une balayette : saut et coup de pied tournoyant. Un coup combiné ne se contre pas.

### Rayon noir

- Au hasard, uniquement avec les poings chargés. Il quitte la liste des techniques.
- Chaque rayon noir réussi augmente la chance du suivant. Un coup sans rayon noir remet la série à zéro.
- Dès le deuxième d'affilée, le numéro de la série s'envole en particules, en plus des éclairs.
- Très rare, un peu moins quand on est fort. 💡 Chances : 0,5 % au niveau 5, 2,5 % au niveau 100 ; après un premier, 4 % à 16 %, puis un peu plus à chaque fois. Dégâts x2,5.

### Les mobs qui savent se battre

Zombies, golems de fer, évocateurs, wardens, et surtout les gardiens. Leurs coups ont un vrai geste, donc on peut les esquiver et les contrer.

💡 Seulement un zombie sur dix, reconnaissable à ses poings lumineux, et seulement près d'un joueur éveillé.

## Les sorts

Le détail de chaque sort est dans [SORTS.md](SORTS.md).

### Physiques (sans limite)

- **Énergie** (gardien : Goran) : boules de ki, Kamehameha, Genkidama.
- **Multi-clonage** et **Déplacement instantané** : un parchemin chacun, dans les mêmes coffres que la pomme de Notch, avec la même probabilité.
- **Barrière** : par le niveau général, 15 puis 18. La zone fait la taille du territoire qu'on aurait, 3 minutes au plus, davantage avec les niveaux. Les protégés gagnent en défense et ne craignent plus notre territoire.
- **Inversion** : à n'importe quel niveau, gagner un duel après être tombé à un demi-cœur. Elle soigne soi-même et les autres, et ouvre les sorts inversés.

### Élémentaires (une technique suprême, pas de territoire)

- **Feu** : Lance-flamme, Katon, Amaterasu, Soleil miniature.
- **Foudre** : Boule électrique, Chidori, Kirin.
- **Eau** : Régénération, vague, prison d'eau, Raz-de-marée.
- **Vent** : Bourrasque, Rasengan, Shinra Tensei, Rasenshuriken.
- **Terre** : Muraille, pics, séisme, Chibaku Tensei.

### Spécifiques (avec territoire)

Infini, Tranchant, Ombres, End, Jugement, Lumière, Digital, et 💡 le Sang à la place de l'Esprit.

- 💡 L'End devient le sort des portails : deux failles reliées, attaques comprises.
- Les Ombres sont les seules à relever les morts.

### Les signes de main

- Les techniques élémentaires quittent la roue : « Sort élémentaire » ouvre une petite roue dont la souris est le curseur.
- Chaque technique a sa suite de côtés, avec un geste de main par côté.
- Des grimoires, cachés dans les coffres, apprennent les signes. 💡 Les gardiens élémentaires les montrent aussi.
- 💡 Qui connaît déjà une suite peut la faire sans avoir lu le grimoire.

### Le choix

- Trois voies : 1 spécifique + 1 élément, 2 spécifiques, ou les 5 éléments.
- Les 5 éléments donnent l'**Avatar**, puis **Cataclysme**.
- On peut changer : le nouveau sort remplace un des anciens, au choix du joueur.
- Un sort oublié n'est pas perdu : si on le réapprend, il revient avec quelques niveaux en moins. 💡 Un cinquième du niveau, entre 5 et 10.

### Sorts inversés

Il faut l'Inversion et le niveau 20 dans le sort. Tous 💡 sauf l'idée elle-même.

| Sort | Version inversée |
|---|---|
| Infini | Rouge, puis Violet au niveau 25 |
| Tranchant | Suture : répare le terrain détruit |
| Ombres | Absorbe ses ombres pour se soigner |
| End | Ramène une cible à soi |
| Jugement | Grâce : l'ennemi arrête de se battre |
| Lumière | Fige tout le monde 3 s |
| Digital | Ctrl+Z : revient 5 s en arrière, avec sa vie |
| Sang | Transfusion : donne sa vie à un allié |
| Feu / Foudre / Eau / Vent / Terre | Gel / Paralysie / Assèchement / Attraction / Le sol avale l'ennemi |

### Territoires

- 10 blocs au départ, puis le rayon grandit tant qu'on maintient la touche.
- Limite : celle d'aujourd'hui au niveau 30, 100 blocs au niveau 50. L'expansion est aussi de plus en plus rapide.

### Le livre de la connaissance

- Les 8 parchemins spécifiques autour d'un livre, dans un établi, donnent le livre de la connaissance. Tant qu'il est dans la barre d'inventaire, tout est utilisable, avec sa progression.
- La progression faite avec le livre est gardée : elle revient avec lui, ou avec le parchemin du sort.

## Les gardiens

- 14 gardiens, chacun à un endroit fixe de la surface, entre 2 000 et 8 000 blocs du spawn. 💡 Plus il est fort, plus il est loin.
- Annonce dans le chat à l'approche. Le clerc au dernier niveau vend la carte, toujours, en plus de ses autres échanges. Un rituel rappelle un gardien battu. 💡 La carte coûte 24 émeraudes et une boussole ; le rituel : un bloc de diamant allumé au briquet, chez lui.
- Leur force ne s'adapte pas au joueur.
- Rien ne change pour la mort : le stuff est perdu.
- Vers le niveau général 60-70, on leur tient tête sans armure : le corps s'endurcit avec le niveau.

### Le combat

1. **Pleine vie** : corps à corps, quelques sorts.
2. **Mi-vie** : plus de sorts, et des plus puissants.
3. **0 PV** : cinématique de 5 s au plus. Il revient avec deux fois plus de vie, en mode MAX.
4. **Mode MAX** : sorts, corps à corps intense, territoire ou technique suprême.
5. **Mi-vie en mode MAX** : il se déchaîne, territoires ou suprêmes à la suite.

### Leur intelligence

- Ils approchent, esquivent, gardent, enchaînent et contrent.
- 💡 En mode MAX, un gardien élémentaire trop près bondit en arrière pour lancer sa technique suprême.
- Bloqués, ils cassent les blocs avec leurs pouvoirs.
- 💡 Ils poursuivent en vol. Un coup réussi plaque au sol et coupe le vol 3 s.

### L'équilibrage

- Référence : netherite entièrement enchantée. Un joueur en enderium doit aussi se sentir en danger.
- L'armure en enderium permet de voler et bloque presque tout. 💡 Une partie des dégâts des gardiens traverse donc l'armure.

## En jeu et wiki

- En jeu, le strict minimum : nom, coût, niveau, et « ??? » pour ce qui est verrouillé.
- Tout le reste va dans un wiki.

## Migration des mondes de la bêta 1.5.0

- On repart de zéro : plus aucun sort appris, chakras fermés, il faut passer par le moine.
- La progression de chaque ancien sort est gardée en mémoire. Celui qui retrouve le Tranchant le retrouve exactement au niveau qu'il avait, sans rien perdre.
- Les parchemins des coffres restent valables. Celui du Chakra ouvre au hasard Feu, Foudre ou Vent, celui de l'Avatar un des cinq éléments. 💡 Celui de l'Esprit ouvre le Sang.
- À tester sur un monde créé avec la bêta 1.5.0. Copie de sauvegarde du vrai monde avant l'installation.

## Ordre des travaux 💡

1. **Le corps à corps** : le moine, le niveau général, tout le combat, le rayon noir, la migration, et les zombies qui se battent (sans eux, personne à contrer).
2. **Les sorts** : les trois catégories, le choix, les barrières, l'Inversion, les territoires, la migration des parchemins.
3. **Les gardiens** : le nouveau combat, l'intelligence, les lieux, les cartes, le rituel.
4. **La fin** : les autres mobs combattants (golem, évocateur, warden), le livre de la connaissance, le wiki.

Les quatre étapes sont faites. Restent les détails avant la 1.0.0.
