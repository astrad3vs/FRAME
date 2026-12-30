package studio.frame

import kotlin.math.*

/** Crop offsets in a 120 by 160 working frame. Each proposal retains 70% per axis. */
data class Crop(val left:Int,val top:Int,val rating:Float,val scale:Float=.7f)
object Scout {
    fun rate(p:IntArray,left:Int,top:Int):Float {
        val a=FloatArray(24)
        fun region(index:Int,x0:Int,y0:Int,w:Int,h:Int){
            var sum=0;var square=0;var sat=0;var grad=0;var cast=0;var white=0
            for(y in y0 until y0+h step 2)for(x in x0 until x0+w step 2){
                val i=(top+y)*W+left+x;val c=p[i];val l=luma(c)
                val r=red(c);val g=green(c);val b=blue(c)
                sum+=l;square+=l*l;sat+=maxOf(r,g,b)-minOf(r,g,b)
                grad+=abs(l-luma(p[i+1]))+abs(l-luma(p[i+W]))
                cast+=r-b;if(l>239)white++
            }
            val n=w*h*.25f
            a[index]=sum/n
            a[index+1]=sqrt(max(0.0,square/n.toDouble()-(sum/n.toDouble()).pow(2))).toFloat()
            a[index+2]=sat/n;a[index+3]=grad/n;a[index+4]=cast/n;a[index+5]=white/n
        }
        region(0,0,0,84,112);region(6,22,28,40,56);region(12,0,0,84,28);region(18,0,84,84,28)
        val hidden=cropB.copyOf()
        for(i in a.indices){
            val z=((a[i]-cropMean[i])/cropStd[i]).coerceIn(-4f,4f)
            for(j in hidden.indices)hidden[j]+=z*cropW[16*i+j]
        }
        var score=0f
        for(j in hidden.indices)score+=tanh(hidden[j])*cropV[j]
        return score
    }

    fun choose(p:IntArray,subject:Spot?=null,judge:((Crop)->Float?)?=null):Crop?{
        val options=mutableListOf<Crop>()
        for(top in 0..48 step 12)for(left in 0..36 step 9){
            if(glare(p,left+42,top+56))continue
            // Avoid cutting through a confident subject. Reject impossible crops.
            if(subject!=null){
                val margin=(sqrt(subject.area)*.36f).coerceIn(.045f,.24f)
                if(abs(subject.x-left-42)>42-W*margin || abs(subject.y-top-56)>56-H*margin)continue
            }
            val score=rate(p,left,top)
            options+=Crop(left,top,score)
        }
        if(options.isEmpty())return null
        val centre=options.find{it.left==18&&it.top==24}
        val short=options.sortedByDescending{it.rating}.take(3).toMutableList()
        if(centre!=null&&centre !in short)short[short.lastIndex]=centre
        if(judge!=null){
            val scores=short.mapNotNull{judge(it)}
            if(scores.size==short.size)return short[scores.indices.maxBy{scores[it]+if(short[it]==centre).03f else 0f}]
        }
        return if(centre!=null&&short.first().rating-centre.rating<.035f)centre else short.first()
    }
}


// Reserve one spot for the current ratio, which also resets to 1x.
fun zoomStops(low:Float,high:Float):List<Float>{
    val stops=mutableListOf<Float>()
    if(low<1f)stops+=low
    val middle=when {
        high>8f -> listOf(2f,4f,8f)
        high>4f -> listOf(2f,4f)
        high>2f -> listOf(1.5f,2f)
        else -> listOf(1.5f)
    }
    stops+=middle.filter{it*1.08f<high}
    if(high>1f)stops+=high
    return stops
}


// Relative warmth control for cameras accepting manual Bayer gains.
// Device calibration and the last automatic colour matrix affect the result.
fun temperatureGains(kelvin:Int):Pair<Float,Float>{
    val ratio=kelvin.coerceIn(2500,9000)/5200f
    return (2f*sqrt(ratio)).coerceIn(1f,4f) to (1.7f/ratio).coerceIn(1f,4f)
}

fun sceneChanged(before:IntArray,after:IntArray):Boolean{
    if(before.size!=after.size||before.isEmpty())return true
    var changed=0
    for(i in before.indices){
        val a=before[i];val b=after[i]
        val difference=abs((a and 255)-(b and 255))+abs((a shr 8 and 255)-(b shr 8 and 255))+abs((a shr 16 and 255)-(b shr 16 and 255))
        if(difference>120)changed++
    }
    return changed*3>before.size
}

// Keep a small margin around the intended still. Higher magnification gives
// the motion filter more space. Pans decay quickly to the new centre.
class SteadyWindow {
    var x=0f
        private set
    var y=0f
        private set
    var scale=1f
        private set
    private var last=0L
    fun reset(z:Float){
        scale=1f-((z-1.5f)*.023f).coerceIn(0f,.14f)
        x=0f;y=0f;last=0
    }
    fun sample(time:Long,rx:Float,ry:Float,zoom:Float,focal:Float){
        val dt=(time-last)*1e-9f;last=time
        if(dt<=0f||dt>.12f||scale==1f){x=0f;y=0f;return}
        val margin=(1-scale)*.5f
        val pan=hypot(rx,ry)>.20f
        val decay=exp(-dt/(if(pan).038f else .095f+margin*1.9f))
        val step=if(pan)0f else dt*zoom*scale*focal/36f*.86f
        x=(x*decay+ry*step*1.333333f).coerceIn(-margin,margin)
        y=(y*decay+rx*step).coerceIn(-margin,margin)
    }
}

fun Grade.forMode(name:String):Grade{
    val adjustments=when(name){
        "Portrait"->listOf(0 to 5,1 to -9,2 to -24,3 to 17,6 to 11,7 to 4,19 to -18,20 to 23,27 to 9)
        "Landscape"->listOf(1 to 14,2 to -36,3 to 21,6 to -5,8 to 28,18 to 14,19 to 23,38 to 12)
        "Street"->listOf(1 to 26,2 to -16,5 to -12,6 to 7,9 to -42,21 to 14)
        "Macro"->listOf(1 to 9,8 to 14,18 to 27,19 to 28,2 to -18,20 to 15)
        "Night"->listOf(0 to 14,2 to -48,3 to 38,5 to -8,6 to -12,9 to -9,19 to -12)
        "Light trails"->listOf(1 to 15,2 to -22,5 to -20,8 to 23)
        else->emptyList()
    }
    return adjustments.fold(this){g,(i,v)->g.adjusted(i,g[i]+v)}
}
