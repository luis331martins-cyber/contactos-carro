/* Junta os contactos recentes (do atalho) à lista completa (do ficheiro). A app do rádio faz o mesmo em Juntar.java.
   Só mexe num contacto da lista quando partilham um número e o nome bate certo; na dúvida acrescenta, para nunca perder ninguém. */
const palavras=n=>n.normalize("NFD").replace(/\p{M}/gu,"").toLowerCase().split(/[^\p{L}\p{N}]+/u).filter(Boolean);
const num=n=>{const d=n.replace(/\D/g,"");return d.length>9?d.slice(-9):d||n};
const dentro=(a,b)=>a.every(x=>b.includes(x));
/* todos: os números que o iPhone tem neste momento, com repetições (vazio se o atalho não os enviar). Com eles sai quem foi apagado e saem os repetidos. */
export function juntar(base,novos,todos=[]){
  const r=base.map(c=>[c[0],c[1]]), recentes=new Set();
  for(const [nome,numeros] of novos){
    const chaves=numeros.map(x=>num(x[0])), p=palavras(nome), semNome=nome===numeros[0][0];
    const servem=r.filter(c=>c[1].some(x=>chaves.includes(num(x[0])))&&(semNome||dentro(p,palavras(c[0]))||dentro(palavras(c[0]),p)));
    const c=servem.find(c=>palavras(c[0]).join(" ")===p.join(" "))||servem[0];
    if(!c){r.push([nome,numeros]);recentes.add(r.at(-1));continue}
    recentes.add(c);
    if(!semNome&&dentro(palavras(c[0]),p))c[0]=nome;
    c[1]=numeros.map(x=>[x[0],(c[1].find(y=>num(y[0])===num(x[0]))||x)[1]]);
  }
  return acertar(r,recentes,todos.map(num));
}
function acertar(r,recentes,todos){
  const quantos=new Map();for(const k of todos)quantos.set(k,(quantos.get(k)||0)+1);
  // uma lista muito mais curta do que a nossa veio incompleta: não se apaga nada
  if(!todos.length||quantos.size<.9*new Set(r.flatMap(c=>c[1].map(x=>num(x[0])))).size)return r;
  for(const c of r)c[1]=c[1].filter(x=>quantos.has(num(x[0])));
  // o mesmo número em mais pessoas do que no iPhone: ficam as recentes e, depois, as de nome mais completo
  for(const [k,n] of quantos){
    const com=r.filter(c=>c[1].some(x=>num(x[0])===k));if(com.length<=n)continue;
    com.sort((a,b)=>recentes.has(b)-recentes.has(a)||palavras(b[0]).length-palavras(a[0]).length);
    for(const c of com.slice(n))c[1]=c[1].filter(x=>num(x[0])!==k);
  }
  return r.filter(c=>c[1].length);
}
