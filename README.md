# mini-SGBD

Petit moteur d'exécution de requêtes en Java : opérateurs relationnels en flux, stockage sur disque, lecture par blocs, index par hachage et jointure indexée.

| Étape | Sujet | Classe | État |
|---|---|---|---|
| 1 | Projection | `Projection` | fait |
| 2 | Jointure par double boucle | `JointureDoubleBoucle` | fait |
| 3 | Stockage disque | `TableDisque`, `FullScanDisque` | fait |
| 4 | Lecture par blocs et compteurs | `FullScanDisque`, `MainExperience` | fait |
| 5 | Index par hachage | `IndexHachage` | fait |
| 6 | Jointure indexée | `JointureIndexee` | fait |
| 6 bis | Tri fusion (facultatif) | – | étudié ci-dessous, non implémenté |
| 7 | Optimiseur (facultatif) | – | non implémenté |

## Compiler et exécuter

Il faut un JDK (testé avec Java 21) et `make`.

```sh
make run                                 # compile et lance la démonstration (Main1)
make run MAIN_CLASS=bd.MainExperience    # seulement l'expérience sur les tailles de blocs
make jar && java -jar mini-sgbd.jar      # archive exécutable
```

Sans `make` :

```sh
javac -d bin src/bd/*.java
java -cp bin bd.Main1
```

`Main1` exécute les étapes 1 à 6 et compare chaque résultat à celui attendu. Il s'arrête sur une `AssertionError` à la première différence. Les fichiers de test sont temporaires et supprimés à la fin.

## Architecture en flux

Tous les opérateurs implémentent `Operateur` :

- `open()` prépare l'exécution et les ressources (fichier, position de départ) ;
- `next()` renvoie le tuple suivant, ou `null` quand le flux est épuisé ;
- `close()` libère les ressources.

Un plan est un arbre d'opérateurs. Le consommateur appelle `next()` sur la racine, qui appelle `next()` sur sa source, et ainsi de suite. Les tuples circulent un par un, sans stocker les résultats intermédiaires.

Un filtre ou une projection ne connaît que l'interface `Operateur` : sa source peut être une table en mémoire, un fichier ou une jointure. `Main1` exécute ainsi le même plan `Projection(Jointure(Filtre(scan), scan))` en mémoire puis sur disque, avec le même résultat.

Parmi les classes fournies, seules `JointureDoubleBoucle` (à compléter) et `Main1` (démonstration) ont été modifiées.

## Étape 1 : projection

`Projection` reçoit une source et les indices à conserver. Elle transmet `open()` et `close()` à sa source et construit un nouveau tuple à chaque `next()`.

```java
Operateur plan = new Projection(new FullScanTableMemoire(t), new int[] {0, 2});
```

```text
Table source : [12, 4, 8, 25]  [7, 1, 3, 9]  [12, 5, 8, 30]
Attributs 0 et 2, doublons conservés : [[12, 8], [7, 3], [12, 8]]  OK
Attributs 3 puis 0, ordre demandé respecté : [[25, 12], [9, 7], [30, 12]]  OK
```

Les doublons restent, car il n'y a pas de `DISTINCT`.

## Étape 2 : jointure par double boucle

Pour chaque tuple gauche, on parcourt toute la source droite et on produit les paires dont les clés sont égales. Le résultat contient les attributs gauches, puis les attributs droits.

Le protocole n'a pas de `rewind()` : la source droite est fermée puis rouverte entre deux tuples gauches. Cela convient à tous nos scans, puisque `open()` les replace au début.

```text
Gauche : [10, 1] [20, 1] [30, 2]      Droite : [1, 100] [1, 200] [3, 300]
Résultat : [[10, 1, 1, 100], [10, 1, 1, 200], [20, 1, 1, 100], [20, 1, 1, 200]]  OK
```

Les tests couvrent les clés répétées, les clés sans correspondance et les tables vides (à gauche, à droite, des deux côtés).

**Coût :** `Ng × Nd` comparaisons. Si la table droite est sur disque, elle est aussi relue `Ng` fois. Doubler la taille des deux tables multiplie donc le travail par quatre.

## Étape 3 : stockage disque

### Format de fichier

- Le fichier ne contient que des `int` de 4 octets, en binaire, octet de poids fort en premier.
- Les tuples sont contigus, sans en-tête ni séparateur.
- Tous les tuples d'une table ont le même nombre d'attributs `A`, soit `4A` octets par tuple.
- Le tuple numéro `i` (à partir de 0) commence à l'octet `i × A × 4`.

Exemple avec `A = 2` et les tuples `[10, -2]` et `[20, 7]` :

```text
octet  0            4            8            12
       0000000A     FFFFFFFE     00000014     00000007
       tuple 0                   tuple 1
```

