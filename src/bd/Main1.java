package bd;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Exemples d'exécution et tests des opérateurs (étapes 1 à 3). */
public class Main1 {

	public static void main(String[] args) throws IOException {
		exempleFiltres();
		testerProjection();
		testerJointure();
		testerTableDisque();
		testerPlanSurDisque();
		System.out.println();
		System.out.println("Tous les tests sont passés.");
	}

	private static void exempleFiltres() {
		titre("Exemple fourni : deux filtres sur 500 tuples aléatoires");
		TableMemoire r = new TableMemoire(5);
		r.randomize(500);

		Operateur scan = new FullScanTableMemoire(r);
		Operateur filtre1 = new FiltreEgalite(scan, 2, 5);
		Operateur filtre2 = new FiltreEgalite(filtre1, 3, 4);

		System.out.println(filtre2);
		Tuple res;
		filtre2.open();
		while ((res = filtre2.next()) != null) {
			System.out.println("  " + res);
		}
		filtre2.close();
	}

	private static void testerProjection() {
		titre("Étape 1 : projection");
		TableMemoire t = table(4, new int[][] {{12, 4, 8, 25}, {7, 1, 3, 9}, {12, 5, 8, 30}});

		Operateur exemple = new Projection(new FullScanTableMemoire(t), new int[] {0, 2});
		System.out.println(exemple);
		// [12, 8] apparaît deux fois : pas de DISTINCT.
		verifier("Doublons conservés", exemple, new int[][] {{12, 8}, {7, 3}, {12, 8}});
		verifier("Ordre demandé respecté",
				new Projection(new FullScanTableMemoire(t), new int[] {3, 0}),
				new int[][] {{25, 12}, {9, 7}, {30, 12}});
		verifier("Projection d'une table vide",
				new Projection(new FullScanTableMemoire(new TableMemoire(4)), new int[] {0, 2}),
				new int[0][]);
	}

	private static void testerJointure() {
		titre("Étape 2 : jointure double boucle (gauche.A1 = droite.A0)");
		// Les lignes 10 et 20 ont chacune deux correspondances, la ligne 30 aucune.
		TableMemoire gauche = table(2, new int[][] {{10, 1}, {20, 1}, {30, 2}});
		TableMemoire droite = table(2, new int[][] {{1, 100}, {1, 200}, {3, 300}});
		TableMemoire vide = new TableMemoire(2);

		verifier("Clés répétées et sans correspondance", jointure(gauche, droite),
				new int[][] {{10, 1, 1, 100}, {10, 1, 1, 200}, {20, 1, 1, 100}, {20, 1, 1, 200}});
		verifier("Table gauche vide", jointure(vide, droite), new int[0][]);
		verifier("Table droite vide", jointure(gauche, vide), new int[0][]);
		verifier("Deux tables vides", jointure(vide, vide), new int[0][]);
	}

	private static void testerTableDisque() throws IOException {
		titre("Étape 3 : table disque");
		testerEcritureLecture("Fichier vide", new int[0][]);
		testerEcritureLecture("Un tuple", new int[][] {{10, -2}});
		testerEcritureLecture("Trois tuples", new int[][] {{10, -2}, {20, 7}, {30, 0}});
		testerRecreation();
	}

	private static void testerEcritureLecture(String nom, int[][] lignes) throws IOException {
		Path fichier = Files.createTempFile("mini-sgbd-", ".bin");
		try {
			TableDisque table = tableDisque(fichier, lignes);
			verifierTaille(fichier, lignes.length * 2L * Integer.BYTES);

			// Les petits blocs forcent plusieurs rechargements du tampon.
			for (int tailleBloc : new int[] {1, 2, 3, FullScanDisque.NB_TUPLES_PAR_BLOC_DEFAUT}) {
				Operateur scan = new FullScanDisque(table, tailleBloc);
				verifier(nom + ", blocs de " + tailleBloc, scan, lignes);
				verifier(nom + ", blocs de " + tailleBloc + ", après réouverture", scan, lignes);
			}
		} finally {
			Files.deleteIfExists(fichier);
		}
	}

	private static void testerRecreation() throws IOException {
		Path fichier = Files.createTempFile("mini-sgbd-", ".bin");
		try {
			tableDisque(fichier, new int[][] {{1, 2}, {3, 4}});
			TableDisque table = tableDisque(fichier, new int[][] {{5, 6}});
			verifier("Recréer une table efface l'ancien contenu", new FullScanDisque(table),
					new int[][] {{5, 6}});
		} finally {
			Files.deleteIfExists(fichier);
		}
	}

	private static void testerPlanSurDisque() throws IOException {
		titre("Étapes 1 à 3 : filtre, projection et jointure sur des scans disque");
		Path fichierG = Files.createTempFile("mini-sgbd-", ".bin");
		Path fichierD = Files.createTempFile("mini-sgbd-", ".bin");
		try {
			TableDisque gauche = tableDisque(fichierG, new int[][] {{10, 1}, {20, 1}, {30, 2}});
			TableDisque droite = tableDisque(fichierD, new int[][] {{1, 100}, {1, 200}, {2, 300}});

			Operateur plan = new Projection(
					new JointureDoubleBoucle(
							new FiltreEgalite(new FullScanDisque(gauche), 1, 1),
							new FullScanDisque(droite), 1, 0),
					new int[] {0, 3});
			verifier("Projection(Jointure(Filtre(scan), scan))", plan,
					new int[][] {{10, 100}, {10, 200}, {20, 100}, {20, 200}});
		} finally {
			Files.deleteIfExists(fichierG);
			Files.deleteIfExists(fichierD);
		}
	}

	// ----- Outils -----

	private static void titre(String texte) {
		System.out.println();
		System.out.println("=== " + texte + " ===");
	}

	private static Operateur jointure(TableMemoire gauche, TableMemoire droite) {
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

	private static TableDisque tableDisque(Path fichier, int[][] lignes) throws IOException {
		TableDisque t = new TableDisque(fichier.toString(), 2);
		for (int[] ligne : lignes) {
			t.ajouter(tuple(ligne));
		}
		return t;
	}

	/** Exécute l'opérateur, affiche ses tuples et les compare, dans l'ordre, à ceux attendus. */
	private static void verifier(String nom, Operateur op, int[][] attendus) {
		System.out.println(nom + " :");
		op.open();
		try {
			for (int[] attendu : attendus) {
				Tuple lu = op.next();
				if (lu == null || !Arrays.equals(attendu, lu.att)) {
					throw new AssertionError(nom + " : attendu " + Arrays.toString(attendu)
							+ ", obtenu " + lu);
				}
				System.out.println("  " + lu);
			}
			Tuple enTrop = op.next();
			if (enTrop != null) {
				throw new AssertionError(nom + " : tuple inattendu " + enTrop);
			}
		} finally {
			op.close();
		}
		System.out.println("  OK (" + attendus.length + " tuple(s))");
	}

	private static void verifierTaille(Path fichier, long attendue) throws IOException {
		if (Files.size(fichier) != attendue) {
			throw new AssertionError("Taille du fichier : attendu " + attendue
					+ " octets, obtenu " + Files.size(fichier));
		}
	}
}
