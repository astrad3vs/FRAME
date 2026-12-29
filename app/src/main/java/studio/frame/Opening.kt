package studio.frame

import kotlin.math.abs

// Coordinates relative to the active preview or Scout crop.
class Opening {
    val bounds=floatArrayOf(.14f,.13f,.86f,.87f)
    private var misses=0
    fun reset(){
        floatArrayOf(.14f,.13f,.86f,.87f).copyInto(bounds)
        misses=0
    }

    fun update(rgb:IntArray,stride:Int,height:Int,left:Int,top:Int,scale:Float){
        detect(rgb,stride,height,left,top,scale,false)
    }
    fun fit(rgb:IntArray,stride:Int,height:Int,left:Int,top:Int,scale:Float)=detect(rgb,stride,height,left,top,scale,true)
    private fun detect(rgb:IntArray,stride:Int,height:Int,left:Int,top:Int,scale:Float,once:Boolean):Boolean{
        val w=(stride*scale).toInt()
        val h=(height*scale).toInt()
        val lum=IntArray(w*h){i->
            val v=rgb[(top+i/w)*stride+left+i%w]
            ((v shr 16 and 255)+2*(v shr 8 and 255)+(v and 255))/4
        }
        // Require sustained contrast across a side, ignoring isolated bright points.
        fun side(vertical:Boolean,far:Boolean):Float?{
            val n=if(vertical)w else h
            val span=if(vertical)h else w
            var best=9f
            var result:Float?=null
            for(d in n/20..n*39/100){
                val x=if(far)n-d else d
                var sum=0
                var hits=0
                for(y in span/5 until span-span/5){
                    val i=if(vertical)y*w+x else x*w+y
                    val diff=abs(lum[i]-lum[i-if(vertical)1 else w])
                    if(diff>=12)hits++
                    sum+=diff.coerceAtMost(60)
                }
                val score=sum.toFloat()/span
                if(hits>span/5&&score>best){best=score;result=x.toFloat()/n}
            }
            return result
        }
        val edges=listOf(side(true,false),side(false,false),side(true,true),side(false,true))
        val clear=edges.count{it!=null}>=3
        if(once&&!clear)return false
        if(clear)misses=0 else if(++misses<4)return false
        val target=floatArrayOf(.14f,.13f,.86f,.87f)
        for(i in bounds.indices){
            val delta=(if(clear)edges[i]?:target[i] else target[i])-bounds[i]
            if(once)bounds[i]+=delta else if(abs(delta)>.009f)bounds[i]+=delta*.4f
        }
        return clear
    }
}
