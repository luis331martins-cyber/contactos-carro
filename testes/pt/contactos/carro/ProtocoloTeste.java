package pt.contactos.carro;

import static org.junit.Assert.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.Test;

/** Agenda por OBEX contra um telemóvel simulado, leitura de vCard e receção por HTTP. */
public class ProtocoloTeste {
  static final byte[] ALVO = {0x79, 0x61, 0x35, (byte) 0xf0, (byte) 0xf0, (byte) 0xc5, 0x11, (byte) 0xd8, 9, 0x66, 8, 0, 0x20, 0x0c, (byte) 0x9a, 0x66};

  /** Telemóvel simulado: confirma cada pedido segundo a norma e entrega aos bocados. */
  static byte[] ler(byte[] agenda, int recusa, int bocado) throws Exception {
    try (ServerSocket ss = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
      final Throwable[] erro = {null};
      Thread t = new Thread(() -> {
        try (Socket s = ss.accept()) {
          DataInputStream in = new DataInputStream(s.getInputStream()); DataOutputStream out = new DataOutputStream(s.getOutputStream());
          assertEquals(0x80, in.readUnsignedByte()); byte[] c = new byte[in.readUnsignedShort() - 3]; in.readFully(c);
          assertEquals(0x10, c[0]); assertEquals(0x46, c[4]); assertEquals(19, c[6]); assertArrayEquals(ALVO, Arrays.copyOfRange(c, 7, 23));
          out.write(0xa0); out.writeShort(7 + 5 + 19); out.write(new byte[] {0x10, 0, 0x20, 0, (byte) 0xcb, 1, 2, 3, 4, 0x4a, 0, 19}); out.write(ALVO);
          int pos = 0; boolean primeiro = true;
          while (true) {
            assertEquals(0x83, in.readUnsignedByte()); byte[] g = new byte[in.readUnsignedShort() - 3]; in.readFully(g);
            assertArrayEquals(new byte[] {(byte) 0xcb, 1, 2, 3, 4}, Arrays.copyOf(g, 5));
            if (primeiro) {
              assertTrue(new String(g, StandardCharsets.UTF_16BE).length() > 0);
              String l = new String(g, StandardCharsets.ISO_8859_1);
              assertTrue(l.contains(new String("telecom/pb.vcf\0".getBytes(StandardCharsets.UTF_16BE), StandardCharsets.ISO_8859_1)));
              assertTrue(l.contains("x-bt/phonebook\0"));
              if (recusa != 0) { out.write(recusa); out.writeShort(3); return; }
            } else assertEquals(5, g.length);
            primeiro = false;
            int n = Math.min(bocado, agenda.length - pos); boolean fim = pos + n == agenda.length;
            out.write(fim ? 0xa0 : 0x90); out.writeShort(6 + n); out.write(fim ? 0x49 : 0x48); out.writeShort(3 + n); out.write(agenda, pos, n); pos += n;
            if (fim) { assertEquals(0x81, in.readUnsignedByte()); return; }
          }
        } catch (Throwable e) { erro[0] = e; }
      });
      t.start();
      try (Socket s = new Socket(ss.getInetAddress(), ss.getLocalPort())) {
        s.setSoTimeout(5000);
        return new Pbap(s.getInputStream(), s.getOutputStream()).agenda(x -> { });
      } finally { t.join(5000); if (erro[0] != null) throw new AssertionError(erro[0]); }
    }
  }

  @Test public void agendaInteiraPorObex() throws Exception {
    StringBuilder s = new StringBuilder();
    for (int i = 0; i < 1500; i++) s.append("BEGIN:VCARD\r\nVERSION:3.0\r\nFN:João Conceição ").append(i).append("\r\nN:Conceição;João;;;\r\nTEL;TYPE=CELL:+35191").append(1000000 + i).append("\r\nEND:VCARD\r\n");
    byte[] b = s.toString().getBytes(StandardCharsets.UTF_8);
    for (int bocado : new int[] {8180, 337}) { byte[] r = ler(b, 0, bocado); assertArrayEquals(b, r); List<Contacto> l = VCard.ler(r); assertEquals(1500, l.size()); assertEquals("João Conceição 1499", l.get(1499).nome); }
  }

