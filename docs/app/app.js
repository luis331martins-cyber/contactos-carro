import * as conta from "./conta.js?v=12";
import {vcard} from "./vcard.js?v=12";
const $=i=>document.getElementById(i), avisar=t=>$("aviso").textContent=t;
const ERROS={INVALID_LOGIN_CREDENTIALS:"O nome ou a palavra-passe não estão certos.",EMAIL_NOT_FOUND:"Essa conta não existe.",INVALID_PASSWORD:"A palavra-passe não está certa.",EMAIL_EXISTS:"Essa conta já existe. Toca em Entrar.",WEAK_PASSWORD:"A palavra-passe tem de ter pelo menos 6 caracteres.",INVALID_EMAIL:"Esse e-mail não está bem escrito.",TOO_MANY_ATTEMPTS_TRY_LATER:"Demasiadas tentativas. Espera um pouco.",CASA:"Essa conta é da app Casa Martins. Usa a do Norteo.",GRANDE:"São contactos a mais para enviar de uma vez.",REDE:"Sem ligação à internet.",MUDOU:"Esse contacto mudou entretanto. Toca na seta de atualizar e tenta outra vez.",MEIO:"O envio do rádio ficou a meio. No rádio, envia outra vez."};
const FORA=["TOKEN_EXPIRED","INVALID_REFRESH_TOKEN","USER_DISABLED","USER_NOT_FOUND"];
let lista=[], favs=[], apagarJa=0;
function falhou(e){if(FORA.includes(e.message)){conta.sair();guardar();ecra("contactos");avisar("A sessão acabou. Entra outra vez.")}else avisar(ERROS[e.message]||"Não deu ("+e.message+"). Tenta outra vez.")}
let ocupado=0;
async function ocupar(f,texto){ocupado++;document.querySelectorAll("button").forEach(b=>b.disabled=true);avisar(texto);await fila;try{await f()}catch(e){falhou(e)}document.querySelectorAll("button").forEach(b=>b.disabled=false);ocupado--}
/* A última lista fica no iPhone, para aparecer logo ao abrir. É só da conta que está aberta, e apaga-se ao terminar a sessão. */
let quandoFoi=null;
function guardar(){try{conta.quem()?localStorage.setItem("contactos:lista",JSON.stringify({conta:conta.quem(),lista,favs,quando:quandoFoi})):localStorage.removeItem("contactos:lista")}catch(e){}}
function guardada(){try{const g=JSON.parse(localStorage.getItem("contactos:lista"));return g&&g.conta===conta.quem()&&g.lista.length?g:null}catch(e){return null}}
const simples=s=>s.normalize("NFD").replace(/\p{M}/gu,"").toLowerCase();
function mostrar(quando){
  quandoFoi=quando||null;guardar();
  const n=lista.length;
  $("estado").textContent=n?n+(n===1?" contacto":" contactos"):"Ainda não enviaste contactos.";
  $("primeiro").hidden=!!n;$("quando").textContent=n&&quando?"Contactos atualizados em "+quando.toLocaleString("pt-PT",{dateStyle:"long",timeStyle:"short"}):"";
  $("procura").hidden=$("apagar").hidden=$("editar").hidden=!n;if(!n)editar(false);desenhar();
}
const limpa=n=>n.replace(/[^\d+*#]/g,""), chave=n=>{const d=n.replace(/\D/g,"");return d.length>9?d.slice(-9):d||n};
const igual=(a,b)=>a[0]===b[0]&&chave(a[1])===chave(b[1]);
/* iguais às do rádio, para se reconhecerem */
const iniciais=n=>{const p=n.trim().split(/\s+/);return (p.length>1?[p[0],p.at(-1)]:p).filter(x=>/^\p{L}/u.test(x)).map(x=>[...x][0].toUpperCase()).join("")||"#"};
const letra=n=>{const l=simples(n.trim())[0]||"#";return /\p{L}/u.test(l)?l.toUpperCase():"#"};
const novo=(tipo,classe,texto)=>{const e=document.createElement(tipo);if(classe)e.className=classe;if(texto!=null)e.textContent=texto;return e};
/* os números portugueses todos de 3 em 3 e sem o +351; os outros ficam como vieram. Igual a mostrar() no rádio */
export const mostrarNumero=n=>{const m=n.replace(/[\s()./\-\u200b-\u200f\u2010-\u2015\u202a-\u202e\u2060-\u2069]/g,"").match(/^((?:\+|00)351)?([2-9]\d\d)(\d{3})(\d{3})$/);return m?m.slice(2).join(" "):n};
function pessoa(c){
  const a=novo("a"),i=novo("span","i",iniciais(c[0])),d=novo("span");i.setAttribute("aria-hidden","true");
  a.href="tel:"+encodeURIComponent(limpa(c[1]));d.append(novo("span","n",c[0]),novo("span","t",mostrarNumero(c[1])));a.append(i,d);return a;
}
const molde=document.createElement("template");molde.innerHTML='<svg viewBox="0 0 24 24" width="28" height="28" aria-hidden="true"><path d="M12,1.8l3.1,6.5 7.1,0.9 -5.2,4.9 1.3,7.1 -6.3,-3.5 -6.3,3.5 1.3,-7.1 -5.2,-4.9 7.1,-0.9z"/></svg>';
function pintar(b,c){const f=favs.some(x=>igual(x,c));b.setAttribute("aria-pressed",f);b.setAttribute("aria-label","Favorito: "+c[0])}
/* Editar: em vez da estrela, um botão vermelho que elimina a pessoa, com todos os números */
let aEditar=false;
function editar(x){aEditar=x;$("editar").textContent=x?"OK":"Editar";$("contactos").classList.toggle("aeditar",x)}
$("editar").onclick=()=>{editar(!aEditar);avisar(aEditar?"Toca no botão vermelho para eliminar.":"");desenhar()};
function eliminar(c){
  if(!confirm(`Eliminar ${c[0]}?\n${c[1].map(x=>mostrarNumero(x[0])).join("\n")}\n\nSai do Alô, no iPhone e no rádio. Se ainda estiver na app Contactos, elimina-o lá primeiro.`))return;
  ocupar(async()=>{
    await fila;lista=await conta.eliminar(c);
    // o favorito sai também, a não ser que outra pessoa com o mesmo nome tenha o mesmo número
    const fica=f=>!c[1].some(x=>igual(f,[c[0],x[0]]))||lista.some(y=>y[1].some(x=>igual(f,[y[0],x[0]])));
    if(!favs.every(fica)){await conta.favoritos(l=>l.filter(fica));favs=favs.filter(fica)}
    mostrar(new Date());avisar(c[0]+" foi eliminado do Alô.");
  },"A eliminar…");
}
/* um número por linha, como no rádio */
function desenhar(){
  const q=simples($("procura").value.trim()), qn=/\p{L}/u.test(q)?"":q.replace(/\D/g,""), l=[];let antes="";
  for(const [nome,ns] of lista){
    if(q&&!simples(nome).includes(q)&&!(qn&&ns.some(x=>x[0].replace(/\D/g,"").includes(qn))))continue;
    if(letra(nome)!==antes)l.push(novo("li","l",antes=letra(nome)));
    ns.forEach(([n],k)=>{const c=[nome,n],e=novo("li"),b=novo("button","e");b.append(molde.content.cloneNode(true));pintar(b,c);b.onclick=()=>trocar(c,b);e.append(pessoa(c));if(!aEditar)e.append(b);else if(!k){const x=novo("button","x");x.append(novo("span","","−"));x.setAttribute("aria-label","Eliminar "+nome);x.onclick=()=>eliminar([nome,ns]);e.append(x)}l.push(e)});
  }
  $("lista").replaceChildren(...l);desenharFavs();
}
function desenharFavs(){$("vazio").hidden=!!favs.length;$("favs").replaceChildren(...favs.map(c=>{const a=pessoa(c),d=a.lastChild;d.replaceWith(...d.childNodes);return a}))}
/* a estrela muda logo; a conta trata um toque de cada vez */
let fila=Promise.resolve();
function trocar(c,b){
  const por=!favs.some(x=>igual(x,c)),mudar=l=>por?[...l.filter(x=>!igual(x,c)),c]:l.filter(x=>!igual(x,c));
  favs=mudar(favs);pintar(b,c);desenharFavs();avisar("");
  fila=fila.then(()=>conta.favoritos(mudar)).then(guardar).catch(e=>{favs=por?favs.filter(x=>!igual(x,c)):[...favs,c];guardar();pintar(b,c);desenharFavs();falhou(e)});
}
const PAGINAS={favoritos:"Favoritos",contactos:"Contactos",teclado:"Teclado",definicoes:"Definições"};
let pagina="contactos",marcado="";
function ecra(p=pagina){
  const d=!!conta.quem();pagina=p;
  $("login").hidden=d;$("dentro").hidden=$("barra").hidden=!d;
  for(const x in PAGINAS)$(x).hidden=x!==p;
  document.querySelectorAll("[data-pagina]").forEach(b=>b.dataset.pagina===p?b.setAttribute("aria-current","page"):b.removeAttribute("aria-current"));
  $("atualizar").hidden=!d||p==="teclado";$("titulo").textContent=d?PAGINAS[p]:"Alô";
}
const ir=p=>{avisar("");if(aEditar){editar(false);desenhar()}ecra(p);scrollTo(0,0);if(p==="definicoes")verEstudo()};
document.querySelectorAll("[data-pagina]").forEach(b=>b.onclick=()=>ir(b.dataset.pagina));
function marcar(m){marcado=m.slice(0,40);$("marcado").textContent=marcado?"\u200e"+marcado:"";marcado?$("ligar").href="tel:"+encodeURIComponent(marcado):$("ligar").removeAttribute("href")}
document.querySelectorAll("[data-t]").forEach(b=>{
  let longo,feito;
  if(b.dataset.t==="0"){b.onpointerdown=()=>{feito=false;longo=setTimeout(()=>{feito=true;marcar(marcado+"+")},500)};b.onpointerup=b.onpointerleave=b.onpointercancel=()=>clearTimeout(longo);b.oncontextmenu=e=>e.preventDefault()}
  b.onclick=()=>{if(feito){feito=false;return}marcar(marcado+b.dataset.t)}});
$("apaga").onclick=()=>marcar(marcado.slice(0,-1));
$("atualizar").onclick=async()=>{$("atualizar").classList.add("roda");await ocupar(async()=>{await abrir();await verEstudo();avisar("Atualizado às "+new Date().toLocaleTimeString("pt-PT",{timeStyle:"short"}))},"A atualizar…");$("atualizar").classList.remove("roda")};
$("primeiro").onclick=()=>{ir("definicoes");$("ficheiro").open=true};
const acertaFavs=l=>l.flatMap(f=>{if(lista.some(y=>y[1].some(x=>igual(f,[y[0],x[0]]))))return [f];const m=lista.filter(y=>y[0]===f[0]);return m.length===1&&m[0][1].length===1?[[f[0],m[0][1][0][0]]]:m.length?[f]:[]});
async function abrir(primeira){ecra();if(!conta.quem())return;await fila;const r=await conta.ler();if(!r)await conta.enviar([]);
  // passa os recentes para a lista completa, para não se perderem quando saírem dos últimos 50
  else if(r.mudou)await conta.enviar(r.lista);
  lista=r?.lista||[];favs=r?.favoritos||[];marca=r?.marca||"";
  // quem foi apagado sai dos favoritos; quem só mudou de número continua lá, com o novo
  if(r?.mudou&&lista.length){
    if(JSON.stringify(acertaFavs(favs))!==JSON.stringify(favs)){await conta.favoritos(acertaFavs);favs=acertaFavs(favs)}
  }
  if(primeira&&favs.length&&pagina==="contactos")ecra("favoritos");mostrar(r?.quando);$("sessao").textContent=conta.quem();avisar("")}
/* Com o Alô aberto, vê sozinho se o atalho ou o rádio mudaram alguma coisa: de 3 em 3 segundos no primeiro minuto e meio, depois de 30 em 30.
   Corre dentro da fila, para nunca gravar ao mesmo tempo que um toque; se houver um toque a meio, desiste e tenta na vez seguinte. */
let marca="",aberto=Date.now(),visto=0,aVer=false;
function vigiar(){
  if(document.hidden||aVer||ocupado||aEditar||!marca||!conta.quem()||Date.now()-visto<(Date.now()-aberto<9e4?2500:29e3))return;
  aVer=true;visto=Date.now();
  const eu=fila=fila.then(async()=>{
    const quem=conta.quem(),livre=()=>fila===eu&&!ocupado&&!aEditar&&conta.quem()===quem;
    if(!livre()||await conta.marca()===marca||!livre())return;
    const r=await conta.ler();if(!r||!livre())return;
    if(r.mudou)await conta.enviar(r.lista);
    if(!livre())return;
    const antes=JSON.stringify([lista,favs]);lista=r.lista;favs=r.favoritos;
    if(r.mudou&&lista.length&&JSON.stringify(acertaFavs(favs))!==JSON.stringify(favs)){await conta.favoritos(acertaFavs);if(!livre())return;favs=acertaFavs(favs)}
    marca=r.marca;if(JSON.stringify([lista,favs])!==antes)mostrar(r.quando);
  }).catch(e=>{if(FORA.includes(e.message))falhou(e)}).then(()=>{aVer=false});
}
const voltou=()=>{if(!document.hidden){aberto=Date.now();visto=0;vigiar()}};
document.addEventListener("visibilitychange",voltou);addEventListener("pageshow",voltou);addEventListener("online",voltou);setInterval(vigiar,3000);
const login=nova=>{if($("login").reportValidity())ocupar(async()=>{await conta.entrar($("nome").value,$("senha").value,nova);$("senha").value="";await abrir(true)},"A entrar…")};
$("login").onsubmit=e=>{e.preventDefault();login(false)};
$("nova").onclick=()=>login(true);
$("esqueci").onclick=()=>{const m=$("nome").value;if(!m.includes("@"))return avisar("Escreve primeiro o teu e-mail. Uma conta só com nome não dá para recuperar.");ocupar(async()=>{await conta.recuperar(m);avisar("Se essa conta existir, vais receber um e-mail.")},"A pedir…")};
$("fich").onchange=()=>{const f=$("fich").files[0];if(f)ocupar(async()=>{
  const l=vcard(await f.text());$("fich").value="";
  if(!l.length)return avisar("Esse ficheiro não tem contactos com número. Escolhe o que exportaste da app Contactos.");
  await conta.enviar(l);lista=l;mostrar(new Date());ir("contactos");avisar("Feito! O rádio atualiza-se sozinho quando tiver internet.")},"A enviar…")};
document.querySelectorAll("[data-copia]").forEach(b=>b.onclick=async()=>{
  const q=b.dataset.copia,antes=b.textContent;
  try{await navigator.clipboard.writeText(q==="entrada"?conta.entrada():q==="destino"?conta.destino():q);b.textContent="Copiado";setTimeout(()=>b.textContent=antes,1500)}
  catch(e){avisar("O iPhone não deixou copiar. Tenta outra vez.")}});
$("ver").onclick=()=>ocupar(async()=>{await abrir();ir("contactos")},"A ver…");
$("procura").oninput=desenhar;
$("sair").onclick=()=>{conta.sair();marca="";lista=[];favs=[];est=fich=null;$("estudo").hidden=$("eapagar").hidden=$("relatorio").hidden=true;$("rtexto").textContent="";marcar("");mostrar();ecra("contactos");avisar("Sessão terminada. Os contactos continuam na conta.")};
$("apagar").onclick=()=>{
  if(Date.now()-apagarJa>6000){apagarJa=Date.now();$("apagar").textContent="Toca outra vez para apagar";setTimeout(()=>$("apagar").textContent="Apagar os contactos da conta",6000);return}
  ocupar(async()=>{await conta.apagar();lista=[];favs=[];mostrar();avisar("Apagados da conta. No rádio e no iPhone não mudou nada.")},"A apagar…")};
/* ---------- ficheiro do estudo do Bluetooth, vindo do rádio ---------- */
let est=null,fich=null;
async function verEstudo(){
  if(conta.quem())try{const r=await conta.relatorio();$("relatorio").hidden=!r;if(r){$("rtexto").textContent=r.texto;$("rquando").textContent="Enviado pelo rádio em "+r.quando.toLocaleString("pt-PT",{dateStyle:"short",timeStyle:"short"})}}catch(x){}
  let e=null;if(conta.quem())try{e=await conta.estudo()}catch(x){return}
  if(e?.envio!==est?.envio)fich=null;
  est=e;$("estudo").hidden=$("eapagar").hidden=!e;$("ebaixar").textContent=fich?"Guardar":"Descarregar";
  if(e)$("einfo").textContent=`${e.quando.toLocaleString("pt-PT",{dateStyle:"short",timeStyle:"short"})} · ${(e.tamanho/1e6).toLocaleString("pt-PT",{maximumFractionDigits:1})} MB`;
}
$("rcopiar").onclick=async()=>{const b=$("rcopiar");try{await navigator.clipboard.writeText($("rtexto").textContent);b.textContent="Copiado";setTimeout(()=>b.textContent="Copiar",1500)}catch(e){avisar("O iPhone não deixou copiar. Tira uma captura do ecrã.")}};
/* dois toques: o iPhone só abre a partilha logo a seguir a um toque, e a descarga demora */
$("ebaixar").onclick=async()=>{
  if(!fich)return ocupar(async()=>{fich=await conta.descarregar(est,p=>avisar(`A descarregar… ${p}%`));$("ebaixar").textContent="Guardar";avisar("Já está no iPhone. Toca em Guardar e escolhe Guardar em Ficheiros.")},"A descarregar…");
  if(navigator.canShare?.({files:[fich]}))try{await navigator.share({files:[fich]});return}catch(e){if(e.name==="AbortError")return}
  const a=novo("a");a.href=URL.createObjectURL(fich);a.download=fich.name;a.click();setTimeout(()=>URL.revokeObjectURL(a.href),6e4);
};
$("eapagar").onclick=()=>ocupar(async()=>{await conta.apagarEstudo(est);await verEstudo();avisar("Apagado da conta. No rádio continua guardado.")},"A apagar…");
/* ---------- versão nova, como no Norteo e na OnAir ---------- */
const VERSAO="alo-v12", nr=v=>v.replace("alo-v","");
$("versao").textContent="Versão "+nr(VERSAO);
async function publicada(){
  const r=await fetch("sw.js?"+Date.now(),{cache:"no-store"});if(!r.ok)throw new Error(r.status);
  const v=/VERSION="(alo-v\d+)"/.exec(await r.text())?.[1];if(!v)throw new Error("versao");return v;
}
/* Instala os ficheiros novos todos e só depois recarrega, para não misturar versões */
async function instalar(){
  await fila;
  const r=await navigator.serviceWorker?.getRegistration();
  if(r){
    await r.update();const n=r.installing||r.waiting;
    if(n&&n.state!=="activated")await new Promise((ok,mal)=>{const t=setTimeout(()=>mal(new Error("tempo")),45000);const ve=()=>{if(n.state==="activated"){clearTimeout(t);ok()}else if(n.state==="redundant"){clearTimeout(t);mal(new Error("falhou"))}};n.addEventListener("statechange",ve);ve()});
  }
  location.reload();
}
async function porAtualizar(b,dizer){
  b.disabled=true;dizer("A atualizar…");
  try{await instalar()}catch(e){dizer("Não consegui atualizar. Vê se tens rede e tenta outra vez.");b.disabled=false}
}
$("datualizar").onclick=async()=>{
  const b=$("datualizar"),dizer=t=>$("versao").textContent=t;b.disabled=true;dizer("A procurar…");
  try{if(await publicada()===VERSAO){dizer(`Versão ${nr(VERSAO)}. Já tens a mais recente.`);b.disabled=false;return}}
  catch(e){dizer("Não consegui ver se há versão nova. Vê se tens rede.");b.disabled=false;return}
  porAtualizar(b,dizer);
};
/* "Agora não" cala o balão para essa versão; fica o pontinho nas Definições */
let vistoEm=0,calada="";const separador=document.querySelector("[data-pagina=definicoes]");
$("novidade").onclick=()=>{$("bdepois").hidden=true;porAtualizar($("novidade"),t=>$("btexto").textContent=t).then(()=>$("bdepois").hidden=false)};
$("bdepois").onclick=async()=>{$("balao").hidden=true;try{calada=await publicada()}catch(e){}};
async function haNova(){
  if(document.hidden||Date.now()-vistoEm<15e3||$("novidade").disabled)return;
  vistoEm=Date.now();
  try{const v=await publicada(),ha=v!==VERSAO;separador.classList.toggle("nova",ha);$("balao").hidden=!ha||v===calada}catch(e){vistoEm=0}
}
setTimeout(haNova,2000);document.addEventListener("visibilitychange",haNova);addEventListener("pageshow",haNova);addEventListener("online",haNova);setInterval(haNova,6e4);
if("serviceWorker" in navigator)navigator.serviceWorker.register("sw.js").catch(()=>{});
/* Com lista guardada, mostra-a já e o vigiar() vai buscar as novidades; senão, espera pela conta. O logo fica um instante, para não piscar. */
const desde=Date.now(),tirarLogo=()=>setTimeout(()=>{$("abertura").classList.add("fora");setTimeout(()=>$("abertura").remove(),300)},Math.max(0,400-(Date.now()-desde)));
const g=guardada();
if(g){lista=g.lista;favs=g.favs;marca="?";$("sessao").textContent=conta.quem();ecra(favs.length?"favoritos":"contactos");mostrar(g.quando&&new Date(g.quando));tirarLogo();vigiar()}
else abrir(true).catch(falhou).then(tirarLogo);
