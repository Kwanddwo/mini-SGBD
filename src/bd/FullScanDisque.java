package bd;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.io.UncheckedIOException;

public class FullScanDisque implements Operateur {

    public TableDisque table;
    public RandomAccessFile fichier;

    public FullScanDisque(TableDisque table) {
        this.table = table;
    }

    @Override
	public void open() {
		close();
		try {
			fichier = table.ouvrirEnLecture();
		} catch (IOException e) {
			throw new UncheckedIOException("Impossible d'ouvrir la table en lecture.", e);
		}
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

	public Tuple lireTuple(long numeroTuple) {
		if (fichier == null) {
			throw new IllegalStateException("Appelle open() avant lireTuple().");
		}
		if (numeroTuple < 0) {
			throw new IllegalArgumentException("Numéro de tuple négatif");
		}

		long tailleTuple = (long) table.getNbAtt() * Integer.BYTES;
		try {
			fichier.seek(Math.multiplyExact(numeroTuple, tailleTuple));
		} catch (IOException e) {
			throw new UncheckedIOException("Impossible de positionner le fichier", e);
		}

		Tuple tuple = next();
		if (tuple == null) {
			throw new IllegalStateException("Position absente du fichier : " + numeroTuple);
		}
		return tuple;
	}

	@Override
	public Tuple next() {
		if (fichier == null) {
			throw new IllegalStateException("Appelle open() avant next().");
		}

		try {
			if (fichier.getFilePointer() == fichier.length()) {
				return null;
			}

			Tuple tuple = new Tuple(table.getNbAtt());
			for (int i = 0; i < tuple.att.length; i++) {
				tuple.att[i] = fichier.readInt();
			}
			return tuple;
		} catch (IOException e) {
			throw new UncheckedIOException("Impossible de lire un tuple complet.", e);
		}
	}
}
