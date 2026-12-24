/* Guarda só os ficheiros da app, para abrir depressa e nunca misturar versões. Os contactos não passam por aqui.
   Ao mudar ficheiros sobe o número aqui, em VERSAO (app.js) e nos ?v= (o teste confere). "alo-" separa-a das outras apps deste endereço. */
const VERSION="alo-v11";
const SHELL=["./","app.js","conta.js","juntar.js","vcard.js","icone.png"];
self.addEventListener("install",e=>e.waitUntil(caches.open(VERSION).then(c=>c.addAll(SHELL.map(u=>new Request(u,{cache:"reload"})))).then(()=>self.skipWaiting())));
self.addEventListener("activate",e=>e.waitUntil((async()=>{
  for(const k of await caches.keys())if(k.startsWith("alo-")&&k!==VERSION)await caches.delete(k);
  await self.clients.claim();
})()));
self.addEventListener("fetch",e=>{
  if(e.request.method!=="GET"||new URL(e.request.url).origin!==location.origin||/\.mobileconfig|\/sw\.js/.test(e.request.url))return;
  const pagina=e.request.mode==="navigate";
  /* a cópia guardada primeiro, para abrir logo mesmo com pouca rede; as versões novas chegam pelo balão, que instala os ficheiros todos juntos */
  e.respondWith((async()=>await (await caches.open(VERSION)).match(pagina?"./":e.request,{ignoreSearch:true})||fetch(e.request,{cache:"no-cache"}))());
});
