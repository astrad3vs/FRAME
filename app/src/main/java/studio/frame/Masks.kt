package studio.frame

import android.graphics.*
import android.view.*
import android.widget.*
import kotlin.math.*

private class MaskCanvas(val host:Main,var photo:Bitmap):View(host){
    val box=RectF()
    val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    var mask:Mask?=null
    var tint=true
    var changing:(Mask,Boolean)->Unit={_,_->}
    private var cache:Coverage?=null
    private val red=Bitmap.createBitmap(160,160,Bitmap.Config.ARGB_8888)
    private val pixels=IntArray(160*160)
    private val aspect=photo.width.toFloat()/photo.height
    override fun onDraw(c:Canvas){
        val w=min(width.toFloat(),height*aspect);val h=w/aspect
        box.set((width-w)/2,(height-h)/2,(width+w)/2,(height+h)/2)
        c.drawBitmap(photo,null,box,null)
        val m=mask?:return
        if(tint){
            if(cache?.m!=m){
                val field=Coverage(m,aspect,cache)
                for(i in pixels.indices)pixels[i]=((field.at((i%160+.5f)/160,(i/160+.5f)/160)*133).toInt() shl 24) or 0xff1737
                red.setPixels(pixels,0,160,0,0,160,160);cache=field
            }
            c.drawBitmap(red,null,box,paint)
        }
        if(m.kind==2)return
        c.save();c.clipRect(box);c.translate(box.left+w*m.cx,box.top+h*m.cy);c.rotate(m.angle.toFloat())
        val d=resources.displayMetrics.density
        paint.style=Paint.Style.STROKE
        for(i in 0..1){
            paint.strokeWidth=if(i==0)2.2f*d else d
            paint.color=if(i==0)0x66000000 else WHITE
            val x=m.rx*w/100;val y=m.ry*h/100
            if(m.kind==0)c.drawOval(-x,-y,x,y,paint)
            else for(n in -1..1)c.drawLine(-w-h,n*y,w+h,n*y,paint)
            c.drawCircle(0f,0f,6*d,paint)
        }
        paint.style=Paint.Style.FILL;paint.color=MINT;c.drawCircle(0f,0f,4*d,paint)
        c.restore()
    }
    private var x0=0f;private var y0=0f
    private var start=Mask()
    private var distance=0f;private var angle=0f
    private var pinched=false
    override fun onTouchEvent(e:MotionEvent):Boolean{
        val m=mask?:return false
        if(box.isEmpty)return false
        val x=((e.x-box.left)/box.width()).coerceIn(0f,1f)
        val y=((e.y-box.top)/box.height()).coerceIn(0f,1f)
        if(e.actionMasked==0){
            if(!box.contains(e.x,e.y))return false
            start=m;x0=x;y0=y;pinched=false
        }
        val end=e.actionMasked==1||e.actionMasked==3
        if(m.kind==2){
            if(e.actionMasked==0||e.actionMasked==2){
                val r=m.rx*.01f
                val prev=if(e.actionMasked==0)null else m.strokes.lastOrNull()
                val u=prev?.x?:x;val v=prev?.y?:y
                val n=ceil(hypot(x-u,(y-v)*box.height()/box.width())/(.28f*r)).toInt().coerceIn(1,256)
                mask=m.copy(strokes=(m.strokes+List(n){Dab(u+(x-u)*(it+1)/n,v+(y-v)*(it+1)/n,r)}).take(3000))
                if(m.strokes.size<3000&&mask!!.strokes.size==3000)host.toast("Brush full. Add another layer.")
            }
        }else if(e.pointerCount>=2){
            val dx=e.getX(1)-e.x;val dy=e.getY(1)-e.y
            val dist=hypot(dx,dy).coerceAtLeast(1f);val rot=atan2(dy,dx)
            if(!pinched){pinched=true;start=m;distance=dist;angle=rot}
            mask=start.copy(rx=(start.rx*dist/distance).roundToInt().coerceIn(2,100),
                ry=(start.ry*dist/distance).roundToInt().coerceIn(2,100),
                angle=((start.angle+((rot-angle)*180/PI).roundToInt()+540)%360)-180)
        }else if(!pinched){
            mask=start.copy(cx=(start.cx+x-x0).coerceIn(0f,1f),cy=(start.cy+y-y0).coerceIn(0f,1f))
        }
        changing(mask!!,end);invalidate();return true
    }
}

