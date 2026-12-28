import studio.frame.*
import java.io.*
import kotlin.math.*
fun main(args:Array<String>){
    val input=File(args[0],"pixels.bin").readBytes()
    val target=DataInputStream(File(args[0],"expected.bin").inputStream())
    var diff=0f
    for(k in 0 until 200){
        val pixels=IntArray(W*H){i->
            val j=(k*W*H+i)*3
            ((input[j].toInt() and 255) shl 16) or ((input[j+1].toInt() and 255) shl 8) or (input[j+2].toInt() and 255)
        }
        for(y in 0..48 step 24)for(x in 0..36 step 18){
            diff=max(diff,abs(Scout.rate(pixels,x,y)-target.readFloat()))
        }
    }
    println("Maximum error on 1800 crops: $diff")
    check(diff<.0001f)
}
