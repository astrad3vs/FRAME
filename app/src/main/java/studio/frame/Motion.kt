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
