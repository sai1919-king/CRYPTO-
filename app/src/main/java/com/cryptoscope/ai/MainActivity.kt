package com.cryptoscope.ai

import android.app.*
import android.os.Bundle
import android.content.Context
import android.graphics.*
import android.view.View
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.core.app.NotificationCompat
import androidx.work.*
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.abs

private val http=OkHttpClient()
private val coins=linkedMapOf("bitcoin" to "Bitcoin","ethereum" to "Ethereum","solana" to "Solana","binancecoin" to "BNB","ripple" to "XRP","dogecoin" to "Dogecoin")
class MainActivity:ComponentActivity(){
 private val prefs by lazy{getSharedPreferences("cs",Context.MODE_PRIVATE)}
 private val chosen get()=prefs.getStringSet("watch",setOf("bitcoin","ethereum"))!!.toMutableSet()
 private lateinit var body:LinearLayout
 private fun label(s:String,size:Float=14f)=TextView(this).apply{text=s;textSize=size;setTextColor(Color.WHITE);setPadding(8,8,8,8)}
 private fun page(title:String){
  val root=LinearLayout(this).apply{orientation=1;setPadding(18,20,18,12);setBackgroundColor(Color.rgb(12,16,32))}
  root.addView(label("✦ CryptoScope AI",24f))
  val nav=LinearLayout(this)
  listOf("Market","Watchlist","History","AI Reports").forEach{n->nav.addView(Button(this).apply{text=n;setOnClickListener{when(n){"Market"->market();"Watchlist"->watchlist();"History"->history();"AI Reports"->reports()}}})}
  root.addView(nav);root.addView(label(title,20f));body=LinearLayout(this).apply{orientation=1}
  val sc=ScrollView(this);sc.addView(body);root.addView(sc,LinearLayout.LayoutParams(-1,0,1f))
  root.addView(label("30-minute monitoring · Android may defer background work",10f));setContentView(root)
 }
 override fun onCreate(b:Bundle?){super.onCreate(b);window.statusBarColor=Color.rgb(12,16,32)
  WorkManager.getInstance(this).enqueueUniquePeriodicWork("cs-monitor",ExistingPeriodicWorkPolicy.UPDATE,PeriodicWorkRequestBuilder<Monitor>(30,TimeUnit.MINUTES).build())
  market()
  if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=0)requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),1)
 }
 private fun card(s:String){body.addView(label(s).apply{setBackgroundColor(Color.rgb(27,35,55));textSize=14f})}
 private fun market(){page("Live INR market");card("Loading…");CoroutineScope(Dispatchers.IO).launch{try{
  val raw=http.newCall(Request.Builder().url("https://api.coingecko.com/api/v3/simple/price?ids="+chosen.joinToString(",")+"&vs_currencies=inr&include_24hr_change=true&include_market_cap=true&include_24hr_vol=true").build()).execute().use{it.body?.string()?: "{}"}
  val data=JSONObject(raw);withContext(Dispatchers.Main){body.removeAllViews();chosen.forEach{id->val d=data.optJSONObject(id);if(d!=null)card("${coins[id]}\n₹${d.optDouble("inr")} · 24h ${"%.2f".format(d.optDouble("inr_24h_change"))}%\nMarket cap ₹${d.optDouble("inr_market_cap")}\nVolume ₹${d.optDouble("inr_24h_vol")}")else card("${coins[id]}: no data")}}
 }catch(e:Exception){withContext(Dispatchers.Main){body.removeAllViews();card("Market data unavailable: ${e.message}")}}}}
 private fun watchlist(){page("Select cryptocurrencies");val boxes=mutableMapOf<String,CheckBox>();coins.forEach{(id,n)->val c=CheckBox(this).apply{text=n;setTextColor(-1);isChecked=id in chosen};boxes[id]=c;body.addView(c)}
 body.addView(Button(this).apply{text="Save";setOnClickListener{val s=boxes.filterValues{it.isChecked}.keys;if(s.isNotEmpty())prefs.edit().putStringSet("watch",s).apply();market()}})}
 private fun history(){page("Historical charts · INR");listOf(30,90,180,365).forEach{days->body.addView(Button(this).apply{text="$days days";setOnClickListener{historyFor(days)}})};historyFor(180)}
 private fun historyFor(days:Int){body.removeViews(0,body.childCount);chosen.forEach{id->body.addView(label(coins[id]?:id,16f));val chart=Chart(this);body.addView(chart,LinearLayout.LayoutParams(-1,300));CoroutineScope(Dispatchers.IO).launch{try{
  val raw=http.newCall(Request.Builder().url("https://api.coingecko.com/api/v3/coins/$id/market_chart?vs_currency=inr&days=$days&interval=daily").build()).execute().use{it.body?.string()?: "{}"};val a=JSONObject(raw).optJSONArray("prices");val pts=mutableListOf<Float>();if(a!=null)for(i in 0 until a.length())pts.add(a.getJSONArray(i).optDouble(1).toFloat());withContext(Dispatchers.Main){chart.points=pts;chart.invalidate()}
 }catch(_:Exception){}}}}
 private fun reports(){page("Historical research");chosen.forEach{id->val box=LinearLayout(this).apply{orientation=1};body.addView(box);box.addView(label(coins[id]?:id,16f));box.addView(label("Calculating historical statistics…"));CoroutineScope(Dispatchers.IO).launch{try{
  val raw=http.newCall(Request.Builder().url("https://api.coingecko.com/api/v3/coins/$id/market_chart?vs_currency=inr&days=180&interval=daily").build()).execute().use{it.body?.string()?: "{}"};val a=JSONObject(raw).optJSONArray("prices");val p=mutableListOf<Double>();if(a!=null)for(i in 0 until a.length())p.add(a.getJSONArray(i).optDouble(1));val r=report(p);withContext(Dispatchers.Main){box.removeAllViews();box.addView(label(coins[id]?:id,16f));box.addView(label(r))}
 }catch(e:Exception){withContext(Dispatchers.Main){box.addView(label("Report unavailable: ${e.message}"))}}}}
 val endpoint=prefs.getString("cloud","")?:"";body.addView(EditText(this).apply{hint="Cloudflare Worker URL";setText(endpoint);setTextColor(-1);setHintTextColor(0xffaaaaaa.toInt());tag="cloudUrl"})
 body.addView(Button(this).apply{text="Save cloud URL";setOnClickListener{val e=body.findViewWithTag<EditText>("cloudUrl").text.toString().trim();prefs.edit().putString("cloud",e).apply();Toast.makeText(this@MainActivity,"Saved",0).show()}})
 body.addView(Button(this).apply{text="Fetch latest cloud AI report";setOnClickListener{val e=prefs.getString("cloud","")?:"";if(e.isBlank()){Toast.makeText(this@MainActivity,"Enter cloud URL first",0).show()}else CoroutineScope(Dispatchers.IO).launch{try{val raw=http.newCall(Request.Builder().url(e.trimEnd('/')+"/latest").build()).execute().use{it.body?.string()?: "{}"};val j=JSONObject(raw);withContext(Dispatchers.Main){card(j.optString("educational_report","No report yet"))}}catch(ex:Exception){withContext(Dispatchers.Main){card("Cloud report error: ${ex.message}")}}}}})
 }
 private fun report(p:List<Double>):String{if(p.size<3)return "Insufficient history.";val ret=(p.last()/p.first()-1)*100;val rs=p.zipWithNext{a,b->if(a>0)(b/a-1)*100 else 0.0};val m=rs.average();val vol=kotlin.math.sqrt(rs.map{(it-m)*(it-m)}.average());var peak=p.first();var dd=0.0;p.forEach{peak=maxOf(peak,it);if(peak>0)dd=minOf(dd,(it/peak-1)*100)}
 return "180-day change: ${"%.1f".format(ret)}%.\nEstimated daily volatility: ${"%.2f".format(vol)}%.\nMaximum drawdown: ${"%.1f".format(dd)}%.\nThese describe past data only. They cannot predict future prices or establish safety. Educational research, not financial advice."}
}
class Chart(c:Context):View(c){var points:List<Float> = emptyList();override fun onDraw(c:Canvas){super.onDraw(c);val p=Paint(3).apply{color=0xff55d6cf.toInt();strokeWidth=4f;style=Paint.Style.STROKE};if(points.size<2)return;val lo=points.minOrNull()?:0f;val hi=points.maxOrNull()?:1f;val range=(hi-lo).takeIf{it>0}?:1f;val path=Path();points.forEachIndexed{i,v->val x=8f+(width-16f)*i/(points.size-1);val y=height-12f-(v-lo)/range*(height-24f);if(i==0)path.moveTo(x,y)else path.lineTo(x,y)};c.drawPath(path,p)}}
class Monitor(c:Context,p:WorkerParameters):CoroutineWorker(c,p){override suspend fun doWork():Result=withContext(Dispatchers.IO){try{
 val prefs=applicationContext.getSharedPreferences("cs",0);val ids=prefs.getStringSet("watch",setOf("bitcoin","ethereum"))!!.joinToString(",");val raw=http.newCall(Request.Builder().url("https://api.coingecko.com/api/v3/simple/price?ids=$ids&vs_currencies=inr&include_24hr_change=true").build()).execute().use{it.body?.string()?: "{}"};val d=JSONObject(raw);val old=JSONObject(prefs.getString("previous","{}")?: "{}");val now=JSONObject();var alert=false;val it=d.keys();while(it.hasNext()){val id=it.next();val x=d.optJSONObject(id)?.optDouble("inr_24h_change",0.0)?:0.0;if(old.has(id)&&abs(x-old.optDouble(id))>=3)alert=true;now.put(id,x)};prefs.edit().putString("previous",now.toString()).apply();if(alert)sendMarketAlert();Result.success()
 }catch(_:Exception){Result.retry()}}
 private fun sendMarketAlert(){val ctx=applicationContext;val nm=ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager;if(android.os.Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(NotificationChannel("market","Market alerts",NotificationManager.IMPORTANCE_DEFAULT));nm.notify(1,NotificationCompat.Builder(ctx,"market").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("CryptoScope market change").setContentText("A watched asset's 24-hour change reading shifted notably. Review the data.").build())}
}
