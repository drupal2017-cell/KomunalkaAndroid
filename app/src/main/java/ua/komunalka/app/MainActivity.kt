package ua.komunalka.app

import android.app.Activity
import android.app.AlertDialog
import android.content.DialogInterface
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("komunalka", MODE_PRIVATE) }
    private var address = 0
    private var data = JSONObject()
    private lateinit var root: LinearLayout
    private val green = Color.rgb(22,105,189)
    private val dark = Color.rgb(28,39,52)
    private val pale = Color.rgb(245,247,250)
    private val accent = Color.rgb(54,112,190)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        load()
        showHome()
    }
    private fun load() {
        data = try { JSONObject(prefs.getString("data", "{}") ?: "{}") } catch (_:Exception) { JSONObject() }
        for (i in 0..1) if (!data.has("a$i")) data.put("a$i", defaultAddress())
    }
    private fun defaultAddress() = JSONObject().apply {
        put("name", "Адрес")
        put("day", 0.0); put("night", 0.0); put("water", 0.0); put("gas", 0.0)
        put("tariffDay", 4.32); put("tariffNight", 2.16); put("tariffWater", 0.0); put("tariffGas", 0.0)
        put("nightEnabled", true)
        put("fixed", JSONObject().apply {
            put("Мусор",0.0); put("ОСББ",0.0); put("Доставка газа",0.0); put("Домофон",0.0); put("Интернет",0.0)
        })
        put("last", JSONObject().apply { put("day",0.0);put("night",0.0);put("water",0.0);put("gas",0.0) })
        put("history", JSONArray())
    }
    private fun save() { prefs.edit().putString("data", data.toString()).apply() }
    private fun addr() = data.getJSONObject("a$address")
    private fun makeRoot() {
        root = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(pale); setPadding(20,18,20,22) }
        val sc = ScrollView(this); sc.addView(root); setContentView(sc)
    }
    private fun title(t:String) { root.addView(TextView(this).apply { text=t; textSize=27f; setTextColor(dark); setTypeface(null,1); setPadding(0,8,0,18) }) }
    private fun button(t:String, action:()->Unit, primary:Boolean=false) {
        val b=Button(this).apply { text=t; textSize=16f; isAllCaps=false; setPadding(14,10,14,10); setOnClickListener { action() } }
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(if(primary) green else Color.rgb(225,232,240)))
        b.setTextColor(if(primary) Color.WHITE else dark)
        root.addView(b, LinearLayout.LayoutParams(-1,-2).apply { setMargins(0,6,0,8) })
    }
    private fun label(t:String) { root.addView(TextView(this).apply { text=t; textSize=16f; setTextColor(dark); setPadding(0,10,0,4) }) }
    private fun field(t:String, value:String):EditText {
        return rowField(t,value,true)
    }
    private fun textField(t:String, value:String):EditText {
        return rowField(t,value,false)
    }
    private fun rowField(t:String,value:String,numeric:Boolean):EditText {
        val row=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; setPadding(0,3,0,3) }
        row.addView(TextView(this).apply { text=t; textSize=15f; setTextColor(dark) },LinearLayout.LayoutParams(0,-2,1f))
        val edit=EditText(this).apply { setText(value); textSize=16f; setSingleLine(true); gravity=Gravity.END; setPadding(10,5,10,5); backgroundTintList=android.content.res.ColorStateList.valueOf(Color.rgb(190,202,216)); if(numeric) inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL }
        row.addView(edit,LinearLayout.LayoutParams(130,-2)); root.addView(row); return edit
    }
    private fun num(o:JSONObject,k:String)=o.optDouble(k,0.0)
    private fun money(v:Double)=String.format(Locale("ru"),"%.2f грн",v)
    private fun showHome() {
        makeRoot(); title("Коммуналка")
        label("Сколько платить за месяц")
        var total=0.0
        for(i in 0..1) total+=monthTotal(data.getJSONObject("a$i"))
        root.addView(TextView(this).apply { text=money(total); textSize=30f; setTextColor(green); setTypeface(null,1); setPadding(0,8,0,20) })
        for(i in 0..1) {
            val a=data.getJSONObject("a$i")
            button("${a.optString("name","Адрес")}  •  ${money(monthTotal(a))}", { address=i; showAddress() }, true)
        }
        button("История платежей", { showHistory() })
        button("Настройки адресов и тарифов", { showSettings() })
        button("Резервная копия на Google Диск", { backup() })
        button("Восстановить из резервной копии", { restore() })
        label("Данные сохраняются на телефоне. Для переноса используйте резервную копию.")
    }
    private fun monthTotal(a:JSONObject):Double {
        val last=a.optJSONObject("last") ?: JSONObject()
        val d=(num(a,"day")-num(last,"day")).coerceAtLeast(0.0)
        val n=if(a.optBoolean("nightEnabled",true)) (num(a,"night")-num(last,"night")).coerceAtLeast(0.0) else 0.0
        val w=(num(a,"water")-num(last,"water")).coerceAtLeast(0.0)
        val g=(num(a,"gas")-num(last,"gas")).coerceAtLeast(0.0)
        var total=d*num(a,"tariffDay")+n*num(a,"tariffNight")+w*num(a,"tariffWater")+g*num(a,"tariffGas")
        val f=a.optJSONObject("fixed") ?: JSONObject()
        for(k in f.keys()) total+=f.optDouble(k,0.0)
        return total
    }
    private fun showAddress() {
        val a=addr(); val last=a.optJSONObject("last") ?: JSONObject()
        makeRoot(); title(a.optString("name","Адрес"))
        label("Внесите новые показания счётчиков")
        val day=field("Электричество — день (предыдущие: ${num(last,"day")})",num(a,"day").toString())
        var night:EditText?=null
        if(a.optBoolean("nightEnabled",true)) night=field("Электричество — ночь (предыдущие: ${num(last,"night")})",num(a,"night").toString())
        val water=field("Вода (предыдущие: ${num(last,"water")})",num(a,"water").toString())
        val gas=field("Газ (предыдущие: ${num(last,"gas")})",num(a,"gas").toString())
        button("Рассчитать", {
            try {
                a.put("day",parse(day)); if(night!=null) a.put("night",parse(night)); a.put("water",parse(water)); a.put("gas",parse(gas))
                save(); showResult()
            } catch(e:Exception) { Toast.makeText(this,"Проверьте показания — нужны числа",Toast.LENGTH_LONG).show() }
        },true)
        button("Назад", { showHome() })
    }
    private fun parse(e:EditText)=e.text.toString().replace(",",".").toDouble()
    private fun showResult() {
        val a=addr(); val last=a.optJSONObject("last") ?: JSONObject()
        makeRoot(); title("Расчёт за месяц")
        val lines= mutableListOf<Pair<String,Double>>()
        fun add(name:String, current:String, previous:String, tariff:String) {
            val usage=(num(a,current)-num(last,previous)).coerceAtLeast(0.0)
            lines.add("$name: $usage × ${num(a,tariff)}" to usage*num(a,tariff))
        }
        add("Свет — день","day","day","tariffDay")
        if(a.optBoolean("nightEnabled",true)) add("Свет — ночь","night","night","tariffNight")
        add("Вода","water","water","tariffWater"); add("Газ","gas","gas","tariffGas")
        val fixed=a.optJSONObject("fixed") ?: JSONObject()
        for(k in fixed.keys()) lines.add(k to fixed.optDouble(k,0.0))
        var total=0.0
        for((name,value) in lines) { total+=value; label(name); root.addView(TextView(this).apply { text=money(value); textSize=20f; setTextColor(dark) }) }
        label("ИТОГО К ОПЛАТЕ"); root.addView(TextView(this).apply { text=money(total); textSize=32f; setTextColor(green); setTypeface(null,1); setPadding(0,8,0,20) })
        button("Сохранить месяц", {
            val input=EditText(this).apply { setText(SimpleDateFormat("MMMM yyyy",Locale("ru")).format(Date()).replaceFirstChar { it.uppercase() }); hint="Например: июль 2026" }
            AlertDialog.Builder(this).setTitle("Название месяца").setView(input).setPositiveButton("Сохранить", { _: DialogInterface, _: Int ->
                val hist=a.optJSONArray("history") ?: JSONArray()
                hist.put(JSONObject().apply { put("date",input.text.toString().ifBlank { "Месяц" });put("total",total);put("details",lines.joinToString("\n") { "${it.first}: ${money(it.second)}" });put("day",num(a,"day"));put("night",num(a,"night"));put("water",num(a,"water"));put("gas",num(a,"gas")) })
                a.put("history",hist)
                a.put("last",JSONObject().apply { put("day",num(a,"day"));put("night",num(a,"night"));put("water",num(a,"water"));put("gas",num(a,"gas")) })
                save(); Toast.makeText(this,"Месяц сохранён, показания перенесены",Toast.LENGTH_LONG).show(); showHome()
            }).setNegativeButton("Отмена", null).show()
        },true)
        button("Изменить показания", { showAddress() })
        button("На главную", { showHome() })
    }
    private fun showSettings() {
        makeRoot(); title("Настройки")
        for(i in 0..1) {
            address=i; val a=addr()
            label("Адрес ${i+1}")
            val name=textField("Название адреса",a.optString("name","Адрес"))
            val lightRow=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
            val td=field("Свет день",num(a,"tariffDay").toString())
            val night=CheckBox(this).apply { text="Ночной счётчик"; textSize=14f; isChecked=a.optBoolean("nightEnabled",true) }
            lightRow.addView(night); root.addView(lightRow)
            val tn=field("Свет ночь",num(a,"tariffNight").toString())
            val tw=field("Тариф воды",num(a,"tariffWater").toString())
            val tg=field("Тариф газа",num(a,"tariffGas").toString())
            val f=a.getJSONObject("fixed")
            val edits= mutableMapOf<String,EditText>()
            for(k in f.keys()) edits[k]=field("$k / мес.",f.optDouble(k,0.0).toString())
            button("Сохранить настройки адреса ${i+1}", {
                try { a.put("name",name.text.toString().ifBlank{"Адрес ${i+1}"});a.put("tariffDay",parse(td));a.put("tariffNight",parse(tn));a.put("tariffWater",parse(tw));a.put("tariffGas",parse(tg));a.put("nightEnabled",night.isChecked);for((k,e) in edits)f.put(k,parse(e));save();Toast.makeText(this,"Сохранено",Toast.LENGTH_SHORT).show();showHome() }
                catch(e:Exception){Toast.makeText(this,"Проверьте тарифы",Toast.LENGTH_LONG).show()}
            },true)
        }
        button("Назад", { showHome() })
    }
    private fun showHistory() {
        makeRoot(); title("История платежей")
        for(i in 0..1) {
            label(data.getJSONObject("a$i").optString("name","Адрес ${i+1}"))
            val h=data.getJSONObject("a$i").optJSONArray("history") ?: JSONArray()
            for(j in h.length()-1 downTo 0) { val x=h.getJSONObject(j); button("✎ ${x.optString("date")} — ${money(x.optDouble("total"))}", {
                val name=EditText(this).apply { setText(x.optString("date")); hint="Название месяца" }
                val amount=EditText(this).apply { setText(x.optDouble("total").toString()); hint="Итого грн"; inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL }
                val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(20,0,20,0); addView(name); addView(amount) }
                AlertDialog.Builder(this).setTitle("Редактировать запись").setView(box).setPositiveButton("Сохранить", { _: DialogInterface, _: Int -> x.put("date",name.text.toString());x.put("total",amount.text.toString().replace(",",".").toDoubleOrNull() ?: x.optDouble("total"));save();showHistory() }).setNegativeButton("Отмена",null).show()
            }); root.addView(TextView(this).apply { text=x.optString("details"); textSize=14f; setTextColor(dark); setPadding(10,0,10,8) }) }
        }
        button("Назад",{showHome()})
    }
    private fun backup() {
        val intent=Intent(Intent.ACTION_CREATE_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE);type="application/json";putExtra(Intent.EXTRA_TITLE,"Komunalka_backup.json") }
        startActivityForResult(intent,10)
    }
    private fun restore() {
        val intent=Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE);type="application/json" }
        startActivityForResult(intent,11)
    }
    override fun onActivityResult(requestCode:Int,resultCode:Int,dataIntent:Intent?) {
        super.onActivityResult(requestCode,resultCode,dataIntent)
        if(resultCode!=RESULT_OK || dataIntent?.data==null)return
        try {
            val uri=dataIntent.data!!
            if(requestCode==10) contentResolver.openOutputStream(uri)?.use { it.write(data.toString(2).toByteArray()) }
            if(requestCode==11) { val s=contentResolver.openInputStream(uri)!!.bufferedReader().readText();data=JSONObject(s);save();showHome();Toast.makeText(this,"Резервная копия восстановлена",Toast.LENGTH_LONG).show() }
        } catch(e:Exception){Toast.makeText(this,"Не удалось обработать файл",Toast.LENGTH_LONG).show()}
    }
}
