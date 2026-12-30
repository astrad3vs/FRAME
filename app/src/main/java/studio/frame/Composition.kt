package studio.frame

import android.content.Context
import android.graphics.*
import android.view.*
import android.widget.*
import kotlin.math.*

val guides=listOf(
    "Off" to "Hide composition lines for a clean view.",
    "Rule of Thirds" to "Place eyes or a point of interest at an intersection.",
    "Golden Ratio Grid" to "Align your subject with a 38% or 62% crossing.",
    "Frame in a Frame" to "Use Adjust guide to fit a doorway once or move the frame yourself.",
    "Golden Spiral" to "Lead the eye along a curve to the small end.",
    "Symmetry" to "Balance both halves around the central axis.",
    "Leading lines" to "Line up a road or path toward the vanishing point.",
    "Diagonals" to "Follow the sloping lines to create movement.",
    "Triangle" to "Group three subjects near the three corners.",
    "Negative space" to "Place the subject in the ring. Leave the rest quiet.",
    "Horizon" to "Match the horizon to the line to leave room for sky.",
    "Portrait" to "Match the eyes to the bar and leave space above.",
    "Reflection" to "Split a scene and its reflection along the middle.",
    "S curve" to "Follow a winding road or river through the scene."
)

fun drawGuide(c:Canvas,w:Float,h:Float,id:Int,flip:Boolean,ink:Int,stroke:Float,border:FloatArray?=null){
    if(id==0||w<=0||h<=0)return
    c.save();c.clipRect(0f,0f,w,h)
    if(flip&&id!=3)c.scale(-1f,-1f,w/2,h/2)
    val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=ink;style=Paint.Style.STROKE;strokeWidth=stroke;strokeCap=Paint.Cap.ROUND}
    fun line(x:Float,y:Float,u:Float,v:Float)=c.drawLine(x*w,y*h,u*w,v*h,p)
    fun ring(x:Float,y:Float,r:Float)=c.drawCircle(x*w,y*h,r*min(w,h),p)
    when(id){
        1,2->{val a=if(id==1)1/3f else .381966f
            for(i in listOf(a,1-a)){line(i,0f,i,1f);line(0f,i,1f,i)}}
        3->{
            val (l,t,r,b)=border?:floatArrayOf(.14f,.13f,.86f,.87f)
            c.drawRect(l*w,t*h,r*w,b*h,p)
            for(x in listOf(l,r))for(y in listOf(t,b))
                line(x,y,if(x==l)0f else 1f,if(y==t)0f else 1f)
        }
        4->{
            val path=Path()
            for(i in 0..240){
                val a=4*PI*i/240
                val r=min(w*.64,h*.52)*1.61803399.pow(-2*a/PI)
                val x=(w*.34+r*cos(a)).toFloat();val y=(h*.36+r*sin(a)).toFloat()
                if(i==0)path.moveTo(x,y) else path.lineTo(x,y)
            }
            c.drawPath(path,p)
        }
        5->{line(.5f,0f,.5f,1f);for(i in 1..7)line(.46f,i/8f,.54f,i/8f)}
        6->{for(i in listOf(0f,1f)){line(i,1f,.5f,.36f);line(i,.05f,.5f,.36f)};ring(.5f,.36f,.045f)}
        7->{line(0f,1f,1f,0f);line(0f,.6f,.6f,0f);line(.4f,1f,1f,.4f)}
        8->{line(.5f,.17f,.13f,.8f);line(.13f,.8f,.87f,.8f);line(.87f,.8f,.5f,.17f)}
        9->{ring(.25f,.68f,.14f);line(.5f,0f,.5f,1f)}
        10->{line(0f,.7f,1f,.7f);line(.5f,.66f,.5f,.74f)}
        11->{c.drawOval(.26f*w,.13f*h,.74f*w,.61f*h,p);line(.15f,.35f,.85f,.35f)
            c.drawPath(Path().apply{moveTo(.05f*w,h);quadTo(.5f*w,.32f*h,.95f*w,h)},p)}
        12->{line(0f,.5f,1f,.5f);ring(.5f,.27f,.12f);ring(.5f,.73f,.12f)}
        13->c.drawPath(Path().apply{moveTo(w*.73f,0f);cubicTo(-w*.87f,h*.45f,1.87f*w,.55f*h,w*.27f,h)},p)
    }
    c.restore()
}
class Pattern(ctx:Context,val index:Int,val flipped:Boolean,val selected:Boolean):View(ctx){
    override fun onDraw(c:Canvas){
        val d=resources.displayMetrics.density
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=if(selected)MINT else 0xff34383b.toInt()}
        c.drawRoundRect(0f,0f,width.toFloat(),height.toFloat(),8*d,8*d,p)
        c.translate(6*d,6*d)
        if(index==0){p.strokeWidth=d*1.5f;p.color=WHITE;c.drawLine(0f,height-12*d,width-12*d,0f,p)}
        else drawGuide(c,width-12*d,height-12*d,index,flipped,if(selected)INK else WHITE,d*1.15f)
    }
}

