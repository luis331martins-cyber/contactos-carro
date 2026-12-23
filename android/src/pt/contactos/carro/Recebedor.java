package pt.contactos.carro;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Locale;

/** Página na rede local para o iPhone entregar o ficheiro dos contactos. Só existe enquanto a janela está aberta e pede um código. */
final class Recebedor extends Thread {
  /** Devolve a mensagem a mostrar no iPhone. */
  interface Entrega { String chegou(byte[] dados) throws Exception; }
  private static final int MAXIMO = 64 << 20;
  final String codigo = String.format(Locale.ROOT, "%06d", new SecureRandom().nextInt(1000000));
  final int porta;
  private final ServerSocket servidor;
  private final Entrega entrega;
  private volatile Socket atual;
  private int falhas;

  Recebedor(Entrega e) throws IOException {
    entrega = e;
    ServerSocket s;
    try { s = new ServerSocket(8080); } catch (IOException ocupada) { s = new ServerSocket(0); }
    servidor = s; porta = s.getLocalPort();
    setDaemon(true);
  }

  @Override public void run() {
    while (!servidor.isClosed()) {
      try (Socket s = servidor.accept()) { atual = s; s.setSoTimeout(10000); atender(s); }
      catch (IOException e) { /* ligação perdida ou janela fechada */ }
    }
  }

  void fechar() {
    try { servidor.close(); } catch (IOException e) { /* já fechado */ }
    Socket s = atual;
    if (s != null) try { s.close(); } catch (IOException e) { /* já fechado */ }
  }

  private void atender(Socket s) throws IOException {
    DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
    String[] pedido = linha(in).split(" ");
    if (pedido.length < 2) return;
    long tamanho = -1;
    String chave = "";
    for (int i = 0; ; i++) {
      String l = linha(in);
      if (l.isEmpty()) break;
      if (i > 100) return;
      String m = l.toLowerCase(Locale.ROOT);
      try { if (m.startsWith("content-length:")) tamanho = Long.parseLong(m.substring(15).trim()); } catch (NumberFormatException e) { return; }
      if (m.startsWith("x-codigo:")) chave = m.substring(9).trim();
    }
    if (pedido[0].equals("GET") && pedido[1].equals("/")) { responder(s, "200 OK", "text/html", PAGINA); return; }
    if (!pedido[0].equals("POST") || !pedido[1].equals("/")) { responder(s, "404 Not Found", "text/plain", "Não existe"); return; }
    if (tamanho < 0 || tamanho > MAXIMO) { responder(s, "413 Payload Too Large", "text/plain", "Ficheiro demasiado grande."); return; }
    byte[] b = new byte[(int) tamanho];
    in.readFully(b);
    if (falhas >= 10) { responder(s, "403 Forbidden", "text/plain", "Demasiadas tentativas. Fecha e volta a abrir a janela no rádio."); return; }
    if (!chave.equals(codigo)) { falhas++; responder(s, "403 Forbidden", "text/plain", "O código não está certo."); return; }
    String r;
    try { r = entrega.chegou(b); } catch (Exception e) { responder(s, "500 Error", "text/plain", "O rádio não conseguiu gravar: " + e.getMessage()); return; }
    responder(s, "200 OK", "text/plain", r);
  }

  private static String linha(InputStream in) throws IOException {
    StringBuilder l = new StringBuilder();
    for (int c; (c = in.read()) != '\n'; ) {
      if (c < 0 || l.length() > 8000) throw new IOException("Pedido inválido");
      if (c != '\r') l.append((char) c);
    }
    return l.toString();
  }

  private static void responder(Socket s, String estado, String tipo, String texto) throws IOException {
    byte[] b = texto.getBytes(StandardCharsets.UTF_8);
    s.getOutputStream().write(("HTTP/1.1 " + estado + "\r\nContent-Type: " + tipo + "; charset=utf-8\r\nContent-Length: " + b.length
        + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
    s.getOutputStream().write(b);
    s.getOutputStream().flush();
  }

  private static final String PAGINA = "<!DOCTYPE html><html lang=pt><meta charset=utf-8><meta name=viewport content='width=device-width'><title>Contactos para o rádio</title>"
      + "<style>body{font:18px -apple-system,sans-serif;max-width:30em;margin:auto;padding:24px;background:#fff;color:#111}input,button{font:inherit;width:100%;box-sizing:border-box;padding:14px;margin:6px 0 18px;border:1px solid #888;border-radius:10px;background:#fff;color:#111}"
      + "button{background:#1565c0;color:#fff;border:0;font-weight:600}li{margin:8px 0}</style>"
      + "<h1>Contactos para o rádio</h1><ol><li>Na app <b>Contactos</b>, toca em <b>Listas</b>, em cima.<li>Mantém o dedo em <b>Todos os contactos</b> e escolhe <b>Exportar</b>.<li>Escolhe <b>Guardar em Ficheiros</b>.<li>Volta aqui e escolhe esse ficheiro.</ol>"
      + "<label>Ficheiro<input type=file id=f></label><label>Código que está no rádio<input id=c inputmode=numeric maxlength=6 autocomplete=off></label><button id=b>Enviar para o rádio</button><p id=r role=status></p>"
      + "<script>b.onclick=async()=>{if(!f.files[0]){r.textContent='Falta escolher o ficheiro.';return}b.disabled=true;r.textContent='A enviar…';"
      + "try{const x=await fetch('/',{method:'POST',headers:{'X-Codigo':c.value.trim()},body:f.files[0]});r.textContent=await x.text()}catch(e){r.textContent='Perdeu-se a ligação ao rádio. Tenta outra vez.'}b.disabled=false}</script></html>";
}
