package studio.frame

import kotlin.math.*

val groups=listOf("Light","Colour","Curve","Mixer","Grade","Detail")
val bands=listOf("Red","Orange","Yellow","Green","Aqua","Blue","Purple","Pink")
val labels=listOf("Exposure","Contrast","Highlights","Shadows","Whites","Blacks",
    "Warmth","Tint","Vibrance","Overall saturation","RGB low","RGB mid","RGB high",
    "Shadow hue","Shadow intensity","Highlight hue","Highlight intensity","Balance",
    "Sharpen","Texture","Vignette","Grain")+bands.flatMap{listOf("$it hue","$it saturation","$it luminance")}+listOf("Midtone hue","Midtone intensity","Shadow luminance","Midtone luminance","Highlight luminance","Blending")+listOf("Red","Green","Blue").flatMap{listOf("$it low","$it mid","$it high")}
fun controls(group:Int,band:Int)=when(group){
    0->0..5;1->6..9;2->10..12;3->(22+band*3)..(24+band*3);4->13..17;else->18..21
}
fun minimum(i:Int)=when(i){13,14,15,16,18,21,46,47,51->0;else->-100}
fun maximum(i:Int)=if(i==13||i==15||i==46)359 else 100
val stocks=listOf("Clean","Chrome","Portra","Coast","Noir","Ember","Dune")
val inspirations=listOf("Original colour","Fujifilm X100VI  ·  Muted greens","Canon EOS R5  ·  Warm skin","Sony α7 IV  ·  Cool shadows","Leica M11 Monochrom  ·  Silver grain","Ember 800  ·  Amber glow, cool shade","Dune 160  ·  Soft daylight, sandy greens")
private val styles=listOf(emptyMap(),
    mapOf(1 to 19,2 to -32,3 to 8,5 to 17,6 to 6,9 to -19,13 to 187,14 to 23,15 to 42,16 to 19,32 to -28,21 to 18),
    mapOf(0 to 6,1 to -5,2 to -29,3 to 21,6 to 15,7 to 7,8 to 12,15 to 35,16 to 23,27 to 11,19 to -13),
    mapOf(1 to 25,2 to -23,5 to -11,6 to -10,8 to 21,13 to 202,14 to 27,15 to 44,16 to 16,37 to -19,38 to 25,19 to 22),
    mapOf(1 to 38,2 to -19,3 to 10,5 to -18,9 to -100,19 to 28,20 to 33,21 to 42),
    mapOf(1 to 16,2 to -34,3 to 9,5 to -6,9 to -8,13 to 196,14 to 17,15 to 30,16 to 14,21 to 24,38 to 12),
    mapOf(1 to -6,2 to -27,3 to 8,5 to 14,6 to 10,7 to 4,9 to -8,21 to 12,31 to -18,32 to -26,15 to 45,16 to 9))
