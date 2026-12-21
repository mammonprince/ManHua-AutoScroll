package io.manhua.scroll

import android.accessibilityservice.*
import android.app.Activity
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.*
import android.view.accessibility.AccessibilityEvent
import android.widget.*

fun Context.dp(n:Int)=(resources.displayMetrics.density*n).toInt()
val ink=Color.rgb(18,46,62)
val teal=Color.rgb(0,106,100)
fun View.round(c:Int){background=GradientDrawable().apply{setColor(c);cornerRadius=context.dp(18).toFloat()}}
data class Plan(val reverse:Boolean,val awake:Boolean,val minutes:Int,val distance:Int,val duration:Long,val delay:Long)

class Home:Activity(){
 private lateinit var access:Button
 private lateinit var guide:LinearLayout
 private val refresh=object:Runnable{
  override fun run(){
   val enabled=android.provider.Settings.Secure.getString(contentResolver,"enabled_accessibility_services")
    .orEmpty().split(':').any{ComponentName.unflattenFromString(it)==ComponentName(this@Home,Roll::class.java)}
   guide.visibility=if(enabled || Roll.live!=null) View.GONE else View.VISIBLE
   access.text=when{
    Roll.live!=null -> "✓  无障碍服务已连接"
    enabled -> "已开启，等待系统连接 · 查看设置"
    else -> "①  前往系统启用漫滑"
   }
   access.postDelayed(this,1000)
  }
 }
 override fun onResume(){super.onResume();refresh.run()}
 override fun onPause(){access.removeCallbacks(refresh);super.onPause()}
 override fun onCreate(state:Bundle?){
  super.onCreate(state)
  val prefs=getSharedPreferences("plan",0)
  val col=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(22),dp(48),dp(22),dp(48))}
  val scroll=ScrollView(this).apply{setBackgroundColor(Color.rgb(242,248,247));addView(col)}
  setContentView(scroll)
  fun reveal(){
   val field=currentFocus as? EditText?:return
   scroll.post{if(field.hasFocus())scroll.scrollTo(0,(field.top-(scroll.height-scroll.paddingBottom-scroll.paddingTop)/3).coerceAtLeast(0))}
  }
  scroll.addOnLayoutChangeListener{_,_,_,_,_,_,_,_,_->reveal()}
  if(Build.VERSION.SDK_INT>=30)scroll.setOnApplyWindowInsetsListener{v,w->
   val pad=w.getInsets(WindowInsets.Type.ime() or WindowInsets.Type.systemBars())
   v.setPadding(pad.left,pad.top,pad.right,pad.bottom)
   reveal();w
  }
  fun add(v:View){col.addView(v,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(8)})}
  fun label(s:String,size:Float=16f){add(TextView(this).apply{text=s;textSize=size;setTextColor(ink)})}
  fun button(s:String)=Button(this).apply{text=s;round(teal);setTextColor(Color.WHITE);add(this)}
  fun pick(key:String,vararg opts:String)=Spinner(this).apply{
   adapter=ArrayAdapter(this@Home,android.R.layout.simple_spinner_dropdown_item,opts)
   minimumHeight=dp(48);setSelection(prefs.getInt(key,0));add(this)
  }
  fun num(key:String,value:Int)=EditText(this).apply{
   setOnFocusChangeListener{_,on->if(on)reveal()};inputType=2;setText(prefs.getInt(key,value).toString());setTextColor(ink);add(this)
  }
  fun watch(sp:Spinner,custom:Int=3,vararg fields:View){
   sp.onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
    override fun onNothingSelected(p:AdapterView<*>){}
    override fun onItemSelected(p:AdapterView<*>,v:View?,i:Int,id:Long){
     fields.forEach{it.visibility=if(i==custom)View.VISIBLE else View.GONE}
    }
   }
  }
  label("漫滑",30f)
  label("在阅读页按 ▶ 才开始。切换应用前请按 ↻ 重置，避免滑动其他页面。",15f)
  access=button("").apply{setOnClickListener{startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))}}
  guide=LinearLayout(this).apply{
   orientation=LinearLayout.VERTICAL
   round(Color.rgb(224,241,237))
   setPadding(dp(14),dp(12),dp(14),dp(12))
   addView(TextView(this@Home).apply{
    text="如何开启无障碍服务？";textSize=16f;setTextColor(teal)
    setTypeface(Typeface.DEFAULT_BOLD)
   })
   addView(TextView(this@Home).apply{
    text="点击上方按钮 → 已下载的应用 → 找到漫滑应用 → 开启「使用漫滑」→ 确认授权 → 返回漫滑即可使用。\n\n若服务意外关闭，请按照上述步骤重新开启。"
    textSize=14f;setTextColor(ink);setPadding(0,dp(6),0,0);setLineSpacing(0f,1.15f)
   })
  }
  add(guide)
  label("阅读方向")
  val direction=pick("dir","向下阅读","向上回看")
  label("滑动节奏")
  val speed=pick("speed","中速","慢速","快速","自定义")
  val first=col.childCount
  label("滑动距离 · 屏高百分比 10–65")
  val dist=num("distance",40)
  label("单次滑动 · 300–3000 毫秒")
  val dur=num("duration",1100)
  label("滑完停留 · 200–10000 毫秒")
  val gap=num("delay",1800)
  watch(speed,3,*(first until col.childCount).map{col.getChildAt(it)}.toTypedArray())
  label("阅读时长")
  if(!prefs.contains("timer2")){
   val old=prefs.getInt("timer",0)
   val edit=prefs.edit().putInt("timer2",if(old==0)0 else 1)
   if(old==1||old==2)edit.putInt("minutes",if(old==1)10 else 15)
   edit.apply()
  }
  val timer=pick("timer2","5 分钟","自定义")
  label("自定义时长 · 1–120 分钟")
  val minuteLabel=col.getChildAt(col.childCount-1)
  val mins=num("minutes",1)
  mins.hint="1–120 分钟"
  watch(timer,1,minuteLabel,mins)
  val awake=CheckBox(this).apply{text="滚动时保持亮屏";isChecked=prefs.getBoolean("awake",true);add(this)}
  fun warn(s:String){Toast.makeText(this,s,Toast.LENGTH_LONG).show()}
  button("②  打开悬浮控件").setOnClickListener{
   val service=Roll.live?:return@setOnClickListener warn("服务未连接，请稍等或检查系统开关")
   val s=speed.selectedItemPosition
   val t=timer.selectedItemPosition
   fun EditText.value()=text.toString().toIntOrNull()?:0
   val m=listOf(5,mins.value())[t]
   val d=listOf(40,30,50,dist.value())[s]
   val u=listOf(1100,1500,800,dur.value())[s]
   val g=listOf(1800,3000,900,gap.value())[s]
   if(m !in 1..120 || d !in 10..65 || u !in 300..3000 || g !in 200..10000)
    return@setOnClickListener warn("请检查滑动参数，时长应为 1–120 分钟")
   prefs.edit().putInt("dir",direction.selectedItemPosition).putInt("speed",s).putInt("timer2",t)
    .putInt("distance",dist.value()).putInt("duration",dur.value()).putInt("delay",gap.value())
    .putInt("minutes",mins.value()).putBoolean("awake",awake.isChecked).apply()
   service.show(Plan(direction.selectedItemPosition==1,awake.isChecked,m,d,u.toLong(),g.toLong()))
  }
  button("返回桌面 · 保留服务").setOnClickListener{moveTaskToBack(true)}
  label("长按任意悬浮按钮拖动。重置或到时回到待机，× 关闭控件。熄屏或手势被打断时暂停。请避免从后台划掉漫滑。",14f)
 }
}

