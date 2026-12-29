import studio.frame.*;
import java.io.*;
import java.util.*;
import java.nio.file.*;
public class WoodTest {
    // Raw RGB, 288 by 384, followed by optional additional frames.
    public static void main(String[] args)throws Exception{
        int w=288,h=384,n=w*h,used=0,count=0;
        try(var in=new DataInputStream(new BufferedInputStream(new FileInputStream(args[0])))){
            while(in.available()>0){
                int[] p=new int[n];
                for(int i=0;i<n;i++)p[i]=0xff000000|(in.readUnsignedByte()<<16)|(in.readUnsignedByte()<<8)|in.readUnsignedByte();
                int strength=WoodlandKt.woodlandAmount(p,w,false);
                if(WoodlandKt.woodlandAmount(p,w,true)!=0)throw new AssertionError("person");
                if(count++>0){if(strength!=0)used++;continue;}
                System.out.println("Reference strength "+strength);
                if(strength<=0)throw new AssertionError("scene");
                var g=WorkspaceKt.readEdit(new Grade().packed()+"|0,0,0,0,1,0.5,0.5|||"+strength);
                if(!WorkspaceKt.readEdit(WorkspaceKt.serializeEdit(g)).equals(g))throw new AssertionError("draft");
                var dev=new Develop(g,new Woodland(p,w));
                int[] all=dev.render(p,w,h,0,0,h);
                for(int y=0;y<h;y+=96){
                    int[] piece=dev.render(Arrays.copyOfRange(p,y*w,(y+96)*w),w,h,y,0,96);
                    if(!Arrays.equals(piece,Arrays.copyOfRange(all,y*w,(y+96)*w)))throw new AssertionError("seam");
                }
                try(var out=new BufferedOutputStream(new FileOutputStream(args[1]))){
                    for(int c:all){out.write(c>>16);out.write(c>>8);out.write(c);}
                }
            }
        }
        System.out.println("Other scenes selected "+used+" / "+(count-1));
    }
}
