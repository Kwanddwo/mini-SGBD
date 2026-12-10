package bd;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Démonstration du mini-SGBD, étape par étape (1 à 6).
 *
 * Chaque résultat affiché est comparé au résultat attendu : le programme s'arrête
 * sur une AssertionError à la première différence.
 */
public class Main1 {

	// Mesures de temps : tours de chauffe (compilation par la JVM), puis tours mesurés.
	private static final int NB_TOURS_CHAUFFE = 5;
	private static final int NB_TOURS_MESURES = 11;

	public static void main(String[] args) throws IOException {
		exempleFiltres();
		etape1Projection();
		etape2JointureDoubleBoucle();
		etape3StockageDisque();
		etape4LectureParBlocs();
		etape5IndexHachage();
		etape6JointureIndexee();
		System.out.println();
		System.out.println("Toutes les vérifications sont passées.");
	}

	// ----- Point de départ -----

	private static void exempleFiltres() {
		titre("Exemple fourni : deux filtres sur 500 tuples aléatoires");
		TableMemoire r = new TableMemoire(5);
		r.randomize(500);

		Operateur plan = new FiltreEgalite(
				new FiltreEgalite(new FullScanTableMemoire(r), 2, 5), 3, 4);
		System.out.println(plan);
		for (Tuple t : executer(plan)) {
			System.out.println("  " + t);
			if (t.att[2] != 5 || t.att[3] != 4) {
				throw new AssertionError("Tuple non conforme aux filtres : " + t);
			}
		}
	}

	// ----- Étape 1 -----

	private static void etape1Projection() {
		titre("Étape 1 : projection");
		TableMemoire t = table(4, new int[][] {{12, 4, 8, 25}, {7, 1, 3, 9}, {12, 5, 8, 30}});
		afficher("Table source", t);

		Operateur exemple = new Projection(new FullScanTableMemoire(t), new int[] {0, 2});
		System.out.println(exemple);
		// [12, 8] apparaît deux fois : pas de DISTINCT.
		verifier("Attributs 0 et 2, doublons conservés", exemple,
				new int[][] {{12, 8}, {7, 3}, {12, 8}});
		verifier("Attributs 3 puis 0, ordre demandé respecté",
				new Projection(new FullScanTableMemoire(t), new int[] {3, 0}),
				new int[][] {{25, 12}, {9, 7}, {30, 12}});
		verifier("Table vide",
				new Projection(new FullScanTableMemoire(new TableMemoire(4)), new int[] {0, 2}),
				new int[0][]);
	}

	// ----- Étape 2 -----

	private static void etape2JointureDoubleBoucle() {
		titre("Étape 2 : jointure par double boucle (gauche.A1 = droite.A0)");
		// Les lignes 10 et 20 ont chacune deux correspondances, la ligne 30 aucune.
		TableMemoire gauche = table(2, new int[][] {{10, 1}, {20, 1}, {30, 2}});
		TableMemoire droite = table(2, new int[][] {{1, 100}, {1, 200}, {3, 300}});
		TableMemoire vide = new TableMemoire(2);
		afficher("Table gauche", gauche);
		afficher("Table droite", droite);

		verifier("Clés répétées et sans correspondance", doubleBoucle(gauche, droite),
				new int[][] {{10, 1, 1, 100}, {10, 1, 1, 200}, {20, 1, 1, 100}, {20, 1, 1, 200}});
		verifier("Table gauche vide", doubleBoucle(vide, droite), new int[0][]);
		verifier("Table droite vide", doubleBoucle(gauche, vide), new int[0][]);
		verifier("Deux tables vides", doubleBoucle(vide, vide), new int[0][]);

		System.out.println("Coût : la table droite est relue pour chaque tuple gauche,"
				+ " soit Ng × Nd comparaisons (ici 3 × 3 = 9).");
	}

	// ----- Étape 3 -----

	private static void etape3StockageDisque() throws IOException {
		titre("Étape 3 : stockage disque et parcours séquentiel");
		System.out.println("Format : entiers de 4 octets, tuples contigus, offset(i) = i × nbAtt × 4");
		testerEcritureLecture("Fichier vide", new int[0][]);
		testerEcritureLecture("Un tuple", new int[][] {{10, -2}});
		testerEcritureLecture("Trois tuples", new int[][] {{10, -2}, {20, 7}, {30, 0}});
		testerRecreation();
		testerMemePlanMemoireEtDisque();
	}

