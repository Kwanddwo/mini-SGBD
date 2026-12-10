package bd;

import java.util.Collections;
import java.util.Iterator;

public class JointureIndexee implements Operateur {
    private final Operateur gauche;
    private final int colonneGauche;
    private final FullScanDisque droite;
    private final IndexHachage indexDroit;

    private Tuple tupleGauche;
    private Iterator<Long> positions;

    public JointureIndexee(Operateur gauche, int colonneGauche,
                           TableDisque tableDroite, IndexHachage indexDroit) {
        this.gauche = gauche;
        this.colonneGauche = colonneGauche;
        // Accès directs : un bloc d'un seul tuple évite de charger des voisins inutiles.
        this.droite = new FullScanDisque(tableDroite, 1);
        this.indexDroit = indexDroit;
    }

    @Override
    public void open() {
        droite.open();
        try {
            gauche.open();
        } catch (RuntimeException e) {
            droite.close();
            throw e;
        }
        positions = Collections.emptyIterator();
    }

    @Override
    public Tuple next() {
        while (!positions.hasNext()) {
            tupleGauche = gauche.next();
            if (tupleGauche == null) {
                return null;
            }
            int cle = tupleGauche.att[colonneGauche];
            positions = indexDroit.rechercher(cle).iterator();
        }

        Tuple tupleDroit = droite.lireTuple(positions.next());
        int tailleGauche = tupleGauche.att.length;
        Tuple resultat = new Tuple(tailleGauche + tupleDroit.att.length);
        System.arraycopy(tupleGauche.att, 0, resultat.att, 0, tailleGauche);
        System.arraycopy(tupleDroit.att, 0, resultat.att, tailleGauche, tupleDroit.att.length);
        return resultat;
    }

    /** Nombre de tuples de la table droite relus grâce à l'index. */
    public int getTuplesDroitsLus() {
        return droite.getTuplesDecodes();
    }

    @Override
    public void close() {
        try {
            gauche.close();
        } finally {
            droite.close();
        }
    }
}
