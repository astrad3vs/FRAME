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
    val ink=0xff111214.toInt()
    val cream=0xfff3f0e9.toInt()
    val sand=0xffc9bba5.toInt()
    val prefs by lazy {getSharedPreferences("shoot",0)}
    val sensors by lazy {getSystemService(SENSOR_SERVICE) as SensorManager}
    val worker=Executors.newSingleThreadExecutor()
    var lens:Lens?=null
    var front=false
    var guide=true
    var auto=true
    var grid=true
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
    var autoSummary=""
    private var latest:Bitmap?=null
    private var latestGrade:Grade?=null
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
    var tool=0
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
        gravity=if(left) Gravity.START or Gravity.CENTER_VERTICAL else Gravity.CENTER
        if(size>=24){ typeface=Typeface.DEFAULT_BOLD;letterSpacing=-.04f }
        if(size<=12)letterSpacing=.14f
    }
    fun pill(color:Int)=GradientDrawable().apply{setColor(color);cornerRadius=dp(32).toFloat()}
    fun button(t:String,solid:Boolean=false,action:()->Unit)=label(t,16,if(solid)ink else cream).apply{
        if(solid)background=pill(cream)
        setOnClickListener{if(!busy)action()}
    }
    fun root(name:String):LinearLayout {
        release();page=name
        val r=row(true)
        r.setBackgroundColor(ink);r.setPadding(dp(18),dp(6),dp(18),dp(10))
        val frame=FrameLayout(this)
        frame.setBackgroundColor(ink)
        frame.setOnApplyWindowInsetsListener{v,i->
            val b=i.getInsetsCompat()
            v.setPadding(b.left,b.top,b.right,b.bottom);i
        }
        frame.addView(r);setContentView(frame)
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
        grid=prefs.getBoolean("grid",true)
        auto=prefs.getBoolean("auto",true)
        page="live"
    }
    fun toast(msg:String)=Toast.makeText(this,msg,Toast.LENGTH_SHORT).show()
    fun release(){
        zoomAnimation?.cancel();zoomAnimation=null
        lens?.close();lens=null;sensors.unregisterListener(this)
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    override fun onResume(){
        super.onResume();active=true
        if(page=="live"){
            cameraGranted=checkSelfPermission(Manifest.permission.CAMERA)==0
            if(cameraGranted)live() else permission()
        }
    }
    fun permission(){
        val r=root("live")
        r.slot(label("FRAME.",40),0,1f)
        r.slot(label("Allow camera access to see live suggestions.\nYour photos stay on this device.",16,sand),100)
        fun ask(){tried=true;requestPermissions(arrayOf(Manifest.permission.CAMERA),1)}
        r.slot(button("Allow camera",true){ask()},52)
        r.slot(button("App settings"){startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:$packageName")))},56)
        if(!tried)ask()
    }
    override fun onRequestPermissionsResult(code:Int,p:Array<out String>,result:IntArray){
        super.onRequestPermissionsResult(code,p,result)
        if(result.firstOrNull()==0&&active)live()
    }
    override fun onPause(){active=false;release();super.onPause()}
    override fun onDestroy(){generation++;worker.execute{detector?.close()};worker.shutdown();super.onDestroy()}
    override fun onBackPressed(){
        if(!busy)when{
            page=="review"->live()
            tutorial->endTour()
            else->finish()
        }
    }
    override fun onAccuracyChanged(s:Sensor?,a:Int){}
    override fun onSensorChanged(e:SensorEvent){
        val x=e.values[0];val y=e.values[1]
        if(y>3)tilt=.8f*tilt+.2f*Math.toDegrees(atan2(x,y).toDouble()).toFloat()
        finder.tilt=if(y>3)tilt else null
        finder.invalidate()
    }
    fun badge(type:String,desc:String,on:Boolean=false,act:()->Unit)=Badge(this,type).apply{
        contentDescription=desc;lit=on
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
        v.alpha=0f;v.translationY=dp(9).toFloat()
        v.animate().alpha(1f).translationY(0f).setDuration(260).start()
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
        val tips=listOf("Green corners suggest a subject. If glare distracts the guide, tap your subject.",
            "Pan slowly until the corners meet the centre. Hold still for auto zoom. Pinch to take control.",
            "Press the shutter, then try Auto or Manual. Save before retaking. Choose Photo for a clean camera.")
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
    fun reset(){
        zoomAnimation?.cancel()
        director=Director();locked=false;tap=null
        finder.locked=false;finder.guiding=guide;finder.point=null;finder.invalidate()
        if(lens?.ready==true)lens?.aim(1f)
        updateZoom()
        tip.text=if(guide)"Looking for a subject…" else "Tap to focus  ·  Pinch to zoom"
    }
    fun updateZoom(){
        val z=lens?.zoom?:1f
        zoomLabel.text=if(z<=1.01f)"1×" else java.lang.String.format(java.util.Locale.US,"%.2f×  ↺",z)
    }
    fun live(){
        generation++;original=null;preview=null;latest=null;latestGrade=null
        val r=root("live")
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val mark=badge("mark","FRAME tutorial",true){tour()}
        mark.scaleX=.3f;mark.scaleY=.3f;mark.rotation=-55f
        mark.animate().scaleX(1f).scaleY(1f).rotation(0f).setDuration(550).setInterpolator(android.view.animation.OvershootInterpolator()).start()
        val top=row()
        top.addView(mark,dp(42),dp(48))
        top.slot(label("FRAME.",20,cream,true).apply{typeface=Typeface.DEFAULT_BOLD},48)
        var smartLabel:TextView?=null
        lateinit var gridButton:Badge
        gridButton=badge("grid","Switch grid",grid){
            grid=!grid;gridButton.lit=grid;gridButton.invalidate()
            if(!guide)smartLabel?.text=if(grid)"Grid on" else "Grid off"
            finder.showGrid=grid;finder.invalidate()
            prefs.edit().putBoolean("grid",grid).apply()
        }
        top.addView(gridButton,dp(48),dp(48))
        top.addView(badge("help","Replay tutorial"){tour()},dp(48),dp(48))
        r.slot(top,52)
        val holder=FrameLayout(this)
        r.slot(holder,0,1f)
        finder=Finder(this).apply{showGrid=grid;guiding=guide}
        overlay=FrameLayout(this)
        tip=label("Opening camera…",15,cream)
        r.slot(tip,46)
        val photo=button("Photo"){}
        val guided=button("Director"){}
        val smart=label("",13)
        smartLabel=smart
        fun refresh(){
            photo.setTextColor(if(guide)sand else INK)
            guided.setTextColor(if(guide)INK else sand)
            photo.background=if(!guide)pill(WHITE) else null
            guided.background=if(guide)pill(MINT) else null
            smart.text=if(!guide)"Grid "+(if(grid)"on" else "off") else if(auto)"Auto zoom\nOn" else "Auto zoom\nOff"
            smart.setTextColor(if(guide&&auto)MINT else cream)
        }
        fun switch(on:Boolean){
            guide=on
            prefs.edit().putBoolean("guide",guide).apply()
            if(tutorial)endTour() else reset()
            refresh()
        }
        photo.setOnClickListener{switch(false)}
        guided.setOnClickListener{switch(true)}
        smart.setOnClickListener{
            if(guide){
                auto=!auto;prefs.edit().putBoolean("auto",auto).apply();reset()
            }else gridButton.performClick()
            refresh()
        }
        zoomLabel=label("1×",15,MINT).apply{setOnClickListener{reset()};contentDescription="Reset zoom and guidance"}
        r.slot(row().apply{slot(photo,40);slot(guided,40);slot(zoomLabel,46)},48)
        val shutter=badge("shutter","Take photograph"){
            if(lens?.ready==true){
                if(tutorial){tutorial=false;overlay.removeAllViews();prefs.edit().putBoolean("tour2",true).apply()}
                zoomAnimation?.cancel()
                tip.text="Capturing…";lens?.shoot()
                finder.animate().alpha(.18f).setDuration(70).withEndAction{finder.alpha=1f}.start()
            }else if(lens==null)live()
        }
        r.slot(row().apply{
            slot(smart,62)
            slot(shutter,84)
            slot(FrameLayout(this@Main).apply{
                addView(badge("flip","Switch camera"){front=!front;live()},FrameLayout.LayoutParams(dp(56),dp(56),Gravity.CENTER))
            },74)
        },92)
        refresh()
        val v=TextureView(this)
        val local=finder
        director=Director();locked=false;tap=null;tutorial=false
        gestures(v)
        holder.post{
            if(page!="live"||!active||!holder.isAttachedToWindow||local!==finder)return@post
            val w=min(holder.width,holder.height*3/4)
            for(child in listOf(v,local))holder.addView(child,FrameLayout.LayoutParams(w,w*4/3,Gravity.CENTER))
            holder.addView(overlay,FrameLayout.LayoutParams(-1,-1))
            val l=Lens(v,front,{message->
                if(message.isEmpty()){
                    reset();watch(v)
                    if(!prefs.getBoolean("tour2",false))tour()
                }else{tip.text=message;lens=null}
            },{bytes,angle->openPhoto(bytes,angle)})
            lens=l;v.surfaceTextureListener=l
            if(v.isAvailable)l.onSurfaceTextureAvailable(v.surfaceTexture!!,w,w*4/3)
            sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let{sensors.registerListener(this,it,SensorManager.SENSOR_DELAY_UI)}
        }
    }
    fun gestures(v:TextureView){
        val pinch=ScaleGestureDetector(this,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
            override fun onScale(d:ScaleGestureDetector):Boolean{
                val l=lens?:return false
                if(!l.ready)return false
                zoomAnimation?.cancel();locked=true;finder.point=null;finder.locked=true;finder.invalidate()
                if(l.aim(l.zoom*d.scaleFactor))updateZoom()
                tip.text="Manual zoom  ·  Tap the zoom value to reset"
                return true
            }
        })
        val gesture=GestureDetector(this,object:GestureDetector.SimpleOnGestureListener(){
            override fun onDown(e:MotionEvent)=true
            override fun onSingleTapUp(e:MotionEvent):Boolean{
                val l=lens?:return false
                if(!l.ready||pinch.isInProgress)return false
                val x=e.x/v.width;val y=e.y/v.height
                val selected=Spot((x*W).toInt(),(y*H).toInt())
                zoomAnimation?.cancel()
                l.aim(l.zoom,x,y)
                finder.point=selected;finder.invalidate()
                if(guide&&l.zoom<=1.01f){
                    locked=false;finder.locked=false;director=Director();tap=selected
                    tip.text="Move your choice to the centre"
                }else{
                    finder.locked=true
                    tip.text="Tap to focus  ·  Pinch to zoom"
                    v.postDelayed({if(finder.point===selected){finder.point=null;finder.invalidate()}},850)
                }
                return true
            }
        })
        v.setOnTouchListener{_,event->
            if(!tutorial){pinch.onTouchEvent(event);gesture.onTouchEvent(event)}
            true
        }
    }
    fun watch(v:TextureView){
        val l=lens?:return
        val poll=object:Runnable{
            override fun run(){
                if(lens!==l||!active||!l.ready)return
                if(!guide||locked||tutorial){v.postDelayed(this,200);return}
                val frame=if(director.searching)v.getBitmap(360,480) else v.getBitmap(W,H)
                if(frame==null){v.postDelayed(this,140);return}
                val chosen=tap;tap=null
                val engine=director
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
                    frame.recycle()
                    val result=engine.process(p,face,chosen,detected)
                    runOnUiThread{
                        if(lens===l&&active){
                            if(director===engine&&guide&&!locked&&!tutorial&&l.ready)showResult(l,result)
                            v.postDelayed(this,130)
                        }
                    }
                }
            }
        }
        v.postDelayed(poll,420)
    }
    fun showResult(l:Lens,s:Suggestion){
        val q=s.point
        finder.point=q;finder.invalidate()
        val low=s.light<43
        tip.text=when{
            s.lost->"Lost the subject. Tap it to try again."
            low->"Try more light before zooming in"
            q==null->if(noModel)"Basic guide  ·  Tap a subject" else "Tap a subject or try another angle"
            abs(q.x-W/2)>7||abs(q.y-H/2)>9->if(q.face)"Bring the face to the centre" else if(q.name.isNotBlank()) "Centre the "+q.name else "Pan toward the green corners"
            !s.ready->"Hold still…"
            else->"Framed  ·  Take the shot"
        }
        if(q==null||!s.ready||low)return
        val currentFinder=finder
        currentFinder.postDelayed({
            if(currentFinder===finder && locked && lens===l){
                currentFinder.point=null;currentFinder.invalidate()
                if(l.ready)tip.text="Tap the zoom value to reframe"
            }
        },2400)
        locked=true;finder.locked=true
        val z=if(auto&&q.area<.43f)gentleZoom(l.mega,l.maximum) else 1f
        val x=q.x.toFloat()/W;val y=q.y.toFloat()/H
        if(z<=1.01f){l.aim(1f,x,y);return}
        tip.text="Framing…"
        zoomAnimation=android.animation.ValueAnimator.ofFloat(1f,z).apply{
            duration=460
            addUpdateListener{
                if(lens===l&&l.ready){
                    if(!l.aim(it.animatedValue as Float,x,y,true)){
                        it.cancel();tip.text="Zoom unavailable  ·  Pinch to retry"
                    }
                    updateZoom()
                    if(it.animatedFraction>=.999f){
                        finder.point=Spot(W/2,H/2);finder.invalidate()
                        tip.text="Framed  ·  Take the shot or reset zoom"
                    }
                }
            }
            start()
        }
    }
    private var angle=90
    fun decode(data:ByteArray,limit:Int):Bitmap{
        val raw=ImageDecoder.decodeBitmap(ImageDecoder.createSource(java.nio.ByteBuffer.wrap(data))){decoder,info,_->
            decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
            val a=info.size.width;val b=info.size.height
            val scale=min(1.0,sqrt(limit.toDouble()/a/b))
            decoder.setTargetSize((a*scale).toInt().coerceAtLeast(1),(b*scale).toInt().coerceAtLeast(1))
            decoder.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
        }
        if(raw.width<=raw.height||angle%180==0)return raw
        val portrait=Bitmap.createBitmap(raw,0,0,raw.width,raw.height,Matrix().apply{postRotate(angle.toFloat())},true)
        if(raw!==portrait)raw.recycle()
        return portrait
    }
    fun openPhoto(data:ByteArray,rotation:Int){
        release();angle=rotation;page="decoding";busy=true;tip.text="Preparing the photo…"
        worker.execute{
            val out=runCatching{
                val image=decode(data,990000)
                val sample=Bitmap.createScaledBitmap(image,144,192,true)
                val p=IntArray(144*192)
                sample.getPixels(p,0,144,0,0,144,192)
                val obj=detect(image).maxByOrNull{it.score+minOf(.2f,it.area)}
                image to analyse(p,144,obj)
            }.getOrNull()
            runOnUiThread{
                if(!isDestroyed){
                    busy=false
                    if(out!=null){
                        original=data;preview=out.first;autoValues=out.second.grade;autoSummary=out.second.summary;undo.clear();redo.clear();group=0;band=0
                        grade=Grade();tool=0;editMode=0;review()
                    }else{toast("Couldn’t open this photo.");if(active)live() else page="live"}
                }
            }
        }
    }
    fun remember(old:Grade){
        if(old!=grade){
            undo.add(old);redo.clear()
            if(undo.size>70)undo.removeAt(0)
        }
    }
    fun move(from:MutableList<Grade>,to:MutableList<Grade>){
        if(from.isEmpty()){toast("No more changes");return}
        to.add(grade);grade=from.removeAt(from.lastIndex);editMode=2;review()
    }
    // Full size export uses the same grade as the preview with bounded scratch memory.
    private fun applyGrade(img:Bitmap,g:Grade):Bitmap{
        val w=img.width;val h=img.height
        val out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
        val develop=Develop(g)
        val input=IntArray(w*102)
        for(y in 0 until h step 96){
            val top=maxOf(0,y-3);val rows=minOf(h-y,96)
            img.getPixels(input,0,w,0,top,w,minOf(h,y+rows+3)-top)
            val pixels=develop.render(input,w,h,y,y-top,rows)
            out.setPixels(pixels,0,w,0,y,w,rows)
        }
        return out
    }
    fun render(image:ImageView,base:Bitmap,delay:Long=0){
        val token=++generation;val g=grade
        if(g==Grade()){image.setImageBitmap(base);return}
        if(latestGrade==g&&latest!=null){image.setImageBitmap(latest);return}
        image.postDelayed({
            if(generation!=token||isDestroyed||worker.isShutdown)return@postDelayed
            worker.execute{
                if(token!=generation)return@execute
                val developed=runCatching{applyGrade(base,g)}.getOrNull()
                runOnUiThread{
                    if(token==generation&&page=="review"&&!isDestroyed){
                        latest=developed;latestGrade=g
                        image.setImageBitmap(developed?:base)
                        if(developed==null)toast("Preview unavailable")
                    }else developed?.recycle()
                }
            }
        },delay)
    }
    private fun looks(){
        val names=Array(3){i->prefs.getString("lookName$i",null)?:"Empty slot ${i+1}"}
        android.app.AlertDialog.Builder(this).setTitle("My looks")
            .setItems(names){_,i->
                val saved=prefs.getString("grade$i",null)
                val actions=android.app.AlertDialog.Builder(this).setTitle(names[i])
                if(saved!=null)actions.setPositiveButton("Apply"){_,_->
                    val values=saved.split(",").mapNotNull{it.toIntOrNull()}
                    if(values.size==labels.size){
                        val old=grade;grade=Grade(values);remember(old);editMode=2;review()
                    }
                }
                actions.setNeutralButton(if(saved==null)"Save current" else "Replace…"){_,_->
                    val box=EditText(this).apply{hint="Look name";setSingleLine();if(saved!=null)setText(names[i])}
                    android.app.AlertDialog.Builder(this).setTitle("Save current adjustments").setView(box)
                        .setPositiveButton("Save"){_,_->
                            val title=box.text.toString().trim().take(35).ifBlank{"Look ${i+1}"}
                            prefs.edit().putString("lookName$i",title).putString("grade$i",grade.v.joinToString(",")).apply()
                            toast("Saved "+title)
                        }.setNegativeButton("Cancel",null).show()
                }.setNegativeButton("Cancel",null).show()
            }.setNegativeButton("Close",null).show()
    }
    fun review(){
        val base=preview?:return
        val r=root("review")
        r.slot(row().apply{
            slot(button("Retake"){live()},46)
            slot(button("Undo"){move(undo,redo)},46)
            slot(button("Redo"){move(redo,undo)},46)
            slot(button("Reset"){val prev=grade;grade=Grade();remember(prev);editMode=0;review()},46)
        },46)
        val image=ImageView(this).apply{setImageBitmap(latest?:base)}
        r.slot(image,0,1f)
        render(image,base)
        val caption=when(editMode){
            0->"Hold the photo to compare after editing"
            1->autoSummary
            else->when{group==4&&grade[14]+grade[16]==0->"Raise Shadow tone or Light tone to see hue changes"
                group==3->"Adjust "+bands[band].lowercase()+" areas only"
                else->"Hold for original  ·  Double-tap a value to reset"}
        }
        val compare=label(caption,13,sand)
        image.setOnTouchListener{_,e->
            if(e.actionMasked==MotionEvent.ACTION_DOWN){
                generation++;image.setImageBitmap(base);compare.text="Original"
            }else if(e.actionMasked==MotionEvent.ACTION_UP||e.actionMasked==MotionEvent.ACTION_CANCEL){
                compare.text=caption;render(image,base)
            }
            true
        }
        r.slot(compare,32)
        r.slot(row().apply{
            slot(button("✦  Auto",editMode==1){
                val prev=grade;grade=autoValues;remember(prev);editMode=1;review()
            },44)
            slot(button("Manual",editMode==2){editMode=2;review()},44)
            slot(button("Looks"){looks()},44)
        },50)
        if(editMode==2){
            fun strip(titles:List<String>,selected:Int,action:(Int)->Unit):HorizontalScrollView{
                val line=row()
                val scroll=HorizontalScrollView(this).apply{isHorizontalScrollBarEnabled=false;addView(line)}
                titles.forEachIndexed{i,t->
                    val v=label(t,14,if(i==selected)MINT else sand)
                    v.setPadding(dp(12),0,dp(12),0)
                    if(i==selected)v.background=pill(0xff24332c.toInt())
                    v.setOnClickListener{if(!busy)action(i)}
                    line.addView(v,-2,dp(38))
                    if(i==selected)scroll.post{scroll.scrollTo(max(0,v.left-(scroll.width-v.width)/2),0)}
                }
                return scroll
            }
            r.slot(strip(groups,group){group=it;tool=controls(it,band).first;review()},43)
            if(group==3)r.slot(strip(bands,band){band=it;tool=controls(3,it).first+((tool-22)%3);review()},42)
            val range=controls(group,band)
            if(tool !in range)tool=range.first
            r.slot(strip(range.map{labels[it]},tool-range.first){tool=range.first+it;review()},43)
            val value=label(labels[tool]+"   "+grade.value(tool),14,MINT)
            val gesture=GestureDetector(this,object:GestureDetector.SimpleOnGestureListener(){
                override fun onDown(e:MotionEvent)=true
                override fun onDoubleTap(e:MotionEvent):Boolean{
                    if(!busy){val prev=grade;grade=grade.adjusted(tool,0);remember(prev);review()}
                    return true
                }
            })
            value.setOnTouchListener{_,e->gesture.onTouchEvent(e)}
            r.slot(value,30)
            val activeTool=tool
            val seek=SeekBar(this)
            val floor=minimum(tool)
            seek.max=maximum(tool)-floor;seek.progress=grade[tool]-floor
            seek.contentDescription=labels[tool]
            seek.progressTintList=android.content.res.ColorStateList.valueOf(MINT)
            seek.thumbTintList=seek.progressTintList
            var before=grade
            seek.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onProgressChanged(s:SeekBar,p:Int,user:Boolean){
                    if(!busy&&user){
                        grade=grade.adjusted(activeTool,p+floor)
                        if(group==4)compare.text=if(grade[14]+grade[16]==0)"Raise Shadow tone or Light tone to see hue changes" else "Hold for original"
                        value.text=labels[activeTool]+"   "+grade.value(activeTool)
                        render(image,base,42)
                    }
                }
                override fun onStartTrackingTouch(s:SeekBar){before=grade}
                override fun onStopTrackingTouch(s:SeekBar){remember(before);render(image,base)}
            })
            r.slot(seek,44)
        }else{
            val message=if(editMode==1)"Open Manual to fine-tune this grade." else "Choose a finish or keep the original."
            r.slot(label(message,14,WHITE),50)
        }
        r.slot(row().apply{
            slot(button("Save original"){save(false)},48)
            slot(button("Save edit",true){if(editMode==0)toast("Choose Auto or Manual first") else save(true)},48)
        },58)
    }
    fun save(edited:Boolean){
        val data=original?:return
        if(preview==null)return
        val effect=grade
        val kind=if(edited)"edit" else "original"
        busy=true
        toast("Saving $kind…")
        worker.execute{
            val ok=runCatching{
                val values=ContentValues().apply{
                    put("display_name","FRAME_${System.currentTimeMillis()}_$kind.jpg")
                    put("mime_type","image/jpeg");put("relative_path","Pictures/FRAME");put("is_pending",1)
                }
                val uri=contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values)!!
                try{
                    contentResolver.openOutputStream(uri)!!.use{out->
                        if(!edited)out.write(data) else{
                            // Allow headroom for two RGBA buffers and the camera JPEG.
                            val limit=(Runtime.getRuntime().maxMemory()/20).coerceAtMost(13000000).toInt()
                            val img=decode(data,limit)
                            val copy=applyGrade(img,effect)
                            img.recycle()
                            check(copy.compress(Bitmap.CompressFormat.JPEG,96,out))
                            copy.recycle()
                        }
                    }
                    values.clear();values.put("is_pending",0)
                    check(contentResolver.update(uri,values,null,null)>0)
                }catch(e:Throwable){contentResolver.delete(uri,null,null);throw e}
            }.isSuccess
            runOnUiThread{busy=false;toast(if(ok)"Saved $kind to Pictures/FRAME" else "Couldn’t save. Check free storage.")}
        }
    }
}
