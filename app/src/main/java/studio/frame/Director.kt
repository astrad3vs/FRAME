package studio.frame

import kotlin.math.*

const val W=120
const val H=160
data class Spot(val x:Int,val y:Int,val face:Boolean=false,val name:String="",val score:Float=0f,val area:Float=0f)
data class Suggestion(val point:Spot?,val light:Int,val ready:Boolean=false,val lost:Boolean=false)
fun red(c:Int)=c ushr 16 and 255
fun green(c:Int)=c ushr 8 and 255
fun blue(c:Int)=c and 255
fun luma(c:Int)=(red(c)*3+green(c)*6+blue(c))/10

// Match training/train.py sampling at 120 x 160, 25-pixel square.
fun glare(p:IntArray,x:Int,y:Int):Boolean{
    var clipped=0;var white=0;var lum=0;var lum2=0;var sat=0
    for(j in -12..12 step 3)for(i in -12..12 step 3){
        val c=p[(y+j).coerceIn(0,H-1)*W+(x+i).coerceIn(0,W-1)]
        val v=luma(c);val r=red(c);val g=green(c);val b=blue(c)
        val delta=maxOf(r,g,b)-minOf(r,g,b)
        if(v>239)clipped++
        if(v>204&&delta<37)white++
        lum+=v;lum2+=v*v;sat+=delta
    }
    val w=glareWeights
    val mean=lum/81.0
    val dev=sqrt(max(0.0,lum2/81.0-mean*mean))
    return w[0]*clipped/81+w[1]*white/81+w[2]*mean/255+w[3]*sat/(81*255)+w[4]*dev/128+w[5]>0 ||
        clipped>=9 || (white>=10 && dev>48 && mean<200)
}

class Director {
    private var target:Spot?=null
    private var reference:IntArray?=null
    private var hits=0
    private var misses=0
    private var steady=0
    private var expiry=0
    private var last:Spot?=null
    private var manual=false
    val searching get()=target==null

    private fun scan(p:IntArray):Spot?{
        var best=46
        var point:Spot?=null
        for(y in 12 until H-10 step 4)for(x in 12 until W-10 step 4){
            var r=0;var g=0;var b=0;var edges=0
            var rr=0;var gg=0;var bb=0;var outer=0
            for(j in -12..12 step 3)for(i in -12..12 step 3){
                val k=(y+j).coerceIn(0,H-1)*W+(x+i).coerceIn(0,W-2)
                val c=p[k]
                val edge=abs(luma(c)-luma(p[k+1]))+abs(luma(c)-luma(p[(k+W).coerceAtMost(p.lastIndex)]))
                if(abs(i)<=6 && abs(j)<=6){
                    r+=red(c);g+=green(c);b+=blue(c);edges+=edge
                }else{
                    rr+=red(c);gg+=green(c);bb+=blue(c);outer+=edge
                }
            }
            val diff=(abs(r/25-rr/56)+abs(g/25-gg/56)+abs(b/25-bb/56))/3
            val score=diff+min(60,edges/25)-outer/90
            if(score>best && !glare(p,x,y) && !glare(p,x+5,y) && !glare(p,x-5,y) && !glare(p,x,y-5) && !glare(p,x,y+5)){best=score;point=Spot(x,y)}
        }
        return point
    }
    private fun patch(p:IntArray,x:Int,y:Int)=IntArray(121){p[(y-10+it/11*2)*W+x-10+it%11*2]}
    private fun match(p:IntArray,old:Spot):Spot?{
        val ref=reference?:return null
        var cost=Float.MAX_VALUE
        var next:Spot?=null
        // Keep the original patch to limit drift as the phone moves.
        for(y in max(10,old.y-24)..min(H-11,old.y+24) step 2)
            for(x in max(10,old.x-24)..min(W-11,old.x+24) step 2){
                var d=0
                for(i in ref.indices){
                    val a=ref[i];val b=p[(y-10+i/11*2)*W+x-10+i%11*2]
                    d+=abs(red(a)-red(b))+abs(green(a)-green(b))+abs(blue(a)-blue(b))
                }
                val v=d/363f+.16f*(abs(x-old.x)+abs(y-old.y))
                if(v<cost){cost=v;next=old.copy(x=x,y=y)}
            }
        return if(cost<27)next else null
    }
    fun process(p:IntArray,face:Spot?=null,tap:Spot?=null,objects:List<Spot> = emptyList()):Suggestion{
        var sum=0
        for(c in p)sum+=luma(c)
        val light=sum/p.size
        val old=target
        if(old==null||tap!=null){
            val choice=objects.filterNot{glare(p,it.x,it.y)}.maxByOrNull{
                it.score + min(.18f,it.area) - abs(it.x-60)*.001f
            }
            val s=tap?:face?.takeUnless{glare(p,it.x,it.y)}?:choice?:scan(p)
            if(s==null){hits=0;return Suggestion(null,light)}
            val lp=last
            hits=if(lp!=null&&abs(lp.x-s.x)+abs(lp.y-s.y)<13)hits+1 else 1
            last=s
            if(hits<2&&tap==null)return Suggestion(null,light)
            val t=s.copy(x=s.x.coerceIn(10,W-11),y=s.y.coerceIn(10,H-11))
            manual=tap!=null;target=t;reference=patch(p,t.x,t.y);misses=0;steady=0;expiry=0
            return Suggestion(t,light)
        }
        val cur=match(p,old)
        if(cur==null||(!manual&&glare(p,cur.x,cur.y))||++expiry>100){
            steady=0
            if(++misses>=3){target=null;hits=0;return Suggestion(null,light,lost=true)}
            return Suggestion(null,light)
        }
        misses=0;target=cur
        val centred=abs(cur.x-W/2)<=7 && abs(cur.y-H/2)<=9
        steady=if(centred && abs(cur.x-old.x)+abs(cur.y-old.y)<=5)steady+1 else 0
        return Suggestion(cur,light,steady>=4)
    }
}

fun gentleZoom(megapixels:Float,maxZoom:Float)=minOf(maxZoom,1.45f,sqrt(megapixels/3f)).coerceAtLeast(1f)