	private static void testerEcritureLecture(String nom, int[][] lignes) throws IOException {
		Path fichier = fichierTemporaire();
		try {
			TableDisque table = tableDisque(fichier, 2, lignes);
			verifierEgal(nom + ", taille du fichier (octets)",
					lignes.length * 2L * Integer.BYTES, Files.size(fichier));

			// Les petits blocs forcent plusieurs rechargements du tampon.
			for (int tailleBloc : new int[] {1, 2, FullScanDisque.NB_TUPLES_PAR_BLOC_DEFAUT}) {
				Operateur scan = new FullScanDisque(table, tailleBloc);
				verifier(nom + ", blocs de " + tailleBloc, scan, lignes);
				verifier(nom + ", blocs de " + tailleBloc + ", après réouverture", scan, lignes);
			}
		} finally {
			Files.deleteIfExists(fichier);
		}
	}

	private static void testerRecreation() throws IOException {
		Path fichier = fichierTemporaire();
		try {
			tableDisque(fichier, 2, new int[][] {{1, 2}, {3, 4}});
			TableDisque table = tableDisque(fichier, 2, new int[][] {{5, 6}});
			verifier("Recréer une table efface l'ancien contenu", new FullScanDisque(table),
					new int[][] {{5, 6}});
		} finally {
			Files.deleteIfExists(fichier);
		}
	}

	/** Filtre, jointure et projection ne savent pas d'où viennent leurs tuples. */
	private static void testerMemePlanMemoireEtDisque() throws IOException {
		int[][] lignesG = {{10, 1}, {20, 1}, {30, 2}};
		int[][] lignesD = {{1, 100}, {1, 200}, {2, 300}};
		int[][] attendus = {{10, 100}, {10, 200}, {20, 100}, {20, 200}};
		Path fichierG = fichierTemporaire();
		Path fichierD = fichierTemporaire();
		try {
			verifier("Projection(Jointure(Filtre(scan), scan)) en mémoire",
					planCompose(new FullScanTableMemoire(table(2, lignesG)),
							new FullScanTableMemoire(table(2, lignesD))),
					attendus);
			verifier("Le même plan sur disque",
					planCompose(new FullScanDisque(tableDisque(fichierG, 2, lignesG)),
							new FullScanDisque(tableDisque(fichierD, 2, lignesD))),
					attendus);
		} finally {
			Files.deleteIfExists(fichierG);
			Files.deleteIfExists(fichierD);
		}
	}

	private static Operateur planCompose(Operateur scanGauche, Operateur scanDroite) {
		return new Projection(
				new JointureDoubleBoucle(new FiltreEgalite(scanGauche, 1, 1), scanDroite, 1, 0),
				new int[] {0, 3});
	}

	// ----- Étape 4 -----

	private static void etape4LectureParBlocs() throws IOException {
		titre("Étape 4 : influence de la taille des blocs");
		MainExperience.main(new String[0]);
		System.out.println("Le nombre de tuples décodés ne change pas ; le nombre de chargements vaut"
				+ " ⌈tuples / taille du bloc⌉.");
		System.out.println("Chaque chargement a un coût fixe (appel système) : moins de blocs,"
				+ " moins de temps, jusqu'à ce que le décodage domine.");
		comparerMemoireEtDisque();
	}

	/** Même parcours complet depuis une table en mémoire, puis depuis un fichier. */
	private static void comparerMemoireEtDisque() throws IOException {
		TableMemoire memoire = new TableMemoire(5);
		memoire.randomize(10_000);
		Path fichier = fichierTemporaire();
		try {
			TableDisque disque = new TableDisque(fichier.toString(), 5);
			for (Tuple t : executer(new FullScanTableMemoire(memoire))) {
				disque.ajouter(t);
			}
			Operateur[] scans = {new FullScanTableMemoire(memoire),
					new FullScanDisque(disque, 500), new FullScanDisque(disque, 1)};
			String[] noms = {"en mémoire", "sur disque, blocs de 500", "sur disque, blocs de 1"};
			long[][] durees = new long[scans.length][NB_TOURS_MESURES];
			for (int tour = -NB_TOURS_CHAUFFE; tour < NB_TOURS_MESURES; tour++) {
				for (int i = 0; i < scans.length; i++) {
					long debut = System.nanoTime();
					consommer(scans[i]);
					if (tour >= 0) {
						durees[i][tour] = System.nanoTime() - debut;
					}
				}
			}
			System.out.println("Parcours de 10 000 tuples selon le stockage :");
			for (int i = 0; i < scans.length; i++) {
				System.out.printf("  %-25s : %.3f ms%n", noms[i], medianeMs(durees[i]));
			}
			System.out.println("Le fichier est servi par le cache du système, et Vector prend un verrou"
					+ " à chaque accès : la mémoire ne gagne pas forcément.");
		} finally {
			Files.deleteIfExists(fichier);
		}
	}

