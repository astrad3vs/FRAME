package studio.frame

import android.content.Context
import android.graphics.*
import android.view.*
import android.widget.*
import kotlin.math.*

const val SURFACE=0xff141416.toInt()
const val RAISED=0xff232326.toInt()
const val CHOSEN=0xff36312a.toInt()
fun Main.surface(color:Int=SURFACE,radius:Int=18)=pill(color).apply{
    cornerRadius=dp(radius).toFloat()
    if(color==SURFACE)colors=intArrayOf(0xff1d1d20.toInt(),0xff111113.toInt())
    setStroke(maxOf(1,dp(1)),0x22ffffff)
}
fun Main.section(title:String)=label(title.uppercase(),12,sand,true).apply{
    setPadding(dp(6),0,0,0);typeface=Typeface.create("sans-serif-medium",0)
}
fun Main.entry(title:String,action:()->Unit)=row().apply{
    contentDescription=title
    background=surface(SURFACE,25);pressMotion(this)
    setPadding(dp(16),0,dp(14),0)
    slot(label(title,15,cream,true),50)
    addView(label("›",24,sand),dp(20),dp(46))
    setOnClickListener{if(!busy)action()}
}
fun Main.handle()=FrameLayout(this).apply{
    addView(View(this@handle).apply{background=pill(0xff686861.toInt())},FrameLayout.LayoutParams(dp(34),dp(4),Gravity.CENTER))
}
class HorizonArt(ctx:Context):View(ctx){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c:Canvas){
        val w=width.toFloat();val h=height.toFloat()
        if(w*h==0f)return
        val d=resources.displayMetrics.density
        c.save()
        c.clipPath(Path().apply{addRoundRect(0f,0f,w,h,18*d,18*d,Path.Direction.CW)})
        p.shader=LinearGradient(0f,0f,0f,h,0xff201f1c.toInt(),0xff78512b.toInt(),Shader.TileMode.CLAMP)
        c.drawPaint(p);p.shader=null;p.style=Paint.Style.FILL;p.color=MINT
        c.drawCircle(.67f*w,.42f*h,min(.235f*h,.13f*w),p)
        for(i in 0..4){
            val path=Path();path.moveTo(0f,h)
            for(j in 0..150){
                val t=j/150f
                val y=.44f+i*.127f+.115f*sin(t*5.8f+i*1.9f)+.035f*sin(t*17f+i)+.012f*cos(43*t+i*5f)
                path.lineTo(t*w,h*y)
            }
            path.lineTo(w,h);path.close()
            p.style=Paint.Style.FILL;p.color=intArrayOf(0xffbd8748.toInt(),0xff906238.toInt(),0xff543d2b.toInt(),0xff31281f.toInt(),INK)[i]
            c.drawPath(path,p)
        }
        p.style=Paint.Style.STROKE;p.strokeWidth=d;p.color=0x44ffffff
        for(i in 1..2){c.drawLine(w*i/3,0f,w*i/3,h,p);c.drawLine(0f,h*i/3,w,h*i/3,p)}
        p.strokeWidth=1.6f*d;p.color=WHITE;brackets(c,p,w*.67f,h*.42f,16*d)
        c.restore()
    }
}

// Layered ridgelines are drawn at screen resolution, including on first offline launch.
class Dawn(ctx:Context):View(ctx){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c:Canvas){
        val w=width.toFloat();val h=height.toFloat()
        if(w*h==0f)return
        val p=paint
        p.shader=LinearGradient(0f,0f,0f,h,intArrayOf(0xff172539.toInt(),0xffa27373.toInt(),0xfff8ad66.toInt(),0xff482f34.toInt()),floatArrayOf(0f,.32f,.58f,1f),Shader.TileMode.CLAMP)
        c.drawPaint(p)
        p.shader=RadialGradient(w*.71f,h*.43f,w*.51f,0xffffbe76.toInt(),0x00ff9955,Shader.TileMode.CLAMP)
        c.drawPaint(p);p.shader=null
        p.color=0xffffedbc.toInt();c.drawCircle(w*.71f,h*.43f,w*.093f,p)
        val rng=java.util.Random(17)
        for(i in 0..6){
            val path=Path();path.moveTo(0f,h)
            val phase=i*2.36f
            var noise=0f
            for(j in 0..800){
                val t=j/800f
                noise=noise*.91f+(rng.nextFloat()-.5f)*.008f
                val ridge=.46f+i*.066f+sin(4*t+phase)*.107f+.042f*cos(12*t+i)+.012f*sin(39*t+i)+noise
                path.lineTo(w*t,h*ridge)
            }
            path.lineTo(w,h);path.close()
            val col=intArrayOf(0xffbb7062.toInt(),0xff91505a.toInt(),0xff633f4c.toInt(),0xff483143.toInt(),0xff282535.toInt(),0xff1b1b24.toInt(),0xff0c0c0b.toInt())[i]
            p.shader=LinearGradient(0f,h*(.33f+i*.066f),0f,h*(.67f+i*.066f),col,if(i<4)0xffd79772.toInt() else INK,Shader.TileMode.CLAMP)
            c.drawPath(path,p)
        }
        p.shader=LinearGradient(0f,.65f*h,0f,h,0x000c0c0b,0xff0c0c0b.toInt(),Shader.TileMode.CLAMP)
        c.drawPaint(p);p.shader=null
    }
}

// An active instrument is marked by position as well as colour.
fun Main.indicator(active:Boolean)=android.graphics.drawable.LayerDrawable(arrayOf(
    pill(if(active)0x2cffffff else Color.TRANSPARENT)
)).apply{setLayerInset(0,dp(1),dp(5),dp(1),dp(5))}

fun Main.pressMotion(v:View){
    if(!android.animation.ValueAnimator.areAnimatorsEnabled())return
    v.setOnTouchListener{view,event->
        if(event.actionMasked==0)view.animate().scaleX(.955f).scaleY(.955f).setDuration(70).start()
        if(event.actionMasked==1||event.actionMasked==3)view.animate().scaleX(1f).scaleY(1f).setDuration(115).start()
        false
    }
}