data class Grade(val v:List<Int> = List(labels.size){0},val stock:Int=0,val mix:Int=85,
    val x:Int=50,val y:Int=50,val radius:Int=38,val power:Int=0,val lighting:LightMap?=null,val framing:Framing=Framing(),val spots:List<Dab> = emptyList(),val woodland:Int=0,val masks:List<Mask> = emptyList(),val curves:Channels = emptyList()){
    operator fun get(i:Int)=v.getOrElse(i){0}
    fun adjusted(i:Int,n:Int)=copy(v=v.toMutableList().also{it[i]=n.coerceIn(minimum(i),maximum(i))})
    fun resolved():Grade{
        var result=this
        for((i,n) in styles[stock]){
            if(i==13||i==15){if(this[i+1]==0)result=result.adjusted(i,n)}
            else result=result.adjusted(i,this[i]+(n*mix/100f).roundToInt())
        }
        return result
    }
    fun packed()=(v+listOf(stock,mix,x,y,radius,power)).joinToString(",")
    fun value(i:Int)=when(i){
        0->java.lang.String.format(java.util.Locale.US,"%+.2f EV",v[i]/50f)
        13,15,46->"${v[i]}°"
        else->if(v[i]>0)"+${v[i]}" else v[i].toString()
    }
}
data class Analysis(val grade:Grade,val summary:String)
fun analyse(p:IntArray,w:Int,subject:Spot?=null):Analysis{
    if(p.isEmpty())return Analysis(Grade(),"Original")
    val hist=IntArray(256)
    val subjectHist=IntArray(256)
    var neutral=0;var warm=0L;var tint=0L;var chroma=0L;var n=0
    val sx=(subject?.x?:60)*w/W
    val sy=(subject?.y?:80)*(p.size/w)/H
    for(i in p.indices){
        val c=p[i];val y=luma(c);val r=red(c);val g=green(c);val b=blue(c)
        val sat=maxOf(r,g,b)-minOf(r,g,b)
        hist[y]++;chroma+=sat
        if(sat<40 && y in 38..213){neutral++;warm+=r-b;tint+=2*g-r-b}
        if(abs(i%w-sx)<w/6&&abs(i/w-sy)<w/6){subjectHist[y]++;n++}
    }
    fun quantile(q:Float,h:IntArray=hist,count:Int=p.size):Int{
        var sum=0
        for(i in h.indices){sum+=h[i];if(sum>=count*q)return i}
        return 255
    }
    val low=quantile(.04f);val high=quantile(.96f);val mid=quantile(.5f)
    val focus=if(subject!=null&&n>0)quantile(.5f,subjectHist,n) else mid
    val weighted=mid*.65f+focus*.35f
    val a=MutableList(labels.size){0}
    a[0]=((125-weighted)*.36f).roundToInt().coerceIn(-32,if(high>245)9 else 32)
    a[1]=((198-high+low)*.22f).roundToInt().coerceIn(-13,22)
    a[2]=((207-high)*1.12f).roundToInt().coerceIn(-56,12)
    a[3]=((51-low)*.84f+max(0,mid-focus)*.37f).roundToInt().coerceIn(-12,56)
    a[4]=((236-high)*.38f).roundToInt().coerceIn(-14,16)
    a[5]=((12-low)*.4f).roundToInt().coerceIn(-16,7)
    if(neutral>p.size/12){
        a[6]=(-warm.toDouble()/neutral*.68).roundToInt().coerceIn(-23,23)
        a[7]=(tint.toDouble()/neutral*.49).roundToInt().coerceIn(-19,19)
    }
    a[8]=(22-(chroma/p.size).toInt()/3).coerceIn(-14,24)
    a[9]=if(chroma/p.size>102)-7 else 0
    if(mid>65 && low>12)a[18]=9
    val finding=when{
        mid-focus>35->"Lifted the darker subject"
        high>243 && low<45->"Softened highlights and lifted shadows"
        weighted<88->"Brightened the midtones"
        weighted>162->"Lowered exposure"
        high-low<130->"Added contrast"
        else->"Balanced tones and colour"
    }
    return Analysis(Grade(a),finding)
}

