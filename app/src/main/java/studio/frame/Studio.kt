package studio.frame

import android.content.Context
import android.graphics.*
import android.view.*
import android.widget.*
import kotlin.math.*

val swatches=intArrayOf(0xfffa6a65.toInt(),0xfff59e54.toInt(),0xffffdc66.toInt(),0xff80d982.toInt(),0xff55d9cb.toInt(),0xff65a9ff.toInt(),0xffad8efa.toInt(),0xffed78b2.toInt())
private const val TRACK=0xff292b30.toInt()
private const val SOFT=0xffb7bcbb.toInt()

class Histogram(ctx:Context):View(ctx){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val bins=Array(3){IntArray(96)}
    private var high=1f
    fun update(image:Bitmap){
        for(b in bins)b.fill(0)
        val small=Bitmap.createScaledBitmap(image,130,112,true)
        val rgb=IntArray(130*112);small.getPixels(rgb,0,130,0,0,130,112)
        if(small!==image)small.recycle()
        for(c in rgb){
            bins[0][red(c)*96/256]++;bins[1][green(c)*96/256]++;bins[2][blue(c)*96/256]++
        }
        high=ln(2f+bins.maxOf{it.max()});invalidate()
    }
    override fun onDraw(c:Canvas){
        val h=height.toFloat();val w=width.toFloat()
        paint.color=0xb5131518.toInt();c.drawRoundRect(0f,0f,w,h,16f,16f,paint)
        for(j in 0..2){
            paint.color=intArrayOf(0xacff6965.toInt(),0xa07bf0aa.toInt(),0x996daaff.toInt())[j]
            val path=Path();path.moveTo(10f,h-7)
            for(i in 0..95)path.lineTo(10f+(w-20)*i/95f,h-7-(h-14)*ln(1f+bins[j][i])/high)
            path.lineTo(w-10,h-7);path.close();c.drawPath(path,paint)
        }
    }
}

class Category(ctx:Context,val index:Int,val selected:Boolean):View(ctx){
    override fun onDraw(c:Canvas){
        val d=resources.displayMetrics.density
        val p=Paint(Paint.ANTI_ALIAS_FLAG)
        val w=width.toFloat();val h=height.toFloat()
        p.color=if(selected)0xff373028.toInt() else Color.TRANSPARENT
        c.drawRoundRect(0f,0f,w,h,h/2,h/2,p)
        c.translate(w/2,h/2);c.scale(d,d)
        p.color=if(selected)MINT else SOFT
        p.style=Paint.Style.STROKE;p.strokeWidth=1.5f;p.strokeCap=Paint.Cap.ROUND
        when(index){
            0->{c.drawCircle(0f,0f,4f,p);repeat(8){c.drawLine(7f,0f,9f,0f,p);c.rotate(45f)}}
            1->c.drawPath(Path().apply{moveTo(0f,-9f);cubicTo(18f,14f,-18f,14f,0f,-9f);close()},p)
            2->{c.drawLine(-8f,8f,8f,8f,p);c.drawLine(-8f,-8f,-8f,8f,p);c.drawPath(Path().apply{moveTo(-8f,7f);cubicTo(4f,7f,-3f,-8f,8f,-8f)},p)}
            3->for(i in -1..1){val x=i*6f;val y=if(i==0)4f else -3f;c.drawLine(x,-8f,x,y-2,p);c.drawLine(x,y+2,x,8f,p);c.drawCircle(x,y,2f,p)}
            4->{repeat(3){c.drawCircle(0f,-5f,4.4f,p);c.rotate(120f)}}
            5->{c.drawPath(Path().apply{moveTo(-9f,7f);lineTo(0f,-8f);lineTo(9f,7f);close()},p);c.drawLine(0f,-6f,0f,6f,p)}
        }
    }
}

