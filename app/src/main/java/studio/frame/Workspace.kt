package studio.frame

import android.graphics.*
import android.view.*
import android.widget.*
import android.app.Dialog
import android.content.Context
import kotlin.math.*

fun frameGeometry(width:Int,height:Int,f:Framing):Triple<Int,Int,Matrix>{
    val w=width.toFloat();val h=height.toFloat()
    val r=if(f.aspect==0f)w/h else f.aspect
    val cw=min(w,h*r)/f.zoom;val ch=cw/r
    val a=f.rotation*PI/180
    val c=cos(a).toFloat();val s=sin(a).toFloat()
    val points=floatArrayOf(-1f,-1f,1f,-1f,1f,1f,-1f,1f)
    for(i in 0..6 step 2){
        val x=points[i];val y=points[i+1]
        val u=x*cw*.5f*(1+y*f.vertical);val v=y*ch*.5f*(1+x*f.horizontal)
        points[i]=c*u-s*v;points[i+1]=s*u+c*v
    }
    val mx=(0..6 step 2).maxOf{abs(points[it])}
    val my=(0..6 step 2).maxOf{abs(points[it+1])}
    val k=minOf(1f,w/(2*mx),h/(2*my))
    for(i in 0..6 step 2){
        points[i]=points[i]*k+mx*k+max(0f,w-2*mx*k)*f.x
        points[i+1]=points[i+1]*k+my*k+max(0f,h-2*my*k)*f.y
    }
    val u=max(1,(cw*k).roundToInt());val v=max(1,(ch*k).roundToInt())
    val matrix=Matrix()
    require(matrix.setPolyToPoly(points,0,floatArrayOf(0f,0f,u.toFloat(),0f,u.toFloat(),v.toFloat(),0f,v.toFloat()),0,4))
    return Triple(u,v,matrix)
}

fun reframe(src:Bitmap,f:Framing):Bitmap{
    if(f==Framing())return src
    val (u,v,matrix)=frameGeometry(src.width,src.height,f)
    return Bitmap.createBitmap(u,v,Bitmap.Config.ARGB_8888).also{Canvas(it).drawBitmap(src,matrix,Paint(Paint.FILTER_BITMAP_FLAG))}
}

// Map normalized source coordinates into normalized output coordinates.
// Retain the original selection and sample it through the inverse crop.
fun Grade.reframed(base:Bitmap,next:Framing):Grade{
    if(next==framing)return this
    fun normalized(f:Framing):Pair<Matrix,Float>{
        val (w,h,map)=frameGeometry(base.width,base.height,f)
        map.postScale(1f/w,1f/h)
        return map to w.toFloat()/h
    }
    val (old,a)=normalized(framing);val (new,b)=normalized(next)
    val inv=Matrix();check(new.invert(inv))
    val backward=Matrix().apply{setConcat(old,inv)}
    val forward=Matrix();check(backward.invert(forward))
    val transformed=masks.map{layer->
        val p=layer.projection
        val map=Matrix().apply{if(p.size==10)setValues(p.take(9).toFloatArray());preConcat(backward)}
        layer.copy(projection=FloatArray(9).also{map.getValues(it)}.toList()+(p.getOrNull(9)?:a))
    }
    val marks=spots.map{d->
        val xy=floatArrayOf(d.x,d.y,d.x+d.radius*min(1f,1/a),d.y)
        forward.mapPoints(xy)
        val r=hypot((xy[2]-xy[0])*b,xy[3]-xy[1])/min(b,1f)
        Dab(xy[0],xy[1],r.coerceAtMost(1f))
    }
    return copy(framing=next,masks=transformed,spots=marks)
}

