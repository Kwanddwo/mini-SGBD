package bd;

public class JointureDoubleBoucle implements Operateur{
	
	private Operateur opg;
	private Operateur opd;
	private int cg;
	private int cd;
	
	public JointureDoubleBoucle(Operateur opGauche,
			Operateur opDroite,
			int colonneGauche,
			int colonneDroite) {
		this.opg = opGauche;
		this.opd = opDroite;
		this.cg = colonneGauche;
		this.cd = colonneDroite;
						
	}
	

	@Override
	public Tuple next() {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public void open() {
		// TODO Auto-generated method stub
		
	}

	@Override
	public void close() {
		// TODO Auto-generated method stub
		
	}

}
