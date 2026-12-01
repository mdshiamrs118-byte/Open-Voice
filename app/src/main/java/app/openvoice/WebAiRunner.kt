package app.openvoice

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONArray
import org.json.JSONObject

/**
 * Drives a chat website in an invisible browser: types the prompt, presses send, then watches the page for the
 * JSON answer (found by a one-time id, so it works on any site without message selectors). Main thread only.
 */
class WebAiRunner(private val svc: OpenVoiceService) {

    private val h = Handler(Looper.getMainLooper())
    private val wm = svc.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var web: WebView? = null
    private var host: View? = null
    private var hostLp: WindowManager.LayoutParams? = null
    private var titleView: TextView? = null
    private var kbButton: TextView? = null
    private var container: LinearLayout? = null
    private var headerView: LinearLayout? = null
    private var buttons: List<TextView> = emptyList()
    private var shield: View? = null
    private var titleBase = ""
    private var floatingNow = false
    private var site: WebSite? = null
    private var pageReady = false
    private var loadCb: ((Boolean) -> Unit)? = null
    private var busy = false

    private fun dp(v: Int) = (v * svc.resources.displayMetrics.density).toInt()

    fun destroy() {
        h.removeCallbacksAndMessages(null)
        busy = false
        loadCb = null
        host?.let {
            try {
                wm.removeView(it)
            } catch (_: Exception) {
            }
        }
        web?.let {
            try {
                (it.parent as? ViewGroup)?.removeView(it)
                it.stopLoading()
                it.destroy()
            } catch (_: Exception) {
            }
        }
        host = null
        hostLp = null
        titleView = null
        kbButton = null
        container = null
        headerView = null
        buttons = emptyList()
        shield = null
        titleBase = ""
        web = null
        site = null
        pageReady = false
        floatingNow = false
    }

    /** Shows the floating window right away (so you can place it) without sending a request. */
    fun preview(s: WebSite) {
        if (busy) return
        ensurePage(s) { }
    }

    /** Small windows are look-only (unless switched off): touches can't reach the page. */
    private fun viewOnly(): Boolean = Prefs.floatViewOnlySmall(svc) && Prefs.floatW(svc) < 260

    private fun setTitle(text: String) {
        titleBase = text
        titleView?.text = text + if (container != null && viewOnly()) " · 👁" else ""
    }

    /** Lets the floating window take the keyboard (for logins and checks). It is turned off again before every request. */
    private fun setFocusable(on: Boolean) {
        val v = host ?: return
        val lp = hostLp ?: return
        lp.flags = if (on) lp.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        else lp.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        try {
            wm.updateViewLayout(v, lp)
        } catch (_: Exception) {
        }
        kbButton?.setTextColor(if (on) Color.WHITE else 0x88FFFFFF.toInt())
        kbButton?.alpha = if (on) 1f else 0.7f
        h.removeCallbacks(releaseKeyboard)
        if (on) h.postDelayed(releaseKeyboard, 30_000)
    }

    private val releaseKeyboard = Runnable { setFocusable(false) }