	// ----- Étape 5 -----

	private static void etape5IndexHachage() throws IOException {
		titre("Étape 5 : index par hachage (clé -> numéros de tuples)");
		Path fichier = fichierTemporaire();
		Path fichierVide = fichierTemporaire();
		try {
			// Exemple du sujet : la clé 12 se trouve aux positions 0, 4 et 9.
			int[][] lignes = {{12, 100}, {7, 101}, {3, 102}, {7, 103}, {12, 104},
					{5, 105}, {8, 106}, {3, 107}, {1, 108}, {12, 109}};
			TableDisque table = tableDisque(fichier, 2, lignes);
			IndexHachage index = new IndexHachage(table, 0);

			verifierEgal("Clé 12, présente plusieurs fois", List.of(0L, 4L, 9L), index.rechercher(12));
			verifierEgal("Clé 5, présente une fois", List.of(5L), index.rechercher(5));
			verifierEgal("Clé 99, absente", List.of(), index.rechercher(99));
			verifierEgal("Table vide", List.of(),
					new IndexHachage(tableDisque(fichierVide, 2, new int[0][]), 0).rechercher(12));

			// Même recherche (A0 = 12) par parcours complet, puis par l'index.
			FullScanDisque complet = new FullScanDisque(table);
			verifier("Recherche A0 = 12 par parcours et filtre", new FiltreEgalite(complet, 0, 12),
					new int[][] {{12, 100}, {12, 104}, {12, 109}});

			FullScanDisque direct = new FullScanDisque(table, 1);
			direct.open();
			System.out.println("Recherche A0 = 12 par l'index :");
			for (long position : index.rechercher(12)) {
				Tuple t = direct.lireTuple(position);
				System.out.println("  position " + position + " -> " + Arrays.toString(t.att));
				verifierTuple("Accès direct", lignes[(int) position], t);
			}
			direct.close();
			verifierEgal("Tuples lus par le parcours", 10, complet.getTuplesDecodes());
			verifierEgal("Tuples lus par l'index", 3, direct.getTuplesDecodes());

			testerAccesDirectAvecTampon(table, lignes);
		} finally {
			Files.deleteIfExists(fichier);
			Files.deleteIfExists(fichierVide);
		}
	}

	/** Un accès direct ne doit pas renvoyer un tuple resté dans le tampon. */
	private static void testerAccesDirectAvecTampon(TableDisque table, int[][] lignes) {
		FullScanDisque scan = new FullScanDisque(table, 4);
		scan.open();
		verifierTuple("Parcours", lignes[0], scan.next());
		verifierTuple("Accès direct en avant", lignes[9], scan.lireTuple(9));
		verifierTuple("Accès direct en arrière", lignes[2], scan.lireTuple(2));
		verifierTuple("Reprise du parcours", lignes[3], scan.next());
		scan.close();
		System.out.println("Accès directs mêlés à un parcours par blocs : OK");
	}

	// ----- Étape 6 -----

