package studio.frame

import android.content.*
import android.graphics.*
import android.net.Uri
import android.provider.MediaStore
import android.util.Size
import android.view.*
import android.widget.*

/** App-owned exports only. Android's picker handles all other photos. */
fun Main.roll(){
    val root=root("roll")
    val media=MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    val title=label("Library",18)
    root.slot(row().apply{
        background=surface(INK,26)
        slot(button("Camera"){live()},48);slot(title,48)
        slot(button("Import",true){picker()},48)
    },58)
    val body=row(true)
    root.slot(body,0,1f)
    body.slot(label("Opening library…"),48)
    worker.execute{
        val list=mutableListOf<Pair<Uri,Long>>()
        runCatching{
            contentResolver.query(media,arrayOf("_id","date_added"),"relative_path=? AND is_pending=0",
                arrayOf("Pictures/FRAME/"),"date_added DESC, _id DESC")?.use{
                while(it.moveToNext())list+=ContentUris.withAppendedId(media,it.getLong(0)) to it.getLong(1)
            }
        }
        runOnUiThread{
            if(!root.isAttachedToWindow||page!="roll")return@runOnUiThread
            body.removeAllViews()
            if(list.isEmpty()){
                body.slot(label("Your saved shots will appear here.",17),58)
                body.slot(button("Choose a photo"){picker()}.apply{setTextColor(MINT)},50)
                return@runOnUiThread
            }
            fun thumbnail(i:Int,side:Int,full:Boolean=false)=ImageView(this).apply{
                val uri=list[i].first
                contentDescription="Photo ${i+1}"
                scaleType=if(full)ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
                setBackgroundColor(SURFACE)
                post{
                    val view=this
                    if(isAttachedToWindow&&!worker.isShutdown)worker.execute{
                        val bitmap=runCatching{contentResolver.loadThumbnail(uri,Size(side,side),null)}.getOrNull()
                        runOnUiThread{
                            if(view.isAttachedToWindow){
                                view.setImageBitmap(bitmap)
                                view.alpha=.2f;view.animate().alpha(1f).setDuration(170).start()
                            }
                        }
                    }
                }
            }
            fun show(index:Int){
                body.removeAllViews()
                if(index<0){
                    title.text="All shots"
                    body.slot(GridView(this).apply{
                        numColumns=3;verticalSpacing=dp(4);horizontalSpacing=dp(4)
                        adapter=object:BaseAdapter(){
                            override fun getCount()=list.size
                            override fun getItem(i:Int)=list[i]
                            override fun getItemId(i:Int)=i.toLong()
                            override fun getView(i:Int,old:View?,parent:ViewGroup)=thumbnail(i,300).apply{
                                layoutParams=AbsListView.LayoutParams(-1,dp(135))
                                setOnClickListener{show(i)}
                            }
                        }
                    },0,1f)
                    return
                }
                val (uri,date)=list[index]
                title.text=java.text.SimpleDateFormat("d MMM yyyy",java.util.Locale.getDefault()).format(java.util.Date(date*1000))
                val hero=thumbnail(index,1400,true)
                hero.foreground=object:android.graphics.drawable.Drawable(){
                    val line=Paint(Paint.ANTI_ALIAS_FLAG).apply{
                        color=WHITE;style=Paint.Style.STROKE;strokeWidth=dp(2).toFloat()
                    }
                    override fun draw(c:Canvas){
                        val pic=hero.drawable?:return
                        val rect=RectF(pic.bounds)
                        hero.imageMatrix.mapRect(rect);rect.inset(line.strokeWidth/2,line.strokeWidth/2)
                        c.drawRect(rect,line)
                    }
                    override fun setAlpha(alpha:Int){line.alpha=alpha}
                    override fun setColorFilter(filter:ColorFilter?){line.colorFilter=filter}
                    override fun getOpacity()=PixelFormat.TRANSLUCENT
                }
                body.slot(hero,0,1f)
                appear(hero)
                var x=0f
                hero.setOnTouchListener{_,e->
                    if(e.actionMasked==0)x=e.x
                    if(e.actionMasked==1&&kotlin.math.abs(e.x-x)>dp(48))show((index+if(e.x<x)1 else -1).coerceIn(list.indices))
                    true
                }
                val strip=row()
                var chosen:View?=null
                for(i in maxOf(0,index-6)..minOf(list.lastIndex,index+6)){
                    strip.addView(FrameLayout(this).apply{
                        background=surface(if(i==index)WHITE else SURFACE,12)
                        clipToOutline=true
                        if(i==index){chosen=this}else{scaleX=.88f;scaleY=.88f;alpha=.74f}
                        setPadding(dp(2),dp(2),dp(2),dp(2))
                        addView(thumbnail(i,144))
                        setOnClickListener{show(i)}
                    },dp(54),dp(68))
                }
                body.slot(HorizontalScrollView(this).apply{
                    isHorizontalScrollBarEnabled=false;addView(strip)
                    post{scrollTo((chosen?.left?:0)-width/2+dp(27),0)}
                },80)
                val key="favourite:$uri:$date"
                body.slot(row().apply{
                    slot(button("Grid"){show(-1)},48)
                    slot(button(if(prefs.getBoolean(key,false))"♥" else "♡"){
                        prefs.edit().putBoolean(key,!prefs.getBoolean(key,false)).apply();show(index)
                    }.apply{contentDescription="Favourite";textSize=25f;setTextColor(MINT)},48)
                    slot(button("Share"){
                        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{
                            type="image/jpeg";putExtra(Intent.EXTRA_STREAM,uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        },"Share photo"))
                    },48)
                    slot(button("Edit",true){loadImage(uri)},48)
                },60)
            }
            show(0)
        }
    }
}