// A low latency colour approximation on the preview surface. The JPEG uses Develop.
fun monitor(stock:Int,mix:Int,mode:String=""):Paint?{
    val grade=Grade().forMode(mode)
    if(grade!=Grade()){
        val matrix=ColorMatrix().apply{setSaturation(1+grade[9]*.009f+grade[8]*.006f)}
        val k=1+grade[1]*.006f
        val light=128*(1-k)+grade[0]*.72f+grade[3]*.22f+grade[2]*.11f
        val m=ColorMatrix().array
        for(i in 0..2){
            m[i*6]=k
            m[5*i+4]=light+(1-i)*grade[6]*.86f
        }
        matrix.postConcat(ColorMatrix(m))
        val film=monitor(stock,mix)?.colorFilter as? ColorMatrixColorFilter
        if(film!=null)matrix.postConcat(ColorMatrix().apply{film.getColorMatrix(this)})
        return Paint().apply{colorFilter=ColorMatrixColorFilter(matrix)}
    }
    if(stock==0||mix==0)return null
    val t=mix*.01f
    val (contrast,saturation)=when(stock){1->1.12f to .78f;2->.94f to 1.08f;3->1.17f to 1.2f;5->1.1f to .92f;6->.94f to .88f;else->1.24f to 0f}
    val k=1+(contrast-1)*t
    val offset=when(stock){1->floatArrayOf(5f,4f,1f);2->floatArrayOf(12f,4f,-4f);3->floatArrayOf(-5f,1f,10f);5->floatArrayOf(-6f,3f,8f);6->floatArrayOf(12f,7f,0f);else->FloatArray(3)}
    val matrix=ColorMatrix().apply{setSaturation(1+(saturation-1)*t)}
    val m=ColorMatrix().array
    for(i in 0..2){m[i*6]=k;m[5*i+4]=128*(1-k)+t*offset[i]}
    matrix.postConcat(ColorMatrix(m))
    return Paint().apply{colorFilter=ColorMatrixColorFilter(matrix)}
}