private fun byte(v:Float)=(v+.5f).toInt().coerceIn(0,255)
// Build tone and channel lookup tables once per edit, never per pixel.
class Develop(settings:Grade,private val field:Woodland?=null){
    private val g=settings.resolved()
    private val channels=Array(3){k->
        val spline=ToneSpline(g,k+1)
        FloatArray(256){spline.at(it/255f)*255}
    }
    val tone=FloatArray(256)
    private val hues=floatArrayOf(0f,32f,61f,120f,180f,232f,275f,325f,360f)
    private val mixer=(22 until 46).any{g[it]!=0}
    private val split=g[14]+g[16]+g[47]+abs(g[48])+abs(g[49])+abs(g[50])>0
    private val details=g[18]!=0||g[19]!=0
    private val shift=Array(3){FloatArray(360)}
    private fun wheel(h:Int)=FloatArray(3){cos((h-120*it)*Math.PI/180).toFloat()}
    private val cool=wheel(g[13]);private val light=wheel(g[15]);private val middle=wheel(g[46])
    init{
        val ev=2.0.pow(g[0]/110.0).toFloat()
        val curve=ToneSpline(g,0)
        for(i in 0..255){
            val t=i/255f
            val sh=4*t*(1-t)*(1-t);val hi=4*t*t*(1-t)
            val adj=g[2]*hi*.95f+g[3]*sh*.95f+g[4]*t*t*t*.65f+g[5]*(1-t)*(1-t)*(1-t)*.65f
            tone[i]=i*ev+(i-128)*g[1]*.006f+adj+(curve.at(t)-t)*255
        }
        for(h in 0..359){
            var j=0;while(h>hues[j+1])j++
            val a=(h-hues[j])/(hues[j+1]-hues[j])
            for(k in 0..2)shift[k][h]=g[22+3*j+k]*(1-a)+g[22+3*((j+1)%8)+k]*a
        }
    }
    // One strip with optional halo rows for the local detail kernel.
    private var layers=emptyArray<Coverage>()
    private val local=g.masks.filter{it.enabled&&it.opacity>0&&it.edits.size==labels.size&&(it.curves.isNotEmpty()||it.edits.any{v->v!=0})}
        .map{it to Develop(it.local())}
    private var fields=emptyList<Coverage>()
    fun render(p:IntArray,w:Int,height:Int,yBase:Int,start:Int,rows:Int):IntArray{
        if(local.isEmpty())return global(p,w,height,yBase,start,rows)
        // Each adjustment reads the same global image, including neighbouring pixels
        // for texture. Only the weighted difference is added inside the selection.
        val pad=if(local.any{it.second.details})3 else 0
        val top=min(pad,yBase);val tail=min(pad,height-yBase-rows)
        val base=global(p,w,height,yBase-top,start-top,rows+top+tail)
        val output=base.copyOfRange(top*w,(top+rows)*w)
        if(yBase==0||fields.isEmpty())fields=local.map{Coverage(it.first,w.toFloat()/height)}
        for((index,pair) in local.withIndex()){
            val field=fields[index]
            val amount=pair.first.opacity*.01f
            var patch:IntArray?=null
            for(k in output.indices){
                val weight=field.at((k%w+.5f)/w,(yBase+k/w+.5f)/height)*amount
                if(weight<=0)continue
                if(patch==null)patch=pair.second.global(base,w,height,yBase,top,rows)
                val a=base[top*w+k];val b=patch[k];val c=output[k]
                val r=byte(red(c)+(red(b)-red(a))*weight)
                val greenOut=byte(green(c)+(green(b)-green(a))*weight)
                val blueOut=byte(blue(c)+(blue(b)-blue(a))*weight)
                output[k]=-16777216 or (r shl 16) or (greenOut shl 8) or blueOut
            }
        }
        return output
    }
    private fun global(p:IntArray,w:Int,height:Int,yBase:Int,start:Int,rows:Int):IntArray{
        val out=IntArray(w*rows)
        val warm=g[6]*.48f;val tint=g[7]*.32f
        val sat=g[9]*.01f;val vibrance=g[8]*.012f
        val vg=g[20]*.004f;val grain=g[21]*.19f
        if(yBase==0&&g.masks.isNotEmpty())layers=g.masks.filter{it.enabled&&it.edits.isEmpty()}.map{Coverage(it,w.toFloat()/height)}.toTypedArray()
        for(k in out.indices){
            val i=start*w+k;val c=p[i];val x=k%w;val y=yBase+k/w
            val lum=luma(c)
            var delta=tone[lum]-lum
            g.lighting?.let{delta+=it.offset((x+.5f)/w,(y+.5f)/height,lum)}
            if(details&&x>0&&x<w-1&&y>0&&y<height-1){
                val edge=lum-(luma(p[i-1])+luma(p[i+1])+luma(p[i-w])+luma(p[i+w]))*.25f
                delta+=edge.coerceIn(-24f,24f)*g[18]*.018f
                if(x>2&&x<w-3&&y>2&&y<height-3){
                    val wide=lum-(luma(p[i-3])+luma(p[i+3])+luma(p[i-w*3])+luma(p[i+w*3]))*.25f
                    delta+=wide.coerceIn(-40f,40f)*g[19]*.011f
                }
            }
            var r=channels[0][red(c)]+warm+tint*.5f;var b=channels[2][blue(c)]-warm+tint*.5f;var a=channels[1][green(c)]-tint
            if(g.woodland>0&&field!=null){
                val band=field.band((x+.5f)/w,(y+.5f)/height)
                val leaf=((green(c)-blue(c))/45f).coerceIn(0f,1f)
                val mix=g.woodland*.01f
                r+=(field.predict(lum,0,leaf,band)-red(c))*mix
                a+=(field.predict(lum,1,leaf,band)-green(c))*mix
                b+=(field.predict(lum,2,leaf,band)-blue(c))*mix
            }
            val hi=maxOf(r,a,b);val lo=minOf(r,a,b);val d=hi-lo
            var boost=sat+vibrance*(1-min(d/170f,1f))
            if(mixer&&d>1){
                val phase=when(hi){r->(a-b)/d;a->2+(b-r)/d;else->4+(r-a)/d}
                val h=((phase*60+360).toInt()%360)
                val mix=min(1f,d/38f)
                val hue=(phase+6+shift[0][h]*.006f*mix)%6
                boost+=shift[1][h]*.01f*mix
                delta+=shift[2][h]*.61f*mix
                val u=lo+d*(1-abs(hue%2-1))
                when(hue.toInt()){
                    0->{r=hi;a=u;b=lo};1->{r=u;a=hi;b=lo};2->{r=lo;a=hi;b=u}
                    3->{r=lo;a=u;b=hi};4->{r=u;a=lo;b=hi};else->{r=hi;a=lo;b=u}
                }
            }
            val avg=(r*3+a*6+b)*.1f
            boost=max(-1f,boost)
            r+=delta+(r-avg)*boost;a+=delta+(a-avg)*boost;b+=delta+(b-avg)*boost
            if(split){
                val t=(lum/255f+g[17]*.004f).coerceIn(0f,1f)
                val overlap=g[51]*.003f
                val sw=(1-t)*(1-t)+overlap*t*(1-t)
                val lw=t*t+overlap*t*(1-t)
                val mw=4*t*(1-t)
                val s=sw*g[14]*.68f;val l=lw*g[16]*.68f;val m=mw*g[47]*.47f
                val lift=(sw*g[48]+mw*g[49]+lw*g[50])*.56f
                r+=lift+m*middle[0];a+=lift+m*middle[1];b+=lift+m*middle[2]
                r+=s*cool[0]+l*light[0];a+=s*cool[1]+l*light[1];b+=s*cool[2]+l*light[2]
            }
            if(g.power!=0){
                val dx=(x+.5f)-w*g.x*.01f;val dy=(y+.5f)-height*g.y*.01f
                val rad=min(w,height)*g.radius*.01f
                val weight=(1-(dx*dx+dy*dy)/(rad*rad)).coerceIn(0f,1f)
                val local=g.power*.83f*weight*weight
                r+=local;a+=local;b+=local
            }
            if(g.stock==4&&g.mix==100){val grey=(3*r+6*a+b)/10;r=grey;a=grey;b=grey}
            if(vg!=0f){
                val dx=(2f*x+1)/w-1;val dy=(2f*y+1)/height-1
                val v=1-vg*(dx*dx+dy*dy)
                r*=v;a*=v;b*=v
            }
            // A small warm fringe around light sources. The export includes a
            // three-pixel neighbourhood even with the local-adjustment pass.
            if(g.stock==5&&g.mix>0&&lum<215&&x>=3&&x<w-3&&y>=3&&y<height-3){
                var energy=0
                for(radius in 1..3){
                    val a1=maxOf(0,luma(p[i-radius])-204)+maxOf(0,luma(p[i+radius])-204)
                    val a2=maxOf(0,luma(p[i-radius*w])-204)+maxOf(0,luma(p[i+radius*w])-204)
                    energy+=(a1+a2)*(4-radius)
                }
                val halo=min(30f,energy*.086f)*g.mix*.01f*(1-lum/215f)
                r+=halo;a+=halo*.29f;b+=halo*.08f
            }
            if(grain!=0f){
                var seed=(y*w+x)*0x45d9f3b
                seed=(seed xor (seed ushr 16))*0x45d9f3b
                val density=if(g.stock==5||g.stock==6){
                    val t=lum/255f
                    .24f+3.6f*t*(1-t)
                }else 1f
                val noise=((seed ushr 16)/32768f-1)*grain*density
                r+=noise;a+=noise;b+=noise
            }
            for(layer in layers){
                val alpha=layer.at((x+.5f)/w,(y+.5f)/height)*layer.m.opacity*.01f
                if(alpha<=0f)continue
                val grey=(3*r+6*a+b)*.1f
                val localSat=layer.m.saturation*.01f*alpha
                val localWarm=layer.m.warmth*.45f*alpha
                val gain=1+layer.gain*alpha
                r=(r+(r-grey)*localSat)*gain+localWarm
                a=(a+(a-grey)*localSat)*gain
                b=(b+(b-grey)*localSat)*gain-localWarm
            }
            out[k]=(-16777216) or (byte(r) shl 16) or (byte(a) shl 8) or byte(b)
        }
        return out
    }
}

