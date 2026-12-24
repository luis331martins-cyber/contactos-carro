import {juntar} from "./juntar.js?v=12";
/* Conta do Norteo por REST, sem o SDK. Cada conta tem um espaço só dela, households/RUMO…; aqui só se mexe em files/contactos.
   A chave não é secreta: quem protege os dados são as regras do Firestore. */
const CHAVE="AIzaSyDWHdg-oDKxajewRlQa1IYJrvVOhrxJeqs", SUFIXO="@rumo-gps.invalid", RAIZ="projects/casa-martins-a983d/databases/(default)/documents";
const B=self.BASES||{auth:"https://identitytoolkit.googleapis.com",token:"https://securetoken.googleapis.com",dados:"https://firestore.googleapis.com"};
let s=null, bilhete="", ate=0;
try{s=JSON.parse(localStorage.getItem("contactos:conta"))}catch(e){}
const guardar=()=>{try{s?localStorage.setItem("contactos:conta",JSON.stringify(s)):localStorage.removeItem("contactos:conta")}catch(e){}};
async function pedir(u,o={}){
  let r;try{r=await fetch(u,{...o,signal:AbortSignal.timeout(25000)})}catch(e){throw new Error("REDE")}
  const j=await r.json().catch(()=>({}));
  if(!r.ok)throw Object.assign(new Error(String(j.error?.message||r.status).split(" ")[0]),{estado:r.status});
  return j;
}
const json=c=>({method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify(c)});
const comoEmail=q=>{q=q.trim();return q.includes("@")?q:q.normalize("NFD").replace(/[\u0300-\u036f]/g,"").toLowerCase().replace(/\s+/g,".")+SUFIXO};
const letras=n=>Array.from(crypto.getRandomValues(new Uint8Array(n)),x=>"ABCDEFGHJKLMNPQRSTUVWXYZ23456789"[x%32]).join("");
async function autorizado(){
  if(Date.now()>ate){
    const j=await pedir(`${B.token}/v1/token?key=${CHAVE}`,{method:"POST",body:new URLSearchParams({grant_type:"refresh_token",refresh_token:s.renovar})});
    bilhete=j.id_token;ate=Date.now()+(j.expires_in-300)*1000;s.renovar=j.refresh_token;guardar();
  }
  return {Authorization:"Bearer "+bilhete};
}
const doc=async(c,o={})=>pedir(`${B.dados}/v1/${RAIZ}/${c}`,{...o,headers:{...await autorizado(),...o.headers}});
const por=(c,f)=>doc(c,{method:"PATCH",headers:{"Content-Type":"application/json"},body:JSON.stringify({fields:f})});
const t=x=>({stringValue:x}), agora=()=>({timestampValue:new Date().toISOString()});
export const quem=()=>s&&s.nome;
export async function entrar(nome,senha,nova){
  const j=await pedir(`${B.auth}/v1/accounts:${nova?"signUp":"signInWithPassword"}?key=${CHAVE}`,json({email:comoEmail(nome),password:senha,returnSecureToken:true}));
  s={uid:j.localId,nome:comoEmail(nome).replace(SUFIXO,""),renovar:j.refreshToken};bilhete=j.idToken;ate=Date.now()+(j.expiresIn-300)*1000;
  try{
    let c="";
    try{c=(await doc("users/"+s.uid)).fields?.code?.stringValue||""}catch(e){if(e.estado!==404)throw e}
    if(c&&!c.startsWith("RUMO"))throw new Error("CASA");
    if(!c){
      c="RUMO"+letras(28);
      await por("households/"+c,{created:agora(),by:t(s.uid)});
      await por(`households/${c}/members/${s.uid}`,{joined:agora()});
      await por("users/"+s.uid,{code:t(c),updated:agora()});
    }
    s.codigo=c;guardar();
  }catch(e){sair();throw e}
}
export const recuperar=email=>pedir(`${B.auth}/v1/accounts:sendOobCode?key=${CHAVE}`,json({requestType:"PASSWORD_RESET",email:email.trim()}));
export function sair(){s=null;bilhete="";ate=0;guardar()}
/* O atalho do iPhone envia texto: "@@Nome" e, por baixo, um número por linha. */
export const doTexto=x=>("\n"+x).split("\n@@").slice(1).map(c=>{const l=c.split(/\r?\n/).map(y=>y.trim()),n=l.slice(1).filter(y=>/\d/.test(y));return [l[0]||n[0],n.map(y=>[y,2])]}).filter(c=>c[1].length).sort((a,b)=>a[0].localeCompare(b[0],"pt"));
/* Antes do primeiro "@@" vêm os números todos do iPhone, um por linha. */
export const osTodos=x=>("\n"+x).split("\n@@")[0].split(/\r?\n/).map(y=>y.trim()).filter(y=>/\d/.test(y));
/* Vão para o atalho. A entrada dá acesso à conta: é para guardar como uma palavra-passe.
   O destino só mexe no texto: a lista completa, em contactos, fica como está. O documento já tem de existir (abrir() trata disso). */