fun Main.collection(camera:TextureView,film:Boolean,refresh:()->Unit){
    val sheet=android.app.Dialog(this)
    sheet.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val box=row(true)
    box.setPadding(dp(16),dp(12),dp(16),dp(22))
    box.background=studioPanel(24)
    box.slot(handle(),14)
    val thumb=if(film)runCatching{camera.getBitmap(90,120)}.getOrNull() else null
    val pixels=IntArray(90*120)
    thumb?.getPixels(pixels,0,90,0,0,90,120)
    thumb?.recycle()
    if(film&&(thumb==null||pixels.all{it ushr 24==0})){
        val sample=Bitmap.createBitmap(90,120,Bitmap.Config.ARGB_8888)
        Dawn(this).apply{layout(0,0,90,120);draw(Canvas(sample))}
        sample.getPixels(pixels,0,90,0,0,90,120);sample.recycle()
    }
    val proofs=if(film)stocks.indices.map{i->
        Bitmap.createBitmap(Develop(Grade(stock=i,mix=100)).render(pixels,90,120,0,0,120),90,120,Bitmap.Config.ARGB_8888)
    }else emptyList()
    val desc=label("",14,sand,true)
    val cards=row()
    val rail=HorizontalScrollView(this).apply{addView(cards);isHorizontalScrollBarEnabled=false}
    val slider=SeekBar(this)
    var strength=false
    val count=if(film)stocks.size else guides.size
    val title=label("",20,WHITE,true).apply{typeface=Typeface.DEFAULT_BOLD}
    fun rebuild(){
        val selected=if(film)cameraStock else finder.layoutId
        title.text=if(film)stocks[selected]+"   ·   "+(selected+1)+" / "+stocks.size else "Composition"
        desc.text=if(film)inspirations[selected] else guides[selected].second
        slider.isEnabled=cameraStock!=0
        (slider.parent as? View)?.visibility=if(strength&&cameraStock!=0)View.VISIBLE else View.GONE
        if(film&&cameraStock!=0&&!strength)desc.text=inspirations[selected]+"\nTap again for strength."
        cards.removeAllViews()
        repeat(count){i->
            val active=selected==i
            val card=row(true)
            val name=if(film)stocks[i] else guides[i].first
            card.contentDescription=name
            card.isSelected=active
            val icon=if(film)ImageView(this).apply{
                setImageBitmap(proofs[i])
                scaleType=ImageView.ScaleType.CENTER_CROP
                background=pill(INK).apply{cornerRadius=dp(9).toFloat()};clipToOutline=true
            }else Pattern(this,i,finder.reverse,active)
            if(film){
                card.background=pill(if(active)CHOSEN else INK).apply{
                    cornerRadius=dp(14).toFloat()
                    setStroke(dp(1),if(active)MINT else 0x24ffffff)
                }
                pressMotion(card)
            }
            card.setPadding(dp(5),dp(5),dp(5),0)
            card.slot(icon,if(film)105 else 70)
            card.slot(label(name,13,if(active)MINT else sand),37)
            card.setOnClickListener{
                if(film){strength=active&&!strength;cameraStock=i;camera.setLayerPaint(monitor(i,cameraMix))}
                else finder.layoutId=i
                refresh();rebuild()
            }
            cards.addView(card,LinearLayout.LayoutParams(dp(if(film)94 else 138),-2).apply{marginEnd=dp(7)})
            if(active)rail.post{rail.smoothScrollTo(max(0,card.left-(rail.width-card.width)/2),0)}
        }
    }
    box.slot(row().apply{
        slot(title,44)
        if(!film)addView(button("Flip"){finder.reverse=!finder.reverse;refresh();rebuild()},dp(54),dp(48))
        addView(button("Done",true){sheet.dismiss()}.apply{background=pill(MINT);textSize=14f},dp(66),dp(48))
    },50)
    box.slot(rail,if(film)152 else 116)
    box.slot(desc,if(film)58 else 46)
    if(film)box.slot(label("In Photo, hold the viewfinder to see clean colour",13,sand,true),38)
    if(!film)box.slot(button("Adjust guide"){
        if(finder.layoutId==0)toast("Choose a guide first")
        else{sheet.dismiss();adjustGuide(camera)}
    }.apply{setTextColor(MINT)},50)
    if(film){
        val value=label("$cameraMix%",14,MINT)
        slider.progress=cameraMix;slider.contentDescription="Film strength"
        slider.progressTintList=android.content.res.ColorStateList.valueOf(MINT);slider.thumbTintList=slider.progressTintList
        slider.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
            override fun onProgressChanged(v:SeekBar,n:Int,user:Boolean){
                if(user){cameraMix=n;value.text="$n%";camera.setLayerPaint(monitor(cameraStock,n));refresh()}
            }
            override fun onStartTrackingTouch(v:SeekBar){}
            override fun onStopTrackingTouch(v:SeekBar){}
        })
        box.slot(row().apply{addView(label("Strength",14),dp(65),dp(45));slot(slider,46);addView(value,dp(50),dp(45))},48)
    }
    rebuild()
    sheet.setContentView(box)
    sheet.window?.apply{
        setGravity(Gravity.BOTTOM);setBackgroundDrawableResource(android.R.color.transparent)
        setDimAmount(.08f);setLayout(-1,-2)
    }
    sheet.setOnDismissListener{prefs.edit().putInt("cameraStock",cameraStock).putInt("cameraMix",cameraMix)
        .putInt("layoutGuide",finder.layoutId).putBoolean("reverseGuide",finder.reverse).apply()}
    sheet.show();appear(box)
}

