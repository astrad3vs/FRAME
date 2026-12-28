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