class Roll:AccessibilityService(){
 companion object{var live:Roll?=null}
 private val wm by lazy{getSystemService(WindowManager::class.java)}
 private val h=Handler(Looper.getMainLooper())
 private var panel:LinearLayout?=null
 private lateinit var play:Button
 private lateinit var plan:Plan
 private var left=0L
 private var end=0L
 private var running=false
 private var generation=0
 private val off=object:BroadcastReceiver(){
  override fun onReceive(c:Context,i:Intent){pauseIfRunning()}
 }
 override fun onServiceConnected(){
  if(live!==this)registerReceiver(off,IntentFilter(Intent.ACTION_SCREEN_OFF))
  live=this
  // Restore controls only. Never replay a gesture on reconnect.
  if(panel==null && pos.getInt("boot",-1)==boot() && pos.getBoolean("visible",false)){
   show(Plan(pos.getBoolean("reverse",false),pos.getBoolean("awake",true),
    pos.getInt("minutes",5),pos.getInt("distance",40),
    pos.getLong("duration",1100),pos.getLong("delay",1800)))
  }
 }
 override fun onAccessibilityEvent(event:AccessibilityEvent?){}
 override fun onInterrupt(){pauseIfRunning()}
 override fun onUnbind(intent:Intent?):Boolean{cleanup();return false}
 override fun onDestroy(){cleanup();super.onDestroy()}
 private fun cleanup(){detach();if(live===this){unregisterReceiver(off);live=null}}
 private fun detach(){
  running=false;generation++;h.removeCallbacksAndMessages(null)
  panel?.let{if(it.isAttachedToWindow)wm.removeViewImmediate(it)};panel=null
 }
 private fun stop(){
  if(panel==null)return
  running=false;generation++;h.removeCallbacksAndMessages(null)
  panel?.keepScreenOn=false
  left=plan.minutes*60000L;play.text="▶ 开始"
 }
 private fun pauseIfRunning(){if(running)toggle()}
 private val pos by lazy{getSharedPreferences("position",0)}
 private fun boot()=android.provider.Settings.Global.getInt(contentResolver,"boot_count",-2)
 private lateinit var params:WindowManager.LayoutParams
 private fun place(x:Int,y:Int){
  val v=panel?:return
  val dm=resources.displayMetrics
  params.x=x.coerceIn(0,(dm.widthPixels-dp(92)).coerceAtLeast(0))
  params.y=y.coerceIn(0,(dm.heightPixels-dp(152)).coerceAtLeast(0))
  if(v.isAttachedToWindow)wm.updateViewLayout(v,params)
 }
 override fun onConfigurationChanged(c:android.content.res.Configuration){
  super.onConfigurationChanged(c)
  panel?.let{place(params.x,params.y)}
 }
 fun show(p:Plan){
  detach();plan=p;left=p.minutes*60000L
  val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;round(ink)}
  fun control(s:String,action:()->Unit)=Button(this).apply{
   text=s;textSize=14f;setPadding(0,0,0,0);setTextColor(Color.WHITE);setBackgroundColor(Color.TRANSPARENT)
   setOnClickListener{action()};box.addView(this,dp(92),dp(48))
   var moving=false
   var sx=0f;var sy=0f;var ox=0;var oy=0
   setOnLongClickListener{moving=true;pauseIfRunning();true}
   setOnTouchListener{v,e->
    when(e.actionMasked){
     MotionEvent.ACTION_DOWN->{moving=false;sx=e.rawX;sy=e.rawY;ox=params.x;oy=params.y}
     MotionEvent.ACTION_MOVE->if(moving)place(ox+(e.rawX-sx).toInt(),oy+(e.rawY-sy).toInt())
     MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->if(moving){
      pos.edit().putInt("x",params.x).putInt("y",params.y).apply()
      v.isPressed=false;moving=false;return@setOnTouchListener true
     }
    }
    moving
   }
  }
  play=control("▶ 开始"){toggle()}
  control("↻ 重置"){stop()}
  control("× 关闭"){pos.edit().putBoolean("visible",false).apply();detach()}
  params=WindowManager.LayoutParams(-2,-2,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
   WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT).apply{gravity=Gravity.LEFT or Gravity.TOP}
  panel=box
  val dm=resources.displayMetrics
  place(pos.getInt("x",dm.widthPixels),pos.getInt("y",dm.heightPixels/2-dp(72)))
  wm.addView(box,params)
  pos.edit().putBoolean("visible",true).putInt("boot",boot())
   .putBoolean("reverse",p.reverse).putBoolean("awake",p.awake)
   .putInt("minutes",p.minutes).putInt("distance",p.distance)
   .putLong("duration",p.duration).putLong("delay",p.delay).apply()
 }
 private fun now()=SystemClock.elapsedRealtime()
 private fun toggle(){
  generation++;h.removeCallbacksAndMessages(null)
  running=!running;panel?.keepScreenOn=running && plan.awake
  if(!running){
   left=end-now()
   if(left<=0)stop() else play.text="▶ 继续"
  }else{end=now()+left;tick();if(running)swipe()}
 }
 private fun tick(){
  val ms=end-now()
  if(ms<=0){stop();return}
  val sec=(ms+999)/1000
  play.text="Ⅱ %d:%02d".format(sec/60,sec%60)
  h.postDelayed({tick()},minOf(ms,250L))
 }
 private fun swipe(){
  if(!running || end-now()<plan.duration)return
  val dm=resources.displayMetrics
  val location=IntArray(2)
  panel?.getLocationOnScreen(location)
  val centre=dm.widthPixels*.5f
  val x=if(centre>=location[0]-dp(8) && centre<=location[0]+dp(100))
   (if(location[0]+dp(46)>centre)dm.widthPixels*.18f else dm.widthPixels*.82f) else centre
  val y=dm.heightPixels*.5f
  val delta=y*plan.distance/100*(if(plan.reverse)-1 else 1)
  val path=Path().apply{moveTo(x,y+delta);lineTo(x,y-delta)}
  val gesture=GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path,0,plan.duration)).build()
  val id=generation
  val sent=dispatchGesture(gesture,object:GestureResultCallback(){
   override fun onCompleted(g:GestureDescription){
    if(id==generation)h.postDelayed({swipe()},plan.delay)
   }
   override fun onCancelled(g:GestureDescription){
    if(id==generation)pauseIfRunning()
   }
  },h)
  if(!sent)pauseIfRunning()
 }
}
