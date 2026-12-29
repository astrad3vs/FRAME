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

class StripSlider(val main:Main,val controlId:Int,val onEdit:(Grade,Boolean)->Unit):View(main){
    private val d=resources.displayMetrics.density
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private var prior=main.grade
    private var changed=false
    private var startX=0f
    private var startY=0f
    private var labelGesture=false
    private var horizontal=false
    private val reset=GestureDetector(context,object:GestureDetector.SimpleOnGestureListener(){
        override fun onDown(e:MotionEvent)=true
        override fun onDoubleTap(e:MotionEvent):Boolean{
            prior=main.grade;onEdit(prior.adjusted(controlId,0),true);main.remember(prior);changed=false;invalidate();return true
        }
    })
    init{contentDescription=labels[controlId];isFocusable=true}
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        val w=width.toFloat();val g=main.grade
        p.shader=null;p.style=Paint.Style.FILL;p.textSize=14f*d;p.color=WHITE;p.textAlign=Paint.Align.LEFT
        c.drawText(labels[controlId],2*d,16*d,p);p.textAlign=Paint.Align.RIGHT;p.color=if(g[controlId]!=0)MINT else SOFT
        c.drawText(g.value(controlId),w-2*d,16*d,p)
        val y=height*.55f+6*d;val x0=15*d;val span=w-2*x0
        val floor=minimum(controlId);val size=maximum(controlId)-floor
        val home=x0+span*(-floor)/size;val x=x0+span*(g[controlId]-floor)/size
        p.color=RAISED;c.drawRoundRect(0f,y-15*d,w,y+15*d,15*d,15*d,p)
        p.color=0x33ffffff;p.strokeWidth=d
        for(tick in 0..20){
            val tx=x0+span*tick/20f
            val dy=if(tick%5==0)5*d else 2*d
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
        p.color=INK;c.drawCircle(x,y,9*d,p);p.color=WHITE;c.drawCircle(x,y,7*d,p)
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(main.busy)return false
        if(e.actionMasked==MotionEvent.ACTION_DOWN){
            startX=e.x;startY=e.y;labelGesture=e.y<22*d
            prior=main.grade;changed=false;horizontal=false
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
        onEdit(main.grade.adjusted(controlId,n),end);invalidate()
        if(end){main.remember(prior);changed=false;parent.requestDisallowInterceptTouchEvent(false)}
        return true
    }
}

class ToneCanvas(val main:Main,val wheel:Int,val onEdit:(Grade,Boolean)->Unit):View(main){
    private val d=resources.displayMetrics.density
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private var before=main.grade
    private var handle=11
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
            val theta=main.grade[hue]*Math.PI/180;val amp=r*main.grade[hue+1]/100
            val xx=x+cos(theta).toFloat()*amp;val yy=y+sin(theta).toFloat()*amp
            p.style=Paint.Style.STROKE;p.strokeWidth=2*d;p.color=INK;c.drawCircle(xx,yy,8*d,p)
            p.color=WHITE;c.drawCircle(xx,yy,6*d,p)
        }else{
            val a=10*d;val u=w-a*2;val v=h-a*2
            p.color=0xff24272b.toInt();c.drawRoundRect(0f,0f,w,h,14*d,14*d,p)
            p.color=0x26ffffff;p.strokeWidth=d
            for(i in 0..4){c.drawLine(a+u*i/4,a,a+u*i/4,h-a,p);c.drawLine(a,a+v*i/4,w-a,a+v*i/4,p)}
            p.color=0x66ffffff;c.drawLine(a,h-a,w-a,a,p)
            val curve=ToneSpline(main.grade,main.channel)
            fun py(value:Float)=a+v*(1-value)
            val path=Path().apply{
                moveTo(a,h-a)
                for(i in 0..3)cubicTo(a+u*(i+1/3f)/4,py(curve.left(i)),
                    a+u*(i+2/3f)/4,py(curve.right(i)),a+u*(i+1)/4,py(curve.y[i+1]))
            }
            p.color=curveInk[main.channel];p.strokeWidth=2*d;p.style=Paint.Style.STROKE
            c.drawPath(path,p)
            p.style=Paint.Style.FILL
            for(i in 1..3){
                p.color=curveInk[main.channel];c.drawCircle(a+u*i/4,py(curve.y[i]),6*d,p)
                p.color=INK;c.drawCircle(a+u*i/4,py(curve.y[i]),3*d,p)
            }
        }
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(main.busy)return false
        if(e.actionMasked==MotionEvent.ACTION_DOWN){
            if(wheel>=0&&hypot(e.x-width/2,e.y-height/2)>radius+10*d)return false
            before=main.grade;parent.requestDisallowInterceptTouchEvent(true)
            handle=(4*(e.x-10*d)/(width-20*d)).roundToInt().coerceIn(1,3)
        }
        val dx=e.x-width/2;val dy=e.y-height/2
        val end=e.actionMasked==MotionEvent.ACTION_UP||e.actionMasked==MotionEvent.ACTION_CANCEL
        val g=when{
            e.actionMasked==MotionEvent.ACTION_CANCEL->before
            wheel>=0->main.grade.adjusted(hue,(atan2(dy,dx)*180/PI+360).roundToInt()%360)
                .adjusted(hue+1,(100*hypot(dx,dy)/radius).roundToInt())
            else->main.grade.adjusted(main.channelStart+handle-1,((1-(e.y-10*d)/(height-20*d)-handle/4f)*255/.38f).roundToInt())
        }
        onEdit(g,end);invalidate()
        if(end){main.remember(before);parent.requestDisallowInterceptTouchEvent(false)}
        return true
    }
}

class PhotoView(ctx:Context,val original:Bitmap):ImageView(ctx){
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
