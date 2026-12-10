package bd;

import java.util.Arrays;

public class Projection implements Operateur {
	private Operateur s;
	private int[] cols;

	public Projection(Operateur source, int[] cols) {
		this.s = source;
		this.cols = cols;
	}

	@Override
	public void open() {
		this.s.open();
	}

	@Override
	public void close() {
		this.s.close();
	}

	@Override
	public Tuple next() {
		Tuple n = this.s.next();
		if (n != null) {
			Tuple res;
			res = new Tuple(this.cols.length);
			for (int i = 0; i < this.cols.length; i++) {
				res.att[i] = n.att[cols[i]];
			}
			return res;
		}
		return null;
	}

	public String toString() {
		return "Projection(" + this.s.toString() + ", ATT" + Arrays.toString(this.cols) + ")";
	}
}
