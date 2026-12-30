package studio.frame

import kotlin.math.*

// Local non-parametric regression. Only coarse scene statistics and slider deltas
// are kept, without images, timestamps or identifiers.
data class Recipe(val scene:List<Int>,val delta:List<Int>){
    fun encode()=(scene+delta).joinToString(",")
    companion object{
        fun decode(s:String):Recipe?{
            val v=s.split(",").mapNotNull{it.toIntOrNull()}
            return if(v.size==15)Recipe(v.take(5),v.drop(5)) else null
        }
    }
}
fun describe(p:IntArray,person:Boolean):List<Int>{
    if(p.isEmpty())return listOf(0,0,0,0,0)
    var lum=0L;var sq=0L;var sat=0L;var cast=0L
    for(c in p){
        val y=luma(c);lum+=y;sq+=y*y
        cast+=red(c)-blue(c)
        sat+=maxOf(red(c),green(c),blue(c))-minOf(red(c),green(c),blue(c))
    }
    val n=p.size;val avg=lum/n
    return listOf(avg.toInt(),sqrt(max(0L,sq/n-avg*avg).toDouble()).toInt(),(sat/n).toInt(),(cast/n).toInt(),if(person)100 else 0)
}
class Taste(data:String){
    private val history=data.split(";").mapNotNull{Recipe.decode(it)}.takeLast(48).toMutableList()
    val count get()=history.size
    fun serialize()=history.joinToString(";"){it.encode()}
    fun learn(scene:List<Int>,base:Grade,result:Grade){
        val sample=Recipe(scene,(0..9).map{(result[it]-base[it]).coerceIn(-45,45)})
        if(history.size>=48)history.removeAt(0)
        history+=sample
    }
    fun predict(scene:List<Int>,base:Grade):Grade{
        val sums=DoubleArray(10);var weight=0.0
        history.asReversed().forEachIndexed{i,r->
            val d=scene.indices.sumOf{(scene[it]-r.scene[it]).toDouble().pow(2)}
            // Keep portrait corrections out of landscapes and vice versa.
            if(scene.last()!=r.scene.last())return@forEachIndexed
            val w=exp(-d/5500-i*.05)
            weight+=w
            for(k in sums.indices)sums[k]+=w*r.delta[k]
        }
        var g=base
        for(i in sums.indices)g=g.adjusted(i,base[i]+(sums[i]/(weight+1.7)).roundToInt().coerceIn(-28,28))
        return g
    }
}
fun alternatives(base:Grade):List<Grade>{
    fun change(vararg changes:Pair<Int,Int>)=changes.fold(base){g,c->g.adjusted(c.first,g[c.first]+c.second)}
    return listOf(base,change(0 to 5,2 to -10,3 to 11,8 to 5),
        change(1 to 11,5 to -7,6 to 5,8 to 8),change(1 to -8,2 to -8,6 to -5,9 to -5))
}
fun chooseGrade(options:List<Grade>,scores:List<Float>):Grade{
    require(options.size==scores.size)
    return options[scores.indices.maxBy{scores[it]-(if(it==0)0f else .025f)}]
}
fun framingZoom(full:Float,crop:Float,limit:Float):Float =
    if(crop+0.06f<full)1f else limit

