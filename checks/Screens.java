import android.view.*;
import android.content.*;
import android.database.*;
import android.net.*;
import org.robolectric.shadows.ShadowContentResolver;
import android.graphics.*;
import android.os.*;
import android.widget.*;
import studio.frame.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.TimeUnit;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=33,manifest=Config.NONE,qualifiers="w375dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Screens {
    ArrayList<View> tree(View v){
        ArrayList<View> list=new ArrayList<>();list.add(v);
        if(v instanceof ViewGroup) {
            ViewGroup g=(ViewGroup)v;
            for(int j=0;j<g.getChildCount();j++) list.addAll(tree(g.getChildAt(j)));
        }
        return list;
    }
    void settle(){Shadows.shadowOf(Looper.getMainLooper()).idleFor(1,TimeUnit.SECONDS);}
    @Test public void retainedResolution() throws Exception {
        var c=Robolectric.buildActivity(Main.class);
        c.get().setTheme(android.R.style.Theme_Material_NoActionBar);c.setup();
        Main m=c.get();
        var f=Main.class.getDeclaredField("capturedCrop");f.setAccessible(true);
        f.set(m,new Crop(0,0,1f,.5f));
        var b=Bitmap.createBitmap(1600,1200,Bitmap.Config.ARGB_8888);
        var canvas=new Canvas(b);
        canvas.drawColor(Color.GREEN);
        var paint=new Paint();paint.setColor(Color.RED);
        canvas.drawRect(0,600,800,1200,paint);
        var out=new ByteArrayOutputStream();b.compress(Bitmap.CompressFormat.JPEG,99,out);
        byte[] jpeg=out.toByteArray();
        var angle=Main.class.getDeclaredField("angle");angle.setAccessible(true);angle.setInt(m,90);
        var cropped=m.decode(jpeg,480000);
        if(cropped.getWidth()!=600||cropped.getHeight()!=800||Color.red(cropped.getPixel(300,400))<220)throw new AssertionError("rotated crop lost pixels or changed position "+cropped.getWidth()+"x"+cropped.getHeight());
        angle.setInt(m,270);
        if(Color.green(m.decode(jpeg,480000).getPixel(300,400))<220)throw new AssertionError("270 crop");
        angle.setInt(m,0);
        f.set(m,new Crop(0,80,1f,.5f));
        if(Color.red(m.decode(jpeg,480000).getPixel(400,300))<220)throw new AssertionError("upright crop");
        var mirror=Main.class.getDeclaredField("captureMirror");mirror.setAccessible(true);mirror.setBoolean(m,true);
        if(Color.green(m.decode(jpeg,480000).getPixel(400,300))<220)throw new AssertionError("mirror crop");
        c.pause().stop().destroy();
    }
    @Test public void review() throws Exception {
        var c=Robolectric.buildActivity(Main.class);c.get().setTheme(android.R.style.Theme_Material_NoActionBar);c.setup();
        Main m=c.get();
        m.setPreview(BitmapFactory.decodeFile("test.jpg"));
        m.getPrefs().edit().putBoolean("hist",true).apply();
        for(int i=0;i<6;i++){
            m.setGroup(i);m.review();settle();
            View root=m.getWindow().getDecorView();
            var list=tree(root);
            if(i!=2&&list.stream().filter(v->v instanceof StripSlider).count()<1)throw new AssertionError();
            if(list.stream().filter(v->v instanceof PhotoView).findFirst().get().getHeight()<280)throw new AssertionError();
            Bitmap b=Bitmap.createBitmap(root.getWidth(),root.getHeight(),Bitmap.Config.ARGB_8888);
            root.draw(new Canvas(b));
            try(FileOutputStream stream=new FileOutputStream("screen"+i+".png")){b.compress(Bitmap.CompressFormat.PNG,100,stream);}
            b.recycle();
            if(i==4){
                View wheel=list.stream().filter(v->v instanceof ToneCanvas).findFirst().get();
                for(int action : new int[]{0,1})wheel.dispatchTouchEvent(MotionEvent.obtain(0,0,action,wheel.getWidth()*.61f,wheel.getHeight()*.4f,0));
                if(m.getGrade().get(47)<=0)throw new AssertionError("wheel");
                list.stream().filter(v->"Undo".equals(v.getContentDescription())).findFirst().get().performClick();
                settle();
                if(m.getGrade().get(47)!=0)throw new AssertionError("undo");
                tree(root).stream().filter(v->"Redo".equals(v.getContentDescription())).findFirst().get().performClick();
                settle();
                if(m.getGrade().get(47)<=0)throw new AssertionError("redo");
            }
        }
        File out=new File("test-export.jpg");
        ContentProvider store=new ContentProvider(){
            public boolean onCreate(){return true;}
            public Uri insert(Uri u,ContentValues v){if(!v.containsKey(android.provider.MediaStore.MediaColumns.DISPLAY_NAME))throw new AssertionError("Missing filename");return Uri.withAppendedPath(u,"123");}
            public int update(Uri u,ContentValues v,String s,String[] args){return 1;}
            public int delete(Uri u,String s,String[] args){return 1;}
            public Cursor query(Uri u,String[]p,String s,String[]args,String sort){
                MatrixCursor items=new MatrixCursor(new String[]{"_id","date_added"});
                items.addRow(new Object[]{123,1700000000L});
                return items;
            }
            public String getType(Uri u){return "image/jpeg";}
            public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
                return ParcelFileDescriptor.open(out,ParcelFileDescriptor.MODE_CREATE|ParcelFileDescriptor.MODE_WRITE_ONLY|ParcelFileDescriptor.MODE_TRUNCATE);
            }
        };
        ShadowContentResolver.registerProviderInternal("media",store);
        m.setOriginal(java.nio.file.Files.readAllBytes(new File("test.jpg").toPath()));
        Uri target=Uri.withAppendedPath(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,"123");
        Shadows.shadowOf(m.getContentResolver()).registerOutputStream(target,new FileOutputStream(out));
        System.out.println("decoded "+m.decode(m.getOriginal(),3000000).getWidth());
        m.getPrefs().edit().putBoolean("learning",true).apply();
        m.setGrade(WorkspaceKt.readEdit(new Grade().packed()+"|0,0,0,0,1,0.5,0.5|||0|0,0.5,0.5,30,30,0,50,-100,0,0,0"));
        m.save(true);
        for(int tick=0;tick<100&&m.getBusy();tick++){Thread.sleep(60);settle();}
        System.out.println("status "+org.robolectric.shadows.ShadowToast.getTextOfLatestToast()+" "+out.length());
        Bitmap saved=BitmapFactory.decodeFile(out.getPath());
        if(saved==null||saved.getWidth()!=m.getPreview().getWidth())throw new AssertionError("JPEG export missing");
        System.out.println("JPEG export size "+saved.getWidth()+"x"+saved.getHeight());
        int centre=Color.green(saved.getPixel(256,300));
        int original=Color.green(m.getPreview().getPixel(256,300));
        if(Math.abs(centre-original*.5)>14)throw new AssertionError("masked JPEG");
        RollKt.roll(m);settle();m.getWorker().submit(()->{}).get();settle();
        var roll=m.getWindow().getDecorView();
        tree(roll).stream().filter(v->"Favourite".equals(v.getContentDescription())).findFirst().get().performClick();
        settle();
        tree(roll).stream().filter(v->v instanceof TextView&&"Grid".contentEquals(((TextView)v).getText())).findFirst().get().performClick();
        settle();
        if(tree(roll).stream().noneMatch(v->v instanceof GridView))throw new AssertionError("grid");
        c.pause().stop().destroy();
    }
}