class CropPreview(ctx:Context):ImageView(ctx){
    private val line=Paint(Paint.ANTI_ALIAS_FLAG)
    var grid=true
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        if(!grid)return
        val bounds=RectF(drawable?.bounds?:return)
        imageMatrix.mapRect(bounds)
        val d=resources.displayMetrics.density
        line.style=Paint.Style.STROKE
        for(i in 0..1){
            line.strokeWidth=d*(if(i==0)2f else .8f)
            line.color=if(i==0)0x66000000 else 0xbfffffff.toInt()
            c.drawRect(bounds,line)
            for(j in 1..2){
                val x=bounds.left+j*bounds.width()/3;val y=bounds.top+j*bounds.height()/3
                c.drawLine(x,bounds.top,x,bounds.bottom,line);c.drawLine(bounds.left,y,bounds.right,y,line)
            }
        }
        line.strokeWidth=3*d;line.color=WHITE
        for(i in listOf(-1,1))for(j in listOf(-1,1)){
            val x=bounds.centerX()+i*(bounds.width()/2-2*d);val y=bounds.centerY()+j*(bounds.height()/2-2*d)
            c.drawLine(x,y,x-i*d*18,y,line);c.drawLine(x,y,x,y-j*d*18,line)
        }
    }
}
// Blend opposing boundary samples inside small circular brush marks.
fun heal(bitmap:Bitmap,marks:List<Dab>){
    val w=bitmap.width;val h=bitmap.height
    if(min(w,h)<6)return
    for(mark in marks){
        val rad=max(2,(mark.radius*min(w,h)).roundToInt())
        val x=(mark.x*w).toInt();val y=(mark.y*h).toInt()
        val l=max(0,x-rad);val t=max(0,y-rad)
        val a=min(w,x+rad+1)-l;val b=min(h,y+rad+1)-t
        if(a<3||b<3)continue
        val buf=IntArray(a*b)
        bitmap.getPixels(buf,0,a,l,t,a,b)
        for(j in 1 until b-1)for(i in 1 until a-1){
            val d=((l+i-x)*(l+i-x)+(t+j-y)*(t+j-y)).toFloat()/(rad*rad)
            if(d>=1)continue
            val blend=min(1f,(1-d)*2.5f)
            fun channel(bit:Int):Int{
                fun v(index:Int)=buf[index] shr bit and 255
                val h1=(v(j*a)*(a-1-i)+v(j*a+a-1)*i)/(a-1)
                val h2=(v(i)*(b-1-j)+v((b-1)*a+i)*j)/(b-1)
                return (v(j*a+i)*(1-blend)+(h1+h2)*.5f*blend).roundToInt()
            }
            buf[j*a+i]=Color.rgb(channel(16),channel(8),channel(0))
        }
        bitmap.setPixels(buf,0,a,l,t,a,b)
    }
}

fun Main.sheet(title:String,content:LinearLayout.(Dialog)->Unit){
    val dlg=Dialog(this)
    dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)
    val panel=row(true)
    panel.setPadding(dp(20),dp(6),dp(20),dp(24))
    panel.background=studioPanel(28)
    panel.slot(handle(),18)
    panel.slot(row().apply{
        slot(label(title,23,WHITE,true).apply{maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END},58)
        addView(button("Done"){dlg.dismiss()}.apply{background=activeTab();setTextColor(INK);textSize=14f},dp(68),dp(48))
    },58)
    panel.content(dlg)
    dlg.setContentView(ScrollView(this).apply{addView(panel)})
    dlg.window?.apply{setDimAmount(.55f);setGravity(Gravity.BOTTOM);setBackgroundDrawableResource(android.R.color.transparent);setLayout(-1,-2)}
    dlg.show()
    if(android.animation.ValueAnimator.areAnimatorsEnabled()){
        for(i in 2 until panel.childCount){
            panel.getChildAt(i).apply{
                translationY=dp(12).toFloat();alpha=.35f
                animate().translationY(0f).alpha(1f).setDuration(220).setStartDelay(minOf(i,6)*22L).start()
            }
        }
        panel.translationY=dp(38).toFloat();panel.alpha=.45f
        panel.animate().alpha(1f).translationY(0f).setDuration(290).setInterpolator(android.view.animation.PathInterpolator(.16f,.84f,.24f,1f)).start()
    }
}

fun Main.dial(title:String,at:Int,lo:Int,hi:Int,format:(Int)->String={it.toString()},set:(Int)->Unit):LinearLayout{
    val name=label(title+"   "+format(at),15,MINT,true).apply{setPadding(dp(12),0,0,0)}
    return row(true).apply{
        slot(name,26)
        slot(SeekBar(this@dial).apply{
            contentDescription=title;max=hi-lo;progress=at-lo
            thumbTintList=android.content.res.ColorStateList.valueOf(MINT);progressTintList=thumbTintList
            setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onStartTrackingTouch(v:SeekBar){}
                override fun onStopTrackingTouch(v:SeekBar){}
                override fun onProgressChanged(v:SeekBar,n:Int,user:Boolean){
                    if(user){name.text=title+"   "+format(lo+n);set(lo+n)}
                }
            })
        },48)
    }
}

