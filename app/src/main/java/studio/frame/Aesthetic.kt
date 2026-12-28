package studio.frame

import android.graphics.*
import android.content.res.AssetManager
import org.tensorflow.lite.Interpreter
import java.nio.*
import java.nio.channels.FileChannel
import kotlin.math.*

class Aesthetic(assets:AssetManager):AutoCloseable{
    private val mapped=assets.openFd("aesthetic.tflite").use{fd->
        fd.createInputStream().use{it.channel.map(FileChannel.MapMode.READ_ONLY,fd.startOffset,fd.declaredLength)}
    }
    private val net=Interpreter(mapped,Interpreter.Options().apply{setNumThreads(2)})
    private val input=ByteBuffer.allocateDirect(224*224*12).order(ByteOrder.nativeOrder())
    private val scores=Array(1){FloatArray(10)}
    private val square=Bitmap.createBitmap(224,224,Bitmap.Config.ARGB_8888)
    private val canvas=Canvas(square)
    private val pixels=IntArray(224*224)
    private val paint=Paint(Paint.FILTER_BITMAP_FLAG)
    fun rate(img:Bitmap,q:Spot?=null,zoom:Float=1f):Float{
        val w=(img.width/zoom).roundToInt();val h=(img.height/zoom).roundToInt()
        val x=(((q?.x?:60)*img.width/W)-w/2).coerceIn(0,img.width-w)
        val y=(((q?.y?:80)*img.height/H)-h/2).coerceIn(0,img.height-h)
        canvas.drawColor(Color.BLACK)
        canvas.drawBitmap(img,Rect(x,y,x+w,y+h),Rect(0,0,224,224),paint)
        square.getPixels(pixels,0,224,0,0,224,224)
        return rate(pixels)
    }
    fun rate(rgb:IntArray):Float{
        input.clear()
        for(c in rgb){
            input.putFloat(red(c)/127.5f-1);input.putFloat(green(c)/127.5f-1);input.putFloat(blue(c)/127.5f-1)
        }
        input.rewind()
        net.run(input,scores)
        var mean=0f
        for(i in 0..9)mean+=(i+1)*scores[0][i]
        return mean
    }
    override fun close(){net.close();square.recycle()}
}
