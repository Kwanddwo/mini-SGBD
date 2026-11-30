package bd;

import java.util.Vector;

public class TableMemoire{
	
	public Vector<Tuple> valeurs;
	public int nbAtt;
	public String name;
	public static int nbTables = 0;
	
	public TableMemoire(int _nbAtt) {
		this.nbAtt = _nbAtt;
		this.valeurs = new Vector<Tuple>();
		this.name = "Table "+nbTables++;
	}
	
	public void randomize(int nbLignes) {
		for(int i = 0;i<nbLignes;i++) {
			Tuple t = new Tuple(this.nbAtt);
			for(int j = 0;j<this.nbAtt;j++) {
				t.att[j] = (int)(Math.random()*10);
			}
			this.valeurs.add(t);
		}
	}
	
	public String toString() {
		return this.name;
	}
	

}