fun Main.geometry(base:Bitmap,brush:Boolean){
    val before=grade

    var frame=before.framing
    var marks=before.spots
    var radius=.018f
    val root=root("geometry")
    val stage=CropPreview(this).apply{grid=!brush;scaleType=ImageView.ScaleType.FIT_CENTER}
    val baked=brush&&latestGrade==before&&latest!=null
    val src=if(baked)latest!! else base
    val factor=min(1f,850f/max(src.width,src.height))
    val small=Bitmap.createScaledBitmap(src,max(1,(src.width*factor).toInt()),max(1,(src.height*factor).toInt()),true)
    var shown=small
    fun update(){
        val old=shown
        shown=if(brush)small.copy(Bitmap.Config.ARGB_8888,true).also{heal(it,if(baked)marks.drop(before.spots.size) else marks)} else reframe(small,frame)
        stage.setImageBitmap(shown)
        if(old!==small&&old!==shown)old.recycle()
    }
    root.slot(row().apply{
        background=surface(INK,26)
        slot(button("Cancel"){review()},48)
        slot(label(if(brush)"Remove" else "Crop",18),48)
        slot(button("Apply",true){
            grade=if(brush)before.copy(spots=marks) else before.reframed(base,frame)
            remember(before);editMode=2;review()
        },48)
    },56)
    root.slot(stage,0,1f)
    var start=frame;var x=0f;var y=0f
    stage.setOnTouchListener{v,e->
        val k=min(v.width.toFloat()/shown.width,v.height.toFloat()/shown.height)
        val u=(e.x-v.width/2f)/(k*shown.width)+.5f
        val z=(e.y-v.height/2f)/(k*shown.height)+.5f
        if(e.actionMasked==0){x=u;y=z;start=frame}
        if(brush&&u in 0f..1f&&z in 0f..1f&&marks.size<300){
            val last=marks.lastOrNull()
            if(last==null||hypot(last.x-u,last.y-z)>radius*.45f){
                marks=marks+Dab(u,z,radius);update()
            }
        }else if(!brush&&e.actionMasked==2){
            frame=start.copy(x=(start.x+x-u).coerceIn(0f,1f),y=(start.y+y-z).coerceIn(0f,1f));update()
        }
        true
    }
    if(brush){
        root.slot(label("Paint over dust or small distractions",14,sand),36)
        root.slot(dial("Brush radius",18,5,48,{ "${it/10f}%" }){radius=it/1000f},76)
        root.slot(button("Clear new marks"){marks=before.spots;update()},48)
    }else{
        val values=listOf(0f,.75f,1f,.8f,16/9f)
        val ratios=row().apply{background=surface()}
        fun refresh(){
            ratios.removeAllViews()
            listOf("Full","3:4","1:1","4:5","16:9").forEachIndexed{i,n->
                ratios.slot(button(n){frame=frame.copy(aspect=values[i]);refresh();update()}.apply{
                    if(frame.aspect==values[i]){setTextColor(MINT);background=pill(CHOSEN)}
                },48)
            }
        }
        refresh();root.slot(ratios,48)
        root.slot(label("Zoom and drag to frame",13,sand),38)
        val tools=row();val control=row(true)
        fun choose(i:Int){
            for(j in 0 until tools.childCount){
                val tab=tools.getChildAt(j) as TextView
                tab.setTextColor(if(i==j)MINT else sand)
                tab.background=if(i==j)surface(RAISED,12) else null
            }
            control.removeAllViews();appear(control)
            val v=listOf(frame.rotation*10,frame.vertical*100,frame.horizontal*100,frame.zoom*100)[i].roundToInt()
            control.slot(dial(listOf("Angle","Vertical","Horizontal","Zoom")[i],v,listOf(-200,-25,-25,100)[i],listOf(200,25,25,300)[i],{if(i==0)"${it/10f}°" else "$it%"}){n->
                frame=when(i){0->frame.copy(rotation=n/10f);1->frame.copy(vertical=n/100f);2->frame.copy(horizontal=n/100f);else->frame.copy(zoom=n/100f)}
                update()
            },76)
        }
        listOf("Straighten","Vertical","Horizontal","Zoom").forEachIndexed{i,n->tools.slot(button(n){choose(i)}.apply{textSize=13f},48)}
        choose(0);root.slot(tools,48);root.slot(control,78)
        root.slot(button("Reset crop"){frame=Framing();refresh();choose(0);update()},48)
    }
    update()
}