data class GuidePose(val x:Float=0f,val y:Float=0f,val zoom:Float=1f,val degrees:Float=0f,val edges:FloatArray?=null){
    fun encode()=(listOf(x,y,zoom,degrees)+edges.orEmptyValues()).joinToString(",")
    private fun FloatArray?.orEmptyValues()=this?.toList()?:emptyList()
    companion object{
        fun load(raw:String?):GuidePose{
            if(raw==null)return GuidePose()
            val a=raw.split(",").map{it.toFloatOrNull()?.takeIf{n->n.isFinite()}?:return GuidePose()}
            if(a.size !in listOf(4,8)||a[2] !in .35f..2.4f)return GuidePose()
            return GuidePose(a[0],a[1],a[2],a[3],if(a.size==8)a.drop(4).toFloatArray() else null)
        }
    }
}

// Separate touch surface keeps guide gestures away from camera zoom, focus and Scout.
fun Main.adjustGuide(camera:TextureView){
    val view=finder
    val initial=view.pose
    val dialog=android.app.Dialog(this)
    dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val screen=row(true)
    val bar=row(true).apply{setBackgroundColor(INK);setPadding(dp(12),0,dp(12),dp(8))}
    val status=label("",14,MINT)
    fun showPose(p:GuidePose){
        view.pose=p;view.invalidate()
        status.text=guides[view.layoutId].first+"    ·    "+(100*p.zoom).roundToInt()+"%    ·    "+p.degrees.roundToInt()+"°"
    }
    val touch=View(this).apply{contentDescription="Move and resize guide"}
    val pinch=ScaleGestureDetector(this,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
        override fun onScale(d:ScaleGestureDetector):Boolean{
            val p=view.pose
            showPose(p.copy(zoom=(p.zoom*d.scaleFactor).coerceIn(.35f,2.4f)))
            return true
        }
    })
    pinch.isQuickScaleEnabled=false
    var lastX=0f;var lastY=0f;var multi=false
    touch.setOnTouchListener{_,e->
        pinch.onTouchEvent(e)
        if(e.actionMasked==MotionEvent.ACTION_DOWN)multi=false
        if(e.pointerCount>1)multi=true
        if(!multi&&e.actionMasked==MotionEvent.ACTION_MOVE){
            val size=view.proposal?.scale?:1f
            val p=view.pose
            showPose(p.copy(x=(p.x+(e.x-lastX)/max(1f,view.width*size)).coerceIn(-.48f,.48f),
                y=(p.y+(e.y-lastY)/max(1f,view.height*size)).coerceIn(-.48f,.48f)))
        }
        lastX=e.x;lastY=e.y;true
    }
    screen.slot(touch,0,1f)
    bar.background=surface(SURFACE,20)
    bar.slot(status,32)
    bar.slot(label("Drag to move   ·   Pinch to resize",14,sand),25)
    bar.slot(row().apply{
        slot(button("−"){showPose(view.pose.copy(zoom=max(.35f,view.pose.zoom-.1f)))}.apply{contentDescription="Shrink guide"},48)
        slot(button("+"){showPose(view.pose.copy(zoom=min(2.4f,view.pose.zoom+.1f)))}.apply{contentDescription="Enlarge guide"},48)
        slot(button("Rotate"){showPose(view.pose.copy(degrees=(view.pose.degrees+90f)%360f))},48)
        if(view.layoutId==3)slot(button("Fit once"){
            val img=camera.getBitmap(W,H)
            if(img==null){toast("Camera is still opening");return@button}
            val data=IntArray(W*H)
            img.getPixels(data,0,W,0,0,W,H);img.recycle()
            val crop=view.proposal
            val opening=Opening()
            if(opening.fit(data,W,H,crop?.left?:0,crop?.top?:0,crop?.scale?:1f))
                showPose(GuidePose(edges=opening.bounds.copyOf()))
            else toast("No clear opening found. Drag or pinch to position.")
        }.apply{textSize=14f},48)
    },50)
    bar.slot(row().apply{
        slot(button("Cancel"){dialog.cancel()},50)
        slot(button("Reset"){showPose(GuidePose())},50)
        slot(button("Lock",true){view.savePose();dialog.dismiss()}.apply{background=pill(MINT)},50)
    },54)
    screen.slot(bar,169)
    showPose(initial)
    dialog.setOnCancelListener{showPose(initial)}
    dialog.setContentView(screen)
    dialog.window?.apply{setBackgroundDrawableResource(android.R.color.transparent);setDimAmount(0f);setLayout(-1,-1)}
    dialog.show()
}
