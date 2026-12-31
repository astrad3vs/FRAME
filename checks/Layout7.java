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
public class Layout7 {
    ArrayList<View> tree(View v){
        ArrayList<View> list=new ArrayList<>();list.add(v);
        if(v instanceof ViewGroup) {
            ViewGroup g=(ViewGroup)v;
            for(int j=0;j<g.getChildCount();j++) list.addAll(tree(g.getChildAt(j)));
        }
        return list;
    }
    void settle(){Shadows.shadowOf(Looper.getMainLooper()).idleFor(1,TimeUnit.SECONDS);}
    @Test @Config(qualifiers="w320dp-h640dp-xhdpi")
    public void narrowZoom() throws Exception {
        var c=Robolectric.buildActivity(Main.class);
        Main m=c.get();
        m.setTheme(android.R.style.Theme_Material_NoActionBar);
        c.setup();m.setCameraGranted(true);m.live();settle();
        View root=m.getWindow().getDecorView();
        Lens lens=m.getLens();
        lens.setMaximum(8f);
        tap(root,"Scout");settle();
        var bar=(ViewGroup)m.getZoomLabel().getParent();
        if(bar.getChildCount()!=4)throw new AssertionError("missing stops");
        for(float z:new float[]{1f,2f,3.25f,4f,8f,1f,8f}){
            lens.setZoom(z);m.updateZoom();settle();
            HashSet<String> values=new HashSet<>();
            int selected=0;
            for(int i=0;i<bar.getChildCount();i++){
                var key=(TextView)bar.getChildAt(i);
                if(!values.add(key.getText().toString()))throw new AssertionError("duplicate zoom label");
                if(key.getWidth()<m.dp(48)||key.getHeight()<m.dp(48))throw new AssertionError("small key");
                if(key.isSelected()){
                    selected++;
                    if(Float.parseFloat(key.getText().toString().replace("×",""))!=z)throw new AssertionError("wrong stop");
                }
            }
            if(selected!=1)throw new AssertionError("zoom selection");
        }
        shot(root,"Scout26");
        if(!bar.getChildAt(3).performLongClick())throw new AssertionError("crop shortcut");
        tap(dialog(),"Done");settle();
        c.pause().stop().destroy();
    }
    @Test public void session() throws Exception {
        var auth=Main.class.getDeclaredMethod("onActivityResult",int.class,int.class,Intent.class);auth.setAccessible(true);
        var c=Robolectric.buildActivity(Main.class);
        c.get().setTheme(android.R.style.Theme_Material_NoActionBar);
        c.setup();
        var m=c.get();
        var prefs=m.getPrefs();
        prefs.edit().putBoolean("deviceLogin",true).putBoolean("welcome10",true).apply();
        c.recreate();settle();
        if(!c.get().getPage().equals("welcome"))throw new AssertionError("legacy lock bypass");
        auth.invoke(c.get(),72,android.app.Activity.RESULT_CANCELED,null);
        if(!c.get().getPage().equals("welcome"))throw new AssertionError("cancel bypass");
        auth.invoke(c.get(),72,android.app.Activity.RESULT_OK,null);
        c.recreate();settle();
        if(!c.get().getPage().equals("live"))throw new AssertionError("session lost");
        prefs.edit().putBoolean("launchLock",true).apply();
        c.recreate();settle();
        if(!c.get().getPage().equals("welcome"))throw new AssertionError("lock ignored");
        prefs.edit().clear().commit();c.pause().stop().destroy();
    }
    @Test public void review() throws Exception {
        var c=Robolectric.buildActivity(Main.class);c.get().setTheme(android.R.style.Theme_Material_NoActionBar);c.setup();
        Main m=c.get();
        View welcome=m.getWindow().getDecorView();settle();
        shot(welcome,"Welcome14");
        if(!m.getPage().equals("welcome"))throw new AssertionError("onboarding");
        tap(welcome,"Privacy policy");settle();
        org.robolectric.shadows.ShadowDialog.getLatestDialog().dismiss();
        tap(welcome,"Continue as guest");
        if(!m.getPage().equals("welcome"))throw new AssertionError("consent");
        tree(welcome).stream().filter(v->v instanceof CheckBox).findFirst().get().performClick();
        tap(welcome,"Continue as guest");settle();
        if(!m.getPage().equals("live"))throw new AssertionError("guest");
        m.setCameraGranted(true);m.live();settle();
        View root=m.getWindow().getDecorView();
        shot(root,"Director23");
        tap(root,"Photo");settle();
        var rail=tree(root).stream().filter(v->"Shooting modes".equals(v.getContentDescription())).findFirst().get();
        var quick=tree(root).stream().filter(v->"Quick controls".equals(v.getContentDescription())).findFirst().get();
        var photoKey=tree(root).stream().filter(v->v instanceof TextView&&"Photo".equals(((TextView)v).getText().toString())).findFirst().get();
        var feed=tree(root).stream().filter(v->v instanceof TextureView).findFirst().get();
        shot(root,"Camera23");
        m.getTip().performClick();settle();
        tap(root,"Zebra");settle();tap(root,"Zebra");settle();
        tap(root,"Vision");settle();shot(dialog(),"Vision24");
        tap(dialog(),"Done");settle();
        int originalHeight=feed.getHeight();
        for(int route=0;route<5;route++){
            m.getTip().performClick();settle();
            if(rail.isShown()||!quick.isShown()||originalHeight!=feed.getHeight())throw new AssertionError("controls overlap");
            if(route==0){shot(root,"Quick23");m.getTip().performClick();}
            if(route==1){tap(root,"Timer");settle();tap(root,"3s");settle();tap(root,"10s");settle();tap(root,"Close quick controls");}
            if(route==2)m.onBackPressed();
            if(route==3)for(int a:new int[]{0,1})feed.dispatchTouchEvent(MotionEvent.obtain(0,1,a,15,30,0));
            if(route==4)tap(root,"Timer, grid, level and pro controls");
            settle();
            if(!rail.isShown()||quick.isShown()||!photoKey.isSelected()||m.isFinishing())throw new AssertionError("restore route "+route);
        }
        tap(root,"Director");settle();tap(root,"Timer, grid, level and pro controls");settle();
        if(rail.isShown()||!quick.isShown())throw new AssertionError("director overlap");
        tap(root,"Close quick controls");settle();
        if(!m.getGuide()||!rail.isShown())throw new AssertionError("director reset");
        tap(root,"More");settle();
        for(String name:new String[]{"Master","Light trails","Portrait","Landscape","Street","Macro","Night","Video","Cinema"}){
            if(tree(dialog()).stream().noneMatch(v->v instanceof TextView&&name.equals(((TextView)v).getText().toString())))throw new AssertionError(name);
        }
        shot(dialog(),"Modes21");
        tap(dialog(),"Portrait");settle();
        shot(root,"Portrait21");
        for(String mode:new String[]{"Portrait","Landscape","Street","Night","Macro","Light trails"}){
            if(CompositionKt.monitor(0,85,mode)==null||CompositionKt.monitor(2,85,mode)==null)throw new AssertionError("monitor "+mode);
        }
        tap(root,"Photo");settle();
        if(!m.getZoomLabel().performLongClick())throw new AssertionError("zoom wheel missing");
        settle();
        if(tree(root).stream().noneMatch(v->v instanceof ZoomWheel && v.getVisibility()==View.VISIBLE))throw new AssertionError("wheel hidden");
        m.getZoomLabel().performLongClick();
        tap(root,"Scout");settle();
        var texture=(TextureView)tree(root).stream().filter(v->v instanceof TextureView).findFirst().get();
        if(!m.getZoomLabel().performLongClick())throw new AssertionError("Scout crop menu");
        var cropMenu=org.robolectric.shadows.ShadowDialog.getLatestDialog();
        tap(cropMenu.getWindow().getDecorView(),"2× crop");settle();
        if(m.getFinder().getProposal().getScale()!=.5f)throw new AssertionError("Scout crop size");
        if(!m.getZoomLabel().getText().toString().equals("1×"))throw new AssertionError("crop changed camera readout");
        m.getFinder().setProposal(new Crop(18,24,1f,.7f));
        shot(root,"Scout19");
        var selected=m.getFinder().getProposal();
        float bx=texture.getWidth()*.85f,by=texture.getHeight()*.85f;
        texture.dispatchTouchEvent(MotionEvent.obtain(0,1,0,bx,by,0));
        texture.dispatchTouchEvent(MotionEvent.obtain(0,2,2,bx-100,by-100,0));
        texture.dispatchTouchEvent(MotionEvent.obtain(0,3,1,bx-100,by-100,0));
        if(m.getFinder().getProposal().getScale()>=.69f)throw new AssertionError("resize handle");
        m.getFinder().setProposal(selected);
        for(int a:new int[]{0,1})texture.dispatchTouchEvent(MotionEvent.obtain(0,1,a,5,5,0));
        if(!selected.equals(m.getFinder().getProposal()))throw new AssertionError("Scout outside tap");
        float midX=texture.getWidth()/2f,midY=texture.getHeight()/2f;
        texture.dispatchTouchEvent(MotionEvent.obtain(0,1,0,midX,midY,0));
        texture.dispatchTouchEvent(MotionEvent.obtain(0,2,2,midX+60,midY,0));
        texture.dispatchTouchEvent(MotionEvent.obtain(0,3,3,midX+60,midY,0));
        if(!selected.equals(m.getFinder().getProposal()))throw new AssertionError("cancel moved Scout frame");
        for(int action:new int[]{0,1})texture.dispatchTouchEvent(MotionEvent.obtain(0,1,action,texture.getWidth()/2f,texture.getHeight()/2f,0));
        settle();
        if(!m.getFinder().getExpanded())throw new AssertionError("Scout zoom");
        tap(root,"Rescan");settle();
        if(m.getFinder().getExpanded()||m.getFinder().getProposal()!=null)throw new AssertionError("Scout reset");
        tap(root,"Photo");settle();
        Lens fixture=new Lens(texture,false,msg->kotlin.Unit.INSTANCE,(bytes,rot)->kotlin.Unit.INSTANCE);
        var controls=m.row(true);
        WorkspaceKt.pro(m,fixture,controls,()->kotlin.Unit.INSTANCE);
        tap(controls,"Quality");
        if(tree(controls).stream().anyMatch(v->"ISO".equals(v.getContentDescription())))throw new AssertionError("unsupported ISO");
        fixture.setIsoRange(new android.util.Range<>(50,3200));
        fixture.setTimeRange(new android.util.Range<>(30000L,500000000L));
        fixture.setNear(10f);
        fixture.setCompensation(new android.util.Range<>(-3,3));
        fixture.setBalances(java.util.List.of(new kotlin.Pair<>("Auto",1),new kotlin.Pair<>("Daylight",5)));
        fixture.scene("Light trails");
        if(fixture.getIso()!=50||fixture.getNanos()!=400000000L)throw new AssertionError("light trails");
        fixture.scene("Macro");
        if(fixture.getDistance()<=0)throw new AssertionError("macro focus");
        fixture.scene("Landscape");
        if(fixture.getDistance()!=0f)throw new AssertionError("distant focus");
        fixture.setEvStep(1f/3f);
        fixture.scene("Street");
        if(fixture.getEv()!=-2)throw new AssertionError("street metering");
        fixture.scene("Video");
        int rate=fixture.getBitRate();
        fixture.scene("Cinema");
        if(fixture.getBitRate()<=rate)throw new AssertionError("cinema bitrate");
        fixture.scene("Photo");
        if(fixture.getNanos()!=0||fixture.getDistance()>=0)throw new AssertionError("mode leaked");
        WorkspaceKt.pro(m,fixture,controls,()->kotlin.Unit.INSTANCE);
        for(String tab:new String[]{"ISO","Shutter","EV","Focus","WB","Quality"}){
            tap(controls,tab);
            if(tree(controls).stream().filter(v->v instanceof SeekBar).count()!=1)throw new AssertionError(tab);
        }
        fixture.close();
        for(String menu:new String[]{"Guides","Film"}){
            tap(root,menu);settle();
            var dlg=org.robolectric.shadows.ShadowDialog.getLatestDialog();
            var sheet=dlg.getWindow().getDecorView();
            if(menu.equals("Guides")){
                for(int j=1;j<=13;j++){
                    var title=CompositionKt.getGuides().get(j).getFirst();
                    tap(sheet,title);settle();
                    if(m.getFinder().getLayoutId()!=j)throw new AssertionError(title);
                }
                tap(sheet,"Golden Ratio Grid");tap(sheet,"Flip");settle();
                if(!m.getFinder().getReverse())throw new AssertionError("flip");
                shot(sheet,"Guides");
            }else{
                tap(sheet,"Ember");settle();tap(sheet,"Ember");settle();
                shot(sheet,"Film23");
                if(tree(sheet).stream().filter(v->v instanceof ImageView).count()<7)throw new AssertionError("missing stock previews");
                if(m.getCameraStock()!=5)throw new AssertionError("Ember");
                tap(sheet,"Dune");settle();
                if(m.getCameraStock()!=6)throw new AssertionError("Dune");
                tap(sheet,"Noir");settle();
                if(m.getCameraStock()!=4)throw new AssertionError("film");
            }
            tap(sheet,"Done");settle();
        }
        for(int action:new int[]{MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL}){
            long pressTime=SystemClock.uptimeMillis();
            String hint=m.getTip().getText().toString();
            feed.dispatchTouchEvent(MotionEvent.obtain(pressTime,pressTime,MotionEvent.ACTION_DOWN,44,90,0));
            settle();
            if(!m.getTip().getText().toString().startsWith("Clean preview"))throw new AssertionError("hold for clean");
            feed.dispatchTouchEvent(MotionEvent.obtain(pressTime,SystemClock.uptimeMillis(),action,44,90,0));
            settle();
            if(m.getCameraStock()!=4||!hint.equals(m.getTip().getText().toString()))throw new AssertionError("film hold restore");
        }
        tap(root,"Guides");settle();tap(dialog(),"Frame in a Frame");settle();tap(dialog(),"Adjust guide");settle();
        View surface=tree(dialog()).stream().filter(v->"Move and resize guide".equals(v.getContentDescription())).findFirst().get();
        surface.dispatchTouchEvent(MotionEvent.obtain(100,100,0,100,100,0));
        surface.dispatchTouchEvent(MotionEvent.obtain(100,120,2,130,145,0));
        surface.dispatchTouchEvent(MotionEvent.obtain(100,140,1,130,145,0));
        tap(dialog(),"Shrink guide");tap(dialog(),"Rotate");tap(dialog(),"Lock");settle();
        shot(root,"Locked14");
        var pose=m.getFinder().getPose();
        if(pose.getX()<=0||pose.getY()<=0||pose.getZoom()>=1||pose.getDegrees()!=90)throw new AssertionError("move");
        for(int i=1;i<=13;i++)if(i!=3){
            m.getFinder().setLayoutId(i);
            if(m.getFinder().getPose().getZoom()!=1f)throw new AssertionError("leaked placement");
        }
        m.getFinder().setLayoutId(3);
        if(!pose.equals(m.getFinder().getPose()))throw new AssertionError("lost placement");
        tap(root,"Guides");settle();tap(dialog(),"Adjust guide");settle();tap(dialog(),"Reset");tap(dialog(),"Cancel");settle();
        if(!pose.equals(m.getFinder().getPose()))throw new AssertionError("cancel");
        tap(root,"Presets");settle();tap(dialog(),"Blue hour");settle();
        if(!"Blue hour".equals(m.getPrefs().getString("activePreset","")))throw new AssertionError("camera preset");
        tap(root,"Presets");settle();tap(dialog(),"Normal");settle();
        m.openPhoto(java.nio.file.Files.readAllBytes(new File("test.jpg").toPath()),0,true);
        m.getWorker().submit(()->{}).get();settle();
        if(m.getPreview()==null)throw new AssertionError("photo analysis");
        m.setMode(0);m.review();settle();
        tap(root,"Masks");settle();
        for(String kind:new String[]{"Radial","Linear","Linear","Brush"}){
            tap(root,"+ Mask");settle();tap(dialog(),kind);settle();
            View area=tree(root).stream().filter(v->v.getClass().getSimpleName().equals("MaskCanvas")).findFirst().get();
            shot(root,"Mask"+kind);
            for(int i=0;i<3;i++)area.dispatchTouchEvent(MotionEvent.obtain(0,i*10,new int[]{0,2,1}[i],area.getWidth()/2+i*32,area.getHeight()/2+i*12,0));
            settle();
        }
        tap(root,"Invert");settle();
        tap(root,"Light");settle();
        View localSlider=tree(root).stream().filter(v->v instanceof StripSlider).findFirst().get();
        for(int a:new int[]{0,1})localSlider.dispatchTouchEvent(MotionEvent.obtain(0,5,a,localSlider.getWidth()*.72f,localSlider.getHeight()*.6f,0));
        settle();shot(root,"MaskLight17");
        if(m.getGrade().get(0)!=0)throw new AssertionError("global exposure leak");
        tap(root,"Curve");settle();
        View graph=tree(root).stream().filter(v->v instanceof ToneCanvas).findFirst().get();
        for(int a:new int[]{0,2,1})graph.dispatchTouchEvent(MotionEvent.obtain(0,5,a,graph.getWidth()*.38f,graph.getHeight()*.7f,0));
        settle();shot(root,"MaskCurve17");
        tap(root,"Apply");settle();
        Grade masked=m.getGrade();
        if(masked.getMasks().get(3).getEdits().get(0)<=0||masked.getMasks().get(0).getEdits().get(0)!=0||masked.getMasks().get(3).getCurves().get(0).size()!=6)throw new AssertionError("layer isolation");
        Grade moved=WorkspaceKt.reframed(masked,m.getPreview(),new Framing(.8f,3f,.05f,0f,1.1f,.5f,.5f));
        if(moved.getMasks().size()!=4||moved.getMasks().get(0).getProjection().size()!=10)throw new AssertionError("remap");
        if(masked.getMasks().size()!=4||masked.getMasks().get(3).getStrokes().isEmpty())throw new AssertionError("layers");
        if(!masked.equals(WorkspaceKt.readEdit(WorkspaceKt.serializeEdit(masked))))throw new AssertionError("mask restore");
        tap(root,"Undo");settle();
        if(!m.getGrade().getMasks().isEmpty())throw new AssertionError("mask undo");
        tap(root,"Critique");settle();
        var help=org.robolectric.shadows.ShadowDialog.getLatestDialog();
        shot(dialog(),"Critique24");
        if(!help.isShowing())throw new AssertionError("Help");
        tap(help.getWindow().getDecorView(),"Apply Auto");settle();
        if(help.isShowing())throw new AssertionError("Apply Auto");
        var initialAuto=m.getGrade();
        tap(root,"Auto");settle();
        tap(dialog(),"Film print");settle();
        if(m.getGrade().getCurves().isEmpty())throw new AssertionError("print curve");
        tap(dialog(),"Cancel");settle();
        if(!m.getGrade().equals(initialAuto))throw new AssertionError("Auto cancel");
        m.setGroup(2);m.review();settle();
        tap(root,"Red");settle();
        if(m.getChannel()!=1)throw new AssertionError("red channel");
        m.setGrade(new Grade().adjusted(53,75));m.review();settle();
        shot(root,"Curves10");
        m.setGrade(new Grade().adjusted(0,20).adjusted(1,35));
        m.getPrefs().edit().putBoolean("hist",true).apply();
        m.setMode(3);m.review();settle();Thread.sleep(400);settle();
        var proof=tree(root).stream().filter(v->v instanceof Proof).findFirst().get();
        var hist=tree(root).stream().filter(v->v instanceof Histogram).findFirst().get();
        if(proof.getParent()==hist.getParent())throw new AssertionError("hist overlapping");
        Bitmap before=null;
        for(float frac:new float[]{0,.5f,1}){
            for(int a:new int[]{0,1})proof.dispatchTouchEvent(MotionEvent.obtain(0,0,a,proof.getWidth()*frac,300,0));
            settle();
            var b=shot(root,"Compare"+frac);
            int[] xy=new int[2];hist.getLocationInWindow(xy);
            Bitmap crop=Bitmap.createBitmap(b,xy[0],xy[1],hist.getWidth(),hist.getHeight());
            if(before!=null&&!crop.sameAs(before))throw new AssertionError("hist changed");
            before=crop;
        }
        tap(root,"RGB histogram");settle();
        if(hist.getVisibility()!=View.GONE)throw new AssertionError("hide");
        tap(root,"RGB histogram");settle();
        if(hist.getVisibility()!=View.VISIBLE)throw new AssertionError("show");
        m.setGroup(0);m.setMode(0);m.review();settle();
        m.setOriginal(java.nio.file.Files.readAllBytes(new File("test.jpg").toPath()));
        shot(root,"Studio11");
        var img=(PhotoView)tree(root).stream().filter(v->v instanceof PhotoView).findFirst().get();
        var old=m.getGrade();
        for(int i=0;i<3;i++)img.dispatchTouchEvent(MotionEvent.obtain(0,i*10,new int[]{0,2,1}[i],100+i*30,100,0));
        settle();
        if(m.getGrade().equals(old))throw new AssertionError("gesture");
        tap(root,"Editor options");settle();tap(dialog(),"Copy edits");settle();
        tap(root,"Editor options");settle();tap(dialog(),"Crop & perspective");settle();
        tap(root,"1:1");settle();shot(root,"Crop11");tap(root,"Apply");settle();
        if(m.getGrade().getFraming().getAspect()!=1f)throw new AssertionError("crop");
        tap(root,"Editor options");settle();tap(dialog(),"Spot removal");settle();
        var paint=tree(root).stream().filter(v->v instanceof ImageView).findFirst().get();
        paint.dispatchTouchEvent(MotionEvent.obtain(0,0,0,paint.getWidth()/2,paint.getHeight()/2,0));
        tap(root,"Apply");settle();
        if(m.getGrade().getSpots().isEmpty())throw new AssertionError("brush");
        tap(root,"Presets");settle();shot(dialog(),"Presets14");tap(dialog(),"Honey");settle();
        tap(root,"Presets");settle();tap(dialog(),"Woodland");settle();
        if(m.getGrade().getWoodland()!=96)throw new AssertionError("woodland");
        tap(root,"Woodland   96%   ·   Adjust");settle();tap(dialog(),"Use natural Auto");settle();
        if(m.getGrade().getWoodland()!=0)throw new AssertionError("natural");
        tap(root,"Presets");settle();tap(dialog(),"Honey");settle();
        var honey=m.getGrade();
        if(honey.get(6)!=16)throw new AssertionError("warmth");
        tap(root,"Presets");settle();tap(dialog(),"+   Save current edits");settle();
        ((EditText)tree(dialog()).stream().filter(v->v instanceof EditText).findFirst().get()).setText("Weekend");
        tap(dialog(),"Save preset");settle();
        tap(root,"Presets");settle();tap(dialog(),"Normal");settle();
        if(m.getGrade().get(6)!=0||m.getGrade().getFraming().getAspect()!=1f||m.getGrade().getSpots().isEmpty())throw new AssertionError("normal");
        tap(root,"Presets");settle();tap(dialog(),"Weekend");settle();
        if(!honey.equals(m.getGrade()))throw new AssertionError("preset round trip");
        var edits=m.getGrade();
        if(!edits.equals(WorkspaceKt.readEdit(WorkspaceKt.serializeEdit(edits))))throw new AssertionError("draft");
        tap(root,"Editor options");settle();tap(dialog(),"Paste edits");settle();
        if(m.getGrade().getSpots().isEmpty())throw new AssertionError("paste cleared spots");
        tap(root,"Editor options");settle();tap(dialog(),"Edit history");settle();
        tap(dialog(),"Starting point");settle();
        tap(root,"Masks");settle();tap(root,"+ Mask");settle();tap(dialog(),"Radial");settle();tap(root,"Apply");settle();
        old=m.getGrade();
        tap(root,"Export");settle();shot(dialog(),"Export11");tap(dialog(),"Done");settle();
        Bitmap dust=Bitmap.createBitmap(120,120,Bitmap.Config.ARGB_8888);
        dust.eraseColor(Color.WHITE);dust.setPixel(60,60,Color.BLACK);
        WorkspaceKt.heal(dust,List.of(new Dab(.5f,.5f,.04f)));
        if(dust.getPixel(60,60)!=Color.WHITE)throw new AssertionError("dust");
        var f=new Framing(.75f,6f,.12f,-.1f,1.2f,.4f,.6f);
        Bitmap cropped=WorkspaceKt.reframe(dust,f);
        if(Math.abs(cropped.getWidth()/(float)cropped.getHeight()-.75f)>.02f)throw new AssertionError("ratio");
        m.getWorker().submit(()->{}).get();
        if(!new File(m.getFilesDir(),"last-frame").exists())throw new AssertionError("draft missing");
        m.live();settle();tap(root,"Settings and drafts");settle();shot(root,"Settings11");
        tap(root,"Resume latest draft");
        for(int i=0;i<150&&m.getBusy();i++){Thread.sleep(60);settle();}
        settle();
        if(!m.getPage().equals("review")||!m.getGrade().equals(old))throw new AssertionError("draft recovery "+m.getPage());
        c.pause().stop().destroy();
    }
    View dialog(){return org.robolectric.shadows.ShadowDialog.getLatestDialog().getWindow().getDecorView();}
    void tap(View root,String item){
        tree(root).stream().filter(v->item.equals(v.getContentDescription())||v instanceof TextView&&item.equals(((TextView)v).getText().toString())).findFirst().orElseThrow(()->new AssertionError(item)).performClick();
    }
    Bitmap shot(View root,String name)throws Exception{
        Bitmap b=Bitmap.createBitmap(root.getWidth(),root.getHeight(),Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(b));
        try(FileOutputStream stream=new FileOutputStream(name+".png")){b.compress(Bitmap.CompressFormat.PNG,100,stream);}
        return b;
    }
}