export const entrada=()=>`${B.token}/v1/token?key=${CHAVE}&grant_type=refresh_token&refresh_token=${encodeURIComponent(s.renovar)}`;
export const destino=()=>`${B.dados}/v1/${RAIZ}/households/${s.codigo}/files/contactos?updateMask.fieldPaths=texto`;
/* {lista,favoritos,quando,mudou} ou null se ainda não há nada. mudou: o atalho trouxe algo que falta na lista completa. lista: [[nome,[[número,tipo],…]],…] */
const osFavoritos=f=>f?.favoritos?JSON.parse(f.favoritos.stringValue):[]; // [[nome,número],…], partilhados com o rádio
export async function ler(){
  try{const d=await doc(`households/${s.codigo}/files/contactos`);const f=d.fields,base=f.contactos?JSON.parse(f.contactos.stringValue):[];
    const lista=(f.texto?juntar(base,doTexto(f.texto.stringValue),osTodos(f.texto.stringValue)):base).sort((a,b)=>a[0].localeCompare(b[0],"pt"));
    return {lista,favoritos:osFavoritos(f),mudou:!!f.contactos&&JSON.stringify(lista)!==JSON.stringify(base),quando:new Date(d.updateTime),marca:d.updateTime}}
  catch(e){if(e.estado===404)return null;throw e}
}
/* muda sempre que alguém grava; é um pedido pequeno, sem a lista */
export const marca=async()=>(await doc(`households/${s.codigo}/files/contactos?mask.fieldPaths=id`)).updateTime;
export async function enviar(lista){
  const x=JSON.stringify(lista);if(new Blob([x]).size>900000)throw new Error("GRANDE");
  // a máscara limpa o texto do atalho, já junto à lista, e não toca nos favoritos
  return por(`households/${s.codigo}/files/contactos?${["id","file","contactos","texto"].map(c=>"updateMask.fieldPaths="+c).join("&")}`,{id:t("contactos"),file:t("contactos"),contactos:t(x)});
}
/* lê antes de gravar, porque o rádio também os muda */
export async function favoritos(mudar){
  const d=await doc(`households/${s.codigo}/files/contactos?mask.fieldPaths=favoritos`);
  return por(`households/${s.codigo}/files/contactos?updateMask.fieldPaths=favoritos&currentDocument.exists=true`,{favoritos:t(JSON.stringify(mudar(osFavoritos(d.fields))))});
}
/* O estudo do Bluetooth que o rádio enviou, em pedaços: files/estudo diz quantos são, files/estudo-0… trazem os dados. */
export async function estudo(){
  try{const d=await doc(`households/${s.codigo}/files/estudo`),f=d.fields;return {envio:f.envio.stringValue,partes:+f.partes.integerValue,tamanho:+f.tamanho.integerValue,quando:new Date(d.updateTime)}}
  catch(e){if(e.estado===404)return null;throw e}
}
/* O que o rádio conta sobre as chamadas; null se ainda não enviou. */
export async function relatorio(){
  try{const d=await doc(`households/${s.codigo}/files/relatorio`);return {texto:d.fields.texto.stringValue,quando:new Date(d.updateTime)}}
  catch(e){if(e.estado===404)return null;throw e}
}
export async function descarregar(e,ver){
  const l=[];let n=0;
  for(let i=0;i<e.partes;i++){
    ver(Math.round(i*100/e.partes));
    const f=(await doc(`households/${s.codigo}/files/estudo-${i}`)).fields;if(f.envio.stringValue!==e.envio)throw new Error("MEIO");
    const b=Uint8Array.from(atob(f.dados.bytesValue),x=>x.charCodeAt(0));l.push(b);n+=b.length;
  }
  if(n!==e.tamanho)throw new Error("MEIO");
  return new File(l,"bluetooth-do-radio.zip",{type:"application/zip"});
}
export async function apagarEstudo(e){
  await doc(`households/${s.codigo}/files/estudo`,{method:"DELETE"});
  for(let i=0;i<e.partes;i++)await doc(`households/${s.codigo}/files/estudo-${i}`,{method:"DELETE"});
}
/* Lê primeiro, para não estragar o que o atalho trouxe entretanto; enviar() também limpa o texto do atalho, senão o contacto voltava. */
export async function eliminar([nome,numeros]){
  const l=(await ler()).lista,i=l.findIndex(x=>x[0]===nome&&JSON.stringify(x[1])===JSON.stringify(numeros));
  if(i<0)throw new Error("MUDOU");
  l.splice(i,1);await enviar(l);return l;
}
/* esvazia em vez de apagar o documento, para o atalho continuar a poder gravar */
export async function apagar(){await enviar([]);await favoritos(()=>[])}
