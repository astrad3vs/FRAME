package studio.frame

import kotlin.math.*

// Piecewise linear RGB regression. Four illumination bands, two chroma anchors,
// nine tone knots. Training and validation use separate spatial blocks.
private val knots=floatArrayOf(7.755f,18.957f,20.445f,11.034f,20.721f,22.027f,10.484f,19.500f,21.262f,19.395f,24.026f,25.228f,17.962f,23.614f,24.570f,16.515f,23.293f,24.466f,24.690f,27.928f,27.727f,61.464f,52.297f,47.343f,110.955f,87.689f,77.354f,
10.826f,19.955f,19.248f,11.428f,20.321f,21.167f,14.763f,22.572f,23.098f,12.484f,21.161f,21.614f,12.011f,20.373f,21.118f,15.762f,21.717f,21.125f,13.669f,17.794f,17.517f,8.614f,11.684f,12.518f,4.315f,6.223f,8.130f,
24.669f,35.210f,35.291f,62.284f,60.936f,56.930f,92.988f,82.334f,76.623f,79.393f,67.096f,62.557f,133.960f,113.476f,107.725f,195.479f,173.008f,167.435f,238.218f,217.454f,212.758f,264.622f,248.312f,245.326f,288.392f,279.342f,279.215f,
-59.007f,-36.386f,-26.572f,-28.992f,-12.051f,-8.919f,8.852f,16.763f,9.996f,50.844f,47.510f,27.243f,82.752f,67.985f,32.099f,109.899f,84.552f,34.823f,127.086f,92.791f,34.348f,141.451f,99.779f,35.212f,155.449f,106.656f,36.308f,
10.585f,16.076f,17.125f,51.674f,43.576f,38.492f,90.871f,70.951f,61.687f,120.777f,89.529f,77.869f,154.072f,110.811f,94.271f,183.696f,138.781f,119.766f,214.918f,173.518f,154.470f,239.303f,203.148f,186.330f,259.869f,235.843f,226.145f,
22.099f,32.917f,23.293f,39.099f,38.856f,21.156f,59.568f,48.846f,23.395f,87.003f,66.846f,32.425f,116.542f,87.132f,41.358f,145.424f,106.278f,44.515f,173.026f,119.978f,43.645f,199.994f,130.869f,44.639f,226.590f,141.411f,46.322f,
8.896f,4.223f,0.869f,60.124f,37.640f,30.043f,110.694f,71.459f,59.764f,157.337f,110.209f,95.447f,193.457f,149.393f,135.527f,218.684f,183.684f,173.186f,237.253f,213.508f,207.127f,247.796f,235.953f,233.912f,253.282f,256.483f,261.240f,
16.187f,23.850f,13.058f,47.300f,39.805f,18.345f,78.640f,56.248f,24.018f,112.848f,76.987f,31.929f,143.639f,99.814f,43.043f,174.627f,126.301f,60.026f,205.990f,156.986f,87.536f,234.619f,186.791f,118.982f,262.237f,215.986f,150.659f)
private fun smooth(v:Float):Float{
    val a=v.coerceIn(0f,1f)
    return a*a*(3-2*a)
}
private val tables=FloatArray(8*256*3){i->
    val l=i/3%256
    val k=(i/768*9+l/32)*3+i%3
    knots[k]+(knots[k+3]-knots[k])*(l%32)/32f
}
fun woodlandAmount(p:IntArray,w:Int,person:Boolean):Int{
    if(person||w<=0||p.size<w*8)return 0
    var leaf=0;var light=0;var high=0;var dark=0
    // Require a lighter, fairly neutral path below a shaded canopy.
    var path=0;var neutral=0;var pathSum=0L;var shadeSum=0L;var shade=0
    val h=p.size/w
    var sum=0L;var square=0L
    for((i,c) in p.withIndex()){
        val y=luma(c);sum+=y;square+=y*y
        val u=i%w;val v=i/w
        if(v>=h*65/100&&u in w*31/100..w*69/100){
            path++;pathSum+=y
            if(maxOf(red(c),green(c),blue(c))-minOf(red(c),green(c),blue(c))<30)neutral++
        }
        if(v in h*35/100..h*62/100&&(u<w/4||u>=3*w/4)){shade++;shadeSum+=y}
        if(y<44)dark++
        if(y>148)light++
        if(y>249)high++
        if(i<p.size*3/4&&green(c)>red(c)+1&&green(c)>blue(c)+12)leaf++
    }
    val n=p.size.toFloat();val mean=sum/n
    val sd=sqrt(max(0f,square/n-mean*mean))
    if(path==0||shade==0)return 0
    val separation=pathSum.toFloat()/path-shadeSum.toFloat()/shade
    val confidence=smooth((neutral.toFloat()/path-.45f)/.32f)*smooth((separation-10f)/32f)*smooth((leaf/n-.09f)/.17f)*smooth((sd-27f)/16f)*
        smooth((light/n-.016f)/.05f)*smooth((dark/n-.045f)/.16f)*
        smooth((mean-39f)/29f)*smooth((164f-mean)/49f)*smooth((.14f-high/n)/.11f)
    return if(confidence<.42f)0 else (confidence*96).roundToInt()
}
class Woodland(p:IntArray,w:Int){
    private val field=FloatArray(192)
    init{
        val h=p.size/w;val counts=IntArray(192)
        for(i in p.indices){
            val j=i/w*16/h*12+i%w*12/w
            field[j]+=luma(p[i]).toFloat();counts[j]++
        }
        for(i in field.indices)field[i]/=max(1,counts[i]).toFloat()
    }
    fun band(u:Float,v:Float):Float{
        val x=(u*12-.5f).coerceIn(0f,11f);val y=(v*16-.5f).coerceIn(0f,15f)
        val i=min(10,x.toInt());val j=min(14,y.toInt());val k=j*12+i
        val a=field[k]+(x-i)*(field[k+1]-field[k])
        val b=field[k+12]+(x-i)*(field[k+13]-field[k+12])
        val local=smooth((a+(b-a)*(y-j)-36)/101)
        val dx=(u-.59f)/.51f;val dy=(v-.425f)/.54f
        return 3*(.48f*smooth(1-dx*dx-dy*dy)+.58f*local-.64f*smooth((v-.56f)*3.6f)).coerceIn(0f,1f)
    }
    fun predict(l:Int,c:Int,green:Float,band:Float):Float{
        val j=min(2,band.toInt());val i=j*1536+l*3+c
        val a=tables[i]+green*(tables[i+768]-tables[i])
        val b=tables[i+1536]+green*(tables[i+2304]-tables[i+1536])
        return (a+(band-j)*(b-a)).coerceIn(5f,249f)
    }
}
