/* Página do iPhone contra os emuladores do Firebase (auth 9099, firestore 8085) com as regras verdadeiras. */
const {chromium,devices}=require('playwright'),http=require('http'),fs=require('fs'),path=require('path'),assert=require('assert');
const raiz=path.join(__dirname,'../docs'),T={'.html':'text/html','.js':'text/javascript','.png':'image/png'};
const v=`BEGIN:VCARD\r\nVERSION:3.0\r\nN:Conceição;Ana;;Dra.;\r\nFN:Dra. Ana\r\n  Conceição\r\nitem1.TEL;type=pref:+351 912 345 678\r\nTEL;type=HOME:213 000 000\r\nPHOTO;ENCODING=b:AAAA\r\n BBBB\r\nEND:VCARD\r\nBEGIN:VCARD\r\nFN:Rui <b>\r\nTEL;type=CELL:96\r\nEND:VCARD\r\nBEGIN:VCARD\r\nORG:Oficina\\, Lda;\r\nTEL;type=WORK:219\r\nEND:VCARD\r\nBEGIN:VCARD\r\nFN:Só mail\r\nEND:VCARD\r\n`;
(async()=>{
  const s=http.createServer((q,r)=>{const f=path.join(raiz,q.url.split('?')[0].replace(/\/$/,'/index.html'));fs.readFile(f,(e,d)=>{r.writeHead(e?404:200,{'Content-Type':T[path.extname(f)]||'application/octet-stream'});r.end(d)})}).listen(0);
  const b=await chromium.launch(),c=await b.newContext({...devices['iPhone 13'],bypassCSP:true}),p=await c.newPage();p.setDefaultTimeout(8000);
  p.on('pageerror',e=>{console.log('ERRO',e.message);process.exitCode=1});
  await p.addInitScript(()=>self.BASES={auth:'http://127.0.0.1:9099/identitytoolkit.googleapis.com',token:'http://127.0.0.1:9099/securetoken.googleapis.com',dados:'http://127.0.0.1:8085'});
  const u=`http://127.0.0.1:${s.address().port}/app/`,espera=t=>p.waitForFunction(t=>document.getElementById('aviso').textContent.includes(t),t);
  await p.goto(u);if(process.argv[2])await p.screenshot({path:process.argv[2]+'/i1.png'});
  await p.fill('#nome','Zé Teste');await p.fill('#senha','segredo1');await p.click('#ok');await espera('não existe');
  await p.click('#nova');await espera('Sessão de ze.teste');assert.equal(await p.textContent('#estado'),'Ainda não enviaste contactos');
  await p.setInputFiles('#fich',{name:'x.vcf',mimeType:'text/vcard',buffer:Buffer.from('nada')});await espera('não tem contactos');
  await p.setInputFiles('#fich',{name:'x.vcf',mimeType:'text/vcard',buffer:Buffer.from(v)});await espera('Feito!');
  await p.reload();await espera('Sessão de');assert.equal(await p.textContent('#estado'),'3 contactos na conta');
  assert.deepEqual(await p.locator('#lista li').allInnerTexts().then(l=>l.map(x=>x.replace(/\n/g,'|'))),['Dra. Ana Conceição|+351 912 345 678, 213 000 000','Oficina, Lda|219','Rui <b>|96']);
  assert.equal(await p.evaluate(()=>document.documentElement.scrollWidth-innerWidth),0);
  if(process.argv[2])await p.screenshot({path:process.argv[2]+'/i2.png'});
  // outra conta não consegue ler os contactos desta
  const cod=await p.evaluate(()=>JSON.parse(localStorage.getItem('contactos:conta')).codigo);
  const o=await (await fetch('http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts:signUp?key=x',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({email:Date.now()+'@x.pt',password:'segredo1',returnSecureToken:true})})).json();
  const r=await fetch(`http://127.0.0.1:8085/v1/projects/casa-martins-a983d/databases/(default)/documents/households/${cod}/files/contactos`,{headers:{Authorization:'Bearer '+o.idToken}});assert.equal(r.status,403);
  await p.click('#sair');assert(await p.isVisible('#login'));
  console.log('página: tudo certo');await b.close();s.close();
})().catch(e=>{console.log('FALHOU',e.message);process.exit(1)});
