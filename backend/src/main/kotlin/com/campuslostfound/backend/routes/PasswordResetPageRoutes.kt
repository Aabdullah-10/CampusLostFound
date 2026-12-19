package com.campuslostfound.backend.routes

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

fun Route.passwordResetPageRoutes() {
    get("/reset-password") {
        val token = call.request.queryParameters["token"].orEmpty()
        val safeToken = token.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        val html = """
<!doctype html>
<html lang="ar" dir="rtl">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>إعادة تعيين كلمة المرور</title>
  <style>
    body{font-family:Tahoma,Arial,sans-serif;background:#f6f7fb;margin:0;padding:24px;color:#14213d;}
    .card{max-width:420px;margin:24px auto;background:#fff;border-radius:16px;padding:24px;box-shadow:0 6px 20px rgba(0,0,0,.08);}
    h1{font-size:22px;margin:0 0 10px;} p{color:#555;line-height:1.7}
    label{display:block;margin:14px 0 6px;font-weight:bold}
    input{width:100%;box-sizing:border-box;padding:12px;border:1px solid #d7dbe7;border-radius:10px;font-size:15px}
    button{width:100%;margin-top:18px;padding:12px;border:0;border-radius:10px;background:#163a8f;color:#fff;font-size:16px;font-weight:bold;cursor:pointer}
    button:disabled{opacity:.7;cursor:default}
    .msg{margin-top:14px;padding:10px;border-radius:10px;display:none}
    .ok{background:#e8f7ee;color:#13653a;display:block}.err{background:#fdebec;color:#a12626;display:block}
    .hint{font-size:12px;color:#666;margin-top:8px}
  </style>
</head>
<body>
  <div class="card">
    <h1>إعادة تعيين كلمة المرور</h1>
    <p>أدخل كلمة المرور الجديدة ثم أكدها.</p>
    <form id="f">
      <input type="hidden" id="token" value="$safeToken" />
      <label for="p1">كلمة المرور الجديدة</label>
      <input id="p1" type="password" autocomplete="new-password" minlength="8" required />
      <label for="p2">تأكيد كلمة المرور</label>
      <input id="p2" type="password" autocomplete="new-password" minlength="8" required />
      <div class="hint">يجب أن تكون كلمة المرور 8 أحرف على الأقل.</div>
      <button id="btn" type="submit">تأكيد كلمة المرور الجديدة</button>
    </form>
    <div id="msg" class="msg"></div>
  </div>
<script>
const f=document.getElementById('f'), msg=document.getElementById('msg'), btn=document.getElementById('btn');
function show(t,ok){msg.className='msg '+(ok?'ok':'err');msg.textContent=t;}
f.addEventListener('submit', async (e)=>{
 e.preventDefault(); msg.className='msg'; msg.textContent='';
 const token=document.getElementById('token').value.trim();
 const newPassword=document.getElementById('p1').value;
 const confirmPassword=document.getElementById('p2').value;
 if(!token){show('رابط إعادة التعيين غير مكتمل. يرجى استخدام الرابط المرسل إلى بريدك الإلكتروني.',false);return;}
 if(newPassword.length<8){show('كلمة المرور يجب أن تكون 8 أحرف على الأقل.',false);return;}
 if(newPassword!==confirmPassword){show('كلمتا المرور غير متطابقتين.',false);return;}
 btn.disabled=true;
 try{
  const res=await fetch('/auth/reset-password',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({token,newPassword,confirmPassword})});
  const data=await res.json().catch(()=>({}));
  if(res.ok && data.success){show(data.message || 'تم تغيير كلمة المرور بنجاح. يمكنك تسجيل الدخول الآن.',true); f.reset();}
  else{show((data && data.message) || 'رابط إعادة التعيين غير صالح أو منتهي الصلاحية.',false);}
 }catch(err){show('تعذر الاتصال بالخادم. يرجى المحاولة لاحقًا.',false);} finally{btn.disabled=false;}
});
</script>
</body>
</html>
        """.trimIndent()
        call.respondText(html, ContentType.Text.Html.withParameter("charset", "utf-8"), HttpStatusCode.OK)
    }
}
