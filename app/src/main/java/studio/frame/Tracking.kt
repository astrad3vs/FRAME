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

// Search a fixed reference at several magnifications. Never train on a missed frame.
class ScaleLock(p:IntArray, val anchor:Spot) {
    private val src=DoubleArray(169)
    private val scratch=DoubleArray(169)
    private val avg:Double
    private val dev:Double
    var x=anchor.x;private set
    var y=anchor.y;private set
    var scale=1.0;private set
    private fun read(p:IntArray,cx:Int,cy:Int,d:IntArray,out:DoubleArray):Double {
        var sum=0.0
        for(j in 0..12){
            val row=(cy+d[j]).coerceIn(0,H-1)*W
            for(i in 0..12){
                val g=luma(p[row+(cx+d[i]).coerceIn(0,W-1)]).toDouble()
                out[13*j+i]=g;sum+=g
            }
        }
        return sum/169
    }
    init {
        avg=read(p,x,y,IntArray(13){(it-6)*2},src)
        for(i in src.indices)src[i]-=avg
        dev=sqrt(src.sumOf{it*it}/169)
    }
    fun next(p:IntArray):Spot?{
        if(dev<8)return null
        var confidence=Double.NEGATIVE_INFINITY;var best=Double.NEGATIVE_INFINITY;var bx=x;var by=y;var bs=scale
        fun search(z:Double,cx:Int,cy:Int,r:Int,step:Int){
            if(z !in .65..3.6)return
            val offsets=IntArray(13){((it-6)*2*z).roundToInt()}
            for(j in cy-r..cy+r step step)for(i in cx-r..cx+r step step){
                if(i !in 4 until W-4||j !in 4 until H-4)continue
                val mean=read(p,i,j,offsets,scratch)
                var sq=0.0;var cross=0.0;var err=0.0
                for(k in src.indices){
                    val b=scratch[k]-mean
                    sq+=b*b;cross+=src[k]*b;err+=abs(src[k]-b)
                }
                val sd=sqrt(sq/169)
                if(sd<5)continue
                val w=trackWeights
                val score=w[4]+w[0]*cross/(169*dev*sd)+w[1]*abs(avg-mean)/64+
                    w[2]*abs(ln((dev+1)/(sd+1)))+w[3]*err/(169*32)
                if(score< -4.0)continue
                val rank=score-.027*(abs(i-x)+abs(j-y))-.38*abs(ln(z/scale))
                if(rank>best){best=rank;confidence=score;bx=i;by=j;bs=z}
            }
        }
        for(f in doubleArrayOf(1.0,1.09,1.18,.87,1.34,1.6)){search(scale*f,x,y,12,2);search(scale*f,x,y,4,1)}
        val px=bx;val py=by;val s=bs
        for(k in -6..6)search(s*(1+k*.02),px,py,2,1)
        if(confidence<1.386294&&!(confidence> -1.2&&abs(bx-x)+abs(by-y)<=4&&bs/scale in .8..1.28&&dev>32))return null
        if(abs(bx-x)>1||abs(by-y)>1){x=bx;y=by}
        scale=bs
        return anchor.copy(x=x,y=y,area=(anchor.area*bs*bs).toFloat().coerceAtMost(1f))
    }
}

class FollowCrop(p:IntArray,private val first:Crop,subject:Spot?=null){
    private val cx=first.left+W*first.scale/2
    private val cy=first.top+H*first.scale/2
    private val anchor=subject?:Spot(cx.roundToInt(),cy.roundToInt())
    private val match=ScaleLock(p,anchor)
    private var last=first
    var misses=0; private set
    fun next(p:IntArray):Crop?{
        if(match.next(p)==null){misses++;return if(misses<=4)last else null}
        misses=0
        val z=match.scale.toFloat()
        val size=(first.scale*z).coerceIn(.25f,1f)
        val side=if(abs(last.scale-size)<.035f)last.scale else size
        val left=(match.x+(cx-anchor.x)*z-W*side/2).roundToInt().coerceIn(0,(W*(1-side)).roundToInt())
        val top=(match.y+(cy-anchor.y)*z-H*side/2).roundToInt().coerceIn(0,(H*(1-side)).roundToInt())
        last=first.copy(left=left,top=top,scale=side)
        return last
    }
}