class StripSlider(val main:Main,val controlId:Int,val onEdit:(Grade,Boolean)->Unit,val current:()->Grade={main.grade},val commit:(Grade)->Unit={main.remember(it)}):View(main){
    private val d=resources.displayMetrics.density
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private var prior=current()
    private var changed=false
    private var startX=0f
    private var startY=0f
    private var labelGesture=false
    private var horizontal=false
    private val reset=GestureDetector(context,object:GestureDetector.SimpleOnGestureListener(){
        override fun onDown(e:MotionEvent)=true
        override fun onDoubleTap(e:MotionEvent):Boolean{
            prior=current();onEdit(prior.adjusted(controlId,0),true);commit(prior);changed=false;invalidate();return true
        }
    })
    init{contentDescription=labels[controlId];isFocusable=true}
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        val w=width.toFloat();val g=current()
        p.shader=null;p.style=Paint.Style.FILL;p.textSize=14f*d;p.color=WHITE;p.textAlign=Paint.Align.LEFT
        p.textAlign=Paint.Align.CENTER;p.typeface=Typeface.MONOSPACE;p.textSize=16*d;p.color=if(g[controlId]!=0)MINT else WHITE
        c.drawText(g.value(controlId),w/2,18*d,p)
        val y=height*.55f+6*d;val x0=15*d;val span=w-2*x0
        val floor=minimum(controlId);val size=maximum(controlId)-floor
        val home=x0+span*(-floor)/size;val x=x0+span*(g[controlId]-floor)/size
        p.color=0xff0d0e10.toInt();c.drawRoundRect(0f,y-21*d,w,y+21*d,10*d,10*d,p)
        p.color=0x66ffffff;p.strokeWidth=d
        for(tick in 0..40){
            val tx=x0+span*tick/40f
            val dy=if(tick%5==0)9*d else 4*d
            c.drawLine(tx,y-dy,tx,y+dy,p)
        }
        val colors=when(controlId){
            6->intArrayOf(0xff6ca7ff.toInt(),0xffe6e0ce.toInt(),0xffefb956.toInt())
            7->intArrayOf(0xff71cd88.toInt(),0xffdadada.toInt(),0xffdb7abc.toInt())
            8,9->intArrayOf(0xff878a90.toInt(),0xffef9975.toInt(),0xffb47bfa.toInt())
            13,15,46->swatches+swatches[0]
            else->null
        }
        p.strokeWidth=1.5f*d;p.strokeCap=Paint.Cap.ROUND
        if(colors!=null)p.shader=LinearGradient(x0,0f,w-x0,0f,colors,null,Shader.TileMode.CLAMP)
        else p.color=0xff565c60.toInt()
        c.drawLine(x0,y,w-x0,y,p);p.shader=null
        p.color=0x99ffffff.toInt();c.drawLine(home,y-4*d,home,y+4*d,p)
        p.color=MINT;if(colors==null)c.drawLine(home,y,x,y,p)
        p.color=0x44ffcb68;c.drawRoundRect(x-7*d,y-18*d,x+7*d,y+18*d,6*d,6*d,p)
        p.color=MINT;c.drawRoundRect(x-2*d,y-15*d,x+2*d,y+15*d,2*d,2*d,p)
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(main.busy)return false
        if(e.actionMasked==MotionEvent.ACTION_DOWN){
            startX=e.x;startY=e.y;labelGesture=e.y<22*d
            prior=current();changed=false;horizontal=false
        }
        if(labelGesture){reset.onTouchEvent(e);return true}
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->return true
            MotionEvent.ACTION_MOVE->if(!horizontal){
                if(abs(e.x-startX)<4*d||abs(e.x-startX)<abs(e.y-startY))return true
                horizontal=true;parent.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_CANCEL->{if(changed)onEdit(prior,true);changed=false;return true}
        }
        changed=true
        val v=((e.x-15*d)/(width-30*d)).coerceIn(0f,1f)
        val n=minimum(controlId)+(v*(maximum(controlId)-minimum(controlId))).roundToInt()
        val end=e.actionMasked==MotionEvent.ACTION_UP
        onEdit(current().adjusted(controlId,n),end);invalidate()
        if(end){commit(prior);changed=false;parent.requestDisallowInterceptTouchEvent(false)}
        return true
    }
}

