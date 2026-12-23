# Alô

App para o rádio do carro (Android 5 ou mais recente): copia os contactos do iPhone para os contactos do Android, por Bluetooth (PBAP) ou por
Wi-Fi, atualiza-os quando o iPhone se liga, tem favoritos e teclado, e pede as chamadas ao telefone do rádio. Com a conta do Norteo, vai buscá-los à internet; por Bluetooth ou Wi-Fi, não saem dos dois aparelhos.

- **Descarregar:** [`docs/ContactosCarro.apk`](docs/ContactosCarro.apk)
- `docs/`: página para descarregar e demonstração com contactos inventados
- `docs/app/`: página do iPhone, com login, que envia os nomes e números para `households/RUMO…/files/contactos` (Firestore do projeto Casa Martins; as regras já o permitem)
- Atalho do iPhone: montado à mão com o guia da página; grava o campo `texto` (`@@Nome` e um número por linha) só com os 50 alterados há menos tempo, porque o iPhone interrompe o atalho com muitos. `juntar.js` e `Juntar.java` juntam-nos à lista completa, em `contactos`, com os mesmos exemplos de teste (`testes/juntar.json`). Assinar um `.shortcut` nos Macs do GitHub não dá: o `shortcuts sign` fica parado, provavelmente por falta de conta iCloud
- `android/`: código; `android/criar.sh saida.apk` cria o APK. Precisa sempre da mesma chave, que nunca vai para o repositório: sem ela, uma versão nova só instala depois de apagar a antiga.
- `testes/`: JUnit; `EcraTeste` precisa do Robolectric 4.14.1; `pagina.js` e `contaVerdadeira` correm contra os emuladores do Firebase

Ainda por confirmar num rádio verdadeiro: alguns não deixam as apps usar o Bluetooth nem fazer chamadas.