    @SuppressLint("SetJavaScriptEnabled")
    private fun create(): WebView? {
        return try {
            val w = WebView(svc)
            val s = w.settings
            s.javaScriptEnabled = true
            s.domStorageEnabled = true
            s.databaseEnabled = true
            s.loadWithOverviewMode = true
            s.useWideViewPort = true
            s.mediaPlaybackRequiresUserGesture = true
            s.cacheMode = WebSettings.LOAD_DEFAULT
            s.userAgentString = s.userAgentString.replace("; wv", "").replace(Regex("Version/\\d+\\.\\d+ "), "")
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(w, true)
            w.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    injectStyle()
                    if (!pageReady) {
                        pageReady = true
                        h.postDelayed({
                            loadCb?.invoke(true)
                            loadCb = null
                        }, 2500)
                    }
                }

                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                    if (request?.isForMainFrame == true) {
                        loadCb?.invoke(false)
                        loadCb = null
                    }
                }
            }
            if (Prefs.webFloat(svc)) attachFloating(w) else attachHidden(w)
            floatingNow = Prefs.webFloat(svc)
            w.onResume()
            w.resumeTimers()
            w
        } catch (e: Throwable) {
            null
        }
    }

    /** Default: parked off-screen, so it never covers the real screen or takes touches. */
    private fun attachHidden(w: WebView) {
        val lp = WindowManager.LayoutParams(
            dp(380), dp(700), WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = -6000
        lp.y = 0
        wm.addView(w, lp)
        host = w
        hostLp = lp
    }

    private fun headerButton(text: String, onClick: () -> Unit) = TextView(svc).apply {
        this.text = text
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
        setOnClickListener { onClick() }
    }

    /** Drag the window by this view (title bar, and the whole page area while the window is look-only). */
    private fun attachDrag(v: View) {
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        v.setOnTouchListener { _, e ->
            val lp = hostLp
            val hst = host
            if (lp == null || hst == null) {
                false
            } else {
                val (sw, sh) = Screen.size(svc)
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = e.rawX
                        downY = e.rawY
                        startX = lp.x
                        startY = lp.y
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        lp.x = (startX + (e.rawX - downX)).toInt().coerceIn(0, (sw - lp.width).coerceAtLeast(0))
                        lp.y = (startY + (e.rawY - downY)).toInt().coerceIn(0, (sh - dp(40)).coerceAtLeast(0))
                        try {
                            wm.updateViewLayout(hst, lp)
                        } catch (_: Exception) {
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        Prefs.setFloatPos(svc, lp.x, lp.y)
                        true
                    }
                    else -> false
                }
            }
        }
    }

    /** Experimental: a movable window that shows the AI website working. */
    private fun attachFloating(w: WebView) {
        val (screenW, _) = Screen.size(svc)

        val c = LinearLayout(svc).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.BLACK)
                setStroke(dp(2), Color.WHITE)
                cornerRadius = dp(14).toFloat()
            }
            clipToOutline = true
            outlineProvider = ViewOutlineProvider.BACKGROUND
        }

        val header = LinearLayout(svc).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(0xFF1A1A1A.toInt())
            setPadding(dp(10), 0, 0, 0)
        }
        val title = TextView(svc).apply {
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
        }
        titleView = title
        titleBase = "⠿ ${site?.name ?: "Web AI"}"
        header.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))

        val settingsBtn = headerButton("⚙") {
            try {
                svc.startActivity(Intent(svc, AiSettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
            }
        }
        val keyboard = headerButton("⌨") {
            if (!viewOnly()) setFocusable(((hostLp?.flags ?: 0) and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0)
        }
        kbButton = keyboard
        val resize = headerButton("⤢") {
            val presets = listOf(220 to 300, 300 to 420, 340 to 560)
            val cur = presets.indexOfFirst { it.first == Prefs.floatW(svc) }
            val next = presets[(cur + 1) % presets.size]
            Prefs.setFloatW(svc, next.first)
            Prefs.setFloatH(svc, next.second)
            Prefs.setFloatCollapsed(svc, false)
            applyStyle()
        }
        val collapse = headerButton("—") {
            Prefs.setFloatCollapsed(svc, !Prefs.floatCollapsed(svc))
            applyStyle()
        }
        val close = headerButton("✕") { destroy() }
        buttons = listOf(settingsBtn, keyboard, resize, collapse, close)
        for (b in buttons) header.addView(b, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT))
        attachDrag(header)

        val frame = FrameLayout(svc)
        w.setBackgroundColor(Color.BLACK)
        frame.addView(w, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val sh = View(svc)
        attachDrag(sh)
        frame.addView(sh, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        shield = sh

        c.addView(header, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38)))
        c.addView(frame, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val lp = WindowManager.LayoutParams(
            dp(Prefs.floatW(svc)), dp(Prefs.floatH(svc)),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        val sx = Prefs.floatX(svc)
        val sy = Prefs.floatY(svc)
        lp.x = if (sx >= 0) sx else (screenW - dp(Prefs.floatW(svc)) - dp(12)).coerceAtLeast(0)
        lp.y = if (sy >= 0) sy else dp(120)

        container = c
        headerView = header
        host = c
        hostLp = lp
        wm.addView(c, lp)
        applyStyle(w)
    }

    /**
     * Resizes things inside the website (floating window only): the whole layout, buttons, icons, and other items
     * such as images and input boxes. Uses CSS zoom, so the page re-flows instead of being blurred.
     */
    private fun injectStyle() {
        val w = web ?: return
        if (!floatingNow) return
        fun z(p: Int) = String.format(java.util.Locale.US, "%.2f", p / 100f)
        val page = Prefs.floatPageZoom(svc)
        val btn = Prefs.floatBtnZoom(svc)
        val icon = Prefs.floatIconZoom(svc)
        val item = Prefs.floatItemZoom(svc)
        val css = StringBuilder()
        if (page != 100) css.append("html{zoom:${z(page)} !important}")
        if (btn != 100) {
            css.append("button,[role=\"button\"],input[type=\"button\"],input[type=\"submit\"],summary{zoom:${z(btn)} !important}")
        }
        if (icon != 100) {
            css.append("svg,i[class*=\"icon\" i],img[src*=\"icon\" i],img[class*=\"icon\" i]{zoom:${z(icon)} !important}")
        }
        if (item != 100) {
            css.append("img:not([src*=\"icon\" i]):not([class*=\"icon\" i]),video,canvas,picture,select,textarea,")
            css.append("input:not([type=\"button\"]):not([type=\"submit\"]){zoom:${z(item)} !important}")
        }
        val js = "(function(){var id='__ov_style';var s=document.getElementById(id);" +
            "if(!s){s=document.createElement('style');s.id=id;(document.head||document.documentElement).appendChild(s);}" +
            "s.textContent=" + JSONObject.quote(css.toString()) + ";})()"
        w.evaluateJavascript(js, null)
    }

    /** Re-applies every look setting (opacity, text, buttons, size, view-only) to the open window. */
    fun applyStyle(wv: WebView? = null) {
        val c = container ?: return
        val lp = hostLp ?: return
        val w = wv ?: web ?: return
        val hv = headerView ?: return
        val (screenW, screenH) = Screen.size(svc)

        val btnSp = Prefs.floatBtnSp(svc)
        val headerH = dp((btnSp * 1.9f + 10f).toInt().coerceIn(30, 70))
        titleView?.textSize = Prefs.floatTitleSp(svc).toFloat()
        val padH = dp((btnSp * 0.6f).toInt())
        for (b in buttons) {
            b.textSize = btnSp.toFloat()
            b.setPadding(padH, 0, padH, 0)
        }
        hv.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, headerH)

        val collapsed = Prefs.floatCollapsed(svc)
        (w.parent as? View)?.visibility = if (collapsed) View.GONE else View.VISIBLE
        lp.width = dp(Prefs.floatW(svc)).coerceAtMost(screenW)
        lp.height = if (collapsed) headerH else (headerH + dp(Prefs.floatH(svc))).coerceAtMost(screenH)
        lp.x = lp.x.coerceIn(0, (screenW - lp.width).coerceAtLeast(0))
        lp.y = lp.y.coerceIn(0, (screenH - headerH).coerceAtLeast(0))

        c.alpha = Prefs.floatAlpha(svc) / 100f
        try {
            w.settings.textZoom = Prefs.floatZoom(svc)
        } catch (_: Exception) {
        }

        val lookOnly = viewOnly()
        shield?.visibility = if (lookOnly) View.VISIBLE else View.GONE
        if (lookOnly) setFocusable(false)
        kbButton?.alpha = if (lookOnly) 0.25f else 0.7f
        setTitle(titleBase)
        if (pageReady) injectStyle()
        try {
            wm.updateViewLayout(c, lp)
        } catch (_: Exception) {
        }
    }

    private fun ensurePage(s: WebSite, cb: (Boolean) -> Unit) {
        if (web != null && site?.id == s.id && pageReady && floatingNow == Prefs.webFloat(svc)) {
            cb(true)
            return
        }
        destroy()
        val w = create()
        if (w == null) {
            cb(false)
            return
        }
        web = w
        site = s
        pageReady = false
        setTitle("⠿ ${s.name} · loading…")
        loadCb = cb
        w.loadUrl(s.url)
        h.postDelayed({
            if (loadCb != null) {
                loadCb?.invoke(false)
                loadCb = null
            }
        }, 35_000)
    }

    private fun unquote(v: String?): String {
        if (v == null || v == "null") return ""
        return try {
            JSONArray("[$v]").getString(0)
        } catch (e: Exception) {
            v
        }
    }

    private fun js(script: String, cb: (String) -> Unit) {
        val w = web
        if (w == null) {
            cb("")
            return
        }
        w.evaluateJavascript(script) { cb(unquote(it)) }
    }

    private fun arr(list: List<String>) = JSONArray(list).toString()

    private fun typeScript(text: String, s: WebSite) = """
(function(){
  var TEXT = ${JSONObject.quote(text)};
  function vis(e){var r=e.getBoundingClientRect();var st=getComputedStyle(e);return r.width>20&&r.height>10&&st.visibility!=='hidden'&&st.display!=='none';}
  var sels=${arr(s.inputSel)}.concat(['textarea','div[contenteditable="true"]','[contenteditable="plaintext-only"]','div[role="textbox"]','input[type="text"]']);
  var el=null;
  for(var i=0;i<sels.length&&!el;i++){var l=document.querySelectorAll(sels[i]);for(var j=l.length-1;j>=0;j--){if(vis(l[j])){el=l[j];break;}}}
  if(!el)return 'NO_INPUT';
  el.focus();
  if(el.tagName==='TEXTAREA'||el.tagName==='INPUT'){
    var proto=el.tagName==='TEXTAREA'?HTMLTextAreaElement.prototype:HTMLInputElement.prototype;
    Object.getOwnPropertyDescriptor(proto,'value').set.call(el,TEXT);
    el.dispatchEvent(new Event('input',{bubbles:true}));
  } else {
    document.execCommand('selectAll',false,null);
    var ok=document.execCommand('insertText',false,TEXT);
    if(!ok){el.textContent=TEXT;el.dispatchEvent(new InputEvent('input',{bubbles:true,data:TEXT,inputType:'insertText'}));}
  }
  return 'TYPED';
})()
""".trimIndent()

    private fun sendScript(s: WebSite) = """
(function(){
  function vis(e){var r=e.getBoundingClientRect();var st=getComputedStyle(e);return r.width>8&&r.height>8&&st.visibility!=='hidden'&&st.display!=='none';}
  var sels=${arr(s.sendSel)}.concat(['button[data-testid="send-button"]','button[aria-label*="Send" i]','button[aria-label*="Submit" i]','[role="button"][aria-label*="Send" i]','button[type="submit"]','button[class*="send" i]']);
  for(var i=0;i<sels.length;i++){
    var l=document.querySelectorAll(sels[i]);
    for(var j=l.length-1;j>=0;j--){
      var b=l[j];
      if(vis(b)&&!b.disabled&&b.getAttribute('aria-disabled')!=='true'){b.click();return 'CLICKED';}
    }
  }
  var el=document.activeElement||document.body;
  function ev(t){return new KeyboardEvent(t,{key:'Enter',code:'Enter',keyCode:13,which:13,bubbles:true,cancelable:true});}
  el.dispatchEvent(ev('keydown'));el.dispatchEvent(ev('keypress'));el.dispatchEvent(ev('keyup'));
  return 'ENTER';
})()
""".trimIndent()

    private fun readScript(nonce: String) = """
(function(){
  var N=${JSONObject.quote(nonce)};
  var t=document.body.innerText;
  var re=new RegExp('\\{\\s*"id"\\s*:\\s*"'+N+'"','g');var m,last=-1;
  while((m=re.exec(t))!==null){last=m.index;}
  if(last<0)return '';
  var depth=0,inStr=false,esc=false;
  for(var i=last;i<t.length;i++){
    var c=t[i];
    if(inStr){if(esc)esc=false;else if(c==='\\')esc=true;else if(c==='"')inStr=false;}
    else{if(c==='"')inStr=true;else if(c==='{')depth++;else if(c==='}'){depth--;if(depth===0)return t.substring(last,i+1);}}
  }
  return '';
})()
""".trimIndent()

    /** [done] gets (json, null) on success or (null, error message). */
    fun ask(s: WebSite, prompt: String, nonce: String, timeoutMs: Long, done: (String?, String?) -> Unit) {
        if (busy) {
            done(null, "the web AI is still busy")
            return
        }
        busy = true
        setFocusable(false)
        val finish = { json: String?, err: String? ->
            busy = false
            setTitle("⠿ ${s.name} · " + if (json != null) "done ✓" else "failed")
            done(json, err)
        }
        ensurePage(s) { ok ->
            if (!ok) {
                finish(null, "the ${s.name} page didn't load")
            } else {
                injectStyle()
                setTitle("⠿ ${s.name} · working…")
                typeAndSend(s, prompt, 0) { err ->
                    if (err != null) finish(null, err)
                    else poll(nonce, SystemClock.uptimeMillis() + timeoutMs, finish)
                }
            }
        }
    }

    private fun typeAndSend(s: WebSite, prompt: String, attempt: Int, cb: (String?) -> Unit) {
        js(typeScript(prompt, s)) { r ->
            when {
                r == "TYPED" -> h.postDelayed({
                    js(sendScript(s)) { cb(null) }
                }, 600)
                attempt < 3 -> h.postDelayed({ typeAndSend(s, prompt, attempt + 1, cb) }, 2000)
                else -> cb("couldn't find the chat box on ${s.name}. Open Settings → Web AI and log in")
            }
        }
    }

    private fun poll(nonce: String, deadline: Long, finish: (String?, String?) -> Unit) {
        if (SystemClock.uptimeMillis() > deadline) {
            finish(null, "no reply from the web AI. Are you logged in?")
            return
        }
        js(readScript(nonce)) { r ->
            if (r.isNotEmpty() && try {
                    JSONObject(r)
                    true
                } catch (e: Exception) {
                    false
                }
            ) {
                finish(r, null)
            } else {
                h.postDelayed({ poll(nonce, deadline, finish) }, 900)
            }
        }
    }
}
