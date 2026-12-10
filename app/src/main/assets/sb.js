/* GEMINIFM - sambungan Supabase dikongsi oleh index.html dan admin.html */
(function(){
const URL_='https://gvwxmwhlxfnkgsmkcxmx.supabase.co',KEY='sb_publishable_DgxzsJAnBoB_E-aWcbn64g_L_5I7ViE',LSK='gfm-session';
let ses=null,prof=null;
try{ses=JSON.parse(localStorage.getItem(LSK)||'null')}catch(e){}
const keep=()=>{try{ses?localStorage.setItem(LSK,JSON.stringify(ses)):localStorage.removeItem(LSK)}catch(e){}};
const setSes=j=>{ses={access_token:j.access_token,refresh_token:j.refresh_token,uid:j.user?.id,email:j.user?.email,exp:Date.now()+(j.expires_in||3600)*1000};keep()};
function errText(j,st){const m=j.msg||j.error_description||j.message||j.error||('Ralat '+st);
 if(/invalid login/i.test(m))return 'Emel atau kata laluan salah.';
 if(/not confirmed/i.test(m))return 'Emel belum disahkan. Buka emel pengesahan dan tekan pautannya, kemudian log masuk.';
 if(/already registered|already exists/i.test(m))return 'Emel ini sudah berdaftar. Sila log masuk.';
 if(/at least 6|weak/i.test(m))return 'Kata laluan mesti sekurang-kurangnya 6 aksara.';
 if(/rate limit|too many/i.test(m))return 'Terlalu banyak cubaan. Cuba lagi sebentar.';
 return m}
async function authReq(path,body){const r=await fetch(URL_+'/auth/v1/'+path,{method:'POST',headers:{apikey:KEY,'Content-Type':'application/json'},body:JSON.stringify(body)});const j=await r.json().catch(()=>({}));if(!r.ok)throw new Error(errText(j,r.status));return j}
let refreshing=null;
async function refresh(){if(!ses?.refresh_token)throw new Error('Sesi tamat. Sila log masuk semula.');
 refreshing=refreshing||authReq('token?grant_type=refresh_token',{refresh_token:ses.refresh_token}).then(setSes).catch(e=>{ses=null;prof=null;keep();throw e}).finally(()=>refreshing=null);return refreshing}
async function token(){if(!ses)return null;if(Date.now()>ses.exp-60000)await refresh();return ses.access_token}
async function api(path,opt={}){const tk=await token().catch(()=>null);const h={apikey:KEY,...(opt.headers||{})};if(tk)h.Authorization='Bearer '+tk;
 const r=await fetch(URL_+path,{...opt,headers:h});if(!r.ok){const j=await r.json().catch(()=>({}));throw new Error(errText(j,r.status))}
 if(r.status==204)return null;const tx=await r.text();return tx?JSON.parse(tx):null}
async function loadProfile(){if(!ses){prof=null;return null}
 const [p]=await api('/rest/v1/profiles?id=eq.'+ses.uid+'&select=*')||[];
 const admin=await api('/rest/v1/rpc/is_admin',{method:'POST',headers:{'Content-Type':'application/json'},body:'{}'}).catch(()=>false);
 prof={...(p||{}),admin:!!admin,sub:!!admin||!!(p&&p.sub_until&&new Date(p.sub_until)>new Date())};return prof}
const signCache={};
async function signed(path,bucket='songs'){const ck=bucket+'/'+path,c=signCache[ck];if(c&&c.exp>Date.now()+60000)return c.url;
 const j=await api('/storage/v1/object/sign/'+bucket+'/'+path.split('/').map(encodeURIComponent).join('/'),{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({expiresIn:10800})});
 const u=URL_+'/storage/v1'+(j.signedURL||j.signedUrl);signCache[ck]={url:u,exp:Date.now()+10800000};return u}
function upload(path,file,onProg,bucket='songs'){return new Promise(async(res,rej)=>{let tk;try{tk=await token()}catch(e){return rej(e)}
 const x=new XMLHttpRequest();x.open('POST',URL_+'/storage/v1/object/'+bucket+'/'+path.split('/').map(encodeURIComponent).join('/'));
 x.setRequestHeader('apikey',KEY);x.setRequestHeader('Authorization','Bearer '+tk);x.setRequestHeader('Content-Type',file.type||'audio/mpeg');x.setRequestHeader('x-upsert','false');
 x.upload.onprogress=e=>{if(e.lengthComputable&&onProg)onProg(e.loaded/e.total)};
 x.onload=()=>x.status<300?res():rej(new Error('Muat naik gagal ('+x.status+')'));x.onerror=()=>rej(new Error('Rangkaian terputus'));x.send(file)})}
window.SBX={url:URL_,key:KEY,
 get ses(){return ses},get prof(){return prof},
 async signIn(email,pw){setSes(await authReq('token?grant_type=password',{email,password:pw}));return loadProfile()},
 async signUp(email,pw,name){const j=await authReq('signup',{email,password:pw,data:{name}});if(j.access_token){setSes(j);await loadProfile();return {session:true}}return {session:false}},
 async resetPw(email){await authReq('recover',{email})},
 signOut(){const tk=ses?.access_token;ses=null;prof=null;keep();if(tk)fetch(URL_+'/auth/v1/logout',{method:'POST',headers:{apikey:KEY,Authorization:'Bearer '+tk}}).catch(()=>{})},
 api,loadProfile,signed,upload,token};
})();