// Measure light separately from the display-space tone curve. Use a trimmed
// neutral estimate in each band so a large coloured surface cannot win by area.
private val linearLight=DoubleArray(256){
    val x=it/255.0
    if(x<=.04045)x/12.92 else ((x+.055)/1.055).pow(2.4)
}
fun printGrade(p:IntArray,base:Grade,person:Boolean):Grade{
    if(p.isEmpty())return base
    val counts=IntArray(256)
    val bands=Array(3){Array(2){IntArray(129)}}
    val samples=IntArray(3)
    var logSum=0.0;var chroma=0L;var saturated=0
    for(c in p){
        val r=red(c);val g=green(c);val b=blue(c);val y=luma(c)
        val d=maxOf(r,g,b)-minOf(r,g,b)
        counts[y]++;chroma+=d
        if(d>85)saturated++
        logSum+=ln(.003+.2126*linearLight[r]+.7152*linearLight[g]+.0722*linearLight[b])
        if(y !in 28..231||d>minOf(32,y/4)||person&&r>g+6&&g>b+3)continue
        val i=if(y<87)0 else if(y<169)1 else 2
        bands[i][0][r-b+64]++;bands[i][1][2*g-r-b+64]++;samples[i]++
    }
    fun q(hist:IntArray,n:Int,f:Double):Int{
        var sum=0
        for(i in hist.indices){sum+=hist[i];if(sum>=n*f)return i}
        return hist.lastIndex
    }
    val bright=q(counts,p.size,.985)
    val dark=q(counts,p.size,.025)
    val mid=q(counts,p.size,.5)
    val key=exp(logSum/p.size)-.003
    val night=mid<64&&bright>174
    val mono=chroma<p.size*3L
    val light=(ln(.18/key.coerceAtLeast(.012))/ln(2.0)*15).roundToInt()
    val limit=when{bright>=244->0;night->6;bright>221->9;else->25}
    val exposure=(base[0]*.45+light*.55).roundToInt().coerceIn(-29,limit)
    val valid=(0..2).filter{samples[it]>=maxOf(6,p.size/60)}
    fun cast(k:Int):Int{
        if(mono||valid.isEmpty())return 0
        val values=valid.map{q(bands[it][k],samples[it],.5)-64}
        val confidence=when{
            valid.size==1->.22
            values.max()-values.min()>17->.30
            else->.78
        }
        return (values.average()*confidence).roundToInt()
    }
    var result=base.adjusted(0,exposure).adjusted(6,-cast(0)).adjusted(7,cast(1))
        .adjusted(1,base[1].coerceIn(-8,14))
        .adjusted(2,if(bright>232)minOf(-19,base[2]) else base[2].coerceIn(-24,5))
        .adjusted(3,base[3].coerceIn(-5,if(night)18 else 34))
        .adjusted(4,if(bright>240)-10 else base[4].coerceIn(-8,8))
        .adjusted(5,base[5].coerceIn(-5,4))
        .adjusted(8,if(mono)0 else if(saturated>p.size/4)-5 else base[8].coerceIn(-8,if(person)9 else 17))
        .adjusted(18,if(person||night)0 else base[18].coerceIn(0,8))
    // Print toe, midtone separation and a gradual shoulder.
    val toe=if(dark<9).012f else .004f
    val shoulder=if(bright>=231).024f else .010f
    result=result.withCurve(0,listOf(Knot(0f,toe),Knot(.13f,.119f),Knot(.38f,.381f),
        Knot(.61f,.631f),Knot(.83f,.838f),Knot(1f,1f-shoulder)))
    if(!mono&&saturated<p.size/2){
        result=result.adjusted(13,207).adjusted(14,if(person)4 else 7)
            .adjusted(15,39).adjusted(16,if(night)3 else 6)
        if(person)result=result.adjusted(26,-5).adjusted(27,5)
    }
    return result
}

// Measure the selected film alone at three gray patches. Keep some stock
// character. Avoid subtracting the scene cast again or tinting monochrome.
fun Grade.balanceFilm(stockId:Int,amount:Int):Grade{
    val look=copy(stock=stockId,mix=amount)
    if(stockId==0||amount==0||stockId==4||woodland>0)return look
    val ramp=IntArray(3){(it+1)*64*0x010101 or (255 shl 24)}
    val probe=Grade(stock=stockId,mix=amount)
    val quiet=probe.resolved().copy(stock=0).adjusted(21,0).adjusted(20,0)
    val pixels=Develop(quiet).render(ramp,3,1,0,0,1)
    var out=look
    for(i in pixels.indices){
        val c=pixels[i];val avg=(red(c)+green(c)+blue(c))/3f
        for((k,ch) in listOf(red(c),green(c),blue(c)).withIndex()){
            val index=52+3*k+i
            out=out.adjusted(index,look[index]+((avg-ch)*1.45f).roundToInt().coerceIn(-24,24))
        }
    }
    return out
}
fun Grade.autoAmount(percent:Int):Grade{
    val t=percent.coerceIn(0,100)*.01f
    if(percent>=100)return this
    val map=lighting?.let{it.copy(lift=it.lift*t,background=it.background*t,top=it.top*t,bottom=it.bottom*t)}
    return copy(v=v.mapIndexed{i,n->if(i==13||i==15||i==46)n else (n*t).roundToInt()},
        woodland=(woodland*t).roundToInt(),lighting=map,
        curves=curves.map{line->line.map{Knot(it.x,it.x+(it.y-it.x)*t)}})
}

// Proof the actual rendered channels. A red sign can clip well before luma does.
fun proofPrint(rgb:IntArray,width:Int,print:Grade,baseline:Grade):Grade{
    fun render(g:Grade)=Develop(g).render(rgb,width,rgb.size/width,0,0,rgb.size/width)
    fun clipped(p:IntArray)=p.count{maxOf(red(it),green(it),blue(it))==255}
    val budget=defectCost(rgb)+.025f
    var best=print
    var pixels=render(best)
    if(defectCost(pixels)>budget){
        best=print.autoAmount(65)
        pixels=render(best)
    }
    var loss=clipped(pixels)
    if(loss==0)return best
    val limit=clipped(render(baseline))
    if(loss<=limit)return best
    val start=best
    for(step in listOf(1,2)){
        val g=start.adjusted(4,start[4]-step*13).adjusted(2,start[2]-step*5)
            .adjusted(8,minOf(0,start[8])).adjusted(9,start[9]-step*3)
        val proof=render(g)
        val n=clipped(proof)
        if(n<loss&&defectCost(proof)<=budget){
            best=g;loss=n
            if(loss<=limit)break
        }
    }
    return best
}
