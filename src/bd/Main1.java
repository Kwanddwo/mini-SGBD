package bd;

public class Main1 {

	public static void main(String[] args) {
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

}
