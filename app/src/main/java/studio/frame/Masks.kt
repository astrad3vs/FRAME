package studio.frame

import android.graphics.*
import android.view.*
import android.widget.*
import kotlin.math.*

private class MaskCanvas(val host:Main,var photo:Bitmap):View(host){
    val box=RectF()
    val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    var mask:Mask?=null
    var tint=true
    var erase=false
    var pick:((Int)->Unit)?=null
    var shaping=true
    val sample=IntArray(160*160).also{Bitmap.createScaledBitmap(photo,160,160,true).getPixels(it,0,160,0,0,160,160)}
    private fun project(m:Mask)=Matrix().apply{if(m.projection.size==10)setValues(m.projection.take(9).toFloatArray())}
    var changing:(Mask,Boolean)->Unit={_,_->}
    private var cache:Coverage?=null
    private val red=Bitmap.createBitmap(160,160,Bitmap.Config.ARGB_8888)
    private val pixels=IntArray(160*160)
    private val aspect=photo.width.toFloat()/photo.height
    override fun onDraw(c:Canvas){
        val w=min(width.toFloat(),height*aspect);val h=w/aspect
        box.set((width-w)/2,(height-h)/2,(width+w)/2,(height+h)/2)
        c.drawBitmap(photo,null,box,null)
        val m=mask?:return
        if(tint){
            if(cache?.m!=m){
                val field=Coverage(m,aspect,cache)
                for(i in pixels.indices)pixels[i]=((field.at((i%160+.5f)/160,(i/160+.5f)/160)*133).toInt() shl 24) or 0xff1737
                red.setPixels(pixels,0,160,0,0,160,160);cache=field
            }
            c.drawBitmap(red,null,box,paint)
        }
        if(m.kind>=2||!shaping)return
        c.save();c.clipRect(box);c.translate(box.left,box.top)
        val aspect0=m.projection.getOrNull(9)?:aspect
        val w0=h*aspect0
        val back=Matrix();project(m).invert(back)
        c.scale(w,h);c.concat(back);c.scale(1/w0,1/h)
        c.translate(w0*m.cx,h*m.cy);c.rotate(m.angle.toFloat())
        val d=resources.displayMetrics.density
        paint.style=Paint.Style.STROKE
        for(i in 0..1){
            paint.strokeWidth=if(i==0)2.2f*d else d
            paint.color=if(i==0)0x66000000 else WHITE
            val x=m.rx*w0/100;val y=m.ry*h/100
            if(m.kind==0)c.drawOval(-x,-y,x,y,paint)
            else for(n in -1..1)c.drawLine(-w-h,n*y,w+h,n*y,paint)
            c.drawCircle(0f,0f,6*d,paint)
        }
        paint.style=Paint.Style.FILL;paint.color=MINT;c.drawCircle(0f,0f,4*d,paint)
        c.restore()
    }
    private var x0=0f;private var y0=0f
    private var start=Mask()
    private var distance=0f;private var angle=0f
    private var pinched=false
    override fun onTouchEvent(e:MotionEvent):Boolean{
        val m=mask?:return false
        if(box.isEmpty||(!shaping&&pick==null))return false
        val xx=((e.x-box.left)/box.width()).coerceIn(0f,1f)
        val yy=((e.y-box.top)/box.height()).coerceIn(0f,1f)
        pick?.let{accept->
            if(e.actionMasked==1){
                pick=null
                if(box.contains(e.x,e.y))accept(sample[(yy*159).roundToInt()*160+(xx*159).roundToInt()])
            }
            return true
        }
        val pos=floatArrayOf(xx,yy);if(m.kind!=3)project(m).mapPoints(pos)
        val x=pos[0];val y=pos[1]
        if(e.actionMasked==0){
            if(!box.contains(e.x,e.y))return false
            start=m;x0=x;y0=y;pinched=false
        }
        val end=e.actionMasked==1||e.actionMasked==3
        if(m.kind==3){
            if(end)mask=m.copy(cx=x,cy=y,selection=objectRegion(sample,x,y,m.rx),projection=emptyList())
        }else if(m.kind==2){
            if(e.actionMasked==0||e.actionMasked==2){
                val r=m.rx*.01f
                val prev=if(e.actionMasked==0)null else m.strokes.lastOrNull()
                val u=prev?.x?:x;val v=prev?.y?:y
                val n=ceil(hypot(x-u,(y-v)*box.height()/box.width())/(.28f*r)).toInt().coerceIn(1,256)
                mask=m.copy(strokes=(m.strokes+List(n){Dab(u+(x-u)*(it+1)/n,v+(y-v)*(it+1)/n,if(erase)-r else r)}).take(3000))
                if(m.strokes.size<3000&&mask!!.strokes.size==3000)host.toast("Brush full. Add another layer.")
            }
        }else if(e.pointerCount>=2){
            val dx=e.getX(1)-e.x;val dy=e.getY(1)-e.y
            val dist=hypot(dx,dy).coerceAtLeast(1f);val rot=atan2(dy,dx)
            if(!pinched){pinched=true;start=m;distance=dist;angle=rot}
            mask=start.copy(rx=(start.rx*dist/distance).roundToInt().coerceIn(2,100),
                ry=(start.ry*dist/distance).roundToInt().coerceIn(2,100),
                angle=((start.angle+((rot-angle)*180/PI).roundToInt()+540)%360)-180)
        }else if(!pinched){
            mask=start.copy(cx=(start.cx+x-x0),cy=(start.cy+y-y0))
        }
        changing(mask!!,end);invalidate();return true
    }
}

