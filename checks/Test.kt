import kotlin.math.abs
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
    check(zoomStops(1f,1f).isEmpty())
    check(zoomStops(.5f,30f)==listOf(.5f,2f,4f,8f,30f))
    for(low in listOf(.5f,.67f,1f))for(high in listOf(1f,1.2f,2f,3f,4f,8f,10f,100f)){
        val keys=zoomStops(low,high)
        check(keys.all{it in low..high} && keys==keys.distinct().sorted())
        if(high>1)check(keys.last()==high)
    }
    var passes=0
    fun verify(test:Boolean,name:String){
        check(test){name};passes++;println("PASS $name")
    }
    verify(assess(IntArray(144*192){0x808080},144)==Fault.CLEAN,"Ignore uniform surfaces")
    val noisy=IntArray(144*192){(90+kotlin.random.Random(it).nextInt(70))*0x010101}
    verify(assess(noisy,144)==Fault.GRAIN,"Flag noise")
    val soft=IntArray(144*192){(120+70*sin((it%144)*.12)).toInt()*0x010101}
    verify(assess(soft,144)==Fault.SOFT,"Flag blurred gradient")
    val clean=Grade().adjusted(18,22).protect(Fault.GRAIN)
    verify(clean[18]==0&&clean[19]<0,"Keep noise out of sharpening")
    val match=matchReference(Grade(),listOf(95,60,50,2,100),listOf(150,40,90,45,0))
    verify(match[0]>0&&match[1]<0&&match[6]==12&&match[8]==12,"Bound portrait reference transfer")
    val notes=critique(Fault.VEIL,listOf("Low contrast · Already covered"),Spot(10,75,false,"bird",.8f,.1f))
    verify(notes.size==2&&notes.last().contains("bird"),"Avoid repeated critique")
    verify(retakeCue("Soft edges")==Fault.SOFT.cue,"Retake guidance")
    val steady=SteadyWindow()
    steady.reset(1f)
    steady.sample(1000000000L,.06f,.03f,1f,26f)
    steady.sample(1010000000L,.06f,.03f,1f,26f)
    verify(steady.x==0f&&steady.y==0f&&steady.scale==1f,"unzoomed full image")
    fun response(z:Float):Float{
        steady.reset(z)
        for(i in 0..20)steady.sample(1000000000L+i*10000000L,.01f,.03f,z,26f)
        return steady.x
    }
    val mid=response(3f)
    val high=response(10f)
    verify(high>mid&&mid>0f,"more correction under high zoom")
    repeat(100){steady.sample(1210000000L+it*10000000L,.5f,.5f,10f,26f)}
    verify(abs(steady.x)<.0001f&&abs(steady.y)<.0001f,"pan recentres without fighting camera")
    for(z in listOf(2f,5f,10f,30f,100f)){
        steady.reset(z)
        repeat(500){
            steady.sample(1000000000L+it*10000000L,.1f*sin(it*.1f),.13f*cos(it*.2f),z,26f)
            check(max(abs(steady.x),abs(steady.y))<=(1-steady.scale)/2)
        }
    }
    verify(steady.scale>=.86f,"bounded stabilizer crop")
    verify(Grade().forMode("Master")==Grade()&&Grade().forMode("Portrait")!=Grade().forMode("Landscape"),"mode recipe separation")
    val swatches=IntArray(64*64){0xff000000.toInt() or ((it%64*4) shl 16) or ((it/64*4) shl 8) or (it%199)}
    val outputs=listOf("Photo","Portrait","Landscape","Street","Macro","Night","Light trails").map{
        Develop(Grade().forMode(it)).render(swatches.clone(),64,64,0,0,64)
    }
    verify(outputs.distinctBy{it.contentHashCode()}.size==7,"Rendered modes produce distinct pixels")
    verify(outputs.drop(1).all{result->result.indices.count{result[it]!=outputs[0][it]}>3000},"Mode grades affect the image")
    val flat=IntArray(432){0x686868}
    verify(!sceneChanged(flat,IntArray(432){0x707070}),"Scout keeps slight exposure changes")
    verify(sceneChanged(flat,IntArray(432){0xffffff}),"Scout rejects old scene")
    verify(!sceneChanged(flat,flat.copyOf().also{it[10]=0}),"Scout ignores local movement")
    verify(temperatureGains(4200).first<temperatureGains(5200).first && temperatureGains(4200).second>temperatureGains(5200).second,"Kelvin direction")
    verify((2500..9000 step 100).all{val g=temperatureGains(it);g.first in 1f..4f && g.second in 1f..4f},"Bounded colour gains")
    val ellipse=Mask(exposure=100)
    val pen=Mask(kind=2,strokes=listOf(Dab(.5f,.5f,.1f)))
    val linear=Mask(kind=1)
    for(m in listOf(ellipse,pen,linear))verify(Mask.decode(m.encode())==m,"Mask encoding ${m.kind}")
    val falloff=Coverage(pen,.75f)
    verify(falloff.at(.5f,.5f)>.99f&&falloff.at(.25f,.5f)==0f,"Feathered stroke")
    verify(Coverage(linear,1f).at(.5f,.9f)==1f&&Coverage(linear.copy(inverse=true),1f).at(.5f,.9f)==0f,"Linear inversion")
    val processor=Develop(Grade(masks=listOf(ellipse)))
    val sample16=IntArray(10000){0xff404040.toInt()}
    val whole=processor.render(sample16,100,100,0,0,100)
    verify(red(whole[5050])==128&&red(whole[0])==64,"Local exposure")
    verify((processor.render(sample16,100,100,0,0,50)+processor.render(sample16,100,100,50,50,50)).contentEquals(whole),"Export strip continuity")

    val knots=listOf(Knot(0f,0f),Knot(.1f,.04f),Knot(.27f,.19f),Knot(.42f,.25f),Knot(.55f,.75f),Knot(.93f,.97f),Knot(1f,1f))
    val customCurve=Grade().withCurve(0,knots)
    val spline=ToneSpline(customCurve,0)
    verify(knots.all{abs(spline.at(it.x)-it.y)<.00001f},"Variable curve follows all points")
    verify(readPoints(customCurve.curves.savePoints())==customCurve.curves,"Curve storage")
    verify(labels.distinct().size==labels.size,"Distinct instrument names")
    val source17=IntArray(120*160){0xff303030.toInt()+it%77*0x010101}
    val global17=Grade().adjusted(19,65).adjusted(6,8)
    val part=Mask(edits=Grade().adjusted(18,37).adjusted(19,-77).v,curves=customCurve.curves)
    val combined=global17.copy(masks=listOf(part))
    val base17=Develop(global17).render(source17,120,160,0,0,160)
    val full17=Develop(combined).render(source17,120,160,0,0,160)
    verify(full17[0]==base17[0]&&full17[80*120+60]!=base17[80*120+60],"Local curve only changes selected area")
    val dev17=Develop(combined)
    verify((dev17.render(source17,120,160,0,0,80)+dev17.render(source17.copyOfRange(74*120,160*120),120,160,80,6,80)).contentEquals(full17),"Local detail strip continuity")
    verify(Develop(global17.copy(masks=listOf(part.copy(enabled=false)))).render(source17,120,160,0,0,160).contentEquals(base17),"Hidden layer bypass")
    val bright=IntArray(160*160){if(it%160 in 61..99||it%160<10)0xffffff else 0}
    val pick=Mask(kind=3,selection=objectRegion(bright,.5f,.5f,30))
    val region=Coverage(pick,1f)
    verify(region.at(.5f,.5f)>.99f&&region.at(.03f,.5f)==0f,"Separate disconnected objects")
    verify(Coverage(pen.copy(strokes=pen.strokes+Dab(.5f,.5f,-.08f)),1f).at(.5f,.5f)<.01f,"Erase brush")
    verify(Mask.decode(part.copy(name="Moon|;~").encode())==part.copy(name="Moon|;~"),"Mask storage with separators")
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
        val panPoint=s.point
        verify(panPoint!=null&&abs(panPoint.x-x)<=6&&abs(panPoint.y-y)<=6&&!s.ready,"Pan $i without premature zoom")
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
    for(k in 0..3){
        val curve=ToneSpline(Grade().adjusted(if(k==0)11 else 53+3*(k-1),85),k)
        verify(abs(curve.at(.5f)-(.5f+85*.38f/255))<.0001f,"Curve passes through handle $k")
        verify(abs(curve.at(.375f)-(curve.at(.25f)+curve.at(.5f))/2)>.001f,"Cubic bend $k")
        verify((0..1000).all{curve.at(it/1000f) in 0f..1f},"Bounded curve $k")
    }
    verify(defectCost(intArrayOf(0xffffff))>defectCost(intArrayOf(0x888888)),"Penalize clipping")
    val all=Grade(labels.indices.map{maximum(it)})
    val processed=Develop(all).render(palette,W,H,0,0,H)
    val end=Develop(all).render(palette.copyOfRange(93*W,W*H),W,H,96,3,64)
    verify(end.contentEquals(processed.copyOfRange(96*W,W*H)),"Strip rendering has no seams")
    for(i in labels.indices){
        var g=Grade().adjusted(i,maximum(i))
        if(i==13)g=g.adjusted(14,80)
        if(i==15)g=g.adjusted(16,80)
        if(i==46)g=g.adjusted(47,80)
        if(i==51)g=g.adjusted(14,85)
        if(i==17)g=g.adjusted(14,70).adjusted(13,220)
        val control=Develop(g.adjusted(i,0)).render(palette,W,H,0,0,H)
        val result=Develop(g).render(palette,W,H,0,0,H)
        verify(!result.contentEquals(control),"Adjustment $i "+labels[i])
    }
    val still=Director()
    val initial=still.process(tree,tap=Spot(20,32)).point
    verify((0..125).all{still.process(scene(20+it%3-1,32)).point==initial},"Stationary lock rejects jitter for 126 frames")
    verify(!still.process(plain).lost&&!still.process(plain).lost,"Two missed frames keep the lock")
    verify(still.process(plain).lost&&still.process(centre).lost,"No jumping to a new subject after loss")
    verify(still.process(centre,tap=Spot(60,80)).point==Spot(60,80),"Reacquire by explicit tap")
    val m=Director()
    val choices=listOf(Spot(20,30,false,"bottle",.83f,.1f),Spot(96,100,false,"book",.72f,.1f))
    fun pick()=m.process(plain,objects=choices){if(it.name=="book")6.5f else 4.6f}
    pick()
    verify(pick().point==choices[1],"Aesthetic score can change object choice")
    verify(framingZoom(5.8f,5.2f,1.4f)==1f,"Avoid lower-rated crop")
    verify(framingZoom(5.1f,5.6f,1.35f)==1.35f,"Choose higher-rated crop within limit")
    val base=Grade()
    val ramp22=IntArray(900){(it%3+1)*0x404040 or (255 shl 24)}
    fun grade22(p:IntArray)=printGrade(p,analyse(p,30).grade,false)
    val mono22=grade22(ramp22)
    verify(Develop(mono22).render(ramp22,30,30,0,0,30).all{red(it)==green(it)&&green(it)==blue(it)},"Auto keeps monochrome neutral")
    verify(grade22(ramp22.map{it+0x080000-8}.toIntArray())[6]<0,"Warm cast correction")
    verify(grade22(ramp22.map{it+0x000900}.toIntArray())[7]>0,"Green cast correction")
    verify(grade22(IntArray(900){if(it%4==0)0xfffafafa.toInt() else 0xff181818.toInt()})[0]<=0,"Protect bright sky over shadows")
    verify((1..255).all{val c=ToneSpline(mono22,0);c.at(it/255f)>c.at((it-1)/255f)},"Print curve is monotone")
    verify(mono22.balanceFilm(2,90).v.drop(52).any{it!=0},"Film gray patch compensation")
    verify(mono22.balanceFilm(2,0).v==mono22.v,"Film off leaves channels intact")
    verify(mono22.autoAmount(0).curves.flatten().all{it.x==it.y},"Auto strength resets curve")
    val opts=alternatives(base)
    verify(opts.distinct().size==4,"Four distinct auto candidates")
    verify(chooseGrade(opts,listOf(5f,5.01f,4f,4f))==base,"Ignore tiny grading differences")
    verify(chooseGrade(opts,listOf(5f,5.1f,5.3f,5.2f))==opts[2],"Choose best ranked grade")
    val taste=Taste("")
    val descriptor=describe(plain,false)
    verify(taste.predict(descriptor,base)==base,"Empty history has no effect")
    repeat(60){taste.learn(descriptor,base,base.adjusted(6,40).adjusted(1,-35))}
    val restored=Taste(taste.serialize())
    verify(restored.count==48,"Learning history capped and restored")
    val personal=restored.predict(descriptor,base)
    verify(personal[6] in 1..28&&personal[1] in -28..-1,"Remember bounded corrections")
    verify(restored.predict(describe(IntArray(256){0x111111},true),base)[6]<personal[6],"Learned edits depend on scene")
    verify(restored.predict(descriptor,base.adjusted(6,95))[6]==100,"Personalization respects slider limits")
    verify(Taste("invalid").predict(descriptor,base)==base,"Invalid history fallback")
    fun paint(g:Grade)=Develop(g).render(palette,W,H,0,0,H)
    for(i in 1 until stocks.size){
        verify(!paint(Grade(stock=i)).contentEquals(palette),"Camera look $i")
        verify(paint(Grade(stock=i,mix=0)).contentEquals(palette),"Zero strength $i")
    }
    val lights23=IntArray(W*H){if(it/W==96&&it%W in 35..70)-1 else 0xff171717.toInt()}
    val ember23=Develop(Grade(stock=5,mix=100))
    val full23=ember23.render(lights23,W,H,0,0,H)
    val strips23=ember23.render(lights23,W,H,0,0,96)+ember23.render(lights23.copyOfRange(90*W,W*H),W,H,96,6,H-96)
    verify(strips23.contentEquals(full23),"Halation across export strips")
    verify(red(full23[95*W+50])>red(full23[90*W+50]),"Ember glows near bright edges")
    verify(paint(Grade(stock=4,mix=100)).all{red(it)==blue(it)&&blue(it)==green(it)},"Silver monochrome")
    val spotLight=paint(Grade(power=70))
    verify(spotLight[0]==palette[0]&&spotLight[80*W+60]!=palette[80*W+60],"Selective relighting")
    verify(Grade(stock=2).adjusted(6,5).stock==2,"Look retained under manual edit")
    verify(Scout.choose(IntArray(W*H){0xffffff})==null,"Scout rejects entirely clipped frame")
    verify(Scout.choose(plain,Spot(10,72,false,"bird",.9f,.25f))==null,"Scout keeps full image for tight crop")
    verify(Scout.choose(plain,Spot(17,70,false,"bird",.9f,.06f))!!.left<=9,"Scout protects edge subject")
    verify(restored.predict(descriptor.take(4)+100,base)==base,"Separate portrait preferences")
    val neutralScout=Scout.choose(plain)!!
    verify(neutralScout.left==18&&neutralScout.top==24,"Scout centres tied candidates")
    var calls=0
    val chosen=Scout.choose(palette){calls++;if(it.left==18&&it.top==24)7f else 4f}
    verify(calls==3&&chosen?.left==18&&chosen.top==24,"Finalist comparison includes centre")
    verify(Scout.choose(tree)==Scout.choose(tree),"Repeatable neural inference")
    println("$passes checks passed")
}
