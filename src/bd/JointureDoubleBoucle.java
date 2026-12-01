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

	Tuple eg;
	Tuple ed;
	Tuple res;
	

	@Override
	public Tuple next() {
		// TODO Auto-generated method stub
		
		while(eg!=null){
			while((ed=opd.next())!=null){
				
				if(eg.att[cg]==ed.att[cd]){
					res=new Tuple(eg.att.length+ed.att.length);
					int i;
					for(i=0; i<eg.att.length; i++){
						res.att[i]=eg.att[i];
					}
					for(int j=0; j<ed.att.length; j++){
						res.att[i]=ed.att[j];
						i++;
					}

					return res;
				}
			}

			
			eg=opg.next();
			opd.close();
			opd.open();
			
		}
		return null;
	}

	@Override
	public void open() {
		// TODO Auto-generated method stub
		this.opg.open();
		this.opd.open();

		eg=opg.next();
	}

	@Override
	public void close() {
		// TODO Auto-generated method stub
		this.opg.close();
		this.opd.close();
		
	}

}
