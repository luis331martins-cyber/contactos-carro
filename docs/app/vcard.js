/* Nomes e números de um ficheiro vCard. Tipos como no Android: 1 casa, 2 telemóvel, 3 trabalho, 7 outro. Só ficam contactos com número. */
export function vcard(texto){
  const r=[], limpo=v=>v.replace(/\\(.)/g,(_,c)=>c==="n"||c==="N"?" ":c).trim(), partes=v=>v.split(/(?<!\\);/).map(limpo);
  let c=null;
  for(const l of texto.replace(/\r\n?/g,"\n").replace(/\n[ \t]/g,"").split("\n")){
    const m=l.match(/^((?:[^":]|"[^"]*")*):(.*)$/);if(!m)continue;
    const cab=m[1].toUpperCase(), k=cab.split(";")[0].split(".").pop(); let v=m[2];
    if(cab.includes("QUOTED-PRINTABLE"))try{v=decodeURIComponent(v.replace(/%/g,"%25").replace(/=([0-9A-F]{2})/gi,"%$1"))}catch(e){}
    if(k==="BEGIN")c={n:"",fn:"",org:"",t:[]};
    else if(!c)continue;
    else if(k==="FN")c.fn=limpo(v);
    else if(k==="ORG")c.org=partes(v).filter(Boolean).join(" ");
    else if(k==="N"){const p=partes(v);c.n=[3,1,2,0,4].map(i=>p[i]).filter(Boolean).join(" ")}
    else if(k==="TEL"){
      const n=limpo(v).replace(/^tel:/i,"");
      if(n&&!c.t.some(x=>x[0]===n))c.t.push([n,/CELL|IPHONE/.test(cab)?2:cab.includes("HOME")?1:cab.includes("WORK")?3:7]);
    }else if(k==="END"){if(c.t.length)r.push([c.fn||c.n||c.org||c.t[0][0],c.t]);c=null}
  }
  return r.sort((a,b)=>a[0].localeCompare(b[0],"pt"));
}
