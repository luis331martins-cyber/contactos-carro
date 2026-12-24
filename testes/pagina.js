/* Página do iPhone contra os emuladores do Firebase (auth 9099, firestore 8085) com as regras verdadeiras. */
const {chromium,devices}=require('playwright'),http=require('http'),fs=require('fs'),path=require('path'),assert=require('assert');
const raiz=path.join(__dirname,'../docs'),T={'.html':'text/html','.js':'text/javascript','.png':'image/png'};
const v=`BEGIN:VCARD\r\nVERSION:3.0\r\nN:Conceição;Ana;;Dra.;\r\nFN:Dra. Ana\r\n  Conceição\r\nitem1.TEL;type=pref:+351 912 345 678\r\nTEL;type=HOME:213 000 000\r\nPHOTO;ENCODING=b:AAAA\r\n BBBB\r\nEND:VCARD\r\nBEGIN:VCARD\r\nFN:Rui <b>\r\nTEL;type=CELL:96\r\nEND:VCARD\r\nBEGIN:VCARD\r\nORG:Oficina\\, Lda;\r\nTEL;type=WORK:219\r\nEND:VCARD\r\nBEGIN:VCARD\r\nFN:Só mail\r\nEND:VCARD\r\n`;
(async()=>{
  // publicar é mudar o número em todo o lado; aqui finge-se uma versão seguinte
  const ler=f=>fs.readFileSync(path.join(raiz,'app',f),'utf8'),V=/VERSION="alo-v(\d+)"/.exec(ler('sw.js'))[1];let publicada=V;
  assert(ler('app.js').includes(`VERSAO="alo-v${V}"`));for(const f of ['index.html','app.js','conta.js'])for(const m of ler(f).matchAll(/\.js\?v=(\d+)/g))assert.equal(m[1],V,f);
  const s=http.createServer((q,r)=>{const f=path.join(raiz,q.url.split('?')[0].replace(/\/$/,'/index.html'));fs.readFile(f,(e,d)=>{if(!e&&/\.js$/.test(f))d=d.toString().replaceAll('alo-v'+V,'alo-v'+publicada);r.writeHead(e?404:200,{'Content-Type':T[path.extname(f)]||'application/octet-stream'});r.end(d)})}).listen(0);
  const b=await chromium.launch(),c=await b.newContext({...devices['iPhone 13'],bypassCSP:true,permissions:['clipboard-read','clipboard-write']}),p=await c.newPage();p.setDefaultTimeout(8000);
  p.on('pageerror',e=>{console.log('ERRO',e.message);process.exitCode=1});
  await p.addInitScript(()=>self.BASES={auth:'http://127.0.0.1:9099/identitytoolkit.googleapis.com',token:'http://127.0.0.1:9099/securetoken.googleapis.com',dados:'http://127.0.0.1:8085'});
  const u=`http://127.0.0.1:${s.address().port}/app/`,espera=t=>p.waitForFunction(t=>document.getElementById('aviso').textContent.includes(t),t);
  const ver=(o='#lista')=>p.locator(o+' a').evaluateAll(l=>l.map(x=>x.querySelector('.n').textContent+'|'+x.querySelector('.t').textContent));
  const pronto=()=>p.waitForFunction(()=>document.getElementById('sessao').textContent&&!document.getElementById('aviso').textContent&&!document.querySelector('button:disabled'));
  await p.goto(u);if(process.argv[2])await p.screenshot({path:process.argv[2]+'/abertura.png'});await p.waitForSelector('#abertura',{state:'detached'});if(process.argv[2])await p.screenshot({path:process.argv[2]+'/i1.png'});
  await p.fill('#nome','Zé Teste');await p.fill('#senha','segredo1');await p.click('#ok');await espera('não existe');
  await p.click('#nova');await pronto();assert.equal(await p.textContent('#sessao'),'ze.teste');assert.equal(await p.textContent('#estado'),'Ainda não enviaste contactos.');assert(await p.isVisible('#contactos'));await p.click('#primeiro');assert(await p.isVisible('#escolher'));
  assert.equal(await p.evaluate(async()=>{const c=await import('./conta.js');return (await c.ler()).lista.length}),0,'documento criado vazio');
  await p.setInputFiles('#fich',{name:'x.vcf',mimeType:'text/vcard',buffer:Buffer.from('nada')});await espera('não tem contactos');
  await p.setInputFiles('#fich',{name:'x.vcf',mimeType:'text/vcard',buffer:Buffer.from(v)});await espera('Feito!');
  assert(await p.isVisible('#lista'));await p.reload();await pronto();assert.equal(await p.textContent('#estado'),'3 contactos');assert(!await p.isVisible('#definicoes'));
  assert.deepEqual(await ver(),['Dra. Ana Conceição|912 345 678','Dra. Ana Conceição|213 000 000','Oficina, Lda|219','Rui <b>|96']);
  assert.equal(await p.evaluate(()=>document.documentElement.scrollWidth-innerWidth),0);
  if(process.argv[2])await p.screenshot({path:process.argv[2]+'/i2.png'});
  const sep=x=>p.click(`[data-pagina=${x}]`),gravado=()=>p.evaluate(async()=>(await (await import('./conta.js')).ler()).favoritos);
  // favoritos: a estrela grava na conta, sobrevive a reabrir e a enviar outra vez o ficheiro
  await sep('favoritos');assert(await p.isVisible('#vazio'));await sep('contactos');
  const estrela=n=>p.click(`#lista .e[aria-label="Favorito: ${n}"]`);
  let gravacoes=0;p.on('response',r=>{if(r.request().method()==='PATCH'&&r.ok()&&/updateMask\.fieldPaths=favoritos/.test(r.url()))gravacoes++});
  await estrela('Rui <b>');await estrela('Oficina, Lda');await estrela('Oficina, Lda');await estrela('Oficina, Lda');
  for(let i=0;i<80&&gravacoes<4;i++)await p.waitForTimeout(100);assert.equal(gravacoes,4); // o estado do meio é igual ao final: há que esperar pelas quatro
  assert.deepEqual(await gravado(),[['Rui <b>','96'],['Oficina, Lda','219']]);
  await p.reload();await pronto();assert(await p.isVisible('#favs'));assert.equal(await p.textContent('#titulo'),'Favoritos');assert.deepEqual(await ver('#favs'),['Rui <b>|96','Oficina, Lda|219']);
  assert.equal(await p.getAttribute('#favs a','href'),'tel:96');if(process.argv[2])await p.screenshot({path:process.argv[2]+'/i6.png'});
  await sep('contactos');await p.setInputFiles('#fich',{name:'x.vcf',mimeType:'text/vcard',buffer:Buffer.from(v)});await espera('Feito!');assert.equal((await gravado()).length,2);
  await estrela('Oficina, Lda');for(let i=0;i<40&&(await gravado()).length!==1;i++)await p.waitForTimeout(100);assert.deepEqual(await gravado(),[['Rui <b>','96']]);
  assert.equal(await p.getAttribute('#lista a','href'),'tel:%2B351912345678');
  // sem rede, a estrela volta atrás e avisa
  await p.route('**/files/contactos*',r=>r.abort());await estrela('Oficina, Lda');await espera('Sem ligação');assert.equal(await p.getAttribute('#lista .e[aria-label="Favorito: Oficina, Lda"]','aria-pressed'),'false');await p.unroute('**/files/contactos*');
  // teclado, com + ao manter o 0
  await sep('teclado');assert.equal(await p.getAttribute('#ligar','href'),null);await p.locator('[data-t="0"]').click({delay:700});for(const t of '3519*0#7')await p.click(`[data-t="${t}"]`);await p.click('#apaga');
  assert.equal((await p.textContent('#marcado')).slice(1),'+3519*0#');assert.equal(decodeURIComponent(await p.getAttribute('#ligar','href')),'tel:+3519*0#');if(process.argv[2])await p.screenshot({path:process.argv[2]+'/i7.png'});
  // o atalho: a chave copiada chega para renovar a sessão e gravar o texto; a página lê-o
  await sep('definicoes');assert(!await p.isVisible('#lista'));if(process.argv[2])await p.screenshot({path:process.argv[2]+'/i4.png'});await p.click('details:not(#ficheiro) summary');const copiar=async q=>{await p.click(`[data-copia="${q}"]`);await p.waitForTimeout(100);return p.evaluate(()=>navigator.clipboard.readText())};
  const k={entrada:await copiar('entrada'),destino:await copiar('destino')},q=new URL(k.entrada).searchParams;assert.equal(q.get('grant_type'),'refresh_token');assert.equal(await copiar('Bearer '),'Bearer ');
  if(process.argv[2])await p.screenshot({path:process.argv[2]+'/i3.png',fullPage:true});
  assert.equal(await p.evaluate(()=>document.documentElement.scrollWidth-innerWidth),0);
  // o emulador só lê o corpo; o servidor verdadeiro também aceita os parâmetros no endereço
  const n=await (await fetch(k.entrada,{method:'POST',body:new URLSearchParams({grant_type:'refresh_token',refresh_token:q.get('refresh_token')})})).json();
  const w=await fetch(k.destino,{method:'PATCH',headers:{'Content-Type':'application/json',Authorization:'Bearer '+n.id_token},body:JSON.stringify({fields:{texto:{stringValue:'@@Zita "Zi" Lopes\n+351 911\n@@Sem número\n\n@@Dra. Ana Conceição\n912 345 678\n213 000 000\n@@\n707'}}})});assert.equal(w.status,200);
  await p.click('#ver');await pronto();await p.waitForFunction(()=>document.querySelectorAll('#lista a').length===6);
  // junta aos que vieram do ficheiro, sem perder nenhum, e guarda tudo na lista completa
  const l1=['707|707','Dra. Ana Conceição|912 345 678','Dra. Ana Conceição|213 000 000','Oficina, Lda|219','Rui <b>|96','Zita "Zi" Lopes|+351 911'];
  for(const [q,n] of [['345678',2],['91 234',2],['zi lo',0],['lopes',1]]){await p.fill('#procura',q);assert.equal(await p.locator('#lista a').count(),n,q)}await p.fill('#procura','');
  assert.deepEqual(await ver(),l1);
  const doc=await (await fetch(k.destino.split('?')[0],{headers:{Authorization:'Bearer '+n.id_token}})).json();assert(!doc.fields.texto);assert.equal(JSON.parse(doc.fields.contactos.stringValue).length,5);
  // o atalho volta a correr, e desta vez é o rádio que junta (ver contaVerdadeira)
  assert.equal((await fetch(k.destino,{method:'PATCH',headers:{'Content-Type':'application/json',Authorization:'Bearer '+n.id_token},body:JSON.stringify({fields:{texto:{stringValue:'@@Novo Amigo\n915 000 000'}}})})).status,200);
  const jt=JSON.parse(fs.readFileSync(path.join(__dirname,'juntar.json')));
  assert.deepEqual(await p.evaluate(async x=>(await import('./juntar.js')).juntar(x.base,x.novos),jt),jt.certo);
  for(const [n,certo] of JSON.parse(fs.readFileSync(path.join(__dirname,'numeros.json'))))assert.equal(await p.evaluate(async ([n,v])=>(await import('./app.js?v='+v)).mostrarNumero(n),[n,V]),certo);
  for(const x of JSON.parse(fs.readFileSync(path.join(__dirname,'todos.json'))))assert.deepEqual(await p.evaluate(async x=>(await import('./juntar.js')).juntar(x.base,x.novos,x.todos),x),x.certo,x.que);
  // o botão de atualizar traz o que o atalho enviou entretanto
  await p.click('#atualizar');await espera('Atualizado às');assert((await ver()).includes('Novo Amigo|915 000 000'));if(process.argv[2])await p.screenshot({path:process.argv[2]+'/i5.png'});
  assert.equal((await fetch(k.destino,{method:'PATCH',headers:{'Content-Type':'application/json',Authorization:'Bearer '+n.id_token},body:JSON.stringify({fields:{texto:{stringValue:'@@Novo Amigo\n915 000 000'}}})})).status,200);
  // eliminar: o contacto ainda está no texto do atalho, é favorito e tem dois números; cancelar não muda nada
  await sep('contactos');const ana='Dra. Ana Conceição',antes=await ver(),pr={identificador:n.id_token},CT={'Content-Type':'application/json',Authorization:'Bearer '+pr.identificador};
  assert.equal((await fetch(k.destino,{method:'PATCH',headers:CT,body:JSON.stringify({fields:{texto:{stringValue:'@@Dra. Ana Conceição\n912 345 678\n213 000 000\n@@Chegou Agora\n916 000 000'}}})})).status,200);
  await p.locator(`#lista .e[aria-label="Favorito: ${ana}"]`).first().click();for(let i=0;i<40&&(await gravado()).length!==2;i++)await p.waitForTimeout(100);assert.equal((await gravado()).length,2);
  await p.click('#editar');assert.equal(await p.locator('#lista .e').count(),0);assert.equal(await p.locator(`[aria-label="Eliminar ${ana}"]`).count(),1);if(process.argv[2])await p.screenshot({path:process.argv[2]+'/i10.png'});
  let pergunta='';p.once('dialog',d=>{pergunta=d.message();d.dismiss()});await p.click(`[aria-label="Eliminar ${ana}"]`);assert(pergunta.includes('912 345 678')&&pergunta.includes('213 000 000'));assert.deepEqual(await ver(),antes);
  p.once('dialog',d=>d.accept());await p.click(`[aria-label="Eliminar ${ana}"]`);await espera('foi eliminado');
  const certo=antes.filter(x=>!x.startsWith(ana)).concat('Chegou Agora|916 000 000').sort();assert.deepEqual((await ver()).sort(),certo);
  await p.click('#atualizar');await espera('Atualizado às');assert.deepEqual((await ver()).sort(),certo,'não volta');assert.deepEqual(await gravado(),[['Rui <b>','96']]);
  await p.click('#editar');assert(await p.locator('#lista .e').count()>0);
  // repõe, para o teste do rádio encontrar a conta como espera
  await p.evaluate(async x=>{const c=await import('./conta.js');const l=(await c.ler()).lista.filter(y=>y[0]!=='Chegou Agora');await c.enviar([...l,x])},[ana,[['912 345 678',2],['213 000 000',1]]]);
  await p.click('#atualizar');await espera('Atualizado às');
  // apagado na app Contactos: o atalho traz todos os números, e quem falta sai da lista e dos favoritos
  await p.evaluate(async()=>{const c=await import('./conta.js'),r=await c.ler();await c.enviar([...r.lista,...Array.from({length:20},(_,i)=>['Muitos '+i,[['9200000'+(10+i),2]]]),['Já Fui',[['918 000 000',2]]]]);await c.favoritos(l=>[...l,['Já Fui','918 000 000']])});
  await p.click('#atualizar');await espera('Atualizado às');const cheia=await ver();assert(cheia.includes('Já Fui|918 000 000'));assert.equal((await ver('#favs')).length,2);
  const atalho=async t=>{assert.equal((await fetch(k.destino,{method:'PATCH',headers:CT,body:JSON.stringify({fields:{texto:{stringValue:t}}})})).status,200);await p.click('#atualizar');await p.waitForFunction(()=>document.querySelector('button:disabled'));await espera('Atualizado às')};
  const numeros=await p.evaluate(async()=>(await (await import('./conta.js')).ler()).lista.flatMap(c=>c[1].map(x=>x[0])));
  await atalho(numeros.slice(0,5).join('\n')+'\n@@Novo Amigo\n915 000 000');assert.deepEqual(await ver(),cheia,'lista incompleta');
  await atalho(numeros.filter(x=>x!=='918 000 000').join('\n')+'\n@@Novo Amigo\n915 000 000');assert.deepEqual(await ver(),cheia.filter(x=>!x.startsWith('Já Fui')));assert.deepEqual(await gravado(),[['Rui <b>','96']]);
  // sozinho, sem tocar em nada: um contacto novo aparece e um apagado sai
  const envia=async t=>assert.equal((await fetch(k.destino,{method:'PATCH',headers:CT,body:JSON.stringify({fields:{texto:{stringValue:t}}})})).status,200);
  const ficam=numeros.filter(x=>x!=='918 000 000'),tem=(x,s)=>p.waitForFunction(([x,s])=>document.getElementById('lista').textContent.includes(x)===s,[x,s],{timeout:12000});
  let t0=Date.now();await envia([...ficam,'917 111 222'].join('\n')+'\n@@Sozinho Chegou\n917 111 222');await tem('Sozinho Chegou',true);console.log('chegou sozinho em',Date.now()-t0,'ms');
  t0=Date.now();await envia(ficam.join('\n')+'\n@@Novo Amigo\n915 000 000');await tem('Sozinho Chegou',false);console.log('saiu sozinho em',Date.now()-t0,'ms');
  assert.deepEqual(await ver(),cheia.filter(x=>!x.startsWith('Já Fui')));assert.deepEqual(await gravado(),[['Rui <b>','96']]);
  await p.evaluate(async()=>{const c=await import('./conta.js');await c.enviar((await c.ler()).lista.filter(y=>!y[0].startsWith('Muitos')))});await p.click('#atualizar');await p.waitForTimeout(300);await espera('Atualizado às');
  // outra conta não consegue ler os contactos desta
  const cod=await p.evaluate(()=>JSON.parse(localStorage.getItem('contactos:conta')).codigo);
  const o=await (await fetch('http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts:signUp?key=x',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({email:Date.now()+'@x.pt',password:'segredo1',returnSecureToken:true})})).json();
  const r=await fetch(`http://127.0.0.1:8085/v1/projects/casa-martins-a983d/databases/(default)/documents/households/${cod}/files/contactos`,{headers:{Authorization:'Bearer '+o.idToken}});assert.equal(r.status,403);
  // o ficheiro do estudo, enviado aos pedaços como faz o rádio
  await sep('definicoes');assert(!await p.isVisible('#estudo'));
  const base=k.destino.split('/files/')[0]+'/files/',H={'Content-Type':'application/json',Authorization:'Bearer '+n.id_token},envio=async(id,f)=>assert.equal((await fetch(base+id,{method:'PATCH',headers:H,body:JSON.stringify({fields:{id:{stringValue:id},envio:{stringValue:'e1'},...f}})})).status,200);
  const zip=Buffer.from(Array.from({length:700000},(_,i)=>i*31%251));
  await envio('estudo-0',{dados:{bytesValue:zip.subarray(0,600000).toString('base64')}});await envio('estudo-1',{envio:{stringValue:'velho'},dados:{bytesValue:zip.subarray(600000).toString('base64')}});await envio('estudo',{partes:{integerValue:'2'},tamanho:{integerValue:'700000'}});
  await p.click('#atualizar');await espera('Atualizado às');assert((await p.textContent('#einfo')).includes('0,7 MB'));if(process.argv[2])await p.screenshot({path:process.argv[2]+'/i9.png',fullPage:true});
  await p.click('#ebaixar');await espera('ficou a meio');await envio('estudo-1',{dados:{bytesValue:zip.subarray(600000).toString('base64')}});
  await p.click('#ebaixar');await espera('Guardar em Ficheiros');await p.evaluate(()=>navigator.canShare=()=>false);
  const [dl]=await Promise.all([p.waitForEvent('download'),p.click('#ebaixar')]);assert.equal(dl.suggestedFilename(),'bluetooth-do-radio.zip');assert(fs.readFileSync(await dl.path()).equals(zip));
  assert(!await p.isVisible('#relatorio'));await envio('relatorio',{texto:{stringValue:'Alô 1.24\n<b>linha</b> 2'}});await p.click('#atualizar');await espera('Atualizado às');await p.click('#relatorio summary');assert.equal(await p.textContent('#rtexto'),'Alô 1.24\n<b>linha</b> 2');if(process.argv[2])await p.screenshot({path:process.argv[2]+'/relatorio.png'});
  await p.click('#rcopiar');await p.waitForFunction(()=>document.getElementById('rcopiar').textContent==='Copiado');assert.equal(await p.evaluate(()=>navigator.clipboard.readText()),'Alô 1.24\n<b>linha</b> 2');
  await p.click('#eapagar');await espera('Apagado da conta');assert(!await p.isVisible('#estudo'));assert.equal((await fetch(base+'estudo-1',{headers:H})).status,404);
  await sep('contactos');
  // versão nova: o balão aparece, "Agora não" deixa o pontinho, e atualizar recarrega já com a nova
  await sep('definicoes');await p.click('#datualizar');await p.waitForFunction(()=>document.getElementById('versao').textContent.includes('mais recente'));assert(!await p.isVisible('#balao'));
  await p.evaluate(()=>navigator.serviceWorker.ready);publicada=String(+V+1);
  await p.clock.install();await p.clock.fastForward(61000);await p.evaluate(()=>dispatchEvent(new Event('online')));await p.waitForSelector('#balao:not([hidden])');await p.waitForTimeout(600);if(process.argv[2])await p.screenshot({path:process.argv[2]+'/i8.png'});
  await p.click('#bdepois');assert(!await p.isVisible('#balao'));assert(await p.locator('.nova').count());
  await Promise.all([p.waitForEvent('load'),p.click('#datualizar')]);await p.waitForFunction(v=>document.getElementById('versao').textContent==='Versão '+v,publicada);await pronto();
  assert.deepEqual(await p.evaluate(()=>caches.keys()),['alo-v'+publicada]);
  // sem rede, a app abre na mesma
  const tinha=await ver();assert(tinha.length);await c.setOffline(true);await p.reload();await p.waitForFunction(()=>document.querySelectorAll('#lista a').length);assert(await p.isVisible('#barra'));assert.deepEqual(await ver(),tinha,'lista guardada');
  // a rede volta: vai buscar o que mudou, sem tocar em nada
  await envia('@@Chegou Depois\n917 333 444');await c.setOffline(false);await p.evaluate(()=>dispatchEvent(new Event('online')));await tem('Chegou Depois',true);await p.reload();await p.waitForFunction(()=>document.getElementById('lista').textContent.includes('Chegou Depois'));
  // sem nada guardado e sem rede, avisa e o logo sai
  await c.setOffline(true);await p.evaluate(()=>localStorage.removeItem('contactos:lista'));await p.reload();await espera('Sem ligação');await p.waitForSelector('#abertura',{state:'detached'});await c.setOffline(false);await p.reload();await pronto();
  // o teste do rádio usa a mesma conta a seguir
  await p.evaluate(async()=>{const c=await import('./conta.js');await c.enviar((await c.ler()).lista.filter(y=>y[0]!=='Chegou Depois'))});
  await sep('definicoes');await p.click('#sair');assert.equal(await p.locator('#lista a').count(),0);assert.equal(await p.textContent('#titulo'),'Alô');assert(await p.isVisible('#login'));assert.equal(await p.evaluate(()=>localStorage.getItem('contactos:lista')),null);
  console.log('página: tudo certo');await b.close();s.close();
})().catch(e=>{console.log('FALHOU',e.message);process.exit(1)});
