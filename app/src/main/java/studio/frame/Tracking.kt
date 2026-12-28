package studio.frame

import kotlin.math.*

/** Sparse translation estimates from separated high-gradient points.
 * Keep immutable anchor templates. Consensus prevents any one edge taking over. */
class MotionLock(p:IntArray,private val origin:Spot){
    private data class Key(val dx:Int,val dy:Int,val samples:IntArray,val strength:Int)
    private val keys:List<Key>
    private var vx=0f;private var vy=0f
    private fun grey(p:IntArray,x:Int,y:Int)=luma(p[y*W+x])
    init{
        val all=mutableListOf<Key>()
        for(j in -9..9 step 2)for(i in -9..9 step 2){
            val x=origin.x+i;val y=origin.y+j
            if(x !in 4 until W-4||y !in 4 until H-4)continue
            val patch=IntArray(25){grey(p,x+(it%5-2)*2,y+(it/5-2)*2)}
            val strength=patch.max()-patch.min()
            if(strength>=23)all+=Key(i,j,patch,strength)
        }
        val chosen=mutableListOf<Key>()
        for(k in all.sortedByDescending{it.strength}){
            if(chosen.none{abs(k.dx-it.dx)+abs(k.dy-it.dy)<6})chosen+=k
            if(chosen.size==9)break
        }
        keys=chosen
    }
    fun next(p:IntArray,prev:Spot):Spot?{
        if(keys.size<3)return null
        val sx=prev.x+vx.roundToInt();val sy=prev.y+vy.roundToInt()
        val xs=mutableListOf<Int>();val ys=mutableListOf<Int>()
        for(k in keys){
            var best=1e9;var bx=0;var by=0
            for(y in max(4-k.dy,prev.y-19)..min(H-5-k.dy,prev.y+19)){
                for(x in max(4-k.dx,prev.x-19)..min(W-5-k.dx,prev.x+19)){
                    var sum=0;var sq=0
                    for(n in 0 until 25){
                        val d=grey(p,x+k.dx+(n%5-2)*2,y+k.dy+(n/5-2)*2)-k.samples[n]
                        sum+=d;sq+=d*d
                    }
                    val err=sq/25.0-.94*(sum/25.0).pow(2)+.52*(abs(x-sx)+abs(y-sy))+.21*(abs(x-prev.x)+abs(y-prev.y))
                    if(err<best){best=err;bx=x;by=y}
                }
            }
            if(best<min(480.0,k.strength*k.strength*.09)){xs+=bx;ys+=by}
        }
        if(xs.size<3)return null
        val x=xs.sorted()[xs.size/2];val y=ys.sorted()[ys.size/2]
        val agree=xs.indices.count{abs(xs[it]-x)+abs(ys[it]-y)<=4}
        if(agree<max(3,(keys.size+1)/2)||x !in 5 until W-5||y !in 5 until H-5)return null
        val dx=x-prev.x;val dy=y-prev.y
        vx=vx*.3f+.7f*dx;vy=vy*.3f+.7f*dy
        return if(abs(dx)<=1&&abs(dy)<=1)prev else prev.copy(x=x,y=y)
    }
}

fun rankSpot(s:Spot,aesthetic:Float):Float =
    s.score+min(.18f,s.area)-abs(s.x-60)*.001f+(aesthetic-5f).coerceIn(-2f,2f)*.22f
