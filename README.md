# Contactos do iPhone

App para o rádio do carro (Android 5 ou mais recente): copia os contactos do iPhone para os contactos do Android, por Bluetooth (PBAP) ou por
Wi-Fi, atualiza-os quando o iPhone se liga, tem favoritos e teclado, e pede as chamadas ao telefone do rádio. Os contactos não saem dos dois aparelhos.

- **Descarregar:** [`docs/ContactosCarro.apk`](docs/ContactosCarro.apk)
- `docs/`: página para descarregar e demonstração com contactos inventados
- `android/`: código; `android/criar.sh saida.apk` cria o APK. Precisa sempre da mesma chave, que nunca vai para o repositório: sem ela, uma versão nova só instala depois de apagar a antiga.
- `testes/`: JUnit; `EcraTeste` precisa do Robolectric 4.14.1

Ainda por confirmar num rádio verdadeiro: alguns não deixam as apps usar o Bluetooth nem fazer chamadas.
