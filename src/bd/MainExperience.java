package bd;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * Étape 4.3 : influence de la taille des blocs sur un parcours séquentiel complet.
 */
public class MainExperience {

	private static final int NB_TUPLES = 10_000;
	private static final int NB_ATT = 5;
	private static final int[] TAILLES_BLOC = {1, 10, 100, 500};

	// Tours non mesurés, pour que la JVM ait compilé le code avant les mesures.
	private static final int NB_TOURS_CHAUFFE = 20;
	private static final int NB_TOURS_MESURES = 51;

	public static void main(String[] args) throws IOException {
		Path fichier = Files.createTempFile("mini-sgbd-experience-", ".bin");
		try {
			TableDisque table = creerTable(fichier);
			System.out.println("Table : " + NB_TUPLES + " tuples de " + NB_ATT + " attributs ("
					+ Files.size(fichier) + " octets)");
			System.out.println("Temps : médiane de " + NB_TOURS_MESURES + " parcours complets");
			System.out.println();

			// Les tailles alternent à chaque tour : une perturbation passagère de la
			// machine ne pénalise pas une seule configuration.
			long[][] durees = new long[TAILLES_BLOC.length][NB_TOURS_MESURES];
			FullScanDisque[] scans = new FullScanDisque[TAILLES_BLOC.length];
			for (int tour = -NB_TOURS_CHAUFFE; tour < NB_TOURS_MESURES; tour++) {
				for (int i = 0; i < TAILLES_BLOC.length; i++) {
					// Nouveau scan à chaque parcours : ses compteurs partent de zéro.
					scans[i] = new FullScanDisque(table, TAILLES_BLOC[i]);
					long duree = mesurerParcours(scans[i]);
					if (tour >= 0) {
						durees[i][tour] = duree;
					}
				}
			}

			System.out.printf("%12s | %13s | %15s | %13s | %14s | %10s%n", "Tuples/bloc",
					"Appels next()", "Tuples décodés", "Blocs chargés", "Blocs attendus", "Temps (ms)");
			for (int i = 0; i < TAILLES_BLOC.length; i++) {
				System.out.printf("%12d | %13d | %15d | %13d | %14d | %10.3f%n", TAILLES_BLOC[i],
						scans[i].getAppelsNext(), scans[i].getTuplesDecodes(),
						scans[i].getBlocsCharges(), blocsAttendus(TAILLES_BLOC[i]),
						mediane(durees[i]) / 1e6);
			}

			for (int i = 0; i < TAILLES_BLOC.length; i++) {
				verifierCompteurs(scans[i], TAILLES_BLOC[i]);
			}
			System.out.println();
			System.out.println("Compteurs conformes aux valeurs attendues.");
		} finally {
			Files.deleteIfExists(fichier);
		}
	}

	private static TableDisque creerTable(Path fichier) throws IOException {
		TableMemoire donnees = new TableMemoire(NB_ATT);
		donnees.randomize(NB_TUPLES);

		TableDisque table = new TableDisque(fichier.toString(), NB_ATT);
		Operateur source = new FullScanTableMemoire(donnees);
		source.open();
		Tuple t;
		while ((t = source.next()) != null) {
			table.ajouter(t);
		}
		source.close();
		return table;
	}

	/** Durée en nanosecondes d'un parcours complet, ouverture et fermeture comprises. */
	private static long mesurerParcours(Operateur scan) {
		long debut = System.nanoTime();
		scan.open();
		while (scan.next() != null) {
			// On consomme tout le flux sans rien faire des tuples.
		}
		scan.close();
		return System.nanoTime() - debut;
	}

	/** Partie entière supérieure de NB_TUPLES / tailleBloc. */
	private static int blocsAttendus(int tailleBloc) {
		return (NB_TUPLES + tailleBloc - 1) / tailleBloc;
	}

	private static long mediane(long[] valeurs) {
		long[] triees = valeurs.clone();
		Arrays.sort(triees);
		return triees[triees.length / 2];
	}

	private static void verifierCompteurs(FullScanDisque scan, int tailleBloc) {
		// Un appel de plus que de tuples : le dernier renvoie null.
		verifier("appels à next()", tailleBloc, NB_TUPLES + 1, scan.getAppelsNext());
		verifier("tuples décodés", tailleBloc, NB_TUPLES, scan.getTuplesDecodes());
		verifier("blocs chargés", tailleBloc, blocsAttendus(tailleBloc), scan.getBlocsCharges());
	}

	private static void verifier(String compteur, int tailleBloc, int attendu, int obtenu) {
		if (attendu != obtenu) {
			throw new AssertionError("Blocs de " + tailleBloc + " - " + compteur
					+ " : attendu " + attendu + ", obtenu " + obtenu);
		}
	}
}