class ToneCanvas(val main:Main,val wheel:Int,val onEdit:(Grade,Boolean)->Unit,val current:()->Grade={main.grade},val commit:(Grade)->Unit={main.remember(it)},val channel:Int=main.channel):View(main){
    private val d=resources.displayMetrics.density
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private var before=current()
    private var handle=-1
    private val hue=listOf(13,46,15).getOrElse(wheel){13}
    private val radius get()=minOf(height,width)*.44f
    init{contentDescription=if(wheel<0)"Tone curve" else "Hue and saturation wheel"}
    override fun onDraw(c:Canvas){
        val w=width.toFloat();val h=height.toFloat();val x=w/2;val y=h/2
        p.style=Paint.Style.FILL;p.shader=null
        if(wheel>=0){
            val r=radius
            p.shader=SweepGradient(x,y,IntArray(13){Color.HSVToColor(floatArrayOf((it%12)*30f,.94f,1f))},null)
            c.drawCircle(x,y,r,p)
            p.shader=RadialGradient(x,y,r,Color.WHITE,0x00ffffff,Shader.TileMode.CLAMP)
            c.drawCircle(x,y,r,p);p.shader=null
            val theta=current()[hue]*Math.PI/180;val amp=r*current()[hue+1]/100
            val xx=x+cos(theta).toFloat()*amp;val yy=y+sin(theta).toFloat()*amp
            p.style=Paint.Style.STROKE;p.strokeWidth=2*d;p.color=INK;c.drawCircle(xx,yy,8*d,p)
            p.color=WHITE;c.drawCircle(xx,yy,6*d,p)
        }else{
            val a=10*d;val u=w-a*2;val v=h-a*2
            p.color=0xff24272b.toInt();c.drawRoundRect(0f,0f,w,h,14*d,14*d,p)
            p.color=0x26ffffff;p.strokeWidth=d
            for(i in 0..4){c.drawLine(a+u*i/4,a,a+u*i/4,h-a,p);c.drawLine(a,a+v*i/4,w-a,a+v*i/4,p)}
            p.color=0x66ffffff;c.drawLine(a,h-a,w-a,a,p)
            val curve=ToneSpline(current(),channel)
            val nodes=curve.points
            fun py(value:Float)=a+v*(1-value)
            p.color=0x26ffffff
            for(i in bins.indices)c.drawLine(a+u*i/96f,py(0f),a+u*i/96f,py(bins[i]),p)
            val path=Path().apply{
                moveTo(a,py(nodes[0].y))
                for(i in 0 until nodes.lastIndex){
                    val start=a+u*nodes[i].x;val stop=a+u*nodes[i+1].x
                    cubicTo((2*start+stop)/3,py(curve.left(i)),(start+2*stop)/3,py(curve.right(i)),stop,py(nodes[i+1].y))
                }
            }
            p.color=curveInk[channel];p.strokeWidth=2*d;p.style=Paint.Style.STROKE
            c.drawPath(path,p)
            p.style=Paint.Style.FILL
            nodes.forEachIndexed{i,n->
                if(i==handle){p.color=0x66ffcc74;c.drawCircle(a+u*n.x,py(n.y),12*d,p)}
                p.color=if(i==handle)MINT else curveInk[channel];c.drawCircle(a+u*n.x,py(n.y),5*d,p)
            }
        }
    }
    private val bins=FloatArray(96).also{b->
        if(wheel<0)main.preview?.let{src->
            val small=Bitmap.createScaledBitmap(src,96,96,true)
            val rgb=IntArray(96*96);small.getPixels(rgb,0,96,0,0,96,96)
            if(src!==small)small.recycle()
            for(c in rgb)b[(when(channel){1->red(c);2->green(c);3->blue(c);else->luma(c)})*96/256]++
            val peak=ln(1+b.max())
            for(i in b.indices)b[i]=.88f*ln(1+b[i])/peak
        }
    }
    var readout:(String)->Unit={}
    fun removePoint(){
        val g=current();val pts=ToneSpline(g,channel).points.toMutableList()
        if(handle !in 1 until pts.lastIndex){main.toast("Select an interior point");return}
        pts.removeAt(handle);handle=-1
        onEdit(g.withCurve(channel,pts),true);commit(g);invalidate();readout("Tap to add a point")
    }
    private fun curveTouch(e:MotionEvent):Boolean{
        val w=width-20*d;val h=height-20*d
        if(w<=0||h<=0)return false
        val x=((e.x-10*d)/w).coerceIn(0f,1f);val y=(1-(e.y-10*d)/h).coerceIn(0f,1f)
        val g=current()
        val pts=ToneSpline(g,channel).points.toMutableList()
        val down=e.actionMasked==0
        if(down){
            before=g;parent.requestDisallowInterceptTouchEvent(true)
            fun dist(k:Knot)=hypot((x-k.x)*w,(y-k.y)*h)
            handle=pts.indices.minBy{dist(pts[it])}
            if(dist(pts[handle])>20*d){
                if(pts.size>=32||pts.any{abs(it.x-x)<1f/255}){
                    handle=-1;main.toast("Choose a free input position");return true
                }
                handle=pts.indexOfFirst{it.x>x}
                pts.add(handle,Knot(x,y))
                onEdit(g.withCurve(channel,pts),false)
            }
        }
        if(handle !in pts.indices)return true
        if(e.actionMasked==3){onEdit(before,true);handle=-1;invalidate();return true}
        if(e.actionMasked==2){
            val u=if(handle==0||handle==pts.lastIndex)pts[handle].x else
                x.coerceIn(pts[handle-1].x+.003f,pts[handle+1].x-.003f)
            pts[handle]=Knot(u,y);onEdit(g.withCurve(channel,pts),false)
        }
        val k=pts[handle];readout("Input  ${(255*k.x).roundToInt()}     Output  ${(255*k.y).roundToInt()}")
        if(e.actionMasked==1){
            onEdit(current(),true);commit(before);parent.requestDisallowInterceptTouchEvent(false)
        }
        invalidate();return true
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(main.busy)return false
        if(wheel<0)return curveTouch(e)
        if(e.actionMasked==MotionEvent.ACTION_DOWN){
            if(wheel>=0&&hypot(e.x-width/2,e.y-height/2)>radius+10*d)return false
            before=current();parent.requestDisallowInterceptTouchEvent(true)

        }
        val dx=e.x-width/2;val dy=e.y-height/2
        val end=e.actionMasked==MotionEvent.ACTION_UP||e.actionMasked==MotionEvent.ACTION_CANCEL
        val g=when{
            e.actionMasked==MotionEvent.ACTION_CANCEL->before
            else->current().adjusted(hue,(atan2(dy,dx)*180/PI+360).roundToInt()%360)
                .adjusted(hue+1,(100*hypot(dx,dy)/radius).roundToInt())
        }
        onEdit(g,end);invalidate()
        if(end){commit(before);parent.requestDisallowInterceptTouchEvent(false)}
        return true
    }
}

