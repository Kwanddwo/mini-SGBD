# mini-SGBD

## Étape 6 — Jointure indexée

`JointureIndexee` parcourt la table gauche. Pour chaque clé, l’index de la table droite renvoie tous les numéros de tuples correspondants. Chaque numéro permet de lire directement le tuple à l’octet `numéro × nombre d’attributs × 4`. Une clé absente entraîne zéro lecture de tuple à droite. Chaque résultat contient les attributs gauches suivis des attributs droits.

Pour `Ng` tuples à gauche et `Nd` à droite, la double boucle compare `Ng × Nd` paires. La stratégie indexée lit d’abord les `Nd` tuples droits pour construire l’index en mémoire. Elle effectue ensuite `Ng` recherches par hachage et une lecture ciblée par résultat. Pour `R` résultats et des tuples de taille fixe, cela représente en moyenne un coût de l’ordre de `Nd + Ng + R`. L’index peut servir à plusieurs jointures tant que la table reste inchangée. Si les correspondances sont nombreuses ou les accès ciblés coûteux, un parcours séquentiel peut être plus rapide.
