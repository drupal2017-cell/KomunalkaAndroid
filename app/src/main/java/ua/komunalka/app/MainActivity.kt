package ua.komunalka.app
import android.app.*
import android.content.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity: Activity(){
 private val pref by lazy{getSharedPreferences("komunalka",MODE_PRIVATE)}
 private var db=JSONObject(); private var current=0
 private val blue=Color.rgb(20,80,190); private val navy=Color.rgb(19,42,70); private val bg=Color.rgb(239,243,251); private val ink=Color.rgb(26,35,48)
 private val labels=listOf("Свет день","Свет ночь","Вода","Доставка воды","Газ","Доставка газа","Мусор","Домофон","ОСББ","Интернет")
 private val keys=listOf("day","night","water","waterDelivery","gas","gasDelivery","trash","intercom","osbb","internet")
 private lateinit var page:LinearLayout
 override fun onCreate(b:Bundle?){super.onCreate(b);db=try{JSONObject(pref.getString("db","{}")!!)}catch(e:Exception){JSONObject()};for(i in 0..1)if(!db.has("a$i"))db.put("a$i",newAddress(i));save();home()}
 private fun newAddress(i:Int)=JSONObject().apply{put("name","Адрес ${i+1}");put("night",true);put("tariffs",JSONObject().apply{keys.forEach{put(it,"0")}});put("last",JSONObject().apply{keys.forEach{put(it,0.0)}});put("history",JSONArray())}
 private fun a()=db.getJSONObject("a$current")
 private fun save(){pref.edit().putString("db",db.toString()).apply()}
 private fun shape(color:Int,r:Float=20f,stroke:Int=0)=GradientDrawable().apply{setColor(color);cornerRadius=r;if(stroke!=0)setStroke(1,stroke)}
 private fun setup(title:String){
  val sc=ScrollView(this);sc.setBackgroundColor(bg);page=LinearLayout(this).apply{orientation=1;setPadding(16,12,16,20)};sc.addView(page);setContentView(sc)
  val top=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL;setPadding(4,8,4,16)}
  val t=TextView(this).apply{text="⌂   $title";textSize=25f;setTextColor(navy);setTypeface(null,Typeface.BOLD)}
  top.addView(t,LinearLayout.LayoutParams(0,-2,1f));top.addView(TextView(this).apply{text="⚙";textSize=26f;setTextColor(navy)});page.addView(top)
 }
 private fun text(s:String,size:Float=16f,bold:Boolean=false,color:Int=ink)=TextView(this).apply{text=s;textSize=size;setTextColor(color);if(bold)setTypeface(null,Typeface.BOLD);setPadding(4,6,4,6)}
 private fun card():LinearLayout=LinearLayout(this).apply{orientation=1;setPadding(14,12,14,12);background=shape(Color.WHITE,24f,Color.rgb(222,228,238));elevation=2f}
 private fun button(s:String,primary:Boolean=false,fn:()->Unit){val b=Button(this).apply{text=s;textSize=16f;isAllCaps=false;setTypeface(null,Typeface.BOLD);setTextColor(if(primary)Color.WHITE else navy);background=shape(if(primary)blue else Color.rgb(224,232,246),18f);setOnClickListener{fn()}};page.addView(b,LinearLayout.LayoutParams(-1,58).apply{setMargins(0,6,0,8)})}
 private fun home(){
  setup("Комуналка");val c=card();c.addView(text("Выберите адрес",17f,true));for(i in 0..1){val b=Button(this).apply{text=db.getJSONObject("a$i").optString("name")+"   ›";isAllCaps=false;textSize=18f;setTextColor(navy);background=shape(Color.rgb(240,245,252),16f);setOnClickListener{current=i;entry()}};c.addView(b)};page.addView(c)
  button("▦   История месяцев"){history()};button("⚙   Тарифы и настройки"){settings()};button("☁   Резервная копия"){backup()}
 }
 private fun entry(){
  setup(a().optString("name"));val c=card();c.addView(text("Показания",20f,true,blue))
  val night=CheckBox(this).apply{text="Есть ночной счётчик";isChecked=a().optBoolean("night",true);textSize=15f;setTextColor(ink)};c.addView(night)
  val fields=mutableMapOf<String,EditText>()
  for(i in labels.indices){if(i==1&&!night.isChecked)continue
   val row=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL;setPadding(0,5,0,5)}
   val lab=TextView(this).apply{text=labels[i];textSize=17f;setTypeface(null,Typeface.BOLD);setTextColor(navy)}
   row.addView(lab,LinearLayout.LayoutParams(0,-2,1.15f))
   val e=EditText(this).apply{hint="Ввести значение";textSize=18f;setSingleLine();inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL;setPadding(10,8,10,8);background=shape(Color.WHITE,12f,Color.rgb(175,188,207))}
   row.addView(e,LinearLayout.LayoutParams(0,52,1f));c.addView(row);fields[keys[i]]=e
  };page.addView(c)
  button("▣   Сохранить месяц",true){val values=JSONObject();keys.forEach{values.put(it,fields[it]?.text?.toString()?.trim()?: "")};val name=EditText(this).apply{setText(SimpleDateFormat("MMMM yyyy",Locale("ru")).format(Date()).replaceFirstChar{it.uppercase()});textSize=19f};AlertDialog.Builder(this).setTitle("Название месяца").setView(name).setPositiveButton("Сохранить"){_,_->val total=calc(values,a().getJSONObject("last"));val h=a().getJSONArray("history");h.put(JSONObject().apply{put("title",name.text.toString());put("values",values);put("last",JSONObject(a().getJSONObject("last").toString()));put("night",night.isChecked);put("total",total)});a().put("last",snapshot(values));a().put("night",night.isChecked);save();home()}.setNegativeButton("Отмена",null).show()}
  button("Тарифы"){settings()};button("На главную"){home()}
 }
 private fun snapshot(v:JSONObject)=JSONObject().apply{keys.forEach{k->put(k,v.optString(k,"").replace(",",".").toDoubleOrNull()?:0.0)}}
 private fun calc(v:JSONObject,last:JSONObject):Double{var total=0.0;val t=a().getJSONObject("tariffs");keys.forEachIndexed{i,k->val now=v.optString(k,"").replace(",",".").toDoubleOrNull()?:0.0;val rate=t.optString(k,"0").replace(",",".").toDoubleOrNull()?:0.0;val use=if(i in listOf(0,1,2,4))(now-last.optDouble(k)).coerceAtLeast(0.0) else now;if(i!=1||a().optBoolean("night",true))total+=use*rate};return total}
 private fun history(){setup("История");for(i in 0..1){current=i;val c=card();c.addView(text(a().optString("name"),18f,true));val h=a().getJSONArray("history");for(j in h.length()-1 downTo 0){val x=h.getJSONObject(j);val b=Button(this).apply{text="▦   ${x.optString("title")}     ${"%.2f".format(x.optDouble("total"))} грн   ›";isAllCaps=false;textSize=16f;setTextColor(navy);background=shape(Color.rgb(243,247,253),14f);setOnClickListener{edit(i,j)}};c.addView(b)};page.addView(c)};button("На главную"){home()}}
 private fun edit(addr:Int,index:Int){current=addr;val x=a().getJSONArray("history").getJSONObject(index);setup("Редактировать месяц");val c=card();val title=EditText(this).apply{setText(x.optString("title"));hint="Название месяца";textSize=20f};c.addView(text("Название месяца",16f,true));c.addView(title);val night=CheckBox(this).apply{text="Есть ночной счётчик";isChecked=x.optBoolean("night",true);setTextColor(ink)};c.addView(night);val v=x.getJSONObject("values");val edits=mutableMapOf<String,EditText>();for(i in labels.indices){if(i==1&&!night.isChecked)continue;c.addView(text(labels[i],17f,true,navy));val e=EditText(this).apply{setText(v.optString(keys[i],""));textSize=18f;hint="Показания / сумма";inputType=2 or 8192};c.addView(e);edits[keys[i]]=e};page.addView(c);button("✓   Сохранить изменения",true){val nv=JSONObject();keys.forEach{nv.put(it,edits[it]?.text?.toString()?:v.optString(it,""))};x.put("title",title.text.toString());x.put("values",nv);x.put("night",night.isChecked);x.put("total",calc(nv,x.optJSONObject("last")?:a().getJSONObject("last")));save();history()};button("Отмена"){history()}}
 private fun settings(){setup("Тарифы");for(i in 0..1){current=i;val c=card();val name=EditText(this).apply{setText(a().optString("name"));hint="Название адреса";textSize=18f};c.addView(name);val t=a().getJSONObject("tariffs");val es=mutableMapOf<String,EditText>();for(k in keys){val row=LinearLayout(this).apply{orientation=0;gravity=Gravity.CENTER_VERTICAL};row.addView(text(labels[keys.indexOf(k)],16f,true),LinearLayout.LayoutParams(0,-2,1f));val e=EditText(this).apply{setText(t.optString(k,"0"));hint="Тариф";textSize=18f;inputType=2 or 8192};row.addView(e,LinearLayout.LayoutParams(110,50));c.addView(row);es[k]=e};page.addView(c);button("Сохранить ${name.text}",true){a().put("name",name.text.toString());es.forEach{(k,e)->t.put(k,e.text.toString())};save();Toast.makeText(this,"Сохранено",0).show()}};button("Назад"){home()}}
 private fun backup(){val intent=Intent(Intent.ACTION_CREATE_DOCUMENT).apply{addCategory(Intent.CATEGORY_OPENABLE);type="application/json";putExtra(Intent.EXTRA_TITLE,"Komunalka_backup.json")};startActivityForResult(intent,1)}
 override fun onActivityResult(r:Int,c:Int,d:Intent?){super.onActivityResult(r,c,d);if(r==1&&c==RESULT_OK&&d?.data!=null)try{contentResolver.openOutputStream(d.data!!)?.use{it.write(db.toString(2).toByteArray())}}catch(e:Exception){Toast.makeText(this,"Не удалось сохранить копию",1).show()}}
}