	private static void etape6JointureIndexee() throws IOException {
		titre("Étape 6 : jointure indexée (gauche.A1 = droite.A0)");
		int[][] gauche = {{10, 12}, {20, 99}, {30, 12}};
		int[][] droite = {{12, 100}, {7, 200}, {12, 300}};
		int[][] vide = new int[0][];
		testerJointureIndexee("Clés répétées et absente", gauche, droite,
				new int[][] {{10, 12, 12, 100}, {10, 12, 12, 300}, {30, 12, 12, 100}, {30, 12, 12, 300}});
		testerJointureIndexee("Table gauche vide", vide, droite, vide);
		testerJointureIndexee("Table droite vide", gauche, vide, vide);
		testerJointureIndexee("Deux tables vides", vide, vide, vide);

		System.out.println();
		System.out.println("Comparaison des deux stratégies, tables sur disque (temps médians de "
				+ NB_TOURS_MESURES + " exécutions) :");
		System.out.printf("%-26s | %5s | %5s | %9s | %23s | %13s | %37s%n", "", "", "", "",
				"Tuples droits lus", "Double boucle", "Indexée (ms)");
		System.out.printf("%-26s | %5s | %5s | %9s | %13s | %7s | %13s | %12s | %9s | %10s%n",
				"Cas", "Ng", "Nd", "Résultats", "Double boucle", "Indexée", "(ms)",
				"Construction", "Jointure", "Total");
		comparerJointures("Peu de correspondances", 500, 2000, 2000);
		comparerJointures("Un seul tuple à gauche", 1, 2000, 2000);
		comparerJointures("Tout correspond", 100, 2000, 1);

		System.out.println("« Indexée » compte les Nd lectures de construction de l'index,"
				+ " puis une lecture par résultat.");
		System.out.println("Double boucle : Ng × Nd lectures. Indexée : Nd + R lectures et Ng recherches"
				+ " dans l'index.");
		System.out.println("L'index est donc rentable si Ng est grand et R petit. Avec un seul tuple gauche,"
				+ " sa construction coûte déjà un parcours ;");
		System.out.println("si tout correspond, R = Ng × Nd et les accès directs, un par un,"
				+ " remplacent des lectures par blocs.");
	}

	private static void testerJointureIndexee(String nom, int[][] lignesG, int[][] lignesD,
			int[][] attendus) throws IOException {
		Path fichier = fichierTemporaire();
		try {
			TableDisque droite = tableDisque(fichier, 2, lignesD);
			TableMemoire gauche = table(2, lignesG);
			verifier(nom + ", jointure indexée",
					new JointureIndexee(new FullScanTableMemoire(gauche), 1, droite,
							new IndexHachage(droite, 0)),
					attendus);
			verifier(nom + ", double boucle",
					new JointureDoubleBoucle(new FullScanTableMemoire(gauche),
							new FullScanDisque(droite), 1, 0),
					attendus);
		} finally {
			Files.deleteIfExists(fichier);
		}
	}

	/** Les clés valent i % nbCles : peu de clés distinctes donnent beaucoup de correspondances. */
	private static void comparerJointures(String nom, int ng, int nd, int nbCles) throws IOException {
		int[][] lignesG = new int[ng][];
		for (int i = 0; i < ng; i++) {
			lignesG[i] = new int[] {i, i % nbCles};
		}
		int[][] lignesD = new int[nd][];
		for (int i = 0; i < nd; i++) {
			lignesD[i] = new int[] {i % nbCles, i};
		}

		Path fichierG = fichierTemporaire();
		Path fichierD = fichierTemporaire();
		try {
			TableDisque gauche = tableDisque(fichierG, 2, lignesG);
			TableDisque droite = tableDisque(fichierD, 2, lignesD);

			// Les deux stratégies doivent produire les mêmes tuples, dans le même ordre.
			FullScanDisque scanDroit = new FullScanDisque(droite);
			List<Tuple> attendus = executer(
					new JointureDoubleBoucle(new FullScanDisque(gauche), scanDroit, 1, 0));
			JointureIndexee indexee = new JointureIndexee(
					new FullScanDisque(gauche), 1, droite, new IndexHachage(droite, 0));
			List<Tuple> obtenus = executer(indexee);
			int nbResultats = attendus.size();
			exigerEgal(nom + ", nombre de résultats", nbResultats, obtenus.size());
			for (int i = 0; i < nbResultats; i++) {
				verifierTuple(nom, attendus.get(i).att, obtenus.get(i));
			}
			exigerEgal(nom + ", lectures double boucle", ng * nd, scanDroit.getTuplesDecodes());
			exigerEgal(nom + ", lectures indexées", nbResultats, indexee.getTuplesDroitsLus());

			// Les stratégies alternent à chaque tour pour subir les mêmes perturbations.
			long[] tempsBoucle = new long[NB_TOURS_MESURES];
			long[] tempsConstruction = new long[NB_TOURS_MESURES];
			long[] tempsIndexee = new long[NB_TOURS_MESURES];
			long[] tempsTotal = new long[NB_TOURS_MESURES];
			for (int tour = -NB_TOURS_CHAUFFE; tour < NB_TOURS_MESURES; tour++) {
				long t0 = System.nanoTime();
				consommer(new JointureDoubleBoucle(
						new FullScanDisque(gauche), new FullScanDisque(droite), 1, 0));
				long t1 = System.nanoTime();
				IndexHachage index = new IndexHachage(droite, 0);
				long t2 = System.nanoTime();
				consommer(new JointureIndexee(new FullScanDisque(gauche), 1, droite, index));
				long t3 = System.nanoTime();
				if (tour >= 0) {
					tempsBoucle[tour] = t1 - t0;
					tempsConstruction[tour] = t2 - t1;
					tempsIndexee[tour] = t3 - t2;
					tempsTotal[tour] = t3 - t1;
				}
			}

			System.out.printf("%-26s | %5d | %5d | %9d | %13d | %7d | %13.3f | %12.3f | %9.3f | %10.3f%n",
					nom, ng, nd, nbResultats, scanDroit.getTuplesDecodes(),
					nd + indexee.getTuplesDroitsLus(), medianeMs(tempsBoucle),
					medianeMs(tempsConstruction), medianeMs(tempsIndexee), medianeMs(tempsTotal));
		} finally {
			Files.deleteIfExists(fichierG);
			Files.deleteIfExists(fichierD);
		}
	}

