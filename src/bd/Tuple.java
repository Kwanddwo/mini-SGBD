package bd;

public class Tuple {
	
	public int[] att;
	
	public Tuple(int nbAtt) {
		this.att = new int[nbAtt];
	}
	
	public String toString() {
		String s="";
		for(int i=0;i<this.att.length;i++) {
			s+="A"+i+" : "+this.att[i]+" ";
		}
		return s;
	}

}
