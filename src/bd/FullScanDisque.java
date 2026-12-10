package bd;

import java.io.EOFException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;

public class FullScanDisque implements Operateur {

	public static final int NB_TUPLES_PAR_BLOC_DEFAUT = 64;

	public TableDisque table;
	public RandomAccessFile fichier;

	private int appelsNext;
	private int tuplesDecodes;
	private int blocsCharges;

	private final int nbTuplesParBloc;
	private final int tailleTuple;
	private final byte[] bloc;
	private final ByteBuffer tampon;

	public FullScanDisque(TableDisque table) {
		this(table, NB_TUPLES_PAR_BLOC_DEFAUT);
	}

	public FullScanDisque(TableDisque table, int nbTuplesParBloc) {
		this.appelsNext = this.tuplesDecodes = this.blocsCharges = 0;

		if (nbTuplesParBloc <= 0) {
			throw new IllegalArgumentException("Le nombre de tuples par bloc doit être positif.");
		}

		this.table = table;
		this.nbTuplesParBloc = nbTuplesParBloc;
		this.tailleTuple = table.getNbAtt() * Integer.BYTES;

		long tailleBloc = (long) nbTuplesParBloc * tailleTuple;
		if (tailleBloc > Integer.MAX_VALUE - 8) {
			throw new IllegalArgumentException("Bloc trop grand : " + tailleBloc + " octets.");
		}

		this.bloc = new byte[(int) tailleBloc];
		this.tampon = ByteBuffer.wrap(bloc); // big-endian, comme writeInt
		this.tampon.limit(0);
	}

	@Override
	public void open() {
		close();
		try {
			fichier = table.ouvrirEnLecture();
		} catch (IOException e) {
			throw new UncheckedIOException("Impossible d'ouvrir la table en lecture.", e);
		}
		tampon.limit(0); // tampon vide : le prochain next() lit un bloc
	}

	@Override
	public void close() {
		if (fichier == null) {
			return;
		}

		try {
			fichier.close();
		} catch (IOException e) {
			throw new UncheckedIOException("Impossible de fermer le fichier.", e);
		} finally {
			fichier = null;
		}
	}

	/** Accès direct : renvoie le tuple numéro i, situé à l'octet i × nbAtt × 4. */
	public Tuple lireTuple(long numeroTuple) {
		if (fichier == null) {
			throw new IllegalStateException("Appelle open() avant lireTuple().");
		}
		if (numeroTuple < 0) {
			throw new IllegalArgumentException("Numéro de tuple négatif");
		}

		try {
			fichier.seek(Math.multiplyExact(numeroTuple, (long) tailleTuple));
		} catch (IOException e) {
			throw new UncheckedIOException("Impossible de positionner le fichier", e);
		}
		tampon.limit(0); // le tampon correspond à l'ancienne position : on le vide

		Tuple tuple = next();
		if (tuple == null) {
			throw new IllegalStateException("Position absente du fichier : " + numeroTuple);
		}
		return tuple;
	}

	@Override
	public Tuple next() {
		appelsNext++;
		if (fichier == null) {
			throw new IllegalStateException("Appelle open() avant next().");
		}

		try {
			if (!tampon.hasRemaining()) {
				int lus = lireBloc();
				if (lus == 0) {
					return null;
				}
				if (lus % tailleTuple != 0) {
					throw new EOFException("Fichier tronqué : tuple incomplet.");
				}

				blocsCharges++;

				tampon.clear().limit(lus);
			}

			Tuple tuple = new Tuple(table.getNbAtt());
			for (int i = 0; i < tuple.att.length; i++) {
				tuple.att[i] = tampon.getInt();
			}
			tuplesDecodes++;
			return tuple;
		} catch (IOException e) {
			throw new UncheckedIOException("Impossible de lire un tuple complet.", e);
		}
	}

	private int lireBloc() throws IOException {
		int total = 0;
		while (total < bloc.length) {
			int n = fichier.read(bloc, total, bloc.length - total);
			if (n == -1) {
				break;
			}
			total += n;
		}
		return total;
	}

	public int getNbTuplesParBloc() {
		return nbTuplesParBloc;
	}

	public int getAppelsNext() {
		return appelsNext;
	}

	public int getTuplesDecodes() {
		return tuplesDecodes;
	}

	public int getBlocsCharges() {
		return blocsCharges;
	}
}
