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

const val CAP_JS = """(function(){if(window.__cadCap2)return;window.__cadCap2=true;
var ADD=/ajouter|add.?to.?(cart|basket)|addtocart|add-to-cart|ajout.?panier|add_to_cart/i;
var NO=/retirer|supprimer|remove|enlever|moins|minus|decrement|liste de courses/i;
var DATA=['data-product-name','data-name','data-title','data-label','data-item-name','data-product-title','data-productname','data-gtm-name'];
var PDATA=['data-price','data-product-price','data-item-price'];
var SEL='h1,h2,h3,h4,h5,[class*=title],[class*=Title],[class*=name],[class*=Name],[class*=label],[class*=Label]';
function clean(t){return (t||'').replace(/\s+/g,' ').trim();}
function at(a,n){return a.getAttribute?(a.getAttribute(n)||''):'';}
function lab(a){return clean(a.innerText||a.value||'')+' '+at(a,'aria-label')+' '+at(a,'data-testid')+' '+at(a,'title')+' '+(typeof a.className==='string'?a.className:'');}
function findBtn(e){var p=e.composedPath?e.composedPath():[];var n=0;
for(var i=0;i<p.length&&n<8;i++){var a=p[i];if(!a||a.nodeType!==1)continue;n++;
var txt=clean(a.innerText||a.value||'');
if(txt.length>40&&!at(a,'aria-label'))continue;
var l=lab(a);if(ADD.test(l)&&!NO.test(l))return a;}
return null;}
function fromLabel(b){var l=clean(at(b,'aria-label')+' '+at(b,'title'));
var m=l.match(/ajouter\s+(.+?)\s+(?:au|à|a|dans)\s+(?:mon\s+|votre\s+|le\s+|ma\s+)?(?:panier|liste|caddie)/i);
return m?m[1]:'';}
function ld(){var s=document.querySelectorAll('script[type="application/ld+json"]');
for(var i=0;i<s.length;i++){try{var j=JSON.parse(s[i].textContent);var arr=Array.isArray(j)?j:(j['@graph']||[j]);
for(var k=0;k<arr.length;k++){var o=arr[k];if(o&&o['@type']==='Product'&&o.name){var of=o.offers;if(Array.isArray(of))of=of[0];return [String(o.name),of&&of.price?String(of.price):''];}}}catch(x){}}
return null;}
function info(b){var name=fromLabel(b),price='',card=b,y=b.getBoundingClientRect().top;
var up=b;for(var d=0;d<10&&up&&!(name&&price);d++){
if(!name)for(var i=0;i<DATA.length;i++){var v=clean(at(up,DATA[i]));if(v&&v.length>2&&v.length<90&&v.charAt(0)!=='{'){name=v;break;}}
if(!price)for(var i2=0;i2<PDATA.length;i2++){var pv=clean(at(up,PDATA[i2])).replace(',','.');if(/^\d+(\.\d+)?$/.test(pv)){price=pv;break;}}
up=up.parentElement;}
card=b;
for(var i3=0;i3<8&&card&&card!==document.body&&!name;i3++){
card=card.parentElement;if(!card)break;
var c=card.querySelectorAll(SEL),bd=1e9;
for(var j=0;j<c.length;j++){if(b.contains(c[j]))continue;var t=clean(c[j].innerText);
if(t.length<3||t.length>90||/^(ajouter|panier)/i.test(t))continue;
var dd=Math.abs(c[j].getBoundingClientRect().top-y);if(dd<bd){bd=dd;name=t;}}
if(!name){var im=card.querySelector('img[alt]');if(im&&im.alt&&im.alt.length>2&&im.alt.length<90)name=im.alt;}}
var q=1;
if(!card||card===document.body)card=b.parentElement||b;
if(!price){var m=(card.innerText||'').match(/(\d{1,3})\s?[,€]\s?(\d{2})/);if(m)price=m[1]+'.'+m[2];}
var qi=card.querySelector?card.querySelector('input[type=number],input[inputmode=numeric]'):null;
if(qi&&parseInt(qi.value)>0)q=parseInt(qi.value);
if(!name){var l=ld();if(l){name=l[0];if(!price)price=l[1];}}
if(!name){var h=document.querySelector('h1');if(h)name=clean(h.innerText);}
if(!name){var og=document.querySelector('meta[property="og:title"]');if(og)name=clean(og.content);}
return [name||'',price||'',q];}
document.addEventListener('click',function(e){
if(!e.isTrusted||window.__cadTap)return;
var b=findBtn(e);if(!b)return;
var r;try{r=info(b);}catch(x){r=['','',1];}
Caddie.cart(r[0],r[1],r[2]);
},true);
try{Caddie.ready();}catch(x){}})()"""
