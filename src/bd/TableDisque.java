package bd;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;

public class TableDisque {

    public File fichier;
    public int nbAtt;

    /** Crée une table vide : si le fichier existe déjà, son contenu est effacé. */
    public TableDisque(String chemin, int nbAtt) throws IOException {
        if (nbAtt <= 0) {
            throw new IllegalArgumentException("Le nombre d'attributs doit être positif.");
        }

        this.fichier = new File(chemin);
        this.nbAtt = nbAtt;
        try (RandomAccessFile f = new RandomAccessFile(this.fichier, "rw")) {
            f.setLength(0);
        }
    }

	public void ajouter(Tuple t) throws IOException {
		if (t.att.length != nbAtt) {
			throw new IllegalArgumentException("Le tuple doit contenir " + nbAtt + " attributs.");
		}

		try (RandomAccessFile sortie = new RandomAccessFile(fichier, "rw")) {
			sortie.seek(sortie.length());

			for (int valeur : t.att) {
				sortie.writeInt(valeur);
			}
		}
	}

	public int getNbAtt() {
    	return nbAtt;
	}

	public RandomAccessFile ouvrirEnLecture() throws IOException {
    	return new RandomAccessFile(fichier, "r");
	}
}