import * as conta from "./conta.js";
import {vcard} from "./vcard.js";
const $=i=>document.getElementById(i), avisar=t=>$("aviso").textContent=t;
const ERROS={INVALID_LOGIN_CREDENTIALS:"O nome ou a palavra-passe não estão certos.",EMAIL_NOT_FOUND:"Essa conta não existe.",INVALID_PASSWORD:"A palavra-passe não está certa.",EMAIL_EXISTS:"Essa conta já existe. Toca em Entrar.",WEAK_PASSWORD:"A palavra-passe tem de ter pelo menos 6 caracteres.",INVALID_EMAIL:"Esse e-mail não está bem escrito.",TOO_MANY_ATTEMPTS_TRY_LATER:"Demasiadas tentativas. Espera um pouco.",CASA:"Essa conta é da app Casa Martins. Usa a do Norteo.",GRANDE:"São contactos a mais para enviar de uma vez.",REDE:"Sem ligação à internet."};
const FORA=["TOKEN_EXPIRED","INVALID_REFRESH_TOKEN","USER_DISABLED","USER_NOT_FOUND"];
let lista=[], apagarJa=0;
function falhou(e){if(FORA.includes(e.message)){conta.sair();ecra();avisar("A sessão acabou. Entra outra vez.")}else avisar(ERROS[e.message]||"Não deu ("+e.message+"). Tenta outra vez.")}
async function ocupar(f,texto){document.querySelectorAll("button").forEach(b=>b.disabled=true);avisar(texto);try{await f()}catch(e){falhou(e)}document.querySelectorAll("button").forEach(b=>b.disabled=false)}
const simples=s=>s.normalize("NFD").replace(/\p{M}/gu,"").toLowerCase();
function mostrar(quando){
  const n=lista.length;
  $("estado").textContent=n?n+(n===1?" contacto":" contactos"):"Ainda não enviaste contactos.";
  $("primeiro").hidden=!!n;$("quando").textContent=n&&quando?"Contactos atualizados em "+quando.toLocaleString("pt-PT",{dateStyle:"long",timeStyle:"short"}):"";
  $("procura").hidden=$("apagar").hidden=!n;desenhar();
}
function desenhar(){
  const q=simples($("procura").value.trim());
  $("lista").replaceChildren(...lista.filter(c=>!q||simples(c[0]).includes(q)||c[1].some(x=>x[0].replace(/\s/g,"").includes(q))).map(c=>{
    const l=document.createElement("li");for(const x of [c[0],c[1].map(y=>y[0]).join(", ")]){const s=document.createElement("span");s.textContent=x;l.append(s)}return l}));
}
let nasDefinicoes=false;
function ecra(def=nasDefinicoes){
  const d=!!conta.quem();nasDefinicoes=d&&def;
  $("login").hidden=d;$("dentro").hidden=!d;$("contactos").hidden=nasDefinicoes;$("definicoes").hidden=$("voltar").hidden=!nasDefinicoes;$("botoes").hidden=!d||nasDefinicoes;
  $("titulo").textContent=nasDefinicoes?"Definições":"Alô";
}
const ir=def=>{avisar("");ecra(def);scrollTo(0,0)};
$("atualizar").onclick=()=>ocupar(async()=>{await abrir();avisar("Atualizado às "+new Date().toLocaleTimeString("pt-PT",{timeStyle:"short"}))},"A atualizar…");
$("roda").onclick=()=>ir(true);$("voltar").onclick=()=>ir(false);
$("primeiro").onclick=()=>{ir(true);$("ficheiro").open=true};
async function abrir(){ecra();if(!conta.quem())return;const r=await conta.ler();if(!r)await conta.enviar([]);
  // passa os recentes para a lista completa, para não se perderem quando saírem dos últimos 50
  else if(r.mudou)await conta.enviar(r.lista);
  lista=r?.lista||[];mostrar(r?.quando);$("sessao").textContent=conta.quem();avisar("")}
const login=nova=>{if($("login").reportValidity())ocupar(async()=>{await conta.entrar($("nome").value,$("senha").value,nova);$("senha").value="";await abrir()},"A entrar…")};
$("login").onsubmit=e=>{e.preventDefault();login(false)};
$("nova").onclick=()=>login(true);
$("esqueci").onclick=()=>{const m=$("nome").value;if(!m.includes("@"))return avisar("Escreve primeiro o teu e-mail. Uma conta só com nome não dá para recuperar.");ocupar(async()=>{await conta.recuperar(m);avisar("Se essa conta existir, vais receber um e-mail.")},"A pedir…")};
$("fich").onchange=()=>{const f=$("fich").files[0];if(f)ocupar(async()=>{
  const l=vcard(await f.text());$("fich").value="";
  if(!l.length)return avisar("Esse ficheiro não tem contactos com número. Escolhe o que exportaste da app Contactos.");
  await conta.enviar(l);lista=l;mostrar(new Date());ir(false);avisar("Feito! O rádio atualiza-se sozinho quando tiver internet.")},"A enviar…")};
document.querySelectorAll("[data-copia]").forEach(b=>b.onclick=async()=>{
  const q=b.dataset.copia,antes=b.textContent;
  try{await navigator.clipboard.writeText(q==="entrada"?conta.entrada():q==="destino"?conta.destino():q);b.textContent="Copiado";setTimeout(()=>b.textContent=antes,1500)}
  catch(e){avisar("O iPhone não deixou copiar. Tenta outra vez.")}});
$("ver").onclick=()=>ocupar(async()=>{await abrir();ir(false)},"A ver…");
$("procura").oninput=desenhar;
$("sair").onclick=()=>{conta.sair();lista=[];ecra();avisar("Sessão terminada. Os contactos continuam na conta.")};
$("apagar").onclick=()=>{
  if(Date.now()-apagarJa>6000){apagarJa=Date.now();$("apagar").textContent="Toca outra vez para apagar";setTimeout(()=>$("apagar").textContent="Apagar os contactos da conta",6000);return}
  ocupar(async()=>{await conta.apagar();lista=[];mostrar();avisar("Apagados da conta. No rádio e no iPhone não mudou nada.")},"A apagar…")};
abrir().catch(falhou);