// Signed amounts are in display luminance units. Geometry stays independent of export size.
data class LightMap(val cx:Float,val cy:Float,val radius:Float,val lift:Float,
                    val background:Float,val top:Float,val bottom:Float,val focusTone:Float=128f){
    fun offset(x:Float,y:Float,lum:Int):Float{
        val dx=(x-cx)/radius
        val dy=(y-cy)/radius
        val mask=(1-dx*dx-dy*dy).coerceAtLeast(0f)
        val subject=mask*mask*(1f-.7f*((lum-focusTone)/95f).let{abs(it).coerceAtMost(1f)})
        val edge=top*(1-2*y).coerceAtLeast(0f)+bottom*(2*y-1).coerceAtLeast(0f)
        val highlight=((lum-105)/120f).coerceIn(0f,1f)
        return lift*subject*(1-highlight)+(1-subject)*(background+edge)*highlight
    }
}

data class Inspection(val map:LightMap?,val notes:List<String>)
fun inspectPhoto(p:IntArray,w:Int,spot:Spot?):Inspection{
    val h=p.size/w
    val cx=(spot?.x?:W/2).toFloat()/W
    val cy=(spot?.y?:H/2).toFloat()/H
    val radius=(sqrt(spot?.area?:.1f)*.75f).coerceIn(.17f,.55f)
    var focus=0L;var total=0L;var n=0
    var clipped=0;var blacks=0;var highY=0L
    var top=0L;var bottom=0L;var mid=0L;var outer=0
    var neutral=0;var cast=0L
    val band=max(1,h/4)
    val hist=IntArray(256)
    for(i in p.indices){
        val x=i%w;val y=i/w;val c=p[i];val v=luma(c)
        hist[v]++;total+=v
        if(v>=250){clipped++;highY+=y}
        if(v<=6)blacks++
        val dx=(x+.5f)/w-cx;val dy=(y+.5f)/h-cy
        if(spot!=null&&dx*dx+dy*dy<radius*radius*.36f){focus+=v;n++}
        if(y<band)top+=v else if(y>=h-band)bottom+=v else mid+=v
        if(y<band||y>=h-band)outer++
        val r=red(c);val g=green(c);val b=blue(c)
        if(v in 38..213&&maxOf(r,g,b)-minOf(r,g,b)<40){neutral++;cast+=r-b}
    }
    val mean=total.toFloat()/p.size
    val gap=if(n>0)(total-focus).toFloat()/max(1,p.size-n)-focus.toFloat()/n else 0f
    val centre=mid.toFloat()/max(1,p.size-outer)
    fun edge(sum:Long)=((sum.toFloat()/(band*w)-max(centre+30,155f))*.32f).coerceIn(0f,24f)
    val upper=edge(top);val lower=edge(bottom)
    val notes=mutableListOf<String>()
    if(gap>29)notes+="Dark subject · The area around the detected ${spot?.name} is dimmer than its surroundings. Try Relight or turn it toward softer light."
    if(clipped>p.size/50){
        val where=when{highY<clipped*h/3->"upper area";highY>2*clipped*h/3->"lower area";else->"image"}
        notes+="Bright detail · ${100L*clipped/p.size}% of pixels are near white in the $where. Reduce exposure on a retake. Pure white detail cannot be restored."
    }else if(max(upper,lower)>4)notes+="Bright ${if(upper>lower)"top" else "bottom"} edge · This may pull attention away. Auto softens the light there."
    if(blacks>p.size/15||mean<65)notes+="Deep shadows · Try lifting Shadows slightly. If the dark areas look noisy, add light and reshoot."
    if(mean>185&&clipped<=p.size/50)notes+="High exposure · Try lowering Exposure if you want more depth in the bright tones."
    if(neutral>p.size/8&&abs(cast)>neutral*15)notes+="Possible ${if(cast>0)"warm" else "cool"} cast · Check a white or grey object before adjusting Warmth."
    val spread=hist.indices.sumOf{hist[it]*(it-mean).toDouble().pow(2)}/p.size
    if(spread<625&&mean in 65f..185f)notes+="Low contrast · Most tones are close together. Add contrast if you want more separation."
    val lift=((gap-18)*.46f).coerceIn(0f,36f)
    val map=if(lift+upper+lower>0)LightMap(cx,cy,if(n>0)radius else .36f,lift,-lift*.28f,-upper,-lower,if(n>0)focus.toFloat()/n else 128f) else null
    return Inspection(map,notes.take(3))
}

