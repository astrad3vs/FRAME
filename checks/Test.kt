import studio.frame.*
import kotlin.math.*
fun scene(x:Int,y:Int):IntArray=IntArray(W*H){
    val dx=it%W-x;val dy=it/W-y
    when{
        dx*dx+dy*dy<69 ->if((dx+dy)%3==0)0x326939 else 0x2b5434
        abs(dx)<2&&dy in 4..14->0x664632
        else->0xcbe9fd
    }
}
fun main(){
    var passes=0
    fun verify(test:Boolean,name:String){
        check(test){name};passes++;println("PASS $name")
    }
    val d=Director()
    val plain=IntArray(W*H){0x888888}
    verify(d.process(plain).point==null,"Ignore blank wall")
    val tree=scene(20,32)
    verify(d.process(tree).point==null,"No one-frame suggestion")
    val t=d.process(tree).point!!
    verify(abs(t.x-20)<7&&abs(t.y-32)<7,"Detect corner tree silhouette")
    repeat(4){i->
        val x=30+i*10;val y=44+i*12
        val s=d.process(scene(x,y))
        verify(s.point!=null&&abs(s.point.x-x)<=6&&abs(s.point.y-y)<=6&&!s.ready,"Pan $i without premature zoom")
    }
    val centre=scene(60,80)
    repeat(3){verify(!d.process(centre).ready,"Require steady hold $it")}
    verify(d.process(centre).ready,"Acquire centre lock")
    repeat(2){d.process(plain)}
    verify(d.process(plain).lost,"Drop missing subject")
    val tap=Spot(15,19)
    verify(d.process(tree,tap=tap).point==tap,"Tap overrides suggestion")
    val f=Director()
    val face=Spot(85,50,true)
    f.process(tree,face);verify(f.process(tree,face).point==face,"Face before contrast")
    verify(gentleZoom(2f,3f)==1f,"Skip zoom for low resolution")
    verify(gentleZoom(12f,6f)==1.45f,"Cap automatic zoom")
    verify(gentleZoom(12f,1.2f)==1.2f,"Respect camera limit")
    fun grade(c:Int)=analyse(IntArray(144){c},12).grade
    verify(grade(0x242424)[0]>0,"Lift dark image")
    verify(grade(0xffffff)[0]<0,"Tame bright image")
    verify(grade(0x908070)[6]<0,"Correct warm cast")
    verify(grade(0x708090)[6]>0,"Correct cool cast")
    verify(grade(0xff0000)[9]<0,"Reduce strong saturation")
    verify(grade(0x777777)[1]>0,"Lift flat contrast")
    val palette=IntArray(120*160){(it*470303) or -16777216}
    val neutral=Develop(Grade()).render(palette,W,H,0,0,H)
    verify(neutral.contentEquals(palette),"Zero grade preserves every byte")
    for(v in listOf(220,240,254)){
        val mirrored=IntArray(W*H){
            val x=it%W;val y=it/W
            when{
                x in 75..108 && y in 18..58 && x !in 90..92 && y !in 35..37->v*65793
                x in 17..104&&y in 11..151->if(x in 59..61)0x2e2419 else 0x6c4738
                else->0x867a6f
            }
        }
        val model=Director()
        model.process(mirrored)
        val a=model.process(mirrored).point
        println("Reflection $v -> $a")
        verify(a==null||a.x !in 62..119||a.y !in 5..71,"Avoid simulated mirror $v")
        val manual=Spot(84,28)
        verify(model.process(mirrored,tap=manual).point==manual,"Deliberate override $v")
        val objects=listOf(Spot(83,29,false,"tv",.95f,.06f),Spot(36,80,false,"chair",.7f,.2f))
        val m=Director();m.process(mirrored,objects=objects)
        verify(m.process(mirrored,objects=objects).point?.name=="chair","Reject high confidence glare box $v")
    }
    val backlit=IntArray(W*H){if(it%W in 40..80&&it/W in 60..100)0x303030 else 0xf3f3f3}
    verify(analyse(backlit,W,Spot(60,80)).grade[3]>analyse(backlit,W).grade[3],"Prioritize dark subject")
    val saturated=Develop(Grade().adjusted(9,-100)).render(palette,W,H,0,0,H)
    verify(saturated.all{red(it)==green(it)&&red(it)==blue(it)},"Desaturate")
    val all=Grade(labels.indices.map{maximum(it)})
    val processed=Develop(all).render(palette,W,H,0,0,H)
    val end=Develop(all).render(palette.copyOfRange(93*W,W*H),W,H,96,3,64)
    verify(end.contentEquals(processed.copyOfRange(96*W,W*H)),"Strip rendering has no seams")
    for(i in labels.indices){
        var g=Grade().adjusted(i,maximum(i))
        if(i==13)g=g.adjusted(14,80)
        if(i==15)g=g.adjusted(16,80)
        if(i==17)g=g.adjusted(14,70).adjusted(13,220)
        val control=Develop(g.adjusted(i,0)).render(palette,W,H,0,0,H)
        val result=Develop(g).render(palette,W,H,0,0,H)
        verify(!result.contentEquals(control),"Adjustment $i "+labels[i])
    }
    println("$passes checks passed")
}
