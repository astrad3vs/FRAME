package studio.frame

import android.Manifest
import android.app.Activity
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.hardware.*
import android.media.FaceDetector
import android.os.*
import android.provider.MediaStore
import android.view.*
import android.widget.*
import java.util.concurrent.Executors
import kotlin.math.*

@Suppress("DEPRECATION")
class Main:Activity(),SensorEventListener {
    val ink=Color.BLACK
    val cream=0xfff6f5f3.toInt()
    val sand=0xffbdbcc2.toInt()
    val prefs by lazy {getSharedPreferences("shoot",0)}
    val sensors by lazy {getSystemService(SENSOR_SERVICE) as SensorManager}
    val worker=Executors.newSingleThreadExecutor()
    var lens:Lens?=null
    var front=false
    var scouting=false
    private var closeQuick:(()->Unit)?=null
    private var specialMode=""
    private val videoMode get()=specialMode=="Video"||specialMode=="Cinema"
    private var sound=false
    private var stabilized:RectF?=null
    private var zoomWheel:ZoomWheel?=null
    private var navigator:ZoomMap?=null
    private fun rememberWide(){
        val map=navigator?:return
        val l=lens?:return
        if(l.zoom>1.6f||map.reference!=null||!l.view.isAvailable)return
        map.reference=runCatching{l.view.getBitmap(120,if(videoMode)213 else 160)}.getOrNull()
        map.origin=l.zoom
    }
    private var capturedCrop:Crop?=null
    private var follower:FollowCrop?=null
    private var touchingScout=false
    private var manualFrame=false
    private var captureMirror=false
    var guide=true
    var auto=true
    var cameraStock=0
    var cameraMix=85
    private var capturedLook=Grade()
    var tutorial=false
    var tried=false
    var cameraGranted=false
    var director=Director()
    var locked=false
    var tap:Spot?=null
    var zoomAnimation:android.animation.ValueAnimator?=null
    lateinit var finder:Finder
    lateinit var tip:TextView
    lateinit var zoomLabel:TextView
    lateinit var overlay:FrameLayout
    var grade=Grade()
    var autoValues=Grade()
    var channel=0
    val channelStart get()=if(channel==0)10 else 52+3*(channel-1)
    var autoSummary=""
    private var requireLaunchLock=false
    private var retake:String?=null
    private var reference:Bitmap?=null
    private var refMix=32
    private var matched:Grade?=null
    private var helpNotes=emptyList<String>()
    var latest:Bitmap?=null
    var latestGrade:Grade?=null
    var group=0
    var band=0
    @Volatile var generation=0
    val undo=mutableListOf<Grade>()
    val redo=mutableListOf<Grade>()
    private var detector:Subjects?=null
    @Volatile private var noModel=false
    private fun detect(image:Bitmap):List<Spot>{
        if(noModel)return emptyList()
        return try{
            val d=detector?:Subjects(assets).also{detector=it}
            d.detect(image)
        }catch(e:Throwable){
            android.util.Log.e("Frame","Object detection unavailable",e)
            noModel=true
            emptyList()
        }
    }
    var editMode=0
    var mode=0
    var wheel=1
    private var model:Aesthetic?=null
    private var modelFailed=false
    private fun score(block:(Aesthetic)->Float):Float?{
        if(modelFailed)return null
        return try{block(model?:Aesthetic(assets).also{model=it}).takeIf{it.isFinite()&&it in 1f..10f}}
        catch(e:Throwable){android.util.Log.e("Frame","NIMA unavailable",e);modelFailed=true;null}
    }
    private var imported=false
    private var scene=listOf<Int>()
    private var learned=false
    private var neutralAuto=Grade()
    private var naturalAuto=Grade()
    private var filmAuto=Grade()
    private fun autoResult(old:Grade,source:Grade=autoValues,amount:Int=100):Grade{
        if(amount==0)return Grade(stock=old.stock,mix=old.mix,framing=old.framing,spots=old.spots,masks=old.masks)
        return source.balanceFilm(old.stock,old.mix).autoAmount(amount)
            .copy(framing=old.framing,spots=old.spots,masks=old.masks)
    }
    private val learning get()=prefs.getBoolean("learning",false)
    private fun taste()=Taste(prefs.getString("taste","").orEmpty())
    private fun refreshAuto(){
        autoValues=if(learning)taste().predict(scene,neutralAuto) else neutralAuto
    }
    fun picker(){
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply{
            type="image/*";addCategory(Intent.CATEGORY_OPENABLE)
        },23)
    }
    override fun onActivityResult(request:Int,result:Int,data:Intent?){
        super.onActivityResult(request,result,data)
        if(request==72){if(result==RESULT_OK&&page=="welcome")enterStudio(true);return}
        if(request==51){
            if(result==RESULT_OK&&page=="review")data?.data?.takeIf{it.scheme=="content"}?.let{writePhoto(exportingEdit,it,false)}
            return
        }
        if(request==84&&result==RESULT_OK){
            val uri=data?.data?.takeIf{it.scheme=="content"}?:return
            busy=true;root("decoding").slot(label("Preparing reference…"),0,1f)
            worker.execute{
                val ref=runCatching{
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver,uri)){decoder,info,_->
                        decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
                        val size=info.size
                        decoder.setTargetSampleSize(max(1,(max(size.width,size.height)+799)/800))
                    }
                }.getOrNull()
                runOnUiThread{
                    if(!isDestroyed){
                        busy=false
                        if(ref==null)toast("Couldn’t read the reference") else {reference=ref;refMix=32}
                        live()
                    }
                }
            }
            return
        }
        if(request!=23||result!=RESULT_OK)return
        val uri=data?.data?:return
        loadImage(uri)
    }
    fun loadImage(uri:android.net.Uri){
        if(uri.scheme!="content")return
        page="decoding";busy=true
        root("decoding").slot(label("Opening photo…"),0,1f)
        worker.execute{
            val bytes=runCatching{
                contentResolver.openInputStream(uri)!!.use{input->
                    val buffer=ByteArray(65536);val out=java.io.ByteArrayOutputStream()
                    val cap=minOf(36L*1024*1024,Runtime.getRuntime().maxMemory()/8)
                    while(true){
                        val size=input.read(buffer);if(size<0)break
                        require(out.size()+size<=cap)
                        out.write(buffer,0,size)
                    }
                    out.toByteArray()
                }
            }.getOrNull()
            runOnUiThread{
                if(!isDestroyed){
                    if(bytes!=null)openPhoto(bytes,0,true)
                    else{busy=false;toast("Try a smaller photo");live()}
                }
            }
        }
    }
    var tilt=0f
    var page="home"
    var original:ByteArray?=null
    var preview:Bitmap?=null
    var busy=false
    var active=false
    fun dp(i:Int)=(resources.displayMetrics.density*i).roundToInt()
    fun row(vertical:Boolean=false)=LinearLayout(this).apply{orientation=if(vertical)1 else 0;gravity=Gravity.CENTER}
    fun LinearLayout.slot(v:View,h:Int,weight:Float=0f){
        addView(v,LinearLayout.LayoutParams(if(orientation==1)-1 else 0,dp(h),if(orientation==1)weight else 1f))
    }
    fun label(t:String,size:Int=15,color:Int=cream,left:Boolean=false)=TextView(this).apply{
        text=t;textSize=size.toFloat();setTextColor(color)
        includeFontPadding=false
        if(size>=17)typeface=Typeface.create("sans-serif-medium",0)
        if(size>=24)letterSpacing=-.035f
        gravity=if(left) Gravity.START or Gravity.CENTER_VERTICAL else Gravity.CENTER
        if(size>=24){ typeface=Typeface.DEFAULT_BOLD;letterSpacing=-.04f }
        if(size<=12)letterSpacing=.14f
    }
    fun pill(color:Int)=GradientDrawable().apply{
        cornerRadius=dp(32).toFloat()
        orientation=GradientDrawable.Orientation.TL_BR
        when(color){
            SURFACE,RAISED,INK,CHOSEN,0x2cffffff,MINT->{
                colors=when(color){
                    MINT->intArrayOf(0xfffff4cc.toInt(),MINT,0xffffb259.toInt())
                    CHOSEN->intArrayOf(0xee6b513a.toInt(),0xdd362732.toInt(),0xdd57412e.toInt())
                    0x2cffffff->intArrayOf(0x644e5270,0x363c445b,0x62564450)
                    RAISED->intArrayOf(0xed434449.toInt(),0xef232327.toInt(),0xea343332.toInt())
                    INK->intArrayOf(0xfa212124.toInt(),0xfa101012.toInt(),0xfa19191b.toInt())
                    else->intArrayOf(0xfa323337.toInt(),0xfa222326.toInt(),0xfa19191b.toInt(),0xfa201f20.toInt())
                }
                setStroke(maxOf(1,dp(1)),if(color==MINT)0x72ffffff else 0x26ffffff)
            }
            else->setColor(color)
        }
    }
    fun button(t:String,solid:Boolean=false,action:()->Unit)=label(t,16,if(solid)ink else cream).apply{
        typeface=Typeface.create("sans-serif-medium",0)
        if(solid)background=pill(MINT)
        pressMotion(this)
        foreground=android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x30ffffff),null,pill(WHITE))
        setOnClickListener{if(!busy)action()}
    }
    fun root(name:String):LinearLayout {
        val changed=page!=name
        release();page=name
        val r=row(true)
        val inset=dp(if(name=="live"||name=="review")0 else 12);r.setPadding(inset,0,inset,dp(6))
        val frame=FrameLayout(this)
        frame.setBackgroundColor(0xff090a0c.toInt());if(name!="review")glass(frame)
        frame.setOnApplyWindowInsetsListener{v,i->
            val b=i.getInsetsCompat()
            v.setPadding(b.left,b.top,b.right,b.bottom);i
        }
        frame.addView(r);setContentView(frame)
        if(changed&&android.animation.ValueAnimator.areAnimatorsEnabled()){
            r.alpha=.72f;r.translationY=dp(9).toFloat()
            r.animate().translationY(0f).alpha(1f).setDuration(240).start()
        }
        return r
    }
    fun WindowInsets.getInsetsCompat()=if(Build.VERSION.SDK_INT>=30)
        getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
        else Insets.of(systemWindowInsetLeft,systemWindowInsetTop,systemWindowInsetRight,systemWindowInsetBottom)
    override fun onCreate(b:Bundle?){
        super.onCreate(b)
        window.statusBarColor=ink;window.navigationBarColor=ink
        if(Build.VERSION.SDK_INT>=30)window.setDecorFitsSystemWindows(false)
        guide=prefs.getBoolean("guide",true)
        cameraStock=prefs.getInt("cameraStock",0).coerceIn(stocks.indices)
        cameraMix=prefs.getInt("cameraMix",85).coerceIn(0,100)
        auto=prefs.getBoolean("auto",true)
        if(!prefs.getBoolean("welcome10",false)||(prefs.getBoolean("deviceLogin",false)&&prefs.getBoolean("launchLock",true)))welcome() else page="live"
    }
    private fun policy(privacy:Boolean){
        sheet(if(privacy)"Privacy policy" else "Terms of use"){
            val text=if(privacy)"""FRAME by astrad3vs · 29 December 2026

Camera frames and selected images are analysed on this device for framing, grading and optional feedback. FRAME has no internet permission, analytics, ads or cloud account. Android verifies device sign-in. FRAME receives the result, never your PIN or biometric data.

One private draft containing the source image and latest edit is saved automatically. A new photo replaces it. Delete it or disable autosave in Settings. Copied edits contain only adjustment values.

Video saves to Movies/FRAME. Sound starts muted. Enabling the microphone requests optional permission for video audio. Camera and microphone permissions can be revoked in Android settings. Your chosen file provider may sync files separately. Exported images remain until you delete them. Original exports may include metadata.

Settings, favourites, saved looks and optional personalised Auto adjustments stay locally until cleared. Clear learned adjustments in Editor options. Clear app storage or uninstall to remove all local settings. This does not remove exported photos.

Privacy questions can go to github.com/astrad3vs/FRAME/issues. This is public. Do not post private information or photos."""
            else """FRAME by astrad3vs · 29 December 2026

Use FRAME only with images you may lawfully use. Respect the privacy and permissions of people you photograph. Your images remain yours. FRAME does not claim rights to them.

This preview can make mistakes. Check edits and keep originals before relying on exports. Local sign-in stays active until sign-out. Launch lock optionally checks the screen lock on each new launch. It does not encrypt your gallery or create an online account.

You may stop using FRAME at any time. These terms do not limit your statutory rights. Third-party components retain their own licences. Contact github.com/astrad3vs/FRAME/issues for support."""
            addView(label(text,15,cream,true).apply{setLineSpacing(dp(4).toFloat(),1f)},-1,-2)
        }
    }
    private fun enterStudio(device:Boolean){
        prefs.edit().putBoolean("welcome10",true).putBoolean("deviceLogin",device).putBoolean("launchLock",device&&requireLaunchLock).apply()
        page="live"
        if(active)openStudio()
    }
    private fun openStudio(){
        cameraGranted=checkSelfPermission(Manifest.permission.CAMERA)==0
        if(cameraGranted)live() else permission()
    }
    @Suppress("DEPRECATION")
    private fun welcome(){
        val locked=prefs.getBoolean("deviceLogin",false)
        requireLaunchLock=locked&&prefs.getBoolean("launchLock",false)
        val root=root("welcome")
        root.setPadding(0,0,0,0)
        val content=row(true)
        root.slot(ScrollView(this).apply{isFillViewport=true;addView(content)},0,1f)
        val hero=FrameLayout(this)
        hero.addView(Dawn(this).apply{
            scaleX=1.08f;scaleY=1.08f
            animate().scaleX(1f).scaleY(1f).setDuration(1200).start()
        })
        hero.addView(row().apply{
            addView(Badge(this@Main,"mark").apply{background=surface(ink,14)},dp(50),dp(50))
            addView(label("FRAME",20,WHITE).apply{letterSpacing=.16f},dp(112),dp(54))
        },FrameLayout.LayoutParams(-2,-2,Gravity.START or Gravity.BOTTOM).apply{
            leftMargin=dp(24);bottomMargin=dp(10)
        })
        content.slot(hero,260,1f)
        val card=row(true).apply{setPadding(dp(24),0,dp(24),dp(16))}
        content.addView(card,-1,-2)
        card.slot(label(if(locked)"Welcome back" else "Find your light.",35,WHITE,true),62)
        card.slot(label(if(locked)"Verify once to stay signed in, or keep the launch lock below." else "Shoot and edit offline. Verify once with Android to stay signed in, or use guest mode.",15,sand,true),76)
        val agree=CheckBox(this).apply{
            buttonTintList=android.content.res.ColorStateList.valueOf(MINT);minHeight=dp(48)
            text="I agree to the terms and have read the privacy policy."
            setTextColor(WHITE);textSize=14f
        }
        if(!locked)card.addView(agree,-1,-2)
        card.addView(CheckBox(this).apply{
            text="Require screen lock each launch"
            isChecked=requireLaunchLock
            buttonTintList=android.content.res.ColorStateList.valueOf(MINT)
            setTextColor(WHITE);minHeight=dp(48)
            setOnCheckedChangeListener{_,checked->requireLaunchLock=checked}
        },-1,-2)
        card.slot(View(this),10)
        fun accepted()=if(locked||agree.isChecked)true else{toast("Review and accept the terms first.");false}
        card.slot(button("Sign in with device",true){
            if(accepted()){
                val intent=getSystemService(android.app.KeyguardManager::class.java)
                    .createConfirmDeviceCredentialIntent("FRAME","Confirm your screen lock")
                if(intent==null)toast("Set up a screen lock in Android settings first.")
                else startActivityForResult(intent,72)
            }
        }.apply{background=pill(MINT)},54)
        card.slot(View(this),12)
        if(!locked)card.slot(button("Continue as guest"){if(accepted())enterStudio(false)}.apply{
            background=pill(ink).apply{setStroke(dp(1),0xff696660.toInt())}
        },54)
        card.slot(row().apply{
            slot(button("Terms of use"){policy(false)}.apply{textSize=14f;setTextColor(MINT)},48)
            slot(button("Privacy policy"){policy(true)}.apply{textSize=14f;setTextColor(MINT)},48)
        },60)
        card.translationY=dp(14).toFloat();card.alpha=0f
        card.animate().translationY(0f).alpha(1f).setDuration(350).start()
    }
    fun toast(msg:String)=Toast.makeText(this,msg,Toast.LENGTH_SHORT).show()
    fun release(){
        closeQuick=null
        counting=false
        zoomWheel=null;navigator=null
        zoomAnimation?.cancel();zoomAnimation=null
        lens?.close();lens=null;sensors.unregisterListener(this)
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    override fun onResume(){
        super.onResume();active=true
        if(page=="live")openStudio()
    }
    fun permission(){
        val r=root("live")
        r.slot(label("FRAME",24).apply{letterSpacing=.16f},72)
        r.slot(HorizonArt(this),0,1f)
        r.slot(label("Allow camera access to see live suggestions.\nYour photos stay on this device.",16,sand),100)
        fun ask(){tried=true;requestPermissions(arrayOf(Manifest.permission.CAMERA),1)}
        r.slot(button("Allow camera",true){ask()},52)
        r.slot(button("App settings"){startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:$packageName")))},56)
        r.slot(button("Settings & drafts"){settings()},50)
        r.slot(button("Edit a photo"){picker()},54)
        if(!tried)ask()
    }
    override fun onRequestPermissionsResult(code:Int,p:Array<out String>,result:IntArray){
        super.onRequestPermissionsResult(code,p,result)
        if(code==72){
            sound=result.firstOrNull()==0
            if(!sound)toast("Recording without sound")
            if(active&&page=="live")live()
            return
        }
        if(result.firstOrNull()==0&&active)live()
    }
    override fun onPause(){active=false;release();super.onPause()}
    override fun onDestroy(){generation++;worker.execute{detector?.close();model?.close()};worker.shutdown();super.onDestroy()}
    override fun onBackPressed(){
        if(!busy)when{
            closeQuick!=null->closeQuick?.invoke()
            lens?.recording==true->{
                toast(if(lens?.finishVideo()==true)"Saved to Movies/FRAME" else "Could not save clip")
                live()
            }
            page=="geometry"||page=="masks"->review()
            page=="settings"||page=="roll"->live()
            page=="review"->leave()
            tutorial->endTour()
            else->finish()
        }
    }
    override fun onAccuracyChanged(s:Sensor?,a:Int){}
    override fun onSensorChanged(e:SensorEvent){
        if(e.sensor.type==Sensor.TYPE_GYROSCOPE){
            lens?.motion(e.timestamp,e.values[0],e.values[1]);return
        }
        val x=e.values[0];val y=e.values[1]
        if(y>3)tilt=.8f*tilt+.2f*Math.toDegrees(atan2(x,y).toDouble()).toFloat()
        finder.tilt=if(y>3)tilt else null
        finder.invalidate()
    }
    fun badge(type:String,desc:String,on:Boolean=false,act:()->Unit)=Badge(this,type).apply{
        contentDescription=desc;lit=on
        if(page!="review"&&page!="live"&&type !in listOf("mark","shutter","gallery","flip"))
            background=android.graphics.drawable.InsetDrawable(pill(SURFACE),dp(5))
        setOnClickListener{
            if(!busy){
                animate().scaleX(.84f).scaleY(.84f).setDuration(70).withEndAction{
                    animate().scaleX(1f).scaleY(1f).setDuration(115).start()
                }.start()
                act()
            }
        }
    }
    fun appear(v:View){
        if(!android.animation.ValueAnimator.areAnimatorsEnabled())return
        v.alpha=.42f;v.translationY=dp(14).toFloat()
        v.animate().alpha(1f).translationY(0f).setDuration(265).setInterpolator(android.view.animation.PathInterpolator(.18f,.8f,.2f,1f)).start()
    }
    fun endTour(){
        tutorial=false;overlay.removeAllViews()
        prefs.edit().putBoolean("tour2",true).apply()
        reset()
    }
    fun tour(step:Int=0){
        if(step>=3){endTour();return}
        tutorial=true;overlay.removeAllViews()
        val card=row(true)
        card.background=pill(0xf2121616.toInt()).apply{cornerRadius=dp(18).toFloat()}
        card.setPadding(dp(16),dp(12),dp(16),dp(4))
        val heads=listOf("Find a subject","Line up the shot","Make it yours")
        val tips=listOf("A gold dot marks the subject. Tap anywhere to choose a different one.",
            "Pan until the dot meets the fixed centre guide. Hold still for auto zoom or pinch to take control.",
            "Choose Guides and Film before shooting. After capture, drag the divider in Compare and save a copy.")
        card.slot(label("0${step+1} / 03     "+heads[step],16,MINT,true),30)
        card.slot(label(tips[step],14,WHITE,true),78)
        card.slot(row().apply{
            slot(button("Skip"){endTour()},46)
            slot(button(if(step==2)"Done" else "Next",true){tour(step+1)},44)
        },52)
        if(overlay.height>=dp(295)){
            val lesson=Lesson(this,step)
            overlay.addView(lesson,FrameLayout.LayoutParams(dp(166),dp(96),Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply{
                topMargin=(overlay.height-dp(290))/2
            })
        }
        overlay.addView(card,FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM))
        appear(card)
    }
    fun collapseCrop(){
        follower=null;touchingScout=false;manualFrame=false
        zoomAnimation?.cancel()
        finder.expanded=false;finder.scanStart=0
        lens?.view?.setTransform(null)
        finder.invalidate();updateZoom()
    }
    fun rescan(){
        collapseCrop()
        director=Director();locked=false;finder.proposal=null;finder.point=null;finder.locked=false
        finder.invalidate();hintUntil=0;tip.text="Finding a shot…"
    }
    fun reset(){
        collapseCrop()
        zoomAnimation?.cancel()
        director=Director();locked=false;tap=null
        finder.proposal=null;finder.locked=false;finder.guiding=guide&&!scouting;finder.point=null;finder.invalidate()
        if(lens?.ready==true)lens?.aim(1f)
        updateZoom()
        tip.text=if(scouting)"Finding a shot…" else if(guide)"Looking for a subject…" else "Tap to focus  ·  Pinch to zoom"
    }
    fun updateZoom(){
        val z=lens?.zoom?:1f
        zoomLabel.text=zoomText(z)
        zoomWheel?.let{it.value=z;it.invalidate()}
        navigator?.let{
            it.ratio=z
            if(z<=1.01f)it.reference=null
            it.visibility=if(z>=3f&&it.reference!=null&&!scouting)View.VISIBLE else View.GONE
            it.invalidate()
        }
    }
    private fun zoomText(z:Float)=java.lang.String.format(java.util.Locale.US,"%.2f",z).trimEnd('0').trimEnd('.')+"×"
    private fun zoomKey(v:TextView,active:Boolean){
        v.background=android.graphics.drawable.InsetDrawable(pill(if(active)WHITE else 0x99000000.toInt()).apply{
            setStroke(dp(1),0x42ffffff)
        },dp(5))
        v.setTextColor(if(active)Color.BLACK else WHITE)
        v.textSize=12f;v.setSingleLine()
        v.setAutoSizeTextTypeUniformWithConfiguration(9,13,1,android.util.TypedValue.COMPLEX_UNIT_SP)
    }
    fun live(){
        generation++;pendingDrag=null;original=null;preview=null;latest=null;latestGrade=null
        if(!active){page="live";return}
        if(!cameraGranted){permission();return}
        follower=null;touchingScout=false;manualFrame=false
        val r=root("live")
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val mark=badge("mark","FRAME tutorial",true){if(lens?.recording!=true)tour()}
        mark.scaleX=.3f;mark.scaleY=.3f;mark.rotation=-55f
        mark.animate().scaleX(1f).scaleY(1f).rotation(0f).setDuration(280).setInterpolator(android.view.animation.DecelerateInterpolator()).start()
        val top=row().apply{background=surface(INK,26);setPadding(dp(4),0,dp(4),0)}
        top.addView(mark,dp(48),dp(48))
        top.slot(label("FRAME",17,cream,true).apply{setSingleLine();setAutoSizeTextTypeUniformWithConfiguration(10,18,1,android.util.TypedValue.COMPLEX_UNIT_SP);typeface=Typeface.DEFAULT_BOLD;letterSpacing=.085f},48)
        val smart=label("Auto zoom",13).apply{
            setOnClickListener{
                if(scouting){if(!counting)rescan();return@setOnClickListener}
                auto=!auto;prefs.edit().putBoolean("auto",auto).apply()
                setTextColor(if(auto)MINT else sand);text=if(auto)"Auto zoom" else "Zoom off";reset()
            }
        }
        smart.background=android.graphics.drawable.InsetDrawable(pill(CHOSEN),0,dp(7),0,dp(7));top.addView(smart,dp(78),dp(48))
        val v=TextureView(this)
        fun previewLook(){
            if(!videoMode)v.setLayerPaint(monitor(cameraStock,cameraMix,specialMode))
        }
        val telemetry=label("",12,MINT).apply{
            background=pill(0xc9090910.toInt());typeface=Typeface.MONOSPACE
            setPadding(dp(10),0,dp(10),0);visibility=View.GONE
            setSingleLine();isClickable=false
        }
        val liveGraph=Histogram(this).apply{visibility=View.GONE;contentDescription="Master RGB histogram"}
        val warnings=ExposureMap(this).apply{visibility=View.GONE}
        fun readout(){
            if(active&&v.isAvailable&&warnings.visibility==View.VISIBLE)runCatching{warnings.update(v)}
            val l=lens
            telemetry.visibility=if(specialMode.isEmpty()||l==null||!l.ready)View.GONE else View.VISIBLE
            liveGraph.visibility=if(specialMode=="Master"&&l?.ready==true)View.VISIBLE else View.GONE
            if(l==null||!l.ready||specialMode.isEmpty())return
            if(liveGraph.visibility==View.VISIBLE&&v.isAvailable&&active){
                runCatching{v.getBitmap(130,112)}.getOrNull()?.let{liveGraph.update(it);it.recycle()}
            }
            val time=l.meteredTime
            val speed=if(time>=100000000)"${time/1000000} ms" else "1/${1000000000L/time.coerceAtLeast(1L)}"
            val type=when{
                l.nativeScene->"SCENE"
                l.mode=="Master"->"Q100"
                l.mode=="Light trails"&&l.nanos<100000000L->"STACK"
                l.distance>=0->"MF"
                l.mode=="Light trails"->"LONG"
                else->"LOOK"
            }
            telemetry.text=if(l.movie)"${l.videoHeight}p  /  ${l.fps} fps  /  ${l.bitRate/1000000} Mbps"
                else "$type  /  ISO ${l.meteredIso}  /  $speed"
        }
        v.post(object:Runnable{
            override fun run(){
                if(!v.isAttachedToWindow||page!="live")return
                readout();v.postDelayed(this,500)
            }
        })
        val modeRail=HorizontalScrollView(this).apply{
            isHorizontalScrollBarEnabled=false;isFillViewport=true
            contentDescription="Shooting modes"
        }
        val quick=row().apply{isClickable=true}
        val controls=HorizontalScrollView(this).apply{
            visibility=View.GONE;isHorizontalScrollBarEnabled=false;isFillViewport=true
            contentDescription="Quick controls";addView(quick)
        }
        val dock=FrameLayout(this).apply{
            addView(modeRail,-1,-1);addView(controls,-1,-1)
        }
        lateinit var tray:Badge
        fun toggleQuick(open:Boolean){
            // The outgoing controls must stop receiving taps before the incoming ones animate.
            val outgoing=if(open)modeRail else controls
            val incoming=if(open)controls else modeRail
            outgoing.animate().cancel();outgoing.visibility=View.GONE
            incoming.animate().cancel();incoming.visibility=View.VISIBLE
            if(open)controls.scrollTo(0,0)
            tray.lit=open||timerSeconds>0;tray.invalidate()
            tray.isSelected=open
            closeQuick=if(open){{toggleQuick(false)}}else null
            if(android.animation.ValueAnimator.areAnimatorsEnabled()){
                incoming.alpha=.2f;incoming.translationX=dp(if(open)22 else -22).toFloat()
                incoming.animate().alpha(1f).translationX(0f).setDuration(210)
                    .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
            }else{incoming.alpha=1f;incoming.translationX=0f}
        }
        tray=badge("settings","Timer, grid, level and pro controls"){
            if(!counting)toggleQuick(controls.visibility!=View.VISIBLE)
        }
        top.addView(tray,dp(48),dp(48))
        top.addView(badge("options","Settings and drafts"){if(lens?.recording!=true)settings()},dp(48),dp(48))
        r.slot(top,52)

        val holder=FrameLayout(this)
        r.slot(holder,0,1f)
        finder=Finder(this).apply{
            layoutId=prefs.getInt("layoutGuide",if(prefs.getBoolean("grid",true))1 else 0).coerceIn(guides.indices)
            reverse=prefs.getBoolean("reverseGuide",false);guiding=guide
        }
        overlay=FrameLayout(this)
        tip=label("Opening camera…",15,cream)
        tip.textSize=13f;tip.setTextColor(sand)

        val ghost=ImageView(this).apply{
            scaleType=ImageView.ScaleType.CENTER_CROP
            setImageBitmap(reference);alpha=refMix/100f
            importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val proPanel=row(true).apply{visibility=View.GONE}
        val hintBar=row()
        fun closePro(){
            proPanel.visibility=View.GONE;hintBar.visibility=View.VISIBLE
            if(scouting&&!finder.expanded)rescan()
        }
        val gridIcon=badge("grid","Guides"){}.apply{background=android.graphics.drawable.InsetDrawable(pill(0xcc09090c.toInt()),dp(5))}
        finder.level=prefs.getBoolean("level",true)
        fun quickRow(){
            gridIcon.lit=finder.layoutId!=0;gridIcon.invalidate()
            quick.removeAllViews();tray.lit=controls.visibility==View.VISIBLE||timerSeconds>0;tray.invalidate()
            fun key(t:String,on:Boolean,f:()->Unit){
                val kind=when(t){"Grid"->"grid";"Level"->"level";"Pro"->"settings";"Vision"->"vision";"Zebra"->"zebra";else->"timer"}
                quick.addView(row(true).apply{
                    contentDescription=t;isSelected=on
                    addView(Badge(this@Main,kind).apply{lit=on},dp(26),dp(26))
                    addView(label(t,12,if(on)MINT else cream).apply{letterSpacing=.02f},-2,dp(19))
                    setOnClickListener{if(!busy)f()}
                    pressMotion(this)
                },LinearLayout.LayoutParams(dp(50),dp(50),1f))
            }
            key(if(timerSeconds==0)"Timer" else "${timerSeconds}s",timerSeconds>0){
                timerSeconds=when(timerSeconds){0->3;3->10;else->0};quickRow()
            }
            key("Grid",finder.layoutId!=0){
                if(finder.layoutId!=0){prefs.edit().putInt("priorGuide",finder.layoutId).apply();finder.layoutId=0}
                else finder.layoutId=prefs.getInt("priorGuide",1).coerceIn(1,guides.lastIndex)
                prefs.edit().putInt("layoutGuide",finder.layoutId).apply()
                finder.invalidate();quickRow()
            }
            key("Level",finder.level){
                finder.level=!finder.level;finder.invalidate();prefs.edit().putBoolean("level",finder.level).apply();quickRow()
            }
            val l=lens
            if(l?.flashAvailable==true){
                quick.addView(badge("torch",if(l.torch)"Turn light off" else "Turn light on",l.torch){
                    l.torch=!l.torch
                    if(!l.aim(l.zoom)){l.torch=!l.torch;toast("Light unavailable")}
                    quickRow()
                },dp(48),dp(48))
            }
            if(l!=null&&!videoMode)key("Pro",l.iso>0||l.distance>=0||l.kelvin>0||l.balance!=1||l.ev!=0){
                if(!l.ready||counting)return@key
                closeQuick?.invoke()
                if(proPanel.visibility==View.VISIBLE){closePro();return@key}
                if(tutorial)endTour()
                if(finder.expanded)collapseCrop()
                hintBar.visibility=View.GONE;proPanel.visibility=View.VISIBLE
                pro(l,proPanel){closePro();quickRow()}
            }
            if(!videoMode&&!scouting)key("Vision",reference!=null){
                toggleQuick(false)
                sheet("Vision"){dlg->
                    slot(label("Align a reference over your camera. Only your shot is saved. Tap Auto twice in the editor to match its tones.",15,sand,true),86)
                    if(reference!=null){
                        slot(dial("Overlay",refMix,0,75,{"$it%"}){refMix=it;ghost.alpha=it/100f},74)
                        slot(button("Clear reference"){reference=null;ghost.setImageDrawable(null);dlg.dismiss();quickRow()},48)
                    }
                    slot(button(if(reference==null)"Choose reference" else "Change reference",true){
                        dlg.dismiss()
                        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply{
                            type="image/*";addCategory(Intent.CATEGORY_OPENABLE)
                        },84)
                    },52)
                }
            }
            if(!videoMode&&!scouting)key("Zebra",warnings.visibility==View.VISIBLE){
                val on=warnings.visibility!=View.VISIBLE
                warnings.visibility=if(on)View.VISIBLE else View.GONE
                if(on)toast("Red · bright clipping     Blue · deep shadows")
                readout();quickRow()
            }
            quick.addView(button("Done"){toggleQuick(false)}.apply{
                textSize=13f;setTextColor(MINT);contentDescription="Close quick controls"
            },dp(54),dp(50))
        }
        quickRow()
        val film=FrameLayout(this).apply{
            contentDescription="Film"
            addView(Dawn(this@Main).apply{
                background=pill(INK);clipToOutline=true
            },FrameLayout.LayoutParams(dp(38),dp(38),Gravity.CENTER))
            pressMotion(this)
        }
        val recipesKey=button("Presets"){}.apply{
            textSize=13f;contentDescription="Presets";background=null
            setSingleLine();ellipsize=android.text.TextUtils.TruncateAt.END
        }
        fun showSelection(){
            previewLook()
            quickRow()
            val recipe=prefs.getString("activePreset","Normal")
            recipesKey.text=if(recipe=="Normal")"Presets" else recipe
            recipesKey.setTextColor(if(recipe=="Normal")WHITE else MINT)
            film.getChildAt(0).setLayerType(View.LAYER_TYPE_HARDWARE,monitor(cameraStock,cameraMix))
            film.tooltipText=stocks[cameraStock]
            film.getChildAt(0).apply{
                background=pill(INK).apply{cornerRadius=dp(12).toFloat()}
                foreground=pill(Color.TRANSPARENT).apply{cornerRadius=dp(12).toFloat();setStroke(dp(1),if(cameraStock==0)WHITE else MINT)}
            }
            gridIcon.tooltipText=guides[finder.layoutId].first
            finder.invalidate()
        }
        recipesKey.setOnClickListener{if(!busy){closeQuick?.invoke();presets(v,::showSelection)}}
        top.addView(recipesKey,2,LinearLayout.LayoutParams(dp(66),dp(48)))
        if(resources.configuration.screenWidthDp<360){
            top.removeView(recipesKey)
            // Keep the preview clear when the header cannot fit a second pill.
            r.addView(recipesKey,1,LinearLayout.LayoutParams(-1,dp(48)))
        }
        film.setOnClickListener{if(!busy){closeQuick?.invoke();if(tutorial)endTour();collection(v,true,::showSelection)}}
        gridIcon.setOnClickListener{if(!busy){closeQuick?.invoke();if(tutorial)endTour();collection(v,false,::showSelection)}}
        showSelection()
        if(videoMode){
            recipesKey.visibility=View.GONE
            film.removeAllViews()
            film.contentDescription="Microphone"
            film.addView(label(if(sound)"Mic on" else "Muted",12,if(sound)MINT else WHITE).apply{background=pill(0xcc09090c.toInt())},-1,-1)
            film.setOnClickListener{
                if(lens?.recording==true)toast("Stop recording before changing sound")
                else if(!sound&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=0)
                    requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),72)
                else{sound=!sound;live()}
            }
        }
        val photo=button("Photo"){}
        val guided=button("Director"){}
        val scout=button("Scout"){}
        val more=button("More"){}
        val dial=ZoomWheel(this).apply{visibility=View.GONE;contentDescription="Drag left to zoom in"}
        zoomWheel=dial
        val map=ZoomMap(this).apply{
            visibility=View.GONE;contentDescription="Hide zoom reference"
            setOnClickListener{reference=null;visibility=View.GONE}
        }
        navigator=map
        dial.setRatio={z->
            val l=lens
            if(l!=null&&l.ready&&!counting){
                rememberWide();zoomAnimation?.cancel()
                if(l.aim(z)){
                    locked=true;finder.locked=true;finder.point=null;finder.invalidate()
                    updateZoom()
                    val mm=if(l.focal>0)" · ≈${(l.focal*l.zoom).roundToInt()} mm equiv." else ""
                    if(!l.recording)tip.text=zoomText(l.zoom)+mm
                }
            }
        }

        fun refresh(){
            ghost.visibility=if(scouting)View.GONE else View.VISIBLE
            if(scouting)warnings.visibility=View.GONE
            previewLook();readout()
            more.text=specialMode.ifEmpty{"More"}
            val activeMode=when{scouting->scout;guide->guided;specialMode.isNotEmpty()->more;else->photo}
            for(key in listOf(photo,guided,scout,more)){
                key.isSelected=key===activeMode
                key.background=if(key.isSelected)activeTab() else null
                key.setTextColor(if(key.isSelected)INK else 0xffc1c3c8.toInt())
                key.setShadowLayer(0f,0f,0f,0)
            }
            modeRail.post{modeRail.smoothScrollTo(activeMode.left-(modeRail.width-activeMode.width)/2,0)}
            smart.visibility=if(guide)View.VISIBLE else View.GONE
            zoomLabel.tooltipText=if(scouting)"Hold for crop sizes" else "Hold for zoom dial"
            if(scouting){smart.text="Rescan";smart.setTextColor(MINT);return}
            smart.text=if(auto)"Auto zoom" else "Zoom off"
            smart.setTextColor(if(auto)MINT else sand)
        }
        fun firstHint(){
            val id=if(scouting)2 else if(guide)1 else 0
            if(!prefs.getBoolean("hint$id",false)&&!tutorial&&prefs.getBoolean("tour2",false)){
                hintUntil=SystemClock.elapsedRealtime()+2300
                tip.text=listOf("Photo  ·  Tap to focus and adjust light","Director  ·  Follow one framing tip at a time","Scout  ·  Capture the bright frame inside the scene")[id]
                prefs.edit().putBoolean("hint$id",true).apply()
            }
        }
        var syncZoom:()->Unit={}
        fun activate(name:String){
            val l=lens?:return
            if(!l.ready)return
            l.scene(name.ifEmpty{if(scouting)"Scout" else if(guide)"Director" else "Photo"});reset()
            when(name){
                "Master","Light trails"->{
                    if(name=="Light trails"&&l.nanos<100000000L){tip.text="3 s preview stack  ·  Use a tripod";return}
                    hintBar.visibility=View.GONE;proPanel.visibility=View.VISIBLE
                    pro(l,proPanel){closePro();quickRow()}
                }
                "Macro"->tip.text=if(l.near>0)"Near focus  ·  Adjust Focus in Pro" else "Fixed focus  ·  Move back for sharpness"
                "Video","Cinema"->tip.text="$name  ·  ${l.fps} fps  ·  Tap shutter to record"
                "Night"->tip.text="Night  ·  Brace the phone"
                "Landscape"->tip.text="Landscape  ·  Align the horizon"
                "Portrait"->tip.text="Portrait  ·  Tap the nearest eye"
                "Street"->tip.text="Street  ·  Tap your subject"
            }
            quickRow()
        }
        fun switch(on:Boolean,scan:Boolean=false,name:String=""){
            if(counting||lens?.recording==true||lens?.pending==true)return
            val reopen=videoMode||name=="Video"||name=="Cinema"
            val prior=specialMode
            specialMode=name;dial.visibility=View.GONE
            if(proPanel.visibility==View.VISIBLE)closePro()
            hintUntil=0
            closeQuick?.invoke()
            scouting=scan;guide=on;quickRow()
            lens?.mode=name.ifEmpty{if(scan)"Scout" else if(on)"Director" else "Photo"}
            appear(if(name.isNotEmpty())more else if(scan)scout else if(on)guided else photo)
            prefs.edit().putBoolean("guide",guide).apply()
            if(reopen){live();return}
            if(tutorial)endTour()
            if(name.isNotEmpty()||prior.isNotEmpty()){
                if(lens?.ready==true)activate(name) else reset()
            }else reset()
            refresh();syncZoom();if(name.isEmpty())firstHint()
        }
        more.setOnClickListener{
            if(lens?.recording!=true&&!counting)modeCards(specialMode){switch(false,false,it)}
        }
        photo.setOnClickListener{switch(false)}
        guided.setOnClickListener{switch(true)}
        scout.setOnClickListener{switch(true,true)}
        zoomLabel=label("1×",15,MINT).apply{setOnClickListener{reset()};contentDescription="Reset zoom and guidance"}
        val zoomRow=row().apply{background=surface(SURFACE,26)}
        zoomKey(zoomLabel,true)
        zoomLabel.setOnLongClickListener{
            if(tutorial||counting)return@setOnLongClickListener false
            if(!scouting){
                dial.visibility=if(dial.visibility==View.VISIBLE)View.GONE else View.VISIBLE
                if(dial.visibility==View.VISIBLE)appear(dial)
                return@setOnLongClickListener true
            }
            sheet("Scout crop"){dlg->
                for(scale in listOf(.7f,.5f,1f/3f)){
                    slot(button(zoomText(1f/scale)+" crop"){
                        dlg.dismiss();collapseCrop()
                        val a=finder.proposal
                        val cx=a?.let{it.left+it.scale*W/2}?:W*.5f
                        val cy=a?.let{it.top+it.scale*H/2}?:H*.5f
                        director=Director();locked=true;manualFrame=true
                        finder.proposal=Crop((cx-W*scale/2).roundToInt().coerceIn(0,(W*(1-scale)).toInt()),
                            (cy-H*scale/2).roundToInt().coerceIn(0,(H*(1-scale)).toInt()),0f,scale)
                        finder.invalidate();tip.text="Drag the frame or tap to reframe"
                    },50)
                }
            }
            true
        }
        syncZoom={
            zoomRow.removeAllViews()
            val l=lens
            fun key(z:Float){
                val b=button(zoomText(z)){
                    if(l==null||!l.ready||counting||tutorial)return@button
                    collapseCrop()
                    director=Director();locked=true
                    finder.proposal=null;finder.point=null;finder.locked=true;finder.invalidate()
                    rememberWide()
                    val initialZoom=l.zoom
                    val travel=ln(z/initialZoom)
                    tip.text="Zooming to "+zoomText(z)
                    zoomAnimation=android.animation.ValueAnimator.ofFloat(0f,1f).apply{
                        duration=300
                        interpolator=android.view.animation.PathInterpolator(.22f,.78f,.24f,1f)
                        addUpdateListener{anim->
                            if(lens!==l||!l.ready){anim.cancel();return@addUpdateListener}
                            val f=anim.animatedValue as Float
                            if(!l.aim(if(f>=1f)z else initialZoom*exp(travel*f))){
                                anim.cancel();locked=!scouting;finder.locked=locked
                                tip.text="Zoom unavailable";return@addUpdateListener
                            }
                            updateZoom()
                            if(f>=1f){
                                locked=!scouting;finder.locked=locked
                                tip.text=if(scouting)"Looking…" else "Tap the white value to reset"
                            }
                        }
                        start()
                    }
                }
                zoomKey(b,false)
                zoomRow.addView(b,dp(48),dp(48))
            }
            dial.low=l?.minimum?:1f;dial.high=l?.maximum?:1f
            val stops=zoomStops(l?.minimum?:1f,l?.maximum?:1f)
            if(l!=null)zoomLabel.contentDescription="Reset zoom and guidance, range "+zoomText(l.minimum)+" to "+zoomText(l.maximum)
            stops.filter{it<1f}.forEach(::key)
            zoomRow.addView(zoomLabel,dp(48),dp(48))
            stops.filter{it>1f}.forEach(::key)
        }
        syncZoom()
        val modes=row().apply{
            setPadding(dp(8),0,dp(8),0)
            addView(photo,LinearLayout.LayoutParams(dp(62),dp(48),1f))
            addView(guided,LinearLayout.LayoutParams(dp(83),dp(48),1f))
            addView(scout,LinearLayout.LayoutParams(dp(60),dp(48),1f))
            more.setSingleLine();more.setAutoSizeTextTypeUniformWithConfiguration(10,13,1,android.util.TypedValue.COMPLEX_UNIT_SP)
            addView(more,LinearLayout.LayoutParams(dp(88),dp(48),1f))
        }
        modeRail.addView(modes)
        listOf(photo,guided,scout,more).forEach{
            it.textSize=12f;it.isAllCaps=true;it.letterSpacing=.06f
            it.setShadowLayer(3f,0f,1f,Color.BLACK)
        }
        tip.background=pill(0xd90b0c0e.toInt()).apply{setStroke(dp(1),0x38ffffff)}
        tip.setPadding(dp(12),0,dp(12),0);tip.maxLines=2
        r.slot(proPanel,146)
        dock.background=surface(INK,28)
        r.slot(dock,52)
        hintBar.apply{
            addView(gridIcon,dp(58),dp(48))
            slot(FrameLayout(this@Main).apply{
                addView(tip,FrameLayout.LayoutParams(-1,dp(48),Gravity.CENTER).apply{setMargins(dp(5),0,dp(5),0)})
            },52)
            addView(film,dp(58),dp(48))
        }
        tip.setTextColor(WHITE)
        tip.setAutoSizeTextTypeUniformWithConfiguration(11,14,1,android.util.TypedValue.COMPLEX_UNIT_SP)
        tip.setOnClickListener{
            if(counting||tutorial)return@setOnClickListener
            if(closeQuick!=null){closeQuick?.invoke();return@setOnClickListener}
            if(lens?.recording==true){
                toast(if(lens?.finishVideo()==true)"Saved to Movies/FRAME" else "Could not save clip")
                live();return@setOnClickListener
            }
            if(scouting){
                val crop=finder.proposal
                if(crop!=null&&!finder.expanded)expandCrop(v,crop) else if(finder.expanded)collapseCrop() else rescan()
            }else if(guide)smart.performClick() else tray.performClick()
        }
        fun capture(){
            if(lens?.ready==true){
                val recipe=recipes()[prefs.getString("activePreset","Normal")]?:Grade()
                capturedLook=recipe.copy(stock=cameraStock,mix=cameraMix).forMode(specialMode)
                stabilized=lens?.steady?.takeIf{it.scale<1f}?.let{
                    val dx=(1-it.scale)/2+it.x;val dy=(1-it.scale)/2+it.y
                    RectF(dx,dy,dx+it.scale,dy+it.scale)
                }
                // A suggestion is not consent to throw away the surrounding pixels.
                capturedCrop=if(scouting&&(finder.expanded||manualFrame))finder.proposal else null
                captureMirror=front
                if(tutorial){tutorial=false;overlay.removeAllViews();prefs.edit().putBoolean("tour2",true).apply()}
                zoomAnimation?.cancel()
                val device=lens?:return
                if(specialMode=="Light trails"&&device.nanos<100000000L){
                    counting=true
                    trailStack(v,device)
                    return
                }
                tip.text="Capturing…";device.shoot()
                val flash=View(this).apply{
                    background=GradientDrawable().apply{setStroke(dp(4),WHITE);setColor(0x60ffffff);cornerRadius=dp(24).toFloat()}
                }
                holder.addView(flash,FrameLayout.LayoutParams(finder.width,finder.height,Gravity.CENTER))
                flash.animate().alpha(0f).setDuration(310).withEndAction{holder.removeView(flash)}.start()
            }else if(lens==null)live()
        }
        lateinit var shutter:Badge
        shutter=badge("shutter",if(videoMode)"Record or stop" else "Take photograph"){
            closeQuick?.invoke()
            val camera=lens
            if(videoMode&&camera!=null){
                if(!camera.ready)return@badge
                if(camera.recording){
                    val saved=camera.finishVideo()
                    toast(if(saved)"Saved to Movies/FRAME" else "Clip too short or could not save")
                    live()
                }else if(camera.record()){
                    shutter.recording=true;shutter.invalidate()
                    val started=SystemClock.elapsedRealtime()
                    fun elapsed(){
                        if(lens!==camera||!camera.recording)return
                        val sec=(SystemClock.elapsedRealtime()-started)/1000
                        tip.setTextColor(0xffff9292.toInt())
                        tip.text=java.lang.String.format(java.util.Locale.US,"● REC  %02d:%02d  ·  Tap to stop",sec/60,sec%60)
                        tip.postDelayed({elapsed()},350)
                    }
                    elapsed()
                }else{toast("Recording unavailable");specialMode="";live()}
                return@badge
            }
            if(videoMode){live();return@badge}
            if(!counting){
                if(proPanel.visibility==View.VISIBLE&&timerSeconds>0){proPanel.visibility=View.GONE;hintBar.visibility=View.VISIBLE}
                val target=lens
                var seconds=timerSeconds
                counting=true
                fun tick(){
                    if(!active||target!==lens||!counting)return
                    if(seconds<=0){counting=false;capture()}
                    else{tip.text="Taking photo in ${seconds--} s";tip.postDelayed({tick()},1000)}
                }
                tick()
            }
        }
        shutter.video=videoMode
        r.slot(row().apply{
            slot(FrameLayout(this@Main).apply{
                addView(badge("gallery","Edit a photo"){if(lens?.recording!=true)roll()},FrameLayout.LayoutParams(dp(50),dp(50),Gravity.CENTER))
            },74)
            addView(shutter,dp(158),dp(70))
            slot(FrameLayout(this@Main).apply{
                addView(badge("flip","Switch camera"){if(lens?.recording!=true){front=!front;live()}},FrameLayout.LayoutParams(dp(50),dp(50),Gravity.CENTER))
            },74)
        },76)
        refresh()
        val local=finder
        director=Director();locked=false;tap=null;tutorial=false
        gestures(v){direction->
            val id=((if(scouting)2 else if(guide)1 else 0)+direction).coerceIn(0,2)
            switch(id!=0,id==2)
        }
        holder.post{
            if(page!="live"||!active||!holder.isAttachedToWindow||local!==finder)return@post
            val aspect=if(videoMode)9f/16 else .75f
            val w=min(holder.width,(holder.height*aspect).toInt())
            val viewport=FrameLayout(this).apply{
                outlineProvider=object:ViewOutlineProvider(){
                    override fun getOutline(view:View,o:Outline){o.setRoundRect(0,0,view.width,view.height,dp(23).toFloat())}
                }
                clipToOutline=true;addView(v);if(!videoMode){addView(ghost);addView(warnings)};addView(local)
            }
            holder.addView(viewport,0,FrameLayout.LayoutParams(w,(w/aspect).roundToInt(),Gravity.CENTER))
            holder.addOnLayoutChangeListener{_,_,_,_,_,_,_,_,_->
                val side=min(holder.width,(holder.height*aspect).toInt())
                if(side>0&&side!=viewport.layoutParams.width){
                    viewport.layoutParams=FrameLayout.LayoutParams(side,(side/aspect).roundToInt(),Gravity.CENTER)
                }
            }
            holder.addView(hintBar,FrameLayout.LayoutParams(-1,dp(52),Gravity.TOP).apply{topMargin=dp(4)})
            holder.addView(telemetry,FrameLayout.LayoutParams(-2,dp(28),Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply{topMargin=dp(60)})
            holder.addView(liveGraph,FrameLayout.LayoutParams(dp(98),dp(52),Gravity.TOP or Gravity.END).apply{topMargin=dp(95);marginEnd=dp(8)})
            holder.addView(map,FrameLayout.LayoutParams(dp(78),dp(if(videoMode)139 else 104),Gravity.TOP or Gravity.START).apply{topMargin=dp(95);marginStart=dp(9)})
            viewport.addView(dial,FrameLayout.LayoutParams(-1,dp(58),Gravity.BOTTOM).apply{bottomMargin=dp(54)})
            viewport.addView(HorizontalScrollView(this).apply{
                isHorizontalScrollBarEnabled=false;addView(zoomRow)
            },FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply{bottomMargin=dp(4)})

            holder.addView(overlay,FrameLayout.LayoutParams(-1,-1))
            val l=Lens(v,front,{message->
                if(message.isEmpty()){
                    syncZoom()
                    quickRow()
                    if(specialMode.isNotEmpty())activate(specialMode) else{lens?.scene(if(scouting)"Scout" else if(guide)"Director" else "Photo");reset();firstHint()}
                    retake?.let{tip.text=it;hintUntil=SystemClock.elapsedRealtime()+5500;retake=null}
                    watch(v)
                    if(!prefs.getBoolean("tour2",false))tour()
                }else{
                    tip.text=if(videoMode)"Video unavailable  ·  Tap Photo to return" else message
                    lens=null
                }
            },{bytes,angle->openPhoto(bytes,angle)})
            l.mode=specialMode.ifEmpty{if(scouting)"Scout" else if(guide)"Director" else "Photo"}
            l.audio=sound&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)==0
            if(!front&&!videoMode)sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE)?.let{
                l.gyro=sensors.registerListener(this,it,SensorManager.SENSOR_DELAY_GAME)
            }
            lens=l;v.surfaceTextureListener=l
            if(v.isAvailable)l.onSurfaceTextureAvailable(v.surfaceTexture!!,w,w*4/3)
            sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let{sensors.registerListener(this,it,SensorManager.SENSOR_DELAY_UI)}
        }
    }
    // On cameras without a usable slow shutter, accumulate bright moving pixels.
    private fun trailStack(v:TextureView,device:Lens){
        val width=minOf(900,v.width).coerceAtLeast(1)
        val height=width*4/3
        val total=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
        val next=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(total)
        val paint=Paint().apply{blendMode=BlendMode.LIGHTEN}
        val end=SystemClock.elapsedRealtime()+3000L
        var frames=0
        fun step(){
            if(!counting||lens!==device||!active){total.recycle();next.recycle();return}
            val remaining=end-SystemClock.elapsedRealtime()
            if(remaining>0&&device.ready){
                if(runCatching{v.getBitmap(next)}.getOrNull()!=null){
                    canvas.drawBitmap(next,0f,0f,paint);frames++
                }
                tip.text="Stacking   ·   ${(remaining+999)/1000} s   ·   Keep still"
                v.postDelayed({step()},80)
                return
            }
            next.recycle()
            if(frames<2){counting=false;total.recycle();tip.text="Stack failed  ·  Try again";return}
            tip.text="Combining $frames frames…"
            worker.execute{
                val bytes=runCatching{
                    val stream=java.io.ByteArrayOutputStream()
                    check(total.compress(Bitmap.CompressFormat.JPEG,98,stream))
                    stream.toByteArray()
                }.getOrNull()
                total.recycle()
                runOnUiThread{
                    if(counting&&active&&lens===device){
                        counting=false
                        if(bytes!=null){captureMirror=false;openPhoto(bytes,0)}
                        else tip.text="Stack failed  ·  Try again"
                    }
                }
            }
        }
        step()
    }
    fun gestures(v:TextureView,swipe:(Int)->Unit){
        val pinch=ScaleGestureDetector(this,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
            override fun onScale(d:ScaleGestureDetector):Boolean{
                val l=lens?:return false
                if(!l.ready||counting)return false
                zoomAnimation?.cancel();locked=true;finder.point=null;finder.locked=true;finder.invalidate()
                rememberWide()
                if(l.aim(l.zoom*d.scaleFactor)){
                    if(scouting){finder.proposal=null;finder.scanStart=0;director=Director()}
                    updateZoom()
                }
                tip.text=zoomText(l.minimum)+"  –  "+zoomText(l.maximum)+"   ·   Tap value to reset"
                return true
            }
        })
        var peeking=false
        var previousHint=""
        val gesture=GestureDetector(this,object:GestureDetector.SimpleOnGestureListener(){
            override fun onDown(e:MotionEvent)=true
            override fun onLongPress(e:MotionEvent){
                if(!v.isAttachedToWindow||videoMode||guide||counting||pinch.isInProgress||tutorial)return
                if(monitor(cameraStock,cameraMix,specialMode)==null)return
                peeking=true;previousHint=tip.text.toString()
                v.setLayerPaint(null);tip.text="Clean preview  ·  Release to return"
            }
            override fun onSingleTapUp(e:MotionEvent):Boolean{
                val l=lens?:return false
                if(!l.ready||counting||pinch.isInProgress)return false
                val x=e.x/v.width;val y=e.y/v.height
                val selected=Spot((x*W).toInt(),(y*H).toInt())
                if(specialMode=="Macro")l.distance=-1f
                zoomAnimation?.cancel()
                l.aim(l.zoom,x,y)
                l.compensation?.takeIf{l.iso==0}?.let{range->
                    val box=v.parent as FrameLayout
                    box.findViewWithTag<View>("exposure")?.let{box.removeView(it)}
                    val slider=SeekBar(this@Main).apply{
                        tag="exposure";rotation=-90f;max=range.upper-range.lower;progress=l.ev-range.lower
                        contentDescription="Focus exposure"
                        thumbTintList=android.content.res.ColorStateList.valueOf(MINT);progressTintList=thumbTintList
                        setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                            override fun onStartTrackingTouch(s:SeekBar){}
                            override fun onStopTrackingTouch(s:SeekBar){}
                            override fun onProgressChanged(s:SeekBar,n:Int,user:Boolean){
                                if(user&&l.ready){l.ev=n+range.lower;l.aim(l.zoom,x,y)}
                            }
                        })
                    }
                    box.addView(slider,FrameLayout.LayoutParams(dp(150),dp(48),Gravity.CENTER))
                    slider.translationX=(x-.5f)*v.width+dp(if(x>.7f)-42 else 42)
                    slider.translationY=((y-.5f)*v.height).coerceIn(-max(0f,v.height/2f-dp(78)),max(0f,v.height/2f-dp(78)))
                    slider.postDelayed({if(!slider.isPressed)box.removeView(slider)},5000)
                }
                finder.point=selected;finder.invalidate()
                if(guide){
                    locked=false;finder.locked=l.zoom>1.01f;director=Director();tap=selected
                    tip.text="Move your choice to the centre"
                }else{
                    finder.locked=true
                    tip.text="Tap to focus  ·  Pinch to zoom"
                    v.postDelayed({if(finder.point===selected){finder.point=null;finder.invalidate()}},850)
                }
                return true
            }
        })
        var sx=0f;var sy=0f;var multi=false;var manual:Crop?=null
        var travelled=false
        var resizing=false
        var wasManual=false
        v.setOnTouchListener{_,event->
            if(counting||busy)return@setOnTouchListener true
            if(scouting)touchingScout=event.actionMasked!=MotionEvent.ACTION_UP&&event.actionMasked!=MotionEvent.ACTION_CANCEL
            if(peeking&&(event.actionMasked==MotionEvent.ACTION_UP||event.actionMasked==MotionEvent.ACTION_CANCEL||event.pointerCount>1)){
                peeking=false;v.setLayerPaint(monitor(cameraStock,cameraMix,specialMode))
                tip.text=previousHint
                if(event.actionMasked==MotionEvent.ACTION_UP){gesture.onTouchEvent(event);return@setOnTouchListener true}
            }
            if(event.actionMasked==MotionEvent.ACTION_CANCEL){
                pinch.onTouchEvent(event)
                if(manual!=null){manualFrame=wasManual;finder.proposal=manual;finder.invalidate()}
                if(multi&&scouting)rescan()
                manual=null;multi=false
                return@setOnTouchListener true
            }
            if(event.actionMasked==0){closeQuick?.invoke();travelled=false;if(!scouting)rememberWide()}
            if(scouting&&finder.expanded&&event.pointerCount>1){
                collapseCrop();finder.proposal=null;multi=true;manual=null
            }
            if(scouting&&finder.expanded){
                if(event.actionMasked==MotionEvent.ACTION_UP){collapseCrop();tip.text="Drag to move  ·  Tap to reframe"}
                return@setOnTouchListener true
            }
            if(event.actionMasked==0){sx=event.x;sy=event.y;multi=false
                wasManual=manualFrame
                resizing=finder.proposal?.let{
                    scouting&&!tutorial&&abs(sx-v.width*(it.left.toFloat()/W+it.scale))<dp(24)&&
                        abs(sy-v.height*(it.top.toFloat()/H+it.scale))<dp(24)
                }==true
                manual=finder.proposal?.takeIf{resizing||scouting&&!tutorial&&sx/v.width in it.left.toFloat()/W..it.left.toFloat()/W+it.scale&&sy/v.height in it.top.toFloat()/H..it.top.toFloat()/H+it.scale}}
            if(scouting&&!tutorial){
                if(event.pointerCount>1){multi=true;manual=null}
                pinch.onTouchEvent(event)
                if(multi){
                    if(event.actionMasked==MotionEvent.ACTION_UP||event.actionMasked==MotionEvent.ACTION_CANCEL){
                        locked=false;director=Director();finder.proposal=null;finder.scanStart=0;finder.invalidate()
                    }
                    return@setOnTouchListener true
                }
            }
            manual?.let{crop->
                if(hypot(event.x-sx,event.y-sy)>=dp(8))travelled=true
                if(event.actionMasked==1&&!travelled){
                    manual=null;expandCrop(v,crop);return@setOnTouchListener true
                }
                if(!travelled)return@setOnTouchListener true
                manualFrame=true
                if(event.actionMasked==MotionEvent.ACTION_UP)follower=null
                if(resizing){
                    val high=min(1f-crop.left.toFloat()/W,1f-crop.top.toFloat()/H)
                    val size=(crop.scale+((event.x-sx)/v.width+(event.y-sy)/v.height)/2).coerceIn(min(.25f,high),high)
                    finder.proposal=crop.copy(scale=size)
                }else finder.proposal=crop.copy(
                    left=(crop.left+W*(event.x-sx)/v.width).roundToInt().coerceIn(0,(W*(1-crop.scale)).toInt()),
                    top=(crop.top+H*(event.y-sy)/v.height).roundToInt().coerceIn(0,(H*(1-crop.scale)).toInt()))
                tip.text="Pinned  ·  Tap to preview or shoot this crop"
                finder.invalidate()
                return@setOnTouchListener true
            }
            if(event.pointerCount>1)multi=true
            val delta=event.x-sx
            if(!tutorial&&!multi&&event.actionMasked==1&&abs(delta)>dp(60)&&abs(delta)>abs(event.y-sy)){
                if(!scouting){
                    val cancel=MotionEvent.obtain(event);cancel.action=MotionEvent.ACTION_CANCEL
                    gesture.onTouchEvent(cancel);pinch.onTouchEvent(cancel);cancel.recycle()
                }
                swipe(if(delta<0)1 else -1);return@setOnTouchListener true
            }
            if(!tutorial&&scouting){
                if(event.actionMasked==MotionEvent.ACTION_UP&&finder.proposal==null)rescan()
            }else if(!tutorial){pinch.onTouchEvent(event);gesture.onTouchEvent(event)}
            true
        }
    }
    fun watch(v:TextureView){
        val l=lens?:return
        fun sample(b:Bitmap):IntArray{
            val small=Bitmap.createScaledBitmap(b,18,24,true)
            return IntArray(432).also{small.getPixels(it,0,18,0,0,18,24);if(small!==b)small.recycle()}
        }
        val poll=object:Runnable{
            override fun run(){
                if(lens!==l||!active||!l.ready)return
                val follow=follower
                val shown=finder.proposal
                if(scouting&&locked&&follow!=null&&shown!=null&&!finder.expanded&&!touchingScout&&!manualFrame&&!tutorial&&!counting&&!busy&&page=="live"){
                    val shot=runCatching{v.getBitmap(W,H)}.getOrNull()
                    if(shot==null){v.postDelayed(this,120);return}
                    val pixels=IntArray(W*H)
                    shot.getPixels(pixels,0,W,0,0,W,H);shot.recycle()
                    worker.execute{
                        val updated=follow.next(pixels)
                        v.post{
                            if(active&&lens===l){
                                if(follower===follow&&finder.proposal===shown&&scouting&&!finder.expanded&&!touchingScout&&!counting&&!busy){
                                    finder.proposal=updated;finder.invalidate()
                                    if(updated==null){
                                        follower=null;tip.text="Subject lost  ·  Tap to rescan"
                                    }else if(follow.misses>0)tip.text="Hold steady  ·  Finding subject"
                                    else tip.text="Tap frame to crop  ·  Shutter for full shot"
                                }
                                v.postDelayed(this,85)
                            }
                        }
                    }
                    return
                }
                if(!guide||locked||tutorial||counting||busy||touchingScout&&scouting||SystemClock.elapsedRealtime()<hintUntil){v.postDelayed(this,200);return}
                if(scouting){
                    val view=finder
                    val ticket=director
                    val input=runCatching{v.getBitmap(360,480)}.getOrNull()
                    if(input==null){v.postDelayed(this,200);return}
                    val started=SystemClock.uptimeMillis()
                    val reference=sample(input)
                    view.scanStart=started;view.invalidate()
                    tip.text="LOOKING"
                    worker.execute{
                        val small=Bitmap.createScaledBitmap(input,W,H,true)
                        val p=IntArray(W*H);small.getPixels(p,0,W,0,0,W,H)
                        small.recycle()
                        val subject=detect(input).filter{it.score>=.62f&&!glare(p,it.x,it.y)}
                            .maxByOrNull{it.score+min(.22f,it.area)+if(it.name=="person").12f else 0f}
                        val candidate=runCatching{Scout.choose(p,subject){c->score{it.rate(input,Spot(c.left+42,c.top+56),1f/.7f)}}}.getOrNull()
                        input.recycle()
                        v.postDelayed({
                            if(lens===l&&active){
                                if(scouting&&ticket===director&&!touchingScout&&!busy&&!tutorial&&l.ready&&!locked&&!counting){
                                    val current=runCatching{v.getBitmap(18,24)}.getOrNull()
                                    val moved=current!=null&&sceneChanged(reference,sample(current))
                                    current?.recycle()
                                    if(moved){
                                        view.scanStart=0;view.invalidate();tip.text="Hold steady for Scout"
                                        v.postDelayed(this,220);return@postDelayed
                                    }
                                    follower=candidate?.let{FollowCrop(p,it,subject)}
                                    manualFrame=false
                                    locked=true;view.scanStart=0;view.proposal=candidate;view.invalidate()
                                    tip.text=if(candidate==null)"No clear crop   ·   Rescan or shoot full" else "Tap frame to crop  ·  Shutter for full shot"
                                }
                                v.postDelayed(this,180)
                            }
                        },(620L-(SystemClock.uptimeMillis()-started)).coerceAtLeast(0L))
                    }
                    return
                }
                val frame=if(director.searching)v.getBitmap(360,480) else v.getBitmap(W,H)
                if(frame==null){v.postDelayed(this,140);return}
                val chosen=tap;tap=null
                val engine=director
                val limit=if(auto&&!finder.locked)gentleZoom(l.mega,l.maximum) else 1f
                worker.execute{
                    val small=Bitmap.createScaledBitmap(frame,W,H,true)
                    val p=IntArray(W*H);small.getPixels(p,0,W,0,0,W,H)
                    val face=if(engine.searching&&chosen==null)runCatching{
                        val rgb=small.copy(Bitmap.Config.RGB_565,false)
                        val faces=arrayOfNulls<FaceDetector.Face>(1)
                        FaceDetector(W,H,1).findFaces(rgb,faces)
                        rgb.recycle()
                        faces[0]?.let{f->
                            val point=PointF();f.getMidPoint(point)
                            Spot(point.x.toInt(),(point.y+.45f*f.eyesDistance()).toInt(),true)
                        }
                    }.getOrNull() else null
                    val detected=if(engine.searching&&chosen==null&&face==null) detect(frame) else emptyList()
                    if(small!==frame)small.recycle()
                    val result=engine.process(p,face,chosen,detected){spot->
                        if(detected.size>1){
                            val student=Scout.rate(p,(spot.x-42).coerceIn(0,36),(spot.y-56).coerceIn(0,48))
                            (score{it.rate(frame,spot,1.45f)}?:5f)+student.coerceIn(-.25f,.25f)
                        }else 5f
                    }
                    val z=if(result.ready&&result.light>=43&&limit>1.01f&&(result.point?.area?:1f)<.43f){
                        val full=score{it.rate(frame)}
                        val crop=score{it.rate(frame,result.point,limit)}
                        if(full!=null&&crop!=null)framingZoom(full,crop,limit) else limit
                    }else 1f
                    frame.recycle()
                    runOnUiThread{
                        if(lens===l&&active){
                            if(director===engine&&guide&&!locked&&!tutorial&&l.ready)showResult(l,result,z)
                            v.postDelayed(this,130)
                        }
                    }
                }
            }
        }
        v.postDelayed(poll,420)
    }
    fun showResult(l:Lens,s:Suggestion,z:Float){
        val q=s.point
        finder.point=q;finder.invalidate()
        val low=s.light<43
        tip.text=when{
            s.lost->"Lost the subject. Tap it to try again."
            low->"Try more light before zooming in"
            q==null->if(noModel)"Basic guide  ·  Tap a subject" else "Tap a subject or try another angle"
            abs(q.x-W/2)>7||abs(q.y-H/2)>9->if(q.face)"Bring the face to the centre" else if(q.name.isNotBlank()) "Centre the "+q.name else "Pan toward the gold dot"
            !s.ready->"Hold still…"
            else->"Framed  ·  Take the shot"
        }
        if(s.lost)locked=true
        if(finder.locked)return
        if(q==null||!s.ready||low)return
        finder.locked=true
        val x=q.x.toFloat()/W;val y=q.y.toFloat()/H
        if(z<=1.01f){l.aim(l.zoom,x,y);return}
        locked=true
        tip.text="Framing…"
        zoomAnimation=android.animation.ValueAnimator.ofFloat(1f,z).apply{
            duration=460
            addUpdateListener{
                if(lens===l&&l.ready){
                    if(!l.aim(it.animatedValue as Float,x,y,true)){
                        it.cancel();locked=false;tip.text="Zoom unavailable  ·  Pinch to retry"
                    }
                    updateZoom()
                    if(it.animatedFraction>=.999f){
                        locked=false;finder.invalidate()
                        tip.text="Framed  ·  Take the shot or reset zoom"
                    }
                }
            }
            start()
        }
    }
    private var angle=90
    private fun previewBudget()=(Runtime.getRuntime().maxMemory()/96).coerceIn(990000L,2600000L).toInt()
    private fun decodeScale(w:Int,h:Int,limit:Int):Double {
        val fraction=stabilized?.width()?:capturedCrop?.scale?:1f
        return min(1.0,sqrt(limit.toDouble()/w/h)/fraction.coerceIn(.05f,1f))
    }
    @JvmOverloads fun decode(data:ByteArray,limit:Int,previewOnly:Boolean=false):Bitmap{
        var rotate=false
        val raw=ImageDecoder.decodeBitmap(ImageDecoder.createSource(java.nio.ByteBuffer.wrap(data))){decoder,info,_->
            decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
            val a=info.size.width;val b=info.size.height
            if(previewOnly){inputWidth=a;inputHeight=b}
            val s=decodeScale(a,b,limit)
            val w=max(1,(a*s).toInt());val h=max(1,(b*s).toInt())
            decoder.setTargetSize(w,h)
            rotate=a>b&&angle%180!=0
            // Crop in decoder coordinates, after scaling. Budget applies to the retained pixels.
            val vw=if(rotate)h else w;val vh=if(rotate)w else h
            val c=capturedCrop;val motion=stabilized
            if(motion!=null||c!=null){
                val scale=motion?.width()?:c!!.scale
                val cw=(vw*scale).toInt().coerceIn(1,vw);val ch=(vh*scale).toInt().coerceIn(1,vh)
                val left=motion?.let{(it.left*vw).roundToInt()}?:((c!!.left*vw)/W)
                val x=(if(captureMirror&&motion==null)vw-cw-left else left).coerceIn(0,vw-cw)
                val y=(motion?.let{(it.top*vh).roundToInt()}?:((c!!.top*vh)/H)).coerceIn(0,vh-ch)
                decoder.setCrop(when{
                    !rotate->Rect(x,y,x+cw,y+ch)
                    angle==90->Rect(y,h-x-cw,y+ch,h-x)
                    else->Rect(w-y-ch,x,w-y,x+cw)
                })
            }
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
        }
        if(!rotate)return raw
        return Bitmap.createBitmap(raw,0,0,raw.width,raw.height,Matrix().apply{postRotate(angle.toFloat())},true).also{if(it!==raw)raw.recycle()}
    }
    fun openPhoto(data:ByteArray,rotation:Int,fromGallery:Boolean=false){
        if(fromGallery){stabilized=null;capturedCrop=null;capturedLook=Grade()}
        imported=fromGallery;learned=false;originalSaved=false;savedGrade=null
        release();angle=rotation;page="decoding";busy=true;if(!imported&&::tip.isInitialized)tip.text="Preparing the photo…"
        worker.execute{
            val out=runCatching{
                val image=decode(data,previewBudget(),true)
                val sample=Bitmap.createScaledBitmap(image,144,192,true)
                val p=IntArray(144*192)
                sample.getPixels(p,0,144,0,0,144,192)
                val objects=detect(image)
                val obj=objects.maxByOrNull{it.score+minOf(.2f,it.area)}
                val stats=analyse(p,144,obj)
                scene=describe(p,obj?.name=="person")
                val rgb=IntArray(224*224)
                val sample224=Bitmap.createScaledBitmap(image,224,224,true)
                sample224.getPixels(rgb,0,224,0,0,224,224)
                if(sample224!==image)sample224.recycle()
                val report=inspectPhoto(p,144,obj)
                val fault=assess(p,144)
                val baseGrade=stats.grade.copy(lighting=report.map).protect(fault)
                matched=reference?.let{ref->
                    val small=Bitmap.createScaledBitmap(ref,144,192,true)
                    val pixels=IntArray(p.size)
                    small.getPixels(pixels,0,144,0,0,144,192)
                    if(small!==ref)small.recycle()
                    proofPrint(rgb,224,matchReference(baseGrade,scene,describe(pixels,false)),baseGrade)
                }
                val candidates=alternatives(baseGrade)+Grade()
                val initialCost=defectCost(rgb)
                val scores=candidates.mapNotNull{g->
                    val pixels=Develop(g).render(rgb,224,224,0,0,224)
                    score{it.rate(pixels)}?.let{it+(initialCost-defectCost(pixels))*1.8f}
                }
                val ranked=scores.size==candidates.size
                naturalAuto=(if(ranked)chooseGrade(candidates,scores) else baseGrade).let{if(fault==Fault.GRAIN)it.protect(fault) else it}
                val strength=woodlandAmount(p,144,objects.any{it.face||it.name=="person"||it.area>.12f})
                val rankedBase=if(naturalAuto==Grade())baseGrade else naturalAuto
                val print=printGrade(p,rankedBase,objects.any{it.face||it.name=="person"})
                filmAuto=proofPrint(rgb,224,if(fault==Fault.GRAIN)print.protect(fault) else print,baseGrade)
                neutralAuto=if(strength>0)Grade(woodland=strength) else filmAuto
                Triple(image,if(strength>0)"Woodland · Cool shade and warm light" else "Film print  ·  Tap Auto again to tune",critique(fault,report.notes,obj))
            }.getOrNull()
            runOnUiThread{
                if(!isDestroyed){
                    busy=false
                    if(out!=null){
                        original=data;preview=out.first;refreshAuto();autoSummary=out.second;helpNotes=out.third;undo.clear();redo.clear();group=0;band=0
                        grade=restoring?:capturedLook;restoring=null;persist();mode=0;wheel=1;editMode=0;review(!fromGallery)
                    }else{restoring=null;toast("Couldn’t open this photo.");if(active)live() else page="live"}
                }
            }
        }
    }
    fun remember(old:Grade){
        if(old!=grade){
            undo.add(old);redo.clear();persist()
            if(undo.size>70)undo.removeAt(0)
        }
    }
    fun move(from:MutableList<Grade>,to:MutableList<Grade>){
        if(from.isEmpty()){toast("No more changes");return}
        to.add(grade);grade=from.removeAt(from.lastIndex);persist();editMode=2;review()
    }
    // Full size export uses the same grade as the preview with bounded scratch memory.
    fun applyGrade(img:Bitmap,g:Grade):Bitmap{
        val w=img.width;val h=img.height
        val out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
        val field=if(g.woodland>0){
            val scaled=Bitmap.createScaledBitmap(img,144,192,true)
            val sample=IntArray(144*192)
            scaled.getPixels(sample,0,144,0,0,144,192)
            if(scaled!==img)scaled.recycle()
            Woodland(sample,144)
        }else null
        val develop=Develop(g,field)
        val input=IntArray(w*108)
        for(y in 0 until h step 96){
            val top=maxOf(0,y-6);val rows=minOf(h-y,96)
            img.getPixels(input,0,w,0,top,w,minOf(h,y+rows+6)-top)
            val pixels=develop.render(input,w,h,y,y-top,rows)
            out.setPixels(pixels,0,w,0,y,w,rows)
        }
        heal(out,g.spots)
        return out
    }
    private var pendingDrag:PhotoView?=null
    fun render(image:PhotoView,base:Bitmap,hist:Histogram,delay:Long=0){
        fun show(b:Bitmap){image.show(b);if(hist.visibility==View.VISIBLE)hist.update(b)}
        if(delay>0&&pendingDrag===image)return
        pendingDrag=if(delay>0)image else null
        val token=++generation;val g=grade
        if(g==Grade()){pendingDrag=null;show(base);return}
        if(latestGrade==g&&latest!=null){pendingDrag=null;show(latest!!);return}
        image.postDelayed({
            if(generation!=token||isDestroyed||worker.isShutdown)return@postDelayed
            val current=grade
            worker.execute{
                if(token!=generation)return@execute
                val developed=runCatching{applyGrade(base,current)}.getOrNull()
                runOnUiThread{
                    if(token==generation&&page=="review"&&!isDestroyed){
                        pendingDrag=null
                        latest=developed;latestGrade=current
                        show(developed?:base)
                        if(developed==null)toast("Preview unavailable")
                        if(grade!=current)render(image,base,hist,16L)
                    }else developed?.recycle()
                }
            }
        },delay)
    }
    private fun Grade.recipe()=copy(framing=Framing(),spots=emptyList(),masks=emptyList(),lighting=null)
    private fun recipes():Map<String,Grade>{
        fun style(vararg values:Pair<Int,Int>)=values.fold(Grade()){g,(i,n)->g.adjusted(i,n)}
        val list=linkedMapOf("Normal" to Grade(),
            "Honey" to style(0 to 5,2 to -30,3 to 18,6 to 16,7 to 4,8 to 10,15 to 40,16 to 13),
            "Blue hour" to style(1 to 16,2 to -24,6 to -9,13 to 218,14 to 20,15 to 34,16 to 12,38 to 18),
            "Soft matte" to style(1 to -12,3 to 18,9 to -12,10 to 15,12 to -9,19 to -10,21 to 12),
            "Woodland" to Grade(woodland=96),
            "Ink" to style(1 to 27,2 to -18,5 to -14,9 to -100,19 to 23,21 to 20))
        for(key in prefs.all.keys.filter{it.startsWith("preset/")}.sorted()){
            val name=key.removePrefix("preset/")
            runCatching{readEdit(prefs.getString(key,"")!!)}.getOrNull()?.let{list[name]=it}
        }
        for(i in 0..2){
            val saved=prefs.getString("grade$i",null)?:continue
            runCatching{
                val a=saved.split(",").map{it.toInt()}
                val n=when(a.size){67->61;58->52;else->a.size}
                val v=a.take(n)+List(61-n){0}
                val name=prefs.getString("lookName$i",null)?:"Look"
                list["$name · Legacy ${i+1}"]=if(a.size>n)Grade(v,a[n],a[n+1],a[n+2],a[n+3],a[n+4],a[n+5]) else Grade(v)
            }
        }
        return list
    }
    private fun saveRecipe(name:String?=null){
        sheet(if(name==null)"New preset" else "Edit preset"){d->
            val field=EditText(this@Main).apply{
                setSingleLine();setTextColor(cream);setHintTextColor(sand);hint="Preset name"
                filters=arrayOf(android.text.InputFilter.LengthFilter(28));setText(name.orEmpty())
            }
            slot(field,58)
            slot(label("Saves colour, film, detail and Relight. Crop and spot fixes stay on this photo.",14,sand,true),62)
            fun save(replace:Boolean){
                val title=field.text.toString().trim()
                if(title.isEmpty()||recipes().keys.any{it!=name&&it.equals(title,true)}){
                    field.error="Choose a unique name";return
                }
                val value=if(replace)grade.recipe().serializeEdit() else prefs.getString("preset/$name",null)?:return
                val e=prefs.edit()
                if(name!=null){
                    e.remove("preset/$name")
                    if(prefs.getString("activePreset","")==name)e.putString("activePreset",title)
                }
                e.putString("preset/$title",value).apply()
                d.dismiss();toast("Saved $title")
            }
            slot(button(if(name==null)"Save preset" else "Replace with current edits",true){save(true)},52)
            if(name!=null){
                slot(button("Rename only"){save(false)},50)
                slot(button("Delete preset"){
                    d.dismiss()
                    sheet("Delete $name?"){confirm->
                        slot(button("Delete preset"){
                            val e=prefs.edit().remove("preset/$name")
                            if(prefs.getString("activePreset","")==name)e.remove("activePreset")
                            e.apply();confirm.dismiss();toast("Preset deleted")
                        },52)
                    }
                },50)
            }
        }
    }
    private fun presets(camera:TextureView?=null,refresh:()->Unit={}){
        val choices=recipes()
        val active=if(camera==null)choices.entries.firstOrNull{it.value==grade.recipe()}?.key
            else prefs.getString("activePreset","Normal")
        val source=if(camera==null)preview else if(camera.isAvailable)camera.getBitmap(120,160) else null
        val small=source?.let{val scale=144f/max(it.width,it.height)
            Bitmap.createScaledBitmap(it,max(1,(scale*it.width).roundToInt()),max(1,(scale*it.height).roundToInt()),true)}
        sheet("Presets"){d->
            if(camera==null)slot(button("+   Save current edits",true){d.dismiss();saveRecipe()},50)
            else slot(label("Preview here. Full edits apply after capture. Film can be changed separately.",14,sand,true),56)
            choices.forEach{(name,g)->
                val custom=prefs.contains("preset/$name")
                val line=row().apply{background=surface(if(active==name)CHOSEN else SURFACE,23);setPadding(dp(6),0,dp(6),0)}
                val thumb=ImageView(this@Main).apply{scaleType=ImageView.ScaleType.CENTER_CROP;background=surface(INK,10);clipToOutline=true}
                if(small!=null){
                    line.addView(thumb,dp(52),dp(52))
                    thumb.post{if(d.isShowing)worker.execute{
                        val bmp=applyGrade(small,g)
                        runOnUiThread{if(d.isShowing)thumb.setImageBitmap(bmp)}
                    }}
                }
                line.contentDescription=name
                line.setOnClickListener{
                    d.dismiss()
                    if(camera!=null){
                        cameraStock=g.stock;cameraMix=g.mix
                        prefs.edit().putString("activePreset",name).putInt("cameraStock",g.stock).putInt("cameraMix",g.mix).apply()
                        camera.setLayerPaint(monitor(cameraStock,cameraMix));refresh()
                    }else{
                        val old=grade
                        grade=g.copy(framing=old.framing,spots=old.spots,masks=old.masks)
                        remember(old);mode=0;editMode=2;review()
                    }
                }
                line.slot(label((if(active==name)"✓   " else "")+name,16,if(active==name)MINT else cream).apply{
                    maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END
                },56)
                if(custom&&camera==null)line.addView(button("Edit"){d.dismiss();saveRecipe(name)}.apply{setTextColor(MINT)},dp(60),dp(50))
                slot(line,64);slot(View(this@Main),5)
            }
        }
    }
    private var hintUntil=0L
    private var jpegQuality=98
    private var exportEdge=0
    private var timerSeconds=0
    private var counting=false
    private var selectedControl=0
    private var panelSize=1
    private var restoring:Grade?=null
    private val draftFile by lazy{android.util.AtomicFile(java.io.File(filesDir,"last-frame"))}
    @Volatile private var draftVersion=0
    private var draftHash=0
    private var draftBase=java.lang.ref.WeakReference<ByteArray>(null)
    private fun persist(){
        if(!prefs.getBoolean("drafts",true))return
        val bytes=original?:return
        val g=grade.serializeEdit()
        val rot=angle;val mirror=captureMirror;val imp=imported;val crop=capturedCrop;val motion=stabilized
        val version=++draftVersion
        worker.execute{
            if(version!=draftVersion)return@execute
            runCatching{
                if(draftBase.get()!==bytes){
                    val stream=draftFile.startWrite()
                    try{
                        val out=java.io.DataOutputStream(stream)
                        out.writeInt(rot);out.writeBoolean(mirror);out.writeBoolean(imp)
                        out.writeInt(crop?.left?:-1);out.writeInt(crop?.top?:-1)
                        out.writeFloat(crop?.scale?:1f);out.writeUTF("")
                        val payload=g.toByteArray()
                        out.writeInt(payload.size);out.write(payload);out.writeInt(bytes.size);out.write(bytes)
                        if(motion!=null){
                            out.writeFloat(motion.left);out.writeFloat(motion.top)
                            out.writeFloat(motion.right);out.writeFloat(motion.bottom)
                        }
                        out.flush()
                        draftFile.finishWrite(stream)
                    }catch(e:Throwable){draftFile.failWrite(stream);throw e}
                    draftBase=java.lang.ref.WeakReference(bytes);draftHash=bytes.contentHashCode()
                }
                prefs.edit().putString("lastGrade",g).putInt("draftKey",draftHash).commit()
            }.onFailure{runOnUiThread{toast("Could not save draft")}}
        }
    }
    private fun forgetDraft(){
        draftVersion++
        worker.execute{draftBase.clear();draftFile.delete();prefs.edit().remove("lastGrade").remove("draftKey").commit()}
    }
    private fun resumeDraft(){
        busy=true
        worker.execute{
            runCatching{
                java.io.DataInputStream(draftFile.openRead()).use{input->
                    val rot=input.readInt();val mirror=input.readBoolean();val imp=input.readBoolean()
                    val x=input.readInt();val y=input.readInt();val scale=input.readFloat();val initial=input.readUTF().ifEmpty{
                        val payload=ByteArray(input.readInt().also{require(it in 1..16000000)})
                        input.readFully(payload);String(payload,Charsets.UTF_8)
                    }
                    val data=ByteArray(input.readInt().also{require(it in 1..64000000)})
                    input.readFully(data)
                    val motion=if(input.available()>=16)RectF(input.readFloat(),input.readFloat(),input.readFloat(),input.readFloat()) else null
                    val edit=readEdit(if(prefs.getInt("draftKey",0)==data.contentHashCode())prefs.getString("lastGrade",initial)!! else initial)
                    runOnUiThread{
                        busy=false
                        if(!isDestroyed&&active){
                            stabilized=motion;captureMirror=mirror;capturedCrop=if(x<0)null else Crop(x,y,0f,scale)
                            restoring=edit;capturedLook=Grade();latest=null;latestGrade=null
                            openPhoto(data,rot,imp)
                        }
                    }
                }
            }.onFailure{runOnUiThread{busy=false;toast("No readable draft yet")}}
        }
    }
    private fun settings(){
        val r=root("settings")
        r.slot(row().apply{
            background=surface(INK,26)
            addView(badge("back","Back"){live()},dp(48),dp(48));slot(label("Settings",23,WHITE,true),48);addView(Badge(this@Main,"mark"),dp(48),dp(48))
        },60)
        val body=row(true)
        body.setPadding(dp(12),dp(18),dp(12),dp(22))
        fun item(title:String,action:()->Unit){
            body.slot(entry(title,action),54)
            body.slot(View(this),8)
        }
        body.slot(section(if(prefs.getBoolean("deviceLogin",false))"Device sign-in" else "Guest   /   On device"),44)
        if(prefs.getBoolean("deviceLogin",false)){
            val lock=prefs.getBoolean("launchLock",false)
            item("Launch lock   ·   "+if(lock)"On" else "Off"){
                prefs.edit().putBoolean("launchLock",!lock).apply();settings()
            }
        }
        item(if(prefs.getBoolean("deviceLogin",false))"Sign out" else "Choose sign-in again"){
            reference=null;retake=null
            prefs.edit().remove("welcome10").remove("deviceLogin").remove("launchLock").apply();welcome()
        }
        body.slot(section("Workspace"),44)
        item("Resume latest draft"){resumeDraft()}
        item("Autosave   ·   "+if(prefs.getBoolean("drafts",true))"On" else "Off"){
            prefs.edit().putBoolean("drafts",!prefs.getBoolean("drafts",true)).apply();settings()
        }
        body.slot(label("Opening another photo replaces the last draft. Turning autosave off keeps your existing draft.",14,sand,true),68)
        item("Delete draft"){sheet("Delete local draft?"){dlg->
            slot(button("Delete draft",true){forgetDraft();dlg.dismiss();toast("Draft removed")},52)
        }}
        body.slot(section("Legal"),44)
        item("Terms of use"){policy(false)}
        item("Privacy policy"){policy(true)}
        r.slot(ScrollView(this).apply{addView(body)},0,1f)
    }
    private fun history(){
        sheet("Edit history"){dlg->
            val all=undo+grade
            for(i in all.indices.reversed()){
                val name=if(i==0)"Starting point" else all[i].describeChange(all[i-1])
                slot(button((if(i==all.lastIndex)"Current   ·   " else if(i==0)"" else "$i   ·   ")+name){
                    while(undo.size>i){redo.add(grade);grade=undo.removeAt(undo.lastIndex)}
                    dlg.dismiss();editMode=2;persist();review()
                }.apply{
                    gravity=Gravity.CENTER_VERTICAL or Gravity.START;setPadding(dp(16),0,dp(12),0)
                    if(i==all.lastIndex){setTextColor(MINT);background=surface(CHOSEN,14)}
                },50)
            }
        }
    }
    private fun options(){
        sheet("Studio"){dlg->
            fun action(title:String,f:()->Unit){
                slot(entry(title){dlg.dismiss();f()},52);slot(View(this@Main),4)
            }

            action("Edit history"){history()}
            action("Crop & perspective"){geometry(preview!!,false)}
            action("Spot removal"){geometry(reframe(preview!!,grade.framing),true)}
            action("Copy edits"){prefs.edit().putString("copied",grade.copy(lighting=null,spots=emptyList(),masks=emptyList(),framing=Framing(),power=0).serializeEdit()).apply();toast("Colour and film copied")}
            action("Paste edits"){
                val saved=prefs.getString("copied",null)
                if(saved==null)toast("Copy edits first") else{
                    val old=grade;grade=readEdit(saved).copy(framing=old.framing,spots=old.spots,masks=old.masks)
                    remember(old);editMode=2;review()
                }
            }


            action("Reset adjustments"){val old=grade;grade=Grade();remember(old);editMode=0;review()}
            action(if(learning)"Pause personal Auto" else "Enable personal Auto"){
                prefs.edit().putBoolean("learning",!learning).apply();refreshAuto();review()
            }
            action("Clear learned adjustments"){prefs.edit().remove("taste").apply();refreshAuto();toast("Learned adjustments cleared")}
        }
    }
    private var inputWidth=0
    private var inputHeight=0
    private fun exportSize():String{
        if(inputWidth<=0||inputHeight<=0)return if(exportEdge==0)"Maximum available resolution" else "Up to $exportEdge px"
        val limit=(Runtime.getRuntime().maxMemory()/24).coerceAtMost(13000000)
        val s=decodeScale(inputWidth,inputHeight,limit.toInt())
        val landscape=inputWidth>inputHeight&&angle%180!=0
        val crop=stabilized?.width()?:capturedCrop?.scale?:1f
        val width=(((if(landscape)inputHeight else inputWidth)*s).toInt()*crop).toInt().coerceAtLeast(1)
        val height=(((if(landscape)inputWidth else inputHeight)*s).toInt()*crop).toInt().coerceAtLeast(1)
        val (w,h)=frameGeometry(width,height,grade.framing)
        val f=if(exportEdge==0)1f else min(1f,exportEdge.toFloat()/max(w,h))
        return "${max(1,(w*f).roundToInt())} × ${max(1,(h*f).roundToInt())} px"
    }
    private fun exportPanel(){
        sheet("Export JPEG"){dlg->
            slot(section("Longest edge"),36)
            val sizes=row().apply{background=surface(INK)}
            val summary=label("",14,sand,true)
            fun refresh(){
                sizes.removeAllViews()
                summary.text=exportSize();appear(summary)
                listOf(0,2560,1440).forEach{n->
                    sizes.slot(button(if(n==0)"Maximum" else "$n px"){exportEdge=n;refresh()}.apply{
                        if(exportEdge==n){background=pill(CHOSEN);setTextColor(MINT)}
                    },48)
                }
            }
            refresh();slot(sizes,52)
            slot(summary,40)
            slot(dial("Quality",jpegQuality,35,100,{"$it%"}){jpegQuality=it},74)
            slot(label("Pictures/FRAME",15,cream,true).apply{
                background=surface(RAISED,14);setPadding(dp(15),0,0,0)
            },48)
            slot(View(this@Main),12)
            slot(button("Save edited copy",true){dlg.dismiss();save(true)}.apply{background=pill(MINT)},52)
            slot(button("Save as…"){dlg.dismiss();chooseFolder(true)},50)
            if(!imported)slot(button("Save full original"){dlg.dismiss();save(false)},50)
        }
    }
    private fun leave(exit:()->Unit={live()}){
        if(busy)return
        if((!imported&&!originalSaved&&savedGrade==null)||(grade!=Grade()&&grade!=savedGrade)){
            val saving=prefs.getBoolean("drafts",true)
            sheet(if(saving)"Leave edit and keep draft?" else "Discard changes?"){dlg->
                slot(button("Keep editing",true){dlg.dismiss()},52)
                slot(button(if(saving)"Leave" else "Discard"){dlg.dismiss();exit()},50)
            }
        }else exit()
    }
    private var originalSaved=false
    private var savedGrade:Grade?=null
    fun review()=review(false)
    private fun review(reveal:Boolean){
        val base=reframe(preview?:return,grade.framing)
        if(latestGrade?.framing!=grade.framing){latest=null;latestGrade=null}
        val r=root("review")
        val image=PhotoView(this,base).apply{show(latest?:base);contentDescription="Photo preview"}
        val hist=Histogram(this).apply{visibility=if(prefs.getBoolean("hist",true))View.VISIBLE else View.GONE}
        val top=row().apply{background=surface(INK,26)}
        top.slot(badge("back","Back to camera"){leave()},48)
        val back=badge("undo","Undo"){move(undo,redo)}
        val forward=badge("redo","Redo"){move(redo,undo)}
        fun history(){
            back.alpha=if(undo.isEmpty()) .38f else 1f
            forward.alpha=if(redo.isEmpty()) .38f else 1f
        }
        history()
        back.setOnLongClickListener{this@Main.history();true}
        top.slot(back,48);top.slot(forward,48)
        lateinit var toggle:Badge
        toggle=badge("hist","RGB histogram",hist.visibility==View.VISIBLE){
            toggle.lit=!toggle.lit;toggle.invalidate()
            hist.visibility=if(toggle.lit)View.VISIBLE else View.GONE
            if(toggle.lit)hist.update(image.developed)
            prefs.edit().putBoolean("hist",toggle.lit).apply()
        }
        top.slot(toggle,48)
        if(resources.configuration.screenWidthDp>=372)top.slot(badge("history","Edit history"){this@Main.history()},48)
        top.slot(badge("options","Editor options"){options()},48)
        top.addView(button("Export",true){
            exportPanel()
        }.apply{textSize=14f;background=pill(MINT);typeface=Typeface.DEFAULT_BOLD},dp(80),dp(48))
        r.slot(HorizontalScrollView(this).apply{
            isFillViewport=true;isHorizontalScrollBarEnabled=false
            for(i in 0 until top.childCount-1)top.getChildAt(i).layoutParams=LinearLayout.LayoutParams(dp(48),dp(48),1f)
            addView(top)
        },52)
        val pane=FrameLayout(this)
        pane.setBackgroundColor(Color.BLACK)
        pane.addView(image,FrameLayout.LayoutParams(-1,-1))
        if(mode!=3)pane.addView(hist,FrameLayout.LayoutParams(dp(126),dp(60),Gravity.END or Gravity.TOP).apply{
            topMargin=dp(8);marginEnd=dp(8)
        })
        r.slot(pane,0,1f)
        if(mode==3){
            hist.contentDescription="Edited image histogram"
            r.slot(hist,61)
        }
        if(reveal){
            pane.scaleX=.92f;pane.scaleY=.92f
            pane.animate().scaleX(1f).scaleY(1f).setDuration(360).start()
            pane.sweep()
        }
        render(image,base,hist)
        val hint="Hold for original"
        val status=label(if(editMode==1)autoSummary else hint,13,sand).apply{
            maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END
        }
        image.compare={on->status.text=if(on)"Original" else if(editMode==1)autoSummary else hint}
        val navigation=row()
        listOf("Adjust","Relight","Compare").forEachIndexed{i,title->
            val selectedTab=listOf(0,2,3)[i]==mode
            navigation.slot(button(title){
                mode=listOf(0,2,3)[i];review()
            }.apply{
                textSize=14f
                setTextColor(if(selectedTab)INK else sand)
                if(selectedTab){background=activeTab();typeface=Typeface.DEFAULT_BOLD}
            },48)
        }
        navigation.slot(button("Masks"){maskStudio()}.apply{
            textSize=13f
            if(grade.masks.isNotEmpty()){text="Masks ${grade.masks.size}";setTextColor(MINT)}
        },48)
        navigation.slot(button("Presets"){presets()}.apply{textSize=13f},48)
        val helpButton=button("Critique"){
            if(!busy){
                sheet("Photo critique"){dlg->
                    slot(section("Original   /   On device"),34)
                    preview?.let{original->
                        val map=Bitmap.createScaledBitmap(original,240,(240f*original.height/original.width).roundToInt().coerceIn(1,360),true)
                        val px=IntArray(map.width*map.height)
                        map.getPixels(px,0,map.width,0,0,map.width,map.height)
                        var bright=0;var dark=0
                        for(i in px.indices){
                            val y=luma(px[i])
                            if(y>=248)bright++ else if(y<=7)dark++
                            if((i%map.width+i/map.width)%6<3){
                                if(y>=248)px[i]=0xffff344a.toInt() else if(y<=7)px[i]=0xff468bff.toInt()
                            }
                        }
                        if(bright+dark>px.size/200){
                            val diagram=Bitmap.createBitmap(px,map.width,map.height,Bitmap.Config.ARGB_8888)
                            slot(ImageView(this@Main).apply{setImageBitmap(diagram);scaleType=ImageView.ScaleType.FIT_CENTER},156)
                            slot(label("Red   ·   Near white ${100*bright/px.size}%      Blue   ·   Near black ${100*dark/px.size}%",13,sand),42)
                        }
                    }
                    if(helpNotes.isEmpty())slot(label("No clear issues detected. Check fine details at full size.",15,cream,true),72)
                    helpNotes.forEachIndexed{i,note->
                        val card=row(true).apply{
                            background=surface(SURFACE,18)
                            setPadding(dp(16),dp(12),dp(16),dp(14))
                            slot(label("0${i+1}    "+note.substringBefore(" · "),16,MINT,true),30)
                            addView(label(note.substringAfter(" · "),15,cream,true).apply{setLineSpacing(dp(3).toFloat(),1f)},-1,-2)
                        }
                        addView(card,-1,-2);slot(View(this@Main),8)
                    }
                    if(helpNotes.isNotEmpty())slot(button("Retake with Director"){
                        dlg.dismiss()
                        leave{
                            retake=retakeCue(helpNotes.first().substringBefore(" · "))
                            scouting=false;guide=true;specialMode="";live()
                        }
                    },52)
                    slot(button("Apply Auto",true){
                        dlg.dismiss()
                        val old=grade
                        grade=autoResult(old)
                        remember(old);editMode=1;mode=0;review()
                    },52)
                }
            }
        }
        navigation.addView(helpButton.apply{
            contentDescription="Photo critique";textSize=14f;setTextColor(MINT)
        },1,LinearLayout.LayoutParams(dp(72),dp(48)))
        navigation.background=studioPanel(20)
        navigation.setPadding(dp(4),0,dp(4),0)
        r.slot(HorizontalScrollView(this).apply{
            isFillViewport=true;isHorizontalScrollBarEnabled=false
            for(i in 0..5)navigation.getChildAt(i).layoutParams=LinearLayout.LayoutParams(dp(listOf(56,68,58,70,60,58)[i]),dp(48),1f)
            addView(navigation)
        },52)
        if(mode!=0){
            special(mode,r,pane,image,hist,base,auto={val old=grade;grade=autoResult(old);remember(old);editMode=1;review()})
            return
        }
        if(grade.woodland>0){
            r.slot(button("Woodland   ${grade.woodland}%   ·   Adjust"){
                val old=grade
                sheet("Woodland"){d->
                    slot(dial("Strength",old.woodland,0,100,{"$it%"}){n->
                        grade=old.copy(woodland=n);render(image,base,hist,32)
                    },78)
                    slot(button("Use natural Auto"){
                        grade=naturalAuto.copy(framing=old.framing,spots=old.spots,masks=old.masks,stock=old.stock,mix=old.mix)
                        d.dismiss()
                    },50)
                    d.setOnDismissListener{remember(old);editMode=2;review()}
                }
            }.apply{textSize=14f;setTextColor(MINT)},48)
        }else if(editMode==1)r.slot(status,32)
        val autoButton=button(if(learning)"✦  My Auto" else "✦  Auto"){
            val old=grade
            if(editMode!=1){
                grade=autoResult(old);remember(old);editMode=1;review()
            }else sheet("Auto colour"){dialog->
                var source=autoValues
                var amount=100
                val name=label(if(source.woodland>0)"Woodland" else "Film print",16,MINT)
                fun show(){
                    grade=autoResult(old,source,amount)
                    render(image,base,hist,36)
                }
                slot(name,34)
                slot(row().apply{
                    fun choice(title:String,recipe:Grade){
                        slot(button(title){source=recipe;name.text=title;show()}.apply{textSize=14f},48)
                    }
                    choice("Natural",naturalAuto)
                    choice("Film print",filmAuto)
                    if(autoValues.woodland>0||learning)choice(if(learning)"My Auto" else "Woodland",autoValues)
                },52)
                matched?.let{recipe->slot(button("Match reference"){source=recipe;name.text="Vision";show()},48)}
                slot(dial("Strength",100,0,100,{"$it%"}){amount=it;show()},78)
                slot(button("Cancel"){grade=old;dialog.dismiss()},48)
                dialog.setOnDismissListener{
                    if(old!=grade){remember(old);editMode=2}
                    review()
                }
            }
        }.apply{textSize=14f;setTextColor(MINT);if(editMode==1)background=pill(CHOSEN)}
        val tools=row().apply{setBackgroundColor(0xff131417.toInt());layoutParams=ViewGroup.LayoutParams(-2,-2)}
        fun item(icon:View,name:String,on:Boolean)=row(true).apply{
            contentDescription=name
            pressMotion(this)
            if(on&&icon is Category){
                background=android.graphics.drawable.InsetDrawable(pill(CHOSEN).apply{cornerRadius=dp(12).toFloat()},dp(2))
                appear(icon)
            }
            addView(icon,dp(32),dp(30))
            slot(label(name,12,if(on)MINT else sand).apply{letterSpacing=0f;setSingleLine()},18)
        }
        autoButton.text="✦";autoButton.textSize=20f
        tools.slot(item(autoButton,if(learning)"My Auto" else "Auto",true).apply{
            setOnClickListener{autoButton.performClick()}
        },56)
        groups.forEachIndexed{i,t->
            val tab=Category(this,i,i==group)
            tools.slot(item(tab,t,i==group).apply{
                isSelected=i==group
                setOnClickListener{if(!busy){group=i;selectedControl=0;review()}}
            },56)
        }
        val grab=handle()
        var startY=0f
        grab.contentDescription="Resize adjustment panel"
        grab.setOnTouchListener{_,e->
            if(e.actionMasked==0)startY=e.rawY
            if(e.actionMasked==1){
                panelSize=if(abs(e.rawY-startY)<dp(8))(panelSize+1)%3 else if(e.rawY<startY)2 else 0
                review()
            }
            true
        }
        pane.addView(grab,FrameLayout.LayoutParams(dp(80),dp(48),Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply{bottomMargin=dp(2)})
        grab.getChildAt(0).apply{background=pill(WHITE)}
        grab.background=android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,intArrayOf(0x00000000,0x66000000)).apply{cornerRadius=dp(20).toFloat()}
        if(panelSize==0)return
        r.slot(HorizontalScrollView(this).apply{
            isFillViewport=true;isHorizontalScrollBarEnabled=false
            for(i in 0 until tools.childCount)tools.getChildAt(i).layoutParams=LinearLayout.LayoutParams(dp(48),dp(54),1f)
            addView(tools)
            post{if(group>3)scrollTo(tools.width,0)}
        },56)
        val panel=row(true)
        panel.setBackgroundColor(0xff131417.toInt())
        panel.setPadding(dp(10),dp(6),dp(10),dp(8))
        fun edit(g:Grade,end:Boolean){
            if(busy)return
            grade=g;editMode=2;status.text=hint;autoButton.background=null
            fun redraw(v:View){
                if(v is ViewGroup)for(i in 0 until v.childCount)redraw(v.getChildAt(i)) else v.invalidate()
            }
            redraw(panel)
            render(image,base,hist,if(end)0 else 32)
            if(end)panel.post{history()}
        }

        if(group==3){
            val line=row()
            line.addView(button("Pick"){
                toast("Tap the photo to choose a colour")
                image.pick={pixel->band=nearestBand(pixel);review()}
            }.apply{setTextColor(MINT);textSize=14f},dp(54),dp(48))
            bands.forEachIndexed{i,t->
                val swatch=View(this).apply{
                    contentDescription=t
                    background=pill(swatches[i]).apply{if(i==band)setStroke(dp(3),WHITE)}
                    setOnClickListener{if(!busy){band=i;review()}}
                }
                line.addView(FrameLayout(this).apply{
                    addView(swatch,FrameLayout.LayoutParams(dp(28),dp(28),Gravity.CENTER))
                    setOnClickListener{swatch.performClick()}
                },dp(48),dp(48))
            }
            panel.slot(HorizontalScrollView(this).apply{addView(line);post{scrollTo((band-2)*dp(48),0)}},48)
        }
        if(group==4){
            val line=row()
            listOf("Shadows","Midtones","Highlights").forEachIndexed{i,t->
                line.slot(button(t){wheel=i;review()}.apply{
                    textSize=13f
                    if(wheel==i){background=pill(CHOSEN);setTextColor(MINT)}
                },48)
            }
            panel.slot(line,48)
            panel.slot(ToneCanvas(this,wheel,::edit),114)
            val hue=listOf(13,46,15)[wheel]
            val ids=listOf(hue,hue+1,48+wheel,51,17)
            val strip=row();val single=row(true)
            fun choose(j:Int){
                for(i in ids.indices)strip.getChildAt(i).background=if(i==j)pill(CHOSEN) else null
                single.removeAllViews();single.slot(StripSlider(this,ids[j],::edit),74);appear(single)
            }
            ids.forEachIndexed{i,id->strip.addView(button(labels[id]){choose(i)}.apply{textSize=13f;setPadding(dp(12),0,dp(12),0)},-2,dp(48))}
            panel.slot(HorizontalScrollView(this).apply{addView(strip)},48);panel.slot(single,74);choose(0)
        }else{
            if(group==2){
                curvePanel(panel,channel,{channel=it;review()},{grade},::remember,::edit)
            }else
            {
                val ids=controls(group,band).toList()
                selectedControl=selectedControl.coerceIn(ids.indices)
                val strip=row()
                val scroll=HorizontalScrollView(this).apply{addView(strip);isHorizontalScrollBarEnabled=false}
                val single=row(true)
                fun choose(index:Int){
                    selectedControl=index.coerceIn(ids.indices)
                    for(j in ids.indices)strip.getChildAt(j).apply{
                        background=if(j==selectedControl)android.graphics.drawable.InsetDrawable(pill(0x22ffcc74),0,dp(7),0,dp(7)) else null
                        (this as TextView).setTextColor(if(j==selectedControl)MINT else sand)
                    }
                    val activeView=strip.getChildAt(selectedControl)
                    scroll.post{scroll.smoothScrollTo(activeView.left-(scroll.width-activeView.width)/2,0)}
                    single.removeAllViews();appear(single)
                    single.slot(StripSlider(this,ids[selectedControl],::edit),if(panelSize==2)130 else 78)
                }
                ids.forEachIndexed{j,id->strip.addView(button(labels[id]){choose(j)}.apply{textSize=14f;minWidth=dp(78);setPadding(dp(14),0,dp(14),0)},-2,dp(48))}
                panel.slot(scroll,48);panel.slot(single,if(panelSize==2)130 else 78);choose(selectedControl)
                var first=grade;var index=selectedControl;var vertical:Boolean?=null
                image.scrub={x,y,end->
                    if(vertical==null){vertical=abs(y)>abs(x);first=grade;index=selectedControl}
                    if(vertical==true){
                        val next=(index-(y/dp(54)).roundToInt()).coerceIn(ids.indices)
                        if(next!=selectedControl)choose(next)
                    }else{
                        val id=ids[index];edit(first.adjusted(id,first[id]+(x/dp(2)).roundToInt()),end)
                        single.getChildAt(0).invalidate()
                    }
                    if(end){if(vertical==false)remember(first);vertical=null}
                }
            }
        }
        val body=ScrollView(this).apply{addView(panel);isVerticalScrollBarEnabled=true}
        val height=resources.configuration.screenHeightDp
        r.slot(body,min((height*.38f).toInt(),if(group==2)274 else if(group==4)350 else (if(group==3)196 else 148)+(if(panelSize==2)52 else 0)))
        appear(panel)
    }
    private fun special(tab:Int,r:LinearLayout,pane:FrameLayout,image:PhotoView,hist:Histogram,base:Bitmap,auto:()->Unit){
        val body=row(true)
        body.background=studioPanel();body.setPadding(dp(12),0,dp(12),0)
        fun update(g:Grade,end:Boolean){
            grade=g;editMode=2;render(image,base,hist,if(end)0 else 32)
        }
        fun dial(title:String,initial:Int,min:Int,max:Int,change:(Int)->Grade){
            val name=label(title,14,cream,true)
            val value=label(initial.toString(),14,MINT)
            val line=row()
            val seek=SeekBar(this)
            seek.max=max-min;seek.progress=initial-min;seek.contentDescription=title
            seek.progressTintList=android.content.res.ColorStateList.valueOf(MINT)
            seek.thumbTintList=seek.progressTintList
            var prior=grade
            seek.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onStartTrackingTouch(v:SeekBar){prior=grade}
                override fun onProgressChanged(v:SeekBar,i:Int,user:Boolean){
                    if(user&&!busy){value.text=(i+min).toString();update(change(i+min),false);pane.getChildAt(pane.childCount-1).invalidate()}
                }
                override fun onStopTrackingTouch(v:SeekBar){if(!busy){remember(prior);update(grade,true);review()}}
            })
            line.addView(name,dp(74),dp(45));line.slot(seek,48);line.addView(value,dp(38),dp(45))
            body.slot(line,48)
        }
        run{
            val focus=tab==2
            pane.addView(Proof(this,image,focus){x,y,end->
                update(grade.copy(x=(x*100).roundToInt(),y=(y*100).roundToInt()),end)
            },FrameLayout.LayoutParams(-1,-1))
            if(focus){
                body.slot(label("Drag the circle to place the light",14,sand),36)
                dial("Light",grade.power,-100,100){grade.copy(power=it)}
                dial("Radius",grade.radius,8,100){grade.copy(radius=it)}
                body.slot(button("Reset light"){
                    val old=grade;grade=old.copy(power=0,x=50,y=50,radius=38);remember(old);review()
                },44)
            }else{
                body.slot(label(if(grade==Grade())"No adjustments yet" else "Drag to compare   ·   "+stocks[grade.stock],14,sand),42)
                body.slot(button(if(grade==Grade())"✦   Try Auto" else "Continue editing",true){
                    if(grade==Grade())auto() else{mode=0;review()}
                }.apply{background=pill(MINT)},50)
            }
        }
        r.slot(body,if(tab==2)188 else 100)
        appear(body)
    }
    private var exportingEdit=true
    private fun chooseFolder(edited:Boolean){
        exportingEdit=edited
        runCatching{startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply{
            type="image/jpeg";addCategory(Intent.CATEGORY_OPENABLE)
            putExtra(Intent.EXTRA_TITLE,"FRAME_"+System.currentTimeMillis()+".jpg")
        },51)}.onFailure{toast("No file picker available")}
    }
    private fun exportTo(out:java.io.OutputStream,data:ByteArray,effect:Grade,edited:Boolean,small:Boolean){
        if(!edited){out.write(data);return}
        val limit=if(small)2000000 else (Runtime.getRuntime().maxMemory()/24).coerceAtMost(13000000).toInt()
        val full=decode(data,limit)
        val framed=reframe(full,effect.framing)
        if(framed!==full)full.recycle()
        val factor=exportEdge.toFloat()/max(framed.width,framed.height)
        val img=if(factor>0&&factor<1)Bitmap.createScaledBitmap(framed,max(1,(factor*framed.width).roundToInt()),max(1,(factor*framed.height).roundToInt()),true) else framed
        if(img!==framed)framed.recycle()
        val copy=try{applyGrade(img,effect)}finally{img.recycle()}
        try{
            if(!copy.compress(Bitmap.CompressFormat.JPEG,jpegQuality,out))throw java.io.IOException("JPEG encoder failed")
        }finally{copy.recycle()}
    }
    fun save(edited:Boolean)=writePhoto(edited,null,false)
    private fun writePhoto(edited:Boolean,destination:android.net.Uri?,small:Boolean){
        if(busy)return
        val data=original?:return
        val effect=grade
        val kind=if(edited)"edit" else "original"
        busy=true;toast("Saving $kind…")
        worker.execute{
            var stage="open the photo library"
            val error=runCatching{
                val values=ContentValues().apply{
                    put(MediaStore.MediaColumns.DISPLAY_NAME,"FRAME_${System.currentTimeMillis()}_$kind.jpg")
                    put(MediaStore.MediaColumns.MIME_TYPE,"image/jpeg")
                    put(MediaStore.MediaColumns.RELATIVE_PATH,"Pictures/FRAME/")
                    put(MediaStore.MediaColumns.IS_PENDING,1)
                }
                val uri=destination?:contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values)
                    ?:throw java.io.IOException("MediaStore insert")
                try{
                    stage="open the destination"
                    val stream=contentResolver.openOutputStream(uri)?:throw java.io.IOException("No stream")
                    stage="write the JPEG"
                    stream.buffered(65536).use{exportTo(it,data,effect,edited,small)}
                    if(destination==null){
                        stage="publish to the gallery"
                        values.clear();values.put(MediaStore.MediaColumns.IS_PENDING,0)
                        check(contentResolver.update(uri,values,null,null)>0)
                    }
                }catch(e:Throwable){
                    if(destination==null)runCatching{contentResolver.delete(uri,null,null)}
                    throw e
                }
            }.exceptionOrNull()
            runOnUiThread{
                busy=false
                if(isDestroyed||isFinishing)return@runOnUiThread
                if(error!=null){
                    android.util.Log.e("Frame","Export failed at $stage",error)
                    val reason=when{
                        error is OutOfMemoryError->"The photo needs more working memory. Try a smaller copy."
                        error is SecurityException->"Android denied access to this destination. Choose another folder."
                        error is ImageDecoder.DecodeException->"Android couldn’t decode the original. Try saving the original file."
                        generateSequence(error){it.cause}.any{it.message?.contains("ENOSPC")==true||it is android.system.ErrnoException&&it.errno==android.system.OsConstants.ENOSPC}->"The destination is full. Choose a different location."
                        else->"Couldn’t $stage (${error.javaClass.simpleName}). Try another folder."
                    }
                    sheet("Photo still open"){dlg->
                        addView(label(reason+" Your edits are still here.",15,sand,true),-1,-2)
                        slot(button("Save as…"){dlg.dismiss();chooseFolder(edited)},52)
                        if(edited&&!small)slot(button("Try 2 MP"){dlg.dismiss();writePhoto(true,null,true)},52)
                    }
                    return@runOnUiThread
                }
                if(edited)savedGrade=effect else originalSaved=true
                if(edited&&learning&&editMode==2&&!learned&&effect!=Grade()&&effect.v.take(10)!=autoValues.v.take(10)){
                    val memory=taste();memory.learn(scene,neutralAuto,effect)
                    prefs.edit().putString("taste",memory.serialize()).apply();learned=true
                }
                toast(if(destination!=null)"Saved to selected folder" else "Saved $kind to Pictures/FRAME")
            }
        }
    }
}
