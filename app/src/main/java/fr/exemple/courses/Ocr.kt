package fr.exemple.courses

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View

class OcrBox(val rect: Rect, val text: String, var selected: Boolean, val food: Food?)

class OcrView(ctx: Context, private val bmp: Bitmap, val boxes: List<OcrBox>,
              private val accent: Int, private val onChange: () -> Unit) : View(ctx) {
    private var s = 1f
    private var ox = 0f
    private var oy = 0f
    private val fill = Paint().apply { color = accent; alpha = 120; style = Paint.Style.FILL }
    private val strokeSel = Paint().apply { color = accent; style = Paint.Style.STROKE; isAntiAlias = true }
    private val strokeOff = Paint().apply { color = Color.argb(200, 255, 255, 255); style = Paint.Style.STROKE; isAntiAlias = true }
    private val shadow = Paint().apply { color = Color.argb(120, 0, 0, 0); style = Paint.Style.STROKE; isAntiAlias = true }

    private fun layoutMetrics() {
        s = minOf(width.toFloat() / bmp.width, height.toFloat() / bmp.height)
        ox = (width - bmp.width * s) / 2f
        oy = (height - bmp.height * s) / 2f
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(Color.BLACK)
        layoutMetrics()
        c.save()
        c.translate(ox, oy)
        c.scale(s, s)
        c.drawBitmap(bmp, 0f, 0f, null)
        val w = 3f / s
        strokeSel.strokeWidth = w * 1.4f; strokeOff.strokeWidth = w; shadow.strokeWidth = w * 1.6f
        for (b in boxes) {
            if (b.selected) { c.drawRect(b.rect, fill); c.drawRect(b.rect, strokeSel) }
            else { c.drawRect(b.rect, shadow); c.drawRect(b.rect, strokeOff) }
        }
        c.restore()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_DOWN) return true
        if (e.action == MotionEvent.ACTION_UP) {
            layoutMetrics()
            val x = ((e.x - ox) / s).toInt()
            val y = ((e.y - oy) / s).toInt()
            val pad = (14 / s).toInt()
            val hit = boxes.filter {
                x >= it.rect.left - pad && x <= it.rect.right + pad && y >= it.rect.top - pad && y <= it.rect.bottom + pad
            }.minByOrNull { it.rect.width().toLong() * it.rect.height() }
            if (hit != null) { hit.selected = !hit.selected; invalidate(); onChange() }
            return true
        }
        return super.onTouchEvent(e)
    }
}

const val DOM_JS = """(function(){
var out=[];var vv=window.visualViewport;
var k=__W__/(vv?vv.width:window.innerWidth);
var ox=vv?vv.offsetLeft:0,oy=vv?vv.offsetTop:0;
var vw=vv?vv.width:window.innerWidth,vh=vv?vv.height:window.innerHeight;
var w=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT);var n;
while((n=w.nextNode())){
var t=n.nodeValue.replace(/\s+/g,' ').trim();if(t.length<3)continue;
var p=n.parentElement;if(!p)continue;
var tg=p.tagName;if(tg==='SCRIPT'||tg==='STYLE'||tg==='NOSCRIPT')continue;
var r=document.createRange();r.selectNodeContents(n);
var b=r.getBoundingClientRect();if(b.width<2||b.height<2)continue;
var cx=(b.left+b.right)/2,cy=(b.top+b.bottom)/2;
if(cx<ox||cx>ox+vw||cy<oy||cy>oy+vh)continue;
var e=document.elementFromPoint(cx,cy);
if(!e||!(p.contains(e)||e.contains(p)))continue;
out.push([t,(b.left-ox)*k,(b.top-oy)*k,(b.right-ox)*k,(b.bottom-oy)*k]);
if(out.length>400)break;}
return JSON.stringify(out);})()"""

const val TAP_JS = """(function(){if(window.__cadInit)return;window.__cadInit=true;
var SEL='h1,h2,h3,h4,h5,[class*=title],[class*=Title],[class*=name],[class*=Name]';
function pick(e){var el=e.target;var y=e.clientY;
for(var i=0;i<8&&el&&el!==document.body;i++){
var r=el.getBoundingClientRect();
if(r.height>window.innerHeight*1.3)break;
var c=el.querySelectorAll(SEL);var best=null,bd=1e9;
for(var j=0;j<c.length;j++){var t=(c[j].innerText||'').trim();if(t.length<3||t.length>80)continue;
var b=c[j].getBoundingClientRect();var d=Math.abs((b.top+b.bottom)/2-y);if(d<bd){bd=d;best=t;}}
if(best)return best.replace(/\s+/g,' ');
el=el.parentElement;}
var t=(e.target.innerText||'').split('\n').map(function(s){return s.trim();}).filter(function(s){return /[A-Za-zÀ-ÿ]{3}/.test(s);});
return t[0]||'';}
document.addEventListener('click',function(ev){if(!window.__cadTap)return;ev.preventDefault();ev.stopPropagation();ev.stopImmediatePropagation();Caddie.pick(pick(ev)||'');},true);})()"""

const val PDF_JS = """(function(){var a=document.querySelectorAll('a[href]');for(var i=0;i<a.length;i++){var h=a[i].href||'';var t=(a[i].innerText||'')+(a[i].getAttribute('aria-label')||'');if(/^https?:/i.test(h)&&(/\.pdf(\?|#|$)/i.test(h)||/pdf/i.test(t)))return h;}return '';})()"""

const val CAP_JS = """(function(){if(window.__cadCap)return;window.__cadCap=true;
var ADD=/ajouter|add.?to.?(cart|basket)|addtocart|add-to-cart|ajout.?panier/i;
var NO=/retirer|supprimer|remove|enlever|moins|minus/i;
var SEL='h1,h2,h3,h4,h5,[class*=title],[class*=Title],[class*=name],[class*=Name],[class*=label],[class*=Label]';
document.addEventListener('click',function(e){
if(window.__cadTap)return;
var el=e.target&&e.target.closest?e.target.closest('button,a,[role=button],input[type=button],input[type=submit]'):null;
if(!el)return;
var label=(el.innerText||el.value||'')+' '+(el.getAttribute('aria-label')||'')+' '+(typeof el.className==='string'?el.className:'')+' '+(el.getAttribute('data-testid')||'')+' '+(el.title||'');
if(!ADD.test(label)||NO.test(label))return;
var card=el,name='',y=el.getBoundingClientRect().top;
for(var i=0;i<8&&card&&card!==document.body&&!name;i++){
card=card.parentElement;if(!card)break;
var c=card.querySelectorAll(SEL),bd=1e9;
for(var j=0;j<c.length;j++){if(el.contains(c[j]))continue;var t=(c[j].innerText||'').replace(/\s+/g,' ').trim();
if(t.length<3||t.length>90||/^(ajouter|panier)/i.test(t))continue;
var d=Math.abs(c[j].getBoundingClientRect().top-y);if(d<bd){bd=d;name=t;}}
if(!name){var im=card.querySelector('img[alt]');if(im&&im.alt&&im.alt.length>2&&im.alt.length<90)name=im.alt;}}
if(!name||!card)return;
var txt=(card.innerText||'');var m=txt.match(/(\d{1,3})\s?[,€]\s?(\d{2})/);
var price=m?(m[1]+'.'+m[2]):'';
var q=1;var qi=card.querySelector('input[type=number],input[inputmode=numeric]');
if(qi&&parseInt(qi.value)>0)q=parseInt(qi.value);
Caddie.cart(name,price,q);
},true);})()"""