data class Knot(val x:Float,val y:Float)
typealias Channels=List<List<Knot>>
fun Channels.savePoints()=joinToString("/"){line->line.joinToString(","){"${it.x},${it.y}"}}
fun readPoints(raw:String?):Channels{
    if(raw.isNullOrEmpty())return emptyList()
    return raw.split("/").map{line->
        if(line.isBlank())emptyList() else line.split(",").chunked(2).map{Knot(it[0].toFloat(),it[1].toFloat())}
    }
}
fun Grade.withCurve(channel:Int,points:List<Knot>):Grade{
    val start=if(channel==0)10 else 52+(channel-1)*3
    val list=List(4){if(it==channel)points else curves.getOrNull(it).orEmpty()}
    return copy(v=v.mapIndexed{i,n->if(i in start..start+2)0 else n},curves=if(list.all{it.isEmpty()})emptyList() else list)
}
// Harmonic mean tangents keep the cubic within the end values of each segment.
class ToneSpline(g:Grade,channel:Int){
    private val start=if(channel==0)10 else 52+3*(channel-1)
    val points=g.curves.getOrNull(channel)?.takeIf{it.size>=2}?:List(5){i->
        Knot(i*.25f,i*.25f+if(i in 1..3)g[start+i-1]*.38f/255 else 0f)
    }
    private val identity=points.all{it.x==it.y}
    private fun slope(i:Int)=(points[i+1].y-points[i].y)/(points[i+1].x-points[i].x)
    private val tangent=FloatArray(points.size){i->
        if(i==0)slope(0) else if(i==points.lastIndex)slope(i-1) else {
            val a=slope(i-1);val b=slope(i)
            if(a*b<=0)0f else 2*a*b/(a+b)
        }
    }
    fun left(i:Int)=points[i].y+tangent[i]*(points[i+1].x-points[i].x)/3
    fun right(i:Int)=points[i+1].y-tangent[i+1]*(points[i+1].x-points[i].x)/3
    fun at(x:Float):Float{
        if(identity)return x
        var k=0
        while(k<points.lastIndex-1&&x>points[k+1].x)k++
        val t=((x-points[k].x)/(points[k+1].x-points[k].x)).coerceIn(0f,1f);val s=1-t
        return (s*s*s*points[k].y+3*s*s*t*left(k)+3*s*t*t*right(k)+t*t*t*points[k+1].y).coerceIn(0f,1f)
    }
}
// Penalise new clipping and implausible changes in the NIMA shortlist.
fun defectCost(p:IntArray):Float{
    var clipped=0;var black=0;var sum=0L;var squares=0L
    for(c in p){
        val y=luma(c);sum+=y;squares+=y*y
        if(y<5)black++
        if(y>250||maxOf(red(c),green(c),blue(c))==255)clipped++
    }
    val m=sum.toFloat()/p.size
    val spread=sqrt(max(0f,squares.toFloat()/p.size-m*m))
    return (black*1.1f+clipped*1.6f)/p.size+max(0f,abs(m-124)-55)*.004f+max(0f,34-spread)*.004f
}

