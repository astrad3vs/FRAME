import studio.frame.*;
import java.util.Arrays;
public class LightingTest {
    public static void main(String[] args){
        int[] p=new int[144*192];
        Arrays.fill(p,0xff888888);
        if(DevelopKt.inspectPhoto(p,144,null).getMap()!=null)throw new AssertionError();
        Arrays.fill(p,0,144*48,0xffffffff);
        for(int y=60;y<132;y++)Arrays.fill(p,y*144+42,y*144+102,0xff202020);
        Inspection a=DevelopKt.inspectPhoto(p,144,new Spot(60,80,false,"person",.9f,.16f));
        LightMap m=a.getMap();
        if(m.offset(.5f,.5f,32)<=0||m.offset(.2f,0,245)>=0||a.getNotes().size()<2)throw new AssertionError();
        System.out.println(a.getNotes());
    }
}
