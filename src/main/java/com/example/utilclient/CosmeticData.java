package com.example.utilclient;

/** OTOMATİK ÜRETİLDİ (tools/gen_cos.py): kozmetik parçaları ve doku koordinatları. */
final class CosmeticData {
	static final class P {
		final String name, parent; final float[] piv, rot; final float[][] boxes; final int anim;
		P(String n, String p, float[] pv, float[] r, float[][] b, int a) { name = n; parent = p; piv = pv; rot = r; boxes = b; anim = a; }
	}
	static final class C {
		final String name; final boolean body, glow; final P[] parts;
		C(String n, boolean b, boolean g, P[] p) { name = n; body = b; glow = g; parts = p; }
	}
	static final C[] ALL = {
		new C("Bandana", false, false, new P[]{
			new P("band", null, new float[]{0.0f,0.0f,0.0f}, new float[]{0.0f,0.0f,0.0f}, new float[][]{{-4.7f,-7.0f,-4.7f,9.4f,2.0f,9.4f,0.0f,0.0f},{-1.2f,-6.8f,-4.9f,2.4f,1.6f,0.3f,39.0f,0.0f}}, 0),
			new P("knot", null, new float[]{0.0f,-6.0f,4.7f}, new float[]{0.0f,0.0f,0.0f}, new float[][]{{-1.2f,-1.2f,0.0f,2.4f,2.4f,1.6f,46.0f,0.0f}}, 0),
			new P("tailL", "knot", new float[]{-0.7f,0.0f,1.3f}, new float[]{0.35f,0.0f,0.2f}, new float[][]{{-0.8f,0.0f,0.0f,1.6f,5.5f,0.6f,55.0f,0.0f}}, 1),
			new P("tailR", "knot", new float[]{0.7f,0.0f,1.3f}, new float[]{0.35f,0.0f,-0.2f}, new float[][]{{-0.8f,0.0f,0.0f,1.6f,5.0f,0.6f,61.0f,0.0f}}, 2),
		}),
		new C("Halo", false, true, new P[]{
			new P("ring", null, new float[]{0.0f,-12.0f,0.0f}, new float[]{0.0f,0.0f,0.0f}, new float[][]{{-4.0f,-0.5f,-4.0f,8.0f,1.0f,1.0f,67.0f,0.0f},{-4.0f,-0.5f,3.0f,8.0f,1.0f,1.0f,86.0f,0.0f},{-4.0f,-0.5f,-3.0f,1.0f,1.0f,6.0f,105.0f,0.0f},{3.0f,-0.5f,-3.0f,1.0f,1.0f,6.0f,120.0f,0.0f}}, 3),
		}),
		new C("Taç", false, false, new P[]{
			new P("crown", null, new float[]{0.0f,-8.0f,0.0f}, new float[]{0.0f,0.0f,0.0f}, new float[][]{{-4.0f,-3.0f,-4.0f,8.0f,3.0f,1.0f,135.0f,0.0f},{-4.0f,-3.0f,3.0f,8.0f,3.0f,1.0f,154.0f,0.0f},{-4.0f,-3.0f,-3.0f,1.0f,3.0f,6.0f,173.0f,0.0f},{3.0f,-3.0f,-3.0f,1.0f,3.0f,6.0f,188.0f,0.0f},{-4.0f,-5.0f,-4.0f,1.0f,2.0f,1.0f,203.0f,0.0f},{-0.5f,-5.0f,-4.0f,1.0f,2.0f,1.0f,208.0f,0.0f},{3.0f,-5.0f,-4.0f,1.0f,2.0f,1.0f,213.0f,0.0f},{-4.0f,-5.0f,3.0f,1.0f,2.0f,1.0f,218.0f,0.0f},{-0.5f,-5.0f,3.0f,1.0f,2.0f,1.0f,223.0f,0.0f},{3.0f,-5.0f,3.0f,1.0f,2.0f,1.0f,228.0f,0.0f},{-4.0f,-5.0f,-0.5f,1.0f,2.0f,1.0f,233.0f,0.0f},{3.0f,-5.0f,-0.5f,1.0f,2.0f,1.0f,238.0f,0.0f},{-0.6f,-2.6f,-4.3f,1.2f,1.2f,0.4f,243.0f,0.0f}}, 0),
		}),
		new C("Silindir Şapka", false, false, new P[]{
			new P("hat", null, new float[]{0.0f,-8.0f,0.0f}, new float[]{0.0f,0.0f,0.06f}, new float[][]{{-6.0f,-1.0f,-6.0f,12.0f,1.0f,12.0f,0.0f,14.0f},{-4.0f,-8.0f,-4.0f,8.0f,7.0f,8.0f,49.0f,14.0f},{-4.2f,-3.0f,-4.2f,8.4f,1.6f,8.4f,82.0f,14.0f}}, 0),
		}),
		new C("Kedi Kulağı", false, false, new P[]{
			new P("earL", null, new float[]{-2.5f,-8.0f,-0.5f}, new float[]{0.0f,0.0f,-0.15f}, new float[][]{{-1.5f,-2.0f,-1.0f,3.0f,2.0f,1.4f,117.0f,14.0f},{-1.0f,-3.5f,-0.8f,2.0f,1.6f,1.0f,127.0f,14.0f},{-1.1f,-1.9f,-1.05f,2.2f,1.6f,0.1f,134.0f,14.0f}}, 4),
			new P("earR", null, new float[]{2.5f,-8.0f,-0.5f}, new float[]{0.0f,0.0f,0.15f}, new float[][]{{-1.5f,-2.0f,-1.0f,3.0f,2.0f,1.4f,140.0f,14.0f},{-1.0f,-3.5f,-0.8f,2.0f,1.6f,1.0f,150.0f,14.0f},{-1.1f,-1.9f,-1.05f,2.2f,1.6f,0.1f,157.0f,14.0f}}, 5),
		}),
		new C("Güneş Gözlüğü", false, false, new P[]{
			new P("glasses", null, new float[]{0.0f,-4.0f,0.0f}, new float[]{0.0f,0.0f,0.0f}, new float[][]{{-4.4f,-1.1f,-5.0f,8.8f,0.5f,0.5f,163.0f,14.0f},{-4.2f,-1.0f,-5.0f,3.4f,2.2f,0.5f,183.0f,14.0f},{0.8f,-1.0f,-5.0f,3.4f,2.2f,0.5f,192.0f,14.0f},{-1.0f,-0.7f,-5.0f,2.0f,0.5f,0.5f,201.0f,14.0f},{-5.0f,-1.0f,-5.0f,0.6f,0.6f,5.6f,207.0f,14.0f},{4.4f,-1.0f,-5.0f,0.6f,0.6f,5.6f,221.0f,14.0f},{-3.6f,-0.8f,-5.05f,1.2f,0.5f,0.1f,235.0f,14.0f},{1.4f,-0.8f,-5.05f,1.2f,0.5f,0.1f,239.0f,14.0f}}, 0),
		}),
		new C("Kanatlar", true, false, new P[]{
			new P("wingL", null, new float[]{-1.6f,1.5f,2.4f}, new float[]{0.0f,0.4f,0.0f}, new float[][]{}, 6),
			new P("fL0", "wingL", new float[]{0.0f,0.0f,0.0f}, new float[]{0.0f,0.0f,0.55f}, new float[][]{{-14.0f,-1.0f,0.0f,14.0f,2.2f,0.5f,0.0f,31.0f}}, 0),
			new P("fL1", "wingL", new float[]{0.0f,0.0f,0.0f}, new float[]{0.0f,0.0f,0.18f}, new float[][]{{-12.0f,-1.0f,0.0f,12.0f,2.2f,0.5f,30.0f,31.0f}}, 0),
			new P("fL2", "wingL", new float[]{0.0f,0.0f,0.0f}, new float[]{0.0f,0.0f,-0.2f}, new float[][]{{-10.0f,-1.0f,0.0f,10.0f,2.2f,0.5f,56.0f,31.0f}}, 0),
			new P("fL3", "wingL", new float[]{0.0f,0.0f,0.0f}, new float[]{0.0f,0.0f,-0.55f}, new float[][]{{-7.0f,-1.0f,0.0f,7.0f,2.2f,0.5f,78.0f,31.0f}}, 0),
			new P("wingR", null, new float[]{1.6f,1.5f,2.4f}, new float[]{0.0f,-0.4f,0.0f}, new float[][]{}, 7),
			new P("fR0", "wingR", new float[]{0.0f,0.0f,0.0f}, new float[]{0.0f,0.0f,-0.55f}, new float[][]{{0.0f,-1.0f,0.0f,14.0f,2.2f,0.5f,94.0f,31.0f}}, 0),
			new P("fR1", "wingR", new float[]{0.0f,0.0f,0.0f}, new float[]{0.0f,0.0f,-0.18f}, new float[][]{{0.0f,-1.0f,0.0f,12.0f,2.2f,0.5f,124.0f,31.0f}}, 0),
			new P("fR2", "wingR", new float[]{0.0f,0.0f,0.0f}, new float[]{0.0f,0.0f,0.2f}, new float[][]{{0.0f,-1.0f,0.0f,10.0f,2.2f,0.5f,150.0f,31.0f}}, 0),
			new P("fR3", "wingR", new float[]{0.0f,0.0f,0.0f}, new float[]{0.0f,0.0f,0.55f}, new float[][]{{0.0f,-1.0f,0.0f,7.0f,2.2f,0.5f,172.0f,31.0f}}, 0),
		}),
		new C("Kuyruk", true, false, new P[]{
			new P("t1", null, new float[]{0.0f,10.5f,2.0f}, new float[]{0.7f,0.0f,0.0f}, new float[][]{{-1.0f,-1.0f,0.0f,2.0f,2.0f,4.2f,188.0f,31.0f}}, 8),
			new P("t2", "t1", new float[]{0.0f,0.0f,4.1f}, new float[]{0.45f,0.0f,0.0f}, new float[][]{{-1.0f,-1.0f,0.0f,2.0f,2.0f,4.2f,202.0f,31.0f}}, 9),
			new P("t3", "t2", new float[]{0.0f,0.0f,4.1f}, new float[]{0.35f,0.0f,0.0f}, new float[][]{{-1.0f,-1.0f,0.0f,2.0f,2.0f,3.2f,216.0f,31.0f}}, 10),
		}),
		new C("Büyücü Şapkası", false, false, new P[]{
			new P("wiz", null, new float[]{0.0f,-8.0f,0.0f}, new float[]{0.0f,0.0f,0.05f}, new float[][]{{-6.0f,-1.0f,-6.0f,12.0f,1.0f,12.0f,0.0f,40.0f},{-4.0f,-4.0f,-4.0f,8.0f,3.0f,8.0f,49.0f,40.0f},{-3.0f,-7.0f,-3.0f,6.0f,3.0f,6.0f,82.0f,40.0f},{-2.0f,-10.0f,-2.0f,4.0f,3.0f,4.0f,107.0f,40.0f},{-1.0f,-12.5f,-1.0f,2.0f,2.5f,2.0f,124.0f,40.0f},{-4.2f,-2.0f,-4.2f,8.4f,1.0f,8.4f,133.0f,40.0f}}, 0),
		}),
		new C("Şeytan Boynuzu", false, false, new P[]{
			new P("hornL", null, new float[]{-2.8f,-8.0f,-1.0f}, new float[]{0.0f,0.0f,-0.2f}, new float[][]{{-1.0f,-1.5f,-1.0f,2.0f,1.5f,2.0f,168.0f,40.0f},{-0.6f,-3.4f,-0.6f,1.2f,2.0f,1.2f,177.0f,40.0f}}, 0),
			new P("hornR", null, new float[]{2.8f,-8.0f,-1.0f}, new float[]{0.0f,0.0f,0.2f}, new float[][]{{-1.0f,-1.5f,-1.0f,2.0f,1.5f,2.0f,183.0f,40.0f},{-0.6f,-3.4f,-0.6f,1.2f,2.0f,1.2f,192.0f,40.0f}}, 0),
		}),
		new C("Kulaklık", false, false, new P[]{
			new P("hp", null, new float[]{0.0f,0.0f,0.0f}, new float[]{0.0f,0.0f,0.0f}, new float[][]{{-5.0f,-9.6f,-1.0f,10.0f,1.2f,2.0f,198.0f,40.0f},{-5.0f,-9.6f,-1.0f,1.0f,5.4f,2.0f,223.0f,40.0f},{4.0f,-9.6f,-1.0f,1.0f,5.4f,2.0f,230.0f,40.0f},{-6.0f,-4.5f,-2.5f,1.8f,4.5f,5.0f,237.0f,40.0f},{4.2f,-4.5f,-2.5f,1.8f,4.5f,5.0f,0.0f,55.0f},{-6.1f,-3.5f,-1.5f,0.4f,2.5f,3.0f,15.0f,55.0f},{5.7f,-3.5f,-1.5f,0.4f,2.5f,3.0f,23.0f,55.0f}}, 0),
		}),
		new C("Tavşan Kulağı", false, false, new P[]{
			new P("rabL", null, new float[]{-2.0f,-8.0f,0.0f}, new float[]{0.0f,0.0f,-0.18f}, new float[][]{{-1.0f,-9.0f,-0.5f,2.0f,9.0f,1.0f,31.0f,55.0f},{-0.6f,-8.4f,-0.6f,1.2f,6.5f,0.15f,38.0f,55.0f}}, 4),
			new P("rabR", null, new float[]{2.0f,-8.0f,0.0f}, new float[]{0.0f,0.0f,0.18f}, new float[][]{{-1.0f,-9.0f,-0.5f,2.0f,9.0f,1.0f,42.0f,55.0f},{-0.6f,-8.4f,-0.6f,1.2f,6.5f,0.15f,49.0f,55.0f}}, 5),
		}),
		new C("Atkı", true, false, new P[]{
			new P("scarf", null, new float[]{0.0f,0.0f,0.0f}, new float[]{0.0f,0.0f,0.0f}, new float[][]{{-4.6f,-0.6f,-2.6f,9.2f,1.3f,5.2f,53.0f,55.0f},{-4.7f,0.7f,-2.7f,9.4f,1.3f,5.4f,83.0f,55.0f},{-4.6f,2.0f,-2.6f,9.2f,1.2f,5.2f,114.0f,55.0f}}, 0),
			new P("scarfTail", null, new float[]{1.6f,1.0f,2.8f}, new float[]{0.1f,0.0f,0.0f}, new float[][]{{-1.5f,0.0f,0.0f,3.0f,8.0f,0.8f,144.0f,55.0f},{-1.5f,2.5f,0.05f,3.0f,1.2f,0.8f,153.0f,55.0f}}, 1),
		}),
		new C("Sırt Çantası", true, false, new P[]{
			new P("bag", null, new float[]{0.0f,0.0f,0.0f}, new float[]{0.0f,0.0f,0.0f}, new float[][]{{-3.5f,1.0f,2.0f,7.0f,9.0f,4.0f,162.0f,55.0f},{-3.5f,1.0f,2.0f,7.0f,3.0f,4.4f,185.0f,55.0f},{-2.5f,6.0f,6.0f,5.0f,3.0f,1.2f,209.0f,55.0f},{-3.9f,2.0f,2.5f,0.4f,6.0f,1.0f,223.0f,55.0f},{3.5f,2.0f,2.5f,0.4f,6.0f,1.0f,227.0f,55.0f}}, 0),
		}),
		new C("Korsan Göz Bandı", false, false, new P[]{
			new P("patch", null, new float[]{0.0f,0.0f,0.0f}, new float[]{0.0f,0.0f,0.0f}, new float[][]{{-4.7f,-5.4f,-4.7f,9.4f,0.5f,9.4f,0.0f,70.0f},{0.8f,-6.2f,-4.9f,2.6f,2.6f,0.4f,39.0f,70.0f}}, 0),
		}),
	};
	private CosmeticData() { }
}