data class Framing(val aspect:Float=0f,val rotation:Float=0f,val vertical:Float=0f,val horizontal:Float=0f,val zoom:Float=1f,val x:Float=.5f,val y:Float=.5f)
data class Dab(val x:Float,val y:Float,val radius:Float)

// Image-space coordinates survive preview resizing and strip-based JPEG export.
data class Mask(val kind:Int=0,val cx:Float=.5f,val cy:Float=.5f,
    val rx:Int=32,val ry:Int=18,val angle:Int=0,val feather:Int=65,
    val exposure:Int=40,val warmth:Int=0,val saturation:Int=0,val inverse:Boolean=false,
    val strokes:List<Dab> = emptyList(),val edits:List<Int> = emptyList(),
    val selection:String="",val enabled:Boolean=true,val opacity:Int=100,
    val curves:Channels = emptyList(),val name:String="",val projection:List<Float> = emptyList()){
    fun local()=if(edits.size==labels.size)Grade(edits,curves=curves) else Grade()
        .adjusted(0,exposure/2).adjusted(6,warmth).adjusted(9,saturation)
    fun encode()=listOf(kind,cx,cy,rx,ry,angle,feather,exposure,warmth,saturation,if(inverse)1 else 0)
        .joinToString(",")+strokes.joinToString(""){",${it.x},${it.y},${it.radius}"}+"~"+edits.joinToString(",")+"~"+selection+"~"+(if(enabled)1 else 0)+"~"+opacity+
        "~"+curves.savePoints()+"~"+name.map{it.code}.joinToString(",")+"~"+projection.joinToString(",")
    companion object{
        fun decode(text:String):Mask{
            val parts=text.split("~")
            val v=parts[0].split(",").map{it.toFloat()}
            val values=parts.getOrNull(1).orEmpty().split(",").filter{it.isNotEmpty()}.map{it.toInt()}
            fun n(i:Int)=v[i].toInt()
            return Mask(n(0),v[1],v[2],n(3),n(4),n(5),n(6),n(7),n(8),n(9),n(10)==1,
                v.drop(11).chunked(3).map{Dab(it[0],it[1],it[2])},values,
                parts.getOrNull(2).orEmpty(),parts.getOrNull(3)!="0",parts.getOrNull(4)?.toIntOrNull()?.coerceIn(0,100)?:100,
                readPoints(parts.getOrNull(5)),parts.getOrNull(6).orEmpty().split(",").filter{it.isNotEmpty()}.map{it.toInt().toChar()}.joinToString(""),
                parts.getOrNull(7).orEmpty().split(",").filter{it.isNotEmpty()}.map{it.toFloat()})
        }
    }
}

