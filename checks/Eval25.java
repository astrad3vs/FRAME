import studio.frame.*;
import java.nio.file.*;
class Eval25 {
 public static void main(String[] args)throws Exception{
 byte[] data=Files.readAllBytes(Path.of(args[0],"pixels.bin"));int hit=0,stable=0,total=0;
 for(int j=0;j<200;j++){
  int[] frame=new int[19200];
  for(int i=0;i<19200;i++){int k=(j*19200+i)*3;frame[i]=((data[k]&255)<<16)|((data[k+1]&255)<<8)|(data[k+2]&255);}
  ScaleLock lock=new ScaleLock(frame,new Spot(60,80,false,"",0f,0f));
  int success=0;
  for(int t=1;t<=10;t++){
   int[] sample=new int[19200]; double z=1+t*.1;
   for(int i=0;i<19200;i++){
    double x=60+(i%120-60-t)/z,y=80+(i/120-80)/z;
    int k=(int)x+(int)y*120;
    double u=x-(int)x,v=y-(int)y;
    if(k<0||k+121>=19200)continue;
    double a=DirectorKt.luma(frame[k])*(1-u)+DirectorKt.luma(frame[k+1])*u;
    double b=DirectorKt.luma(frame[k+120])*(1-u)+DirectorKt.luma(frame[k+121])*u;
    sample[i]=(int)Math.round(a*(1-v)+b*v)*65793;
   }
   Spot q=lock.next(sample);total++;
   if(q!=null&&Math.abs(q.getX()-60-t)+Math.abs(q.getY()-80)<=4){success++;hit++;}
  }
  if(success==10)stable++;
 }
 System.out.println("Correct frames within four pixels "+hit+"/"+total+" maintained for all frames "+stable+"/200");
 }
}
