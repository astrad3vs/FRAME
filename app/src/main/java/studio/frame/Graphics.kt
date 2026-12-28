package studio.frame

import android.content.Context
import android.graphics.*
import android.view.View
import android.os.SystemClock
import kotlin.math.*

const val MINT=0xffbbf0cb.toInt()
const val WHITE=0xfff5f1e8.toInt()
const val INK=0xff101213.toInt()

// Aperture brackets are shared by the wordmark, the guide and the focus animation.
fun brackets(c:Canvas,p:Paint,x:Float,y:Float,r:Float){
    c.save()
    c.translate(x,y)
    repeat(4){
        c.drawLine(-r,-r,-r*.44f,-r,p)
        c.drawLine(-r,-r,-r,-r*.44f,p)
        c.rotate(90f)
    }
    c.restore()
}
class Badge(context:Context,val kind:String):View(context){
    val p=Paint(Paint.ANTI_ALIAS_FLAG)
    var lit=true
    override fun onDraw(c:Canvas){
        c.save()
        c.translate(width*.5f,height*.5f)
        val f=min(width,height)/48f
        c.scale(f,f)
        p.color=if(lit)MINT else WHITE
        p.style=Paint.Style.STROKE;p.strokeWidth=1.7f;p.strokeCap=Paint.Cap.ROUND
        when(kind){
            "mark"->{
                val a=1f-(scaleX.coerceIn(0f,1f))
                brackets(c,p,0f,0f,11f+6*a)
                p.style=Paint.Style.FILL
                c.drawCircle(0f,0f,4.3f,p)
            }
            "grid"->for(i in listOf(-4f,4f)){
                c.drawLine(i,-11f,i,11f,p);c.drawLine(-11f,i,11f,i,p)
            }
            "flip"->{
                repeat(2){
                    c.drawArc(-11f,-11f,11f,11f,199f,135f,false,p)
                    c.drawLine(10f,-5f,4f,-5f,p);c.drawLine(10f,-5f,10f,-11f,p)
                    c.rotate(180f)
                }
                p.style=Paint.Style.FILL;c.drawCircle(0f,0f,2.7f,p)
            }
            "shutter"->{
                p.strokeWidth=1.6f;p.color=WHITE;c.drawCircle(0f,0f,21f,p)
                p.style=Paint.Style.FILL;c.drawCircle(0f,0f,17.6f,p)
            }
            "help"->{
                c.drawCircle(0f,0f,11f,p);p.textAlign=Paint.Align.CENTER
                p.style=Paint.Style.FILL;p.textSize=16f;p.isFakeBoldText=true;c.drawText("?",0f,5.5f,p)
            }
        }
        c.restore()
    }
}

class Finder(ctx:Context):View(ctx){
    var showGrid=true
    var guiding=true
    var locked=false
    var point:Spot?=null
    var tilt:Float?=null
    private var px=-1f
    private var py=0f
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c:Canvas){
        val w=width.toFloat();val h=height.toFloat()
        val dp=resources.displayMetrics.density
        p.style=Paint.Style.STROKE;p.strokeWidth=dp*.65f
        p.color=0x66ffffff
        if(showGrid)for(i in 1..2){
            c.drawLine(w*i/3,0f,w*i/3,h,p);c.drawLine(0f,h*i/3,w,h*i/3,p)
        }
        if(guiding&&!locked){
            p.color=0x88ffffff.toInt();p.strokeWidth=dp*1.35f
            brackets(c,p,w/2,h/2,w*.081f)
        }
        tilt?.let{ t->
            if(showGrid && abs(t)<25){
                c.save();c.translate(w*.5f,h*.5f)
                p.color=if(abs(t)<3)MINT else WHITE;p.strokeWidth=1.5f*dp
                c.rotate(-t);c.drawLine(-w*.05f,0f,w*.05f,0f,p);c.restore()
            }
        }
        val q=point
        if(q==null){px=-1f;return}
        val tx=w*q.x/W;val ty=h*q.y/H
        if(px<0){px=tx;py=ty}
        px+=(tx-px)*.38f;py+=(ty-py)*.38f
        val pulse=sin(SystemClock.uptimeMillis()/240.0).toFloat()
        val rad=w*(if(locked).077f else .083f+.005f*pulse)
        p.strokeWidth=2.3f*dp;p.strokeCap=Paint.Cap.ROUND
        p.color=MINT;p.setShadowLayer(4f,0f,1f,Color.BLACK)
        brackets(c,p,px,py,rad)
        p.clearShadowLayer()
        if(!locked&&guiding&&hypot(px-w/2,py-h/2)>w*.19f){
            c.save();c.translate(w/2,h/2)
            c.rotate(Math.toDegrees(atan2(py-h/2,px-w/2).toDouble()).toFloat())
            c.drawLine(w*.115f,-5*dp,w*.115f+5*dp,0f,p)
            c.drawLine(w*.115f,5*dp,w*.115f+5*dp,0f,p)
            c.restore()
        }
        if(!locked||abs(tx-px)+abs(ty-py)>1f)postInvalidateDelayed(32)
    }
}

// A short animated lesson, rendered independently of the live subject detector.
class Lesson(ctx:Context,private val step:Int):View(ctx){
    private val start=SystemClock.uptimeMillis()
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c:Canvas){
        val t=((SystemClock.uptimeMillis()-start)%3400)/3400f
        fun ease(n:Float):Float{val x=n.coerceIn(0f,1f);return x*x*(3-2*x)}
        c.save()
        c.translate(width*.5f,height*.5f)
        val f=min(width/150f,height/90f)
        c.scale(f,f)
        p.style=Paint.Style.FILL;p.color=0xef121716.toInt()
        c.drawRoundRect(-68f,-42f,68f,42f,10f,10f,p)
        c.save();c.clipRect(-58f,-34f,58f,34f)
        val move=when(step){0->0f;1->ease((t-.08f)*2.5f);else->1f}
        val zoom=when(step){0->1f;1->1f+.5f*ease((t-.6f)*5);else->1.5f}
        c.scale(zoom,zoom)
        val x=-37f*(1-move);val y=-14f*(1-move)
        p.color=0xff30403e.toInt()
        c.drawRect(-60f,-36f,60f,36f,p)
        if(step==2){
            p.color=0xff9d745b.toInt();c.drawRect(-60f,-36f,-40f+80*ease(t*1.3f),36f,p)
        }
        p.color=0xff536962.toInt()
        c.drawCircle(x+25,y+79,68f,p)
        p.color=WHITE;c.drawRoundRect(x-1,y,x+1,y+14,1f,1f,p)
        p.color=MINT
        for(i in -1..1)c.drawCircle(x+i*4,y-4+abs(i)*4,5.5f,p)
        c.restore()
        p.style=Paint.Style.STROKE;p.color=0x55ffffff;p.strokeWidth=.6f
        for(i in listOf(-1,1)){
            c.drawLine(19f*i,-34f,19f*i,34f,p);c.drawLine(-58f,11f*i,58f,11f*i,p)
        }
        p.strokeWidth=1.6f;p.color=MINT
        brackets(c,p,x*zoom,y*zoom,zoom*(13f+sin(t*13f)))
        c.restore()
        postInvalidateDelayed(33)
    }
}
