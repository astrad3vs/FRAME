package studio.frame

import android.content.Context
import android.graphics.*
import android.hardware.camera2.*
import android.media.ImageReader
import android.os.*
import android.util.Size
import android.view.*
import kotlin.math.abs
import kotlin.math.roundToInt

@Suppress("DEPRECATION")
class Lens(val view:TextureView,val front:Boolean,val status:(String)->Unit,val photo:(ByteArray,Int)->Unit) :
    TextureView.SurfaceTextureListener {
    private val manager=view.context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val handler=Handler(Looper.getMainLooper())
    var mode="Photo"
    val movie get()=mode=="Video"||mode=="Cinema"
    var recording=false
        private set
    private var recorder:android.media.MediaRecorder?=null
    private var output:android.net.Uri?=null
    private var movieSurface:Surface?=null
    private var movieRate:android.util.Range<Int>?=null
    var fps=30
        private set
    var audio=false
    var focal=0f
        private set
    val steady=SteadyWindow()
    var gyro=false
    private var optical=false
    private var electronic=false
    private var scenes=intArrayOf()
    var steadyEnabled=true
    private val matrix=Matrix()
    fun motion(time:Long,rx:Float,ry:Float){
        if(!ready||steady.scale==1f)return
        steady.sample(time,rx,ry,zoom,focal)
        val s=1f/steady.scale
        matrix.setScale(s,s,view.width*.5f,view.height*.5f)
        matrix.postTranslate(-steady.x*view.width*s,-steady.y*view.height*s)
        view.setTransform(matrix)
    }
    var videoWidth=0
    var videoHeight=0
    val bitRate get()=if(mode=="Cinema")24000000 else if(videoWidth>=1920)16000000 else 8000000
    val sceneId get()=when(mode){"Night"->5;"Landscape"->4;"Portrait"->3;"Street"->2;else->0}
    val nativeScene get()=sceneId!=0&&sceneId in scenes&&iso==0&&distance<0&&kelvin==0&&balance==1&&ev==0
    fun scene(name:String){
        mode=name
        iso=0;nanos=0;ev=0;distance=-1f;kelvin=0;balance=balances.firstOrNull()?.second?:1
        if(name=="Light trails"&&isoRange!=null&&timeRange!=null){
            iso=isoRange?.clamp(50)?:0
            nanos=timeRange?.clamp(400000000L)?:0L
        }
        if(name=="Macro"&&near>0)distance=near*.85f
        if(name=="Landscape"&&near>0&&sceneId !in scenes)distance=0f
        if(!nativeScene && evStep>0){
            val stops=when(name){"Street"->-.67f;"Portrait"->.33f;"Landscape"->-.33f;"Night"->.33f;else->0f}
            ev=compensation?.clamp((stops/evStep).roundToInt())?:0
        }
    }
    private var camera:CameraDevice?=null
    private var session:CameraCaptureSession?=null
    private var jpeg:ImageReader?=null
    private var surface:Surface?=null
    private var closed=false
    var pending=false
        private set
    private var angle=90
    private var af=0
    private var sensor:Rect?=null
    private var canFocus=false
    private var canMeter=false
    private var freeform=false
    private var naturalEdge:Int?=null
    private var denoise=false
    private var crop:Rect?=null
    private var spot:Rect?=null
    var compensation:android.util.Range<Int>?=null
    var isoRange:android.util.Range<Int>?=null
    var timeRange:android.util.Range<Long>?=null
    var near=0f
    var ev=0
    var iso=0
    var nanos=0L
    var distance=-1f
    var minimum=1f
    var flashAvailable=false
    var torch=false
    private var ratioSupported=false
    private var ratioRequest=false
    private var digitalLimit=1f
    var maximum=1f
    var mega=0f
    var quality=view.context.getSharedPreferences("shoot",0).getInt("sensorQuality",100).coerceIn(90,100)
    var balance=CaptureRequest.CONTROL_AWB_MODE_AUTO
    var balances=listOf<Pair<String,Int>>()
    var evStep=1f
    private var manualColour=false
    var kelvin=0
    val customWB get()=manualColour
    private var colourMatrix:android.hardware.camera2.params.ColorSpaceTransform?=null
    private var lastIso=0
    private var lastTime=0L
    val meteredIso get()=if(iso>0)iso else lastIso.takeIf{it>0}?:100
    val meteredTime get()=if(nanos>0)nanos else lastTime.takeIf{it>0}?:8000000L
    private val readings=object:CameraCaptureSession.CaptureCallback(){
        override fun onCaptureCompleted(s:CameraCaptureSession,r:CaptureRequest,result:TotalCaptureResult){
            if(closed)return
            if(iso==0){
                result[CaptureResult.SENSOR_SENSITIVITY]?.let{lastIso=it}
                result[CaptureResult.SENSOR_EXPOSURE_TIME]?.let{lastTime=it}
            }
            if(kelvin==0)result[CaptureResult.COLOR_CORRECTION_TRANSFORM]?.let{colourMatrix=it}
        }
    }
    val kelvinReady get()=customWB&&colourMatrix!=null
    private fun applyBalance(p:CaptureRequest.Builder){
        val matrix=colourMatrix
        if(kelvin>0&&matrix!=null&&manualColour){
            val gains=temperatureGains(kelvin)
            p.set(CaptureRequest.CONTROL_AWB_MODE,0)
            p.set(CaptureRequest.COLOR_CORRECTION_MODE,CaptureRequest.COLOR_CORRECTION_MODE_TRANSFORM_MATRIX)
            p.set(CaptureRequest.COLOR_CORRECTION_TRANSFORM,matrix)
            p.set(CaptureRequest.COLOR_CORRECTION_GAINS,android.hardware.camera2.params.RggbChannelVector(gains.first,1f,1f,gains.second))
        }else if(balances.isNotEmpty())p.set(CaptureRequest.CONTROL_AWB_MODE,balance)
    }
    var zoom=1f
    val ready get()=session!=null && !closed && !pending
    private fun configure(p:CaptureRequest.Builder){
        applyBalance(p)
        val stabilize=steadyEnabled&&mode!="Light trails"
        if(movie&&electronic){
            if(optical)p.set(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,0)
            p.set(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,if(stabilize)1 else 0)
        }else if(optical)p.set(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,if(stabilize)1 else 0)
        if(movie)movieRate?.let{p.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,it)}
        if(nativeScene){
            p.set(CaptureRequest.CONTROL_MODE,CaptureRequest.CONTROL_MODE_USE_SCENE_MODE)
            p.set(CaptureRequest.CONTROL_SCENE_MODE,sceneId)
        }
        p.set(CaptureRequest.CONTROL_AF_MODE,if(distance>=0)0 else af)
        if(distance>=0)p.set(CaptureRequest.LENS_FOCUS_DISTANCE,distance)
        if(iso>0&&nanos>0){
            p.set(CaptureRequest.CONTROL_AE_MODE,CaptureRequest.CONTROL_AE_MODE_OFF)
            p.set(CaptureRequest.SENSOR_EXPOSURE_TIME,nanos)
            p.set(CaptureRequest.SENSOR_SENSITIVITY,iso)
        }else if(compensation!=null)p.set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION,ev)
        if(torch)p.set(CaptureRequest.FLASH_MODE,CaptureRequest.FLASH_MODE_TORCH)
        if(Build.VERSION.SDK_INT>=30&&ratioRequest)p.set(CaptureRequest.CONTROL_ZOOM_RATIO,zoom*steady.scale)
        else crop?.let{p.set(CaptureRequest.SCALER_CROP_REGION,it)}
        spot?.let {
            val zone=arrayOf(android.hardware.camera2.params.MeteringRectangle(it,900))
            if(canFocus)p.set(CaptureRequest.CONTROL_AF_REGIONS,zone)
            if(canMeter)p.set(CaptureRequest.CONTROL_AE_REGIONS,zone)
        }
    }
    fun aim(z:Float,x:Float=.5f,y:Float=.5f,offset:Boolean=false):Boolean{
        val c=camera?:return false
        val full=sensor?:return false
        if(!ready)return false
        val previous=crop;val previousZoom=zoom;val previousSpot=spot
        val px=if(z==zoom&&!offset)(1-steady.scale)/2+steady.x+steady.scale*x else x
        val py=if(z==zoom&&!offset)(1-steady.scale)/2+steady.y+steady.scale*y else y
        val u=if(front)1-px else px
        val (nx,ny)=when(angle){
            90->py to 1-u
            270->1-py to u
            180->1-u to 1-py
            else->u to py
        }
        if(!z.isFinite())return false
        val priorRatio=ratioRequest
        zoom=z.coerceIn(minimum,maximum)
        // Ratio requests use the full post-zoom metering coordinate system.
        ratioRequest=ratioSupported && !(offset && freeform && zoom in 1f..digitalLimit)
        val assist=gyro&&steadyEnabled&&!movie&&!front&&mode!="Scout"&&mode!="Light trails"&&(!offset||mode!="Director")&&focal>0
        val changed=zoom!=previousZoom||(!assist&&steady.scale<1f)
        val window=if(changed)SteadyWindow().apply{reset(if(assist)zoom else 1f)} else steady
        val requestZoom=zoom*window.scale
        val cropZoom=if(ratioRequest)1f else maxOf(requestZoom,1f)
        val w=(full.width()/cropZoom).toInt()/2*2
        val h=(full.height()/cropZoom).toInt()/2*2
        val cx=if(freeform&&offset)nx else .5f
        val cy=if(freeform&&offset)ny else .5f
        val left=(full.left+cx*full.width()-w/2).toInt().coerceIn(full.left,full.right-w)
        val top=(full.top+cy*full.height()-h/2).toInt().coerceIn(full.top,full.bottom-h)
        crop=Rect(left,top,left+w,top+h)
        val d=(minOf(w,h)/12).coerceAtLeast(1)
        val fx=(if(offset)full.left+nx*full.width() else left+nx*w).toInt().coerceIn(left+d,left+w-d)
        val fy=(if(offset)full.top+ny*full.height() else top+ny*h).toInt().coerceIn(top+d,top+h-d)
        spot=Rect(fx-d,fy-d,fx+d,fy+d)
        return try{
            val p=c.createCaptureRequest(if(recording)CameraDevice.TEMPLATE_RECORD else CameraDevice.TEMPLATE_PREVIEW)
            p.addTarget(surface!!);configure(p)
            if(recording)p.addTarget(movieSurface!!)
            if(Build.VERSION.SDK_INT>=30&&ratioRequest)p.set(CaptureRequest.CONTROL_ZOOM_RATIO,requestZoom)
            session!!.setRepeatingRequest(p.build(),readings,handler)
            if(changed){
                steady.reset(if(assist)zoom else 1f)
                if(steady.scale==1f)view.setTransform(null) else motion(0,0f,0f)
            }
            true
        }catch(e:Exception){
            ratioRequest=priorRatio;crop=previous;zoom=previousZoom;spot=previousSpot;false
        }
    }
    private fun fail() { if(!closed) { close();status("Camera unavailable. Switch lenses or reopen the shoot.") } }
    override fun onSurfaceTextureAvailable(texture:SurfaceTexture,w:Int,h:Int) {
        if(closed)return
        try {
            val id=manager.cameraIdList.firstOrNull {
                manager.getCameraCharacteristics(it)[CameraCharacteristics.LENS_FACING]==
                    if(front) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
            } ?: return fail()
            val info=manager.getCameraCharacteristics(id)
            optical=1 in (info[CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION]?:intArrayOf())
            electronic=1 in (info[CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES]?:intArrayOf())
            scenes=info[CameraCharacteristics.CONTROL_AVAILABLE_SCENE_MODES]?:intArrayOf()
            val physical=info[CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE]?.width?:0f
            if(physical>0)focal=(info[CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS]?.firstOrNull()?:0f)*36f/physical
            compensation=info[CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE]?.takeIf{it.upper>it.lower}
            evStep=info[CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP]?.toFloat()?:1f
            val wb=info[CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES]?:intArrayOf()
            balances=listOf("Auto" to 1,"Tungsten" to 2,"Fluorescent" to 3,"Warm tubes" to 4,"Daylight" to 5,"Cloudy" to 6,"Twilight" to 7,"Shade" to 8).filter{it.second in wb}
            balance=balances.firstOrNull()?.second?:1
            val caps=info[CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES]?:intArrayOf()
            manualColour=0 in wb && CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_POST_PROCESSING in caps &&
                info.availableCaptureRequestKeys.containsAll(listOf(CaptureRequest.COLOR_CORRECTION_TRANSFORM,CaptureRequest.COLOR_CORRECTION_GAINS,CaptureRequest.COLOR_CORRECTION_MODE))
            if(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR in caps && 0 in (info[CameraCharacteristics.CONTROL_AE_AVAILABLE_MODES]?:intArrayOf())){
                isoRange=info[CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE]
                timeRange=info[CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE]
            }
            if(0 in (info[CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES]?:intArrayOf()))
                near=info[CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE]?:0f
            angle=info[CameraCharacteristics.SENSOR_ORIENTATION] ?: 90
            val edges=info[CameraCharacteristics.EDGE_AVAILABLE_EDGE_MODES]?:intArrayOf()
            naturalEdge=listOf(CaptureRequest.EDGE_MODE_OFF,CaptureRequest.EDGE_MODE_FAST).firstOrNull{it in edges}
            denoise=info[CameraCharacteristics.NOISE_REDUCTION_AVAILABLE_NOISE_REDUCTION_MODES]?.contains(CaptureRequest.NOISE_REDUCTION_MODE_HIGH_QUALITY)==true
            sensor=info[CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE]
            canFocus=(info[CameraCharacteristics.CONTROL_MAX_REGIONS_AF]?:0)>0
            canMeter=(info[CameraCharacteristics.CONTROL_MAX_REGIONS_AE]?:0)>0
            freeform=info[CameraCharacteristics.SCALER_CROPPING_TYPE]==CameraCharacteristics.SCALER_CROPPING_TYPE_FREEFORM
            flashAvailable=info[CameraCharacteristics.FLASH_INFO_AVAILABLE]==true
            val range=if(Build.VERSION.SDK_INT>=30)info[CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE] else null
            digitalLimit=info[CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM]?.takeIf{it.isFinite()&&it>=1f}?:1f
            ratioSupported=range!=null && range.lower>0f && range.lower<=1f && range.upper.isFinite() && range.upper>=1f
            minimum=if(ratioSupported)range!!.lower else 1f
            maximum=if(ratioSupported)range!!.upper else digitalLimit
            val modes=info[CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES] ?: intArrayOf()
            af=(if(movie)listOf(3,4,1) else listOf(4,3,1)).firstOrNull{it in modes}?:0
            val map=info[CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP]!!
            fun choose(sizes:Array<Size>, limit:Int):Size {
                val pool=sizes.filter{it.width<=limit}.ifEmpty { sizes.toList() }
                return pool.minBy { abs(it.width.toDouble()/it.height-4.0/3)*100000-it.width }
            }
            val previews=map.getOutputSizes(SurfaceTexture::class.java)
            val size=if(movie){
                val rates=info[CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES].orEmpty()
                val targetRate=if(mode=="Cinema")24 else 30
                movieRate=rates.filter{it.upper==targetRate}.maxByOrNull{it.lower}
                    ?:rates.filter{it.upper<=30}.maxByOrNull{it.upper}
                fps=movieRate?.upper?:30
                map.getOutputSizes(android.media.MediaRecorder::class.java)
                    .filter{it in previews&&it.width<=1920&&it.height<=1080&&abs(it.width.toFloat()/it.height-16f/9)<.02f}
                    .maxByOrNull{it.width}?:error("No video size")
            }else choose(previews,1920)
            videoWidth=size.width;videoHeight=size.height
            val stills=map.getOutputSizes(ImageFormat.JPEG)
            val still=stills.filter{abs(it.width.toDouble()/it.height-size.width.toDouble()/size.height)<.015}
                .maxByOrNull{it.width.toLong()*it.height}?:choose(stills,Int.MAX_VALUE)
            mega=still.width*still.height/1000000f
            texture.setDefaultBufferSize(size.width,size.height)
            val target=Surface(texture)
            surface=target
            val second=if(movie)prepareVideo(size) else {
            val reader=ImageReader.newInstance(still.width,still.height,ImageFormat.JPEG,2)
            jpeg=reader
            reader.setOnImageAvailableListener({ r ->
                if(!closed)try {
                    val data=r.acquireLatestImage()?.use { img ->
                        val b=img.planes[0].buffer
                        ByteArray(b.remaining()).also { b.get(it) }
                    }
                    if(data!=null)photo(data,angle)
                }catch(e:Exception){fail()}
            },handler)
            reader.surface
            }
            manager.openCamera(id,object:CameraDevice.StateCallback(){
                override fun onOpened(c:CameraDevice){
                    if(closed){c.close();return}
                    camera=c
                    try{
                        c.createCaptureSession(listOf(target,second),object:CameraCaptureSession.StateCallback(){
                            override fun onConfigured(s:CameraCaptureSession){
                                if(closed)return
                                session=s
                                try{
                                    val p=c.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
                                    p.addTarget(target)
                                    p.set(CaptureRequest.CONTROL_AF_MODE,af)
                                    s.setRepeatingRequest(p.build(),readings,handler)
                                    status("")
                                }catch(e:Exception){ fail() }
                            }
                            override fun onConfigureFailed(s:CameraCaptureSession)=fail()
                        },handler)
                    }catch(e:Exception){fail()}
                }
                override fun onDisconnected(c:CameraDevice){ c.close();fail() }
                override fun onError(c:CameraDevice,error:Int){ c.close();fail() }
            },handler)
        }catch(e:Exception){fail()}
    }
    private fun prepareVideo(size:Size):Surface{
        val resolver=view.context.contentResolver
        val values=android.content.ContentValues().apply{
            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME,"FRAME_"+System.currentTimeMillis()+".mp4")
            put(android.provider.MediaStore.MediaColumns.MIME_TYPE,"video/mp4");put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH,"Movies/FRAME")
            put(android.provider.MediaStore.MediaColumns.IS_PENDING,1)
        }
        val uri=resolver.insert(android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI,values)?:error("Video storage")
        output=uri
        val rec=android.media.MediaRecorder()
        recorder=rec
        if(audio)rec.setAudioSource(android.media.MediaRecorder.AudioSource.CAMCORDER)
        rec.setVideoSource(android.media.MediaRecorder.VideoSource.SURFACE)
        rec.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4)
        rec.setVideoFrameRate(fps);rec.setVideoSize(size.width,size.height)
        rec.setVideoEncodingBitRate(bitRate)
        rec.setVideoEncoder(android.media.MediaRecorder.VideoEncoder.H264)
        if(audio)rec.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC)
        rec.setOrientationHint(angle)
        resolver.openFileDescriptor(uri,"rw")!!.use{rec.setOutputFile(it.fileDescriptor);rec.prepare()}
        return rec.surface.also{movieSurface=it}
    }
    fun record():Boolean{
        if(!ready||recorder==null||recording)return false
        recording=true
        return try{
            check(aim(zoom));recorder!!.start();true
        }catch(e:Exception){recording=false;close();false}
    }
    fun finishVideo():Boolean{
        val uri=output?:return false
        output=null
        val resolver=view.context.contentResolver
        val ok=recording&&runCatching{
            runCatching{session?.stopRepeating()}
            recorder!!.stop()
            check(resolver.update(uri,android.content.ContentValues().apply{put(android.provider.MediaStore.MediaColumns.IS_PENDING,0)},null,null)>0)
        }.isSuccess
        recording=false
        runCatching{recorder?.release()};recorder=null;movieSurface?.release();movieSurface=null
        if(!ok)runCatching{resolver.delete(uri,null,null)}
        return ok
    }
    fun shoot(){
        val c=camera ?: return
        val s=session ?: return
        if(pending||closed)return
        pending=true
        try{
            val p=c.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE)
            p.addTarget(jpeg!!.surface)
            p.set(CaptureRequest.JPEG_ORIENTATION,angle)
            configure(p)
            if(zoom>=3f)naturalEdge?.let{p.set(CaptureRequest.EDGE_MODE,it)}
            if(denoise)p.set(CaptureRequest.NOISE_REDUCTION_MODE,CaptureRequest.NOISE_REDUCTION_MODE_HIGH_QUALITY)
            p.set(CaptureRequest.JPEG_QUALITY,(if(mode=="Master")100 else quality).toByte())
            s.capture(p.build(),object:CameraCaptureSession.CaptureCallback(){
                override fun onCaptureFailed(s:CameraCaptureSession,r:CaptureRequest,f:CaptureFailure)=fail()
            },handler)
            handler.postDelayed({if(pending&&!closed)fail()},6500)
        }catch(e:Exception){fail()}
    }
    fun close(){
        if(closed)return
        closed=true
        finishVideo()
        session?.close();camera?.close();jpeg?.close();surface?.release()
    }
    override fun onSurfaceTextureDestroyed(t:SurfaceTexture):Boolean {close();return true}
    override fun onSurfaceTextureUpdated(t:SurfaceTexture){}
    override fun onSurfaceTextureSizeChanged(t:SurfaceTexture,w:Int,h:Int){}
}
