import studio.frame.Opening;

public class OpeningTest {
    public static void main(String[] args){
        Opening guide = new Opening();
        int[] pixels = new int[120*160];
        for(int shift : new int[]{0,12}){
            for(int i=0; i<pixels.length; i++){
                int x=i%120-shift, y=i/120;
                pixels[i]=(x>=12 && x<90 && y>=36 && y<144)?0xffffff:0;
            }
            Opening fixed=new Opening();
            if(!fixed.fit(pixels,120,160,0,0,1f))throw new AssertionError("fit failed");
            check(fixed,new float[]{(12+shift)/120f,.225f,(90+shift)/120f,.9f});
            if(fixed.fit(new int[pixels.length],120,160,0,0,1f))throw new AssertionError("blank");
            check(fixed,new float[]{(12+shift)/120f,.225f,(90+shift)/120f,.9f});
            for(int i=0;i<12;i++)guide.update(pixels,120,160,0,0,1f);
            check(guide,new float[]{(12+shift)/120f,.225f,(90+shift)/120f,.9f});
        }
        java.util.Arrays.fill(pixels,0);
        for(int i=0;i<14;i++)guide.update(pixels,120,160,0,0,1f);
        check(guide,new float[]{.14f,.13f,.86f,.87f});
        System.out.println("Opening detection, movement and fallback passed");
    }
    static void check(Opening guide,float[] expected){
        for(int i=0;i<4;i++)if(Math.abs(guide.getBounds()[i]-expected[i])>.011f)throw new AssertionError(i);
    }
}