`A` n'est pas écrit dans le fichier : il est donné au constructeur de `TableDisque`.

### Classes

- **`TableDisque`** crée le fichier, ajoute des tuples à la fin (`ajouter`), conserve le nombre d'attributs et fournit un accès en lecture (`ouvrirEnLecture`). **Son constructeur vide le fichier s'il existe déjà.**
- **`FullScanDisque`** implémente `Operateur` et parcourt les tuples dans l'ordre. `open()` repart du début. `lireTuple(i)` lit directement le tuple numéro `i`, ce dont la jointure indexée a besoin.

**Choix de l'API :** `RandomAccessFile` permet de lire, d'écrire et surtout de se placer à un octet précis avec `seek()`. Un flux de données (`DataInputStream`) suffirait au parcours séquentiel, mais pas à l'accès direct. Les blocs sont décodés avec un `ByteBuffer`, dont l'ordre des octets par défaut est celui de `writeInt`.

Les tests comparent les tuples relus aux tuples écrits pour un fichier vide, d'un tuple et de plusieurs tuples, avec plusieurs tailles de blocs et après réouverture du scan.

## Étape 4 : lecture par blocs

`new FullScanDisque(table, n)` charge jusqu'à `n` tuples à la fois dans un tampon (64 par défaut). `next()` sert les tuples du tampon et ne relit le fichier que lorsqu'il est vide. Le dernier bloc peut être plus petit.

### Compteurs

| Compteur | Ce qu'il mesure |
|---|---|
| `getAppelsNext()` | demandes du consommateur, y compris la dernière, qui renvoie `null` |
| `getTuplesDecodes()` | tuples reconstruits à partir des octets du tampon |
| `getBlocsCharges()` | remplissages du tampon qui ont rapporté au moins un tuple |

Le compteur de blocs mesure les chargements faits par l'opérateur, **pas les accès physiques au disque** : le système peut servir les données depuis son cache. Les compteurs se cumulent d'une ouverture à l'autre, ce qui permet de mesurer une double boucle entière. `lireTuple()` passe par `next()` et compte donc aussi comme un appel.

### Résultats

Parcours complet de 10 000 tuples de 5 attributs (200 000 octets). Temps médian de 51 parcours, après 20 tours de chauffe :

| Expé | Tuples par bloc | Appels à `next()` | Tuples décodés | Blocs chargés | Blocs attendus | Temps (ms) | Débit (millions de tuples/s) |
|---:|---:|---:|---:|---:|---:|---:|---:|
| 1 | 1 | 10 001 | 10 000 | 10 000 | 10 000 | 3,393 | 2,9 |
| 2 | 10 | 10 001 | 10 000 | 1 000 | 1 000 | 0,472 | 21,2 |
| 3 | 100 | 10 001 | 10 000 | 100 | 100 | 0,174 | 57,5 |
| 4 | 500 | 10 001 | 10 000 | 20 | 20 | 0,154 | 64,9 |

Mesures faites avec Java 21 sous WSL2 (Intel Core i7-1355U). Les temps varient selon la machine et l'exécution, pas les compteurs.

### Interprétation

- Le nombre de tuples décodés ne change pas : il faut toujours reconstruire toute la table.
- Le nombre de blocs suit `⌈tuples / taille du bloc⌉`, car un seul chargement sert plusieurs appels à `next()`.
- Chaque chargement a un coût fixe (appel système). De 1 à 10 tuples par bloc, le temps est divisé par 7 environ.
- De 100 à 500, le gain est faible : le décodage des 10 000 tuples domine. Un bloc plus grand consomme alors surtout de la mémoire.

**Prévoir l'effet d'un changement :** avec 250 tuples par bloc, on attend 40 blocs ; avec 3, on en attend 3 334, dont un dernier bloc d'un seul tuple. Il suffit de modifier `TAILLES_BLOC` dans `MainExperience` pour le vérifier.

### Mémoire ou disque ?

Même parcours de 10 000 tuples selon la source :

| Source | Temps (ms) |
|---|---:|
| `TableMemoire` | 0,492 |
| Disque, blocs de 500 | 0,260 |
| Disque, blocs de 1 | 3,809 |

Le disque par blocs de 500 paraît plus rapide que la mémoire, ce qui est trompeur. Deux raisons l'expliquent :

- le fichier vient d'être écrit et sort du cache du système : on ne mesure pas un vrai accès physique ;
- `TableMemoire` utilise un `Vector`, qui prend un verrou à chaque `size()` et `elementAt()`. Dans un essai avec `ArrayList` à la place, le parcours en mémoire est descendu à environ 0,08 ms.

