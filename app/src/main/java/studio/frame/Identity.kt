package studio.frame

import android.content.Context
import android.graphics.*
import android.view.*
import android.widget.*
import kotlin.math.*

const val SURFACE=0xff141416.toInt()
const val RAISED=0xff232326.toInt()
const val CHOSEN=0xff36312a.toInt()
// Translucent material with a cool rim and warm lower reflection. Keep the photo untouched.
fun Main.surface(color:Int=SURFACE,radius:Int=18)=pill(color).apply{
    cornerRadius=dp(radius).toFloat()
    setStroke(maxOf(1,dp(1)),0x23ffffff)
}

class GlassField(ctx:Context):View(ctx){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private var light:Shader?=null
    private val drift=Matrix()
    var phase=1f
        set(value){field=value;invalidate()}
    override fun onSizeChanged(w:Int,h:Int,oldW:Int,oldH:Int){
        if(w==0||h==0)return
        val blue=RadialGradient(w*.04f,h*.07f,w*.84f,0x233d4656.toInt(),0x001c295c,Shader.TileMode.CLAMP)
        val amber=RadialGradient(w*.97f,h*.97f,w*.89f,0x523b2914.toInt(),0x00271719,Shader.TileMode.CLAMP)
        val teal=RadialGradient(w*.1f,h*.85f,w*.60f,0x1915191e,0x000e3145,Shader.TileMode.CLAMP)
        light=ComposeShader(ComposeShader(blue,amber,PorterDuff.Mode.SCREEN),teal,PorterDuff.Mode.SCREEN)
    }
    override fun onDraw(c:Canvas){
        c.drawColor(0xff080809.toInt())
        drift.setTranslate(width*.26f*(phase-1f),height*.12f*(1f-phase))
        light?.setLocalMatrix(drift);p.shader=light;c.drawPaint(p)
    }
}
fun Main.glass(body:FrameLayout){
    val light=GlassField(this)
    body.addView(light,0,FrameLayout.LayoutParams(-1,-1))
    if(android.animation.ValueAnimator.areAnimatorsEnabled()){
        light.phase=0f
        val sweep=android.animation.ValueAnimator.ofFloat(0f,1f).apply{
            duration=820
            interpolator=android.view.animation.DecelerateInterpolator()
            addUpdateListener{light.phase=it.animatedFraction}
        }
        light.addOnAttachStateChangeListener(object:View.OnAttachStateChangeListener{
            override fun onViewAttachedToWindow(v:View){sweep.start()}
            override fun onViewDetachedFromWindow(v:View){sweep.cancel()}
        })
    }
}
fun Main.section(title:String)=label(title.uppercase(),12,sand,true).apply{
    setPadding(dp(6),0,0,0);typeface=Typeface.create("sans-serif-medium",0)
}
fun Main.entry(title:String,action:()->Unit)=row().apply{
    contentDescription=title
    background=surface(SURFACE,17);pressMotion(this)
    setPadding(dp(16),0,dp(14),0)
    slot(label(title,15,cream,true),50)
    addView(label("›",24,MINT),dp(20),dp(46))
    setOnClickListener{if(!busy)action()}
}
fun Main.handle()=FrameLayout(this).apply{
    addView(View(this@handle).apply{background=pill(0xffaaa394.toInt())},FrameLayout.LayoutParams(dp(34),dp(4),Gravity.CENTER))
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
        if(event.actionMasked==0)view.animate().scaleX(.92f).scaleY(.94f).setInterpolator(android.view.animation.DecelerateInterpolator()).setDuration(85).start()
        if(event.actionMasked==1||event.actionMasked==3)view.animate().scaleX(1f).scaleY(1f).setInterpolator(android.view.animation.OvershootInterpolator(1.6f)).setDuration(310).start()
        false
    }
}

