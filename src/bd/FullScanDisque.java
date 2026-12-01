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