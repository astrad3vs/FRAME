package studio.frame
import android.content.res.AssetManager
import android.graphics.Bitmap
import org.tensorflow.lite.Interpreter
import java.nio.*
import java.nio.channels.FileChannel

// Created and called only on the analysis executor. The model has built-in NMS.
class Subjects(assets:AssetManager):AutoCloseable{
    private val labels=assets.open("classes.txt").bufferedReader().use{it.readLines()}
    private val model=assets.openFd("subjects.tflite").use{ fd->
        fd.createInputStream().use{it.channel.map(FileChannel.MapMode.READ_ONLY,fd.startOffset,fd.declaredLength)}
    }
    private val net=Interpreter(model,Interpreter.Options().apply{setNumThreads(2)})
    private val input=ByteBuffer.allocateDirect(320*320*3).order(ByteOrder.nativeOrder())
    private val pixels=IntArray(320*320)
    private val boxes=Array(1){Array(25){FloatArray(4)}}
    private val ids=Array(1){FloatArray(25)}
    private val scores=Array(1){FloatArray(25)}
    private val count=FloatArray(1)
    private val outputs=hashMapOf<Int,Any>(0 to boxes,1 to ids,2 to scores,3 to count)
    fun detect(frame:Bitmap):List<Spot>{
        val scaled=Bitmap.createScaledBitmap(frame,320,320,true)
        scaled.getPixels(pixels,0,320,0,0,320,320)
        if(scaled!==frame)scaled.recycle()
        input.clear()
        for(p in pixels){input.put(red(p).toByte());input.put(green(p).toByte());input.put(blue(p).toByte())}
        input.rewind()
        net.runForMultipleInputsOutputs(arrayOf(input),outputs)
        return (0 until count[0].toInt().coerceIn(0,25)).mapNotNull{ i->
            val b=boxes[0][i]
            val area=(b[2]-b[0])*(b[3]-b[1])
            val name=labels.getOrNull(ids[0][i].toInt())?:return@mapNotNull null
            val confidence=scores[0][i]
            if(confidence<.51f||area<.008f||name=="???")return@mapNotNull null
            val x=((b[1]+b[3])*W/2).toInt()
            val y=((b[0]+b[2])*H/2).toInt()
            Spot(x.coerceIn(10,W-11),y.coerceIn(10,H-11),false,name,confidence,area)
        }
    }
    override fun close(){net.close()}
}
