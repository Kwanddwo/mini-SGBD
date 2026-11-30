package bd;

public class FullScanTableMemoire implements Operateur{
	
	private TableMemoire r;
	private int position;
	
	public FullScanTableMemoire(TableMemoire _r) {
		this.r = _r;
	}
	
	public void open() {
		this.position = 0;
	}
	
	public Tuple next() {
		if(this.position < this.r.valeurs.size())
			return this.r.valeurs.elementAt(this.position++);
		else
			return null;
	}

	public void close() {
		
	}
	
	public String toString() {
		return "FullScan("+this.r.toString()+")";
	}
	
}
