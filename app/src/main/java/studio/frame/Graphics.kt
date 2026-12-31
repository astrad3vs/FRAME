package studio.frame

import android.content.Context
import android.graphics.*
import android.view.View
import android.os.SystemClock
import kotlin.math.*

const val MINT=0xffffcc74.toInt()
const val WHITE=0xfffaf9f6.toInt()
const val INK=0xff09090a.toInt()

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
    var video=false
    var recording=false
    var lit=true
    override fun onDraw(c:Canvas){
        c.save()
        c.translate(width*.5f,height*.5f)
        val f=min(width,height)/if(kind=="shutter")56f else 48f
        c.scale(f,f)
        p.color=if(lit)MINT else WHITE
        p.style=Paint.Style.STROKE;p.strokeWidth=1.7f;p.strokeCap=Paint.Cap.ROUND
        if(kind=="gallery"||kind=="flip"){
            p.style=Paint.Style.FILL;p.color=0xff24262a.toInt();c.drawCircle(0f,0f,23f,p)
            p.style=Paint.Style.STROKE;p.color=WHITE
        }
        when(kind){
            "mark"->{
                p.color=MINT;p.strokeWidth=2.6f
                brackets(c,p,0f,0f,12f)
                c.rotate(-18f)
                repeat(6){
                    p.color=if(it<3)MINT else WHITE
                    c.drawLine(-5f,-7f,4f,-4f,p)
                    c.rotate(60f)
                }
            }
            "vision"->{
                c.drawRoundRect(-15f,-15f,7f,8f,4f,4f,p)
                p.style=Paint.Style.FILL
                c.drawRoundRect(-7f,-7f,15f,15f,4f,4f,p)
            }
            "zebra"->{
                c.drawRoundRect(-15f,-12f,15f,12f,3f,3f,p)
                c.save();c.clipRect(-15f,-12f,15f,12f)
                p.strokeWidth=3f
                for(k in -3..3)c.drawLine(k*9f-9f,12f,k*9f+9f,-12f,p)
                c.restore()
            }
            "gallery"->{
                c.drawRoundRect(-11f,-10f,11f,10f,3f,3f,p)
                c.drawCircle(-5f,-4f,2f,p)
                c.drawPath(Path().apply{moveTo(-10f,7f);lineTo(-3f,0f);lineTo(1f,4f);lineTo(6f,-2f);lineTo(11f,3f)},p)
            }
            "back"->{c.drawLine(-6f,0f,3f,-9f,p);c.drawLine(-6f,0f,3f,9f,p)}
            "history"->{
                c.drawArc(-10f,-10f,10f,10f,200f,315f,false,p)
                c.drawLine(-10f,-3f,-10f,-10f,p);c.drawLine(-10f,-3f,-4f,-3f,p)
                c.drawLine(0f,-5f,0f,0f,p);c.drawLine(0f,0f,5f,3f,p)
            }
            "undo","redo"->{
                if(kind=="redo")c.scale(-1f,1f)
                c.drawPath(Path().apply{moveTo(-10f,-4f);lineTo(2f,-4f);cubicTo(12f,-4f,12f,9f,2f,9f);lineTo(-3f,9f)},p)
                c.drawLine(-10f,-4f,-5f,-9f,p);c.drawLine(-10f,-4f,-5f,1f,p)
            }
            "hist"->{
                for((i,n) in listOf(7,14,21,12,17,9).withIndex()){
                    c.drawLine(i*4f-10f,10f,i*4f-10f,10f-n,p)
                }
            }
            "options"->{p.style=Paint.Style.FILL;for(i in -1..1)c.drawCircle(i*8f,0f,2f,p)}
            "settings"->for(i in -1..1){
                val y=i*8f;val x=if(i==0)4f else -4f
                c.drawLine(-11f,y,x-3f,y,p);c.drawLine(x+3f,y,11f,y,p);c.drawCircle(x,y,2.9f,p)
            }
            "level"->{
                c.drawLine(-13f,0f,-6f,0f,p);c.drawLine(6f,0f,13f,0f,p)
                c.drawCircle(0f,0f,5f,p);c.drawLine(0f,-10f,0f,-7f,p)
            }
            "torch"->{
                if(lit)p.style=Paint.Style.FILL
                c.drawPath(Path().apply{
                    moveTo(3f,-12f);lineTo(-8f,2f);lineTo(-1f,2f);lineTo(-3f,12f)
                    lineTo(8f,-2f);lineTo(1f,-2f);close()
                },p)
            }
            "timer"->{
                c.drawCircle(0f,2f,10f,p);c.drawLine(-3f,-12f,3f,-12f,p)
                c.drawLine(0f,2f,4f,-3f,p);c.drawLine(8f,-6f,10f,-8f,p)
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
                p.strokeWidth=1.25f
                p.shader=SweepGradient(0f,0f,intArrayOf(MINT,WHITE,0xffb98846.toInt(),WHITE,MINT),null)
                c.drawCircle(0f,0f,22f,p);p.shader=null
                repeat(32){i->
                    p.color=if(i%4==0)MINT else 0x75ffffff
                    c.drawLine(24f,0f,if(i%4==0)27f else 25f,0f,p);c.rotate(11.25f)
                }
                p.style=Paint.Style.FILL
                p.alpha=255
                if(video){
                    p.color=0xffff535a.toInt()
                    if(recording)c.drawRoundRect(-9f,-9f,9f,9f,3f,3f,p) else c.drawCircle(0f,0f,18f,p)
                }else{
                    p.shader=LinearGradient(-14f,-16f,16f,18f,intArrayOf(WHITE,0xfff9f4e9.toInt(),0xffffd791.toInt()),null,Shader.TileMode.CLAMP)
                    c.drawCircle(0f,0f,18f,p);p.shader=null
                }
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
    private val positions=ctx.getSharedPreferences("guidePositions",0)
    var pose=GuidePose()
    fun savePose(){
        positions.edit().putString("pose$layoutId",pose.encode()).apply()
    }
    var layoutId=1
        set(value){field=value;pose=GuidePose.load(positions.getString("pose$value",null));invalidate()}
    var reverse=false
    private var foundAt=0L
    var proposal:Crop?=null
        set(value){
            if(value!=null&&field==null)foundAt=SystemClock.uptimeMillis()
            field=value
        }
    var expansion=0f
    var expanded=false
        set(value){field=value;if(!value)expansion=0f}
    var scanStart=0L
    var guiding=true
    var locked=false
    var point:Spot?=null
    var level=true
    var tilt:Float?=null
    private var px=-1f
    private var py=0f
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c:Canvas){
        val w=width.toFloat();val h=height.toFloat()
        val dp=resources.displayMetrics.density
        p.style=Paint.Style.STROKE;p.strokeWidth=dp*.65f
        p.color=0x66ffffff
        if(scanStart!=0L){
            val phase=if(android.animation.ValueAnimator.areAnimatorsEnabled())(SystemClock.uptimeMillis()-scanStart)%2600/2600f else 0f
            val glow=SweepGradient(w/2,h/2,intArrayOf(MINT,0xffff866a.toInt(),0xffcb93ff.toInt(),0xff76caff.toInt(),0xff81efd2.toInt(),MINT),null)
            glow.setLocalMatrix(Matrix().apply{setRotate(phase*360,w/2,h/2)})
            p.shader=glow
            for(i in 10 downTo 1){
                p.strokeWidth=i*dp*2;p.alpha=if(i==1)255 else 16
                c.drawRoundRect(dp,dp,w-dp,h-dp,dp*23,dp*23,p)
            }
            p.shader=null;p.color=0x66ffffff;p.strokeWidth=dp*.65f;if(android.animation.ValueAnimator.areAnimatorsEnabled())postInvalidateOnAnimation()
        }
        val target=if(expanded&&expansion>=1f)null else proposal
        c.save()
        if(target!=null)c.translate(w*target.left/W*(1-expansion),h*target.top/H*(1-expansion))
        val size=target?.let{it.scale+(1-it.scale)*expansion}?:1f
        val gw=w*size;val gh=h*size
        c.clipRect(0f,0f,gw,gh)
        c.translate(gw*pose.x,gh*pose.y)
        c.rotate(pose.degrees,gw/2,gh/2)
        c.scale(pose.zoom,pose.zoom,gw/2,gh/2)
        drawGuide(c,gw,gh,layoutId,reverse,0x66000000,dp*1.8f/pose.zoom,pose.edges)
        drawGuide(c,gw,gh,layoutId,reverse,0xcaffffff.toInt(),dp*.83f/pose.zoom,pose.edges)
        c.restore()
        val cx=w/2;val cy=h/2
        tilt?.let{t->
            if(level&&abs(t)<25){
                c.save();c.translate(cx,cy);c.rotate(-t)
                p.color=0x99000000.toInt();p.strokeWidth=3*dp
                c.drawLine(-w*.24f,0f,w*.24f,0f,p)
                p.color=if(abs(t)<3)MINT else WHITE;p.strokeWidth=1.5f*dp
                c.drawLine(-w*.24f,0f,w*.24f,0f,p);c.restore()
            }
        }
        target?.let{crop->
            val x=crop.left*w/W*(1-expansion);val y=crop.top*h/H*(1-expansion)
            val right=x+w*size;val bottom=y+h*size
            val age=(SystemClock.uptimeMillis()-foundAt)/520f
            val t=if(android.animation.ValueAnimator.areAnimatorsEnabled())age.coerceIn(0f,1f) else 1f
            val glow=if(expanded)expansion else (1-t)*(1-t)
            val radius=min(21*dp,(right-x)*.18f)
            val window=RectF(x,y,right,bottom)
            if(!expanded)window.inset(-dp*7*glow,-dp*7*glow)
            val mask=Path().apply{
                fillType=Path.FillType.EVEN_ODD
                addRect(0f,0f,w,h,Path.Direction.CW)
                addRoundRect(window,radius,radius,Path.Direction.CW)
            }
            p.style=Paint.Style.FILL;p.color=Color.argb((142-60*glow).toInt(),3,4,10)
            c.drawPath(mask,p)
            p.style=Paint.Style.STROKE;p.color=MINT
            if(expanded||t<1f){
                for(i in 1..8){
                    p.alpha=(glow*28).toInt();p.strokeWidth=i*dp*2
                    c.drawRoundRect(window,radius,radius,p)
                }
                postInvalidateOnAnimation()
            }
            p.alpha=235;p.strokeWidth=dp*(1.2f+glow*2)
            c.drawRoundRect(window,radius,radius,p)
            if(expanded)return
            p.style=Paint.Style.FILL;p.color=INK
            c.drawCircle(right,bottom,9*dp,p)
            p.color=MINT;c.drawCircle(right,bottom,7*dp,p)
            p.style=Paint.Style.STROKE
            val mx=window.centerX();val my=window.centerY()
            p.strokeWidth=dp*1.2f;c.drawCircle(mx,my,10*dp,p)
            p.style=Paint.Style.FILL;c.drawCircle(mx,my,2.6f*dp,p)
            return
        }
        if(expanded){
            p.color=0xe6ffffff.toInt();p.style=Paint.Style.STROKE;p.strokeWidth=dp*1.6f
            c.drawRoundRect(dp,dp,w-dp,h-dp,23*dp,23*dp,p)
        }
        // The brackets are anchored to the view. Only a small marker follows the subject.
        if(guiding){
            p.strokeCap=Paint.Cap.ROUND
            p.strokeWidth=dp*1.7f;p.color=if(locked)MINT else 0xeaffffff.toInt()
            p.setShadowLayer(4f,0f,1f,Color.BLACK)
            brackets(c,p,cx,cy,w*.085f)
            p.clearShadowLayer()
        }

        val q=point
        if(q==null){px=-1f;return}
        val tx=w*q.x/W;val ty=h*q.y/H
        if(px<0){px=tx;py=ty}
        if(hypot(tx-px,ty-py)>2*dp){px+=(tx-px)*.31f;py+=(ty-py)*.31f;postInvalidateOnAnimation()}
        if(locked&&guiding)return
        p.color=MINT;p.strokeWidth=2*dp
        p.setShadowLayer(4f,0f,1f,Color.BLACK)
        c.drawCircle(px,py,9*dp,p)
        p.style=Paint.Style.FILL;c.drawCircle(px,py,3*dp,p)
        if(guiding&&hypot(px-cx,py-cy)>w*.18f){
            c.save();c.translate(cx,cy)
            c.rotate(Math.toDegrees(atan2(py-cy,px-cx).toDouble()).toFloat())
            p.style=Paint.Style.STROKE
            c.drawLine(w*.12f,-5*dp,w*.12f+5*dp,0f,p)
            c.drawLine(w*.12f,5*dp,w*.12f+5*dp,0f,p);c.restore()
        }
        p.clearShadowLayer()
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
        brackets(c,p,0f,0f,12f);c.drawCircle(x*zoom,y*zoom,5f,p)
        c.restore()
        postInvalidateDelayed(33)
    }
}

// Preview only. No camera or export pixels are changed.
class ExposureMap(ctx:Context):View(ctx){
    private val sample=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888)
    private val pixels=IntArray(W*H)
    private val paint=Paint()
    private val dst=Rect()
    fun update(feed:android.view.TextureView){
        feed.getBitmap(sample)
        sample.getPixels(pixels,0,W,0,0,W,H)
        for(i in pixels.indices){
            val y=luma(pixels[i])
            val stripe=((i%W+i/W)%5)<2
            pixels[i]=when{
                !stripe->0
                y>=248->0xcaff344a.toInt()
                y<=7->0xca468bff.toInt()
                else->0
            }
        }
        sample.setPixels(pixels,0,W,0,0,W,H);invalidate()
    }
    override fun onDraw(c:Canvas){
        dst.set(0,0,width,height)
        c.drawBitmap(sample,null,dst,paint)
    }
}
