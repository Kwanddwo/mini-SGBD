package bd;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class IndexHachage {
    private final Map<Integer, List<Long>> index = new HashMap<>();

    public IndexHachage(TableDisque table, int colonne) {
        if (colonne < 0 || colonne >= table.getNbAtt()) {
            throw new IllegalArgumentException("Colonne hors limites : " + colonne);
        }

        Operateur scan = new FullScanDisque(table);
        scan.open();
        try {
            long numeroTuple = 0;
            Tuple tuple;

            while ((tuple = scan.next()) != null) {
                int cle = tuple.att[colonne];
                index.computeIfAbsent(cle, valeur -> new ArrayList<>()).add(numeroTuple);
                numeroTuple++;
            }
        } finally {
            scan.close();
        }
    }

    public List<Long> rechercher(int cle) {
        List<Long> positions = index.get(cle);
        if (positions == null) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(positions);
    }
}