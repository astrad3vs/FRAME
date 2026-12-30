package studio.frame

import android.animation.ValueAnimator
import android.graphics.*
import android.view.*
import android.widget.*
import android.view.animation.PathInterpolator

fun Main.expandCrop(view:TextureView,crop:Crop){
    if(finder.expanded)return
    zoomAnimation?.cancel()
    finder.expanded=true;finder.invalidate()
    val zoom=1f/crop.scale
    val matrix=Matrix()
    val x=crop.left.toFloat()/W;val y=crop.top.toFloat()/H
    lens?.aim(lens?.zoom?:1f,x+crop.scale/2,y+crop.scale/2)
    tip.text="TAKE THE PHOTO  ·  Tap to return"
    updateZoom()
    zoomAnimation=ValueAnimator.ofFloat(0f,1f).apply{
        duration=610;interpolator=PathInterpolator(.2f,.7f,.2f,1f)
        addUpdateListener{
            val f=it.animatedValue as Float
            // The moving window touches the same image pixels through the entire zoom.
            finder.expansion=f;finder.invalidate()
            val z=1+(zoom-1)*f
            matrix.setScale(z,z)
            matrix.postTranslate(-x*zoom*view.width*f,-y*zoom*view.height*f)
            view.setTransform(matrix)
        }
        start()
    }
}

fun FrameLayout.sweep(){
    val light=object:View(context){
        val p=Paint()
        override fun onDraw(c:Canvas){
            val w=width.toFloat()
            p.shader=LinearGradient(0f,0f,w,0f,intArrayOf(0,0x1affd997,0x84fffbee.toInt(),0x12ffffff,0),
                floatArrayOf(0f,.42f,.5f,.55f,1f),Shader.TileMode.CLAMP)
            c.drawPaint(p)
        }
    }
    post{
        if(!isAttachedToWindow)return@post
        addView(light,1,FrameLayout.LayoutParams(width/2,height*2,Gravity.CENTER))
        light.rotation=19f;light.translationX=-width.toFloat()
        light.animate().translationX(width.toFloat()).setDuration(870).setStartDelay(100)
            .withEndAction{removeView(light)}.start()
    }
}

// Thumb wheel with logarithmic travel. The ticks and labels share the same ratio mapping.
class ZoomWheel(ctx:android.content.Context):View(ctx){
    var low=1f;var high=1f;var value=1f
    var setRatio:(Float)->Unit={}
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val d=resources.displayMetrics.density
    private var start=0f;private var base=0f
    private val travel get()=kotlin.math.ln(high/low).coerceAtLeast(.001f)
    override fun onDraw(c:Canvas){
        val x=width*.5f;val y=height*2.3f
        p.color=0xe0121420.toInt();c.drawCircle(x,y,y,p)
        val at=kotlin.math.ln(value/low)/travel
        p.textAlign=Paint.Align.CENTER;p.textSize=12*d
        for(i in 0..40){
            c.save();c.rotate((i/40f-at)*136f,x,y)
            p.color=if(i%5==0)Color.WHITE else 0x80ffffff.toInt()
            p.strokeWidth=1.4f*d;c.drawLine(x,5*d,x,if(i%5==0)19*d else 11*d,p)
            if(i%5==0)c.drawText(java.lang.String.format(java.util.Locale.US,"%.1f",low*kotlin.math.exp(travel*i/40)),x,35*d,p)
            c.restore()
        }
        p.color=MINT;p.strokeWidth=3*d;c.drawLine(x,0f,x,21*d,p)
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        when(e.actionMasked){
            0->{start=e.x;base=kotlin.math.ln(value/low);parent.requestDisallowInterceptTouchEvent(true)}
            2->setRatio(low*kotlin.math.exp((base+(start-e.x)*travel/width).coerceIn(0f,travel)))
            1,3->parent.requestDisallowInterceptTouchEvent(false)
        }
        return true
    }
}
class ZoomMap(ctx:android.content.Context):View(ctx){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val d=resources.displayMetrics.density
    var reference:Bitmap?=null
    var ratio=1f
    var origin=1f
    override fun onDraw(c:Canvas){
        val b=reference?:return
        val w=width.toFloat();val h=height.toFloat()
        p.style=Paint.Style.FILL;p.color=Color.WHITE
        c.drawBitmap(b,null,RectF(0f,0f,w,h),p)
        p.style=Paint.Style.STROKE;p.strokeWidth=d;c.drawRect(0f,0f,w,h,p)
        val f=.5f*(1f-origin/ratio)
        p.color=MINT;c.drawRect(w*f,h*f,w*(1-f),h*(1-f),p)
        p.style=Paint.Style.FILL;p.color=0xb0000000.toInt();c.drawRect(0f,h-16*d,w,h,p)
        p.textSize=10*d;p.color=Color.WHITE;c.drawText("Reference   ×",6*d,h-4*d,p)
    }
}