class PhotoView(ctx:Context,val original:Bitmap):ImageView(ctx){
    private val edge=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        color=0xdfffffff.toInt()
        strokeWidth=resources.displayMetrics.density*1.35f
        style=Paint.Style.STROKE
    }
    private val boundary=RectF()
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas)
        val pic=drawable?:return
        if(scaleX>1.001f)return
        boundary.set(pic.bounds)
        imageMatrix.mapRect(boundary)
        boundary.inset(edge.strokeWidth/2,edge.strokeWidth/2)
        canvas.drawRect(boundary,edge)
    }
    var pick:((Int)->Unit)?=null
    var developed:Bitmap=original
    var scrub:((Float,Float,Boolean)->Unit)?=null
    private var sx=0f;private var sy=0f;private var dragging=false;private var multi=false
    private var showing=false
    var compare:(Boolean)->Unit={}
    private val hold=Runnable{showing=true;setImageBitmap(original);compare(true)}
    private var lastX=0f;private var lastY=0f
    private val pinch=ScaleGestureDetector(ctx,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
        override fun onScale(d:ScaleGestureDetector):Boolean{
            scaleX=(scaleX*d.scaleFactor).coerceIn(1f,4f);scaleY=scaleX;move(0f,0f);return true
        }
    })
    private fun move(dx:Float,dy:Float){
        val mx=(scaleX-1)*width/2;val my=(scaleY-1)*height/2
        translationX=(translationX+dx).coerceIn(-mx,mx);translationY=(translationY+dy).coerceIn(-my,my)
    }
    fun show(b:Bitmap){developed=b;if(!showing)setImageBitmap(b)}
    override fun onTouchEvent(e:MotionEvent):Boolean{
        pick?.let{accept->
            if(e.actionMasked==1){
                val inverse=Matrix();imageMatrix.invert(inverse)
                val xy=floatArrayOf(e.x,e.y);inverse.mapPoints(xy)
                pick=null
                if(xy[0]>=0&&xy[1]>=0&&xy[0]<original.width&&xy[1]<original.height)
                    accept(original.getPixel(xy[0].toInt(),xy[1].toInt()))
            }
            return true
        }
        pinch.onTouchEvent(e)
        if(e.actionMasked==0){sx=e.rawX;sy=e.rawY;dragging=false;multi=false}
        if(e.pointerCount>1)multi=true
        val dx=e.rawX-sx;val dy=e.rawY-sy
        if(scrub!=null&&!multi&&scaleX==1f&&!showing&&e.actionMasked==2&&hypot(dx,dy)>resources.displayMetrics.density*8){
            removeCallbacks(hold);dragging=true;scrub?.invoke(dx,dy,false);return true
        }
        if(dragging&&e.actionMasked in listOf(1,3,5)){
            scrub?.invoke(dx,dy,true);dragging=false
        }
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{lastX=e.rawX;lastY=e.rawY;postDelayed(hold,260)}
            MotionEvent.ACTION_POINTER_DOWN->{removeCallbacks(hold);showing=false;show(developed);compare(false)}
            MotionEvent.ACTION_MOVE->{
                if(scaleX>1&&!pinch.isInProgress){
                    removeCallbacks(hold);move(e.rawX-lastX,e.rawY-lastY)
                }
                lastX=e.rawX;lastY=e.rawY
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{removeCallbacks(hold);showing=false;show(developed);compare(false)}
        }
        return true
    }
}

