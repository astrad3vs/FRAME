package studio.frame

import kotlin.math.*

// Features and class order mirror training/quality.py. Scores concern the thumbnail only.
enum class Fault(val note:String,val cue:String){
    CLEAN("",""),
    SOFT("Soft edges · Check focus at full size. If the subject looks soft, tap it and hold steady.","Tap your subject and steady the phone"),
    GRAIN("Possible noise · Check shadows at full size. Add light before raising ISO.","Find more light and avoid digital zoom"),
    VEIL("Muted contrast · If the haze is unintentional, shade the lens or clean it before shooting.","Shade the lens from side light")
}
fun assess(p:IntArray,w:Int):Fault{
    val h=p.size/w
    if(w<4||h<4)return Fault.CLEAN
    val y=IntArray(p.size){luma(p[it])}
    val a=DoubleArray(12)
    for(i in p.indices){
        val c=p[i];val v=y[i]
        a[0]+=v.toDouble();a[1]+=(v*v).toDouble()
        if(v<12)a[2]++
        if(v>242)a[3]++
        a[4]+=(maxOf(red(c),green(c),blue(c))-minOf(red(c),green(c),blue(c))).toDouble()
        if(i%w==0)continue
        val d=abs(v-y[i-1])
        a[5]+=d.toDouble()
        if(d>25)a[6]++
        if(d<3)a[7]++
        if(i<w||i>=p.size-w||i%w==w-1)continue
        val lap=abs(4*v-y[i-1]-y[i+1]-y[i-w]-y[i+w])
        a[8]+=lap.toDouble()
        if(lap<5)a[9]++
        if(lap>50)a[10]++
    }
    for(i in 0..10)a[i]/=when(i){in 0..4->p.size;in 5..7->(w-1)*h;else->(w-2)*(h-2)}.toDouble()
    a[1]=sqrt(max(0.0,a[1]-a[0]*a[0]))
    if(a[1]<9||a[0] !in 24.0..232.0)return Fault.CLEAN
    a[11]=a[8]/(1+a[5])
    val logits=DoubleArray(4){j->qualityBias[j]+a.indices.sumOf{i->
        qualityWeights[j*a.size+i]*(a[i]-qualityMean[i])/qualityScale[i]
    }}
    val best=logits.indices.maxBy{logits[it]}
    return if(logits.sumOf{exp(it-logits[best])}<1/.85)Fault.values()[best] else Fault.CLEAN
}
fun Grade.protect(f:Fault)=when(f){
    Fault.SOFT->adjusted(18,this[18].coerceIn(6,12))
    Fault.GRAIN->adjusted(18,0).adjusted(19,min(-5,this[19])).adjusted(21,0)
    Fault.VEIL->adjusted(1,this[1]+7).adjusted(5,this[5]-4)
    else->this
}

fun matchReference(base:Grade,scene:List<Int>,target:List<Int>):Grade{
    val skin=scene[4]>0
    fun delta(i:Int,gain:Double,limit:Int)=((target[i]-scene[i])*gain).roundToInt().coerceIn(-limit,limit)
    return base.adjusted(0,(base[0]/2+delta(0,.33,22)))
        .adjusted(1,base[1]/2+delta(1,.55,22))
        .adjusted(8,base[8]/2+delta(2,.48,if(skin)12 else 24))
        .adjusted(6,base[6]/2+delta(3,.65,if(skin)12 else 28))
}
fun critique(f:Fault,notes:List<String>,spot:Spot?):List<String> = buildList {
    if(f!=Fault.CLEAN)add(f.note)
    if(spot!=null&&spot.score>.6f){
        if(spot.x<=15||spot.x>=W-15||spot.y<=18||spot.y>=H-18)
            add("Near the edge · Check the space around the ${spot.name}. Step back if the crop feels tight.")
        else if(spot.area<.035f)add("Small subject · Move closer if the ${spot.name} should draw the eye.")
    }
    addAll(notes.filterNot{f==Fault.VEIL&&it.startsWith("Low contrast")})
}.take(4)
fun retakeCue(title:String)=when(title){
    "Near the edge"->"Leave space around the subject"
    "Small subject"->"Try moving closer to the subject"
    "Bright detail","High exposure"->"Lower exposure until highlights show detail"
    "Dark subject","Deep shadows"->"Turn the subject toward soft light"
    "Low contrast"->"Try side light to separate tones"
    else->Fault.values().firstOrNull{it.note.startsWith(title)}?.cue
        ?:if(title.startsWith("Bright"))"Shift the bright edge out of frame" else "Check white balance against a neutral object"
}
