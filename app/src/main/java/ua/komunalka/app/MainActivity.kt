package ua.komunalka.app

import android.app.*
import android.content.*
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("komunalka_v2", MODE_PRIVATE) }
    private var data = JSONObject()
    private var address = 0
    private val blue = Color.rgb(21,84,192)
    private val navy = Color.rgb(20,43,73)
    private val bg = Color.rgb(239,243,251)
    private val ink = Color.rgb(28,35,48)
    private val services = listOf("Свет день","Свет ночь","Вода","Доставка воды","Газ","Доставка газа","Мусор","Домофон","ОСББ","Интернет")
    private val keys = listOf("day","night","water","waterDelivery","gas","gasDelivery","trash","intercom","osbb","internet")
    private lateinit var root: LinearLayout
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); load(); home() }
    private fun defaultAddress() = JSONObject().apply {
        put("name","Адрес ${address+1}"); put("nightEnabled",true)
        val readings=JSONObject(); val tariffs=JSONObject(); val last=JSONObject()
        keys.forEach { readings.put(it,""); tariffs.put(it,"0"); last.put(it,0.0) }
        put("readings",readings); put("tariffs",tariffs); put("last",last); put("history",JSONArray())
    }
    private fun load() {
        data=try { JSONObject(prefs.getString("data","{}") ?: "{}") } catch(_:Exception){JSONObject()}
        for(i in 0..1) if(!data.has("a$i")) { address=i; data.put("a$i",defaultAddress()) }
    }
    private fun save(){prefs.edit().putString("data",data.toString()).apply()}
    private fun addr()=data.getJSONObject("a$address")
    private fun money(v:Double)=String.format(Locale.US,"%,.2f грн",v).replace(',',' ')
    private fun makeRoot(){
        root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(16,14,16,18);setBackgroundColor(bg)}
        val scroll=ScrollView(this);scroll.addView(root);setContentView(scroll)
    }
    private fun heading(s:String){root.addView(TextView(this).apply{text=s;textSize=26f;setTypeface(null,1);setTextColor(navy);setPadding(2,8,2,16)})}
    private fun label(s:String,bold:Boolean=false,size:Float=16f){root.addView(TextView(this).apply{text=s;textSize=size;setTextColor(ink);if(bold)setTypeface(null,1);setPadding(2,8,2,4)})}
    private fun btn(s:String,primary:Boolean=false,action:()->Unit){
        val b=Button(this).apply{text=s;textSize=16f;isAllCaps=false;setTextColor(if(primary)Color.WHITE else navy);setOnClickListener{action()};backgroundTintList=android.content.res.ColorStateList.valueOf(if(primary)blue else Color.rgb(220,229,243))}
        root.addView(b,LinearLayout.LayoutParams(-1,-2).apply{setMargins(0,6,0,8)})
    }
    private fun card():LinearLayout=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(14,10,14,10);background=android.graphics.drawable.GradientDrawable().apply{setColor(Color.WHITE);cornerRadius=22f;setStroke(1,Color.rgb(220,226,237))}}
    private fun home(){
        makeRoot();heading("⌂  Комуналка")
        label("Выберите адрес",true)
        for(i in 0..1){val a=data.getJSONObject("a$i");btn("${a.optString("name")}   ›",true){address=i;entry()}}
        btn("История месяцев"){history()}
        btn("Тарифы и настройки"){settings()}
        btn("Резервная копия / восстановление"){backupMenu()}
        label("Данные хранятся на телефоне",false,13f)
    }
    private fun entry(){
        val a=addr();val r=a.getJSONObject("readings");val last=a.getJSONObject("last")
        makeRoot();heading("⌂  ${a.optString("name")}")
        label("Показания",true,20f)
        val night=CheckBox(this).apply{text="Есть ночной счётчик";textSize=15f;isChecked=a.optBoolean("nightEnabled",true);setTextColor(ink)}
        root.addView(night)
        val edits=mutableMapOf<String,EditText>()
        for(i in services.indices){
            if(i==1&&!night.isChecked) continue
            val row=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(0,4,0,6)}
            row.addView(TextView(this).apply{text=services[i];textSize=18f;setTypeface(null,1);setTextColor(navy);setPadding(2,2,2,2)})
            val e=EditText(this).apply{hint="Новые показания / сумма";textSize=20f;setSingleLine(true);inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL;setText(r.optString(keys[i],""));setPadding(12,8,12,8);backgroundTintList=android.content.res.ColorStateList.valueOf(Color.rgb(170,185,207))}
            row.addView(e,LinearLayout.LayoutParams(-1,-2));root.addView(row);edits[keys[i]]=e
        }
        btn("Сохранить месяц",true){
            try{
                val current=JSONObject()
                keys.forEach{ k-> current.put(k,edits[k]?.text?.toString()?.trim() ?: r.optString(k,"")) }
                val titleInput=EditText(this).apply{setText(SimpleDateFormat("MMMM yyyy",Locale("ru")).format(Date()).replaceFirstChar{it.uppercase()});hint="Например: Июль 2026"}
                AlertDialog.Builder(this).setTitle("Название месяца").setView(titleInput).setPositiveButton("Сохранить"){_,_->
                    val total=calculate(a,current)
                    val h=a.getJSONArray("history")
                    h.put(JSONObject().apply{put("title",titleInput.text.toString().ifBlank{"Месяц"});put("readings",current);put("total",total);put("last",JSONObject(a.getJSONObject("last").toString()));put("nightEnabled",night.isChecked)})
                    a.put("last",meterSnapshot(a,current));a.put("readings",JSONObject());keys.forEach{a.getJSONObject("readings").put(it,"")}
                    a.put("nightEnabled",night.isChecked);save();showSaved(total)
                }.setNegativeButton("Отмена",null).show()
            }catch(_:Exception){Toast.makeText(this,"Проверьте введённые значения",Toast.LENGTH_LONG).show()}
        }
        btn("Тарифы"){settings()};btn("На главную"){home()}
    }
    private fun meterSnapshot(a:JSONObject,r:JSONObject):JSONObject{
        val out=JSONObject();for(k in keys)out.put(k,r.optString(k,"").replace(",",".").toDoubleOrNull()?:0.0);return out
    }
    private fun calculate(a:JSONObject,r:JSONObject,previous:JSONObject=a.getJSONObject("last")):Double{
        val last=previous;val t=a.getJSONObject("tariffs");var sum=0.0
        keys.forEachIndexed{i,k->
            val now=r.optString(k,"").replace(",",".").toDoubleOrNull()?:0.0
            val tariff=t.optString(k,"0").replace(",",".").toDoubleOrNull()?:0.0
            val amount=if(i in listOf(0,1,2,4)) (now-last.optDouble(k,0.0)).coerceAtLeast(0.0) else now
            if(i!=1||a.optBoolean("nightEnabled",true))sum+=amount*tariff
        };return sum
    }
    private fun showSaved(total:Double){makeRoot();heading("Месяц сохранён");label("Итого к оплате",true);label(money(total),true,30f);label("Поля показаний очищены — можно вводить следующий месяц.");btn("На главную",true){home()};btn("История"){history()}}
    private fun history(){
        makeRoot();heading("▦  История месяцев")
        for(i in 0..1){val a=data.getJSONObject("a$i");label(a.optString("name"),true)
            val h=a.getJSONArray("history")
            for(j in h.length()-1 downTo 0){val x=h.getJSONObject(j);btn("${x.optString("title")}   ${money(x.optDouble("total"))}   ›"){address=i;editMonth(j)}}
        };btn("Назад"){home()}
    }
    private fun editMonth(index:Int){
        val a=addr();val h=a.getJSONArray("history");val x=h.getJSONObject(index);val r=x.getJSONObject("readings")
        makeRoot();heading("←  Редактировать месяц")
        val titleEdit=EditText(this).apply{setText(x.optString("title"));hint="Название месяца";textSize=20f};root.addView(titleEdit)
        val edits=mutableMapOf<String,EditText>()
        val night=CheckBox(this).apply{text="Есть ночной счётчик";isChecked=x.optBoolean("nightEnabled",true);setTextColor(ink)};root.addView(night)
        for(i in services.indices){if(i==1&&!night.isChecked)continue;label(services[i],true,18f);val e=EditText(this).apply{setText(r.optString(keys[i],""));hint="Показания / сумма";textSize=20f;inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL};root.addView(e);edits[keys[i]]=e}
        btn("Сохранить изменения",true){
            val nr=JSONObject();keys.forEach{k->nr.put(k,edits[k]?.text?.toString()?.trim()?:r.optString(k,""))}
            x.put("title",titleEdit.text.toString());x.put("readings",nr);x.put("nightEnabled",night.isChecked);x.put("total",calculate(a,nr,x.optJSONObject("last")?:a.getJSONObject("last")));save();history()
        };btn("Отмена"){history()}
    }
    private fun settings(){
        makeRoot();heading("Тарифы и адреса")
        for(i in 0..1){address=i;val a=addr();label("Адрес ${i+1}",true)
            val name=EditText(this).apply{setText(a.optString("name"));hint="Название адреса"};root.addView(name)
            val night=CheckBox(this).apply{text="Есть ночной счётчик";isChecked=a.optBoolean("nightEnabled",true);setTextColor(ink)};root.addView(night)
            val t=a.getJSONObject("tariffs");val edits=mutableMapOf<String,EditText>()
            for(k in keys){label("$k — тариф",true);val e=EditText(this).apply{setText(t.optString(k,"0"));hint="Тариф";textSize=18f;inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL};root.addView(e);edits[k]=e}
            btn("Сохранить адрес ${i+1}",true){a.put("name",name.text.toString().ifBlank{"Адрес ${i+1}"});a.put("nightEnabled",night.isChecked);edits.forEach{(k,e)->t.put(k,e.text.toString().trim().ifBlank{"0"})};save();Toast.makeText(this,"Сохранено",Toast.LENGTH_SHORT).show()}
        };btn("Назад"){home()}
    }
    private fun backupMenu(){AlertDialog.Builder(this).setTitle("Резервная копия").setItems(arrayOf("Сохранить копию в файл / Google Drive","Восстановить из файла")){_,which->
        val intent=Intent(if(which==0)Intent.ACTION_CREATE_DOCUMENT else Intent.ACTION_OPEN_DOCUMENT).apply{addCategory(Intent.CATEGORY_OPENABLE);type="application/json";if(which==0)putExtra(Intent.EXTRA_TITLE,"Komunalka_backup.json")}
        startActivityForResult(intent,if(which==0)10 else 11)
    }.show()}
    override fun onActivityResult(requestCode:Int,resultCode:Int,dataIntent:Intent?){super.onActivityResult(requestCode,resultCode,dataIntent);if(resultCode!=RESULT_OK||dataIntent?.data==null)return;try{val uri=dataIntent.data!!;if(requestCode==10)contentResolver.openOutputStream(uri)?.use{it.write(data.toString(2).toByteArray())};if(requestCode==11){data=JSONObject(contentResolver.openInputStream(uri)!!.bufferedReader().readText());save();home()}}catch(_:Exception){Toast.makeText(this,"Ошибка резервной копии",Toast.LENGTH_LONG).show()}}
}