class Coverage(val m:Mask,ratio:Float,previous:Coverage?=null){
    private val project=m.projection.toFloatArray()
    private val aspect=project.getOrNull(9)?:ratio
    private val cs=cos(m.angle*PI/180).toFloat()
    private val sn=sin(m.angle*PI/180).toFloat()
    val gain=2f.pow(m.exposure/100f)-1f
    private fun smooth(a:Float):Float{
        val t=a.coerceIn(0f,1f)
        return t*t*(3-2*t)
    }
    private val size=if(m.kind==3)160 else 384
    private val map:FloatArray?=if(m.kind<2)null else FloatArray(size*size).also{grid->
        if(m.kind==3){
            for(i in grid.indices){
                val nibble=m.selection.getOrNull(i/4)?.digitToIntOrNull(16)?:0
                if(nibble and (1 shl (i%4))!=0)grid[i]=1f
            }
            repeat(m.feather/10){
                val src=grid.copyOf()
                for(y in 1 until size-1)for(x in 1 until size-1){
                    val i=y*size+x
                    grid[i]=(src[i]*2+src[i-1]+src[i+1]+src[i-size]+src[i+size])/6
                }
            }
            return@also
        }
        val count=previous?.m?.strokes?.size?:0
        val append=previous?.map!=null&&previous.m.feather==m.feather&&previous.aspect==aspect&&
            m.strokes.size>=count&&m.strokes.subList(0,count)==previous.m.strokes
        if(append)previous!!.map!!.copyInto(grid)
        for(index in (if(append)count else 0) until m.strokes.size){
            val d=m.strokes[index]
            val x=d.x*(size-1);val y=d.y*(size-1)
            val r=abs(d.radius)*size;val h=r*aspect
            for(j in max(0,(y-h).toInt())..min(size-1,(y+h).toInt())){
                for(i in max(0,(x-r).toInt())..min(size-1,(x+r).toInt())){
                    val u=(x-i)/r;val v=(y-j)/h
                    val a=smooth((1-sqrt(u*u+v*v))*100/max(1,m.feather))
                    val k=j*size+i
                    grid[k]=if(d.radius<0)grid[k]*(1-a) else max(grid[k],a)
                }
            }
        }
    }
    fun at(u0:Float,v0:Float):Float{
        var x=u0;var y=v0
        if(project.size==10){
            val z=project[6]*u0+project[7]*v0+project[8]
            x=(project[0]*u0+project[1]*v0+project[2])/z
            y=(project[3]*u0+project[4]*v0+project[5])/z
            if(map!=null&&(x !in 0f..1f||y !in 0f..1f))return if(m.inverse)1f else 0f
        }
        val alpha=if(map!=null){
            val u=x*(size-1);val v=y*(size-1)
            val i=u.toInt().coerceIn(0,size-2);val j=v.toInt().coerceIn(0,size-2)
            val k=j*size+i;val a=u-i;val b=v-j
            (map[k]*(1-a)+map[k+1]*a)*(1-b)+(map[k+size]*(1-a)+map[k+size+1]*a)*b
        }else{
            val dx=(x-m.cx)*aspect*100;val dy=(y-m.cy)*100
            val v=(dy*cs-dx*sn)/m.ry
            if(m.kind==1)smooth(.5f+v*.5f) else{
                val u=(dx*cs+dy*sn)/(m.rx*aspect)
                smooth((1-sqrt(u*u+v*v))*100/max(1,m.feather))
            }
        }
        return if(m.inverse)1-alpha else alpha
    }
}

