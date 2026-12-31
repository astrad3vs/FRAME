import studio.frame.*
import kotlin.math.*
import kotlin.random.Random

fun main(){
    approach()
    val noise=Random(125)
    var sequences=0;var retained=0;var locked=0;var jitter=0
    for(k in 1..24){
        val pattern=IntArray(25*25){noise.nextInt(30,193)}
        val engine=Director()
        var ok=true
        for(i in 0..32){
            val x=min(60,20+4*i)
            val y=min(80,20+6*i)
            val exposure=noise.nextInt(-15,16)
            val frame=IntArray(W*H){
                val dx=it%W-x;val dy=it/W-y
                val v=if(abs(dx)<=12&&abs(dy)<=12)pattern[(dy+12)*25+dx+12] else 123
                (v+exposure+noise.nextInt(-7,8))*65793
            }
            val r=engine.process(frame,tap=if(i==0)Spot(x,y) else null)
            if(r.point?.x!=x||r.point?.y!=y){ok=false;if(i>=11)jitter++}
            if(i==32&&r.ready)locked++
        }
        sequences++;if(ok)retained++
    }
    println("24 sequences, 792 frames. Retained $retained, locked $locked, drift frames after stopping $jitter")
    check(sequences==retained&&sequences==locked&&jitter==0)
}

private fun approach(){
    val rng=Random(24)
    repeat(12){
        val grid=IntArray(25*25){rng.nextInt(35,210)}
        fun frame(z:Double,x:Int):IntArray=IntArray(W*H){
            val u=(it%W-x)/z+12;val v=(it/W-80)/z+12
            val a=floor(u).toInt();val b=floor(v).toInt()
            fun at(i:Int,j:Int)=grid[j.coerceIn(0,24)*25+i.coerceIn(0,24)]
            fun row(j:Int)=at(a,j)*(1-u+a)+at(a+1,j)*(u-a)
            val c=if(u in 0.0..24.0&&v in 0.0..24.0)(row(b)*(1-v+b)+row(b+1)*(v-b)).roundToInt() else 120
            (c+rng.nextInt(-3,4))*65793
        }
        val start=frame(1.0,45)
        val crop=FollowCrop(start,Crop(15,40,0f,.5f))
        val director=Director()
        director.process(start,tap=Spot(45,80))
        for(i in 1..16){
            val p=frame(1+i*.09,45+i)
            val c=checkNotNull(crop.next(p))
            val q=checkNotNull(director.process(p).point){"director lost at $i, crop=$c misses=${crop.misses}"}
            check(abs(q.x-45-i)<=3){"lost target at $i, ${q.x}"}
            if(i==16)check(c.scale>.93f){"crop did not grow: $c"}
        }
        repeat(4){check(crop.next(IntArray(W*H))!=null)}
        check(crop.next(IntArray(W*H))==null)
    }
    println("12 approaches from 1x to 2.44x plus target loss passed")
}
