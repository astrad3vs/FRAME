package studio.frame

import android.graphics.*
import android.view.*
import android.widget.*
import android.app.Dialog
import android.content.Context
import kotlin.math.*

fun reframe(src:Bitmap,f:Framing):Bitmap{
    if(f==Framing())return src
    val w=src.width.toFloat();val h=src.height.toFloat()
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
    return Bitmap.createBitmap(u,v,Bitmap.Config.ARGB_8888).also{Canvas(it).drawBitmap(src,matrix,Paint(Paint.FILTER_BITMAP_FLAG))}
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
    panel.setPadding(dp(18),dp(10),dp(18),dp(22))
    panel.background=surface(SURFACE,24)
    panel.slot(handle(),14)
    panel.slot(row().apply{
        slot(label(title,21,WHITE,true).apply{maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END},58)
        addView(button("Done"){dlg.dismiss()}.apply{setTextColor(MINT)},dp(68),dp(48))
    },58)
    panel.content(dlg)
    dlg.setContentView(ScrollView(this).apply{addView(panel)})
    dlg.window?.apply{setGravity(Gravity.BOTTOM);setBackgroundDrawableResource(android.R.color.transparent);setLayout(-1,-2)}
    dlg.show();appear(panel)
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
    if(!brush&&before.masks.isNotEmpty())toast("Applying a new crop clears local masks. Undo to restore.")
    var frame=before.framing
    var marks=before.spots
    var radius=.018f
    val root=root("geometry")
    val stage=ImageView(this).apply{scaleType=ImageView.ScaleType.FIT_CENTER}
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
        slot(button("Cancel"){review()},48)
        slot(label(if(brush)"Remove" else "Crop",18),48)
        slot(button("Apply",true){
            grade=before.copy(framing=frame,masks=if(frame==before.framing)before.masks else emptyList(),spots=if(frame==before.framing)marks else emptyList())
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
        root.slot(label(if(marks.isEmpty())"Zoom and drag to frame" else "Changing crop clears spot marks · Undo restores them",13,sand),38)
        val tools=row();val control=row(true)
        fun choose(i:Int){
            for(j in 0 until tools.childCount){
                val tab=tools.getChildAt(j) as TextView
                tab.setTextColor(if(i==j)MINT else sand)
                tab.background=if(i==j)surface(RAISED,12) else null
            }
            control.removeAllViews()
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
    masks!=old.masks->"Local masks"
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
        if(a==null)"" else listOf(a.cx,a.cy,a.radius,a.lift,a.background,a.top,a.bottom,a.focusTone).joinToString(","),woodland.toString(),masks.joinToString(";"){it.encode()}).joinToString("|")
}
fun readEdit(text:String):Grade{
    val parts=text.split("|")
    val a=parts[0].split(",").map{it.toInt()}
    fun numbers(i:Int)=parts[i].split(",").filter{it.isNotEmpty()}.map{it.toFloat()}
    val f=numbers(1);val l=numbers(3)
    return Grade(a.take(61),a[61],a[62],a[63],a[64],a[65],a[66],
        if(l.isEmpty())null else LightMap(l[0],l[1],l[2],l[3],l[4],l[5],l[6],l[7]),
        Framing(f[0],f[1],f[2],f[3],f[4],f[5],f[6]),numbers(2).chunked(3).map{Dab(it[0],it[1],it[2])},parts.getOrNull(4)?.toIntOrNull()?.coerceIn(0,100)?:0,
        parts.getOrNull(5).orEmpty().split(";").filter{it.isNotBlank()}.map{Mask.decode(it)})
}

fun Main.pro(l:Lens,changed:()->Unit){
    sheet("Pro controls"){dlg->
        dlg.setOnDismissListener{changed()}
        fun update(){if(!l.aim(l.zoom))toast("Camera setting unavailable")}
        val iso=l.isoRange;val times=l.timeRange
        if(iso!=null&&times!=null){
            val speeds=listOf(4000,2000,1000,500,250,125,60,30,15,8,4).filter{times.contains(1000000000L/it)}
            if(speeds.isNotEmpty()){
                var index=speeds.indices.minBy{abs(speeds[it]-(if(l.nanos>0)(1000000000L/l.nanos).toInt() else 125))}
                var sensitivity=iso.clamp(if(l.iso>0)l.iso else 200)
                fun manual(){l.iso=sensitivity;l.nanos=1000000000L/speeds[index];update()}
                slot(label("Moving either slider sets both ISO and shutter.",14,sand),46)
                slot(dial("ISO",sensitivity,iso.lower,iso.upper){sensitivity=it;manual()},76)
                slot(dial("Shutter",index,0,speeds.lastIndex,{"1/${speeds[it]} s"}){index=it;manual()},76)
            }
        }
        if(l.near>0)slot(dial("Focus",max(0,(l.distance*100/l.near).roundToInt()),0,100,{"$it% near"}){l.distance=l.near*it/100;update()},76)
        slot(button("Restore automatic controls",true){l.iso=0;l.nanos=0;l.distance=-1f;l.ev=0;update();dlg.dismiss()},52)
    }
}