// Connected colour selection on a bounded thumbnail. Persist the selection so
// later changes to the underlying photo cannot shift the mask.
fun objectRegion(rgb:IntArray,x:Float,y:Float,tolerance:Int):String{
    val side=160
    require(rgb.size==side*side)
    val seed=(y*side).toInt().coerceIn(0,159)*side+(x*side).toInt().coerceIn(0,159)
    val sample=rgb[seed]
    val bits=IntArray(rgb.size/4)
    val visited=BooleanArray(rgb.size)
    val queue=IntArray(rgb.size)
    var head=0;var tail=0
    fun add(i:Int){
        if(visited[i])return
        visited[i]=true
        val c=rgb[i]
        val r=red(c)-red(sample);val g=green(c)-green(sample);val b=blue(c)-blue(sample)
        if(r*r+g*g+b*b>3*tolerance*tolerance)return
        bits[i/4]=bits[i/4] or (1 shl (i%4))
        queue[tail++]=i
    }
    add(seed)
    while(head<tail){
        val i=queue[head++]
        if(i%side>0)add(i-1)
        if(i%side<side-1)add(i+1)
        if(i>=side)add(i-side)
        if(i<rgb.size-side)add(i+side)
    }
    return buildString{for(v in bits)append("0123456789abcdef"[v])}
}