class Proof(ctx:Context,val photo:PhotoView,val focus:Boolean,val change:(Float,Float,Boolean)->Unit):View(ctx){
    val p=Paint(Paint.ANTI_ALIAS_FLAG)
    val d=resources.displayMetrics.density
    var split=.5f
    val main get()=context as Main
    val bounds:RectF get(){
        val b=photo.original
        val f=min(width.toFloat()/b.width,height.toFloat()/b.height)
        val x=(width-b.width*f)/2;val y=(height-b.height*f)/2
        return RectF(x,y,width-x,height-y)
    }
    override fun onDraw(c:Canvas){
        val box=bounds;val g=main.grade
        p.color=MINT;p.strokeWidth=d*1.5f
        if(focus){
            val x=box.left+box.width()*g.x/100;val y=box.top+box.height()*g.y/100
            p.style=Paint.Style.STROKE
            c.clipRect(box);c.drawCircle(x,y,min(box.width(),box.height())*g.radius/100,p)
            c.drawCircle(x,y,9*d,p);p.style=Paint.Style.FILL;c.drawCircle(x,y,3*d,p)
        }else{
            val x=box.left+box.width()*split
            val grip=x.coerceIn(17*d,max(17*d,width-17*d))
            c.save();c.clipRect(box.left,box.top,x,box.bottom)
            c.drawBitmap(photo.original,null,box,Paint(Paint.FILTER_BITMAP_FLAG));c.restore()
            c.drawLine(x,box.top,x,box.bottom,p);c.drawCircle(grip,box.centerY(),16*d,p)
            p.color=INK;p.textSize=18*d;p.textAlign=Paint.Align.CENTER;c.drawText("↔",grip,box.centerY()+6*d,p)
            for(i in 0..1){
                val cx=if(i==0)box.left+40*d else box.right-40*d
                p.color=0xb5111214.toInt()
                c.drawRoundRect(cx-34*d,box.top+9*d,cx+34*d,box.top+33*d,15*d,15*d,p)
                p.textSize=11*d;p.color=WHITE;c.drawText(if(i==0)"Before" else "After",cx,box.top+25*d,p)
            }
        }
    }
    private var prior=Grade()
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(main.busy)return false
        val b=bounds
        if(e.actionMasked==0)prior=main.grade
        split=((e.x-b.left)/b.width()).coerceIn(0f,1f)
        val end=e.actionMasked==1||e.actionMasked==3
        if(focus){
            change(split,((e.y-b.top)/b.height()).coerceIn(0f,1f),end)
            if(end)main.remember(prior)
        }
        invalidate();return true
    }
}

val curveInk=intArrayOf(WHITE,0xffff7169.toInt(),0xff65dba4.toInt(),0xff76afff.toInt())

fun Main.curvePanel(panel:LinearLayout,ch:Int,switch:(Int)->Unit,current:()->Grade,commit:(Grade)->Unit,edit:(Grade,Boolean)->Unit){
    val graph=ToneCanvas(this,-1,edit,current,commit,ch)
    val info=label("Tap to add a point",14,sand,true)
    graph.readout={info.text=it;info.setTextColor(MINT)}
    with(panel){
        slot(graph,164)
        slot(row().apply{
            listOf("RGB","Red","Green","Blue").forEachIndexed{i,name->
                slot(button(name){switch(i)}.apply{
                    textSize=13f;setTextColor(curveInk[i]);if(i==ch)background=surface(RAISED,18)
                },48)
            }
            slot(button("Reset"){
                val old=current();edit(old.withCurve(ch,emptyList()),true);commit(old);switch(ch)
            }.apply{textSize=13f},48)
        },48)
        slot(row().apply{
            slot(info,48)
            addView(button("Delete"){graph.removePoint()}.apply{textSize=14f;contentDescription="Delete point"},dp(76),dp(48))
        },48)
    }
}

fun nearestBand(pixel:Int):Int{
    val hsv=FloatArray(3);Color.colorToHSV(pixel,hsv)
    return listOf(0f,32f,61f,120f,180f,232f,275f,325f).withIndex().minBy{
        val diff=abs(it.value-hsv[0]);min(diff,360-diff)
    }.index
}
