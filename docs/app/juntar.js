/* Junta os contactos recentes (do atalho) à lista completa (do ficheiro). A app do rádio faz o mesmo em Juntar.java.
   Só mexe num contacto da lista quando partilham um número e o nome bate certo; na dúvida acrescenta, para nunca perder ninguém. */
const palavras=n=>n.normalize("NFD").replace(/\p{M}/gu,"").toLowerCase().split(/[^\p{L}\p{N}]+/u).filter(Boolean);
const num=n=>{const d=n.replace(/\D/g,"");return d.length>9?d.slice(-9):d||n};
const dentro=(a,b)=>a.every(x=>b.includes(x));
export function juntar(base,novos){
  const r=base.map(c=>[c[0],c[1]]);
  for(const [nome,numeros] of novos){
    const chaves=numeros.map(x=>num(x[0])), p=palavras(nome), semNome=nome===numeros[0][0];
    const servem=r.filter(c=>c[1].some(x=>chaves.includes(num(x[0])))&&(semNome||dentro(p,palavras(c[0]))||dentro(palavras(c[0]),p)));
    const c=servem.find(c=>palavras(c[0]).join(" ")===p.join(" "))||servem[0];
    if(!c){r.push([nome,numeros]);continue}
    if(!semNome&&dentro(palavras(c[0]),p))c[0]=nome;
    c[1]=numeros.map(x=>[x[0],(c[1].find(y=>num(y[0])===num(x[0]))||x)[1]]);
  }
  return r;
}
