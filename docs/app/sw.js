/* Guarda só os ficheiros da app, para abrir depressa e nunca misturar versões. Os contactos vão sempre à conta.
   Ao mudar ficheiros sobe o número aqui, em VERSAO (app.js) e nos ?v= (o teste confere). "alo-" separa-a das outras apps deste endereço. */
const VERSION="alo-v10";
const SHELL=["./","app.js","conta.js","juntar.js","vcard.js","icone.png"];
self.addEventListener("install",e=>e.waitUntil(caches.open(VERSION).then(c=>c.addAll(SHELL.map(u=>new Request(u,{cache:"reload"})))).then(()=>self.skipWaiting())));
self.addEventListener("activate",e=>e.waitUntil((async()=>{
  for(const k of await caches.keys())if(k.startsWith("alo-")&&k!==VERSION)await caches.delete(k);
  await self.clients.claim();
})()));
self.addEventListener("fetch",e=>{
  if(e.request.method!=="GET"||new URL(e.request.url).origin!==location.origin||/\.mobileconfig|\/sw\.js/.test(e.request.url))return;
  const pagina=e.request.mode==="navigate";
  /* rede primeiro; a cópia guardada só se não houver rede */
  e.respondWith((async()=>{
    const c=await caches.open(VERSION);
    try{const r=await fetch(e.request,{cache:"no-cache"});if(r.ok)e.waitUntil(c.put(pagina?"./":e.request,r.clone()));return r}
    catch(x){return await c.match(pagina?"./":e.request,{ignoreSearch:true})||Response.error()}
  })());
});