fun Main.maskStudio(){
    val before=grade
    val layers=before.masks.toMutableList()
    val names=listOf("Radial","Linear","Brush","Object")
    var selected=layers.lastIndex
    var tab=-1;var ch=0;var colour=0;var zone=1;var tool=0
    val frame=reframe(preview!!,grade.framing)
    val ratio=min(1f,720f/max(frame.width,frame.height))
    val base=Bitmap.createScaledBitmap(frame,max(1,(frame.width*ratio).toInt()),max(1,(frame.height*ratio).toInt()),true)
    val root=root("masks")
    val canvas=MaskCanvas(this,base)
    val rail=row();val tabs=row();val panel=row(true);val foot=row()
    fun scroll(line:LinearLayout)=HorizontalScrollView(this).apply{isHorizontalScrollBarEnabled=false;addView(line)}
    val strip=scroll(rail);val categories=scroll(tabs)
    val drawer=ScrollView(this).apply{background=surface();addView(panel);panel.setPadding(dp(10),dp(6),dp(10),dp(6))}
    val tick=Runnable{
        if(!canvas.isAttachedToWindow||worker.isShutdown)return@Runnable
        val ticket=++generation
        val g=before.copy(masks=layers.toList())
        worker.execute{
            if(generation!=ticket)return@execute
            val result=runCatching{applyGrade(base,g)}.getOrNull()
            runOnUiThread{if(ticket==generation&&canvas.isAttachedToWindow){
                if(result!=null){canvas.photo=result;canvas.invalidate()}else toast("Preview unavailable")
            }}
        }
    }
    fun draw(){
        canvas.mask=layers.getOrNull(selected);canvas.invalidate()
        canvas.removeCallbacks(tick);canvas.postDelayed(tick,38)
    }
    val overlayKey=button("Overlay"){}.apply{textSize=13f}
    fun overlay(on:Boolean){
        canvas.tint=on;canvas.invalidate()
        overlayKey.setTextColor(if(on)MINT else sand)
        overlayKey.text=if(on)"Overlay ✓" else "Overlay"
    }
    fun current()=layers[selected].local()
    val hideKey=button("Hide"){}.apply{textSize=14f}
    fun edit(g:Grade,end:Boolean){
        if(selected !in layers.indices)return
        layers[selected]=layers[selected].copy(edits=g.v,curves=g.curves,enabled=true)
        hideKey.text="Hide";overlay(false);draw()
        if(end)canvas.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }
    val history=mutableListOf<Pair<List<Mask>,Int>>()
    var last=layers.toList() to selected
    fun checkpoint(){
        if(last.first!=layers){history+=last;if(history.size>45)history.removeAt(0)}
        last=layers.toList() to selected
    }
    fun commit(old:Grade){if(selected in layers.indices&&old!=current())checkpoint()}
    fun LinearLayout.chip(t:String,active:Boolean,click:()->Unit){
        addView(button(t){click()}.apply{
            textSize=14f;setPadding(dp(14),0,dp(14),0);minWidth=dp(52)
            if(active){background=activeTab();setTextColor(INK)}
        },-2,dp(48))
    }
    fun parameters(){
        panel.removeAllViews();drawer.scrollTo(0,0)
        val m=layers.getOrNull(selected)?:return
        val depth=when(tab){2,4->284;3->182;else->138}
        drawer.layoutParams=drawer.layoutParams.apply{height=dp(min(depth,(resources.configuration.screenHeightDp*.35).toInt()))}
        canvas.pick=null;canvas.shaping=tab<0
        if(tab==2){
            curvePanel(panel,ch,{ch=it;parameters()},::current,::commit,::edit)
        }else if(tab<0){
            val track=row();val options=scroll(track)
            val knobs=mutableListOf<()->View>()
            fun control(title:String,value:Int,lo:Int,hi:Int,modify:Mask.(Int)->Mask){
                val index=knobs.size
                track.chip(title,tool==index){tool=index;parameters()}
                knobs+={dial(title,value,lo,hi,{if(title=="Angle")"$it°" else "$it%"}){n->
                    layers[selected]=layers[selected].modify(n)
                    overlay(index!=0);draw()
                }}
            }
            control("Opacity",m.opacity,0,100){copy(opacity=it)}
            if(m.kind==2)control("Brush size",m.rx,1,35){copy(rx=it)}
            if(m.kind==3)control("Tolerance",m.rx,1,100){copy(rx=it,projection=emptyList(),selection=objectRegion(canvas.sample,cx,cy,it))}
            if(m.kind!=1)control("Feather",m.feather,1,100){copy(feather=it)}
            if(m.kind==0)control("Width",m.rx,2,100){copy(rx=it)}
            if(m.kind<2){
                control("Height",m.ry,2,100){copy(ry=it)}
                control("Angle",m.angle,-180,180){copy(angle=it)}
            }
            if(m.kind==2)track.chip(if(canvas.erase)"Paint" else "Erase",canvas.erase){canvas.erase=!canvas.erase;parameters()}
            tool=tool.coerceIn(knobs.indices)
            panel.slot(options,48);panel.slot(knobs[tool](),76)
            options.post{options.scrollTo(track.getChildAt(tool).left-dp(24),0)}
        }else{
            val ids=if(tab==4){
                val line=row()
                listOf("Shadows","Midtones","Highlights").forEachIndexed{i,t->line.chip(t,i==zone){zone=i;tool=0;parameters()}}
                panel.slot(scroll(line),48)
                val hue=listOf(13,46,15)[zone]
                panel.slot(ToneCanvas(this,zone,{g,end->edit(g,end);panel.getChildAt(panel.childCount-1).invalidate()},::current,::commit),110)
                listOf(hue,hue+1,48+zone,51,17)
            }else controls(tab,colour).toList()
            if(tab==3){
                val line=row()
                line.chip("Pick",false){
                    toast("Tap the photo to choose a colour")
                    canvas.pick={pixel->colour=nearestBand(pixel);parameters()}
                }
                bands.forEachIndexed{i,n->line.chip(n,i==colour){colour=i;parameters()};(line.getChildAt(i+1) as TextView).setTextColor(swatches[i])}
                val palette=scroll(line);panel.slot(palette,48);palette.post{palette.scrollTo(line.getChildAt(colour+1).left-dp(64),0)}
            }
            tool=tool.coerceIn(ids.indices)
            val track=row()
            ids.forEachIndexed{i,id->track.chip(labels[id],i==tool){tool=i;parameters()}}
            val options=scroll(track);panel.slot(options,48)
            options.post{options.scrollTo(track.getChildAt(tool).left-dp(48),0)}
            panel.slot(StripSlider(this,ids[tool],{g,end->edit(g,end);panel.getChildAt(1)?.invalidate()},::current,::commit),74)
        }
        appear(panel)
    }
    fun refresh(){
        rail.removeAllViews();tabs.removeAllViews();foot.removeAllViews()
        val m=layers.getOrNull(selected)
        drawer.visibility=if(m==null)View.GONE else View.VISIBLE
        categories.visibility=drawer.visibility;foot.visibility=drawer.visibility
        if(m==null){
            rail.addView(label("Add a mask to start",14,sand),-2,dp(48));draw();return
        }
        layers.forEachIndexed{i,layer->
            rail.chip((if(layer.enabled)"" else "Off · ")+"${i+1}  "+layer.name.ifBlank{names[layer.kind]},selected==i){
                checkpoint();canvas.erase=false;selected=i;last=layers.toList() to i;tool=0;overlay(tab<0);refresh()
            }
        }
        strip.post{rail.getChildAt(selected)?.let{strip.smoothScrollTo(it.left,0)}}
        (listOf("Shape")+groups).forEachIndexed{i,t->
            tabs.chip(t,i-1==tab){checkpoint();tab=i-1;tool=0;overlay(tab<0);refresh()}
        }
        categories.post{tabs.getChildAt(tab+1)?.let{categories.smoothScrollTo(it.left-dp(70),0)}}
        foot.slot(overlayKey,48)
        foot.slot(button("Invert"){layers[selected]=layers[selected].copy(inverse=!layers[selected].inverse);checkpoint();overlay(true);draw()}.apply{textSize=14f},48)
        hideKey.text=if(m.enabled)"Hide" else "Show"
        hideKey.setOnClickListener{layers[selected]=layers[selected].copy(enabled=!layers[selected].enabled);checkpoint();overlay(false);refresh()}
        foot.slot(hideKey,48)
        foot.slot(button("More"){sheet("Mask ${selected+1}"){dlg->
            val field=EditText(this@maskStudio).apply{hint="Layer name";setSingleLine();setText(layers[selected].name)}
            slot(field,56)
            fun option(title:String,action:()->Unit){slot(entry(title){
                dlg.dismiss();action();checkpoint();tool=0;refresh()
            },52)}
            option("Rename"){layers[selected]=layers[selected].copy(name=field.text.toString().trim().take(24))}
            option("Duplicate"){layers+=layers[selected].copy(name="Copy of "+layers[selected].name.ifBlank{names[m.kind]});selected=layers.lastIndex}
            option("Reset adjustments"){layers[selected]=layers[selected].copy(edits=Grade().v,curves=emptyList(),opacity=100)}
            option("Delete mask"){layers.removeAt(selected);selected=layers.lastIndex}
        }}.apply{textSize=14f},48)
        parameters();draw()
    }
    fun applyStack(){
        grade=before.copy(masks=layers.filter{(it.kind!=2||it.strokes.isNotEmpty())&&(it.kind!=3||it.selection.isNotEmpty())})
        remember(before);editMode=2;review()
    }
    root.slot(row().apply{
        background=surface(INK,26)
        slot(button("Cancel"){review()},48)
        slot(label("Masks",17),48)
        addView(badge("undo","Undo mask edit"){
            checkpoint()
            if(history.isNotEmpty()){
                last=history.removeAt(history.lastIndex);layers.clear();layers.addAll(last.first);selected=last.second;tool=0;refresh()
            }else toast("No mask edits to undo")
        },dp(48),dp(48))
        slot(button("Apply",true){applyStack()},48)
    },56)
    root.slot(canvas,0,1f)
    root.slot(row().apply{
        addView(button("Photo"){applyStack()}.apply{textSize=14f;setTextColor(sand)},dp(60),dp(48))
        slot(strip,50)
        addView(button("+ Mask"){sheet("New mask"){dlg->
            names.forEachIndexed{i,name->
                slot(entry(name){
                    dlg.dismiss();checkpoint()
                    layers+=Mask(kind=i,rx=if(i==2)8 else 32,exposure=0,edits=Grade().v)
                    selected=layers.lastIndex;checkpoint();tab=-1;tool=if(i>=2)1 else 0;canvas.erase=false;overlay(true);refresh()
                    if(i==3)toast("Tap a distinct colour to select a connected region")
                },54)
            }
        }}.apply{setTextColor(MINT)},dp(84),dp(48))
    },54)
    root.slot(categories,50);root.slot(drawer,138);root.slot(foot,50)
    overlayKey.setOnClickListener{overlay(!canvas.tint)}
    canvas.changing={m,end->layers[selected]=m;if(end){checkpoint();parameters();draw()}else if(!canvas.tint)draw()}
    overlay(true);refresh()
}