// Vector studies drawn in a shared 100 × 64 coordinate system.
class ModeArt(ctx:Context,val artIndex:Int):View(ctx){
    val tint=intArrayOf(0xfff4cb81.toInt(),0xffff845f.toInt(),0xfff7afa5.toInt(),0xff8bd6bb.toInt(),0xffc0b1f6.toInt(),0xffc3dd78.toInt(),0xff86aaff.toInt(),0xffff7779.toInt(),0xff83ddec.toInt())[artIndex]
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c:Canvas){
        c.save()
        c.scale(width/100f,height/64f)
        val p=pen
        p.style=Paint.Style.STROKE;p.strokeWidth=1.1f;p.strokeCap=Paint.Cap.ROUND
        p.color=tint
        when(artIndex){
            0->repeat(4){i->val x=20f+i*20;val y=if(i%2==0)17f else 43f
                c.drawLine(x,6f,x,57f,p);c.drawCircle(x,y,6f,p)}
            1->repeat(9){i->p.alpha=255-i*20;c.drawPath(Path().apply{moveTo(-4f,58f-i*3);cubicTo(65f,65f-i*3,-8f,7f+i*2,108f,5f+i)},p)}
            2->{repeat(5){i->c.drawOval(26f-i*4,3f-i,70f+i*4,61f+i*2,p);p.alpha=145-i*27}
                p.alpha=255;c.drawOval(40f,15f,56f,36f,p);c.drawArc(29f,40f,67f,73f,199f,141f,false,p)}
            3->{c.drawCircle(72f,17f,11f,p);repeat(6){i->c.drawPath(Path().apply{
                moveTo(0f,51f+i*3);lineTo(34f,11f+i*5);lineTo(60f,40f+i*3);lineTo(82f,29f+i*5);lineTo(102f,50f+i*4)},p)}}
            4->{repeat(12){i->c.drawLine(50f,25f,i*10f-5,66f,p)}
                repeat(6){i->val x=i*17f;c.drawRect(x,abs(46f-x)*.36f,x+12f,24f,p)}}
            5->{c.translate(50f,32f);repeat(15){c.drawOval(-8f,-30f,8f,0f,p);c.rotate(24f)}}
            6->{c.drawArc(14f,4f,66f,56f,25f,245f,false,p);c.drawArc(33f,-7f,79f,43f,83f,148f,false,p)
                repeat(12){i->val x=52f+i*19%46;val y=6f+i*23%49;c.drawLine(x-2,y,x+2,y,p);c.drawLine(x,y-2,x,y+2,p)}}
            7->{repeat(22){i->val h=5f+20f*abs(sin(i*.8f)*sin(i*.19f));c.drawLine(8f+i*4,32f-h,8f+i*4,32f+h,p)}}
            8->{repeat(3){i->c.drawRoundRect(3f+i*5,7f+i*4,97f-i*5,57f-i*4,3f,3f,p)}
                c.drawPath(Path().apply{moveTo(45f,23f);lineTo(60f,32f);lineTo(45f,41f);close()},p)}
        }
        c.restore()
    }
}
fun Main.modeCards(active:String,select:(String)->Unit){
    sheet("Capture modes"){dlg->
        val names=listOf("Master","Light trails","Portrait","Landscape","Street","Macro","Night","Video","Cinema")
        val notes=listOf("Manual · JPEG 100","Long exposure","Soft skin tones","Sky & detail","Muted colour","Close detail","Lift shadows","Motion · H.264","24 fps target")
        for(i in 0..2)slot(row().apply{
            for(k in i*3..i*3+2){
                val name=names[k]
                val art=ModeArt(this@modeCards,k)
                val selected=name==active
                val tile=row(true).apply{
                    background=android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                        intArrayOf((art.tint and 0xffffff) or 0x4a000000,0xff16161f.toInt())).apply{
                        cornerRadius=dp(18).toFloat();setStroke(dp(if(selected)2 else 1),if(selected)MINT else 0x34ffffff)
                    }
                    addView(art,dp(72),dp(46))
                    slot(label(name,15,if(selected)MINT else WHITE).apply{typeface=Typeface.DEFAULT_BOLD},26)
                    slot(label(notes[k],12,art.tint).apply{maxLines=2},32)
                    contentDescription=name
                    isSelected=selected
                    setOnClickListener{dlg.dismiss();select(name)}
                    pressMotion(this)
                    if(android.animation.ValueAnimator.areAnimatorsEnabled()){
                        alpha=0f;translationY=dp(14).toFloat()
                        animate().alpha(1f).translationY(0f).setStartDelay(k*26L).setDuration(240).start()
                    }
                }
                addView(tile,LinearLayout.LayoutParams(0,dp(118),1f).apply{setMargins(dp(3),0,dp(3),0)})
            }
        },125)
        slot(label("Still looks stay editable. Master saves a full-quality JPEG. Cinema uses the closest available frame rate.",13,sand,true),68)
    }
}

// Separate the instrument surface from the canvas without outlining every button.
fun Main.studioPanel(radius:Int=18)=android.graphics.drawable.GradientDrawable(
    android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
    intArrayOf(0xff29292b.toInt(),0xff18181a.toInt(),0xff101011.toInt())
).apply{
    val r=dp(radius).toFloat()
    cornerRadii=floatArrayOf(r,r,r,r,0f,0f,0f,0f)
}
fun Main.activeTab()=android.graphics.drawable.InsetDrawable(
    pill(MINT).apply{cornerRadius=dp(28).toFloat()},dp(2),dp(6),dp(2),dp(6))