fun Grade.describeChange(old:Grade):String=when{
    framing!=old.framing->"Crop & perspective"
    curves!=old.curves->"Tone curve"
    masks!=old.masks->masks.firstOrNull{it !in old.masks}?.name?.takeIf{it.isNotBlank()}?.let{"Mask · $it"}?:"Local masks"
    spots!=old.spots->"Spot removal"
    woodland!=old.woodland->"Woodland  $woodland%"
    stock!=old.stock||mix!=old.mix->stocks[stock]
    power!=old.power||radius!=old.radius||x!=old.x||y!=old.y->"Relight"
    else->v.indices.filter{this[it]!=old[it]}.singleOrNull()?.let{labels[it]+"  "+value(it)}?:"Tone & colour"
}

fun Grade.serializeEdit():String{
    val f=framing
    val a=lighting
    return listOf(packed(),listOf(f.aspect,f.rotation,f.vertical,f.horizontal,f.zoom,f.x,f.y).joinToString(","),
        spots.joinToString(","){"${it.x},${it.y},${it.radius}"},
        if(a==null)"" else listOf(a.cx,a.cy,a.radius,a.lift,a.background,a.top,a.bottom,a.focusTone).joinToString(","),woodland.toString(),masks.joinToString(";"){it.encode()},curves.savePoints()).joinToString("|")
}
fun readEdit(text:String):Grade{
    val parts=text.split("|")
    val a=parts[0].split(",").map{it.toInt()}
    fun numbers(i:Int)=parts[i].split(",").filter{it.isNotEmpty()}.map{it.toFloat()}
    val f=numbers(1);val l=numbers(3)
    return Grade(a.take(61),a[61],a[62],a[63],a[64],a[65],a[66],
        if(l.isEmpty())null else LightMap(l[0],l[1],l[2],l[3],l[4],l[5],l[6],l[7]),
        Framing(f[0],f[1],f[2],f[3],f[4],f[5],f[6]),numbers(2).chunked(3).map{Dab(it[0],it[1],it[2])},parts.getOrNull(4)?.toIntOrNull()?.coerceIn(0,100)?:0,
        parts.getOrNull(5).orEmpty().split(";").filter{it.isNotBlank()}.map{Mask.decode(it)},readPoints(parts.getOrNull(6)))
}

