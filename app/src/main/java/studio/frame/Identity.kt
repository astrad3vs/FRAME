package studio.frame

import android.content.Context
import android.graphics.*
import android.view.*
import android.widget.*
import kotlin.math.*

const val SURFACE=0xff191918.toInt()
const val RAISED=0xff252522.toInt()
const val CHOSEN=0xff403422.toInt()
fun Main.surface(color:Int=SURFACE,radius:Int=18)=pill(color).apply{
    cornerRadius=dp(radius).toFloat()
    setStroke(1,0x1cffffff)
}
fun Main.section(title:String)=label(title.uppercase(),12,sand,true).apply{
    setPadding(dp(6),0,0,0);typeface=Typeface.create("sans-serif-medium",0)
}
fun Main.entry(title:String,action:()->Unit)=row().apply{
    contentDescription=title
    background=surface(SURFACE,12)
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