  @Test public void agendaVaziaERecusa() throws Exception {
    assertEquals(0, ler(new byte[0], 0, 100).length);
    try { ler(new byte[0], 0xc3, 100); fail(); } catch (Pbap.Recusado e) { assertEquals(0xc3, e.codigo); }
  }

  @Test public void vcards() {
    String v = "BEGIN:VCARD\r\nVERSION:3.0\r\nN:Silva;Ana;;Dra.;\r\nFN:Dra. Ana\r\n  Silva\r\nitem1.TEL;type=pref:+351 912 345 678\r\nitem1.X-ABLabel:x\r\nTEL;type=HOME;type=VOICE:213 000 000\r\nTEL;type=HOME:213 000 000\r\n"
        + "PHOTO;ENCODING=b;TYPE=JPEG:AAAA\r\n BBBB=\r\nEND:VCARD\r\n"
        + "BEGIN:VCARD\nVERSION:3.0\nN:;;;;\nFN:\nORG:Oficina\\, Lda;\nTEL;type=WORK:219\nEND:VCARD\n"
        + "BEGIN:VCARD\nVERSION:2.1\nN;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:Gon=C3=A7alves;Jo=C3=\n=A3o;;;\nTEL;CELL:96\nEND:VCARD\n"
        + "BEGIN:VCARD\nVERSION:4.0\nFN:Só mail\nEMAIL:a@b\nEND:VCARD\n"
        + "BEGIN:VCARD\nVERSION:4.0\nTEL;VALUE=uri;TYPE=\"voice,cell\":tel:+44-20\nEND:VCARD\n";
    List<Contacto> l = VCard.ler(v.getBytes(StandardCharsets.UTF_8));
    assertEquals(4, l.size());
    assertEquals("Dra. Ana Silva", l.get(0).nome);
    assertEquals(Arrays.asList("+351 912 345 678", "213 000 000"), l.get(0).numeros);
    assertEquals(Contacto.CASA, (int) l.get(0).tipos.get(1));
    assertEquals("Oficina, Lda", l.get(1).nome);
    assertEquals("João Gonçalves", l.get(2).nome);
    assertEquals("+44-20", l.get(3).nome);
    assertEquals(Contacto.TELEMOVEL, (int) l.get(3).tipos.get(0));
    assertTrue(VCard.ler(new byte[] {(byte) 0xff, 0, 13, 10, 58}).isEmpty());
  }

  static String[] pedir(int porta, String metodo, String codigo, byte[] b) throws Exception {
    HttpURLConnection c = (HttpURLConnection) new URL("http://127.0.0.1:" + porta + "/").openConnection();
    c.setRequestMethod(metodo); c.setReadTimeout(5000);
    if (b != null) { c.setDoOutput(true); c.setRequestProperty("X-Codigo", codigo); c.getOutputStream().write(b); }
    int e = c.getResponseCode();
    try (InputStream i = e < 400 ? c.getInputStream() : c.getErrorStream()) { return new String[] {"" + e, new String(i.readAllBytes(), StandardCharsets.UTF_8)}; }
  }

  @Test public void receberPorWifi() throws Exception {
    byte[] grande = new byte[3000000]; new Random(1).nextBytes(grande);
    final List<byte[]> chegou = new ArrayList<>();
    Recebedor r = new Recebedor(d -> { chegou.add(d); return "Feito ção"; });
    r.start();
    String p = pedir(r.porta, "GET", null, null)[1];
    assertTrue(p.contains("Exportar"));
    if (System.getProperty("pagina") != null) java.nio.file.Files.write(new File(System.getProperty("pagina")).toPath(), p.getBytes(StandardCharsets.UTF_8));
    assertEquals("403", pedir(r.porta, "POST", "errado", grande)[0]);
    assertTrue(chegou.isEmpty());
    String[] ok = pedir(r.porta, "POST", r.codigo, grande);
    assertEquals("Feito ção", ok[1]); assertArrayEquals(grande, chegou.get(0));
    for (int i = 0; i < 9; i++) pedir(r.porta, "POST", "errado", new byte[1]);
    assertEquals("403", pedir(r.porta, "POST", r.codigo, new byte[1])[0]); // bloqueado ao fim de 10 falhas
    r.fechar(); r.join(3000); assertFalse(r.isAlive());
  }
}