// Keep capture, zoom and the live preview accessible while adjusting a single control.
fun Main.pro(l:Lens,panel:LinearLayout,close:()->Unit){
    panel.removeAllViews()
    val strip=row()
    val editor=row(true)
    val title=label("",12,WHITE).apply{letterSpacing=.02f;setSingleLine()}
    fun summary(){
        val exposure=if(l.iso>0&&l.nanos>0){
            val duration=if(l.nanos>=100000000L)"${l.nanos/1000000000f}s" else "1/${1000000000L/l.nanos}s"
            "ISO ${l.iso}  ·  $duration"
        }else "Auto exposure"
        val focus=if(l.distance<0)"AF" else "MF"
        val colour=if(l.kelvin>0)"≈${l.kelvin}K" else l.balances.find{it.second==l.balance}?.first?:"Auto"
        title.text="$exposure   ·   $focus   ·   $colour   ·   "+if(l.movie)"${l.fps} fps" else "JPEG ${if(l.mode=="Master")100 else l.quality}"
    }
    fun update(action:()->Unit){
        if(!l.ready||lens!==l)return
        val iso=l.iso;val nanos=l.nanos;val distance=l.distance;val ev=l.ev;val wb=l.balance;val k=l.kelvin
        action()
        if(!l.aim(l.zoom)){
            l.iso=iso;l.nanos=nanos;l.distance=distance;l.ev=ev;l.balance=wb;l.kelvin=k
            toast("Camera rejected that setting")
        }
        summary()
    }
    fun tab(name:String,show:()->View){
        val key=button(name){}.apply{textSize=13f;contentDescription=name}
        key.setOnClickListener{
            for(i in 0 until strip.childCount){
                val item=strip.getChildAt(i) as TextView
                item.background=indicator(item===key);item.setTextColor(if(item===key)MINT else WHITE)
            }
            editor.removeAllViews();editor.slot(show(),76);appear(editor)
        }
        strip.addView(key,dp(max(58,name.length*8+24)),dp(48))
    }
    val iso=l.isoRange;val times=l.timeRange
    if(iso!=null&&times!=null){
        val speeds=listOf(32000,24000,16000,12000,8000,6000,4000,3200,2000,1600,1000,800,500,320,250,160,125,100,80,60,50,40,30,20,15,10,8,4,2,1)
            .map{1000000000L/it}.plus(400000000L).sorted().filter{times.contains(it)}
        if(speeds.isNotEmpty()){
            val values=(listOf(iso.lower,iso.upper,l.meteredIso)+listOf(25,32,40,50,64,80,100,125,160,200,250,320,400,500,640,800,1000,1250,1600,2000,2500,3200,4000,5000,6400,8000,12800,25600))
                .filter{iso.contains(it)}.distinct().sorted()
            tab("ISO"){
                dial("ISO",values.indices.minBy{abs(values[it]-l.meteredIso)},0,values.lastIndex,{values[it].toString()}){n->
                    update{l.nanos=times.clamp(l.meteredTime);l.iso=values[n]}
                }
            }
            tab("Shutter"){
                dial("Shutter",speeds.indices.minBy{abs(speeds[it]-l.meteredTime)},0,speeds.lastIndex,{if(speeds[it]==400000000L)"0.4 s" else "1/${1000000000L/speeds[it]} s"}){n->
                    update{l.iso=iso.clamp(l.meteredIso);l.nanos=speeds[n]}
                }
            }
        }
    }
    l.compensation?.let{range->tab("EV"){
        dial("EV · Auto exposure",l.ev,range.lower,range.upper,{java.lang.String.format(java.util.Locale.US,"%+.2f",it*l.evStep)}){n->
            update{l.iso=0;l.nanos=0;l.ev=n}
        }
    }}
    if(l.near>0)tab("Focus"){
        dial("Focus",if(l.distance<0)0 else 101-(100*l.distance/l.near).roundToInt(),0,101,
            {when(it){0->"Auto";101->"∞";else->"${it-1}% towards far"}}){n->
            update{l.distance=if(n==0)-1f else (101-n)*l.near/100f}
        }
    }
    if(l.balances.size>1)tab("WB"){
        dial("White balance",l.balances.indexOfFirst{it.second==l.balance}.coerceAtLeast(0),0,l.balances.lastIndex,{l.balances[it].first}){n->
            update{l.kelvin=0;l.balance=l.balances[n].second}
        }
    }
    if(l.kelvinReady)tab("Kelvin"){
        dial("WB",if(l.kelvin==0)0 else l.kelvin/100-24,0,66,{if(it==0)"Auto" else "≈ ${(it+24)*100} K"}){n->
            update{l.kelvin=if(n==0)0 else (n+24)*100;l.balance=l.balances.firstOrNull()?.second?:1}
        }
    }
    if(l.mode!="Master"&&!l.movie)tab("Quality"){
        dial(java.lang.String.format(java.util.Locale.US,"%.1f MP  ·  JPEG",l.mega),l.quality,90,100,{"$it%"}){n->
            l.quality=n;prefs.edit().putInt("sensorQuality",n).apply();summary()
        }
    }
    if(strip.childCount==0){panel.slot(button("Automatic camera · Done"){close()},52);return}
    strip.addView(button("Auto"){
        update{l.iso=0;l.nanos=0;l.distance=-1f;l.ev=0;l.kelvin=0;l.balance=l.balances.firstOrNull()?.second?:1}
        strip.getChildAt(0).performClick()
    },dp(64),dp(48))
    panel.background=studioPanel(20)
    panel.slot(row().apply{
        slot(HorizontalScrollView(this@pro).apply{isHorizontalScrollBarEnabled=false;addView(strip)},48)
        addView(button("Done"){close()}.apply{textSize=14f;setTextColor(MINT)},dp(60),dp(48))
    },48)
    panel.slot(title,22);panel.slot(editor,76)
    summary();strip.getChildAt(0).performClick();appear(panel)
}
