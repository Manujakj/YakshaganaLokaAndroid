package com.example.yakshaganaloka

import android.app.*
import android.os.*
import android.media.MediaPlayer
import android.content.*
import android.graphics.Color
import android.net.Uri
import android.view.*
import android.view.inputmethod.EditorInfo
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : Activity() {
    private val red = Color.rgb(139, 0, 0)
    private val gold = Color.rgb(255, 193, 7)
    private val orange = Color.rgb(230, 81, 0)
    private val black = Color.rgb(30, 30, 30)
    private val green = Color.rgb(46, 125, 50)
    private val gray = Color.rgb(96, 96, 96)
    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private lateinit var prefs: SharedPreferences
    private val shows = mutableListOf<Show>()
    private val notifications = mutableListOf<String>()
    private var currentPlayer: MediaPlayer? = null
    private var currentClipId: String? = null
    private val handler = Handler(Looper.getMainLooper())

    data class Show(var id:String, var melaName:String, var title:String, var date:String, var time:String, var location:String, var district:String, var contact:String, var status:String="Scheduled", var description:String="", var cancellationReason:String="", var postponedDate:String="", var postponedTime:String="", var favorite:Boolean=false)
    data class Artist(val name:String, val role:String, val experience:Int, val nativePlace:String, val veshas:List<String>, val bio:String)
    data class Clip(val id:String, val title:String, val artist:String, val category:String, val url:String)

    private val artists = listOf(
        Artist("Gopal Bhat", "Bhagavata", 30, "Udupi", listOf("Bhagavata Style"), "Renowned singer known for powerful storytelling."),
        Artist("Shiva Kumar", "Actor", 15, "Mangaluru", listOf("Rakshasa Vesha", "Raja Vesha"), "Dynamic performer in mythological roles."),
        Artist("Ramesh Rao", "Chende Artist", 20, "Kundapura", listOf("Chende Vaadana"), "Master chende player with energetic rhythm."),
        Artist("Suresh Naik", "Maddale Artist", 12, "Surathkal", listOf("Maddale Rhythm"), "Skilled maddale artist supporting Himmela."),
        Artist("Vasudeva Rao", "Actor", 25, "Karkala", listOf("Kirata Vesha", "Hanumantha Vesha"), "Experienced artist in heroic characters."),
        Artist("Anil Kumar", "Actor", 18, "Bantwal", listOf("Devi Vesha", "Stree Vesha"), "Graceful performer known for expressive roles."),
        Artist("Praveen Shettigar", "Actor", 10, "Udupi", listOf("Rakshasa Vesha"), "Young artist with strong stage presence."),
        Artist("Manjunatha Bhat", "Himmela Artist", 22, "Kateel", listOf("Himmela"), "Expert background musician in Yakshagana troupes.")
    )
    private val clips = listOf(
        Clip("1", "Talamaddale Dialogue", "Gopal Bhat", "Dialogue", "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3"),
        Clip("2", "Bhagavata Song", "Manjunatha Bhat", "Song", "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3"),
        Clip("3", "Chende Beat", "Ramesh Rao", "Beat", "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3"),
        Clip("4", "Maddale Rhythm", "Suresh Naik", "Rhythm", "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-4.mp3"),
        Clip("5", "Yakshagana Entry Music", "Yakshagana Team", "Entry Music", "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-5.mp3")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("yakshagana_loka", MODE_PRIVATE)
        loadShows(); loadNotifications()
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(255,248,225)) }
        setContentView(root)
        buildShell(); showHome()
    }

    override fun onDestroy() { super.onDestroy(); currentPlayer?.release() }

    private fun buildShell() {
        root.removeAllViews()
        val title = TextView(this).apply { text = "🎭 Yakshagana-Loka\nDigital Stage for Coastal Karnataka"; setTextColor(Color.WHITE); textSize = 22f; setPadding(20,20,20,18); setBackgroundColor(red); gravity = Gravity.CENTER }
        root.addView(title)
        val navScroll = HorizontalScrollView(this)
        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(8,8,8,8); setBackgroundColor(black) }
        listOf("Home","Tonight","Schedule","Map","Artists","Radio","Manager","About").forEach { label ->
            nav.addView(button(label) { when(label){"Home"->showHome();"Tonight"->showTonight();"Schedule"->showSchedule();"Map"->showMap();"Artists"->showArtists();"Radio"->showRadio();"Manager"->showManager();else->showAbout()} })
        }
        navScroll.addView(nav); root.addView(navScroll)
        val scroll = ScrollView(this)
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(14,14,14,28) }
        scroll.addView(content); root.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
    }

    private fun showHome() { clear("Home Dashboard")
        val today = today(); val todayShows = shows.filter{it.date==today}; val cancelled = todayShows.count{it.status=="Cancelled"}; val postponed = todayShows.count{it.status=="Postponed"}
        card("Live Update Today", "Scheduled: ${todayShows.count{it.status=="Scheduled"}}   Cancelled: $cancelled   Postponed: $postponed")
        shows.filter{it.status=="Cancelled" || it.status=="Postponed"}.take(3).forEach { statusCard(it) }
        val grid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        listOf("Tonight's Shows" to ::showTonight, "Performance Map & Direction" to ::showMap, "Artist Directory" to ::showArtists, "Talamaddale Radio" to ::showRadio, "Mela Schedule" to ::showSchedule, "Manager Update Panel" to ::showManager).forEach { (t, fn) -> grid.addView(button("Open $t") { fn() }) }
        content.addView(grid)
        card("Project Impact", "Digital Preservation • Artistic Economy • Global Kannada Reach • Karnataka State Pride")
        if (notifications.isNotEmpty()) card("Latest Notifications", notifications.takeLast(5).reversed().joinToString("\n"))
    }

    private fun showTonight() { clear("Tonight's Shows")
        val list = shows.filter { it.date == today() }
        if (list.isEmpty()) card("No shows tonight", "No Yakshagana performances are listed for today.") else list.forEach { showCard(it, true) }
    }

    private fun showSchedule() { clear("30-Day Mela Schedule")
        val search = edit("Search by Mela, place, district or title")
        val holder = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(search); content.addView(holder)
        fun render(q:String="") { holder.removeAllViews(); shows.filter{ it.matches(q) }.sortedBy{it.date}.forEach{ holder.addView(showCardView(it, false)) } }
        search.setOnEditorActionListener { _, actionId, _ -> if(actionId==EditorInfo.IME_ACTION_SEARCH){ render(search.text.toString()); true } else false }
        search.addTextChangedListener(SimpleWatcher { render(it) }); render()
    }

    private fun showMap() { clear("Performance Direction Map")
        val search = edit("Search destination / district / mela")
        val preview = TextView(this).apply { setPadding(16,16,16,16); textSize=16f; setBackgroundColor(Color.WHITE); text="Select a performance to preview route." }
        val holder = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(search); content.addView(preview); content.addView(holder)
        fun render(q:String="") { holder.removeAllViews(); shows.filter{ it.matches(q) }.forEach { s ->
            val box = showCardView(s, false)
            box.addView(button("Select Route Preview") { preview.text = "From: Your current location\nTo: ${s.location}, ${s.district}\nTravel mode: Driving\nApprox distance: ${(10..90).random()} km" })
            box.addView(button("Start Navigation") { openDirections(s) })
            holder.addView(box)
        }}
        search.addTextChangedListener(SimpleWatcher { render(it) }); render()
        card("Note", "Map view uses Google Maps direction links. No paid Maps API key is required.")
    }

    private fun showArtists() { clear("Artist Directory")
        val search = edit("Search artist, role or Vesha")
        val holder = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(search); content.addView(holder)
        fun render(q:String="") { holder.removeAllViews(); artists.filter { a -> q.isBlank() || (a.name+a.role+a.nativePlace+a.veshas.joinToString()).contains(q, true) }.forEach { a ->
            val v = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(16,16,16,16); setBackgroundColor(Color.WHITE) }
            v.addView(text("${a.name} - ${a.role}", 19f, red)); v.addView(text("Experience: ${a.experience} years | ${a.nativePlace}\nVeshas: ${a.veshas.joinToString()}\n${a.bio}", 15f, black))
            v.addView(button("View Profile & Vesha Gallery") { artistDialog(a) }); contentGap(v); holder.addView(v)
        }}
        search.addTextChangedListener(SimpleWatcher { render(it) }); render()
    }

    private fun showRadio() { clear("Talamaddale Radio")
        clips.forEach { c ->
            val box = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(16,16,16,16); setBackgroundColor(Color.WHITE) }
            val status = text("${c.title}\n${c.artist} • ${c.category}", 18f, red)
            val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max=100 }
            val play = button("▶ Play") { playClip(c, status, progress) }
            box.addView(status); box.addView(progress); box.addView(play); contentGap(box); content.addView(box)
        }
    }

    private fun showManager() { clear("Manager Update Panel")
        val mela=edit("Mela name"); val title=edit("Show title"); val date=edit("Date YYYY-MM-DD"); val time=edit("Time HH:MM"); val loc=edit("Location"); val dist=edit("District"); val contact=edit("Contact number"); val desc=edit("Description"); val reason=edit("Cancellation reason / postponed details")
        val spinner = Spinner(this); spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, listOf("Scheduled","Cancelled","Postponed","Completed"))
        listOf(mela,title,date,time,loc,dist,contact,desc,reason).forEach{content.addView(it)}; content.addView(spinner)
        content.addView(button("Add Performance") {
            if(listOf(mela,title,date,time,loc,dist,contact).any{it.text.toString().isBlank()}) toast("Please fill all required fields") else {
                val s = Show(System.currentTimeMillis().toString(), mela.text.toString(), title.text.toString(), date.text.toString(), time.text.toString(), loc.text.toString(), dist.text.toString(), contact.text.toString(), spinner.selectedItem.toString(), desc.text.toString(), reason.text.toString())
                shows.add(s); addNote("New show added: ${s.title}"); saveShows(); toast("Performance saved"); showSchedule()
            }
        })
        content.addView(button("Clear Form") { showManager() })
        card("Manage Existing Shows", "Use Edit/Delete/Cancel buttons below to update performance status immediately.")
        shows.forEach { s ->
            val row = showCardView(s, false)
            row.addView(button("Mark Cancelled") { s.status="Cancelled"; s.cancellationReason="Cancelled due to unavoidable reasons"; addNote("Show cancelled: ${s.title}"); saveShows(); showManager() })
            row.addView(button("Mark Postponed") { s.status="Postponed"; s.postponedDate=s.date; s.postponedTime="21:00"; addNote("Show postponed: ${s.title}"); saveShows(); showManager() })
            row.addView(button("Delete") { shows.remove(s); addNote("Show deleted: ${s.title}"); saveShows(); showManager() })
            content.addView(row)
        }
    }

    private fun showAbout() { clear("About Yakshagana-Loka")
        card("What this app does", "Yakshagana-Loka helps fans find live Yakshagana shows, get Google Maps directions, listen to Talamaddale audio, learn about artists and Veshas, and receive cancellation/postponement updates.")
        card("Impact Goals", "Digital Preservation\nArtistic Economy\nGlobal Reach\nState Pride\nSupport for coastal Karnataka culture")
    }

    private fun showCard(s: Show, full:Boolean) { content.addView(showCardView(s, full)) }
    private fun showCardView(s: Show, full:Boolean): LinearLayout {
        val box = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(16,16,16,16); setBackgroundColor(Color.WHITE) }
        box.addView(text("${statusEmoji(s.status)} ${s.title}", 19f, colorFor(s.status)))
        val postponed = if(s.status=="Postponed") "\nNew: ${s.postponedDate.ifBlank { s.date }} ${s.postponedTime.ifBlank { s.time }}" else ""
        val cancel = if(s.status=="Cancelled") "\nReason: ${s.cancellationReason.ifBlank { "Performance cancelled due to some reasons." }}" else ""
        box.addView(text("${s.melaName}\n${s.date} at ${s.time}$postponed\n${s.location}, ${s.district}\nContact: ${s.contact}\nStatus: ${s.status}$cancel", 15f, black))
        box.addView(button(if(s.favorite) "★ Remove Favorite" else "☆ Favorite") { s.favorite=!s.favorite; saveShows(); toast("Favorites updated") })
        box.addView(button("View Details") { showDialog(s) })
        box.addView(button("Get Direction") { openDirections(s) })
        box.addView(button("Open in Maps") { openMaps(s) })
        box.addView(button("Copy Location") { copyText("${s.location}, ${s.district}, Karnataka") })
        box.addView(button("Share Show") { shareShow(s) })
        contentGap(box); return box
    }

    private fun showDialog(s:Show){ AlertDialog.Builder(this).setTitle(s.title).setMessage("Mela: ${s.melaName}\nDate: ${s.date}\nTime: ${s.time}\nLocation: ${s.location}, ${s.district}\nStatus: ${s.status}\nContact: ${s.contact}\n${s.description}\n${s.cancellationReason}").setPositiveButton("Direction"){_,_->openDirections(s)}.setNegativeButton("Close",null).show() }
    private fun artistDialog(a:Artist){ AlertDialog.Builder(this).setTitle(a.name).setMessage("Role: ${a.role}\nExperience: ${a.experience} years\nNative place: ${a.nativePlace}\nBio: ${a.bio}\n\nVesha Gallery:\nRakshasa Vesha\nRaja Vesha\nStree Vesha\nKirata Vesha\nHanumantha Vesha\nDevi Vesha").setPositiveButton("Close",null).show() }

    private fun openDirections(s:Show){ if(s.status=="Cancelled") { toast("Navigation disabled because this performance is cancelled."); return }; startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(s.location+", "+s.district+", Karnataka")}"))) }
    private fun openMaps(s:Show){ startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(s.location+", "+s.district+", Karnataka")}"))) }
    private fun shareShow(s:Show){ val text="${s.title} by ${s.melaName} on ${s.date} at ${s.time}, ${s.location}, ${s.district}"; startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{ type="text/plain"; putExtra(Intent.EXTRA_TEXT,text)}, "Share show")) }
    private fun copyText(t:String){ (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(ClipData.newPlainText("location", t)); toast("Location copied successfully") }

    private fun playClip(c:Clip, status:TextView, progress:ProgressBar){
        if(currentClipId==c.id && currentPlayer?.isPlaying==true){ currentPlayer?.pause(); status.text="${c.title}\nPaused"; return }
        currentPlayer?.release(); currentClipId=c.id; progress.progress=0; status.text="Now Playing: ${c.title}\n${c.artist} • ${c.category}"
        currentPlayer = MediaPlayer().apply {
            setDataSource(c.url); setOnPreparedListener { it.start(); updateProgress(it, progress) }; setOnErrorListener { _,_,_-> toast("Audio could not be loaded. Please try another clip."); true }; prepareAsync()
        }
    }
    private fun updateProgress(mp:MediaPlayer, bar:ProgressBar){ handler.postDelayed(object:Runnable{ override fun run(){ if(mp.isPlaying){ bar.progress=((mp.currentPosition.toFloat()/mp.duration)*100).toInt(); handler.postDelayed(this,700) } }},700) }

    private fun clear(t:String){ content.removeAllViews(); content.addView(text(t,24f,red)) }
    private fun card(title:String, body:String){ val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL; setPadding(16,16,16,16); setBackgroundColor(Color.WHITE)}; box.addView(text(title,19f,red)); box.addView(text(body,15f,black)); contentGap(box); content.addView(box) }
    private fun statusCard(s:Show){ card("${s.status}: ${s.title}", if(s.status=="Cancelled") "Performance cancelled due to ${s.cancellationReason.ifBlank { "some reasons" }}" else "Performance postponed. Check schedule for updated time.") }
    private fun button(label:String, action:()->Unit)= Button(this).apply{ text=label; setTextColor(Color.WHITE); setBackgroundColor(orange); setPadding(10,8,10,8); setOnClickListener{action()} }
    private fun edit(hint:String)= EditText(this).apply{ this.hint=hint; setSingleLine(false); imeOptions=EditorInfo.IME_ACTION_SEARCH; setPadding(12,8,12,8) }
    private fun text(s:String, size:Float, color:Int)= TextView(this).apply{ text=s; textSize=size; setTextColor(color); setPadding(6,6,6,6) }
    private fun contentGap(v:View){ v.layoutParams=LinearLayout.LayoutParams(-1,-2).apply{ setMargins(0,10,0,12) } }
    private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_SHORT).show()
    private fun today()=SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    private fun statusEmoji(s:String)= when(s){"Cancelled"->"❌";"Postponed"->"⏳";"Completed"->"✅";else->"📍"}
    private fun colorFor(s:String)= when(s){"Cancelled"->red;"Postponed"->orange;"Completed"->gray;else->green}
    private fun Show.matches(q:String)= q.isBlank() || listOf(title,melaName,location,district,status,date).joinToString(" ").contains(q,true)

    private fun seedShows(){ val today=today(); shows.addAll(listOf(
        Show("1","Kateel Mela","Sri Devi Mahatme",today,"19:00","Kateel Temple Grounds","Dakshina Kannada","9876543210","Scheduled","Traditional Yakshagana performance."),
        Show("2","Dharmasthala Mela","Kirata Arjuniyam",today,"20:30","Dharmasthala Open Stage","Dakshina Kannada","9876543211","Scheduled","Night performance."),
        Show("3","Mandarthi Mela","Bhasmasura Mohini",future(3),"18:00","Mandarthi Temple","Udupi","9876543212","Scheduled"),
        Show("4","Saligrama Mela","Abhimanyu Kalaga",future(5),"19:30","Saligrama Grounds","Udupi","9876543213","Postponed","","","${future(6)}","20:00"),
        Show("5","Perandoor Mela","Raja Vikrama",future(8),"19:00","Perandoor Stage","Kasaragod","9876543214","Scheduled")
    ))}
    private fun future(days:Int):String{ val c=Calendar.getInstance(); c.add(Calendar.DATE,days); return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time) }
    private fun saveShows(){ val arr=JSONArray(); shows.forEach{ val o=JSONObject(); o.put("id",it.id);o.put("mela",it.melaName);o.put("title",it.title);o.put("date",it.date);o.put("time",it.time);o.put("loc",it.location);o.put("dist",it.district);o.put("contact",it.contact);o.put("status",it.status);o.put("desc",it.description);o.put("reason",it.cancellationReason);o.put("pd",it.postponedDate);o.put("pt",it.postponedTime);o.put("fav",it.favorite); arr.put(o)}; prefs.edit().putString("shows",arr.toString()).apply() }
    private fun loadShows(){ val raw=prefs.getString("shows",null); if(raw==null){ seedShows(); saveShows(); return }; val arr=JSONArray(raw); for(i in 0 until arr.length()){ val o=arr.getJSONObject(i); shows.add(Show(o.getString("id"),o.getString("mela"),o.getString("title"),o.getString("date"),o.getString("time"),o.getString("loc"),o.getString("dist"),o.getString("contact"),o.optString("status","Scheduled"),o.optString("desc"),o.optString("reason"),o.optString("pd"),o.optString("pt"),o.optBoolean("fav"))) } }
    private fun addNote(m:String){ notifications.add("${SimpleDateFormat("dd MMM HH:mm", Locale.US).format(Date())}: $m"); prefs.edit().putString("notes", JSONArray(notifications).toString()).apply() }
    private fun loadNotifications(){ val raw=prefs.getString("notes","[]"); val arr=JSONArray(raw); for(i in 0 until arr.length()) notifications.add(arr.getString(i)) }

    class SimpleWatcher(val cb:(String)->Unit): android.text.TextWatcher { override fun afterTextChanged(s:android.text.Editable?){ cb(s.toString()) }; override fun beforeTextChanged(s:CharSequence?,st:Int,c:Int,a:Int){}; override fun onTextChanged(s:CharSequence?,st:Int,b:Int,c:Int){} }
}
