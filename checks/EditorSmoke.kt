package studio.frame.smoke

import android.app.*
import android.content.*
import android.os.*
import android.graphics.*
import android.view.*
import android.widget.TextView
import studio.frame.*
import java.io.File

// For a disposable Android emulator with a matching signing key.
// Use an instrumentation package with assets/person.jpg and target the preview app.
class EditorSmoke:Instrumentation(){
    override fun onCreate(arguments:Bundle?){super.onCreate(arguments);start()}
    fun log(t:String){sendStatus(0,Bundle().apply{putString("step",t)})}
    private fun nodes(v:View):List<View> = listOf(v)+if(v is ViewGroup)(0 until v.childCount).flatMap{nodes(v.getChildAt(it))} else emptyList()
    override fun onStart(){
        try{
            val data=context.assets.open("person.jpg").use{it.readBytes()}
            val m=startActivitySync(Intent(targetContext,Main::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as Main
            fun tree()=nodes(m.window.decorView)
            fun onMain(block:()->Unit){
                var error:Throwable?=null
                runOnMainSync{try{block()}catch(e:Throwable){error=e}}
                error?.let{throw it}
            }
            fun snapshot(name:String){
                Thread.sleep(1000)
                lateinit var b:Bitmap
                onMain{
                    val root=m.window.decorView
                    b=Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888)
                    root.draw(Canvas(b))
                }
                File(m.getExternalFilesDir(null),name+".png").outputStream().use{b.compress(Bitmap.CompressFormat.PNG,100,it)}
                log(name)
            }
            fun idle(){
                val before=SystemClock.elapsedRealtime()
                while(true){
                    var waiting=false
                    onMain{waiting=m.busy}
                    if(!waiting)return
                    check(SystemClock.elapsedRealtime()-before<180000)
                    Thread.sleep(400)
                }
            }
            log("opening test photo")
            onMain{m.openPhoto(data,0,true)}
            idle()
            onMain{
                check(m.page=="review")
                check(m.autoSummary.startsWith("NIMA"))
                tree().first{it.contentDescription=="RGB histogram"}.performClick()
                tree().filterIsInstance<TextView>().first{it.text.endsWith("Auto")}.performClick()
                check(m.grade==m.autoValues && m.grade!=Grade())
            }
            snapshot("Light")
            onMain{tree().first{it.contentDescription=="Grade"}.performClick()}
            snapshot("Wheels")
            onMain{
                val wheel=tree().filterIsInstance<ToneCanvas>().single()
                val now=SystemClock.uptimeMillis()
                for(a in listOf(MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP)){
                    val e=MotionEvent.obtain(now,now,a,wheel.width*.61f,wheel.height*.4f,0)
                    wheel.dispatchTouchEvent(e);e.recycle()
                }
                check(m.grade[47]>0)
                tree().first{it.contentDescription=="Undo"}.performClick()
                check(m.grade==m.autoValues)
                tree().first{it.contentDescription=="Redo"}.performClick()
                check(m.grade[47]>0)
                tree().first{it.contentDescription=="Curve"}.performClick()
            }
            snapshot("Curve")
            onMain{tree().filterIsInstance<TextView>().first{it.text=="Save"}.performClick()}
            idle()
            onMain{check(!m.busy);m.finish()}
            finish(Activity.RESULT_OK,Bundle().apply{putString("result","PASS")})
        }catch(e:Throwable){
            finish(Activity.RESULT_CANCELED,Bundle().apply{putString("failure",e.stackTraceToString())})
        }
    }
}
