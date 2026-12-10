package bd;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

public class Main1 {

	public static void main(String[] args) throws IOException {
		// Création des données
		TableMemoire r = new TableMemoire(5);
		r.randomize(500);
		Tuple res = null; // Utile pour obtenir le résultat plus bas

		
		// Construction de la requête req

		FullScanTableMemoire t = new FullScanTableMemoire(r);
		FiltreEgalite f = new FiltreEgalite(t, 2, 5);
		FiltreEgalite g = new FiltreEgalite(f, 3, 4);
		Operateur req = g;

		
		// Execution de la requête
		System.out.println(req.toString());
		req.open();
		while((res = req.next())!=null) {
			System.out.println(res);
		}
		req.close();
		
		// Exécution de la requête FullScan de toute la table
		req = t; // Définition de la requête
		// Exécution
		System.out.println(req.toString());
		req.open();
		while((res = req.next())!=null) {
			System.out.println(res);
		}
		req.close();

		// Jointure sur la deuxième colonne de gauche et la première de droite.
		TableMemoire gauche = new TableMemoire(2);
		ajouterLigne(gauche, 10, 1);
		ajouterLigne(gauche, 20, 1);
		ajouterLigne(gauche, 30, 2);

		TableMemoire droite = new TableMemoire(2);
		ajouterLigne(droite, 1, 100);
		ajouterLigne(droite, 1, 200);

		Operateur jointure = new JointureDoubleBoucle(
				new FullScanTableMemoire(gauche), new FullScanTableMemoire(droite), 1, 0);
		System.out.println("Test de jointure (gauche.A1 = droite.A0)");
		int nbResultats = 0;
		jointure.open();
		while ((res = jointure.next()) != null) {
			System.out.println(res);
			nbResultats++;
		}
		jointure.close();
		// Les lignes 10 et 20 ont chacune deux correspondances. La ligne 30 en a zéro.
		System.out.println(nbResultats + " tuples obtenus, 4 attendus.");

		TableMemoire gaucheVide = new TableMemoire(2);
		TableMemoire droiteVide = new TableMemoire(2);
		verifierJointureVide("Table gauche vide", gaucheVide, droite);
		verifierJointureVide("Table droite vide", gauche, droiteVide);
		verifierJointureVide("Deux tables vides", gaucheVide, droiteVide);

		testerTableDisque("Table vide", new int[0][2]);
		testerTableDisque("Un tuple", new int[][] {{10, -2}});
		testerTableDisque("Trois tuples", new int[][] {{10, -2}, {20, 7}, {30, 0}});
	}

	private static void verifierJointureVide(String cas, TableMemoire gauche, TableMemoire droite) {
		Operateur jointure = new JointureDoubleBoucle(
				new FullScanTableMemoire(gauche), new FullScanTableMemoire(droite), 1, 0);
		jointure.open();
		try {
			Tuple resultat = jointure.next();
			if (resultat != null) {
				throw new AssertionError(cas + " a produit un tuple inattendu : " + resultat);
			}
		} finally {
			jointure.close();
		}
		System.out.println(cas + " (0 tuple obtenu).");
	}

	private static void ajouterLigne(TableMemoire table, int a0, int a1) {
		Tuple ligne = new Tuple(2);
		ligne.att[0] = a0;
		ligne.att[1] = a1;
		table.valeurs.add(ligne);
	}

	private static void testerTableDisque(String nom, int[][] lignes) throws IOException {
		Path fichier = Files.createTempFile("mini-sgbd-", ".bin");
		try {
			int nbAtt = 2;
			TableDisque table = new TableDisque(fichier.toString(), nbAtt);
			for (int[] valeurs : lignes) {
				Tuple tuple = new Tuple(nbAtt);
				tuple.att[0] = valeurs[0];
				tuple.att[1] = valeurs[1];
				table.ajouter(tuple);
			}

			long tailleAttendue = (long) lignes.length * nbAtt * Integer.BYTES;
			if (Files.size(fichier) != tailleAttendue) {
				throw new AssertionError(nom + " - taille du fichier incorrecte");
			}

			Operateur scan = new FullScanDisque(table);
			verifierParcours(scan, lignes);
			verifierParcours(scan, lignes);

			// Blocs plus petits que la table : force plusieurs rechargements du tampon.
			for (int nbTuplesParBloc : new int[] {1, 2, 3}) {
				Operateur scanBloc = new FullScanDisque(table, nbTuplesParBloc);
				verifierParcours(scanBloc, lignes);
				verifierParcours(scanBloc, lignes);
			}
			System.out.println(nom + " OK (deux parcours, blocs de 1, 2, 3 et "
					+ FullScanDisque.NB_TUPLES_PAR_BLOC_DEFAUT + " tuples).");
		} finally {
			Files.deleteIfExists(fichier);
		}
	}

	private static void verifierParcours(Operateur scan, int[][] lignes) {
		scan.open();
		try {
			for (int[] attendu : lignes) {
				Tuple lu = scan.next();
				if (lu == null || !Arrays.equals(attendu, lu.att)) {
					throw new AssertionError("Tuple attendu " + Arrays.toString(attendu)
							+ ", obtenu " + lu);
				}
			}
			if (scan.next() != null) {
				throw new AssertionError("Tuple supplémentaire en fin de parcours");
			}
		} finally {
			scan.close();
		}
	}

}
