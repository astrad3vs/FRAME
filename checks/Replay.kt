import studio.frame.*
import kotlin.math.*
import kotlin.random.Random

fun main(){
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