fun Main.maskStudio(){
    val before=grade
    val layers=before.masks.toMutableList()
    val names=listOf("Radial","Linear","Brush")
    var selected=layers.lastIndex
    var param="Exposure"
    val frame=reframe(preview!!,grade.framing)
    val ratio=min(1f,660f/max(frame.width,frame.height))
    val base=Bitmap.createScaledBitmap(frame,max(1,(frame.width*ratio).toInt()),max(1,(frame.height*ratio).toInt()),true)
    val root=root("masks")
    val canvas=MaskCanvas(this,base)
    val rail=row();val tools=row();val slider=row(true)
    val hint=label("",13,sand)
    fun scroll(line:LinearLayout)=HorizontalScrollView(this).apply{isHorizontalScrollBarEnabled=false;addView(line)}
    val strip=scroll(rail)
    val controls=scroll(tools)
    val tick=Runnable{
        if(!canvas.isAttachedToWindow||worker.isShutdown)return@Runnable
        val ticket=++generation
        val g=before.copy(masks=layers.toList())
        worker.execute{
            if(generation!=ticket)return@execute
            val result=runCatching{applyGrade(base,g)}.getOrNull()
            runOnUiThread{if(result!=null&&ticket==generation&&canvas.isAttachedToWindow){
                canvas.photo=result;canvas.invalidate()
            }}
        }
    }
    fun draw(){
        canvas.mask=layers.getOrNull(selected);canvas.invalidate()
        canvas.removeCallbacks(tick);canvas.postDelayed(tick,60)
    }
    val overlayKey=button("Overlay"){}
    fun overlay(on:Boolean){
        canvas.tint=on;canvas.invalidate()
        overlayKey.setTextColor(if(on)MINT else sand)
        overlayKey.text=if(on)"Overlay ✓" else "Overlay"
    }
    fun parameters(){
        tools.removeAllViews();slider.removeAllViews()
        val m=layers.getOrNull(selected)?:return
        fun control(title:String,value:Int,lo:Int,hi:Int,set:Mask.(Int)->Mask){
            tools.addView(button(title,title==param){param=title;parameters()}.apply{textSize=14f},dp(98),dp(48))
            if(title==param)slider.slot(dial(title,value,lo,hi,{n->
                when(title){
                    "Exposure"->java.lang.String.format(java.util.Locale.US,"%+.2f EV",n/100f)
                    "Angle"->"$n°"
                    else->"$n%"
                }
            }){
                layers[selected]=layers[selected].set(it)
                overlay(title !in listOf("Exposure","Warmth","Colour"));draw()
            },74)
        }
        control("Exposure",m.exposure,-200,200){copy(exposure=it)}
        control("Warmth",m.warmth,-100,100){copy(warmth=it)}
        control("Colour",m.saturation,-100,100){copy(saturation=it)}
        if(m.kind!=1)control("Feather",m.feather,1,100){copy(feather=it)}
        if(m.kind==2)control("Brush size",m.rx,2,35){copy(rx=it)}
        else{
            if(m.kind==0)control("Width",m.rx,2,100){copy(rx=it)}
            control("Height",m.ry,2,100){copy(ry=it)}
            control("Angle",m.angle,-180,180){copy(angle=it)}
        }
    }
    fun refresh(){
        rail.removeAllViews()
        layers.forEachIndexed{i,m->
            rail.addView(button("${i+1}  "+names[m.kind],selected==i){
                selected=i;param="Exposure";overlay(true);controls.scrollTo(0,0);refresh()
            }.apply{textSize=14f},dp(96),dp(48))
        }
        hint.text=when(layers.getOrNull(selected)?.kind){
            null->"Add a mask to adjust one part of this photo"
            2->"Paint on the photo  ·  Size affects new strokes"
            else->"Drag to move  ·  Pinch and twist to shape"
        }
        parameters();draw()
    }
    root.slot(row().apply{
        slot(button("Cancel"){review()},48)
        slot(label("Masks",18),48)
        slot(button("Apply",true){
            grade=before.copy(masks=layers.filter{it.kind!=2||it.strokes.isNotEmpty()})
            remember(before);editMode=2;review()
        },48)
    },56)
    root.slot(canvas,0,1f);root.slot(hint,34)
    root.slot(row().apply{
        addView(button("+ Mask"){sheet("New mask"){dlg->
            names.forEachIndexed{i,name->
                slot(entry(name){
                    dlg.dismiss()
                    layers+=Mask(kind=i,rx=if(i==2)8 else 32)
                    selected=layers.lastIndex;param="Exposure";overlay(true);refresh()
                    controls.scrollTo(0,0);strip.post{strip.fullScroll(View.FOCUS_RIGHT)}
                },54)
            }
        }}.apply{setTextColor(MINT)},dp(90),dp(48))
        slot(strip,50)
    },54)
    root.slot(controls,52);root.slot(slider,76)
    root.slot(row().apply{
        overlayKey.setOnClickListener{overlay(!canvas.tint)};slot(overlayKey,48)
        slot(button("Invert"){layers.getOrNull(selected)?.let{layers[selected]=it.copy(inverse=!it.inverse);overlay(true);draw()}},48)
        slot(button("Delete"){if(selected>=0){layers.removeAt(selected);selected=layers.lastIndex;param="Exposure";refresh()}},48)
    },52)
    canvas.changing={m,end->layers[selected]=m;if(end){parameters();draw()}else if(!canvas.tint)draw()}
    overlay(true);refresh()
}