	// ----- Construction des données -----

	private static Operateur doubleBoucle(TableMemoire gauche, TableMemoire droite) {
		return new JointureDoubleBoucle(
				new FullScanTableMemoire(gauche), new FullScanTableMemoire(droite), 1, 0);
	}

	private static Tuple tuple(int... valeurs) {
		Tuple t = new Tuple(valeurs.length);
		t.att = valeurs.clone();
		return t;
	}

	private static TableMemoire table(int nbAtt, int[][] lignes) {
		TableMemoire t = new TableMemoire(nbAtt);
		for (int[] ligne : lignes) {
			t.valeurs.add(tuple(ligne));
		}
		return t;
	}

	private static TableDisque tableDisque(Path fichier, int nbAtt, int[][] lignes) throws IOException {
		TableDisque t = new TableDisque(fichier.toString(), nbAtt);
		for (int[] ligne : lignes) {
			t.ajouter(tuple(ligne));
		}
		return t;
	}

	private static Path fichierTemporaire() throws IOException {
		return Files.createTempFile("mini-sgbd-", ".bin");
	}

	// ----- Exécution et vérifications -----

	private static List<Tuple> executer(Operateur op) {
		List<Tuple> resultat = new ArrayList<>();
		op.open();
		try {
			Tuple t;
			while ((t = op.next()) != null) {
				resultat.add(t);
			}
		} finally {
			op.close();
		}
		return resultat;
	}

	/** Parcourt tout le flux sans conserver les tuples (mesures de temps). */
	private static void consommer(Operateur op) {
		op.open();
		while (op.next() != null) {
			// Rien à faire du tuple.
		}
		op.close();
	}

	private static double medianeMs(long[] durees) {
		long[] triees = durees.clone();
		Arrays.sort(triees);
		return triees[triees.length / 2] / 1e6;
	}

	private static void titre(String texte) {
		System.out.println();
		System.out.println("=== " + texte + " ===");
	}

	private static void afficher(String nom, TableMemoire table) {
		System.out.println(nom + " :");
		for (Tuple t : executer(new FullScanTableMemoire(table))) {
			System.out.println("  " + Arrays.toString(t.att));
		}
	}

	/** Exécute l'opérateur, puis compare ses tuples, dans l'ordre, à ceux attendus. */
	private static void verifier(String nom, Operateur op, int[][] attendus) {
		List<Tuple> obtenus = executer(op);
		int[][] lignes = new int[obtenus.size()][];
		for (int i = 0; i < lignes.length; i++) {
			lignes[i] = obtenus.get(i).att;
		}
		verifierEgal(nom, Arrays.deepToString(attendus), Arrays.deepToString(lignes));
	}

	private static void verifierTuple(String nom, int[] attendu, Tuple obtenu) {
		if (obtenu == null || !Arrays.equals(attendu, obtenu.att)) {
			throw new AssertionError(nom + " : attendu " + Arrays.toString(attendu)
					+ ", obtenu " + obtenu);
		}
	}

	private static void verifierEgal(String nom, Object attendu, Object obtenu) {
		exigerEgal(nom, attendu, obtenu);
		System.out.println(nom + " : " + obtenu + "  OK");
	}

	private static void exigerEgal(String nom, Object attendu, Object obtenu) {
		if (!attendu.equals(obtenu)) {
			throw new AssertionError(nom + " : attendu " + attendu + ", obtenu " + obtenu);
		}
	}
}