Nous avons gardé le `Vector` du code fourni. La différence de fond reste : la mémoire ne demande ni lecture ni décodage, mais toute la table doit y tenir. Sur disque, seul un bloc est en mémoire à la fois.

## Étape 5 : index par hachage

`IndexHachage` contient une `HashMap<Integer, List<Long>>`, conservée en mémoire. À chaque valeur de l'attribut indexé, elle associe les **numéros** des tuples concernés. Nous avons choisi le numéro plutôt que l'octet : il ne dépend pas du nombre d'attributs, et `lireTuple` calcule l'octet.

- **Construction :** un seul parcours de la table.
- **Recherche :** `rechercher(cle)` calcule le hachage de la clé, trouve sa case et renvoie la liste des positions. Le coût moyen ne dépend pas de la taille de la table. Une clé absente donne une liste vide.

```text
Clé 12, présente plusieurs fois : [0, 4, 9]  OK
Clé 99, absente : []  OK
Tuples lus par le parcours : 10  OK
Tuples lus par l'index : 3  OK
```

Pour trouver les trois tuples de clé 12, le filtre examine les 10 tuples de la table. L'index, une fois construit, ne fait lire que les 3 bons.

Un index par hachage ne sert qu'aux égalités. Pour un intervalle ou un tri, il faudrait un arbre B+.

## Étape 6 : jointure indexée

`JointureIndexee` parcourt la table gauche. Pour chaque tuple, elle cherche sa clé dans l'index de la table droite, relit directement les tuples trouvés et produit les concaténations. Une clé absente n'entraîne aucune lecture à droite. La recherche remplace ainsi le parcours complet de la table droite.

Les accès directs utilisent des blocs d'un seul tuple, pour ne pas charger des voisins inutiles.

Pour `Ng` tuples à gauche, `Nd` à droite et `R` résultats :

| | Double boucle | Jointure indexée |
|---|---|---|
| Préparation | aucune | `Nd` lectures pour construire l'index |
| Tuples droits lus ensuite | `Ng × Nd` | `R` |
| Recherche des correspondances | `Ng × Nd` comparaisons | `Ng` recherches dans l'index |
| Lecture de la table droite | séquentielle, par blocs | un accès direct par résultat |
| Mémoire | un bloc | tout l'index |

### Résultats

Tables sur disque, temps médians de 11 exécutions. Les tuples lus par la jointure indexée comprennent la construction de l'index :

| Cas | Ng | Nd | R | Lus, double boucle | Lus, indexée | Double boucle (ms) | Construction (ms) | Jointure (ms) | Total indexée (ms) |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| Peu de correspondances | 500 | 2 000 | 500 | 1 000 000 | 2 500 | 21,241 | 0,535 | 0,511 | **1,036** |
| Un seul tuple à gauche | 1 | 2 000 | 1 | 2 000 | 2 001 | **0,043** | 0,474 | 0,010 | 0,484 |
| Tout correspond | 100 | 2 000 | 200 000 | 200 000 | 202 000 | **16,148** | 0,130 | 176,600 | 176,734 |

- **Peu de correspondances :** l'index évite presque toutes les lectures. La jointure est environ 20 fois plus rapide, construction comprise.
- **Un seul tuple à gauche :** construire l'index demande déjà un parcours complet, soit tout le travail de la double boucle.
- **Tout correspond :** les deux méthodes lisent presque autant de tuples, mais l'index les lit un par un (200 000 chargements, contre 3 200 blocs de 64 pour la double boucle).

**Le coût de construction compte donc toujours.** Il n'est rentable que si l'index évite assez de lectures, ou s'il sert à plusieurs requêtes. Dans le deuxième cas, la recherche seule (0,010 ms) bat la double boucle (0,043 ms) : l'index devient rentable quand on le réutilise.

## Étape 6 bis : tri fusion (facultatif, non implémenté)

Pour joindre R(A, B) et S(C, D) sur `R.B = S.C` :

1. trier R selon B et S selon C ;
2. placer un curseur au début de chaque relation ;
3. avancer le curseur dont la clé est la plus petite ;
4. à clés égales, produire toutes les paires des deux groupes de même clé, puis passer aux clés suivantes ;
5. s'arrêter dès qu'une relation est épuisée.

```text
trier R par B, trier S par C
i = 0 ; j = 0
tant que i < |R| et j < |S| :
    si R[i].B < S[j].C : i++
    sinon si R[i].B > S[j].C : j++
    sinon :
        cle = R[i].B
        finS = premier indice après j tel que S[finS].C != cle
        tant que i < |R| et R[i].B = cle :
            pour k de j à finS - 1 : produire R[i] + S[k]
            i++
        j = finS
```

Dans notre architecture, ce serait un opérateur dont `open()` lit et trie les deux sources, et dont `next()` avance la fusion. Il faut garder en mémoire le groupe courant de S, car il est relu pour chaque tuple de R de même clé.

**Un index est-il indispensable ?** Non, il suffit que les relations soient triées. Sans index, on les trie d'abord : en mémoire si elles y tiennent, sinon par tri externe (trier des morceaux, les écrire, puis les fusionner). Un index ordonné, comme un arbre B+, fournit déjà les clés dans l'ordre. Notre index par hachage n'aide pas, car il ne conserve aucun ordre.

| Situation | Coût |
|---|---|
| Aucun index | `Nr log Nr + Ns log Ns` pour le tri, puis `Nr + Ns + R` pour la fusion |
| Index ordonnés sur B et C | `Nr + Ns + R` : le tri disparaît |
| Un seul index ordonné | seule l'autre relation est à trier |

`R` est ici le nombre de résultats. Si l'index ne contient que des positions, lire les tuples dans l'ordre des clés demande des accès directs dispersés. Trier peut alors rester plus rapide, sauf si le fichier est lui-même rangé selon la clé.

## Étape 7 : optimiseur (facultatif, non implémenté)

Un optimiseur simple parcourrait l'arbre depuis la racine. Pour chaque `JointureDoubleBoucle` dont la source droite est un `FullScanDisque`, il chercherait un index sur la colonne de jointure. S'il existe, et si le coût estimé `R` est assez inférieur à `Ng × Nd`, il remplacerait le nœud par une `JointureIndexee`.

Il faudrait pour cela que les opérateurs donnent accès à leurs sources et à leurs colonnes, et qu'un catalogue recense les index de chaque table.

## Questions de synthèse

1. **Rôle de `open()`, `next()` et `close()` ?** Préparer l'exécution, fournir les tuples un par un jusqu'à `null`, libérer les ressources.
2. **Pourquoi un filtre ou une projection ignore-t-il le stockage ?** Il n'utilise que l'interface `Operateur` de sa source. Le format du fichier reste dans `FullScanDisque` et `TableDisque`.
3. **Principe et coût de la double boucle ?** Comparer chaque tuple gauche à tous les tuples droits : `Ng × Nd` comparaisons.
4. **Appel à `next()`, décodage, chargement d'un bloc ?** L'appel est une demande du consommateur. Le décodage transforme des octets en `Tuple`. Le chargement remplit le tampon depuis le fichier. Un bloc de 100 tuples donne 1 chargement, 100 décodages et 100 appels.
5. **Pourquoi les blocs réduisent-ils les chargements ?** Une lecture rapporte plusieurs tuples, et les appels suivants sont servis par le tampon.
6. **Que représente le compteur de blocs ?** Le nombre de remplissages du tampon par l'opérateur, et non le nombre d'accès physiques au disque.
7. **Comment l'index retrouve-t-il les positions ?** Le hachage de la clé mène à sa case dans la table de hachage, qui contient la liste des numéros de tuples.
8. **Pourquoi compter la construction de l'index ?** Elle lit toute la table. Pour une petite jointure utilisée une seule fois, elle peut coûter plus que ce qu'elle fait gagner.

## Limites

- **Pas de réouverture d'une table existante :** le constructeur de `TableDisque` vide le fichier, et le nombre d'attributs n'y est pas enregistré.
- **Index figé :** il n'est pas mis à jour après un `ajouter()` et doit être reconstruit. Il n'est pas sauvegardé et doit tenir en mémoire.
- **Index non vérifié :** `JointureIndexee` suppose que l'index porte bien sur la table droite et sur la bonne colonne.
- **Écriture lente :** `ajouter()` rouvre le fichier pour chaque tuple.
- **Pas de tampon partagé :** un même tuple droit est relu à chaque fois qu'il est demandé.
- **Types :** uniquement des `int`, sans valeur `NULL`.
- **Expérience de l'étape 4 :** un seul volume de données (10 000 tuples) a été mesuré.

## Utilisation de l'IA

> **À compléter par le binôme avant le rendu** : les autres usages de l'IA, s'il y en a eu, et la proportion qu'elle représente dans l'ensemble du travail.

Avec Claude Code, à la fin du projet :

- résolution du conflit de fusion entre la lecture par blocs et la jointure indexée ;
- correction de `lireTuple()`, qui renvoyait un ancien tuple resté dans le tampon après la fusion ;
- blocs d'un seul tuple et compteur `getTuplesDroitsLus()` dans `JointureIndexee` ;
- réécriture de `Main1` en démonstration, avec les mesures de l'étape 6 et la comparaison mémoire/disque ;
- rédaction de ce README, y compris l'étude du tri fusion et de l'optimiseur.
